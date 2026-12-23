const { test, before, beforeEach, after } = require('node:test');
const assert = require('node:assert/strict');
const { handlers } = require('./lifecycle');
const enabled = /^127\.0\.0\.1:\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST || '');
let app, db, api, Timestamp;
const projectId = 'demo-soccer-invitations';
const context = uid => ({ auth: { uid } });
const payload = { toUid: 'b', tournamentId: 'cup', matchPath: 'tournaments/cup/matches/m' };
class HttpsError extends Error { constructor(code, message, details) { super(message); this.code = code; this.details = details; } }
before(async () => {
  if (!enabled) return;
  const { initializeApp } = require('firebase-admin/app');
  const store = require('firebase-admin/firestore'); Timestamp = store.Timestamp;
  app = initializeApp({ projectId }, 'invitation-integration'); db = store.getFirestore(app);
  api = handlers({ db, readPresence: async () => ({state: "online"}), Timestamp, FieldValue: store.FieldValue, HttpsError });
});
beforeEach(async () => {
  if (!enabled) return;
  // Only an explicitly configured loopback emulator and fixed demo project.
  const response = await fetch(`http://${process.env.FIRESTORE_EMULATOR_HOST}/emulator/v1/projects/${projectId}/databases/(default)/documents`, { method: 'DELETE' });
  assert.equal(response.ok, true);
  await Promise.all(['a', 'b', 'c'].map(uid => db.doc(`users/${uid}`).set({})));
  await db.doc('tournaments/cup').set({ status: 'running', matchesDeadline: Timestamp.fromMillis(Date.now() + 3600000) });
  await Promise.all(['a', 'b'].map(uid => db.doc(`tournaments/cup/participants/${uid}`).set({ regulation: 'accepted' })));
  await db.doc(payload.matchPath).set({ status: 'scheduled', player0: 'a', player1: 'b' });
});
after(async () => { if (app) await require('firebase-admin/app').deleteApp(app); });

test('real Firestore concurrent sends create one pending invite', { skip: !enabled }, async () => {
  const before = Date.now();
  const results = await Promise.all(Array.from({ length: 5 }, () => api.create(payload, context('a'))));
  assert.equal(new Set(results.map(r => r.inviteId)).size, 1);
  assert.equal((await db.collection('invitations').get()).size, 1);
  const invite = await db.doc('invitations/' + results[0].inviteId).get();
  assert.ok(invite.get('expireAt').toMillis() >= before + 180000);
  assert.ok(invite.get('expireAt').toMillis() <= Date.now() + 180000);
});

test('real Firestore rejects acceptance exactly at three minutes for friendly and tournament invites', { skip: !enabled }, async () => {
  let time = Date.now();
  const controlled = handlers({ db, readPresence: async () => ({ state: 'online' }),
    Timestamp: { now: () => Timestamp.fromMillis(time), fromMillis: n => Timestamp.fromMillis(n) },
    FieldValue: require('firebase-admin/firestore').FieldValue, HttpsError });
  for (const data of [{ toUid: 'b' }, payload]) {
    const created = await controlled.create(data, context('a'));
    const ref = db.doc('invitations/' + created.inviteId);
    assert.equal((await ref.get()).get('expireAt').toMillis(), time + 180000);
    time += 179999;
    await assert.rejects(controlled.expire({ invitationId: created.inviteId }, context('a')), e => e.details.reason === 'not_expired');
    time++;
    await assert.rejects(controlled.accept({ invitationId: created.inviteId }, context('b')), e => e.details.reason === 'invitation_expired');
    await controlled.expire({ invitationId: created.inviteId }, context('a'));
    assert.equal((await ref.get()).get('status'), 'expired');
  }
});
test('real Firestore simultaneous acceptance creates one move and never resets an active game', { skip: !enabled }, async () => {
  const created = await api.create(payload, context('a'));
  const input = { invitationId: created.inviteId };
  const results = await Promise.all([api.accept(input, context('b')), api.accept(input, context('b'))]);
  assert.equal(results[0].matchPath, results[1].matchPath);
  assert.equal((await db.doc(payload.matchPath).collection('moves').get()).size, 1);
  await db.doc(payload.matchPath).update({ remainingTime0: 19, turn: 1 });
  await api.accept(input, context('b'));
  assert.equal((await db.doc(payload.matchPath).get()).get('remainingTime0'), 19);
  await assert.rejects(api.create(payload, context('a')), error => error.details.reason === 'match_already_active');
});
test('real Firestore accept versus cancel is one atomic transition', { skip: !enabled }, async () => {
  const created = await api.create(payload, context('a'));
  await Promise.allSettled([api.accept({ invitationId: created.inviteId }, context('b')),
    api.cancel({ invitationId: created.inviteId, source: 'button' }, context('a'))]);
  const invite = (await db.doc('invitations/' + created.inviteId).get()).data();
  const match = (await db.doc(payload.matchPath).get()).data();
  assert.ok(['accepted', 'cancelled'].includes(invite.status));
  assert.equal(match.status, invite.status === 'accepted' ? 'active' : 'scheduled');
});
test('real Firestore expiry cannot beat valid acceptance or expire early', { skip: !enabled }, async () => {
  const created = await api.create(payload, context('a')), input = { invitationId: created.inviteId };
  await assert.rejects(api.expire(input, context('a')), e => e.details.reason === 'not_expired');
  await Promise.allSettled([api.accept(input, context('b')), api.expire(input, context('a'))]);
  assert.equal((await db.doc('invitations/' + created.inviteId).get()).get('status'), 'accepted');
});
test('real Firestore expired invitations reject acceptance and preserve match data', { skip: !enabled }, async () => {
  const created = await api.create(payload, context('a')), input = { invitationId: created.inviteId };
  await db.doc('invitations/' + created.inviteId).update({ expireAt: Timestamp.fromMillis(Date.now() - 1) });
  await Promise.allSettled([api.accept(input, context('b')), api.expire(input, context('a'))]);
  assert.equal((await db.doc('invitations/' + created.inviteId).get()).get('status'), 'expired');
  assert.equal((await db.doc(payload.matchPath).get()).get('status'), 'scheduled');
});
