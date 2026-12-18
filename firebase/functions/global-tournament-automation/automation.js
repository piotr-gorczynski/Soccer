'use strict';

const { createHash, randomUUID } = require('node:crypto');
const { validateTitle, normalizeTitle } = require('./title');
const SETTINGS = 'settings/globalTournamentAutomation';
const DAY = 86400000;
const LEASE = 180000;
const fail = code => { throw Object.assign(new Error(code), { code }); };
const millis = value => value?.toMillis?.();
const globalOnly = data => Array.isArray(data?.visibleInFlavours)
  && data.visibleInFlavours.length === 1 && data.visibleInFlavours[0] === 'global';
const safeId = id => typeof id === 'string' && /^[A-Za-z0-9_-]{1,128}$/.test(id);
const successorId = id => `global_next_${createHash('sha256').update(id).digest('hex').slice(0, 40)}`;
const calendarDay = value => new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Europe/Warsaw', year: 'numeric', month: '2-digit', day: '2-digit'
}).format(new Date(value));
function previousDay(value) {
  const parts = calendarDay(value).split('-').map(Number);
  return new Date(Date.UTC(parts[0], parts[1] - 1, parts[2] - 1)).toISOString().slice(0, 10);
}
function validateSettings(settings) {
  if (!settings || settings.enabled !== true) return false;
  if (!safeId(settings.anchorTournamentId) || settings.timeZone !== 'Europe/Warsaw'
      || settings.matchDurationDays !== 7 || !Number.isInteger(settings.maxParticipants)
      || settings.maxParticipants < 2 || settings.maxParticipants > 100) fail('INVALID_SETTINGS');
  const events = settings.eventContext || [];
  if (!Array.isArray(events) || events.length > 10 || events.some(e =>
    !e || typeof e.label !== 'string' || !/^[A-Za-z0-9 ,'-]{1,120}$/.test(e.label)
    || !/^\d{4}-\d{2}-\d{2}$/.test(e.startDate || '')
    || !/^\d{4}-\d{2}-\d{2}$/.test(e.endDate || '')
    || !Number.isFinite(Date.parse(e.startDate)) || !Number.isFinite(Date.parse(e.endDate))
    || new Date(e.startDate).toISOString().slice(0, 10) !== e.startDate
    || new Date(e.endDate).toISOString().slice(0, 10) !== e.endDate
    || e.endDate < e.startDate)) fail('INVALID_EVENT_CONTEXT');
  return true;
}
function validatePredecessor(p) {
  if (!globalOnly(p) || p.format !== 'RoundRobin' || p.prizePool?.enabled === true
      || !['registering', 'running'].includes(p.status) || !safeId(p.regulation)
      || typeof p.name !== 'string' || !p.name.trim() || p.name.length > 200
      || !Number.isSafeInteger(millis(p.registrationDeadline))
      || !Number.isSafeInteger(millis(p.matchesDeadline))
      || millis(p.matchesDeadline) <= millis(p.registrationDeadline)) fail('INVALID_PREDECESSOR');
}
function validateRegulation(r) {
  if (!r || r.status !== 'active' || r.prizeRules?.cashPrizesEnabled === true
      || r.prizePool?.enabled === true || (r.market && !['GLOBAL', 'global'].includes(r.market))
      || (r.visibleInFlavours && !globalOnly(r))) fail('INVALID_REGULATION');
}
function dueState(p, now) {
  if (millis(p.matchesDeadline) <= now) return 'expired';
  const day = calendarDay(now), due = previousDay(millis(p.registrationDeadline));
  return day < due ? 'not_due' : day === due ? 'due' : 'catch_up';
}
function findManualSuccessor(docs, anchorId, p, expectedId) {
  const candidates = docs.filter(d => d.id !== anchorId && d.id !== expectedId
    && globalOnly(d.data()) && ['registering', 'running'].includes(d.get('status'))
    && millis(d.get('registrationDeadline')) >= millis(p.registrationDeadline));
  if (!candidates.length) return null;
  if (candidates.length !== 1) fail('SUCCESSOR_CONFLICT');
  const d = candidates[0], value = d.data();
  if (millis(value.registrationDeadline) !== millis(p.matchesDeadline)
      || value.format !== 'RoundRobin' || value.prizePool?.enabled === true
      || value.regulation !== p.regulation || value.status !== 'registering'
      || !Number.isSafeInteger(millis(value.matchesDeadline))
      || millis(value.matchesDeadline) <= millis(value.registrationDeadline)
      || !Number.isInteger(value.maxParticipants) || value.maxParticipants < 2
      || typeof value.name !== 'string' || !value.name.trim()
      || value.automation?.type === 'global_succession') fail('SUCCESSOR_CONFLICT');
  return d;
}
function titleContext(p, docs, settings) {
  const start = new Date(millis(p.matchesDeadline)).toISOString().slice(0, 10);
  const end = new Date(millis(p.matchesDeadline) + 7 * DAY).toISOString().slice(0, 10);
  const month = Number(start.slice(5, 7));
  const northernSeason = month === 12 || month < 3 ? 'winter' : month < 6 ? 'spring' : month < 9 ? 'summer' : 'autumn';
  const southernSeason = { winter: 'summer', spring: 'autumn', summer: 'winter', autumn: 'spring' }[northernSeason];
  return {
    previousName: p.name, matchStartDate: start, matchEndDate: end,
    northernSeason, southernSeason,
    recentNames: docs.filter(d => globalOnly(d.data())).sort((a, b) =>
      (millis(b.get('registrationDeadline')) || 0) - (millis(a.get('registrationDeadline')) || 0))
      .slice(0, 20).map(d => String(d.get('name') || '').slice(0, 200)),
    approvedEvents: (settings.eventContext || []).filter(e => e.startDate <= end && e.endDate >= start)
  };
}

async function run({ db, Timestamp, FieldValue, generateTitle, now = Date.now, leaseId = randomUUID(), revision = 'unknown' }) {
  const settingsRef = db.doc(SETTINGS);
  const settingSnapshot = await settingsRef.get();
  if (!validateSettings(settingSnapshot.data())) return { status: 'disabled' };
  const anchorId = settingSnapshot.get('anchorTournamentId');
  const anchorRef = db.doc(`tournaments/${anchorId}`);
  const id = successorId(anchorId), nextRef = db.doc(`tournaments/${id}`);
  const ledgerRef = db.doc(`globalTournamentAutomationRuns/${id}`);
  const query = db.collection('tournaments').where('visibleInFlavours', 'array-contains', 'global').limit(501);

  // Both phases re-read the query transactionally, including concurrent manual creations.
  async function inspect(tx) {
    const [config, anchor, ledger, next, tournaments] = await Promise.all([
      tx.get(settingsRef), tx.get(anchorRef), tx.get(ledgerRef), tx.get(nextRef), tx.get(query)
    ]);
    const settings = config.data();
    if (!validateSettings(settings)) return { stop: 'disabled' };
    if (settings.anchorTournamentId !== anchorId) return { stop: 'anchor_changed' };
    if (!anchor.exists) fail('ANCHOR_MISSING');
    const p = anchor.data(); validatePredecessor(p);
    const state = dueState(p, now());
    if (['not_due', 'expired'].includes(state)) return { stop: state };
    if (tournaments.size > 500) fail('TOO_MANY_GLOBAL_TOURNAMENTS');
    const regulation = await tx.get(db.doc(`regulations/${p.regulation}`));
    validateRegulation(regulation.data());
    if (next.exists || ledger.get('successorId')) fail('SUCCESSOR_STATE_CONFLICT');
    const manual = findManualSuccessor(tournaments.docs, anchorId, p, id);
    if (manual) {
      tx.set(ledgerRef, { predecessorId: anchorId, successorId: manual.id, status: 'adopted',
        completedAt: FieldValue.serverTimestamp(), revision });
      tx.update(settingsRef, { anchorTournamentId: manual.id, updatedAt: FieldValue.serverTimestamp() });
      return { stop: 'adopted', successorId: manual.id };
    }
    return { settings, p, ledger, tournaments, state };
  }
  const prepared = await db.runTransaction(async tx => {
    const context = await inspect(tx);
    if (context.stop) return context;
    if (millis(context.ledger.get('leaseUntil')) > now()) return { stop: 'busy' };
    tx.set(ledgerRef, { predecessorId: anchorId, status: 'generating', leaseId,
      leaseUntil: Timestamp.fromMillis(now() + LEASE), revision });
    return { ...context, context: titleContext(context.p, context.tournaments.docs, context.settings) };
  });
  if (prepared.stop) return { status: prepared.stop, predecessorId: anchorId, successorId: prepared.successorId || null };
  const release = async error => db.runTransaction(async tx => {
    const current = await tx.get(ledgerRef);
    if (current.get('leaseId') === leaseId && current.get('status') === 'generating') {
      const code = /^[A-Z_]+$/.test(error.code || '') ? error.code : 'AUTOMATION_FAILED';
      tx.update(ledgerRef, { status: ['AI_TITLE_FAILED', 'INVALID_AI_TITLE'].includes(code) ? 'ai_failed' : 'failed',
        failureCode: code, leaseUntil: Timestamp.fromMillis(0), lastFailureAt: FieldValue.serverTimestamp() });
    }
  });
  try {
    // AI calls never run inside Firestore's automatically retried transaction.
    const generated = await generateTitle(prepared.context);
    const title = validateTitle(generated.name, prepared.tournaments.docs.map(d => d.get('name')));
    const result = await db.runTransaction(async tx => {
      const current = await inspect(tx);
      if (current.stop) return { status: current.stop, successorId: current.successorId || null };
      if (current.ledger.get('leaseId') !== leaseId || millis(current.ledger.get('leaseUntil')) <= now()) fail('LEASE_LOST');
      if (JSON.stringify(titleContext(current.p, current.tournaments.docs, current.settings)) !== JSON.stringify(prepared.context)
          || current.settings.maxParticipants !== prepared.settings.maxParticipants) fail('CONTEXT_CHANGED');
      validateTitle(title, current.tournaments.docs.map(d => d.get('name')));
      const data = {
        name: title, maxParticipants: current.settings.maxParticipants,
        registrationDeadline: current.p.matchesDeadline,
        matchesDeadline: Timestamp.fromMillis(millis(current.p.matchesDeadline) + 7 * DAY),
        regulation: current.p.regulation, visibleInFlavours: ['global'],
        format: 'RoundRobin', status: 'registering', participantsCount: 0,
        prizePool: { enabled: false }, createdAt: FieldValue.serverTimestamp(),
        automation: { type: 'global_succession', predecessorId: anchorId, schemaVersion: 1 }
      };
      tx.create(nextRef, data);
      tx.set(ledgerRef, { status: 'created', predecessorId: anchorId, successorId: id,
        name: title, normalizedName: normalizeTitle(title), aiModel: generated.model,
        completedAt: FieldValue.serverTimestamp(), revision, timing: current.state });
      tx.update(settingsRef, { anchorTournamentId: id, updatedAt: FieldValue.serverTimestamp() });
      return { status: 'created', successorId: id, name: title,
        registrationDeadline: new Date(millis(data.registrationDeadline)).toISOString(),
        matchesDeadline: new Date(millis(data.matchesDeadline)).toISOString(), timing: current.state };
    });
    return { ...result, predecessorId: anchorId, revision };
  } catch (error) {
    await release(error);
    throw error;
  }
}

module.exports = { run, validateSettings, validatePredecessor, validateRegulation, dueState,
  calendarDay, previousDay, globalOnly, successorId, titleContext, findManualSuccessor };
