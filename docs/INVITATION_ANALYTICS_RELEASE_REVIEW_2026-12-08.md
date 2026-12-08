# Invitation Analytics review for 17.35

## Evidence boundary

Client `invitation_lifecycle` stages attempted, created, opened, accepted, cancelled and
expired were inspected individually in DEV GA4 DebugView during the physical tests.
See [physical banner report](DEV_INVITATION_BANNER_FIX_2026-12-08.md).
Backend structured logs are not GA4 events. DEV has no available BigQuery dataset/export.
No Analytics settings, consent preferences, age policy or backend telemetry were changed.

## Remaining stages: implementation and test coverage

| Stage | Actual producer | Coverage added/reviewed | Live DebugView status |
| --- | --- | --- | --- |
| viewed | InvitationsActivity pending-list snapshot, once per invitation ID per Activity instance | InvitationBannerActivityTest.repeatedListSnapshotsRecordViewedOncePerActivity drives the real query callback twice and verifies one diagnostic emission. | Not yet individually inspected; do not infer verification from an opened event. |
| failed | InvitationSending send failure; WaitingActivity read/listener/timeout failure; InvitationsActivity acceptance failure | WaitingActivityReliabilityTest.listenerFailureHasRetryAndDoesNotCancelServerInvite now verifies failed/failure/network at the real failure producer, recovery UI, and no server cancellation. Existing InvitationReliabilityTest checks sanitization and age/consent suppression at the Analytics boundary. | Not individually verified. The receiver banner's own error renderer does not emit failed, so the physical banner offline test is not evidence of this event. |
| match_started | GameActivity.onClockUpdate observes active or legacy playing in a tournament fixture | InvitationMatchTelemetryTest drives the actual callback: active/playing deduplicate; pending local writes, scheduled/missing/error snapshots and friendly paths do not count. | Not individually verified live; the later physical games used friendly paths. |
| match_completed | GameActivity.onClockUpdate observes completed in a tournament fixture | Same suite verifies completion is separate and deduplicated within the Activity; a fresh Activity revisiting the completed fixture emits another observation. | Not individually verified live. |

InvitationMatchTelemetryTest does not start the game engine or inject results. It exercises
the existing snapshot callback with its rendering guard enabled and mocks only the
diagnostic boundary. This verifies producer behaviour, not SDK upload or GA4 ingestion.

Focused invitation suites: **68 passed per flavour**, 0 failures and 0 skipped. The
previous physical-test report's 63-test results remain the historical pre-release run;
the increase is one real list-observation test and four tournament-match producer tests.

## Interpretation limits

- `viewed` is a list-listener observation, not proof the player read or attended to a row.
  The listener is not explicitly gated by foreground visibility and can receive cached or
  background updates. A recreated Activity can count the same invitation again.
- `failed` does not cover every screen error. WaitingActivity currently classifies its
  general read/listener failure as network; it is not exact root-cause attribution.
- Match stages count observed snapshots, not exactly-once transitions or first moves.
  `hasPendingWrites` is checked, but cache-origin snapshots are not excluded. Reopening
  results can produce another completed observation. Use authoritative Firestore/backend
  records for exact match totals; never equate these events with prize eligibility.
- A match stage marked as observed while optional collection is disallowed is not replayed
  later within the same Activity. No consent/age restriction should be overridden for a test.
- Each flavour, device and stage needs its own ingestion evidence. A valid payload unit test
  cannot substitute for DebugView. No raw invitation ID, UID, nickname, token or exception
  message is added to the event payload by these changes.

## Practical remaining verification

With an allowed DEV adult/consented account, enable Analytics debug mode before normal
startup. For viewed, open a fresh incoming pending invitation and inspect its stage detail.
For failed, induce a genuine failure in the send/waiting path and inspect outcome/reason.
For tournament match stages, use a separately authorized running DEV tournament fixture,
accept and play through normal UI, then inspect active/completed observations. Do not reset
the preserved completed fixture or seed statuses merely to claim an end-to-end pass.

Current [Firebase DebugView documentation](https://firebase.google.com/docs/analytics/debugview)
describes enabling Android debug mode and inspecting individual event parameters. Debug mode
does not itself guarantee exclusion from BigQuery exports; developer filters determine that.
