const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
function fixture({ remaining = 120000, target = true, status = 'pending', blocked = false } = {}) {
  const events = [], messages = [];
  const invitation = { exists: true, get: k => ({ status, expireAt: { toMillis: () => Date.now() + remaining } })[k] };
  const user = { exists: true, get: k => ({ nickname: 'Player', fcmToken: target ? 'synthetic-not-a-token' : null })[k] };
  const db = { doc: path => ({ get: async () => path.includes('/blocks/') ? { exists: blocked } : user }) };
  const f = { firestore: { document: () => ({ onCreate: fn => fn }) }, logger: { info: (event, data) => events.push(data) } };
  const sandbox = { exports: {}, console: { log() {}, error() {} }, Date, require: name => ({
    'firebase-functions/v1': f, 'firebase-admin/app': { initializeApp() {} },
    'firebase-admin/firestore': { getFirestore: () => db },
    'firebase-admin/messaging': { getMessaging: () => ({ send: async m => { messages.push(m); return 'fake-message'; } }) },
    'firebase-admin/database': { getDatabase: () => ({}) },
    './push-observability': { sendTracked: async ({ messaging, message }) => messaging.send(message) },
  })[name] };
  vm.runInNewContext(fs.readFileSync(require.resolve('../functions/send-invite-notification/sendInviteNotification.js'), 'utf8'), sandbox);
  return { events, messages, run: () => sandbox.exports.sendInviteNotification({ data: () => ({ from: 'a', to: 'b', tournamentId: 'cup' }), ref: { get: async () => invitation } }, { params: { inviteId: 'invite' } }) };
}
test('FCM TTL is remaining validity, never longer than three minutes including legacy deadlines', async () => {
  for (const remaining of [1000, 120000, 180000, 300000, 900000]) {
    const f = fixture({ remaining }); await f.run();
    assert.equal(f.messages.length, 1);
    assert.ok(f.messages[0].android.ttl > 0 && f.messages[0].android.ttl <= Math.min(180000, remaining));
    assert.equal(f.messages[0].data.inviteId, 'invite');
    assert.equal(f.events.at(-1).stage, 'fcm_submitted');
    assert.equal(f.events.at(-1).outcome, 'success');
    assert.equal(f.events.at(-1).deviceDeliveryConfirmed, undefined);
  }
});
test('expired, cancelled, blocked and missing push registration never send', async () => {
  for (const options of [{ remaining: -1 }, { status: 'cancelled' }, { blocked: true }, { target: false }]) {
    const f = fixture(options); await f.run(); assert.equal(f.messages.length, 0);
  }
});
