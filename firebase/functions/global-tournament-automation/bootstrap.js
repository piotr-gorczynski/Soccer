'use strict';

const { validateSettings, validatePredecessor, validateRegulation } = require('./automation');
const PROJECTS = { dev: 'soccer-dev-1744877837', test: 'soccer-test-1753740291', prod: 'soccer-prod-1754048346' };
async function bootstrap(db, anchorId, enabled = false) {
  return db.runTransaction(async tx => {
    const ref = db.doc('settings/globalTournamentAutomation');
    const existing = await tx.get(ref);
    if (existing.exists) {
      // Deployment never changes an existing anchor or enabled/disabled decision.
      if (existing.get('enabled')) validateSettings(existing.data());
      return { status: 'preserved_existing_settings' };
    }
    if (!/^[A-Za-z0-9_-]{1,128}$/.test(anchorId || '')) throw Error('INITIAL_ANCHOR_REQUIRED');
    const anchor = await tx.get(db.doc(`tournaments/${anchorId}`));
    validatePredecessor(anchor.data());
    if (anchor.get('matchesDeadline').toMillis() <= Date.now()) throw Error('INITIAL_ANCHOR_EXPIRED');
    const regulation = await tx.get(db.doc(`regulations/${anchor.get('regulation')}`));
    validateRegulation(regulation.data());
    const settings = { enabled, anchorTournamentId: anchorId, maxParticipants: 10,
      matchDurationDays: 7, timeZone: 'Europe/Warsaw', eventContext: [] };
    validateSettings({ ...settings, enabled: true });
    tx.create(ref, settings);
    return { status: 'initialized', enabled, anchorTournamentId: anchorId };
  });
}
async function main() {
  const [environment, project, anchor = '', enabled = 'false'] = process.argv.slice(2);
  if (PROJECTS[environment] !== project || !['true', 'false'].includes(enabled)) throw Error('INVALID_BOOTSTRAP_TARGET');
  const { initializeApp, applicationDefault, deleteApp } = require('firebase-admin/app');
  const { getFirestore } = require('firebase-admin/firestore');
  const app = initializeApp({ projectId: project, credential: applicationDefault() });
  try { console.log(JSON.stringify(await bootstrap(getFirestore(app), anchor, enabled === 'true'))); }
  finally { await deleteApp(app); }
}
if (require.main === module) main().catch(() => { console.error('GLOBAL_AUTOMATION_BOOTSTRAP_FAILED'); process.exitCode = 1; });
module.exports = { bootstrap, PROJECTS };
