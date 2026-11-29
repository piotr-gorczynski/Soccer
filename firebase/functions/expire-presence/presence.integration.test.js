'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { expireUser } = require('./presence');

test('real RTDB cold-cache transaction retries instead of silently aborting', {
  skip: !process.env.FIREBASE_DATABASE_EMULATOR_HOST
}, async () => {
  // Never use credentials or a production database in this integration test.
  const admin = require('../../../tools/create-tournament/node_modules/firebase-admin');
  const databaseURL = 'https://demo-presence-default-rtdb.firebaseio.com';
  const writer = admin.initializeApp({ projectId: 'demo-presence', databaseURL }, 'presence-writer');
  const now = Date.now();
  const old = now - 1_800_000;
  const statuses = {
    missing: { state: 'offline', last_heartbeat: old },
    restored: { state: 'offline', last_heartbeat: 0, last_activity_at: old,
      offline_reason: 'missing_push_target', offline_marked_at: now - 1000 },
    fresh: { state: 'online', last_heartbeat: old },
    removed: { state: 'offline', last_heartbeat: old }
  };
  try {
    await writer.database().ref('status').set(statuses);
    for (const uid of Object.keys(statuses)) {
      const reader = admin.initializeApp({ projectId: 'demo-presence', databaseURL }, `presence-${uid}`);
      try {
        // Reproduce the deployed scheduler: read parent once, then transact child.
        const observed = (await reader.database().ref('status').once('value')).child(uid).val();
        if (uid === 'fresh') await writer.database().ref(`status/${uid}`).update({ last_heartbeat: now });
        if (uid === 'removed') await writer.database().ref(`status/${uid}`).remove();
        const inputs = [];
        const rtdb = { ref: path => ({ transaction: update => reader.database().ref(path).transaction(current => {
          inputs.push(current);
          return update(current);
        }) }) };
        const firestore = { collection: () => ({ doc: () => ({ get: async () => ({
          exists: true, get: key => uid === 'restored' && key === 'fcmToken' ? 'test-target' : undefined
        }) }) }) };
        const changed = await expireUser({ uid, observed, now, firestore, rtdb });
        assert.equal(inputs[0], null, 'must exercise actual empty SDK cache');
        const actual = (await writer.database().ref(`status/${uid}`).get()).val();
        if (uid === 'missing') {
          assert.equal(changed, true);
          assert.equal(actual.last_heartbeat, 0);
          assert.equal(actual.last_activity_at, old);
          assert.equal(actual.offline_reason, 'missing_push_target');
        } else if (uid === 'restored') {
          assert.equal(changed, true);
          assert.equal(actual.last_heartbeat, old);
          assert.equal(actual.offline_reason, undefined);
        } else if (uid === 'fresh') {
          assert.equal(changed, false);
          assert.equal(actual.last_heartbeat, now);
          assert.equal(actual.state, 'online');
        } else {
          assert.equal(changed, false);
          assert.equal(actual, null);
        }
      } finally { await reader.delete(); }
    }
  } finally {
    await writer.database().ref('status').remove();
    await writer.delete();
  }
});
