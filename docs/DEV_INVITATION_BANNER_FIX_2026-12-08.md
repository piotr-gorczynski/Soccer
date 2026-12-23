# Invitation banner lifecycle fixes — DEV, 8 December 2026

Historical physical-test results below used the then-current five-minute invitation
validity. New invitations are shortened to three minutes by the later
[23 December change](INVITATION_VALIDITY_2026-12-23.md); retain these original
measurements as historical evidence.

## Scope and baseline

Android fixes on `dev`, using the existing DEV backend deployed from `91055678`.
No backend source or deployment, TEST/PROD data, application version, invitation lifetime,
tournament rules, scheduling, scoring or payouts changed. Version remains 17.34 / code 70
(17.34-BD for Bangladesh). Unrelated database-copy script edits remain intact.

## Confirmed causes and correction

| Defect | Cause | Correction |
| --- | --- | --- |
| A: cancelled invitation leaves countdown | The pending-list query removes the invitation, but the notification focus owns a separate timer and never observes that invitation's terminal state. | Observe the focused document independently. A server cancellation disposes its subscription and timer, invalidates outstanding callbacks, hides the banner, clears highlighting and consumes the matching Intent context. |
| B: expired becomes connection error | The old 30-second fallback tests only `!focusedValid`; a successful expired response leaves that flag false, so the fallback overwrites the result. | Explicit states and request/generation tokens. A timeout applies only to its unresolved loading request. Expiration cancels outstanding work and remains terminal, including recreation/offline resume. |
| C: accepted becomes expired | The non-pending branch classifies every status except cancelled as expired, and retains consumed notification extras. | Process accepted/cancelled before checking timestamps. Successful acceptance consumes matching focus before opening gameplay. A late acceptance of an older invitation cannot clear a newer notification. No match write is performed by the banner. |

One `InvitationBannerController` owns hidden/loading/pending/expired/unavailable/error state,
the monotonic countdown, one document subscription and the bounded request timeout.
All obsolete callbacks are ignored, including callbacks arriving after pause, terminal state,
retry or a newer notification. Pending countdown reaching zero requests authoritative status
instead of guessing that a previously accepted invitation expired.

Accepted/cancelled IDs and known-expired IDs are bounded to 32 entries each and restored
through saved instance state. A cold process without saved state queries the existing
authenticated `getInvitationStatus` endpoint. Firebase callable requests already in flight
cannot be cancelled through this API; their completions are invalidated and cannot render UI.

Activity-level tests also exposed a resume-order issue: checking Lifecycle.RESUMED inside
`onResume()` can skip initialization. An explicit resume/pause flag now controls attachment.
An Activity redirected/finished by the existing age/access gate does not start banner requests.
No age or consent restriction was weakened.

## Modified application/test files

- `mobile/app/src/main/java/piotr_gorczynski/soccer2/InvitationsActivity.java`
- `mobile/app/src/main/java/piotr_gorczynski/soccer2/InvitationBannerController.java` (new)
- `mobile/app/src/test/java/piotr_gorczynski/soccer2/InvitationBannerControllerTest.java` (new)
- `mobile/app/src/test/java/piotr_gorczynski/soccer2/InvitationBannerActivityTest.java` (new)

## Automated verification

The focused suite includes controller state/race tests, actual Activity rendering/Intent/
recreation tests, InvitationReliabilityTest, WaitingActivityReliabilityTest,
TournamentNotificationHelperTest, TournamentNotificationStringsTest,
TermsEntryActivityTest and MatchAdapterTest.

Covered: live/other-device cancellation; delayed pending/error callbacks after expiry;
genuine unresolved network timeout and retry; acceptance after original deadline;
gameplay/return; background/foreground; saved recreation and cold-process reconciliation;
new invitation after terminal state; late responses/acceptance for older invitations;
and the existing access-gate redirect.

Final results: **63 passed, 0 failures, 0 errors, 0 skipped for Global**, and
**63 passed, 0 failures, 0 errors, 0 skipped for Bangladesh**. Of these, 21 controller
tests and 7 actual-Activity tests are new per flavour. Both
`:app:assemble_devGlobalDebug` and `:app:assemble_devBangladeshDebug` succeeded on the final source.

An initial Gradle invocation with multiple tasks accidentally ran an unrestricted suite:
test filters applied to a different task. That run was stopped after unrelated failures.
It is not a full-suite success claim or a baseline assessment of those failures. The
focused suites were then invoked separately with explicit filters for each flavour.

## Bangladesh physical verification

Same two phones and accounts: SM-A405FN / PlayerY4ETT9mati and
SM-A505FN / Player8MTS4Sstary. Installed with `adb install -r`, retaining app data.
The owner unlocked the first phone manually; no Family Link settings were bypassed.

| Check | Result and evidence |
| --- | --- |
| Already accepted tournament notification after original deadline | PASS: invitation `1GQTV7VXFpUVrXnkQmRQ` shows Accepted in history, no expired/connection banner. |
| Already expired tournament invitation, wait beyond 30 seconds | PASS: `0IMaGomy1f2Tq93IbWgN` remains Invitation expired, no connection error. |
| Live countdown cancelled on other phone | PASS: new friendly invitation `yYrIuPPDTYeUyB5zo7Mw`; B sends, actual push opens A's countdown, B cancels, A's banner immediately disappears and history says Cancelled. |
| Cancelled focus after background/foreground and old timeout | PASS: remains hidden; no pending invitation. |
| New notification after old terminal state | PASS: A sends `NWKekccshQ2rAYmmH6xc`; actual push opens B's new pending invitation and countdown. |
| Accept, real gameplay, completion, return | PASS: B accepts; both phones play legal moves through UI. Friendly match `matches/XHTFKkjV7jIFXkK6slQj` completes by goal, winner PlayerY4ETT9mati. Both return with no obsolete banner. |
| Reopen accepted/completed invitation after its original deadline | PASS at 09:24:04 UTC: original deadline 09:23:29.261 UTC, invitation still accepted, match completed, no expired banner. |
| Original tournament result preserved | PASS: original `tournaments/t7ky3zqTsvGjNqHBAIo4/matches/physical_pair_01` remains completed. Its four invitations were unchanged. |

The fresh cancellation and second completed match use friendlies to exercise the shared
banner without resetting an already completed tournament fixture or changing scheduling.
The terminal tournament checks use the real original tournament invitations. Do not describe
the second game as a newly completed tournament match.

## Client GA4 and BigQuery

DEV DebugView opened successfully: Firebase `soccer-dev-1744877837`, GA4 property
`503027670`. This is separate from PROD property `503154947`.
Debug mode was enabled before normal app startup; normal UMP handling resolved to obtained
consent and analytics storage allowed. No consent preference or age declaration was injected.

Confirmed in the actual DebugView event detail (not inferred from backend logs):

| Event | Observed parameter | Value |
| --- | --- | --- |
| invitation_lifecycle | stage | opened |
| invitation_lifecycle | outcome | shown |
| invitation_lifecycle | reason | none |
| invitation_lifecycle | invitation_type | friendly |
| invitation_lifecycle | cancellation_source | notification |
| invitation_lifecycle | stage / outcome | attempted / submit |
| invitation_lifecycle | stage / outcome | created / success |

Sender attempted/created were inspected individually in the 10:18:29 local DebugView
timeline. The selected debug device was Samsung SM-A405FN. Its app properties show `_dev`,
`bangladesh`, `debug`, `17.34-BD`, language `en`. Other stages/devices must be reported
individually as observed or unverified; this is not blanket verification of the full funnel.

Authorized BigQuery datasets.list for the DEV project returned HTTP 200 and an empty
dataset list. There is no DEV BigQuery export available for this verification. No export
or Analytics setting was created/changed. Current Firebase documentation says debug events
are included in daily exports by default unless an appropriate developer traffic filter
excludes them; debug mode alone is not an export exclusion guarantee.

References checked 8 December 2026:

- [Firebase DebugView and debug-mode export behaviour](https://firebase.google.com/docs/analytics/debugview)
- [Firestore listener lifecycle and detach](https://firebase.google.com/docs/firestore/query-data/listen)

## Exact focused retest procedure (repeat for Global after Bangladesh)

1. Use the DEV debug build on both phones and two legitimate signed-in test accounts.
   Complete actual language, age, consent and Terms prompts normally; never edit private
   preferences or bypass a restricted account. Keep the existing completed fixture intact.
2. Sender invites recipient through the existing friend/lobby UI. Recipient opens the actual
   invitation push. Verify correct opponent, pending row and countdown. Sender cancels.
   Verify immediate disappearance, no Accept row, Cancelled history, no reappearance after
   at least 35 seconds or Home/resume.
3. Send another invitation and allow the unchanged five-minute TTL to expire (or reopen a
   genuinely expired invitation). Verify Invitation expired remains unchanged for at least
   35 seconds; Home/resume and Activity/process restoration must not show a connection error
   merely because the invitation is terminal.
4. Send a new invitation after the previous terminal state. Open its real push; verify only
   this invitation is focused. Accept, play and complete a real separate match. Return to
   the list/Menu, then reopen after the original five-minute deadline. Verify Accepted
   history and no expired/countdown banner. Verify completed result remains unchanged.
5. For a genuine unresolved connectivity problem, verify bounded loading/error and explicit
   tap-to-retry; reconnect and verify recovery. Do not confuse this with known terminal expiry.
6. With existing allowed Analytics consent/age only, enable debug mode before restart and
   inspect invitation_lifecycle details in DEV DebugView. Record each stage/source/type and
   app variant independently. Age/consent denial must suppress optional collection.
7. Restore temporary Analytics debug/log properties. Do not change backend TTL or deployment.

## Global physical follow-up

Global DEV APK installed successfully on both phones; no prior Global package was present.
Owner completed language/age startup and personally accepted Terms and anonymous onboarding.
Accounts: SM-A405FN / PlayerLMZ4Y6na5i2, SM-A505FN / PlayerZ5K7XGstary2.
Both final Global DEV builds were installed with data preserved. No ACCEPT was pressed by
the agent. Normal access/age startup was retained on process restart.

| Check | Result and evidence |
| --- | --- |
| Real push and focus | PASS: `xmuoWLFvddisJ9hOailW` opens B's correct pending row, Accept and countdown. |
| Cancellation on A while B shows countdown | PASS: after the asynchronous server cancellation commits, B removes both banner and pending row; history says Cancelled. |
| Cancelled focus after Home/resume and old 30-second fallback | PASS: remains hidden, no Accept row or connection error. |
| Real process restart during second pending invitation | PASS with navigation distinction: B PID 25351 was killed in background; launcher started PID 10644 and returned safely to Menu. Reopening the same invitation `mFyPQWV6vefIVSEdXeuR` after normal access startup reconciles pending state and remaining time, without a duplicate. This is not a claim that launcher automatically restores notification focus. |
| Genuine network timeout and retry | PASS: temporarily disabled B Wi-Fi/mobile data (originally both enabled), resumed pending focus, observed Connection unavailable after the bounded timeout. Restored both settings in finally; tapping the banner recovered the same pending invitation with 15 seconds left. |
| Natural five-minute expiry | PASS: `mFyPQWV6vefIVSEdXeuR` deadline 10:11:03.030 UTC, monitor observed expired at 10:11:16.955 UTC. B shows Invitation expired and no Accept row. Deadline/TTL unchanged. |
| Expired stability beyond obsolete timeout | PASS: left expired banner visible for an additional 35 seconds, then captured unchanged Invitation expired with no pending Accept row. |
| New invitation after terminal expiry | PASS: actual push for `KcL0zMIdhK6gRcoYW1Vb` opens the correct new pending row and countdown. |
| Accept, real gameplay and return | PASS: B accepts; both phones play legal moves. `matches/aXH6sxY44zqNiKhzw387` completes by goal, winner PlayerLMZ4Y6na5i2, six move records including the initial position. Both winner dialogs agree. Return shows Accepted history and no obsolete banner. |
| Accepted after original deadline | PASS: original deadline 10:18:11.688 UTC; checked accepted at 10:19:38.783 UTC. Reopened using exported InvitationsActivity with the same ID: no expired/countdown banner, correct Accepted history. |
| Preserved original tournament | PASS: original Bangladesh physical_pair_01 remains completed by goal with six move records. No reset or result injection. |
| Fatal crash diagnostic | Current Global processes A PID 9059 and B PID 10644 retained; PID-scoped crash buffers readable and contain zero FATAL EXCEPTION entries. UID filtering was unsupported on these devices, so this is not a claim about all historical processes. |

Global DebugView independently shows app_variant=global, app_version=17.34,
app_environment=_dev and invitation_lifecycle. Actual cancellation detail inspected:
stage=cancelled, cancellation_source=button. Also inspected natural expiry on A:
stage=expired, cancellation_source=timer (11:11:06 local timeline). Selected the recipient
Samsung SM-A505FN separately in direct GA4 DebugView and inspected stage=accepted,
outcome=success (11:13:55 local timeline). Normal UMP consent and Analytics storage
were allowed; no preference/age injection was used.

## Final status and limits

All three focused banner regressions passed on the actual Bangladesh and Global DEV phones.
Both flavours also passed the 63-test focused suite and final DEV APK builds. Global
physical testing used a fresh friendly match, as did the additional Bangladesh completion
test. Existing tournament accepted/expired notifications were checked on Bangladesh;
this is not a claim that a new Global tournament fixture was played.

The client GA4 opened/attempted/created stages were individually verified on Bangladesh;
cancelled/expired/accepted were individually verified on Global. This is distinct from
backend logs and is not full end-to-end coverage of every stage on every flavour. In
particular, tournament-only match_started/match_completed, deliberate error-stage payloads,
physical consent-denial/teen suppression, and Bengali UI were not all verified live in this
session. Existing automated tests and consent/age guards are separate evidence. No DEV
BigQuery dataset exists. No Analytics configuration was changed.

Restored temporary Analytics debug/log properties to their original values (A empty,
B .none.; FA tag empty) and B Wi-Fi/mobile data to their original enabled/enabled state.

No backend redeployment is necessary for these Android changes. Additional GA4 stage/device
verification remains separate from the completed automated tests and backend diagnostics.
No Android release or commit/push performed as part of this fix request.

## Release-finalization follow-up

The subsequent 17.35 preparation reviewed the four remaining telemetry producers and added
producer-level tests without changing application or backend behaviour. Both focused suites
now pass **68 tests per flavour** (0 failures/skipped). See
[Analytics review and remaining evidence limits](INVITATION_ANALYTICS_RELEASE_REVIEW_2026-12-08.md).
The original 63-test results and physical-device version numbers above describe the prior
physical verification, not a second claimed 17.35 physical run.
