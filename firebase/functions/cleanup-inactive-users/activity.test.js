'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

const now = Date.UTC(2026, 11, 8);
const days30 = 30 * 86400000;
const old = now - days30 - 1000;
const iso = ms => new Date(ms).toISOString();

// Execute the actual scheduled handler with fake services: no credentials,
// Firebase initialization, real account deletion or network access.
function fixture({ registered = false, profile = {}, status = {}, metadata = {},
  missingProfile = false, linked = false, onRelations, failPresence = false,
  failPresenceAt = 0 } = {}) {
  const user = { uid: 'synthetic', providerData: registered ? [{ providerId: 'google.com' }] : [],
    metadata: { creationTime: iso(old), lastSignInTime: iso(old), ...metadata } };
  const p = { nickname: 'Player', method: registered ? 'google' : 'anonymous',
    termsAccepted: true, fcmErrorType: 'NotRegistered', ...profile };
  let presence = { state: 'offline', last_heartbeat: 0, ...status };
  let deleted = 0, writes = 0, presenceReads = 0;
  const auth = { listUsers: async () => ({ users: [user] }), getUser: async () => user,
    deleteUser: async () => { deleted++; } };
  const query = name => ({ where: () => query(name),
    get: async () => {
      if (name === 'tournaments') {
        if (onRelations) presence = onRelations(presence);
        return { docs: linked ? [{ ref: { collection: () => ({ doc: () => ({
          get: async () => ({ exists: true }) }) }) } }] : [] };
      }
      return { empty: true, size: 0, docs: [] };
    },
    doc: () => ({ get: async () => ({ exists: !missingProfile, data: () => p }) }) });
  const db = { collection: query, collectionGroup: query };
  const ref = () => ({ get: async () => {
    presenceReads++;
    if (failPresence || presenceReads === failPresenceAt) throw new Error('unavailable');
    return { val: () => presence };
  }, child: ref, set: async () => { writes++; }, update: async () => { writes++; } });
  const admin = { initializeApp: () => {}, auth: () => auth,
    firestore: () => db, database: () => ({ ref }) };
  const chain = { region: () => chain, runWith: () => chain,
    schedule: () => chain, timeZone: () => chain, onRun: handler => handler };
  chain.pubsub = chain;
  const sandbox = { exports: {}, Date: class extends Date { static now() { return now; } },
    console: { log: () => {}, error: () => {} },
    require: name => name === 'firebase-admin' ? admin : name === 'firebase-functions' ? chain
      : require(name) };
  vm.runInNewContext(fs.readFileSync(path.join(__dirname, 'index.js'), 'utf8'), sandbox);
  return { run: () => sandbox.exports.cleanupInactiveUsers({}),
    get deleted() { return deleted; }, get writes() { return writes; } };
}

test('named anonymous and registered accounts with recent RTDB activity are untouched', async () => {
  for (const registered of [false, true]) {
    for (const status of [{ last_activity_at: now }, { last_heartbeat: now }, { state: 'online' }]) {
      const f = fixture({ registered, status });
      await f.run(); assert.equal(f.deleted, 0); assert.equal(f.writes, 0);
    }
  }
});

test('recent app-variant activity, Terms acceptance and Auth timestamps protect named accounts', async () => {
  for (const options of [
    { profile: { appVariants: { bangladesh: { lastSeenAt: { toMillis: () => now } } } } },
    { profile: { appVariants: { global: { lastSeenAt: { toMillis: () => now } } } } },
    { profile: { termsAcceptanceDate: { toMillis: () => now } } },
    ...['lastRefreshTime', 'lastSignInTime', 'creationTime'].map(key => ({ metadata: { [key]: iso(now) } }))
  ]) {
    const f = fixture(options); await f.run();
    assert.equal(f.deleted, 0); assert.equal(f.writes, 0);
  }
});

test('strictly more than 30 days is required; offline marking does not extend activity', async () => {
  for (const timestamp of [now, now - days30, now - days30 + 1]) {
    const f = fixture({ status: { last_activity_at: timestamp } });
    await f.run(); assert.equal(f.deleted, 0);
  }
  const f = fixture({ status: { last_activity_at: old, offline_marked_at: now } });
  await f.run(); assert.equal(f.deleted, 1);
});

test('old named anonymous accounts retain NotRegistered and relationship requirements', async () => {
  const oldGuest = fixture(); await oldGuest.run(); assert.equal(oldGuest.deleted, 1);
  const linked = fixture({ linked: true }); await linked.run();
  assert.equal(linked.deleted, 0); assert.equal(linked.writes, 0);
  const validPush = fixture({ profile: { fcmErrorType: null } }); await validPush.run();
  assert.equal(validPush.deleted, 0); assert.equal(validPush.writes, 0);
  const registered = fixture({ registered: true }); await registered.run();
  assert.equal(registered.deleted, 0); assert.equal(registered.writes, 0);
});

test('return during relationship scans prevents both deletion and forced offline', async () => {
  for (const linked of [false, true]) {
    for (const change of [{ last_activity_at: now }, { last_heartbeat: now }, { state: 'online' }]) {
      const f = fixture({ linked, onRelations: current => ({ ...current, ...change }) });
      await f.run(); assert.equal(f.deleted, 0); assert.equal(f.writes, 0);
    }
  }
});

test('missing profile still respects recent activity; read errors never fall back to sign-in age', async () => {
  for (const options of [
    { missingProfile: true, registered: true, status: { last_activity_at: now } },
    { registered: true, failPresence: true }, { failPresence: true },
    { registered: true, profile: { termsAccepted: false }, failPresenceAt: 2 },
    { profile: { accountDeleted: true } }, { status: { accountDeleted: true } },
    { metadata: { creationTime: undefined, lastSignInTime: undefined } }
  ]) {
    const f = fixture(options); await f.run();
    assert.equal(f.deleted, 0); assert.equal(f.writes, 0);
  }
});
