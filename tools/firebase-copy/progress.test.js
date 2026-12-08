const test = require('node:test');
const assert = require('node:assert/strict');
const { createProgressMonitor } = require('./progress');

test('reports pending operation and terminates stalled work at monotonic deadline', async () => {
  let time = 0, failures = 0, resolve;
  const lines = [];
  const monitor = createProgressMonitor({ now: () => time, log: line => lines.push(line), fatal: () => failures++ });
  const task = monitor.run('Firestore read', () => new Promise(done => { resolve = done; }));
  for (time = 15000; time < 180000; time += 15000) monitor.tick();
  assert.equal(failures, 0);
  assert.match(lines.at(-1), /pending=1 oldest=Firestore read/);
  time = 180000;
  monitor.tick();
  assert.equal(failures, 1);
  resolve();
  await task;
  monitor.tick();
  assert.match(lines.at(-1), /completed=1 pending=0/);
});

test('long process suspension grants recovery time, but continued stalls still fail', async () => {
  let time = 0, failures = 0, resolve;
  const lines = [];
  const monitor = createProgressMonitor({ now: () => time, log: line => lines.push(line), fatal: () => failures++ });
  const task = monitor.run('Firestore read', () => new Promise(done => { resolve = done; }));
  time = 7372000;
  monitor.tick();
  assert.equal(failures, 0);
  assert.ok(lines.some(line => line.startsWith('[RESUMED]')));
  assert.match(lines.at(-1), /wait=0s/);
  for (let i = 0; i < 12; i++) { time += 15000; monitor.tick(); }
  assert.equal(failures, 1);
  resolve();
  await task;
});

test('failed work is removed from pending operations', async () => {
  const lines = [];
  const monitor = createProgressMonitor({ log: line => lines.push(line) });
  await assert.rejects(monitor.run('read', async () => { throw new Error('test'); }), /test/);
  monitor.tick();
  assert.match(lines.at(-1), /completed=0 pending=0/);
});
