'use strict';
const { test, before, beforeEach, after } = require('node:test');
const assert = require('node:assert/strict');
const { initializeApp, deleteApp } = require('firebase-admin/app');
const { getFirestore, Timestamp, FieldValue } = require('firebase-admin/firestore');
const { probeUser, createSummary, INACTIVITY_MS, REASON } = require('./verification');
const { lastActivityMillis } = require('./activity');
const { generateRoundRobin } = require('../start-tournament/round-robin');
const fs = require('node:fs');
const vm = require('node:vm');
if (!/^127\.0\.0\.1:\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST || '')) throw Error('LOCAL_EMULATOR_REQUIRED');
const projectId = 'demo-soccer-inactive-fcm';
let app, db;
before(() => { app = initializeApp({ projectId }, 'inactive-fcm-test'); db = getFirestore(app); });
beforeEach(async () => {
  const r = await fetch(`http://${process.env.FIRESTORE_EMULATOR_HOST}/emulator/v1/projects/${projectId}/databases/(default)/documents`, { method: 'DELETE' });
  assert.ok(r.ok);
});
after(async () => { await db.terminate(); await deleteApp(app); });

async function fixture(options = {}) {
  let time = Date.parse('2026-12-20T12:00:00Z');
  const old = time - (options.hours ?? 25) * 3600000;
  const user = { uid: 'player', providerData: [], metadata: {
    creationTime: new Date(old).toISOString(), lastSignInTime: new Date(old).toISOString() } };
  Object.assign(user, options.user);
  let presence = { state: 'offline', last_heartbeat: old, ...options.presence };
  const profile = { method: 'anonymous', nickname: 'Player', fcmInstallationId: 'fake-fid',
    appVariants: { [options.flavour || 'global']: { lastSeenAt: Timestamp.fromMillis(old) } }, ...options.profile };
  await db.doc('users/player').set(profile);
  await db.doc('tournaments/cup').set({ status: 'registering', format: 'RoundRobin',
    registrationDeadline: Timestamp.fromMillis(time + 60000), participantsCount: 2,
    maxParticipants: 10, visibleInFlavours: [options.flavour || 'global'] });
  await db.doc('tournaments/cup/participants/player').set({ joinedAt: Timestamp.fromMillis(old),
    regulation: 'accepted', eligibilityConfirmation: { ageConfirmed: true, termsAccepted: true } });
  await db.doc('tournaments/cup/participants/opponent').set({ joinedAt: Timestamp.fromMillis(old) });
  let authReads = 0, presenceReads = 0, sends = 0;
  const deps = { db, FieldValue, now: () => time, logger: { info() {}, error() {} },
    auth: { getUser: async () => { authReads++; await options.onAuth?.(authReads, f); return structuredClone(user); } },
    rtdb: { ref: () => ({ get: async () => { presenceReads++; if (options.failPresence) throw Error('read failed');
      await options.onPresence?.(presenceReads, f); return { val: () => structuredClone(presence) }; },
      transaction: async fn => {
        const next = fn(structuredClone(presence));
        if (next !== undefined) presence = next;
        return { committed: next !== undefined, snapshot: { exists: () => presence !== null } };
      } }) },
    messaging: { send: async payload => { sends++; assert.equal(payload.data.purpose, 'fcm_registration_probe');
      await options.onProbe?.(f);
      if (options.accepted) return 'synthetic-message-id';
      throw Object.assign(Error('MUST_NOT_LOG_fake-fid'), { code: options.code || 'messaging/installation-id-not-registered' });
    } } };
  const f = { deps, user, old, summary: createSummary(), setTime: value => { time = value; },
    presence: () => presence, setPresence: value => { presence = value; },
    sends: () => sends, time: () => time,
    run: () => probeUser(structuredClone(user), deps, f.summary),
    participant: () => db.doc('tournaments/cup/participants/player').get(),
    tournament: () => db.doc('tournaments/cup').get(),
    audits: () => db.collection('tournamentParticipantWithdrawals').get() };
  return f;
}
const preserved = async f => { assert.equal((await f.participant()).exists, true); assert.equal((await f.audits()).size, 0); };

test('activity uses maximum Auth creation/sign-in/refresh, RTDB fields, terms and both market variants', () => {
  const old = '2026-12-01T00:00:00Z', latest = Date.parse('2026-12-20T00:00:00Z');
  const cases = [
    [{ metadata: { creationTime: latest } }, {}, {}],
    [{ metadata: { creationTime: old, lastSignInTime: latest } }, {}, {}],
    [{ metadata: { lastRefreshTime: latest } }, {}, {}],
    [{}, { termsAcceptanceDate: Timestamp.fromMillis(latest) }, {}],
    [{}, { appVariants: { global: { lastSeenAt: latest }, bangladesh: { lastSeenAt: old } } }, {}],
    [{}, { appVariants: { bangladesh: { lastSeenAt: latest } } }, {}],
    [{}, {}, { last_heartbeat: latest }], [{}, {}, { last_activity_at: latest }]
  ];
  for (const [u, p, s] of cases) assert.equal(lastActivityMillis(u, p, s), latest);
});
test('23 hours preserved without probe', async () => { const f = await fixture({ hours: 23 }); await f.run(); await preserved(f); assert.equal(f.sends(), 0); });
for (const flavour of ['global', 'bangladesh']) {
  test(`${flavour}: definitive NotRegistered after 24h withdraws atomically and preserves acceptance history`, async () => {
    const f = await fixture({ flavour, hours: 24 }); await f.run();
    assert.equal((await f.participant()).exists, false);
    assert.equal((await f.tournament()).get('participantsCount'), 1);
    const a = (await f.audits()).docs[0].data();
    assert.equal(a.reason, REASON); assert.equal(a.registration.regulation, 'accepted');
    assert.equal(a.registration.eligibilityConfirmation.ageConfirmed, true);
    assert.equal(f.presence().last_activity_at, f.old); assert.equal(f.presence().last_heartbeat, 0);
    assert.equal(f.summary.tournamentRegistrationsRemoved, 1);
    assert.equal((await db.doc('users/player').get()).exists, true);
  });
}
test('accepted probe preserves participant and registration', async () => { const f = await fixture({ accepted: true }); await f.run(); await preserved(f); assert.equal(f.summary.probesAcceptedByFcm, 1); });
test('missing registration without durable confirmed failure never withdraws', async () => {
  const f = await fixture({ profile: { fcmInstallationId: null, fcmErrorType: 'NotRegistered' } }); await f.run(); await preserved(f); assert.equal(f.sends(), 0);
});
for (const code of ['messaging/server-unavailable', 'messaging/internal-error', 'messaging/invalid-registration-token']) {
  test(`${code} does not withdraw`, async () => { const f = await fixture({ code }); await f.run(); await preserved(f); });
}
for (const providerId of ['google.com', 'facebook.com', 'password']) {
  test(`${providerId} Auth account remains registered despite NotRegistered`, async () => {
    const f = await fixture({ user: { providerData: [{ providerId }] } }); await f.run(); await preserved(f);
  });
}
test('email/phone account without providerData entries is not anonymous', async () => {
  const f = await fixture({ user: { email: 'synthetic@example.invalid' } }); await f.run(); await preserved(f);
});
test('new heartbeat during probe protects membership and history', async () => {
  const f = await fixture({ onProbe: f => f.setPresence({ state: 'online', last_heartbeat: f.time() }) });
  await f.run(); await preserved(f); assert.equal(f.presence().state, 'online'); assert.equal(f.summary.withdrawalsSkippedRenewedActivity, 1);
});
test('linking during probe protects membership', async () => {
  const f = await fixture({ onProbe: f => { f.user.providerData = [{ providerId: 'google.com' }]; } }); await f.run(); await preserved(f);
});
test('linking at final withdrawal Auth read protects membership', async () => {
  const f = await fixture({ onAuth: (n, f) => { if (n === 3) f.user.providerData = [{ providerId: 'facebook.com' }]; } });
  await f.run(); await preserved(f); assert.equal(f.summary.withdrawalsSkippedLinkedOrRestored, 1);
});
test('new activity at final withdrawal RTDB read protects membership', async () => {
  const f = await fixture({ onPresence: (n, f) => { if (n === 3) f.setPresence({ state: 'offline', last_activity_at: f.time() }); } });
  await f.run(); await preserved(f); assert.equal(f.summary.withdrawalsSkippedRenewedActivity, 1);
});
test('replacement FCM identifier during probe is not cleared or withdrawn', async () => {
  const f = await fixture({ onProbe: async () => db.doc('users/player').update({ fcmInstallationId: 'replacement' }) });
  await f.run(); await preserved(f); assert.equal((await db.doc('users/player').get()).get('fcmInstallationId'), 'replacement');
});
test('remaining legacy registration prevents withdrawal and presence invalidation', async () => {
  const f = await fixture({ profile: { fcmToken: 'legacy-target' } }); await f.run(); await preserved(f); assert.equal(f.presence().last_heartbeat, f.old);
});
test('profile activity updated during probe prevents withdrawal', async () => {
  const f = await fixture({ onProbe: async f => db.doc('users/player').update({ 'appVariants.bangladesh.lastSeenAt': Timestamp.fromMillis(f.time()) }) });
  await f.run(); await preserved(f);
});
for (const status of ['running', 'completed', 'cancelled']) {
  test(`${status} tournament remains untouched`, async () => { const f = await fixture(); await db.doc('tournaments/cup').update({ status }); await f.run(); await preserved(f); });
}
test('passed deadline or generated fixture preserves membership', async () => {
  for (const kind of ['deadline', 'fixture']) {
    const f = await fixture();
    if (kind === 'deadline') await db.doc('tournaments/cup').update({ registrationDeadline: Timestamp.fromMillis(f.time()) });
    else await db.doc('tournaments/cup/matches/existing').set({ status: 'scheduled' });
    await f.run(); await preserved(f);
  }
});
test('deadline crossed during verification protects member and permits consistent start', async () => {
  const f = await fixture({ onAuth: (n, f) => { if (n === 3) f.setTime(f.time() + 60000); } });
  await f.run(); await preserved(f);
  assert.equal(await generateRoundRobin(db, db.doc('tournaments/cup'), { now: () => Timestamp.fromMillis(f.time()) }), true);
  assert.equal((await db.collection('tournaments/cup/matches').get()).size, 1);
});
test('repeat execution does not duplicate audit or decrement count; returning member can rejoin', async () => {
  const f = await fixture(); await f.run(); await f.run();
  assert.equal((await f.audits()).size, 1); assert.equal((await f.tournament()).get('participantsCount'), 1);
  // Execute the actual existing join callable against the emulator.
  // SDK requires native-realm Promise from the transaction callback.
  const callableDb = { doc: p => db.doc(p), collection: p => db.collection(p),
    runTransaction: fn => db.runTransaction(tx => Promise.resolve(fn(tx))) };
  const admin = { initializeApp() {}, firestore: Object.assign(() => callableDb, { FieldValue }) };
  const functions = { https: { onCall: fn => fn, HttpsError: class extends Error {} } };
  const sandbox = { exports: {}, require: name => name === 'firebase-admin' ? admin
    : name === 'firebase-functions' ? functions : require('../join-tournament/eligibility') };
  vm.runInNewContext(fs.readFileSync(require.resolve('../join-tournament/index'), 'utf8'), sandbox);
  await sandbox.exports.joinTournament({ tournamentId: 'cup', regulation: 'accepted' }, { auth: { uid: 'player' } });
  f.setPresence({ state: 'online', last_heartbeat: f.time() });
  await f.run(); assert.equal((await f.participant()).exists, true);
  assert.equal((await f.tournament()).get('participantsCount'), 2);
});
test('interrupted withdrawal resumes from durable probe proof without another FCM send', async () => {
  let fail = true;
  const f = await fixture({ onAuth: n => { if (n === 3 && fail) throw Error('temporary Auth read failure'); } });
  await f.run(); await preserved(f); assert.equal(f.summary.processingErrors, 1);
  fail = false; await f.run();
  assert.equal((await f.participant()).exists, false); assert.equal(f.sends(), 1);
  assert.equal((await f.audits()).size, 1);
});
test('new FCM registration after invalidation but before withdrawal protects member', async () => {
  const f = await fixture({ onPresence: async n => {
    if (n === 2) await db.doc('users/player').update({ fcmToken: 'replacement-legacy' });
  } });
  await f.run(); await preserved(f);
});
test('Auth last refresh newer than sign-in prevents probe', async () => {
  const f = await fixture(); f.user.metadata.lastRefreshTime = new Date(f.time()).toISOString();
  await f.run(); await preserved(f); assert.equal(f.sends(), 0);
});
test('legacy token NotRegistered follows same withdrawal policy', async () => {
  const f = await fixture({ profile: { fcmInstallationId: null, fcmToken: 'legacy' }, code: 'messaging/registration-token-not-registered' });
  await f.run(); assert.equal((await f.participant()).exists, false);
});
test('failed RTDB read and unknown activity do not probe or withdraw', async () => {
  const f = await fixture({ failPresence: true }); await f.run(); await preserved(f); assert.equal(f.summary.processingErrors, 1);
  const unknown = await fixture({ user: { metadata: {} }, profile: { appVariants: {} }, presence: { last_heartbeat: 0 } });
  await unknown.run(); await preserved(unknown); assert.equal(unknown.sends(), 0);
});
test('concurrent withdrawals are idempotent and subsequent start uses surviving participants only', async () => {
  const f = await fixture(); await Promise.all([f.run(), f.run()]);
  assert.equal((await f.tournament()).get('participantsCount'), 1); assert.equal((await f.audits()).size, 1);
  f.setTime(f.time() + 60000);
  const results = await Promise.all([1, 2].map(() => generateRoundRobin(db, db.doc('tournaments/cup'), { now: () => Timestamp.fromMillis(f.time()) })));
  assert.equal(results.filter(Boolean).length, 1);
  assert.equal((await db.collection('tournaments/cup/matches').get()).size, 0);
  assert.equal((await f.tournament()).get('status'), 'running');
});
test('simultaneous start and withdrawal at registration deadline preserve consistent fixtures', async () => {
  const f = await fixture(); f.setTime(f.time() + 60000);
  await Promise.all([f.run(), generateRoundRobin(db, db.doc('tournaments/cup'), { now: () => Timestamp.fromMillis(f.time()) })]);
  assert.equal((await f.participant()).exists, true);
  assert.equal((await f.tournament()).get('participantsCount'), 2);
  const matches = await db.collection('tournaments/cup/matches').get();
  assert.equal(matches.size, 1); assert.equal(matches.docs[0].get('player1'), 'player');
});
