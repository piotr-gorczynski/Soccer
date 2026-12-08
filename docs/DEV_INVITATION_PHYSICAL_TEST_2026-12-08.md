# Bangladesh DEV physical invitation test — 8 December 2026

Build under test:17.34-BD/code70, source91055678, Firebase soccer-dev-1744877837. Both phones' installed public APK resources were checked against DEV. No production changes.

Test fixture:t7ky3zqTsvGjNqHBAIo4 (`DEV Invitation Test - 08 Dec`), no prizes. Both users joined through normal General Tournament Game Rules acceptance; after verifying exactly two participants, only this synthetic DEV fixture was started with one scheduled round-robin match. Other tournaments were untouched.

A:SM-A405FN, PlayerY4ETT9mati. B:SM-A505FN, Player8MTS4Sstary. Both online initially, usable push registrations, no FCM error, no active matches/pending invitations. Family Link daily limit initially blocked A; owner granted time manually. No parental settings were bypassed or changed by the test automation.

## Completed checks

- PASS:three rapid Invite taps on A produced one server invitation. Actual screenshot/video captures the green Sending invitation overlay and disabled Invite control; A then shows named waiting screen and server-anchored countdown.
- PASS:invitation5RjJe6Ph6sFqaOUnjF5I pending, match remained scheduled. FCM accepted submission08:08:51Z; B app receipt logged09:08:54 CET. Submission and receipt are separate observations.
- PASS:Home10 seconds/relaunch retained the same invitation. First Menu return displayed the normal tournament-start reminder; dismissing it resumed waiting. No duplicate invitation/cancellation.
- PASS:Back confirmation explains cancellation; No leaves pending. Yes committed cancelled with cancellation_source=back at08:11:53Z and returned safely. Match remained scheduled.
- PASS:with B backgrounded, next invitationpfuY9A2o9ohbAfk7f5oy was delivered. Two distinct notifications09:08/09:13 were present. Opening old notification showed Invite was cancelled while new invite stayed pending. Opening new notification focused/highlighted the correct green row, sender and countdown. No auto acceptance/game launch.
- PASS:explicit Cancel Invite on A committed cancellation_source=button08:15:47Z and closed waiting. B removed the pending row/Accept button and moved it to history. Match stayed scheduled.
- FAIL (UI):B's focusedInvitationStatus banner continued counting down after live cancellation, despite No pending invitations and Cancelled history. Captured direct screenshot `mobile/build/invitation-stale-banner-after-cancel.png`. Source inspection:pending-list updates do not invalidate/refresh focusedValid; onPause/time expiry does. No application fix made during these tests.
- PASS:third invitation0IMaGomy1f2Tq93IbWgN created08:17:21Z while B network off/background process killed. B's Wi-Fi and mobile data were both1 beforehand and restored to1. B app receipt after reconnection logged09:18:23 CET.
- PASS:A background process was actually killed (pidof empty), then relaunched. Fresh process resumed WaitingActivity with the same third invitation and reduced countdown. Direct screenshot and activity/process check confirm recovery.

## Capture caveat

After process restart, an initial UIAutomator dump reused an old file when fresh capture was unavailable. The helper now uses unique filenames and never falls back to stale XML. Post-restart conclusions above were independently verified with a fresh dump, live activity/PID and direct screenshot. The stale cancellation-banner defect is independently confirmed in its direct screenshot, not inferred solely from XML.

## Pending checks

Natural expiry/retained notification; offline sender bounded timeout/retry; successful acceptance and actual gameplay completion; live Auth/Terms-required notification return; portrait/rotation controls; English/Bengali locale pass; analytics consent/age negatives. Automated tests from previous implementation are separate and do not count as physical execution.

Temporary DEV device analytics debug mode was enabled to inspect later event names; no consent/age settings or GA4 configuration was changed. Restore it after the session. No private Firebase token/session storage used for account identification; UI nicknames were matched through authorized DEV backend queries. Source/client/backend deployment and app version remain unchanged during tests.


## Further physical results

- PASS:natural expiry of third invitation at08:22:21.278Z; observed expired08:22:26.174Z with cancellation_source=timer. A left waiting; match stayed scheduled. Opening B's retained notification initially showed Invitation expired, no pending invitation/Accept button.
- FAIL (UI):about30 seconds after opening that already-expired notification, focusedInvitationStatus was overwritten with Connection unavailable. Please retry despite healthy B connectivity. The scheduled focus timeout only tests !focusedValid; a successful terminal response leaves it false, so it is incorrectly replaced later. Same banner component, separate regression case from live cancellation.
- PASS:sender offline32 seconds, original Wi-Fi1/mobile data0. Sending overlay bounded; controls restored, no fourth invitation committed. Original connectivity restored exactly. Direct screenshot captured before restoration. Does not prove a specific injected Firestore listener error; ordinary SDK offline behavior differs from forced errors.
- Temporary Android analytics debug property before tests:A empty, B .none.; will restore after observing later events. No consent/age setting changed.


## Successful physical acceptance and gameplay

- PASS:after restoring A connectivity, final invitation1GQTV7VXFpUVrXnkQmRQ created08:25:12Z. Current notification opened B's correct pending row. Two rapid Accept taps produced one accepted invitation and one active fixture.
- PASS:both actual phones rendered the same game. Backend after acceptance:active, turn0, remainingTime0=300/remainingTime1=300, exactly one initial move(3,4,p0). Backend accepted/match_started logged08:26:14.538Z. A waited for B; B had the first turn.
- PASS:legal moves were played by ADB taps on the actual canvases, synchronized through normal client/backend paths. No result or game moves were administratively injected. Final records:(3,4),(3,3),(3,2),(3,1),(3,0),(3,-1). Backend completed, reason goal, winnerPlayer8MTS4Sstary; both phones showed the same winner dialog. Backend match_completed logged08:29:50.940Z.
- Harness observation:an initial final-goal tap was sent from A after a stale server-turn read; no move was accepted. After confirming the authoritative turn, B's goal tap completed normally. That initial script attempt returned failure and is not represented as a clean full scripted run.
- PASS:return to A's lobby shows completed/you lost, This match is already completed, and no new invitation was created.
- FAIL (UI):returning B from its completed game shows top banner Invitation expired while the corresponding history row correctly says Accepted. focusInvitationFromNotification maps every non-pending/non-cancelled state to expired; accepted needs its own accurate terminal rendering.

## Telemetry and scope limits

Backend created, FCM-submitted, cancelled(back/button), expired(timer), accepted, match_started and match_completed were observed. On-device receipt of all three pre-acceptance test pushes was separately observed through the service's type=invite log. No assumption of delivery based solely on FCM acceptance.

Client invitation_lifecycle events were not observed in the sampled FA log output. Temporary debug properties were enabled after SDK initialization and no client/GA4 ingestion conclusion can be drawn from that sample. Do not mark the GA4 client funnel as verified. Consent/age gating was not overridden. Cleared temporary FA/debug properties after the session; A analytics debug restored empty, B restored .none. Network restored:A Wi-Fi1/mobile data0; B Wi-Fi1/mobile data1.

Not physically executed:Global variant, Bengali UI locale, notification route with genuinely unaccepted Terms/logged-out identity, physical rotation (portrait app), deliberate device clock change, forced listener-specific error, second-session sender cancellation and age/consent-negative analytics. Automated coverage remains separate.

Three confirmed UI failures share focusedInvitationStatus lifecycle/state handling:live cancellation leaves countdown, terminal result overwritten by30-second timeout, accepted invite displayed as expired. Source location:InvitationsActivity.focusInvitationFromNotification/updateFocusedCountdown and incoming-list updates. No app code, version, backend deployment or production data changed during this physical session. Existing database-copy changes preserved.
