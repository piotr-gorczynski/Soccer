'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { expireUser } = require('./presence');

const now = 10_000_000;
function fixture(user = {}, status = { state: 'offline', last_heartbeat: now - 1_800_000 }, coldCache = false) {
  let value = { ...status };
  let reads = 0;
  const firestore = { collection: () => ({ doc: () => ({ get: async () => {
    reads++;
    if (user instanceof Error) throw user;
    return { exists: user !== null, get: key => user?.[key] };
  } }) }) };
  const rtdb = { ref: () => ({ transaction: async update => {
    // SDK first calls the updater with its local cache. A non-aborted proposal
    // is checked by the server; stale data causes another callback with reality.
    if (coldCache) {
      const initial = update(null);
      if (initial === undefined) return { committed: false, snapshot: { exists: () => value !== null } };
      assert.equal(initial, null, 'cold cache must not invent or resurrect a record');
    }
    const next = update(value);
    if (next !== undefined) value = next;
    return { committed: next !== undefined, snapshot: { exists: () => value !== null } };
  } }) };
  return { run: () => expireUser({ uid: 'player', observed: status, now, firestore, rtdb }),
    get value() { return value; }, set value(v) { value = v; }, get reads() { return reads; } };
}

test('missing target makes background player Offline and preserves last activity', async () => {
  const f = fixture();
  assert.equal(await f.run(), true);
  assert.equal(f.value.last_heartbeat, 0);
  assert.equal(f.value.last_activity_at, now - 1_800_000);
  assert.equal(f.value.offline_reason, 'missing_push_target');
  assert.equal(f.value.offline_marked_at, now);
  assert.equal(await f.run(), false); // original scan cannot rewrite the result
});

test('cold cache retries with server status and clears missing-target heartbeat', async () => {
  const f = fixture({}, undefined, true);
  assert.equal(await f.run(), true);
  assert.equal(f.value.last_heartbeat, 0);
  assert.equal(f.value.last_activity_at, now - 1_800_000);
});

test('cold cache retry preserves fresh heartbeat and account deletion', async () => {
  for (const value of [{ state: 'online', last_heartbeat: now },
    { state: 'offline', last_heartbeat: now },
    { state: 'offline', last_heartbeat: now - 1_800_000, accountDeleted: true }]) {
    const f = fixture({}, undefined, true); f.value = value;
    assert.equal(await f.run(), false);
    assert.deepEqual(f.value, value);
  }
});

test('absent server record is never recreated or counted as an update', async () => {
  const f = fixture({}, undefined, true); f.value = null;
  assert.equal(await f.run(), false);
  assert.equal(f.value, null);
});

test('cold cache retries restoration using the server record', async () => {
  const old = now - 1_800_000;
  const f = fixture({ fcmToken: 'new' }, { state: 'offline', last_heartbeat: 0,
    last_activity_at: old, offline_reason: 'missing_push_target', offline_marked_at: now - 1000 }, true);
  assert.equal(await f.run(), true);
  assert.equal(f.value.last_heartbeat, old);
  assert.equal(f.value.offline_reason, undefined);
});

test('cold cache restoration never recreates a deleted server record', async () => {
  const f = fixture({ fcmToken: 'new' }, { state: 'offline', last_heartbeat: 0,
    last_activity_at: now - 1_800_000, offline_reason: 'missing_push_target', offline_marked_at: now - 1000 }, true);
  f.value = null;
  assert.equal(await f.run(), false);
  assert.equal(f.value, null);
});
test('Kaja-like inactive player with either push target stays Last seen', async () => {
  for (const user of [{ fcmToken: 'private' }, { fcmInstallationId: 'private' }]) {
    const f = fixture(user);
    assert.equal(await f.run(), false);
    assert.equal(f.value.last_heartbeat, now - 1_800_000);
  }
});
test('fresh online and background players have time to register FCM', async () => {
  for (const state of ['online', 'offline']) {
    const f = fixture({}, { state, last_heartbeat: now - 60_000 });
    assert.equal(await f.run(), false);
    assert.equal(f.reads, 0);
  }
});
test('heartbeat or foreground change during scan prevents stale overwrite', async () => {
  for (const value of [{ state: 'online', last_heartbeat: now },
    { state: 'offline', last_heartbeat: now },
    { state: 'online', last_heartbeat: now - 1_800_000 }]) {
    const f = fixture(); f.value = value;
    assert.equal(await f.run(), false);
    assert.deepEqual(f.value, value);
  }
});
test('stale online with push retains last seen and existing metadata', async () => {
  const f = fixture({ fcmToken: 'private' }, { state: 'online', last_heartbeat: now - 1_800_000, extra: true });
  assert.equal(await f.run(), true);
  assert.deepEqual(f.value, { state: 'offline', last_heartbeat: now - 1_800_000, extra: true });
});
test('missing/deleted profiles and deleted presence are not reclassified', async () => {
  for (const user of [null, { accountDeleted: true }]) assert.equal(await fixture(user).run(), false);
  assert.equal(await fixture({}, { accountDeleted: true, state: 'offline', last_heartbeat: now - 1_800_000 }).run(), false);
});
test('service failure never becomes a missing target', async () => {
  const f = fixture(new Error('unavailable'));
  await assert.rejects(f.run(), /unavailable/);
  assert.equal(f.value.last_heartbeat, now - 1_800_000);
});
test('existing last activity is never moved backwards', async () => {
  const f = fixture({}, { state: 'offline', last_heartbeat: now - 1_800_000, last_activity_at: now - 1_500_000 });
  await f.run();
  assert.equal(f.value.last_activity_at, now - 1_500_000);
});
test('restored push target restores Last seen, never fabricates recent activity', async () => {
  const old = now - 1_800_000;
  const f = fixture({ fcmInstallationId: 'new' }, { state: 'offline', last_heartbeat: 0,
    last_activity_at: old, offline_reason: 'missing_push_target', offline_marked_at: now - 1000 });
  assert.equal(await f.run(), true);
  assert.equal(f.value.state, 'offline');
  assert.equal(f.value.last_heartbeat, old);
  assert.equal(f.value.offline_reason, undefined);
});
test('push availability never resurrects logout or NotRegistered markers', async () => {
  for (const reason of [undefined, 'NotRegistered']) {
    const f = fixture({ fcmToken: 'new' }, { state: 'offline', last_heartbeat: 0,
      last_activity_at: now - 1_800_000, offline_reason: reason });
    assert.equal(await f.run(), false);
    assert.equal(f.value.last_heartbeat, 0);
  }
});
