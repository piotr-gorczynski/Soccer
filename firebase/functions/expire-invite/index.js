const functions = require('firebase-functions/v1');
const admin = require('firebase-admin');
admin.initializeApp();
const { handlers } = require('./lifecycle');
const api = handlers({ db: admin.firestore(), Timestamp: admin.firestore.Timestamp,
  FieldValue: admin.firestore.FieldValue, HttpsError: functions.https.HttpsError,
  log: (event, fields) => functions.logger.info(event, fields) });
exports.expireInvite = functions.region('us-central1').https.onCall(api.expire);
// Read-only authoritative expiry clock; bundled by the existing expire-invite trigger.
exports.getInvitationStatus = functions.region('us-central1').https.onCall(api.inspect);
