'use strict';

// Every membership mutation writes the tournament document. Reading it and the
// participants query in the SAME transaction as fixtures prevents stale pairings.
async function generateRoundRobin(db, tournamentRef, Timestamp) {
  return db.runTransaction(async tx => {
    const tournament = await tx.get(tournamentRef), now = Timestamp.now();
    if (!tournament.exists || tournament.get('status') !== 'registering'
        || tournament.get('format') !== 'RoundRobin'
        || !tournament.get('registrationDeadline')?.toMillis
        || tournament.get('registrationDeadline').toMillis() > now.toMillis()) return false;
    const existing = await tx.get(tournamentRef.collection('matches').limit(1));
    if (!existing.empty) return false;
    const parts = await tx.get(tournamentRef.collection('participants'));
    const ids = parts.docs.map(d => d.id);
    if (ids.length * (ids.length - 1) / 2 + 1 > 500) throw Error('ROUND_ROBIN_ATOMIC_WRITE_LIMIT');
    for (let i = 0; i < ids.length; i++) {
      for (let j = i + 1; j < ids.length; j++) {
        tx.create(tournamentRef.collection('matches').doc(), {
          player0: ids[i], player1: ids[j], status: 'scheduled', createdAt: now
        });
      }
    }
    tx.update(tournamentRef, { status: 'running', startedAt: now, participantsCount: ids.length });
    return true;
  });
}
module.exports = { generateRoundRobin };
