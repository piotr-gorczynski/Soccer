'use strict';
const functions = require('firebase-functions/v1');
const logger = require('firebase-functions/logger');
const { initializeApp } = require('firebase-admin/app');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { handlers } = require('./tracking');
initializeApp();
const service = handlers(getFirestore(), FieldValue, functions.https.HttpsError);
exports.acknowledgePushObservation = functions.region('us-central1').https.onCall(service.acknowledge);
exports.cleanupPushObservations = functions.region('us-central1').pubsub.schedule('every 24 hours')
  .timeZone('Europe/Warsaw').onRun(async () => { const result = await service.cleanup(); logger.info('Push observation retention', result); return null; });
