'use strict';
const { createHash } = require('node:crypto');
const RETENTION_MS = 30 * 86400000;
const kinds = new Set(['invite', 'tournament_started', 'support_reply', 'tournament_winner']);
const identifier = (kind, key, uid) => 'p_' + createHash('sha256').update(JSON.stringify(['push-v1', kind, key, uid])).digest('hex');
const safeCode = code => /^messaging\/[a-z-]{1,70}$/.test(code || '') ? code : 'send_error';

/** Observability must not block an otherwise valid business notification. */
async function sendTracked({ db, messaging, FieldValue, uid, kind, key, message,
  tournamentId = null, now = Date.now, logger = console }) {
  if (!kinds.has(kind) || !uid || !key) throw Error('INVALID_TRACKED_PUSH');
  const id = identifier(kind, key, uid), ref = db.collection('pushDeliveries').doc(id);
  const at = now();
  let claim;
  try {
    claim = await db.runTransaction(async tx => {
      const current = await tx.get(ref);
      if (current.exists && current.get('fcmAcceptedAt')) return { accepted: current.get('fcmMessageId') || 'previously_accepted' };
      if (current.exists && current.get('leaseUntil') > at) return { busy: true };
      const ttl = message.android?.ttl;
      tx.set(ref, { ...(!current.exists ? { userId: uid, kind, tournamentId,
        createdAt: new Date(at), validUntil: Number.isFinite(ttl) ? new Date(at + Math.max(0, ttl)) : null,
        deleteAfter: new Date(at + RETENTION_MS) } : {}),
      leaseUntil: at + 120000, attemptCount: FieldValue.increment(1), lastAttemptAt: FieldValue.serverTimestamp() }, { merge: true });
      return { claimed: true };
    });
  } catch {
    logger.warn('Push tracking unavailable; sending without tracking', { kind });
    return messaging.send(message); // no tracking fields without an authorized ledger record
  }
  if (claim.accepted) return claim.accepted;
  if (claim.busy) throw Error('PUSH_SEND_IN_FLIGHT');
  let result;
  try {
    result = await messaging.send({ ...message, data: { ...message.data, pushMessageId: id, pushKind: kind } });
  } catch (error) {
    // Unknown/transient failure is separate from definitive invalid registration.
    try { await ref.set({ leaseUntil: 0, lastErrorCode: safeCode(error.code), lastFailureAt: FieldValue.serverTimestamp() }, { merge: true }); }
    catch { logger.warn('Push failure observation unavailable', { kind }); }
    throw error; // existing caller retains its registration/presence error handling
  }
  try { await ref.set({ leaseUntil: 0, fcmAcceptedAt: FieldValue.serverTimestamp(), fcmMessageId: result }, { merge: true }); }
  catch { logger.warn('FCM accepted but tracking update unavailable', { kind }); }
  return result;
}

function handlers(db, FieldValue, HttpsError, now = Date.now) {
  const fail = code => { throw new HttpsError(code, 'Push observation unavailable.'); };
  async function acknowledge(data, context) {
    if (!context.auth?.uid) fail('unauthenticated');
    if (!data || Object.keys(data).some(k => !['messageId', 'stage', 'permission', 'channel', 'analyticsAllowed'].includes(k))
        || !/^p_[a-f0-9]{64}$/.test(data.messageId || '') || !['received', 'tapped'].includes(data.stage)
        || !['enabled', 'disabled', 'unknown'].includes(data.permission)
        || !['enabled', 'disabled', 'unknown', 'not_applicable'].includes(data.channel)
        || data.analyticsAllowed !== true) fail('invalid-argument');
    return db.runTransaction(async tx => {
      const ref = db.collection('pushDeliveries').doc(data.messageId);
      const [delivery, user] = await Promise.all([tx.get(ref), tx.get(db.collection('users').doc(context.auth.uid))]);
      // Do not leak whether another user's message exists.
      if (!delivery.exists || delivery.get('userId') !== context.auth.uid) fail('permission-denied');
      if (!user.exists || user.get('accountDeleted') === true || user.get('accountRemoved') === true) fail('permission-denied');
      if (!delivery.get('deleteAfter')?.toMillis || delivery.get('deleteAfter').toMillis() <= now()) fail('failed-precondition');
      const field = data.stage === 'received' ? 'clientReceipt' : 'clientTap';
      if (delivery.get(field)) return { ok: true, duplicate: true };
      tx.update(ref, { [field]: { observedAt: FieldValue.serverTimestamp(),
        permission: data.permission, channel: data.channel,
        acknowledgedAfterExpiry: delivery.get('validUntil')?.toMillis ? delivery.get('validUntil').toMillis() < now() : null } });
      return { ok: true, duplicate: false };
    });
  }
  async function cleanup() {
    let deleted = 0;
    // Bounded work per invocation, no client writes/TTL configuration required.
    for (let page = 0; page < 10; page++) {
      const rows = await db.collection('pushDeliveries').where('deleteAfter', '<=', new Date(now())).limit(200).get();
      if (rows.empty) break;
      const batch = db.batch(); rows.docs.forEach(d => batch.delete(d.ref)); await batch.commit(); deleted += rows.size;
    }
    const remaining = await db.collection('pushDeliveries').where('deleteAfter', '<=', new Date(now())).limit(1).get();
    return { deleted, backlog: !remaining.empty };
  }
  return { acknowledge, cleanup };
}
module.exports = { sendTracked, handlers, identifier, RETENTION_MS };
