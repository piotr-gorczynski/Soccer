'use strict';

const { onSchedule } = require('firebase-functions/v2/scheduler');
const { defineString } = require('firebase-functions/params');
const logger = require('firebase-functions/logger');
const { initializeApp, getApps } = require('firebase-admin/app');
const { getFirestore, Timestamp, FieldValue } = require('firebase-admin/firestore');
const { run } = require('./automation');
const { generateTitle } = require('./title');
const runtimeAccount = defineString('GLOBAL_TOURNAMENT_RUNTIME_ACCOUNT');
const model = defineString('GLOBAL_TOURNAMENT_AI_MODEL');
const location = defineString('GLOBAL_TOURNAMENT_AI_LOCATION', { default: 'global' });
const revision = defineString('GLOBAL_TOURNAMENT_SOURCE_REVISION');
if (!getApps().length) initializeApp();

exports.createNextGlobalTournament = onSchedule({
  schedule: '0 9 * * *', timeZone: 'Europe/Warsaw', region: 'us-central1',
  serviceAccount: runtimeAccount, timeoutSeconds: 120, memory: '256MiB',
  maxInstances: 1, concurrency: 1, retryCount: 0
}, async () => {
  try {
    const result = await run({ db: getFirestore(), Timestamp, FieldValue,
      revision: revision.value(), generateTitle: context => generateTitle(context, {
        project: process.env.GCLOUD_PROJECT || process.env.GOOGLE_CLOUD_PROJECT,
        model: model.value(), location: location.value()
      }) });
    logger.info('global_tournament_automation', result);
  } catch (error) {
    const code = /^[A-Z_]+$/.test(error.code || '') ? error.code : 'AUTOMATION_FAILED';
    logger.error('global_tournament_automation', { status: 'failed', code, revision: revision.value() });
    throw new Error(code);
  }
});
