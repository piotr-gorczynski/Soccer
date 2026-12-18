'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
test('real Firebase SDK discovers one daily Gen2 function with runtime limits and parameterized identity', () => {
  const { createNextGlobalTournament } = require('./index');
  const endpoint = JSON.parse(JSON.stringify(createNextGlobalTournament.__endpoint));
  assert.equal(endpoint.platform, 'gcfv2');
  assert.deepEqual(endpoint.region, ['us-central1']);
  assert.equal(endpoint.scheduleTrigger.schedule, '0 9 * * *');
  assert.equal(endpoint.scheduleTrigger.timeZone, 'Europe/Warsaw');
  assert.equal(endpoint.scheduleTrigger.retryConfig.retryCount, 0);
  assert.equal(endpoint.maxInstances, 1); assert.equal(endpoint.concurrency, 1);
  assert.equal(endpoint.serviceAccountEmail, 'params.GLOBAL_TOURNAMENT_RUNTIME_ACCOUNT');
});
