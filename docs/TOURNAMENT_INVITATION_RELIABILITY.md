# Tournament invitation reliability — implementation and verification

Prepared on dev, 7 December 2026. Applies to Global and Bangladesh shared multiplayer. No deployment, publication, production writes, notifications or data migration performed. Gradle remains 17.34 / versionCode 70; this work needs a new Android release after verification.

## Confirmed defects and changes

- Backend wrote `active`, lobby tested `playing`. New code writes `active`, reads both aliases. A scheduled tournament fixture alone can be initialized. Completed/winner-bearing/active fixtures cannot be overwritten.
- Creation, acceptance and terminal changes use Firestore transactions. Shared participant document revisions serialize competing requests even for friendly matches; duplicate outgoing requests reuse the existing invitation. Acceptance writes the game and invitation atomically, initializes one move once, and repeated acceptance returns the existing game without resetting clocks, turn or moves.
- Old accepted friendly invitations without a saved match path are recovered by invitationId. New friendly invitations save `acceptedMatchPath`; their legacy `matchPath` stays null because older rematch clients interpret it as a tournament fixture. Existing tournament matchPath remains unchanged.
- Expiry checks server time and rejects premature expiry. New invitations have a three-minute deadline; previously created invitations retain their stored deadline. Scheduler rechecks each candidate transactionally so a previously queried invitation cannot overwrite an accepted invitation. FCM TTL is bounded by the remaining lifetime and three minutes; delayed creation triggers skip terminal/expired/blocked invitations.
- Missing push registration remains a transport limitation, not proof of uninstall. Existing FCM invalid-target handling is retained.
- Lobby, friends and invitations share a retained sending model and the existing loading overlay. Repeated taps are ignored, controls restored, request UI times out after 30 seconds; late results cannot navigate after timeout/account switch. A timeout is uncertain: the server request may have committed; retry reuses it and existing Menu recovery remains available.
- Lobby keeps Invite visible with explanations for online/offline/unknown availability, active/completed fixtures and unavailable profiles. Only scheduled/non-deleted opponents can be invited; offline presence alone does not disable invitation.
- Waiting screen uses server read and authenticated `getInvitationStatus` for server-anchored countdown, explicit Retry after read/listener failures, terminal-state navigation and once-only game launch. Listeners/timers stop on lifecycle exit. Home, background, recreation and rotation do not cancel. Back asks for confirmation; explicit cancellation records button/back source.
- Invitation notifications keep the Terms entry gate and use a unique data URI per invitation on wrapper and destination Intents. This avoids PendingIntent extras collisions even when Java hash codes collide. Opening focuses/highlights the invitation, shows opponent/countdown, validates current server status and does not accept automatically.
- Controlled backend reason codes map to localized Android messages. Eight additional messages are provided in all 20 existing app languages. Existing legal/eligibility/scoring/payout behavior is unchanged.
- Original TournamentNotificationHelper BadToken protection retained without reimplementation. Regression tests cover invalid/finishing/destroyed/paused/stopped windows, duplicate suppression, skipped display retry and rotation. String test now uses Application/SDK34 explicitly instead of unsupported default Robolectric SDK initialization.

## Changed components

- Canonical backend: `firebase/invitation-shared/lifecycle.js`; thin adapters in create/accept/cancel/expire-invite; new authenticated read-only getInvitationStatus in expire-invite codebase.
- Other functions: expire-stale-invites, send-invite-notification, clock-timeout (completion diagnostics only).
- Four Cloud Build YAMLs bundle the canonical helper; expire-invite YAML grants invocation to both callable endpoints, which still enforce Firebase authentication/party membership.
- Android: InvitationSendModel/Sending/Errors/Availability/Clock/NotificationRoute/Diagnostics; WaitingActivity; MatchAdapter; InvitationsActivity; FriendsListActivity; TournamentLobbyActivity; PendingInviteAdapter; MenuActivity (server-time outgoing recovery); MyFirebaseMessagingService; GameActivity; three layouts and 20 resource files.
- Tests: lifecycle.test.js, notification.test.js, firestore.integration.test.js, background.test.js; InvitationReliabilityTest, WaitingActivityReliabilityTest, MatchAdapterTest, TournamentNotificationHelperTest, TournamentNotificationStringsTest (existing TermsEntryActivityTest retained).
- Analytics reference: BANGLADESH_ANALYTICS_FUNNEL.md and tools/analytics/invitation-funnel.sql.

## Analytics contract

Event/structured log: `invitation_lifecycle`. Android uses existing AnalyticsRuntime/AnalyticsManager metadata and requires optional age collection allowed AND UMP consent AND analytics permission. No raw UIDs, nicknames, emails, tokens, invitation IDs or exception text added to analytics.

| Stage | Authoritative source / meaning |
|---|---|
| attempted | Android accepted a send tap, not a created invitation |
| created | Backend transaction committed; Android also observes successful callable response |
| fcm_submitted | Backend messaging send accepted / skipped / failed; never confirmed device delivery |
| opened | Android resolved notification destination to a valid incoming invitation |
| viewed | Incoming invitation present in the visible Activity list; once per Activity instance, not proof of attention |
| accepted | Backend atomic acceptance; Android observes successful response |
| cancelled | Backend committed cancellation; Android explicit button/back result |
| expired | Backend terminal expiry (timer or scheduler); Android observes expired state |
| failed | Android controlled transport/precondition failure; backend operation stage + outcome=failure |
| match_started | Backend tournament fixture became active after acceptance; Android observes committed active/legacy playing snapshot; not proof of a first move |
| match_completed | Backend completed transition; Android committed completed snapshot; not a prize award |

Parameters: tournament_id (validated non-personal tournament ID), invitation_type=tournament|friendly, stage, outcome, reason, cancellation_source. Existing app_variant/app_environment/app_build_type and SDK app version distinguish flavours/builds. Backend cancellation_source also allows scheduler/unknown. Controlled reasons are allowlisted in InvitationErrors and lifecycle.js. Backend failure reasons may lack tournament_id when the failing request supplies only invitationId; do not assume complete per-tournament error attribution.

Client and backend streams are separate. Backend records go to Cloud Logging, NOT automatically GA4/BigQuery. No new sink, Measurement Protocol path or consent bypass. Do not sum Android observations and backend commits. Client events can repeat across devices, Activity recreation or revisits; they are not exactly-once counts of matches/invitations. Backend event delivery can retry (completion log includes trigger event ID); use operational records/Firestore for exact totals. BigQuery sample returns observation counts and distinct pseudonymous devices only, not a strict invitation-level joined funnel. `viewed` means UI list observation, not an impression visibility measurement.

Optional GA4 event-scoped dimensions for reports: stage, outcome, reason, invitation_type, cancellation_source; reuse existing tournament_id if registered. None required for raw BigQuery export; avoid registering high-cardinality tournament_id unnecessarily. No GA4 settings changed.

## Automated verification

Commands from repository root unless noted:

```powershell
node --test firebase/invitation-shared/lifecycle.test.js firebase/invitation-shared/notification.test.js firebase/invitation-shared/background.test.js
# Local emulator only, not DEV/PROD Firestore; dedicated config does not alter deployment firebase.json.
firebase emulators:exec --config firebase/invitation-emulator.json --only firestore --project demo-soccer-invitations 'node --test firebase/invitation-shared/firestore.integration.test.js'
python tools/audit-android-translations.py
```

The integration suite refuses live cloud execution: fixed demo project and explicit loopback emulator host. Without an emulator it skips five tests, so an ordinary node run alone is insufficient. Real emulator run covers concurrent sends, duplicate acceptance/clock preservation, accept/cancel, accept/expire and expiry rejection. In-memory harness covers additional authorization, paths/participants, blocks/deletion, legacy documents and active/completed fixtures. Emulator does not enforce production composite indexes or represent production latency.

Android focused suite (run each flavour separately in mobile):

```powershell
.\gradlew.bat :app:test_devGlobalDebugUnitTest --tests '*InvitationReliabilityTest' --tests '*WaitingActivityReliabilityTest' --tests '*TournamentNotificationHelperTest' --tests '*TournamentNotificationStringsTest' --tests '*TermsEntryActivityTest' --tests '*MatchAdapterTest' --offline --console=plain
# Repeat replacing Global with Bangladesh.
.\gradlew.bat :app:assemble_devGlobalDebug :app:assemble_devBangladeshDebug --offline --console=plain
```

Robolectric tests simulate failures, retry, Home/background/recreation/process reconstruction, cancellation/expiry, debounce/timeout, real overlay rotation, account switch, unique notifications, locale text and duplicate launches. Process reconstruction means a new Activity with the same invitation intent, not a real OS process-kill/device experiment. Physical notification transport/end-to-end notification focus through live Auth/Terms is still required below. These are targeted regressions, not the entire repository test suite. Initial runs exposed fixture nested stubbing, duplicate test lifecycle start and outdated hidden-button expectations; these were corrected. Final exact results are recorded below after the run.

## Two-device DEV test plan — NOT executed physically in this task

Use synthetic accounts A/B in the same DEV running tournament and scheduled fixture; test Global and Bangladesh separately. Never test using production participants or copy their push registrations. Deploy backend before these new APKs.

1. Both online: A tap Invite repeatedly, immediate sending overlay, one invitation; A sees B/countdown. B opens notification; correct focused row/opponent/countdown, no automatic accept. B accepts once; both open one game. Complete it; confirm active then completed, one initial move and no clock reset. Attempt repeat send/accept against active/completed fixture and verify controlled rejection/idempotency.
2. Repeat B backgrounded, ordinarily closed and offline. Invite remains available with explanation; no delivery guarantee. Restore connectivity within three minutes and accept. Separately force-stop B: document Android transport restrictions instead of expecting guaranteed push delivery.
3. Leave B offline past three minutes. Reconnect/tap stale notification: unavailable/expired, no acceptance/game. Set device wall clock ahead/behind: countdown still uses server anchor and premature expire is rejected.
4. A Home/background then return; rotate; kill/restart app/process. Existing pending invitation restores through Menu and countdown continues. None of these cancels. Back -> No keeps it; Back -> Yes cancels; Cancel double taps commit once. Cancel on a second session closes original waiting screen.
5. Disconnect A during initial read/send/listener/accept. Retry UI after bounded wait, no stuck overlay, duplicate send or duplicate game launch. Server success after timeout is recovered through Menu/retry. Verify access denial/missing/deleted invitation gives safe localized response.
6. Queue two synthetic notifications for different invitation IDs (including equal-hash strings in local test); each opens its own row. Exercise logged-out/Terms-required gate then return to invitation, including expiry during onboarding. No auto accept.
7. Check English/Bengali text on-device; all 20 locales automated resource audit. Global under-18/declined-consent profile emits no optional invitation analytics. Allowed profiles emit staged event with flavour/environment/version, no PII.
8. Confirm original tournament-start dialog safe on background/rotation; do not mark shown unless display succeeded. Check Crashlytics for new crashes, separating delayed reports from current build.

Record device/model/build/account category, times, invite state transitions and FCM submission result without tokens. Do not claim physical delivery from server acceptance.

## Cloud Build deployment sequence — prepared only

Read-only Cloud Build inventory verified in org-service-account-001 on 7 December. Required existing triggers:

| Trigger | Function/codebase |
|---|---|
| 340-deploy-firestore-indexes | adds outgoing recovery from/status/expireAt DESC index; wait READY |
| 350-deploy-create-invite | createInvite |
| 240-deploy-accept-invite | acceptInvite |
| 360-deploy-cancel-invite | cancelInvite |
| 390-deploy-expire-invite | expireInvite + NEW getInvitationStatus |
| 400-deploy-expire-stale-invites | expireStaleInvites |
| 270-deploy-send-invite-notification | sendInviteNotification |
| 250-deploy-clock-timeout | clockTimeoutTournamentMatches completion diagnostics and existing clock functions |

These are NOT trigger 580 (support tickets). Existing indexes include matches collection-group status/player0 and status/player1 plus ascending pending invite indexes. One descending pending-outgoing index is added so recovery selects the newest valid candidate rather than stale expired candidates. Run trigger340 and wait for indexes READY before backend/client verification. Security rules are unchanged.

After reviewed commit/push, invoke with BOTH branch=dev and _ENVIRONMENT=dev, then verify actual source SHA/build logs and resolved soccer-dev-1744877837 target. Four modified YAMLs explicitly copy the shared lifecycle module. The YAML clone step follows the named branch; freeze changes during deployments and verify cloned HEAD, not only trigger source SHA. Deploy acceptance/create/cancel/expiry together before installing new client; new client requires getInvitationStatus. Then scheduler, notification TTL, completion diagnostics. Run two-device plan and inspect logs before promoting the same commit to TEST, then PROD with explicit approval. Deploy corresponding backend on each environment before rolling out both Android flavours. Roll back clients only to known-compatible versions; do not bulk migrate status documents. Cloud callable IAM remains public transport with authenticated authorization in handler, matching existing architecture.

## Monitoring and limitations

Baseline supplied by owner: BD17.34 PROD, Global17.33 with17.34 planned. No fresh Play rollout/adoption audit performed in this implementation; prior browser account switch was blocked, not bypassed. Do not claim release adoption from local version number. Existing earlier sample (6 Dec) is not evidence that all versions are crash-free.

After release compare daily by flavour/version: users/sessions, app_exception/Crashlytics fatal affected users and crash-free users/sessions, lobby visits, invitation outcomes, active and completed matches. Use Crashlytics denominator metrics for crash-free rates; GA4 app_exception alone is not equivalent. Track17.31 stragglers and BadToken recurrence in17.33+. Export freshness/consent/sample size must be reported. No recurring monitoring automation or GA4 production changes created.

Remaining risks: production IAM/indexes and server latency not exercised locally; staged deployment compatibility requires DEV smoke test. New read-only callable adds a network dependency (bounded retry UI). Five minutes and immediate coordination remain UX limitations. No scheduled matches, extended TTL, eligibility or prize changes. FCM delivery, notification UI and live Auth/Terms routing need physical verification. Tests cannot establish crash absence in production.

Git: dev, changes uncommitted; no push/merge/deployment. Pre-existing tools/copy-prod-to-test, tools/copy-test-to-dev and tools/firebase-copy changes were preserved and are separate. Proposed task commit: `Improve shared tournament invitation reliability and lifecycle diagnostics`.

## Official implementation references

- [Firestore transactions](https://firebase.google.com/docs/firestore/manage-data/transactions): transaction reads precede writes and callbacks may retry.
- [FCM lifespan](https://firebase.google.com/docs/cloud-messaging/customize-messages/setting-message-lifespan): TTL controls storage validity; acceptance is not delivery.
- [PendingIntent identity](https://developer.android.com/reference/android/app/PendingIntent): identity includes Intent filter fields, not just extras; distinct data URIs isolate invitations.


### Read-only monitoring checkpoint (7 December)

GA4 runReport for6–7 Dec (Europe/Warsaw) returned no17.34 session rows yet. Global17.33:11 session-start events/9 users on6 Dec and8/7 on7 Dec so far. BD17.33:4/4 on6 Dec,1/1 on7 Dec. One app_exception on17.31-BD on6 Dec; none returned for17.33+. This is a partial small sample, not a Play rollout confirmation or Crashlytics crash-free rate.

BigQuery daily exports in the6–7 Dec range currently return6 Dec only: Global17.33 nine distinct pseudonymous devices/11 session starts/zero app_exception; BD17.33 six/seven/zero; BD17.31 two/three/one. GA4 vs export totals differ; do not reconcile them as equivalent user/session denominators. No17.34 rows yet in this read. No fatal-session Crashlytics denominator was retrieved during this implementation; recurrence/crash-free session verification remains a release monitoring step.


### Final automated results

- Backend local unit/VM suites:19 passed,0 failed,0 skipped (15 lifecycle +2 transport TTL +2 scheduler/completion).
- Real local Firestore emulator:5 passed,0 failed,0 skipped. The no-emulator skipped form is not counted as verification.
- Targeted Android Global:35 passed,0 failed,0 skipped. Bangladesh:35 passed,0 failed,0 skipped.
- Both DEV debug APK builds:SUCCESS, including the final Menu server-time recovery change.
- Translation audit:zero missing keys/pairs in both flavours across20 locales.106 existing identical translations remain audit observations, not missing strings introduced here.
- git diff --check:clean. Existing Gradle deprecation/JDK agent/test source warnings remain; no build failures in final runs. Whole-repository tests, release signing builds, live DEV service calls and physical device tests were not performed.
