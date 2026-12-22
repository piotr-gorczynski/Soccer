# Inactive anonymous tournament registrations

Implemented on dev and deployed to DEV on 20 December 2026. Applies equally to
Global and Bangladesh. No TEST/PROD deployment has been performed.

## Policy

`verifyInactiveFcmRegistrations` retains its existing **every 24 hours** schedule,
Europe/Warsaw, 540-second timeout, 256 MB memory and maximum 20 concurrent users.
It now considers users inactive after **at least 24 hours**, using the canonical
`cleanup-inactive-users/incomplete-anonymous.js` calculation: maximum of Auth
creation/sign-in/refresh, RTDB heartbeat/last activity, Terms acceptance and every
market's appVariants lastSeenAt. Unknown activity and failed reads never qualify.
The 30-day account deletion policy in cleanup-inactive-users is unchanged.

A silent normal-priority FCM `type=start`, `purpose=fcm_registration_probe` is sent
to the current FID, with legacy token fallback. FCM acceptance proves submission,
not delivery, continued installation or player interest. Only the two definitive
registration/installation NotRegistered errors can initiate automatic withdrawal.
InvalidRegistration can invalidate the matching target but never withdraw a member.
Temporary errors, an accepted probe, and missing identifiers alone never withdraw.

The invalidated identifier is cleared only if it still matches the attempted
target. A separate remaining FID/token prevents withdrawal and presence changes.
NotRegistered records `fcmErrorType`, `fcmErrorDate`, and a durable `fcmInvalidation`
proof (random operation ID, classification, baseline activity, server timestamp).
Interrupted withdrawals can resume from this proof without another FCM send;
legacy NotRegistered flags by themselves are insufficient evidence.

Auth must prove a genuinely anonymous account (empty providers, no email/phone),
and the profile must not indicate a linked provider. Disabled/deleted/removed users
are skipped. A known current online state is conservatively preserved.
RTDB invalidation compares activity again and preserves maximum historical activity
in `last_activity_at` before zeroing heartbeat. It never fabricates a fresh heartbeat.

## Atomic membership changes and start coordination

For each registering tournament, a Firestore transaction reads the tournament,
participant, current user, existing fixtures and full participant list. It requires
an unexpired registration deadline, no startedAt and no fixtures. Immediately before
writes, it rereads Auth and RTDB on every transaction retry and checks that activity
has not advanced, the account remains anonymous and no FCM identifier has returned.

The transaction archives the original registration (including eligibility/acceptance
evidence), deletes only the participant document, and sets participantsCount to the
actual remaining participant count. Audit collection:

`tournamentParticipantWithdrawals/<hash(tournament, UID, participant createTime)>`

The audit reason is `inactive_anonymous_fcm_not_registered`. The existing default
Firestore deny rule keeps this root collection private to Admin tooling; it is NOT
placed beneath tournaments, whose subcollections have broad authenticated reads.
No rules deployment/index is needed. No Auth account, user profile, legal acceptance
or historical tournament/match record is deleted. Rejoining uses the unchanged
joinTournament callable and is allowed normally; a new registration has its own
audit identity. Historical withdrawal evidence does not block rejoining.

RoundRobin startup now reads tournament + participant query + fixture query and
creates all pairings and running status in one transaction. Join, leave, withdrawal
and start all write the same tournament parent, so Firestore serializes changes.
Concurrent/repeated starts do not create duplicate fixtures or repeat start pushes.
Atomic startup refuses more than 500 writes (at most 32 participants); current
10-player tournaments require 46 writes. No change to pairing/prize rules.

**Cross-service boundary:** Firestore is atomic; Auth and RTDB are not part of that
transaction. Fresh Auth/RTDB reads immediately before writes catch observed linking
and returns; a change arriving after the final external read but before commit is
not globally serializable. Do not claim a cross-service atomic guarantee. A later
return can rejoin before the deadline. This residual window must be accepted during
DEV review before promotion; eliminating it entirely would require a coordinated
Auth/presence/registration protocol beyond this minimal change. No synthetic tests
are presented as proof of absence of this distributed race.

## Monitoring

The structured completion summary includes authUsersScanned, inactiveCandidates
(known inactive >=24h), anonymousNotRegistered, tournamentRegistrationsRemoved,
withdrawalsSkippedRenewedActivity, withdrawalsSkippedLinkedOrRestored,
withdrawalsSkippedRegistrationClosed, withdrawalsSkippedFixtures, processingErrors,
probeFailures and the existing submission/invalidation/presence counters.
Skip counters count guarded operations, not unique people. No raw target, SDK error
message/stack or credentials are logged. Fatal Auth pagination failures rethrow a
controlled error after recording the partial summary.

## Costs and runtime

Let N be Auth users listed, C users not proven recent by Auth alone, I users inactive
after all reads, F inactive users with an FCM target, R definitive failures, T open
tournaments, and P participants in one qualifying tournament.

- Auth: ceil(N/1000) list calls, approximately C fresh getUser calls; additional
  fresh reads after invalidation and before each withdrawal/retry.
- Initial activity: C Firestore document reads + C RTDB child reads (never download
  all presence). F <= I silent FCM sends/day, versus the previous >=30-day cohort.
  The increase is the number of reachable-target users inactive 1–30 days, not 30x
  by definition. FCM itself is no-cost; downstream runtime/network are not.
- Each invalidation: one transaction document read + one update, fresh profile and
  RTDB/Auth reads, and possibly an RTDB transaction preserving activity.
- Each anonymous invalidation/recovery scans registering tournaments (T reads,
  minimum one billed for an empty query). For each candidate: three initial reads;
  if actually registered, fixture-query minimum one read and P membership reads.
  Removal: two document writes (audit + counter) and one delete. Retries add reads.
- Example, not measured billing: 1,000 scanned accounts with 800 old Auth records
  and 300 genuinely inactive target-bearing users add about 800 initial Firestore
  reads, 800 RTDB child reads, 800 fresh Auth reads and 300 FCM submissions per day,
  plus the above failure/withdrawal work. At small scale, low-thousands reads/day
  may fit unused project quota, but quota is shared with the whole application.
  Firestore currently lists 50k reads/20k writes/20k deletes daily free quota for the
  eligible database. RTDB cost is downloaded bytes, not a document-read unit.
- Scheduler frequency/job count is unchanged. Normal FCM delivery delay does not
  count as a failed probe. More SDK/network calls increase execution time; review
  durationMs, processingErrors, Auth/FCM throttling and the 540-second limit on DEV.
  No production-scale timing or guaranteed zero-cost claim has been made.

## Release/disclosure gate and deployment

The existing Bangladesh regulation describes eligibility, free entry, scoring and
prizes but does not disclose this automatic pre-start withdrawal policy. Review
and approve a short registration/rules disclosure for BOTH markets before PROD,
including the >=24h inactivity + confirmed unreachable push + anonymous-only
conditions, preservation of the account, and the ability to rejoin. Do not silently
rewrite rules already accepted for open cash tournaments. No regulations, live
tournaments or Android wording are changed by this implementation.

Existing triggers were read-only verified:

1. **300-deploy-start-tournament** (`deploy_start_tournament.yaml`) first.
2. **560-deploy-verify-inactive-fcm-registrations** second, same reviewed source.

Both YAMLs package their new runtime modules. Trigger 560 packages the canonical
activity helper as local activity.js; local development uses the wrapper. Trigger
300 installs dependencies using Node22, matching its runtime. Do not deploy only
560 while an old nontransactional starter is active. No new trigger, Scheduler,
Firestore index or Android release is necessary for the backend code itself.
DEV deployment/smoke testing still requires approval; TEST/PROD promotion and any
Android disclosure release require separate approval.

## Tests

Run the new suite using Node22, Java and the existing official emulator JAR:

```powershell
node firebase/functions/verify-inactive-fcm-registrations/run-emulator-tests.js
```

The runner binds loopback only, refuses an occupied port and uses exclusively
`demo-soccer-inactive-fcm`. Firestore transactions are real emulator operations;
Auth/FCM/RTDB responses and clocks are deterministic fakes. It never sends pushes
or reads/writes any live Firebase environment. Existing presence, cleanup and
cash-eligibility regression suites are also run. Results are recorded with commit
verification; physical-device/live backend behaviour has not been tested here.

Verified locally on 20 December 2026: **33/33 new emulator tests passed**, including
the actual joinTournament callable after withdrawal, and **44/44 existing presence,
cleanup and eligibility regression tests passed**. No skipped tests. The initial
VM-based join harness needed native-realm Promise adaptation for the SDK; this was
a test-harness correction, and the final full emulator run passed. No live users,
pushes, tournaments or Firebase configurations were modified.

Subsequent authorized DEV deployment/testing is recorded separately in
`DEV_INACTIVE_FCM_VERIFICATION_2026-12-20.md`. Live verification found that plain
console logging split the summary into text lines; the runtime now uses the
Firebase structured logger, with two additional runtime tests for pagination,
structured counters and sanitized failures. Presence reason is the generic
`fcm_not_registered`; the anonymous-specific reason belongs to withdrawal audits.

## Official references reviewed

- [FCM registration management](https://firebase.google.com/docs/cloud-messaging/manage-tokens)
- [FCM error codes](https://firebase.google.com/docs/cloud-messaging/error-codes)
- [Firestore transactions](https://cloud.google.com/firestore/docs/manage-data/transactions)
- [Admin Auth user metadata](https://firebase.google.com/docs/auth/admin/manage-users)
- [Firebase pricing](https://firebase.google.com/pricing)
- [Firestore billing](https://firebase.google.com/docs/firestore/pricing)
