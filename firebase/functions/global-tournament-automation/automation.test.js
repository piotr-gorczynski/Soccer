'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const a = require('./automation');
const ts = iso => ({ toMillis: () => Date.parse(iso) });
const predecessor = () => ({ name: '🎆 Midnight Madness Cup', visibleInFlavours: ['global'],
  format: 'RoundRobin', status: 'registering', regulation: 'globalRules', prizePool: { enabled: false },
  registrationDeadline: ts('2026-12-19T22:59:00Z'), matchesDeadline: ts('2027-01-02T22:59:00Z') });
const settings = () => ({ enabled: true, anchorTournamentId: 'cup', maxParticipants: 10,
  matchDurationDays: 7, timeZone: 'Europe/Warsaw' });

test('calendar-day decision includes Warsaw midnight, previous day, year and catch-up', () => {
  const p = predecessor();
  assert.equal(a.dueState(p, Date.parse('2026-12-17T22:59:59Z')), 'not_due');
  assert.equal(a.dueState(p, Date.parse('2026-12-17T23:00:00Z')), 'due');
  assert.equal(a.dueState(p, Date.parse('2026-12-19T08:00:00Z')), 'catch_up');
  assert.equal(a.dueState(p, Date.parse('2027-01-02T22:59:00Z')), 'expired');
  assert.equal(a.previousDay(Date.parse('2027-01-01T22:59:00Z')), '2026-12-31');
});
test('calendar decisions handle both DST transitions in Warsaw', () => {
  assert.equal(a.previousDay(Date.parse('2027-03-28T21:59:00Z')), '2027-03-27');
  assert.equal(a.previousDay(Date.parse('2027-10-31T22:59:00Z')), '2027-10-30');
  assert.equal(a.calendarDay(Date.parse('2027-03-27T23:30:00Z')), '2027-03-28');
});
test('only non-cash Global supported predecessors qualify', () => {
  a.validatePredecessor(predecessor());
  for (const patch of [{ visibleInFlavours: ['bangladesh'] }, { visibleInFlavours: ['global', 'bangladesh'] },
    { status: 'cancelled' }, { prizePool: { enabled: true } }, { format: 'Knockout' }, { regulation: '../rules' }]) {
    assert.throws(() => a.validatePredecessor({ ...predecessor(), ...patch }), /INVALID_PREDECESSOR/);
  }
});
test('active non-cash regulations and fixed seven-day settings are enforced', () => {
  a.validateRegulation({ status: 'active' });
  for (const r of [null, { status: 'inactive' }, { status: 'active', market: 'BD' },
    { status: 'active', prizeRules: { cashPrizesEnabled: true } }]) assert.throws(() => a.validateRegulation(r));
  assert.equal(a.validateSettings(settings()), true);
  assert.equal(a.validateSettings({ enabled: false }), false);
  assert.throws(() => a.validateSettings({ ...settings(), matchDurationDays: 14 }));
});
test('title context uses new match dates, previous/recent names and only approved overlapping events', () => {
  const p = predecessor(), s = { ...settings(), eventContext: [
    { label: 'New Year', startDate: '2027-01-01', endDate: '2027-01-03' },
    { label: 'Summer festival', startDate: '2027-07-01', endDate: '2027-07-03' }] };
  const c = a.titleContext(p, [{ data: () => p, get: k => p[k] }], s);
  assert.equal(c.previousName, p.name); assert.deepEqual(c.recentNames, [p.name]);
  assert.equal(c.matchStartDate, '2027-01-02'); assert.equal(c.matchEndDate, '2027-01-09');
  assert.equal(c.northernSeason, 'winter'); assert.equal(c.southernSeason, 'summer');
  assert.deepEqual(c.approvedEvents.map(e => e.label), ['New Year']);
});
test('deterministic ID remains bounded over many generations', () => {
  let id = 'cup'; for (let n = 0; n < 1000; n++) { id = a.successorId(id); assert.ok(id.length < 128); }
  assert.equal(a.successorId('cup'), a.successorId('cup'));
});
test('ambiguous and mismatched manual successors are conflicts', () => {
  const p = predecessor();
  const n = { ...p, registrationDeadline: p.matchesDeadline, matchesDeadline: ts('2027-01-09T22:59:00Z'), maxParticipants: 10 };
  const doc = (id, value) => ({ id, data: () => value, get: k => value[k] });
  assert.equal(a.findManualSuccessor([doc('manual', n)], 'cup', p, 'auto').id, 'manual');
  assert.throws(() => a.findManualSuccessor([doc('a', n), doc('b', n)], 'cup', p, 'auto'), /SUCCESSOR_CONFLICT/);
  assert.throws(() => a.findManualSuccessor([doc('a', { ...n, regulation: 'other' })], 'cup', p, 'auto'));
});
