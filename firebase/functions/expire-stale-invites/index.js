const functions = require('firebase-functions');
const admin     = require('firebase-admin');
admin.initializeApp();

exports.expireStaleInvites = functions
  .region('us-central1')
  .pubsub.schedule('every 1 minutes')
  .timeZone('Europe/Warsaw')
  .onRun(async () => {
    const db = admin.firestore();
    const now = admin.firestore.Timestamp.now();

    const snapshot = await db.collection('invitations')
      .where('status', '==', 'pending')
      .where('expireAt', '<=', now)
      .limit(200)
      .get();

    if (snapshot.empty) {
      console.log('👌 No expired invites found this run');
      return null;
    }

    let expired = 0;
    for (const candidate of snapshot.docs) {
      const changed = await db.runTransaction(async tx => {
        const current = await tx.get(candidate.ref);
        if (!current.exists || current.get('status') !== 'pending'
            || !current.get('expireAt') || current.get('expireAt').toMillis() > admin.firestore.Timestamp.now().toMillis()) return null;
        tx.update(candidate.ref, { status: 'expired', resolvedAt: admin.firestore.FieldValue.serverTimestamp(), cancellationSource: 'scheduler' });
        return { tournamentId: current.get('tournamentId') || null };
      });
      if (changed !== null) {
        expired++;
        functions.logger.info('invitation_lifecycle', { stage: 'expired', outcome: 'success', reason: 'none',
          invitation_type: changed.tournamentId ? 'tournament' : 'friendly', ...(changed.tournamentId ? { tournament_id: changed.tournamentId } : {}), cancellation_source: 'scheduler' });
      }
    }
    console.log(`Expired ${expired} stale invitations`);
    return null;
  });
