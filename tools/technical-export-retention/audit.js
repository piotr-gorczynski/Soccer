'use strict';
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { execFileSync } = require('node:child_process');
const policy = require('./policy.json');

function classify(relative, p = policy) {
  const file = path.posix.basename(relative);
  if (p.technicalPaths.includes(relative) || p.technicalPatterns.some(x => new RegExp(x, 'i').test(file))) return 'technical';
  if (p.mixedPatterns.some(x => new RegExp(x, 'i').test(file))) return 'mixed_review';
  if (p.customerDataPatterns.some(x => new RegExp(x, 'i').test(file))) return 'customer_data_review';
  if (p.captureExtensions.includes(path.extname(file).toLowerCase())) return 'device_capture_review';
  return 'unclassified_review';
}
function within(root, target) {
  const relative = path.relative(root, target);
  return !!relative && relative !== '..' && !relative.startsWith('..' + path.sep) && !path.isAbsolute(relative);
}
function inspect(root, relative, tracked, now = Date.now(), p = policy) {
  const full = path.resolve(root, relative);
  if (!within(root, full)) throw Error('OUTSIDE_WORKSPACE');
  const stat = fs.lstatSync(full);
  if (!stat.isFile() || stat.isSymbolicLink() || tracked.has(relative)) return null;
  const ext = path.extname(relative).toLowerCase();
  if (![...p.reviewExtensions, ...p.captureExtensions].includes(ext)) return null;
  const category = classify(relative, p);
  const collected = Math.min(stat.birthtimeMs || stat.mtimeMs, stat.mtimeMs);
  const expires = category === 'technical' ? collected + p.technicalExportDays * 86400000 : null;
  const eligible = category === 'technical' && expires <= now;
  return { path: relative, category, bytes: stat.size,
    firstCollectedEstimateUtc: new Date(collected).toISOString(), modifiedUtc: stat.mtime.toISOString(),
    expiresUtc: expires ? new Date(expires).toISOString() : null,
    action: eligible ? 'delete_candidate' : category === 'technical' ? 'retain_until_expiry_or_task_end' : 'manual_review_only',
    sha256: eligible ? crypto.createHash('sha256').update(fs.readFileSync(full)).digest('hex') : null };
}
function scan(root, tracked, now = Date.now(), p = policy) {
  if (!Number.isInteger(p.technicalExportDays) || p.technicalExportDays < 1
      || p.technicalExportDays > 30 || p.maximumTechnicalExportDays > 30
      || p.technicalExportDays > p.maximumTechnicalExportDays) throw Error('INVALID_RETENTION_LIMIT');
  const rows = [];
  function walk(dir) {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isSymbolicLink()) continue;
      if (entry.isDirectory()) {
        if (!p.excludedDirectories.includes(entry.name)) walk(full);
      } else {
        const row = inspect(root, path.relative(root, full).split(path.sep).join('/'), tracked, now, p);
        if (row) rows.push(row);
      }
    }
  }
  for (const scope of p.scopes) {
    const full = path.resolve(root, scope);
    if (!within(root, full)) throw Error('UNSAFE_SCOPE');
    if (fs.existsSync(full) && !fs.lstatSync(full).isSymbolicLink()) walk(full);
  }
  return rows.sort((a, b) => a.path.localeCompare(b.path));
}
function main() {
  const root = path.resolve(__dirname, '../..');
  const tracked = new Set(execFileSync('git', ['ls-files', '-z'], { cwd: root, encoding: 'utf8' }).split('\0'));
  const rows = scan(root, tracked);
  const output = path.join(root, 'mobile/build/retention-audit'); fs.mkdirSync(output, { recursive: true });
  const generatedAt = new Date().toISOString();
  const inventory = { generatedAt, readOnly: true, filesystemEstimateOnly: true,
    scope: policy.scopes, exclusions: policy.excludedDirectories, technicalRetentionDays: policy.technicalExportDays, files: rows };
  const plan = { generatedAt, workspace: root, technicalRetentionDays: policy.technicalExportDays,
    entries: rows.filter(r => r.action === 'delete_candidate') };
  fs.writeFileSync(path.join(output, 'inventory.json'), JSON.stringify(inventory, null, 2));
  fs.writeFileSync(path.join(output, 'cleanup-plan.json'), JSON.stringify(plan, null, 2));
  const summary = rows.reduce((a, r) => { a[r.category] = (a[r.category] || 0) + 1; return a; }, {});
  console.log(JSON.stringify({ generatedAt, scanned: rows.length, categories: summary,
    deletionCandidates: plan.entries.length, candidateBytes: plan.entries.reduce((n, r) => n + r.bytes, 0),
    reportDirectory: output, sourceFilesDeleted: 0 }, null, 2));
}
if (require.main === module) main();
module.exports = { classify, within, inspect, scan };
