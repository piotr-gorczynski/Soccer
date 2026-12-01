'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { parseArgs, readMessage, run } = require('./send-tournament-notification');

const message = readMessage(path.join(__dirname, 'messages/player-tcljjg.bn.json'));
function fixture() {
  const docs = {
    'tournaments/cup': { status: 'running', name: 'Bangladesh Cup', matchesDeadline: { toMillis: () => 200000 } },
    'tournaments/cup/participants/player': {},
    'users/player': { nickname: 'Player', language: 'bn', fcmInstallationId: 'SECRET_FID' }
  };
  const sent = [];
  const dependencies = {
    db: { doc: key => ({ get: async () => ({ exists: !!docs[key], get: field => docs[key]?.[field] }) }) },
    auth: { getUser: async () => ({ disabled: false, customClaims: {} }) },
    messaging: { send: async payload => { sent.push(payload); return 'projects/example/messages/123'; } },
    now: () => 100000
  };
  return { docs, sent, dependencies, options: { env: 'prod', uid: 'player', tournamentId: 'cup', message } };
}
test('parses explicit recipient, tournament, UTF-8 message file and dry-run', () => {
  assert.deepEqual(parseArgs(['prod', 'player', 'cup', '--message-file', 'বাংলা.json', '--dry-run']),
    { env: 'prod', uid: 'player', tournamentId: 'cup', messageFile: 'বাংলা.json', dryRun: true });
  for (const args of [[], ['other', 'u', 't', '--message-file', 'm'],
    ['prod', '../u', 't', '--message-file', 'm'], ['prod', 'u', 't', '--body', 'unsupported'],
    ['prod', 'u', 't', '--message-file'], ['prod', 'u', 't', '--message-file', 'm', '--force']]) {
    assert.throws(() => parseArgs(args), /INVALID_ARGUMENTS/);
  }
});
test('reads actual Bengali and emoji losslessly, including Windows UTF-8 BOM; rejects invalid UTF-8', () => {
  assert.equal(message.title, '🏆 প্রতিযোগিতার জন্য প্রস্তুত?');
  assert.ok(message.body.includes('১,০০০ টাকার'));
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'soccer-push-'));
  try {
    const file = path.join(dir, 'message.json');
    fs.writeFileSync(file, Buffer.concat([Buffer.from([239, 187, 191]), Buffer.from(JSON.stringify(message))]));
    assert.deepEqual(readMessage(file), message);
    fs.writeFileSync(file, Buffer.from([255, 254, 0, 0]));
    assert.throws(() => readMessage(file), /INVALID_UTF8_MESSAGE_FILE/);
  } finally { fs.rmSync(dir, { recursive: true }); }
});
test('dry-run reads checks but never calls FCM or any database write API', async () => {
  const f = fixture();
  f.dependencies.messaging = null;
  const result = await run({ ...f.options, dryRun: true }, f.dependencies);
  assert.equal(result.status, 'dry_run');
  assert.equal(result.writes, false);
  assert.equal(result.sent, false);
  assert.equal(result.language, 'bn');
  assert.ok(!JSON.stringify(result).includes('SECRET_FID'));
});
test('real-send path reuses tournament_started, FID and lobby route and reports FCM acceptance', async () => {
  const f = fixture();
  const result = await run(f.options, f.dependencies);
  assert.equal(f.sent.length, 1);
  assert.deepEqual(f.sent[0].data, { type: 'tournament_started', tournamentId: 'cup',
    tournamentName: 'Bangladesh Cup', title: message.title, body: message.body });
  assert.equal(f.sent[0].fid, 'SECRET_FID');
  assert.equal(f.sent[0].android.ttl, 100000);
  assert.equal(result.status, 'accepted_by_fcm');
  assert.equal(result.fcmMessageId, 'projects/example/messages/123');
  assert.equal(result.deviceDeliveryConfirmed, false);
  assert.equal(result.destination, 'TournamentLobbyActivity');
  assert.ok(!JSON.stringify(result).includes('SECRET_FID'));
});
test('falls back to legacy token only if FID is absent', async () => {
  const f = fixture();
  delete f.docs['users/player'].fcmInstallationId;
  f.docs['users/player'].fcmToken = 'SECRET_LEGACY';
  await run(f.options, f.dependencies);
  assert.equal(f.sent[0].token, 'SECRET_LEGACY');
  assert.equal(f.sent[0].fid, undefined);
});
for (const [name, change, reason] of [
  ['not participating', f => { delete f.docs['tournaments/cup/participants/player']; }, 'NOT_A_PARTICIPANT'],
  ['tournament ended', f => { f.docs['tournaments/cup'].status = 'completed'; }, 'TOURNAMENT_NOT_RUNNING'],
  ['deadline expired', f => { f.docs['tournaments/cup'].matchesDeadline.toMillis = () => 50000; }, 'TOURNAMENT_DEADLINE'],
  ['unknown selected language', f => { delete f.docs['users/player'].language; }, 'SELECTED_LANGUAGE_UNKNOWN'],
  ['message language mismatch', f => { f.docs['users/player'].language = 'en'; }, 'LANGUAGE_MISMATCH'],
  ['no registration', f => { delete f.docs['users/player'].fcmInstallationId; }, 'NO_FCM_REGISTRATION'],
  ['registration invalidated', f => { f.docs['users/player'].fcmErrorType = 'NotRegistered'; }, 'FCM_REGISTRATION_HAS_RECORDED_ERROR'],
  ['deleted account', f => { f.docs['users/player'].accountDeleted = true; }, 'ACCOUNT_UNAVAILABLE'],
  ['disabled account', f => { f.dependencies.auth.getUser = async () => ({ disabled: true }); }, 'ACCOUNT_DISABLED'],
  ['known test account', f => { f.docs['users/player'].isTestAccount = true; }, 'REVIEW_OR_TEST_ACCOUNT']
]) test(`rejects ${name} without sending`, async () => {
  const f = fixture(); change(f);
  await assert.rejects(run(f.options, f.dependencies), new RegExp(reason));
  assert.equal(f.sent.length, 0);
});
test('fresh language/registration read prevents a send after an earlier valid dry-run', async () => {
  const f = fixture();
  await run({ ...f.options, dryRun: true }, f.dependencies);
  f.docs['users/player'].fcmErrorType = 'NotRegistered';
  await assert.rejects(run(f.options, f.dependencies), /FCM_REGISTRATION_HAS_RECORDED_ERROR/);
  assert.equal(f.sent.length, 0);
});
test('SDK errors reveal only controlled codes, never exception text containing secrets', async () => {
  const f = fixture();
  f.dependencies.messaging.send = async () => {
    throw Object.assign(new Error('SECRET_FID and private response'), { code: 'messaging/registration-token-not-registered' });
  };
  await assert.rejects(run(f.options, f.dependencies), e => e.message === 'messaging/registration-token-not-registered');
  f.dependencies.messaging.send = async () => { throw Error('SECRET_FID'); };
  await assert.rejects(run(f.options, f.dependencies), e => e.message === 'FCM_SEND_FAILED');
});
test('rejects oversized UTF-8 FCM data even when character count is within the text limit', async () => {
  const f = fixture();
  f.options.message = { ...message, body: 'অ'.repeat(1500) };
  await assert.rejects(run(f.options, f.dependencies), /FCM_PAYLOAD_TOO_LARGE/);
  assert.equal(f.sent.length, 0);
});
