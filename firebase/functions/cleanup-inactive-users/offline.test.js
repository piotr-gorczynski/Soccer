'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { markInactiveOffline } = require('./incomplete-anonymous');

const observed = () => ({ state: 'away', last_heartbeat: 2000, last_activity_at: 3000, extra: true });
function fixture(initial, { server = initial, cold = false, fail = false } = {}) {
  let value = server, transactions = 0, writes = 0;
  const rtdb = { ref: path => {
    assert.equal(path, 'status/synthetic');
    return { transaction: async (update, complete, applyLocally) => {
      transactions++;
      assert.equal(applyLocally, false);
      if (fail) throw new Error('unavailable');
      if (cold) assert.equal(update(null), null);
      const next = update(value);
      const committed = next !== undefined;
      if (committed && JSON.stringify(next) !== JSON.stringify(value)) writes++;
      if (committed) value = next;
      return { committed, snapshot: { val: () => value } };
    } };
  } };
  return { run: () => markInactiveOffline({ uid: 'synthetic', observed: initial, rtdb }),
    get transactions() { return transactions; }, get writes() { return writes; },
    get value() { return value; } };
}

test('already offline is skipped without a transaction, write or heartbeat reset', async () => {
  for (const heartbeat of [0, 1234]) {
    const state = { ...observed(), state: 'offline', last_heartbeat: heartbeat };
    const f = fixture(state);
    assert.deepEqual(await f.run(), { changed: false, reason: 'already_offline' });
    assert.equal(f.transactions, 0); assert.equal(f.writes, 0); assert.deepEqual(f.value, state);
  }
});

test('online, deleted or missing observed presence is never rewritten or created', async () => {
  for (const state of [{}, { ...observed(), state: 'online' }, { ...observed(), accountDeleted: true }]) {
    const f = fixture(state);
    assert.equal((await f.run()).changed, false); assert.equal(f.transactions, 0);
  }
});

test('actual change preserves data and max activity, and a repeated run does no write', async () => {
  const f = fixture(observed());
  assert.deepEqual(await f.run(), { changed: true, reason: 'marked_offline' });
  assert.equal(f.writes, 1);
  assert.deepEqual(f.value, { ...observed(), state: 'offline', last_heartbeat: 0 });
  const second = fixture(f.value);
  assert.equal((await second.run()).reason, 'already_offline'); assert.equal(second.writes, 0);
  const newerHeartbeat = fixture({ ...observed(), last_heartbeat: 4000 });
  await newerHeartbeat.run(); assert.equal(newerHeartbeat.value.last_activity_at, 4000);
});

test('concurrent return, heartbeat, activity, deletion or offline transition wins', async () => {
  for (const change of [{ state: 'online' }, { state: 'offline' }, { state: 'other' },
    { last_heartbeat: 5000 }, { last_activity_at: 5000 }, { accountDeleted: true }]) {
    const state = { ...observed(), ...change }, f = fixture(observed(), { server: state });
    assert.equal((await f.run()).changed, false); assert.equal(f.writes, 0);
    assert.deepEqual(f.value, state);
  }
});

test('cold cache retries against server state; missing server record stays missing', async () => {
  const f = fixture(observed(), { cold: true });
  assert.equal((await f.run()).changed, true); assert.equal(f.writes, 1);
  const missing = fixture(observed(), { cold: true, server: null });
  assert.equal((await missing.run()).changed, false); assert.equal(missing.writes, 0);
  assert.equal(missing.value, null);
});

test('transaction failure propagates instead of reporting marked_offline', async () => {
  const f = fixture(observed(), { fail: true });
  await assert.rejects(f.run(), /unavailable/); assert.equal(f.writes, 0);
});
