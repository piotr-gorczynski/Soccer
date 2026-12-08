const test = require('node:test');
const assert = require('node:assert/strict');
const { createBatchWriter } = require('./batch-writer');

test('parallel per-document flushes share one bounded batch', async () => {
  const sizes = [];
  const writer = createBatchWriter({ batch: () => {
    let size = 0;
    return { set: () => size++, commit: async () => sizes.push(size) };
  } });
  await Promise.all(Array.from({ length: 50 }, (_, i) =>
    Promise.all([writer.set({ path: `${i}` }, {}), writer.flush()])));
  await writer.close();
  assert.deepEqual(sizes, [50]);
});

test('clock moving backwards does not interrupt bounded serialized commits', async () => {
  let now = 100000;
  let active = 0;
  const sizes = [];
  const values = new Map();
  const originalNow = Date.now;
  Date.now = () => now;
  try {
    const writer = createBatchWriter({ batch: () => {
      const ops = [];
      return {
        set: (ref, data) => ops.push(() => values.set(ref.path, data)),
        delete: ref => ops.push(() => values.delete(ref.path)),
        commit: async () => {
          assert.equal(active++, 0);
          sizes.push(ops.length);
          now -= 10000;
          await Promise.resolve();
          ops.forEach(op => op());
          active--;
        },
      };
    } });
    const operations = Array.from({ length: 123 }, (_, i) => writer.set({ path: `${i}` }, { i }));
    await Promise.all([...operations, writer.flush()]);
    await Promise.all([writer.delete({ path: '0' }), writer.flush()]);
    await writer.close();
    assert.deepEqual(sizes, [50, 50, 23, 1]);
    assert.equal(values.size, 122);
  } finally { Date.now = originalNow; }
});

test('transient errors have bounded retries, permanent failures reject operations and flush', async () => {
  for (const code of [14, 7]) {
    let attempts = 0;
    const writer = createBatchWriter({ batch: () => ({
      delete: () => {},
      commit: async () => { attempts++; throw Object.assign(new Error('test'), { code }); },
    }) }, { sleep: async () => {} });
    writer.onWriteError(error => error.code === 14);
    const results = await Promise.allSettled([writer.delete({ path: 'x' }), writer.flush()]);
    assert.ok(results.every(result => result.status === 'rejected'));
    assert.equal(attempts, code === 14 ? 5 : 1);
    await writer.close();
  }
});
