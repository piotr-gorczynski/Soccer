'use strict';
const functions = require('firebase-functions/v1');
const logger = require('firebase-functions/logger');
const { initializeApp } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const { FieldValue, getFirestore } = require('firebase-admin/firestore');
const { getMessaging } = require('firebase-admin/messaging');
const { getDatabase } = require('firebase-admin/database');
const { createSummary, probeUser } = require('./verification');
initializeApp();
const CONCURRENCY = 20;
const deps = { auth: getAuth(), db: getFirestore(), messaging: getMessaging(),
  rtdb: getDatabase(), FieldValue, now: Date.now, logger };

exports.verifyInactiveFcmRegistrations = functions.region('us-central1')
  .runWith({ timeoutSeconds: 540, memory: '256MB' }).pubsub
  .schedule('every 24 hours').timeZone('Europe/Warsaw').onRun(async () => {
    const started = Date.now(), summary = createSummary();
    let pageToken;
    try {
      do {
        const page = await deps.auth.listUsers(1000, pageToken);
        summary.authUsersScanned += page.users.length;
        let next = 0;
        await Promise.all(Array.from({ length: Math.min(CONCURRENCY, page.users.length) }, async () => {
          while (next < page.users.length) await probeUser(page.users[next++], deps, summary);
        }));
        pageToken = page.pageToken;
      } while (pageToken);
    } catch (error) {
      summary.processingErrors++;
      logger.error('Inactive FCM verification scan failed', { summary });
      throw Error('INACTIVE_FCM_SCAN_FAILED');
    }
    logger.info('[verifyInactiveFcmRegistrations] Scheduled run completed', {
      inactivityThresholdHours: 24, durationMs: Date.now() - started, summary
    });
    return null;
  });
