'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const { classify, within, inspect, scan } = require('./audit');
const root = path.resolve(__dirname, '../..');

test('separates technical metadata from customer/mixed data and captures', () => {
  assert.equal(classify('mobile/build/support-trigger-inspect.json'), 'technical');
  assert.equal(classify('.audit/functions.json'), 'technical');
  assert.equal(classify('mobile/build/campaign28_tables.json'), 'technical');
  assert.equal(classify('mobile/build/campaign28_backend.json'), 'mixed_review');
  assert.equal(classify('mobile/build/nov30-bq.json'), 'customer_data_review');
  assert.equal(classify('mobile/build/sm-a505-presence-current.png'), 'device_capture_review');
  assert.equal(classify('mobile/build/unknown.json'), 'unclassified_review');
});
test('path guard rejects root, sibling prefix and parent traversal', () => {
  assert.equal(within(root, root), false);
  assert.equal(within(root, root + '-other'), false);
  assert.equal(within(root, path.resolve(root, '../elsewhere')), false);
  assert.equal(within(root, path.join(root, 'mobile/build/file.json')), true);
});
test('rejects a retention policy above the 30-day ceiling', () => {
  assert.throws(() => scan(root, new Set(), Date.now(), { ...require('./policy.json'), technicalExportDays: 31 }), /INVALID_RETENTION_LIMIT/);
});
test('read-only scan excludes tracked files, source, and mixed-data deletion', () => {
  const dir = fs.mkdtempSync(path.join(root, 'mobile/build/retention-selftest-'));
  const file = path.join(dir, 'support-trigger-inspect.json'), mixed = path.join(dir, 'campaign_backend.json');
  const source = path.join(dir, 'source.js');
  const relative = p => path.relative(root, p).split(path.sep).join('/');
  try {
    for (const p of [file, mixed, source]) { fs.writeFileSync(p, '{}'); fs.utimesSync(p, 1, 1); }
    assert.equal(inspect(root, relative(file), new Set([relative(file)])), null);
    assert.equal(inspect(root, relative(source), new Set()), null);
    assert.equal(inspect(root, relative(file), new Set()).action, 'delete_candidate');
    assert.equal(inspect(root, relative(mixed), new Set()).action, 'manual_review_only');
    const policy = { ...require('./policy.json'), scopes: [relative(dir)] };
    assert.equal(scan(root, new Set(), Date.now(), policy).length, 2);
    assert.equal(fs.readFileSync(file, 'utf8'), '{}');
  } finally { for (const p of [file, mixed, source]) if (fs.existsSync(p)) fs.unlinkSync(p); fs.rmdirSync(dir); }
});
test('reviewed removal previews by default, rejects a changed file, removes only approved expired fixture', () => {
  const dir = fs.mkdtempSync(path.join(root, 'mobile/build/retention-selftest-'));
  const file = path.join(dir, 'support-trigger-inspect.json'), planFile = path.join(dir, 'plan.json');
  const relative = path.relative(root, file).split(path.sep).join('/');
  const invoke = apply => spawnSync('pwsh.exe', ['-NoProfile', '-File', path.join(__dirname, 'remove-reviewed.ps1'),
    '-PlanFile', planFile, ...(apply ? ['-Apply'] : [])], { encoding: 'utf8' });
  try {
    fs.writeFileSync(file, '{}'); fs.utimesSync(file, 1, 1);
    fs.writeFileSync(planFile, JSON.stringify({ workspace: root, entries: [inspect(root, relative, new Set())] }));
    let result = invoke(false); assert.equal(result.status, 0, result.stderr); assert(fs.existsSync(file));
    fs.writeFileSync(file, '{"changed":true}'); fs.utimesSync(file, 1, 1);
    result = invoke(true); assert.notEqual(result.status, 0); assert(fs.existsSync(file));
    fs.writeFileSync(planFile, JSON.stringify({ workspace: root, entries: [inspect(root, relative, new Set())] }));
    result = invoke(true); assert.equal(result.status, 0, result.stderr); assert(!fs.existsSync(file));
    const outside = { ...inspect(root, path.relative(root, planFile).split(path.sep).join('/'), new Set()),
      path: '../outside/support-trigger-inspect.json', category: 'technical', action: 'delete_candidate' };
    fs.writeFileSync(planFile, JSON.stringify({ workspace: root, entries: [outside] }));
    assert.notEqual(invoke(true).status, 0);
  } finally { for (const p of [file, planFile]) if (fs.existsSync(p)) fs.unlinkSync(p); fs.rmdirSync(dir); }
});
