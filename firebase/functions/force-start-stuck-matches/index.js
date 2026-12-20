// functions/force-start-stuck-matches/index.js
const functions = require('firebase-functions');
const admin     = require('firebase-admin');
admin.initializeApp();
const db = admin.firestore();

exports.forceStartStuckMatches = functions
  .region('us-central1')
  .pubsub
  .schedule('every 1 minutes')        // ← fires once a minute
  .timeZone('Europe/Warsaw')          // ← matches your other jobs
  .onRun(async () => {

    const cutoff   = Date.now() - 60_000;                       // 60 s ago
    const cutoffTs = admin.firestore.Timestamp.fromMillis(cutoff);

    const snap = await db.collectionGroup('matches')
      .where('status',        '==', 'active')
      .where('turnStartTime', '==', null)
      .where('updatedAt',     '<',  cutoffTs)
      .limit(500)
      .get();

    const matches = snap.docs.filter(doc =>
      /^(?:tournaments\/[^/]+\/)?matches\/[^/]+$/.test(doc.ref.path));
    let started = 0;
    for (let i = 0; i < matches.length; i += 25) {
      const results = await Promise.all(matches.slice(i, i + 25).map(async doc => {
        const now = admin.firestore.FieldValue.serverTimestamp();
        try {
          // A player or another invocation might have advanced the match since the query.
          await doc.ref.update({ turnStartTime: now, updatedAt: now }, { lastUpdateTime: doc.updateTime });
          return 1;
        } catch (error) {
          if (error.code === 9 || error.code === 5) return 0; // Changed or deleted.
          throw error;
        }
      }));
      started += results.reduce((sum, count) => sum + count, 0);
    }
    if (started) console.log(`⏩ Forced-started ${started} stuck match(es).`);
    return null;
  });
