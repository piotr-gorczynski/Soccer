const functions = require('firebase-functions/v1');
const admin = require('firebase-admin');
admin.initializeApp();
const { handlers } = require('./lifecycle');
const api = handlers({ db: admin.firestore(), Timestamp: admin.firestore.Timestamp,
  FieldValue: admin.firestore.FieldValue, HttpsError: functions.https.HttpsError,
  readPresence: async uid => (await admin.database().ref(`status/${uid}`).once('value')).val(),
  log: (event, fields) => functions.logger.info(event, fields) });
exports.createInvite = functions.region('us-central1').https.onCall(api.create);
