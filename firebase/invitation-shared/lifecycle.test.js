const test = require('node:test');
const assert = require('node:assert/strict');
const { handlers } = require('./lifecycle');

class HttpsError extends Error { constructor(code, message, details) { super(message); this.code = code; this.details = details; } }
function fixture() {
  let time = 1000000, next = 0, tail = Promise.resolve();
  const timestamp = n => ({ toMillis: () => n });
  const records = new Map(Object.entries({
    'users/a': {}, 'users/b': {}, 'users/c': {},
    'tournaments/cup': { status: 'running', matchesDeadline: timestamp(time + 10000000) },
    'tournaments/cup/participants/a': {}, 'tournaments/cup/participants/b': {},
    'tournaments/cup/matches/m': { player0: 'a', player1: 'b', status: 'scheduled' },
  }));
  const events = [];
  const presence = { state: "online" };
  function doc(path) {
    return { path, id: path.split('/').at(-1), collection: name => collection(path + '/' + name),
      get: async () => snapshot(path) };
  }
  function snapshot(path) {
    const data = records.get(path);
    return { id: path.split('/').at(-1), ref: doc(path), exists: data !== undefined,
      data: () => data && { ...data }, get: name => data?.[name] };
  }
  function collection(path, filters = [], group = false, max = Infinity) {
    return { path, doc: value => doc(path + '/' + (value || `id${++next}`)),
      where: (key, op, value) => collection(path, [...filters, [key, op, value]], group, max),
      limit: n => collection(path, filters, group, n),
      get: async () => collection(path, filters, group, max)._query(),
      _query: () => {
        const docs = [...records.keys()].filter(key => group ? key.split('/').at(-2) === path
          : key.startsWith(path + '/') && key.split('/').length === path.split('/').length + 1)
          .filter(key => filters.every(([field, op, value]) => {
            const actual = records.get(key)[field];
            if (op === '==') return actual === value;
            if (op === 'in') return value.includes(actual);
            if (op === '>') return actual?.toMillis() > value.toMillis();
            throw new Error('Unsupported query');
          })).slice(0, max).map(snapshot);
        return { docs, empty: docs.length === 0 };
      } };
  }
  const db = { doc, collection, collectionGroup: name => collection(name, [], true),
    runTransaction: action => {
      // Deterministic serializable transaction harness. Real SDK/emulator coverage
      // is a separate DEV deployment gate, not implied by this in-memory test.
      const request = tail.then(async () => {
        const writes = [];
        let writing = false;
        const result = await action({
          get: async ref => { assert.equal(writing, false, 'all reads precede writes'); return ref._query ? ref._query() : snapshot(ref.path); },
          set: (ref, data) => { writing = true; writes.push(() => records.set(ref.path, { ...data })); },
          update: (ref, data) => { writing = true; writes.push(() => records.set(ref.path, { ...records.get(ref.path), ...data })); },
        });
        writes.forEach(write => write());
        return result;
      });
      tail = request.catch(() => {});
      return request;
    } };
  const api = handlers({ db, HttpsError, readPresence: async () => { if (presence.fail) throw new Error("test read failed"); return presence; }, Timestamp: { now: () => timestamp(time), fromMillis: timestamp },
    FieldValue: { serverTimestamp: () => timestamp(time), increment: n => n }, log: (event, values) => events.push(values) });
  return { api, records, events, presence, advance: n => time += n, db };
}
const context = uid => ({ auth: { uid } });
const data = { toUid: 'b', tournamentId: 'cup', matchPath: 'tournaments/cup/matches/m' };
const reason = expected => error => error.details?.reason === expected;

test('friendly invite preference returns a distinct reason and localized legacy-client contract', async () => {
  const f = fixture(); f.records.get('users/b').blockInviteFriend = true;
  await assert.rejects(f.api.create({ toUid: 'b' }, context('a')), error => {
    assert.equal(error.code, 'permission-denied');
    assert.equal(error.message, 'player_blocked');
    assert.equal(error.details.reason, 'invites_blocked');
    return true;
  });
  assert.equal([...f.records.keys()].some(k => k.startsWith('invitations/')), false);
  assert.equal(f.records.get('users/a').invitationRevision, undefined);
  assert.deepEqual(f.events.map(e => [e.stage, e.outcome, e.reason]), [['created', 'failure', 'invites_blocked']]);
});

test('friendly invite preference also retains a distinct error during acceptance', async () => {
  const f = fixture(), created = await f.api.create({ toUid: 'b' }, context('a'));
  f.records.get('users/b').blockInviteFriend = true;
  await assert.rejects(f.api.accept({ invitationId: created.inviteId }, context('b')), reason('invites_blocked'));
  assert.equal(f.records.get('invitations/' + created.inviteId).status, 'pending');
  assert.equal([...f.records.keys()].some(k => k.startsWith('matches/')), false);
});

test('tournament invitations ignore the friendly-invite preference as before', async () => {
  const f = fixture(); f.records.get('users/b').blockInviteFriend = true;
  const created = await f.api.create(data, context('a'));
  await f.api.accept({ invitationId: created.inviteId }, context('b'));
  assert.equal(f.records.get(data.matchPath).status, 'active');
});

test('unavailable accounts and individual player blocks keep separate existing reasons', async () => {
  for (const deleted of [false, true]) {
    const f = fixture();
    if (deleted) f.records.set('users/b', { accountDeleted: true, blockInviteFriend: true });
    else f.records.delete('users/b');
    await assert.rejects(f.api.create({ toUid: 'b' }, context('a')), reason('opponent_unavailable'));
  }
  const f = fixture(); f.records.set('users/b/blocks/a', {});
  await assert.rejects(f.api.create({ toUid: 'b' }, context('a')), reason('player_blocked'));
});

test('create, inspect and accept initialize one match and three-minute invitation', async () => {
  const f = fixture();
  const created = await f.api.create(data, context('a'));
  const invite = f.records.get('invitations/' + created.inviteId);
  assert.equal(invite.expireAt.toMillis() - invite.createdAt.toMillis(), 180000);
  const status = await f.api.inspect({ invitationId: created.inviteId }, context('a'));
  assert.equal(status.isSender, true); assert.equal(status.expireAtMs, 1180000);
  const accepted = await f.api.accept({ invitationId: created.inviteId }, context('b'));
  assert.equal(accepted.matchPath, data.matchPath);
  assert.equal(f.records.get(data.matchPath).status, 'active');
  assert.equal([...f.records.keys()].filter(k => k.includes('/moves/')).length, 1);
  assert.deepEqual(f.events.map(e => e.stage), ['created', 'accepted', 'match_started']);
});

test('concurrent duplicate creation reuses one invitation; different target stays blocked', async () => {
  const f = fixture();
  const results = await Promise.all([f.api.create(data, context('a')), f.api.create(data, context('a'))]);
  assert.equal(results[0].inviteId, results[1].inviteId);
  assert.equal(f.events.length, 1);
  await assert.rejects(f.api.create({ toUid: 'c' }, context('a')), reason('invitation_pending'));
});

for (const status of ['active', 'playing', 'completed', 'invalid']) {
  test(`cannot create an invitation for ${status} match`, async () => {
    const f = fixture(); f.records.get(data.matchPath).status = status;
    await assert.rejects(f.api.create(data, context('a')), reason(status === 'completed' ? 'match_already_completed' : status === 'invalid' ? 'invalid_match_state' : 'match_already_active'));
    assert.equal([...f.records.keys()].some(k => k.startsWith('invitations/')), false);
  });
}

test('acceptance never resets a match which became active or completed meanwhile', async () => {
  for (const status of ['active', 'playing', 'completed']) {
    const f = fixture(), created = await f.api.create(data, context('a'));
    f.records.set(data.matchPath, { ...f.records.get(data.matchPath), status, turn: 1, remainingTime0: 42 });
    await assert.rejects(f.api.accept({ invitationId: created.inviteId }, context('b')),
      reason(status === 'completed' ? 'match_already_completed' : 'match_already_active'));
    assert.equal(f.records.get(data.matchPath).remainingTime0, 42);
    assert.equal(f.records.get(data.matchPath).turn, 1);
  }
});

test('duplicate acceptance is idempotent and preserves game state', async () => {
  const f = fixture(), created = await f.api.create(data, context('a'));
  const first = await f.api.accept({ invitationId: created.inviteId }, context('b'));
  f.records.get(data.matchPath).remainingTime0 = 17;
  const again = await f.api.accept({ invitationId: created.inviteId }, context('b'));
  assert.equal(first.matchPath, again.matchPath);
  assert.equal(f.records.get(data.matchPath).remainingTime0, 17);
  assert.equal([...f.records.keys()].filter(k => k.includes('/moves/')).length, 1);
});

test('premature expiry is rejected; expiry and acceptance use server clock', async () => {
  const f = fixture(), created = await f.api.create(data, context('a'));
  await assert.rejects(f.api.expire({ invitationId: created.inviteId }, context('a')), reason('not_expired'));
  f.advance(179999);
  await assert.rejects(f.api.expire({ invitationId: created.inviteId }, context('a')), reason('not_expired'));
  f.advance(1);
  await assert.rejects(f.api.accept({ invitationId: created.inviteId }, context('b')), reason('invitation_expired'));
  await f.api.expire({ invitationId: created.inviteId }, context('a'));
  await f.api.expire({ invitationId: created.inviteId }, context('b'));
  assert.equal(f.records.get('invitations/' + created.inviteId).status, 'expired');
});

test('friendly and tournament invitations both last three minutes and accept until the boundary', async () => {
  for (const request of [{ toUid: 'b' }, data]) {
    const f = fixture(), created = await f.api.create(request, context('a'));
    const invite = f.records.get('invitations/' + created.inviteId);
    assert.equal(invite.expireAt.toMillis() - invite.createdAt.toMillis(), 180000);
    f.advance(179999);
    assert.ok((await f.api.accept({ invitationId: created.inviteId }, context('b'))).matchPath);
  }
});

test('existing five-minute invitations retain their stored server deadline', async () => {
  const f = fixture(), created = await f.api.create(data, context('a'));
  const invite = f.records.get('invitations/' + created.inviteId);
  invite.expireAt = { toMillis: () => 1300000 };
  f.advance(180001);
  await assert.rejects(f.api.expire({ invitationId: created.inviteId }, context('a')), reason('not_expired'));
  assert.ok((await f.api.accept({ invitationId: created.inviteId }, context('b'))).matchPath);
});

test('accept/cancel races preserve the winner of the serialized transition', async () => {
  for (const cancelFirst of [true, false]) {
    const f = fixture(), created = await f.api.create(data, context('a'));
    const accept = () => f.api.accept({ invitationId: created.inviteId }, context('b'));
    const cancel = () => f.api.cancel({ invitationId: created.inviteId, source: 'back' }, context('a'));
    await Promise.allSettled(cancelFirst ? [cancel(), accept()] : [accept(), cancel()]);
    assert.equal(f.records.get('invitations/' + created.inviteId).status, cancelFirst ? 'cancelled' : 'accepted');
    assert.equal(f.records.get(data.matchPath).status, cancelFirst ? 'scheduled' : 'active');
  }
});

test('accept/expire races cannot overwrite an accepted invitation', async () => {
  const f = fixture(), created = await f.api.create(data, context('a'));
  await Promise.allSettled([f.api.accept({ invitationId: created.inviteId }, context('b')), f.api.expire({ invitationId: created.inviteId }, context('a'))]);
  assert.equal(f.records.get('invitations/' + created.inviteId).status, 'accepted');
});

test('authentication, match ownership, participants, blocks and tournament state enforced', async () => {
  for (const scenario of ['no_auth', 'not_participant', 'path', 'match_player', 'blocked', 'deleted', 'tournament']) {
    const f = fixture(); let request = { ...data }, ctx = context('a');
    if (scenario === 'no_auth') ctx = {};
    if (scenario === 'not_participant') f.records.delete('tournaments/cup/participants/b');
    if (scenario === 'path') request.matchPath = 'matches/unrelated';
    if (scenario === 'match_player') f.records.get(data.matchPath).player1 = 'c';
    if (scenario === 'blocked') f.records.set('users/b/blocks/a', {});
    if (scenario === 'deleted') f.records.get('users/b').accountDeleted = true;
    if (scenario === 'tournament') f.records.get('tournaments/cup').status = 'ended';
    await assert.rejects(f.api.create(request, ctx));
    assert.equal(f.records.has('invitations/id1'), false);
  }
});

test('only recipient accepts and only sender cancels; no raw identity in diagnostics', async () => {
  const f = fixture(), created = await f.api.create(data, context('a'));
  await assert.rejects(f.api.accept({ invitationId: created.inviteId }, context('a')), reason('not_recipient'));
  await assert.rejects(f.api.cancel({ invitationId: created.inviteId }, context('b')), reason('not_invitation_party'));
  await assert.rejects(f.api.inspect({ invitationId: created.inviteId }, context('c')), reason('not_invitation_party'));
  assert.ok(f.events.every(e => !('uid' in e) && !('from' in e) && !('to' in e)));
});

test('legacy friendly invitation without tournament fields still accepts', async () => {
  const f = fixture(), created = await f.api.create({ toUid: 'b' }, context('a'));
  const invite = f.records.get('invitations/' + created.inviteId); delete invite.tournamentId; delete invite.matchPath;
  const result = await f.api.accept({ invitationId: created.inviteId }, context('b'));
  assert.match(result.matchPath, /^matches\//);
  assert.equal(f.records.get(result.matchPath).status, 'active');
  assert.equal(f.records.get('invitations/' + created.inviteId).matchPath, undefined);
  delete f.records.get('invitations/' + created.inviteId).acceptedMatchPath;
  assert.equal((await f.api.accept({ invitationId: created.inviteId }, context('b'))).matchPath, result.matchPath);
});

test('both deployment packaging and local entrypoints use canonical helper', () => {
  const fs = require('node:fs'), path = require('node:path');
  for (const name of ['create-invite', 'accept-invite', 'cancel-invite', 'expire-invite']) {
    assert.equal(require(`../functions/${name}/lifecycle`).handlers, handlers);
    assert.match(fs.readFileSync(path.join(__dirname, '../../gcp/cloud-build/deploy_' + name.replaceAll('-', '_') + '.yaml'), 'utf8'), /invitation-shared\/lifecycle.js/);
  }
});

for (const tournament of [false, true]) {
 test(`offline opponent without push is rejected without writes (${tournament})`, async () => {
  const f=fixture(); f.presence.state='offline';
  await assert.rejects(f.api.create(tournament ? data : {toUid:'b',online:true},context('a')),reason('opponent_unreachable'));
  assert.equal([...f.records.keys()].some(k=>k.startsWith('invitations/')),false);
  assert.equal(f.records.get('users/a').invitationRevision,undefined);
 });
 for (const field of ['fcmInstallationId','fcmToken']) {
  test(`offline opponent with usable ${field} can be invited (${tournament})`,async()=>{
   const f=fixture(); f.presence.state='offline'; f.records.get('users/b')[field]='test-address';
   assert.ok((await f.api.create(tournament ? data : {toUid:'b'},context('a'))).inviteId);
  });
 }
}
for(const error of ['NotRegistered','InvalidRegistration','messaging/registration-token-not-registered','messaging/installation-id-not-registered','messaging/invalid-registration-token']) {
 test(`invalid push registration is rejected: ${error}`,async()=>{
  const f=fixture(); f.presence.state='offline'; Object.assign(f.records.get('users/b'),{fcmToken:'stale',fcmErrorType:error});
  await assert.rejects(f.api.create(data,context('a')),reason('opponent_unreachable'));
 });
}
test('online opponent without push remains reachable; accepting does not require push',async()=>{
 const f=fixture(); const created=await f.api.create(data,context('a')); f.presence.state='offline';
 assert.ok((await f.api.accept({invitationId:created.inviteId},context('b'))).matchPath);
});

test('presence failure fails closed without writes',async()=>{
 const f=fixture(); f.presence.fail=true;
 await assert.rejects(f.api.create(data,context('a')),reason('temporary_failure'));
 assert.equal([...f.records.keys()].some(k=>k.startsWith('invitations/')),false);
});
test('blank push and last heartbeat alone do not make an offline opponent reachable',async()=>{
 const f=fixture(); Object.assign(f.presence,{state:'offline',last_heartbeat:1000000});
 Object.assign(f.records.get('users/b'),{fcmToken:'  ',fcmInstallationId:''});
 await assert.rejects(f.api.create(data,context('a')),reason('opponent_unreachable'));
});
