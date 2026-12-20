'use strict';

const { randomUUID, createHash } = require('node:crypto');
const { anonymous, lastActivityMillis } = require('./activity');
const INACTIVITY_MS = 24 * 60 * 60 * 1000;
const REASON = 'inactive_anonymous_fcm_not_registered';
const hasTarget = p => Boolean(p.fcmInstallationId || p.fcmToken);
const deleted = p => p.accountDeleted === true || p.accountRemoved === true;
const millis = t => t?.toMillis?.() ?? NaN;

function createSummary() {
  return Object.fromEntries(['authUsersScanned', 'inactiveCandidates', 'skippedRecentlyActive',
    'skippedUnknownActivity', 'skippedMissingFirestoreUser', 'skippedDeletedAccount',
    'skippedMissingFcmTarget', 'probesAcceptedByFcm', 'notRegistered', 'invalidRegistration',
    'targetChangedBeforeInvalidation', 'presenceMarkedOffline', 'presencePreservedAfterNewHeartbeat',
    'anonymousNotRegistered', 'tournamentRegistrationsRemoved', 'withdrawalsSkippedRenewedActivity',
    'withdrawalsSkippedLinkedOrRestored', 'withdrawalsSkippedRegistrationClosed',
    'withdrawalsSkippedFixtures', 'probeFailures', 'processingErrors'].map(k => [k, 0]));
}
function classifyFcmError(code) {
  if (['messaging/registration-token-not-registered', 'messaging/installation-id-not-registered'].includes(code)) return 'NotRegistered';
  return code === 'messaging/invalid-registration-token' ? 'InvalidRegistration' : null;
}
function inactive(user, profile, status, now) {
  const last = lastActivityMillis(user, profile, status);
  return !user.disabled && !deleted(profile) && !status.accountDeleted
    && status.state !== 'online' && last > 0 && now - last >= INACTIVITY_MS;
}
async function readState(uid, { auth, db, rtdb }) {
  // Failure propagates; absence of telemetry never becomes invented inactivity.
  const [user, doc, presence] = await Promise.all([
    auth.getUser(uid), db.doc(`users/${uid}`).get(), rtdb.ref(`status/${uid}`).get()
  ]);
  return { user, doc, profile: doc.data() || {}, status: presence.val() || {} };
}
function guard(state, evidence, now) {
  if (!state.doc.exists || deleted(state.profile) || state.user.disabled
      || !anonymous(state.user) || (state.profile.method && state.profile.method !== 'anonymous')
      || hasTarget(state.profile) || state.profile.fcmInvalidation?.id !== evidence.id
      || state.profile.fcmInvalidation?.type !== 'NotRegistered') return 'linked_or_restored';
  if (!inactive(state.user, state.profile, state.status, now)
      || lastActivityMillis(state.user, state.profile, state.status) > evidence.lastActivity) return 'renewed_activity';
  return null;
}
function countSkip(summary, reason) {
  const key = { linked_or_restored: 'withdrawalsSkippedLinkedOrRestored',
    renewed_activity: 'withdrawalsSkippedRenewedActivity', closed: 'withdrawalsSkippedRegistrationClosed',
    fixtures: 'withdrawalsSkippedFixtures' }[reason];
  if (key) summary[key]++;
}

async function withdrawRegistrations(uid, evidence, deps, summary) {
  const { db, auth, rtdb, FieldValue, now } = deps;
  const tournaments = await db.collection('tournaments').where('status', '==', 'registering').get();
  for (const candidate of tournaments.docs) {
    const outcome = await db.runTransaction(async tx => {
      const tRef = candidate.ref, pRef = tRef.collection('participants').doc(uid);
      const [t, participant, userDoc] = await Promise.all([
        tx.get(tRef), tx.get(pRef), tx.get(db.doc(`users/${uid}`))
      ]);
      if (!participant.exists) return 'absent';
      if (!t.exists || t.get('status') !== 'registering' || t.get('startedAt')
          || !Number.isFinite(millis(t.get('registrationDeadline')))
          || millis(t.get('registrationDeadline')) <= now()) return 'closed';
      const fixtures = await tx.get(tRef.collection('matches').limit(1));
      if (!fixtures.empty) return 'fixtures';
      const participants = await tx.get(tRef.collection('participants'));
      // Re-read Auth and RTDB on EACH Firestore retry, immediately before writes.
      // These stores cannot share a transaction; see the documented commit gap.
      const [user, presence] = await Promise.all([
        auth.getUser(uid), rtdb.ref(`status/${uid}`).get()
      ]);
      const skip = guard({ user, doc: userDoc, profile: userDoc.data() || {}, status: presence.val() || {} }, evidence, now());
      if (skip) return skip;
      if (millis(t.get('registrationDeadline')) <= now()) return 'closed';
      const key = createHash('sha256').update(`${tRef.id}:${uid}:${participant.createTime?.seconds}:${participant.createTime?.nanoseconds}`).digest('hex');
      // Root collection is denied by existing client rules. Tournament subtree
      // reads are broadly allowed, so private acceptance evidence must not go there.
      const audit = db.collection('tournamentParticipantWithdrawals').doc(key);
      tx.create(audit, { userId: uid, tournamentId: tRef.id, reason: REASON, withdrawnAt: FieldValue.serverTimestamp(),
        lastActivityAt: new Date(evidence.lastActivity), registration: participant.data(),
        invalidationId: evidence.id });
      tx.delete(pRef);
      // Same parent document is written by join/leave/start, serializing them.
      tx.update(tRef, { participantsCount: participants.size - 1 });
      return 'removed';
    });
    if (outcome === 'removed') summary.tournamentRegistrationsRemoved++;
    else countSkip(summary, outcome);
  }
}

async function invalidate(uid, targetField, targetValue, errorType, observedActivity, deps, summary) {
  const { db, rtdb, FieldValue, now } = deps;
  const evidence = { id: randomUUID(), lastActivity: observedActivity };
  const invalidated = await db.runTransaction(async tx => {
    const ref = db.doc(`users/${uid}`), current = await tx.get(ref);
    if (!current.exists || deleted(current.data()) || current.get(targetField) !== targetValue) return false;
    tx.update(ref, { [targetField]: FieldValue.delete(), fcmErrorType: errorType,
      fcmErrorDate: FieldValue.serverTimestamp(),
      fcmInvalidation: { id: evidence.id, type: errorType, lastActivity: observedActivity,
        at: FieldValue.serverTimestamp() } });
    return true;
  });
  if (!invalidated) { summary.targetChangedBeforeInvalidation++; return; }
  if (errorType !== 'NotRegistered') return;
  const state = await readState(uid, deps);
  // Keep presence if a second registration remains, linking occurred or activity advanced.
  if (hasTarget(state.profile) || !inactive(state.user, state.profile, state.status, now())
      || lastActivityMillis(state.user, state.profile, state.status) > observedActivity) {
    summary.presencePreservedAfterNewHeartbeat++;
  } else {
    const result = await rtdb.ref(`status/${uid}`).transaction(current => {
      if (current === null) return null; // cold cache/server retry, never invent a status
      if (current.accountDeleted || current.state === 'online'
          || Number(current.last_heartbeat || 0) > observedActivity
          || Number(current.last_activity_at || 0) > observedActivity) return;
      if (current.state === 'offline' && current.last_heartbeat === 0) return;
      return { ...current, state: 'offline', last_heartbeat: 0,
        last_activity_at: Math.max(observedActivity, Number(current.last_activity_at) || 0, Number(current.last_heartbeat) || 0),
        offline_reason: 'fcm_not_registered' };
    }, undefined, false);
    if (result.committed && result.snapshot.exists()) summary.presenceMarkedOffline++;
  }
  if (!anonymous(state.user)) { countSkip(summary, 'linked_or_restored'); return; }
  summary.anonymousNotRegistered++;
  const skip = guard(state, evidence, now());
  if (skip) { countSkip(summary, skip); return; }
  await withdrawRegistrations(uid, evidence, deps, summary);
}

async function probeUser(listed, deps, summary) {
  const { messaging, now, logger = console } = deps;
  try {
    // Auth-only fast path is safe only when it proves RECENT activity.
    if (lastActivityMillis(listed) > 0 && now() - lastActivityMillis(listed) < INACTIVITY_MS) {
      summary.skippedRecentlyActive++; return;
    }
    const state = await readState(listed.uid, deps);
    if (!state.doc.exists) { summary.skippedMissingFirestoreUser++; return; }
    if (deleted(state.profile)) { summary.skippedDeletedAccount++; return; }
    const activity = lastActivityMillis(state.user, state.profile, state.status);
    if (!activity) { summary.skippedUnknownActivity++; return; }
    if (!inactive(state.user, state.profile, state.status, now())) { summary.skippedRecentlyActive++; return; }
    summary.inactiveCandidates++;
    if (!hasTarget(state.profile)) {
      summary.skippedMissingFcmTarget++;
      const proof = state.profile.fcmInvalidation;
      // Retry an interrupted withdrawal only with our durable definitive probe
      // evidence. Legacy errors/missing identifiers alone never qualify.
      if (proof?.type === 'NotRegistered' && typeof proof.id === 'string'
          && Number.isFinite(proof.lastActivity) && proof.lastActivity > 0) {
        const skip = guard(state, proof, now());
        if (skip) countSkip(summary, skip);
        else await withdrawRegistrations(listed.uid, proof, deps, summary);
      }
      return;
    }
    const field = state.profile.fcmInstallationId ? 'fcmInstallationId' : 'fcmToken';
    const value = state.profile[field];
    let errorType;
    try {
      await messaging.send({ ...(field === 'fcmInstallationId' ? { fid: value } : { token: value }),
        data: { type: 'start', purpose: 'fcm_registration_probe' }, android: { priority: 'normal' } });
      summary.probesAcceptedByFcm++; return;
    } catch (error) {
      errorType = classifyFcmError(error.code);
      // SDK messages can contain target identifiers; log controlled codes only.
      logger.info('Inactive FCM probe', { uid: listed.uid, outcome: errorType || 'temporary_or_unknown_failure' });
      if (!errorType) { summary.probeFailures++; return; }
    }
    summary[errorType === 'NotRegistered' ? 'notRegistered' : 'invalidRegistration']++;
    await invalidate(listed.uid, field, value, errorType, activity, deps, summary);
  } catch {
    summary.processingErrors++;
    logger.error('Inactive FCM verification processing failed', { uid: listed.uid, outcome: 'processing_error' });
  }
}

module.exports = { INACTIVITY_MS, REASON, createSummary, classifyFcmError, inactive, probeUser,
  withdrawRegistrations, guard };
