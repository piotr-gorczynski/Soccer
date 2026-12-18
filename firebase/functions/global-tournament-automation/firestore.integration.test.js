'use strict';
const { test, before, beforeEach, after } = require('node:test');
const assert = require('node:assert/strict');
const { initializeApp, deleteApp } = require('firebase-admin/app');
const { getFirestore, Timestamp, FieldValue } = require('firebase-admin/firestore');
const { run, successorId } = require('./automation');
if (!/^127\.0\.0\.1:\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST || '')) throw Error('LOCAL_EMULATOR_REQUIRED');
const projectId = 'demo-soccer-global-automation';
let app, db, calls;
const clock = () => Date.parse('2026-12-18T08:00:00Z');
const stamp = text => Timestamp.fromDate(new Date(text));
const base = () => ({ name: '🎆 Midnight Madness Cup', visibleInFlavours: ['global'], regulation: 'rules',
  status: 'registering', format: 'RoundRobin', maxParticipants: 10, participantsCount: 0, prizePool: { enabled: false },
  registrationDeadline: stamp('2026-12-19T22:59:00Z'), matchesDeadline: stamp('2027-01-02T22:59:00Z') });
const generate = async () => { calls++; return { name: '⚽ Aurora Tactics Cup', model: 'fake-unit-model' }; };
const execute = overrides => run({ db, Timestamp, FieldValue, now: clock, generateTitle: generate, revision: 'test-revision', ...overrides });
before(() => { app = initializeApp({ projectId }, 'global-automation-test'); db = getFirestore(app); });
beforeEach(async () => {
  const response = await fetch(`http://${process.env.FIRESTORE_EMULATOR_HOST}/emulator/v1/projects/${projectId}/databases/(default)/documents`, { method: 'DELETE' });
  assert.equal(response.ok, true); calls = 0;
  await db.doc('settings/globalTournamentAutomation').set({ enabled: true, anchorTournamentId: 'cup', maxParticipants: 10, matchDurationDays: 7, timeZone: 'Europe/Warsaw' });
  await db.doc('regulations/rules').set({ status: 'active' });
  await db.doc('tournaments/cup').set(base());
});
after(async () => { if (app) await deleteApp(app); });
test('creates complete compatible document, advances anchor, repeat creates nothing', async () => {
  assert.equal((await execute()).status, 'created');
  const n = (await db.doc(`tournaments/${successorId('cup')}`).get()).data();
  assert.equal(n.registrationDeadline.toMillis(), base().matchesDeadline.toMillis());
  assert.equal(n.matchesDeadline.toMillis() - n.registrationDeadline.toMillis(), 7 * 86400000);
  assert.equal(n.status, 'registering'); assert.equal(n.participantsCount, 0); assert.deepEqual(n.prizePool, { enabled: false });
  assert.deepEqual(n.visibleInFlavours, ['global']);
  assert.equal((await execute()).status, 'not_due'); assert.equal(calls, 1);
  assert.equal((await db.collection('tournaments').get()).size, 2);
  const { projectGlobalTournament } = require('../tournament-promotion/promotion');
  assert.ok(projectGlobalTournament(successorId('cup'), n, clock()));
});
test('concurrent scheduled calls create exactly one tournament and one AI call', async () => {
  const results = await Promise.all(Array.from({ length: 5 }, () => execute()));
  assert.equal(results.filter(r => r.status === 'created').length, 1); assert.equal(calls, 1);
  assert.equal((await db.collection('tournaments').get()).size, 2);
});
test('manual successor present before call is adopted without AI', async () => {
  await db.doc('tournaments/manual').set({ ...base(), registrationDeadline: base().matchesDeadline, matchesDeadline: stamp('2027-01-09T22:59:00Z') });
  assert.equal((await execute()).status, 'adopted'); assert.equal(calls, 0);
  assert.equal((await db.doc('settings/globalTournamentAutomation').get()).get('anchorTournamentId'), 'manual');
});
test('manual successor created while AI runs is adopted, not duplicated', async () => {
  const result = await execute({ generateTitle: async () => {
    await db.doc('tournaments/manual').set({ ...base(), registrationDeadline: base().matchesDeadline, matchesDeadline: stamp('2027-01-09T22:59:00Z') });
    return generate();
  } });
  assert.equal(result.status, 'adopted'); assert.equal((await db.collection('tournaments').get()).size, 2);
});
test('AI failure releases lease and next run can recover; no static fallback', async () => {
  await assert.rejects(execute({ generateTitle: async () => { throw Error('AI_TITLE_FAILED'); } }));
  assert.equal((await db.collection('tournaments').get()).size, 1);
  assert.equal((await execute()).status, 'created');
});
test('stale lease is recoverable and active lease suppresses AI', async () => {
  const ref = db.doc(`globalTournamentAutomationRuns/${successorId('cup')}`);
  await ref.set({ leaseUntil: Timestamp.fromMillis(clock() + 1000), leaseId: 'other', status: 'generating' });
  assert.equal((await execute()).status, 'busy'); assert.equal(calls, 0);
  await ref.update({ leaseUntil: Timestamp.fromMillis(clock() - 1) });
  assert.equal((await execute()).status, 'created');
});
test('disabled, not due, expired and BD paths perform no AI or tournament writes', async () => {
  await db.doc('settings/globalTournamentAutomation').update({ enabled: false });
  assert.equal((await execute()).status, 'disabled');
  await db.doc('settings/globalTournamentAutomation').update({ enabled: true });
  assert.equal((await execute({ now: () => Date.parse('2026-12-17T08:00:00Z') })).status, 'not_due');
  assert.equal((await execute({ now: () => Date.parse('2027-01-03T08:00:00Z') })).status, 'expired');
  await db.doc('tournaments/cup').update({ visibleInFlavours: ['bangladesh'] });
  await assert.rejects(execute(), /INVALID_PREDECESSOR/); assert.equal(calls, 0);
  assert.equal((await db.collection('tournaments').get()).size, 1);
});
test('inactive regulation and changed deadline during generation prevent creation', async () => {
  await db.doc('regulations/rules').update({ status: 'inactive' });
  await assert.rejects(execute(), /INVALID_REGULATION/); assert.equal(calls, 0);
  await db.doc('regulations/rules').update({ status: 'active' });
  await assert.rejects(execute({ generateTitle: async () => {
    await db.doc('tournaments/cup').update({ matchesDeadline: stamp('2027-01-03T22:59:00Z') });
    return generate();
  } }), /CONTEXT_CHANGED/);
  assert.equal((await db.collection('tournaments').get()).size, 1);
});
test('ambiguous manual successors block creation; deterministic occupied ID is never overwritten', async () => {
  await db.doc(`tournaments/${successorId('cup')}`).set({ name: 'occupied' });
  await assert.rejects(execute(), /SUCCESSOR_STATE_CONFLICT/);
  assert.equal((await db.doc(`tournaments/${successorId('cup')}`).get()).get('name'), 'occupied');
});
test('settings changed during AI prevent publication using stale policy', async () => {
  await assert.rejects(execute({ generateTitle: async () => {
    await db.doc('settings/globalTournamentAutomation').update({ maxParticipants: 20 });
    return generate();
  } }), /CONTEXT_CHANGED/);
  assert.equal((await db.collection('tournaments').get()).size, 1);
});
test('bootstrap preserves configured state and refuses a missing or BD anchor', async () => {
  const { bootstrap } = require('./bootstrap');
  assert.equal((await bootstrap(db, 'different', false)).status, 'preserved_existing_settings');
  assert.equal((await db.doc('settings/globalTournamentAutomation').get()).get('enabled'), true);
  await db.doc('settings/globalTournamentAutomation').delete();
  await assert.rejects(bootstrap(db, 'missing'), /INVALID_PREDECESSOR/);
  await db.doc('tournaments/bd').set({ ...base(), visibleInFlavours: ['bangladesh'] });
  await assert.rejects(bootstrap(db, 'bd'), /INVALID_PREDECESSOR/);
});
test('default Firestore rules deny unauthenticated writes to automation state', async () => {
  for (const resource of ['globalTournamentAutomationRuns/hack', 'settings/globalTournamentAutomation']) {
    const response = await fetch(`http://${process.env.FIRESTORE_EMULATOR_HOST}/v1/projects/${projectId}/databases/(default)/documents/${resource}`, {
      method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ fields: { enabled: { booleanValue: true } } })
    });
    assert.equal(response.status, 403);
  }
});
