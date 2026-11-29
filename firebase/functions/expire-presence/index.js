const functions = require('firebase-functions');
const admin = require('firebase-admin');
admin.initializeApp();

const { expireUser } = require('./presence');

exports.expirePresence = functions
  .region('us-central1')
  .pubsub.schedule('every 5 minutes')
  .timeZone('Europe/Warsaw')
  .onRun(async () => {
    const rtdb = admin.database();
    const now = Date.now();

    const statusSnap = await rtdb.ref('status').once('value');

    if (!statusSnap.exists()) {
      console.log('ℹ️ No users found in /status');
      return null;
    }

    let count = 0;
    const candidates = [];
    statusSnap.forEach(child => {
      candidates.push({ uid: child.key, observed: child.val() });
    });
    // Bound database concurrency for larger user populations. A failed lookup
    // aborts rather than interpreting a service failure as a missing target.
    for (let i = 0; i < candidates.length; i += 20) {
      const results = await Promise.all(candidates.slice(i, i + 20).map(candidate =>
        expireUser({ ...candidate, now, firestore: admin.firestore(), rtdb })));
      count += results.filter(Boolean).length;
    }
    if (count > 0) {
      console.log(`✅ Marked ${count} stale user(s) offline`);
    } else {
      console.log('👌 No stale users found this run');
    }

    return null;
  });
