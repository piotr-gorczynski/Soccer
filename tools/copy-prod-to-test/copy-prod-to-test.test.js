const test = require('node:test');
const assert = require('node:assert/strict');
const { copyFirestoreCollection, clearFirestoreCollection, createConfiguredBulkWriter } = require('./copy-prod-to-test');
const { Timestamp } = require('firebase-admin/firestore');

// In-memory refs include missing ancestors, as Firestore listDocuments does.
function database(entries = {}, fail = null) {
  const records = new Map(Object.entries(entries));
  let writes = 0;
  function collection(path) {
    return { id: path.split('/').at(-1), doc: id => document(path + '/' + id),
      listDocuments: async () => [...new Set([...records.keys()]
        .filter(k => k.startsWith(path + '/')).map(k => k.slice(path.length + 1).split('/')[0]))]
        .map(id => document(path + '/' + id)) };
  }
  function document(path) {
    return { id: path.split('/').at(-1), path, collection: id => collection(path + '/' + id),
      get: async () => ({ exists: records.has(path), data: () => records.get(path) }),
      listCollections: async () => [...new Set([...records.keys()]
        .filter(k => k.startsWith(path + '/')).map(k => k.slice(path.length + 1).split('/')[0]))]
        .map(id => collection(path + '/' + id)) };
  }
  return { records, collection, batch: () => {
    const queue = [];
    return {
      set: (ref, data) => queue.push(() => records.set(ref.path, data)),
      delete: ref => queue.push(() => records.delete(ref.path)),
      commit: async () => {
        writes++;
        if (fail) throw new Error(fail);
        queue.forEach(action => action());
      },
    };
  }, writes: () => writes };
}
const timestamp = Timestamp.fromMillis(123456789);
const fixtures = {
  'payments/p': { status: 'sent', recipientDetailsVersion: 2, amount: 320, updatedAt: timestamp },
  'payments/p/private/recipient': { firstName: 'Test', lastName: 'Recipient', walletProvider: 'ROCKET', walletNumber: '017123456789', submittedAt: timestamp },
  'payments/p/statusHistory/e': { from: 'processing', to: 'sent', changedAt: timestamp },
  'payments/p/notificationEvents/n': { sent: true },
  'payments/missing/private/recipient': { firstName: 'Test', lastName: 'Missing', walletProvider: 'BKASH', walletNumber: '01712345678' },
  'payments/p/statusHistory/missing/details/e': { recordedAt: timestamp },
  'supportTickets/s': { paymentId: 'p', status: 'open' },
  'supportTickets/s/messages/m': { text: 'Test message', createdAt: timestamp },
  'supportTickets/s/statusHistory/h': { status: 'open' },
};
test('copies private recipients, histories, support and missing ancestors without flattening or changing values', async () => {
  const source = database(fixtures), target = database();
  assert.equal((await copyFirestoreCollection(source, target, 'payments')).failed, 0);
  assert.equal((await copyFirestoreCollection(source, target, 'supportTickets')).failed, 0);
  assert.equal(target.records.size, source.records.size);
  for (const [path, data] of source.records) {
    const copied = target.records.get(path);
    if (path === 'supportTickets/s' || path === 'supportTickets/s/messages/m') {
      const { copiedByEnvironmentSync, ...businessData } = copied;
      assert.equal(typeof copiedByEnvironmentSync, 'string');
      assert.deepEqual(businessData, data);
    } else {
      assert.deepEqual(copied, data);
    }
  }
  assert.equal(source.writes(), 0);
  assert.equal(target.records.has('payments/missing'), false);
  assert.ok(target.records.get('payments/p').updatedAt instanceof Timestamp);
});
test('marks imported moves and preserves the parent match clocks', async () => {
  const matchPaths = ['matches/friendly', 'tournaments/cup/matches/round'];
  const match = { remainingTime0: 252, remainingTime1: 242, turnStartTime: timestamp, updatedAt: timestamp };
  const move = { p: 1, createdAt: timestamp };
  const source = database(Object.fromEntries(matchPaths.flatMap(path => [
    [path, match],
    [path + '/moves/m', move],
  ])));
  const target = database();
  for (const collectionName of ['matches', 'tournaments']) {
    assert.equal((await copyFirestoreCollection(source, target, collectionName)).failed, 0);
  }
  for (const path of matchPaths) {
    assert.deepEqual(target.records.get(path), match);
    assert.deepEqual(target.records.get(path + '/moves/m'), { ...move, copiedByEnvironmentSync: true });
    assert.deepEqual(source.records.get(path + '/moves/m'), move);
  }
});

test('clears private descendants including orphaned ancestors and leaves other collections', async () => {
  const target = database(fixtures);
  const result = await clearFirestoreCollection(target, 'payments');
  assert.equal(result.failed, 0);
  assert.ok([...target.records.keys()].every(k => k.startsWith('supportTickets/')));
  assert.equal(target.records.size, 3);
});
test('reports rejected private writes instead of reporting success', async () => {
  const source = database({ 'payments/p/private/recipient': fixtures['payments/p/private/recipient'] });
  const target = database({}, 'write rejected');
  const result = await copyFirestoreCollection(source, target, 'payments');
  assert.equal(result.failed, 1);
  assert.equal(result.success, 0);
});
test('stops scanning after permanent delete failure', async () => {
  const target = database(fixtures, 'delete rejected');
  const result = await clearFirestoreCollection(target, 'payments');
  assert.ok(result.failed > 0);
  assert.deepEqual(target.records, new Map(Object.entries(fixtures)));
});
test('configured writer retries transient failures and stops permanent failures', async () => {
  let attempts = 0;
  const writer = createConfiguredBulkWriter({ batch: () => ({
    delete: () => {},
    commit: async () => { attempts++; if (attempts === 1) throw { code: 14 }; },
  }) });
  await Promise.all([writer.delete({ path: 'test/doc' }), writer.flush()]);
  assert.equal(attempts, 2);
  await writer.close();
});
