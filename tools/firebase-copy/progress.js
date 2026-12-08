'use strict';
const { performance } = require('node:perf_hooks');

function createProgressMonitor({ now = () => performance.now(), log = console.log,
  fatal = () => process.exit(2), timeoutMs = 180000 } = {}) {
  const active = new Map();
  let completed = 0;
  let timer;
  let lastTick = now();
  async function run(label, action) {
    const key = {};
    active.set(key, { label, start: now() });
    try { const result = await action(); completed++; return result; }
    finally { active.delete(key); }
  }
  function tick() {
    const time = now();
    const gap = time - lastTick;
    lastTick = time;
    // A long gap between timer callbacks is not evidence that an RPC was
    // actively stalled: the computer/process may have been suspended. Give
    // existing requests a fresh bounded recovery window after execution resumes.
    if (gap > 60000 || gap < 0) {
      for (const entry of active.values()) entry.start = time;
      log(`[RESUMED] Progress timer gap=${Math.floor(gap / 1000)}s; resetting pending-operation deadlines. No data skipped.`);
    }
    const oldest = [...active.values()].sort((a, b) => a.start - b.start)[0];
    const elapsed = oldest ? Math.max(0, time - oldest.start) : 0;
    log(`[progress] completed=${completed} pending=${active.size}`
      + (oldest ? ` oldest=${oldest.label} wait=${Math.floor(elapsed / 1000)}s` : ''));
    if (oldest && elapsed >= timeoutMs) {
      log(`[FAILED] Operation exceeded ${Math.floor(timeoutMs / 1000)}s of observed execution. Copy incomplete; stopping with exit code 2. `
        + 'No rollback. Do not start another copy until this process has exited.');
      fatal();
    }
  }
  return { run, tick,
    start: () => { timer = setInterval(tick, 15000); timer.unref(); },
    stop: () => clearInterval(timer) };
}

let current;
function startProgress() {
  current = createProgressMonitor();
  current.start();
  return current;
}
function operation(label, action) { return current ? current.run(label, action) : action(); }
module.exports = { createProgressMonitor, startProgress, operation };
