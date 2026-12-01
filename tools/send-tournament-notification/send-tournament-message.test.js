'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { run } = require('./send-tournament-message');
const { readMessage } = require('./send-tournament-notification');
function fixture() {
  const rows = new Map([
    ['tournaments/cup', { status: 'running', name: 'Cup', matchesDeadline: { toMillis: () => 200000 } }],
    ['tournaments/cup/participants/player', {}],
    ['users/player', { language: 'bn', fcmInstallationId: 'SECRET' }]
  ]);
  const snapshot = path => ({ exists: rows.has(path), get: k => rows.get(path)?.[k] });
  const ref = path => ({ path, get: async () => snapshot(path),
    collection: name => ({ doc: id => ref(`${path}/${name}/${id}`) }) });
  let chain = Promise.resolve();
  const db = { doc: ref, runTransaction: callback => {
    const result = chain.then(async () => {
      const writes = [];
      const output = await callback({
        get: async r => ({ exists: rows.has(r.path), get: k => rows.get(r.path)?.[k] }),
        set: (r, value) => writes.push(() => rows.set(r.path, value))
      });
      writes.forEach(w => w()); return output;
    }); chain = result.catch(() => {}); return result;
  } };
  return { rows, deps: { db, auth: { getUser: async () => ({ disabled: false }) },
    FieldValue: { serverTimestamp: () => 123 }, actor: 'admin', now: () => 100000 },
  options: { env: 'prod', uid: 'player', tournamentId: 'cup',
    message: readMessage(require('node:path').join(__dirname, 'messages/player-tcljjg.bn.json')) } };
}
test('dry-run previews Bengali help-centre message without writes or FCM', async () => {
  const f = fixture();
  f.deps.db.runTransaction = () => { throw Error('Dry-run must not start a transaction'); };
  f.deps.FieldValue = null;
  const result = await run({ ...f.options, dryRun: true }, f.deps);
  assert.equal(f.rows.size, 3); assert.equal(result.status, 'dry_run');
  assert.equal(result.destination, 'help_centre'); assert.equal(result.writes, false);
  assert(result.message.includes('🏆 প্রতিযোগিতার জন্য প্রস্তুত?\n\n'));
  assert(!JSON.stringify(result).includes('SECRET'));
});
test('atomically creates unread support message and audit, no direct FCM, duplicate safe', async () => {
  const f = fixture(); const result = await run(f.options, f.deps);
  const ticket = f.rows.get(`supportTickets/${result.ticketId}`);
  assert.equal(result.status, 'message_created'); assert.equal(result.fcmSubmissionConfirmed, false);
  assert.equal(ticket.userId, 'player'); assert.equal(ticket.type, 'tournament_reminder');
  assert.equal(ticket.supportReplyVersion, 1); assert.equal(ticket.userReadReplyVersion, 0);
  assert.equal(ticket.status, 'resolved'); assert.equal(ticket.latestSupportReply, result.message);
  const msg = f.rows.get(`supportTickets/${result.ticketId}/messages/reminder`);
  assert.equal(msg.authorType, 'support'); assert.equal(msg.message, result.message);
  const again = await run(f.options, f.deps); assert.equal(again.status, 'already_exists');
  assert.equal(f.rows.size, 6);
});
test('concurrent identical commands create one conversation', async () => {
  const f = fixture(); const results = await Promise.all([run(f.options, f.deps), run(f.options, f.deps)]);
  assert.deepEqual(results.map(r => r.status), ['message_created', 'already_exists']);
});
test('unavailable participant, language mismatch, bad FCM, expired cup never write', async () => {
  for (const change of [f => f.rows.delete('tournaments/cup/participants/player'),
    f => f.rows.get('users/player').language = 'en',
    f => f.rows.get('users/player').fcmErrorType = 'NotRegistered',
    f => f.rows.get('tournaments/cup').matchesDeadline = { toMillis: () => 1 }]) {
    const f = fixture(); change(f); const count = f.rows.size;
    await assert.rejects(run(f.options, f.deps)); assert.equal(f.rows.size, count);
  }
});
test('checks current registration again after preview', async () => {
  const f = fixture(); await run({ ...f.options, dryRun: true }, f.deps);
  delete f.rows.get('users/player').fcmInstallationId;
  await assert.rejects(run(f.options, f.deps), /NO_FCM_REGISTRATION/); assert.equal(f.rows.size, 3);
});
test('combined title and body obey support 2000 UTF-16 limit', async () => {
  const f = fixture(); f.options.message = { language: 'bn', title: 'Title', body: 'a'.repeat(1999) };
  await assert.rejects(run(f.options, f.deps), /MESSAGE_TOO_LONG/); assert.equal(f.rows.size, 3);
});
