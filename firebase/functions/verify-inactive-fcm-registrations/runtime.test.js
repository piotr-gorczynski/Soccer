'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');

function fixture(failure = false) {
  const entries = [], configuration = {}, metadata = { creationTime: new Date().toISOString() };
  let handler, calls = 0;
  const builder = {
    runWith: options => { configuration.runtime = options; return builder; },
    pubsub: { schedule: value => { configuration.schedule = value; return {
      timeZone: zone => { configuration.timeZone = zone; return { onRun: fn => { handler = fn; return fn; } }; }
    }; } }
  };
  const logger = { info: (message, data) => entries.push({ message, data }), error: (message, data) => entries.push({ message, data }) };
  const auth = { listUsers: async (count, token) => {
    assert.equal(count, 1000); calls++;
    if (failure) throw Error('SECRET_MUST_NOT_BE_LOGGED');
    return { users: [{ uid: 'synthetic', metadata }], pageToken: token ? undefined : 'page2' };
  } };
  const sandbox = { exports: {}, Date, Promise, Error, require: name => {
    if (name === 'firebase-functions/v1') return { region: region => { configuration.region = region; return builder; } };
    if (name === 'firebase-functions/logger') return logger;
    if (name === 'firebase-admin/app') return { initializeApp() {} };
    if (name === 'firebase-admin/auth') return { getAuth: () => auth };
    if (name === 'firebase-admin/firestore') return { FieldValue: {}, getFirestore: () => ({}) };
    if (name === 'firebase-admin/messaging') return { getMessaging: () => ({}) };
    if (name === 'firebase-admin/database') return { getDatabase: () => ({}) };
    if (name === './verification') return require('./verification');
    throw Error('UNEXPECTED_IMPORT');
  } };
  vm.runInNewContext(fs.readFileSync(require.resolve('./index'), 'utf8'), sandbox);
  return { run: () => handler(), entries, configuration, calls: () => calls };
}
test('daily scheduled handler emits structured counters after all Auth pages', async () => {
  const f = fixture(); await f.run();
  assert.equal(f.configuration.schedule, 'every 24 hours');
  assert.equal(f.configuration.timeZone, 'Europe/Warsaw');
  assert.equal(f.configuration.runtime.timeoutSeconds, 540);
  assert.equal(f.calls(), 2);
  assert.equal(f.entries[0].data.inactivityThresholdHours, 24);
  assert.equal(f.entries[0].data.summary.authUsersScanned, 2);
  assert.equal(f.entries[0].data.summary.skippedRecentlyActive, 2);
  assert.equal(f.entries[0].data.summary.processingErrors, 0);
});
test('failed pagination logs only structured partial summary and controlled error', async () => {
  const f = fixture(true);
  await assert.rejects(f.run(), /INACTIVE_FCM_SCAN_FAILED/);
  assert.equal(f.entries[0].data.summary.processingErrors, 1);
  assert.ok(!JSON.stringify(f.entries).includes('SECRET'));
});
