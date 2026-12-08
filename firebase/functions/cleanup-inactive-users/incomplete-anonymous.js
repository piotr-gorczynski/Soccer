'use strict';

const THIRTY_DAYS_MS = 30 * 24 * 60 * 60 * 1000;

function anonymous(user) {
  return Array.isArray(user?.providerData) && user.providerData.length === 0
    && !user.email && !user.phoneNumber;
}

function hasNickname(profile) {
  return typeof profile?.nickname === 'string' && profile.nickname.trim().length > 0;
}

function millis(value) {
  if (value?.toMillis) return value.toMillis();
  if (value instanceof Date) return value.getTime();
  if (typeof value === 'number') return value;
  if (typeof value === 'string') return Date.parse(value);
  return NaN;
}

function lastActivityMillis(user, profile = {}, status = {}) {
  const values = [user?.metadata?.creationTime, user?.metadata?.lastSignInTime,
    user?.metadata?.lastRefreshTime, status?.last_heartbeat, status?.last_activity_at,
    profile?.termsAcceptanceDate,
    ...Object.values(profile?.appVariants || {}).map(variant => variant?.lastSeenAt)];
  return Math.max(0, ...values.map(millis).filter(value => Number.isFinite(value) && value > 0));
}

// Used by the legacy named/registered-account path as well. A failed read must
// propagate: falling back to lastSignInTime could delete a returning player.
async function readCleanupActivity({ auth, db, rtdb, uid, now }) {
  const [user, userDoc, presence] = await Promise.all([
    auth.getUser(uid), db.collection('users').doc(uid).get(), rtdb.ref(`status/${uid}`).get()
  ]);
  const profile = userDoc.exists ? userDoc.data() : {};
  const status = presence.val() || {};
  const lastActivity = lastActivityMillis(user, profile, status);
  return { user, userDoc, status, lastActivity,
    inactive: profile.accountDeleted !== true && status.accountDeleted !== true
      && status.state !== 'online' && lastActivity > 0 && now - lastActivity > THIRTY_DAYS_MS };
}

async function markInactiveOffline({ rtdb, uid, observed }) {
  if (observed.state === 'offline') return { changed: false, reason: 'already_offline' };
  if (!observed.state || observed.state === 'online' || observed.accountDeleted) {
    return { changed: false, reason: 'state_changed_or_missing' };
  }
  const result = await rtdb.ref(`status/${uid}`).transaction(current => {
    // A cold transaction cache may initially be null. Let the server retry;
    // an actually absent record stays absent and is never recreated.
    if (current === null) return null;
    if (current.state === 'offline' || current.state === 'online' || current.accountDeleted
        || current.state !== observed.state || current.last_heartbeat !== observed.last_heartbeat
        || current.last_activity_at !== observed.last_activity_at) return;
    return { ...current, state: 'offline', last_heartbeat: 0,
      last_activity_at: Math.max(Number(current.last_activity_at) || 0,
        Number(current.last_heartbeat) || 0) };
  }, undefined, false);
  return result.committed && result.snapshot.val()?.state === 'offline'
    ? { changed: true, reason: 'marked_offline' }
    : { changed: false, reason: 'state_changed_or_missing' };
}

function eligible(user, profile, status, now) {
  const lastActivity = lastActivityMillis(user, profile, status);
  return anonymous(user) && !hasNickname(profile) && profile?.accountDeleted !== true
    && status?.accountDeleted !== true && status?.state !== 'online'
    && lastActivity > 0 && now - lastActivity > THIRTY_DAYS_MS;
}

// Keep every financial/support link, including historical records, rather than
// guessing which retention or dispute conditions permit account deletion.
async function hasAdditionalLinks(db, uid) {
  for (const name of ['payments', 'supportTickets']) {
    if (!(await db.collection(name).where('userId', '==', uid).limit(1).get()).empty) return true;
  }
  return !(await db.collection('users').doc(uid).collection('friends').limit(1).get()).empty;
}

async function cleanupIncompleteAnonymous({ user, auth, db, rtdb, now, canDelete, deleteAccount }) {
  if (!anonymous(user)) return { handled: false };
  const uid = user.uid;
  const read = async () => {
    const [current, profile, presence] = await Promise.all([
      auth.getUser(uid), db.collection('users').doc(uid).get(), rtdb.ref(`status/${uid}`).get()
    ]);
    return { user: current, profile: profile.exists ? profile.data() : {}, status: presence.val() || {} };
  };
  let state = await read();
  if (!anonymous(state.user)) return { handled: true, outcome: 'changed' };
  if (hasNickname(state.profile)) return { handled: false };
  if (!eligible(state.user, state.profile, state.status, now)) return { handled: true, outcome: 'not_eligible' };
  if (!await canDelete(uid) || await hasAdditionalLinks(db, uid)) {
    return { handled: true, outcome: 'linked_records' };
  }
  // Relationship checks can take time. Re-read Auth and activity immediately
  // before deletion so account linking, nickname completion or a return wins.
  state = await read();
  if (!eligible(state.user, state.profile, state.status, now)) return { handled: true, outcome: 'changed' };
  await deleteAccount(uid);
  return { handled: true, outcome: 'deleted' };
}

module.exports = { THIRTY_DAYS_MS, anonymous, hasNickname, lastActivityMillis, readCleanupActivity, markInactiveOffline, eligible,
  hasAdditionalLinks, cleanupIncompleteAnonymous };
