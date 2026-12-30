# Push receipt and tap observations — #1297

Implemented on `dev`, shared Android code for Global and Bangladesh. The initial
implementation below predates the subsequently approved DEV deployment and physical
tests. Current release/deployment results and remaining physical-test limitations
are recorded in [17.39 release verification](../release-notes/RELEASE_NOTES_17.39.md).
TEST/PROD deployment and Android publication remain separate approval steps.

## Meaning of each signal

| Signal | Evidence | Does not establish |
| --- | --- | --- |
| `lastAttemptAt`, `attemptCount` | Backend entered the tracked FCM send path | FCM acceptance or delivery |
| `fcmAcceptedAt`, `fcmMessageId` | FCM returned a successful send response | Callback execution, notification display, reading |
| `lastFailureAt`, `lastErrorCode` | A controlled FCM error was returned | Uninstallation unless the existing invalid-registration handling establishes it |
| `clientReceipt` | Authenticated recipient reported execution of `onMessageReceived`, with measurement allowed | Notification display or reading |
| `clientTap` | Authenticated recipient reported entering the notification's explicit Activity | Receipt callback, reading the message, playing a match |

Missing fields mean **unknown**, never implicitly failed. A tap can exist without a
receipt. No observation changes presence, heartbeat, FCM registration, invitation
expiry, read versions, tournament eligibility, scores or payouts. Existing sender
handling of definitive invalid registrations is retained.

The legacy data-only messages currently used by these senders retain their original
payload/routing, with two extra data fields: `pushMessageId` and `pushKind`.
Tracked kinds: `invite` (friendly and tournament), `tournament_started`,
`support_reply` (including tournament reminders and post-payout conversations),
`tournament_winner`. Silent registration probes and payment-status pushes are not
included. Foreground inbox refreshes count as callbacks, not taps or reading.

## Backend and access

`firebase/push-observability/tracking.js` is the canonical shared module. Small
development wrappers resolve it from sender directories; deployment YAMLs copy the
canonical implementation into each packaged sender. No other module must copy a
development wrapper into an isolated function package.

`pushDeliveries/{messageId}` is an Admin-only root collection. IDs are deterministic
opaque hashes per kind/logical message/recipient (support replies include their
version). The ledger contains recipient UID, optional tournament ID, kind, timestamps,
send attempt/lease metadata, FCM response ID/error code, and the two observations.
It contains no FCM target, email, nickname, message body/title or advertising ID.
It does not add a separate flavour inference; report an environment and/or actual
tournament ID rather than guessing a player's market.

`acknowledgePushObservation`, a `us-central1` Firebase callable, requires Firebase
Auth and checks message ownership and a current non-removed user profile inside a
transaction. It accepts only the controlled schema and `analyticsAllowed=true`.
It does not accept a client-supplied UID, read/display claim, message content or
server timestamp. Direct Firestore client reads/writes remain denied by the existing
default rule, including for the intended recipient. No new public read endpoint.
Callable transport accessibility does not bypass its Auth/ownership checks. App Check
is not newly enforced; a supplied consent assertion is not server-verifiable UMP
proof. These are client-reported observations, not anti-fraud attestations.

`observedAt` is the server acknowledgement timestamp, **not an exact callback/tap
timestamp**. Offline queueing can delay it. `acknowledgedAfterExpiry` flags acknowledgement
after a known sender TTL; it does not assert late delivery or revive an invitation.
When a sender has no explicit TTL, validity and that flag remain `null` (unknown).

## Consent, identity and duplicate handling

Android uses the existing `AnalyticsRuntime.forEvents()` gate, without granting or
modifying any of the four consent types. Current UMP resolution and existing age/Play
Age access restrictions still apply. While consent is unresolved, a cold process
can hold observations in memory for up to three minutes if it has a stored
analytics grant. Submission requires current consent, age approval and the
same authenticated account. A refusal discards the pending observations.
First-time consent does not replay earlier observations.

The original notification continues to render/navigate whether measurement is allowed
or not. The new non-exported `PushNotificationEntryActivity` forwards only the existing
internal Terms or Help Centre entry routes. It never directly enters a protected lobby
or conversation. Unique URI identity prevents PendingIntent extras from being replaced
by another message. Older messages without tracking fields retain their original route.

Allowed observations queue connected-network WorkManager work. Rechecks immediately
before submission and before GA4 logging cover consent/age and signed-in UID. Stale
account-bound work is discarded. Revocation/unresolved-consent refresh cancels tagged
work and clears local deduplication. Already submitted requests cannot be recalled;
existing retained server observations expire normally, without new post-revocation
logging. Queues retry transient failures with exponential backoff, at most six attempts
and at most 24 hours; permanent authorization/schema/expiry failures are dropped.
No fallback network sender or notification permission prompt is introduced.

Receipt and tap deduplicate separately. Server transactions preserve the first
observation despite retries/concurrency. A two-minute send lease and stored FCM response
suppress ordinary duplicate backend sends. Exactly-once delivery is not guaranteed:
FCM acceptance followed by a failed ledger update can lead to a later resend. The
stable message ID still deduplicates observations. Ledger failure falls back to the
original business notification without tracking fields, so no client can acknowledge
an unauthorized/missing ledger entry. That fallback will not appear as a tracked send.

## Analytics event

One new controlled, non-conversion event: **`push_observation`**.

Parameters: `message_id`, `message_kind`, `stage` (`received` or `tapped`),
`notification_permission` (`enabled`, `disabled`, `unknown`), `channel_status`
(`enabled`, `disabled`, `unknown`, `not_applicable`). Existing build/flavour Analytics
metadata applies as usual. No UID or message contents are added to the event.
`message_id` is useful for BigQuery correlation; do not register it as a high-cardinality
GA4 UI custom dimension. No Ads conversion action/key event has been configured.

GA4 logging occurs only after a successful **nonduplicate** owner-validated backend
acknowledgement and another consent check. A lost response or SDK collection failure
can leave a backend observation without a GA4 event. Event time may be delayed by
queueing. The backend ledger is authoritative for this operational report; GA4 is a
consented measurement subset and neither proves Google Ads attribution.

## Retention and report

New ledger records get `deleteAfter = createdAt + 30 days`. Acknowledgements and the
report exclude expired records. `cleanupPushObservations` runs daily, deleting at most
2,000 expired records/run. Normal physical deletion can lag expiry by one daily run;
an outage/backlog extends this. Its summary includes `backlog` for operational alerting.
No Firestore TTL policy is silently enabled. Existing Cloud Logging retention is unchanged.

The private Android deduplication cache is capped at 256 entries and prunes entries
older than 24 hours on the next observation; it is cleared on consent refresh denial.
WorkManager has bounded retry/age checks. Completed/cancelled WorkManager history is
pruned by WorkManager's own retention policy, not by the server's cleanup job. Do not
interpret the 24-hour submission age limit as guaranteed physical disk deletion.

From repository root, an administrator with ADC Firestore read access can later run:

```powershell
node tools/push-observability/report.js dev --tournament-id ACTUAL_DEV_TOURNAMENT_ID --limit 100
node tools/push-observability/report.js dev --uid ACTUAL_DEV_USER_ID --limit 100
node tools/push-observability/report.js dev --message-id p_ACTUAL_64_HEX_CHARACTERS
```

Use only one filter. Default limit 100, maximum 500; report exposes truncation, project,
document-ID ordering and retained-sample scope. It is read-only and omits raw targets,
FCM response IDs, UIDs and contents. Aggregates separately count FCM acceptance/errors,
observed and unknown receipts/taps, with no fabricated delivery-failure rate. Old
clients/untracked sends and expired records are outside its denominator. Imported
DEV/TEST data are not proof of actual delivery in those environments. No live report
has been run or exported as part of this implementation.

## Initial deployment preparation — historical plan

Prepared `deploy_push_observability.yaml` and a proposed **630** trigger JSON; no cloud
trigger has been created. It pins the reviewed full SHA, fetches the matching remote
environment branch, selects an explicit project, runs local tests and deploys only
the new callable/retention codebase. Confirm 630 availability before eventual creation.

After explicit deployment approval: deploy the new codebase first, then the existing
sender triggers **270** (invites), **300** (start), **550** (completion), **580** (support),
each from the reviewed remote environment branch/SHA. The four existing sender YAMLs
package the shared module. Verify callable unauthenticated rejection, owner validation,
private rules, cleanup schedule and deployed revisions before physical tests. Do not
deploy source from local working files. Runtime uses existing environment identity;
verify its Firestore access and callable transport invocation configuration.

Both Android flavours need a later approved release to emit observations. Old Android
clients continue receiving notifications but cannot acknowledge/tap-track new fields;
new clients continue handling old backend payloads. Version numbers are unchanged here.

## Verification, 21 December 2026

- Pure Node regression selection: 68 passed (sender wiring, send dedup/fallback, report,
  support conversations/reminders, CLI safety and unchanged prize allocation).
- Real local Firestore demo emulator: 13 passed, including authenticated/unauthenticated
  direct-rule denial, ownership, strict schema, concurrent observations/sends, expiry,
  unknown TTL, errors/retry and retention. FCM responses are mocked, no real sends.
- Android Robolectric: `PushTelemetryTest`, `PushNotificationRoutingTest`,
  `SupportNotificationTest`, `AnalyticsRuntimeTest`, `AnalyticsConsentLifecycleTest`.
  New feature tests cover callback routing, independent taps, duplicates, disabled
  notifications/channels, API 25/30/34, pending work, consent rejection/rechecks,
  account changes, expired work, auth rejection/retry and protected navigation.
- Existing flavour-conditional skips are intentional: Global skips the BD-only
  AnalyticsRuntime test; BD skips two Global-only AnalyticsRuntime cases and the
  Global-only teen consent case. No new feature test is skipped.
- Global selected Android suite: 46 passed, 1 intentional flavour skip. Bangladesh:
  44 passed, 3 intentional flavour skips. All 22 new feature tests pass in each flavour.
- Both DEV Debug APK builds succeed. Five changed/prepared deployment YAMLs parse
  successfully, dependency-lock clean installation succeeds, and the callable package
  loads both exports. This is automated/emulator verification, **not physical FCM delivery**.

Original physical-test checklist (see current results linked above): real foreground/background,
cold process, force-stop/uninstall, delayed/offline arrival, consent revoke while queued,
notification-disabled/channel-disabled, tap to actual lobby/Help Centre and no implicit
read. Confirm separate Firestore and DEV DebugView observations. Do not equate FCM
acceptance or an unobserved callback with device display, reading or uninstallation.

References checked: [FCM Android receive behavior](https://firebase.google.com/docs/cloud-messaging/android/receive-messages),
[Firebase callable authentication](https://firebase.google.com/docs/functions/callable),
[Analytics consent API](https://firebase.google.com/docs/reference/android/com/google/firebase/analytics/FirebaseAnalytics).
