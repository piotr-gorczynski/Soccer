'use strict';

const ACTIVE = new Set(['active', 'playing']); // Read legacy alias; write only active.
const INVITATION_VALIDITY_MS = 3 * 60 * 1000;
const id = value => typeof value === 'string' && /^[A-Za-z0-9_-]{1,128}$/.test(value);
const millis = value => typeof value?.toMillis === 'function' ? value.toMillis() : NaN;
const source = value => ['back', 'button', 'timer', 'scheduler'].includes(value) ? value : 'unknown';

function handlers({ db, Timestamp, FieldValue, HttpsError, readPresence = async () => null, log = () => {} }) {
  const fail = (reason, code = 'failed-precondition', legacy = reason) => {
    throw new HttpsError(code, legacy, { reason });
  };
  const uidOf = context => {
    if (!id(context.auth?.uid)) fail('authentication_required', 'unauthenticated');
    return context.auth.uid;
  };
  const emit = (stage, invite = {}, outcome = 'success', reason = 'none', extra = {}) => log('invitation_lifecycle', {
    stage, outcome, reason, invitation_type: invite.tournamentId ? 'tournament' : 'friendly',
    ...(id(invite.tournamentId) ? { tournament_id: invite.tournamentId } : {}), ...extra,
  });
  async function people(tx, from, to, tournamentId) {
    const refs = [db.doc(`users/${from}`), db.doc(`users/${to}`)];
    const [sender, recipient] = await Promise.all(refs.map(ref => tx.get(ref)));
    if (!sender.exists || sender.get('accountDeleted') === true) fail('account_unavailable');
    if (!recipient.exists || recipient.get('accountDeleted') === true) fail('opponent_unavailable');
    // Keep a distinct controlled reason. Published legacy clients recognize
    // PERMISSION_DENIED/player_blocked and render their existing localized text.
    if (!tournamentId && recipient.get('blockInviteFriend') === true) {
      fail('invites_blocked', 'permission-denied', 'player_blocked');
    }
    const blocks = await Promise.all([tx.get(refs[0].collection('blocks').doc(to)), tx.get(refs[1].collection('blocks').doc(from))]);
    if (blocks.some(doc => doc.exists)) fail('player_blocked', 'permission-denied');
    return refs;
  }
  async function tournamentMatch(tx, tournamentId, matchPath, from, to, now) {
    if (!id(tournamentId) || typeof matchPath !== 'string'
        || !new RegExp(`^tournaments/${tournamentId}/matches/[A-Za-z0-9_-]{1,128}$`).test(matchPath)) fail('invalid_match_state', 'invalid-argument');
    const tRef = db.doc(`tournaments/${tournamentId}`), mRef = db.doc(matchPath);
    const [t, m, p0, p1] = await Promise.all([tx.get(tRef), tx.get(mRef),
      tx.get(tRef.collection('participants').doc(from)), tx.get(tRef.collection('participants').doc(to))]);
    if (!t.exists) fail('tournament_not_found', 'not-found');
    if (t.get('status') !== 'running' || millis(t.get('matchesDeadline')) <= now.toMillis()) {
      fail('tournament_not_running', 'failed-precondition', `tournament_not_running:${t.get('name') || 'Tournament'}`);
    }
    if (!p0.exists || !p1.exists) fail('not_participant', 'permission-denied');
    if (!m.exists) fail('invalid_match_state', 'not-found');
    if (!((m.get('player0') === from && m.get('player1') === to) || (m.get('player0') === to && m.get('player1') === from))) fail('not_match_player', 'permission-denied');
    return { ref: mRef, data: m.data() };
  }
  function scheduled(match) {
    if (match.status === 'completed' || match.winner) fail('match_already_completed');
    if (ACTIVE.has(match.status)) fail('match_already_active');
    if (match.status !== 'scheduled') fail('invalid_match_state');
  }
  async function notPlaying(tx, users) {
    for (const uid of users) {
      for (const field of ['player0', 'player1']) {
        const q = db.collectionGroup('matches').where(field, '==', uid).where('status', 'in', [...ACTIVE]).limit(1);
        if (!(await tx.get(q)).empty) fail('opponent_playing');
      }
    }
  }
  async function create(data, context) {
    const from = uidOf(context), to = data?.toUid;
    if (!id(to) || from === to) fail('invalid_opponent', 'invalid-argument');
    const tournamentId = data?.tournamentId || null, matchPath = data?.matchPath || null;
    if (!!tournamentId !== !!matchPath) fail('invalid_match_state', 'invalid-argument');
    const result = await db.runTransaction(async tx => {
      const now = Timestamp.now();
      const refs = await people(tx, from, to, tournamentId);
      if (tournamentId) scheduled((await tournamentMatch(tx, tournamentId, matchPath, from, to, now)).data);
      // Presence is authoritative RTDB state; Last seen/heartbeat is not online.
      // Never accept client-supplied reachability or log notification addresses.
      const recipient = await tx.get(refs[1]);
      const invalidPush = ['NotRegistered', 'InvalidRegistration',
        'messaging/registration-token-not-registered', 'messaging/installation-id-not-registered',
        'messaging/invalid-registration-token'].includes(recipient.get('fcmErrorType'));
      const pushAvailable = !invalidPush && ['fcmInstallationId', 'fcmToken'].some(field =>
        typeof recipient.get(field) === 'string' && recipient.get(field).trim().length > 0);
      if (!pushAvailable && (await readPresence(to))?.state !== 'online') fail('opponent_unreachable');

      const pending = uid => db.collection('invitations').where('from', '==', uid).where('status', '==', 'pending').where('expireAt', '>', now).limit(1);
      const own = await tx.get(pending(from));
      if (!own.empty) {
        const previous = own.docs[0];
        if (previous.get('to') === to && (previous.get('matchPath') || null) === matchPath) return { inviteId: previous.id, reused: true };
        fail('invitation_pending', 'failed-precondition', 'sender_busy');
      }
      if (!(await tx.get(pending(to))).empty) fail('opponent_busy', 'failed-precondition', 'target_busy');
      await notPlaying(tx, [from, to]);
      const ref = db.collection('invitations').doc();
      tx.set(ref, { from, to, tournamentId, matchPath, status: 'pending',
        expireAt: Timestamp.fromMillis(now.toMillis() + INVITATION_VALIDITY_MS), createdAt: FieldValue.serverTimestamp() });
      // Shared participant documents serialize competing creations/acceptances,
      // including friendly invitations where no scheduled match doc exists.
      refs.forEach(user => tx.update(user, { invitationRevision: FieldValue.increment(1) }));
      return { inviteId: ref.id, reused: false };
    });
    if (!result.reused) emit('created', { tournamentId });
    return { ...result, serverNowMs: Timestamp.now().toMillis() };
  }
  async function accept(data, context) {
    const uid = uidOf(context), invitationId = data?.invitationId;
    if (!id(invitationId)) fail('invalid_invitation', 'invalid-argument');
    const ref = db.collection('invitations').doc(invitationId);
    const result = await db.runTransaction(async tx => {
      const now = Timestamp.now(), snapshot = await tx.get(ref);
      if (!snapshot.exists) fail('invitation_missing', 'not-found');
      const invite = snapshot.data();
      if (invite.to !== uid) fail('not_recipient', 'permission-denied');
      if (!id(invite.from)) fail('invalid_invitation');
      const refs = await people(tx, invite.from, uid, invite.tournamentId);
      // Repeated acceptance never writes or resets the already-created game.
      if (invite.status === 'accepted') {
        // Older friendly invitations did not save matchPath on acceptance.
        const legacy = !invite.acceptedMatchPath && !invite.matchPath && !invite.tournamentId
          ? await tx.get(db.collection('matches').where('invitationId', '==', invitationId).limit(1)) : null;
        const path = invite.acceptedMatchPath || invite.matchPath || legacy?.docs[0]?.ref.path;
        if (typeof path !== 'string') fail('invalid_match_state');
        const existing = await tx.get(db.doc(path));
        if (existing.exists && existing.get('invitationId') === invitationId
            && [existing.get('player0'), existing.get('player1')].includes(uid)) {
          return { matchPath: path, reused: true, tournamentId: invite.tournamentId };
        }
        fail('invalid_match_state');
      }
      if (invite.status !== 'pending') fail(invite.status === 'cancelled' ? 'invitation_cancelled' : 'invitation_expired');
      if (!Number.isFinite(millis(invite.expireAt))) fail('invalid_invitation');
      if (millis(invite.expireAt) <= now.toMillis()) fail('invitation_expired', 'deadline-exceeded');
      let match;
      if (invite.tournamentId) {
        match = await tournamentMatch(tx, invite.tournamentId, invite.matchPath, invite.from, uid, now);
        scheduled(match.data);
      } else {
        if (invite.matchPath) fail('invalid_match_state');
        match = { ref: db.collection('matches').doc() };
      }
      await notPlaying(tx, [invite.from, uid]);
      const patch = { status: 'active', invitationId, updatedAt: FieldValue.serverTimestamp(),
        remainingTime0: 300, remainingTime1: 300, turn: 0, turnStartTime: null };
      if (invite.tournamentId) tx.update(match.ref, patch);
      else tx.set(match.ref, { ...patch, player0: invite.from, player1: uid, winner: null,
        tournamentId: null, createdAt: FieldValue.serverTimestamp() });
      tx.set(match.ref.collection('moves').doc(), { x: 3, y: 4, p: 0, createdAt: FieldValue.serverTimestamp() });
      // Do not fill matchPath on friendly invites: old clients interpret that
      // field as a fixed tournament fixture when offering a rematch.
      tx.update(ref, { status: 'accepted', acceptedMatchPath: match.ref.path, acceptedAt: FieldValue.serverTimestamp() });
      refs.forEach(user => tx.update(user, { invitationRevision: FieldValue.increment(1) }));
      return { matchPath: match.ref.path, tournamentId: invite.tournamentId, reused: false };
    });
    if (!result.reused) { emit('accepted', result); if (result.tournamentId) emit('match_started', result); }
    return { matchPath: result.matchPath, serverNowMs: Timestamp.now().toMillis() };
  }
  async function terminal(data, context, status) {
    const uid = uidOf(context), invitationId = data?.invitationId;
    if (!id(invitationId)) fail('invalid_invitation', 'invalid-argument');
    const result = await db.runTransaction(async tx => {
      const ref = db.collection('invitations').doc(invitationId), s = await tx.get(ref);
      if (!s.exists) fail('invitation_missing', 'not-found');
      const invite = s.data();
      if (status === 'cancelled' ? invite.from !== uid : ![invite.from, invite.to].includes(uid)) fail('not_invitation_party', 'permission-denied');
      if (invite.status !== 'pending') return { status: invite.status, matchPath: invite.acceptedMatchPath || invite.matchPath || null, changed: false };
      if (status === 'expired' && (!Number.isFinite(millis(invite.expireAt)) || millis(invite.expireAt) > Timestamp.now().toMillis())) fail('not_expired');
      tx.update(ref, { status, resolvedAt: FieldValue.serverTimestamp(), cancellationSource: source(data?.source) });
      return { status, changed: true, tournamentId: invite.tournamentId };
    });
    if (result.changed) emit(status, result, 'success', 'none', { cancellation_source: source(data?.source) });
    return { ok: true, ...result, serverNowMs: Timestamp.now().toMillis() };
  }
  function wrap(stage, action) {
    return async (data, context) => {
      try { return await action(data, context); }
      catch (error) {
        const reason = error.details?.reason || (['unavailable', 'deadline-exceeded'].includes(error.code) ? 'temporary_failure' : 'unknown');
        emit(stage, { tournamentId: data?.tournamentId }, 'failure', reason);
        if (error instanceof HttpsError) throw error;
        throw new HttpsError('internal', 'temporary_failure', { reason: 'temporary_failure' });
      }
    };
  }
  async function inspect(data, context) {
    const uid = uidOf(context);
    if (!id(data?.invitationId)) fail('invalid_invitation', 'invalid-argument');
    const doc = await db.doc(`invitations/${data.invitationId}`).get();
    if (!doc.exists) fail('invitation_missing', 'not-found');
    const invite = doc.data();
    if (![invite.from, invite.to].includes(uid)) fail('not_invitation_party', 'permission-denied');
    let path = invite.acceptedMatchPath || invite.matchPath || null;
    if (invite.status === 'accepted' && !path && !invite.tournamentId) {
      const legacy = await db.collection('matches').where('invitationId', '==', data.invitationId).limit(1).get();
      path = legacy.docs[0]?.ref.path || null;
    }
    return { status: invite.status, matchPath: path,
      tournamentId: invite.tournamentId || null, isSender: invite.from === uid,
      expireAtMs: Number.isFinite(millis(invite.expireAt)) ? millis(invite.expireAt) : 0,
      serverNowMs: Timestamp.now().toMillis() };
  }
  return { create: wrap('created', create), accept: wrap('accepted', accept),
    inspect,
    cancel: wrap('cancelled', (d, c) => terminal(d, c, 'cancelled')),
    expire: wrap('expired', (d, c) => terminal(d, c, 'expired')) };
}
module.exports = { handlers, ACTIVE, millis };
