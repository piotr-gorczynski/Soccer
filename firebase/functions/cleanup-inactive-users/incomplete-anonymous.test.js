'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { THIRTY_DAYS_MS: days30, eligible, lastActivityMillis, cleanupIncompleteAnonymous } = require('./incomplete-anonymous');
const now = Date.UTC(2026, 10, 29);
const old = now - days30 - 1000;
const user = () => ({ uid: 'guest', providerData: [], metadata: { creationTime: new Date(old).toISOString(), lastSignInTime: new Date(old).toISOString() } });

test('anonymous incomplete profile is eligible regardless of Terms or FCM', () => {
  for (const profile of [{}, { termsAccepted: true }, { fcmToken: 'test' }, { fcmErrorType: 'NotRegistered' }, { nickname: '  ' }]) {
    assert.equal(eligible(user(), profile, { state: 'offline', last_heartbeat: 0, last_activity_at: old }, now), true);
  }
});
test('strictly more than 30 days and trustworthy activity are required', () => {
  for (const last_heartbeat of [now - days30, now - days30 + 1, now]) {
    assert.equal(eligible(user(), {}, { last_heartbeat }, now), false);
  }
  assert.equal(eligible({ providerData: [], metadata: {} }, {}, {}, now), false);
});
test('all supported recent activity sources prevent deletion', () => {
  for (const source of ['lastSignInTime', 'lastRefreshTime', 'creationTime']) {
    const u = user(); u.metadata[source] = new Date(now - 1000).toISOString();
    assert.equal(eligible(u, {}, {}, now), false);
  }
  for (const status of [{ last_heartbeat: now }, { last_activity_at: now }, { state: 'online' }]) {
    assert.equal(eligible(user(), {}, status, now), false);
  }
  for (const profile of [{ termsAcceptanceDate: { toMillis: () => now } },
    { appVariants: { global: { lastSeenAt: { toMillis: () => now } }, bangladesh: { lastSeenAt: old } } }]) {
    assert.equal(eligible(user(), profile, {}, now), false);
  }
  assert.equal(lastActivityMillis(user(), {}, { last_heartbeat: 0, last_activity_at: old }), old);
});
test('registered, named and deleted accounts are excluded', () => {
  for (const u of [{ ...user(), providerData: [{ providerId: 'google.com' }] },
    { ...user(), email: 'test@example.invalid' }, { ...user(), phoneNumber: 'test' },
    { ...user(), providerData: undefined }]) assert.equal(eligible(u, {}, {}, now), false);
  for (const profile of [{ nickname: 'Player' }, { accountDeleted: true }]) assert.equal(eligible(user(), profile, {}, now), false);
  assert.equal(eligible(user(), {}, { accountDeleted: true }, now), false);
});
test('backend Offline marking does not restart the 30-day inactivity clock', () => {
  const status = { state: 'offline', last_heartbeat: 0, last_activity_at: old,
    offline_marked_at: now, offline_reason: 'missing_push_target' };
  assert.equal(lastActivityMillis(user(), {}, status), old);
  assert.equal(eligible(user(), { termsAccepted: true }, status, now), true);
});

function fixture({ profile = {}, status = {}, linked, mutate, failRead = false, initial = user() } = {}) {
  let current = initial, p = profile, s = status, deletes = 0, checks = 0;
  const query = name => ({ where: () => query(name), limit: () => query(name),
    get: async () => ({ empty: linked !== name }),
    doc: () => ({ get: async () => {
      if (failRead) throw new Error('unavailable');
      return { exists: true, data: () => p };
    }, collection: () => query('friends') }) });
  const args = { user: initial, now, auth: { getUser: async () => current }, db: { collection: query },
    rtdb: { ref: () => ({ get: async () => ({ val: () => s }) }) },
    canDelete: async () => {
      checks++;
      if (mutate) ({ current, p, s } = mutate({ current, p, s }));
      return linked !== 'existing-relations';
    }, deleteAccount: async () => { deletes++; } };
  return { run: () => cleanupIncompleteAnonymous(args), get deletes() { return deletes; }, get checks() { return checks; } };
}
test('old anonymous account without nickname and push is deleted through existing deletion handler', async () => {
  const f = fixture({ profile: { termsAccepted: true }, status: { last_activity_at: old, last_heartbeat: 0 } });
  assert.deepEqual(await f.run(), { handled: true, outcome: 'deleted' });
  assert.equal(f.deletes, 1);
});
test('existing match/tournament/invite/friend protection and additional links block deletion', async () => {
  for (const linked of ['existing-relations', 'payments', 'supportTickets', 'friends']) {
    const f = fixture({ linked });
    assert.deepEqual(await f.run(), { handled: true, outcome: 'linked_records' });
    assert.equal(f.deletes, 0);
  }
});
test('return, nickname completion or account linking during relationship checks prevents deletion', async () => {
  for (const mutate of [
    x => ({ ...x, s: { last_heartbeat: now } }),
    x => ({ ...x, s: { last_activity_at: now } }),
    x => ({ ...x, p: { nickname: 'Finished' } }),
    x => ({ ...x, current: { ...x.current, providerData: [{ providerId: 'google.com' }] } })
  ]) {
    const f = fixture({ mutate });
    assert.deepEqual(await f.run(), { handled: true, outcome: 'changed' });
    assert.equal(f.deletes, 0);
  }
});
test('recent incomplete account is handled without falling through to old sign-in cleanup', async () => {
  const f = fixture({ status: { last_activity_at: now }, profile: { fcmErrorType: 'NotRegistered' } });
  assert.deepEqual(await f.run(), { handled: true, outcome: 'not_eligible' });
  assert.equal(f.checks, 0);
  assert.equal(f.deletes, 0);
});
test('registered and completed profiles retain existing policy', async () => {
  for (const options of [{ initial: { ...user(), providerData: [{ providerId: 'google.com' }] } },
    { profile: { nickname: 'Player' } }]) assert.deepEqual(await fixture(options).run(), { handled: false });
});
test('read failures never delete', async () => {
  const f = fixture({ failRead: true });
  await assert.rejects(f.run(), /unavailable/);
  assert.equal(f.deletes, 0);
});
