'use strict';

const INACTIVITY_WINDOW_MS = 20 * 60 * 1000;

function stale(status, now) {
  return status && !status.accountDeleted
    && typeof status.last_heartbeat === 'number'
    && status.last_heartbeat > 0
    && status.last_heartbeat < now - INACTIVITY_WINDOW_MS;
}

// Presence is not proof of logout or uninstall. A missing push target makes a
// background player unavailable for invitations, without inventing an FCM error.
async function expireUser({ uid, observed, now, firestore, rtdb }) {
  const recoverable = observed && !observed.accountDeleted && observed.state === 'offline'
    && observed.last_heartbeat === 0 && observed.offline_reason === 'missing_push_target'
    && observed.last_activity_at > 0;
  if (!stale(observed, now) && !recoverable) return false;
  const user = await firestore.collection('users').doc(uid).get();
  if (!user.exists || user.get('accountDeleted') === true) return false;
  const missingTarget = !user.get('fcmInstallationId') && !user.get('fcmToken');
  if (recoverable) {
    if (missingTarget) return false;
    const restored = await rtdb.ref(`status/${uid}`).transaction(current => {
      // The first callback may see an empty local cache, even when the server
      // has a record. Returning undefined would abort before contacting it.
      // A null proposal lets RTDB compare/retry with the authoritative value;
      // an actually absent server record remains absent (never resurrected).
      if (current === null) return null;
      if (current.accountDeleted || current.state !== 'offline'
          || current.last_heartbeat !== 0 || current.offline_reason !== 'missing_push_target'
          || current.offline_marked_at !== observed.offline_marked_at
          || current.last_activity_at !== observed.last_activity_at) return;
      const next = { ...current, last_heartbeat: current.last_activity_at };
      delete next.offline_reason;
      delete next.offline_marked_at;
      return next;
    });
    return restored.committed && restored.snapshot.exists();
  }
  if (!missingTarget && observed.state !== 'online') return false;

  const result = await rtdb.ref(`status/${uid}`).transaction(current => {
    if (current === null) return null;
    // A foreground return/heartbeat since the scan wins over this stale result.
    if (!stale(current, now) || current.last_heartbeat !== observed.last_heartbeat
        || current.state !== observed.state) return;
    if (!missingTarget) return { ...current, state: 'offline' };
    return {
      ...current,
      state: 'offline',
      last_heartbeat: 0,
      last_activity_at: Math.max(Number(current.last_activity_at) || 0, current.last_heartbeat),
      offline_reason: 'missing_push_target',
      offline_marked_at: now
    };
  });
  return result.committed && result.snapshot.exists();
}

module.exports = { expireUser, stale };
