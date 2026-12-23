const functions = require("firebase-functions/v1");
const { initializeApp } = require("firebase-admin/app");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { getDatabase } = require("firebase-admin/database");
const MAX_INVITATION_PUSH_TTL_MS = 3 * 60 * 1000;

initializeApp();

const db = getFirestore();
const messaging = getMessaging();
const rtdb = getDatabase();
const { sendTracked } = require('./push-observability');

async function invalidateFcmTarget(userId, targetField, targetValue, fcmErrorType, sendStartedAt) {
  const userRef = db.doc(`users/${userId}`);
  const targetWasInvalidated = await db.runTransaction(async transaction => {
    const currentUser = await transaction.get(userRef);
    if (!currentUser.exists || currentUser.get(targetField) !== targetValue) {
      return false;
    }

    transaction.update(userRef, {
      [targetField]: FieldValue.delete(),
      fcmErrorType,
      fcmErrorDate: FieldValue.serverTimestamp()
    });
    return true;
  });

  if (!targetWasInvalidated || fcmErrorType !== 'NotRegistered') {
    return targetWasInvalidated;
  }

  const statusRef = rtdb.ref(`status/${userId}`);
  const presenceResult = await statusRef.transaction(currentStatus => {
    const lastHeartbeat = Number(currentStatus?.last_heartbeat || 0);
    if (lastHeartbeat > sendStartedAt) {
      return;
    }
    return { ...(currentStatus || {}), state: 'offline', last_heartbeat: 0 };
  });

  console.log(`[sendInviteNotification] Presence invalidation for user ${userId}`, {
    committed: presenceResult.committed,
    sendStartedAt
  });
  return true;
}

exports.sendInviteNotification = functions.firestore
  .document('invitations/{inviteId}')
  .onCreate(async (snap, context) => {
    const inviteId = context.params.inviteId;
    const inviteData = snap.data();
    if (typeof inviteData.copiedByEnvironmentSync === 'string') return null;
    
    // Log the start of execution
    console.log(`[sendInviteNotification] Processing invitation ${inviteId}`, {
      from: inviteData.from,
      to: inviteData.to
    });

    const { from, to } = inviteData;
    const sendStartedAt = Date.now();
    let attemptedTargetField;
    let attemptedTargetValue;

    // Validate required fields
    if (!from || !to) {
      console.error(`[sendInviteNotification] Missing required fields in invitation ${inviteId}`, {
        hasFrom: !!from,
        hasTo: !!to
      });
      return null;
    }

    try {
      // A queued creation event must not notify a player who has since blocked the sender.
      const [outgoingBlock, incomingBlock, currentInvite] = await Promise.all([
        db.doc(`users/${from}/blocks/${to}`).get(),
        db.doc(`users/${to}/blocks/${from}`).get(),
        snap.ref.get()
      ]);
      if (outgoingBlock.exists || incomingBlock.exists || currentInvite.get('status') !== 'pending') return null;
      // Look up both users in parallel
      const [fromDoc, toDoc] = await Promise.all([
        db.doc(`users/${from}`).get(),
        db.doc(`users/${to}`).get()
      ]);

      // Check if user documents exist
      if (!fromDoc.exists) {
        console.error(`[sendInviteNotification] From user not found: ${from} for invitation ${inviteId}`);
        return null;
      }

      if (!toDoc.exists) {
        console.error(`[sendInviteNotification] To user not found: ${to} for invitation ${inviteId}`);
        return null;
      }

      const deadline = currentInvite.get('expireAt')?.toMillis?.();
      if (!Number.isFinite(deadline) || deadline <= Date.now()) {
        functions.logger.info('invitation_lifecycle', { stage: 'fcm_submitted', outcome: 'skipped', reason: 'invitation_expired', invitation_type: inviteData.tournamentId ? 'tournament' : 'friendly', ...(inviteData.tournamentId ? { tournament_id: inviteData.tournamentId } : {}) });
        return null;
      }
      const fromNickname      = fromDoc.get('nickname') ?? 'Someone';
      const fcmInstallationId = toDoc.get('fcmInstallationId');
      const fcmToken          = toDoc.get('fcmToken');

      if (!fcmInstallationId && !fcmToken) {
        functions.logger.info("invitation_lifecycle", { stage: "fcm_submitted", outcome: "skipped", reason: "push_unavailable", invitation_type: inviteData.tournamentId ? "tournament" : "friendly", ...(inviteData.tournamentId ? { tournament_id: inviteData.tournamentId } : {}) });
        console.log(`[sendInviteNotification] No FCM target for user ${to}, skipping notification for invitation ${inviteId}`);
        return null;
      }

      const message = {
        ...(fcmInstallationId ? { fid: fcmInstallationId } : { token: fcmToken }),
        data : {
          type:  'invite',
          inviteId,
          fromNickname,
          expireAtMs: String(deadline),
          ...(inviteData.tournamentId ? { tournamentId: inviteData.tournamentId } : {}),
          // Retained for clients released before invitations were localized
          // on-device. Current clients render these strings in the language
          // selected in the application.
          title: 'Game Invitation',
          body:  `${fromNickname} invited you to play!`
        },
        android: { priority: 'high', ttl: Math.min(MAX_INVITATION_PUSH_TTL_MS, Math.max(0, deadline - Date.now())) }
      };

      attemptedTargetField = fcmInstallationId ? 'fcmInstallationId' : 'fcmToken';
      attemptedTargetValue = fcmInstallationId || fcmToken;

      console.log(`[sendInviteNotification] Sending notification for invitation ${inviteId}`, {
        to: to,
        fromNickname: fromNickname,
        targetType: fcmInstallationId ? 'fid' : 'legacy-token'
      });

      // Recheck remaining lifetime after reads; FCM acceptance is not delivery.
      if (deadline <= Date.now()) return null;
      message.android.ttl = Math.min(MAX_INVITATION_PUSH_TTL_MS, deadline - Date.now());
      const result = await sendTracked({ db, messaging, FieldValue, uid: to, kind: 'invite',
        key: inviteId, tournamentId: inviteData.tournamentId || null, message, logger: functions.logger });
      functions.logger.info('invitation_lifecycle', { stage: 'fcm_submitted', outcome: 'success', reason: 'none',
        invitation_type: inviteData.tournamentId ? 'tournament' : 'friendly', ...(inviteData.tournamentId ? { tournament_id: inviteData.tournamentId } : {}) });
      console.log(`[sendInviteNotification] Successfully sent notification for invitation ${inviteId}`, {
        messageId: result
      });
      
      return result;
    } catch (error) {
      functions.logger.info('invitation_lifecycle', { stage: 'fcm_submitted', outcome: 'failure',
        reason: ['messaging/registration-token-not-registered', 'messaging/installation-id-not-registered'].includes(error.code) ? 'push_unavailable' : 'temporary_failure',
        invitation_type: inviteData.tournamentId ? 'tournament' : 'friendly', ...(inviteData.tournamentId ? { tournament_id: inviteData.tournamentId } : {}) });
      // Handle FCM-specific errors
      if (error.code === 'messaging/registration-token-not-registered' ||
          error.code === 'messaging/installation-id-not-registered' ||
          error.code === 'messaging/invalid-registration-token') {
        console.error(`[sendInviteNotification] Invalid or expired FCM token for user ${to}, invitation ${inviteId}`, {
          errorCode: error.code,
          errorMessage: error.message
        });
        
        // Store error information in user document
        try {
          const fcmErrorType = error.code === 'messaging/registration-token-not-registered' ||
            error.code === 'messaging/installation-id-not-registered'
            ? 'NotRegistered' 
            : 'InvalidRegistration';

          const invalidated = await invalidateFcmTarget(
            to,
            attemptedTargetField,
            attemptedTargetValue,
            fcmErrorType,
            sendStartedAt
          );
          
          console.log(`[sendInviteNotification] Stored FCM error info for user ${to}`, {
            fcmErrorType: fcmErrorType,
            invalidated
          });
        } catch (updateError) {
          console.error(`[sendInviteNotification] Failed to update user document with FCM error for user ${to}`, {
            errorCode: updateError.code,
            errorMessage: updateError.message
          });
        }
        
        return null;
      }

      // Log any other errors with full details
      console.error(`[sendInviteNotification] Failed to send notification for invitation ${inviteId}`, {
        from: from,
        to: to,
        errorCode: error.code,
        errorMessage: error.message,
        errorStack: error.stack
      });
      
      // Re-throw to let Firebase Functions handle the retry logic
      throw error;
    }
});
