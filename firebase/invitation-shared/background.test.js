const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
test('scheduler rechecks pending state and expiry inside transaction, including friendly invites', async () => {
  const events = [], updates = [];
  const candidates = [
    { status: 'accepted', deadline: 1 }, { status: 'pending', deadline: 2000 },
    { status: 'pending', deadline: 1, tournamentId: null }, { status: 'pending', deadline: 1, tournamentId: 'cup' },
  ];
  const docs = candidates.map((data, id) => ({ ref: { id, data } }));
  const query = { where() { return this; }, limit() { return this; }, async get() { return { empty: false, docs }; } };
  const db = { collection: () => query, runTransaction: fn => fn({ get: async ref => ({ exists: true, get: k => k === 'expireAt' ? { toMillis: () => ref.data.deadline } : ref.data[k] }), update: (ref, value) => updates.push([ref.id, value]) }) };
  const admin = { initializeApp() {}, firestore: Object.assign(() => db, { Timestamp: { now: () => ({ toMillis: () => 1000 }) }, FieldValue: { serverTimestamp: () => 'server' } }) };
  const schedule = { timeZone() { return this; }, onRun: fn => fn };
  const functions = { region: () => ({ pubsub: { schedule: () => schedule } }), logger: { info: (event, fields) => events.push(fields) } };
  const sandbox = { exports: {}, require: name => name === 'firebase-functions' ? functions : admin, console: { log() {} } };
  vm.runInNewContext(fs.readFileSync(require.resolve('../functions/expire-stale-invites/index.js'), 'utf8'), sandbox);
  await sandbox.exports.expireStaleInvites();
  assert.deepEqual(updates.map(x => x[0]), [2, 3]);
  assert.equal(events.length, 2);
  assert.equal(events[0].invitation_type, 'friendly');
  assert.equal(events[1].tournament_id, 'cup');
});
test('completed tournament transition emits diagnostics without changing completed game', async () => {
  const events = [], updates = [];
  const functions = { firestore: { document: () => ({ onUpdate: fn => fn }) }, logger: { info: (event, fields) => events.push(fields) } };
  const admin = { initializeApp() {}, firestore: () => ({}) };
  const sandbox = { exports: {}, require: name => name === 'firebase-functions' ? functions : admin, console };
  vm.runInNewContext(fs.readFileSync(require.resolve('../functions/clock-timeout/index.js'), 'utf8'), sandbox);
  const change = { before: { data: () => ({ status: 'active' }) }, after: { data: () => ({ status: 'completed' }), ref: { update: data => updates.push(data) } } };
  await sandbox.exports.clockTimeoutTournamentMatches(change, { params: { tid: 'cup' }, eventId: 'event' });
  assert.equal(updates.length, 0); assert.equal(events[0].stage, 'match_completed');
  assert.equal(events[0].event_id, 'event');
});
