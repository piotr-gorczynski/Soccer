'use strict';

// Small, serialized WriteBatch commits avoid BulkWriter's wall-clock limiter.
// A backwards OS clock adjustment must not terminate an environment copy.
function createBatchWriter(db, { sleep = ms => new Promise(resolve => setTimeout(resolve, ms)) } = {}) {
  let queue = [];
  let tail = Promise.resolve();
  let scheduled;
  let closed = false;
  let retry = () => false;
  function enqueue(type, ref, data) {
    if (closed) return Promise.reject(new Error('Writer is closed'));
    return new Promise((resolve, reject) => queue.push({ type, ref, data, resolve, reject }));
  }
  async function commit(operations) {
    let attempts = 0;
    for (;;) {
      try {
        const batch = db.batch();
        for (const op of operations) {
          if (op.type === 'set') batch.set(op.ref, op.data);
          else batch.delete(op.ref);
        }
        await require('./progress').operation(`commit ${operations.length} writes`, () => batch.commit());
        operations.forEach(op => op.resolve());
        return;
      } catch (error) {
        attempts++;
        if (attempts < 5 && retry({ code: error.code, message: error.message, failedAttempts: attempts })) {
          await sleep(Math.min(5000, 250 * 2 ** (attempts - 1)));
          continue;
        }
        operations.forEach(op => op.reject(error));
        throw error;
      }
    }
  }
  function flush() {
    // Concurrent recursive copies share a flush instead of sending one RPC per
    // document. Capture queued writes after callers in this turn have enqueued.
    if (scheduled) return scheduled;
    scheduled = Promise.resolve().then(() => {
      scheduled = null;
    const pending = queue;
    queue = [];
    // Keep draining scheduled operations after a failed commit so every operation
    // promise settles and callers can report all failures rather than hang.
    const current = tail.catch(() => {}).then(async () => {
      let firstError;
      for (let i = 0; i < pending.length; i += 50) {
        try { await commit(pending.slice(i, i + 50)); }
        catch (error) { firstError ||= error; }
      }
      if (firstError) throw firstError;
    });
    tail = current;
    return current;
    });
    return scheduled;
  }
  return {
    set: (ref, data) => enqueue('set', ref, data),
    delete: ref => enqueue('delete', ref),
    onWriteError: callback => { retry = callback; },
    flush,
    close: () => { closed = true; return flush(); },
  };
}

module.exports = { createBatchWriter };
