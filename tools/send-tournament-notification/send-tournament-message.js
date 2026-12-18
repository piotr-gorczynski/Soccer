'use strict';

const path = require('node:path');
const crypto = require('node:crypto');
const { parseArgs, readMessage, validateMessage, run: validateRecipient } = require('./send-tournament-notification');

// Store a normal support conversation. Only the deployed support trigger sends FCM.
async function run(options, { db, auth, FieldValue, actor, now = Date.now }) {
  const message = validateMessage(options.message);
  const text = `${message.title}\n\n${message.body}`;
  if (text.length > 2000) throw Error('MESSAGE_TOO_LONG');
  const key = crypto.createHash('sha256').update(JSON.stringify([
    options.uid, options.tournamentId, message.language, message.title, message.body
  ])).digest('hex');
  const ticketId = `reminder_${key}`;
  const ticketRef = db.doc(`supportTickets/${ticketId}`);
  const summarize = preview => ({ ...preview, ticketId, destination: 'help_centre',
    notification: undefined, sent: undefined, message: text, notificationType: 'support_ticket_updated',
    fcmSubmissionConfirmed: false, deviceDeliveryConfirmed: false });
  // Separate read-only path: no transaction, write API, or messaging dependency.
  if (options.dryRun) {
    const preview = await validateRecipient({ ...options, message, dryRun: true }, { db, auth, now, allowRegistering: true });
    const existing = await ticketRef.get();
    return { ...summarize(preview), status: existing.exists ? 'already_exists' : 'dry_run', writes: false };
  }
  return db.runTransaction(async tx => {
    // Validate against the same transactional snapshots that guard the write.
    const preview = await validateRecipient({ ...options, message, dryRun: true }, {
      db: { doc: id => ({ get: () => tx.get(db.doc(id)) }) }, auth, now, allowRegistering: true
    });
    const existing = await tx.get(ticketRef);
    const summary = summarize(preview);
    if (existing.exists) return { ...summary, status: 'already_exists', writes: false };
    const timestamp = FieldValue.serverTimestamp();
    tx.set(ticketRef, {
      type: 'tournament_reminder', category: 'other', userId: options.uid,
      tournamentId: options.tournamentId, reference: `SUP-${key.slice(0, 8).toUpperCase()}`,
      message: '', latestSupportReply: text, latestSupportReplyAt: timestamp,
      supportReplyVersion: 1, userReadReplyVersion: 0, status: 'resolved',
      createdAt: timestamp, updatedAt: timestamp, resolvedAt: timestamp, statusUpdatedAt: timestamp
    });
    tx.set(ticketRef.collection('messages').doc('reminder'), {
      authorType: 'support', authorId: actor, message: text, createdAt: timestamp,
      supportReplyVersion: 1, templateLanguage: message.language,
      source: 'tools/send-tournament-message', kind: 'tournament_reminder'
    });
    tx.set(ticketRef.collection('statusHistory').doc('reminder'), {
      eventType: 'tournament_reminder_sent', changedAt: timestamp, changedBy: actor,
      actorType: 'admin', source: 'tools/send-tournament-message', messageId: 'reminder', supportReplyVersion: 1
    });
    return { ...summary, status: 'message_created', writes: true,
      pushStatus: 'pending_support_notification_trigger' };
  });
}

async function main() {
  const options = parseArgs(process.argv.slice(2));
  options.message = readMessage(path.resolve(options.messageFile));
  const { cert, initializeApp, deleteApp } = require('firebase-admin/app');
  const { getAuth } = require('firebase-admin/auth');
  const { getFirestore, FieldValue } = require('firebase-admin/firestore');
  const credentials = require(path.join(__dirname, '../../secrets', `serviceAccountKey.${options.env}.json`));
  const app = initializeApp({ credential: cert(credentials) });
  try {
    console.log(JSON.stringify(await run(options, { db: getFirestore(app), auth: getAuth(app),
      FieldValue, actor: credentials.client_email }), null, 2));
  } finally { await deleteApp(app); }
}
if (require.main === module) main().catch(error => {
  const code = /^[A-Z_]+$/.test(error.message) ? error.message : 'READ_OR_WRITE_FAILED';
  console.error(JSON.stringify({ status: 'error', code })); process.exitCode = 1;
});
module.exports = { run };
