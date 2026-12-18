'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { TextDecoder } = require('node:util');

const USAGE = 'node tools/send-tournament-notification/send-tournament-notification.js <dev|test|prod> <uid> <tournamentId> --message-file <UTF-8.json> [--dry-run]';
const validId = value => typeof value === 'string' && /^[A-Za-z0-9_-]{1,128}$/.test(value);
function fail(code) { const error = new Error(code); error.code = code; throw error; }
function parseArgs(argv) {
  const [env, uid, tournamentId, ...flags] = argv;
  if (!['dev', 'test', 'prod'].includes(env) || !validId(uid) || !validId(tournamentId)) fail('INVALID_ARGUMENTS');
  let messageFile, dryRun = false;
  for (let i = 0; i < flags.length; i++) {
    if (flags[i] === '--dry-run' && !dryRun) dryRun = true;
    else if (flags[i] === '--message-file' && !messageFile && flags[i + 1] && !flags[i + 1].startsWith('--')) messageFile = flags[++i];
    else fail('INVALID_ARGUMENTS');
  }
  if (!messageFile) fail('INVALID_ARGUMENTS');
  return { env, uid, tournamentId, messageFile, dryRun };
}
function locale(value) {
  return typeof value === 'string' && /^[a-z]{2,3}(?:[-_][a-z0-9]{2,8})*$/i.test(value)
    ? value.toLowerCase().replaceAll('_', '-').split('-')[0] : null;
}
function validateMessage(value) {
  if (!value || Array.isArray(value) || typeof value !== 'object'
    || Object.keys(value).some(key => !['title', 'body', 'language'].includes(key))) fail('INVALID_MESSAGE');
  for (const [key, limit] of [['title', 120], ['body', 2000]]) {
    const text = value[key];
    if (typeof text !== 'string' || !text.trim() || Array.from(text).length > limit
      || !text.isWellFormed() || /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/u.test(text)) fail('INVALID_MESSAGE');
  }
  if (!locale(value.language)) fail('INVALID_MESSAGE_LANGUAGE');
  return { title: value.title, body: value.body, language: locale(value.language) };
}
function readMessage(file) {
  let value;
  try {
    const bytes = fs.readFileSync(file);
    if (bytes.length > 16384) fail('INVALID_MESSAGE');
    value = JSON.parse(new TextDecoder('utf-8', { fatal: true }).decode(bytes));
  } catch { fail('INVALID_UTF8_MESSAGE_FILE'); }
  return validateMessage(value);
}

// Reuses the data-only tournament_started contract already handled by Android.
// Deliberately read-only even on send failures: no cleanup or presence mutation.
async function run(options, { db, auth, messaging, allowRegistering = false, now = () => Date.now() }) {
  const { env, uid, tournamentId, dryRun = false } = options;
  if (!['dev', 'test', 'prod'].includes(env) || !validId(uid) || !validId(tournamentId)) fail('INVALID_ARGUMENTS');
  const message = validateMessage(options.message);
  const [tournament, participant, user] = await Promise.all([
    db.doc(`tournaments/${tournamentId}`).get(),
    db.doc(`tournaments/${tournamentId}/participants/${uid}`).get(),
    db.doc(`users/${uid}`).get()
  ]);
  if (!tournament.exists || (tournament.get('status') !== 'running' && !(allowRegistering && tournament.get('status') === 'registering'))) fail('TOURNAMENT_NOT_RUNNING');
  const deadline = tournament.get('matchesDeadline')?.toMillis?.();
  if (!Number.isFinite(deadline) || deadline <= now()) fail('TOURNAMENT_DEADLINE_PASSED_OR_MISSING');
  if (!participant.exists) fail('NOT_A_PARTICIPANT');
  if (!user.exists || user.get('accountDeleted') === true || user.get('accountRemoved') === true) fail('ACCOUNT_UNAVAILABLE');
  let account;
  try { account = await auth.getUser(uid); }
  catch { fail('AUTH_ACCOUNT_UNAVAILABLE'); }
  if (account.disabled) fail('ACCOUNT_DISABLED');
  if (['isReviewer', 'isTestAccount', 'isTest'].some(key => user.get(key) === true || account.customClaims?.[key] === true)) fail('REVIEW_OR_TEST_ACCOUNT');
  // Do not infer language from location, nickname, or device system locale.
  const selectedLanguage = locale(user.get('language'));
  if (!selectedLanguage) fail('SELECTED_LANGUAGE_UNKNOWN');
  if (selectedLanguage !== message.language) fail('LANGUAGE_MISMATCH');
  const fid = user.get('fcmInstallationId'), token = user.get('fcmToken');
  const usable = value => typeof value === 'string' && value.trim().length > 0;
  const registrationType = usable(fid) ? 'fid' : usable(token) ? 'legacy-token' : null;
  if (!registrationType) fail('NO_FCM_REGISTRATION');
  if (user.get('fcmErrorType')) fail('FCM_REGISTRATION_HAS_RECORDED_ERROR');
  const tournamentName = tournament.get('name');
  if (typeof tournamentName !== 'string' || !tournamentName.trim()) fail('TOURNAMENT_NAME_MISSING');
  const data = { type: 'tournament_started', tournamentId, tournamentName, title: message.title, body: message.body };
  if (Buffer.byteLength(JSON.stringify(data), 'utf8') > 3500) fail('FCM_PAYLOAD_TOO_LARGE');
  const summary = {
    environment: env, userId: uid, nickname: user.get('nickname') || null, tournamentId,
    language: selectedLanguage, registrationType, registrationAvailable: true,
    checkedAt: new Date(now()).toISOString(), matchesDeadline: new Date(deadline).toISOString(),
    notification: { title: message.title, body: message.body },
    destination: 'TournamentLobbyActivity', deviceDeliveryConfirmed: false
  };
  // This is a local preview: do not call FCM, including validate-only sends.
  if (dryRun) return { status: 'dry_run', ...summary, sent: false, writes: false };
  if (deadline <= now()) fail('TOURNAMENT_DEADLINE_PASSED_OR_MISSING');
  let messageId;
  try {
    messageId = await messaging.send({
      ...(registrationType === 'fid' ? { fid } : { token }), data,
      android: { priority: 'high', ttl: Math.min(86400000, deadline - now()) }
    });
  } catch (error) {
    // Never echo SDK exception text, which may contain a token or payload.
    const allowed = new Set(['messaging/registration-token-not-registered',
      'messaging/installation-id-not-registered', 'messaging/invalid-registration-token',
      'messaging/invalid-argument', 'messaging/mismatched-credential',
      'messaging/authentication-error', 'messaging/server-unavailable',
      'messaging/internal-error', 'messaging/quota-exceeded']);
    fail(allowed.has(error.code) ? error.code : 'FCM_SEND_FAILED');
  }
  return { status: 'accepted_by_fcm', ...summary, sent: true, fcmMessageId: messageId };
}

async function main(argv = process.argv.slice(2)) {
  const options = parseArgs(argv);
  options.message = readMessage(path.resolve(options.messageFile));
  const { cert, initializeApp, deleteApp } = require('firebase-admin/app');
  const { getFirestore } = require('firebase-admin/firestore');
  const { getAuth } = require('firebase-admin/auth');
  const credentialPath = path.join(__dirname, '..', '..', 'secrets', `serviceAccountKey.${options.env}.json`);
  let credential;
  try { credential = cert(require(credentialPath)); }
  catch { fail('CREDENTIALS_UNAVAILABLE'); }
  const app = initializeApp({ credential });
  try {
    const result = await run(options, { db: getFirestore(app), auth: getAuth(app),
      messaging: options.dryRun ? null : require('firebase-admin/messaging').getMessaging(app) });
    process.stdout.write(JSON.stringify(result, null, 2) + '\n');
  } finally { await deleteApp(app); }
}
if (require.main === module) main().catch(error => {
  const safeCode = typeof error.code === 'string' && /^(?:[A-Z_]+|messaging\/[a-z-]+)$/.test(error.code)
    ? error.code : 'READ_OR_SEND_FAILED';
  console.error(JSON.stringify({ status: 'error', code: safeCode }));
  if (safeCode === 'INVALID_ARGUMENTS') console.error(USAGE);
  process.exitCode = 1;
});
module.exports = { parseArgs, validateMessage, readMessage, run };
