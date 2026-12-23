# Invitation validity: three minutes — 23 December 2026

## Behaviour and scope

Global and Bangladesh, friendly and tournament invitations: new invitations receive
`expireAt = server creation time + 180000 ms`. The canonical lifecycle helper is
the sole source of invitation deadlines. Already-created invitations retain their
stored deadline; no invitation migration or remote writes are part of this change.

Accepting is rejected at or after `expireAt`, even if the invitation document still
has `pending` status. `expireInvite` rejects premature expiry and the existing
`expireStaleInvites` scheduler rechecks stored deadlines transactionally. Its existing
once-per-minute schedule is unchanged. Document cleanup can occur on a later scan;
this does not extend the acceptance window.

The invitation FCM sender caps its transport TTL at the smaller of remaining
validity and 180000 ms. Pending-invitation reuse, cancellation, recipient controls,
game clocks, presence, tournament rules and push observations keep their behaviour.

## Frontend

Android already reads `expireAtMs` and `serverNowMs` from `getInvitationStatus` and
uses elapsed realtime for the waiting/banner countdown. It has no five-minute
timeout to replace in this flow. Remove the waiting layout's fixed initial `05:00`
placeholder; keep it empty until the authoritative time is known.

Current published clients using `getInvitationStatus` already display three minutes
when the server returns the shorter deadline. Backend rollout therefore does not
require forcing an upgrade of those clients. This does not claim that every older
historical client has the same UI implementation. A later APK can include the layout
cleanup. Gradle version stays unchanged.
The generic five-minute resource is no longer referenced by the waiting layout;
five-minute match-clock/inactivity settings are deliberately unrelated to this TTL.

## Regulation and Terms audit

Read-only inspection of PROD on 23 December 2026 covered seven active regulation
documents, 73 translation documents and 990 individual rules. Invitation-word
search candidates were reviewed: references to guest accounts in French/Spanish
and an unclaimed-prize term in Urdu were false positives. No clause specified
a five-minute invitation acceptance period. English five-minute provisions describe
the chess clock or stale match inactivity; keep them unchanged.

All 22 currently used versioned Terms pages were fetched from the published domain:
20 under `terms/GLOBAL-terms-2026-10-13/`, plus BD-terms-2026-10-14 EN/BN. Their text
matched repository copies (allowing newline normalization); no five-minute invitation
provision was found. Sources include:

- [Global Terms EN](https://piotr-gorczynski.com/terms/GLOBAL-terms-2026-10-13/en.html)
- [BD Terms EN](https://piotr-gorczynski.com/bangladesh/terms/BD-terms-2026-10-14.html)
- [BD Terms BN](https://piotr-gorczynski.com/bangladesh/terms/BD-terms-2026-10-14-bn.html)

No published regulation, Terms version, acceptance record or legal document hash
was modified. This is a consistency audit, not a broader legal compliance review.

## Deployment

At initial preparation, this change was not deployed. Deployment is a separate,
explicitly authorized step using the sequence below. No production notification
send or production data migration is required by this change.

After commit/push and deployment approval, use existing remote-branch triggers:

1. **350** — deploy creation with the canonical three-minute validity.
2. **270** — deploy invitation notifications with the matching transport TTL cap.

Promote/test DEV before TEST and PROD through the usual workflow. The accept,
cancel, status/expiry and scheduled expiry handlers consume stored `expireAt` and
need no behavioural change or mandatory redeployment for this TTL update. They
remain compatible with both old and new deadlines. The canonical file is also
bundled with 240/360/390 on their next normal deployment.

## Verification

- Node lifecycle, notification, scheduler and tracked sender regression selection:
  43 passed, no skips. Tests cover three-minute creation for friendly/tournament,
  acceptance before the boundary, rejection at the boundary, premature expiry,
  preservation of legacy five-minute deadlines and FCM remaining TTL/cap.
- Real local Firestore demo emulator: six passed, no skips, including controlled
  server-time boundary checks and concurrent creation/accept/cancel/expire cases.
  This is isolated emulator verification, not a cloud deployment or real delivery.
- Android checks cover Global and Bangladesh, server-anchored `03:00` → `00:01`,
  no premature expiry call, the clock's exact three-minute boundary, expiry on
  the next UI timer tick, banners and lifecycle.
  Final four-class targeted selection: Global 56 passed; Bangladesh 56 passed;
  zero failures, errors or skips in each. Both Gradle tasks succeeded separately.
  The view test allows the normal one-second polling cadence; exact millisecond
  boundary/rounding checks belong to the isolated clock and backend tests.
- An initial Gradle invocation applied the filters only to the last of two tasks,
  unintentionally starting an unfiltered Global suite. It was stopped after
  unrelated account/default-SDK failures. That aborted run is not evidence of a
  clean full suite; targeted tasks are executed separately. No unrelated fixes
  were made and no full-suite pass is claimed.

## Physical DEV verification — 23 December 2026

Source: `5d0dcdec0c65e3c66c7d567f57068def875aff03`. Built both DEV debug APKs
successfully: Global 17.39 / Bangladesh 17.39-BD, versionCode 77. Verified target
Firebase project `soccer-dev-1744877837`. Devices: Samsung SM-A505FN (Android 11)
and SM-A405FN (Android 9). Only DEV accounts and the deployed DEV backend were used.

| Physical scenario | Global | Bangladesh |
| --- | --- | --- |
| Send friendly invitation through the normal UI | PASS | PASS |
| Server deadline approximately 180 seconds after committed creation | PASS: 179,700 ms | PASS: 179,565 ms |
| Sender countdown follows server deadline | PASS: 02:47, then 01:03 | PASS: 02:57, 01:52, 00:37 |
| Push visible with recipient app backgrounded using Home | PASS, SM-A405FN | PASS, SM-A505FN |
| Notification tap opens the correct pending invitation/countdown | PASS | PASS |
| Wait the actual three minutes without editing deadline or system clock | PASS | PASS |
| Expiry removes Accept; recipient shows expired; sender leaves waiting | PASS | PASS |
| Firestore invitation becomes expired without creating a match | PASS | PASS |
| New invitation accepted before deadline; game opens on both phones | PASS: accepted after 24.689 s | PASS: accepted after 3.875 s |
| Accepted test match finished through normal UI forfeit | PASS: completed | PASS: completed |
| Explicit cancellation of a fresh invitation | Not repeated | PASS: cancelled, removed from pending list |

Actual expiry deadlines were 11:02:17.857 UTC (Global) and 11:14:01.888 UTC (BD).
The small difference from exactly 180,000 ms above is expected: `expireAt` is
calculated before the Firestore server timestamp used by `createdAt` commits.
No expiry field or device clock was shortened to accelerate these physical tests.
Global background/foreground also preserved the same outgoing invitation and
reduced countdown; it did not restart or cancel it. Sent counters refreshed after
expiry (1 sent) and BD cancellation (3 sent, 1 accepted).

FCM accepted all five submissions. Global's background test additionally recorded
client receipt and tap acknowledgements. On SM-A505FN the BD install started
without an authenticated session, so a new anonymous DEV account was created via
the normal Terms/nickname flow. Optional Analytics consent was declined; push was
visibly delivered and tapped, while receipt/tap telemetry remained absent. These
are separate observations: FCM acceptance alone was not treated as device delivery.
Existing consent choices on the other restored sessions were left unchanged.

Both phones are left with BD DEV installed. Global DEV was removed with Android's
keep-data option while switching market flavours. The temporary USB keep-awake
setting was restored to its original value (0) on both phones. Production data,
TEST/PROD deployments and application versions were not changed during testing.

Scope limitation: these new physical checks exercised **friendly** invitations.
Tournament-specific three-minute creation and exact-boundary acceptance rejection
are covered by the automated tests above, not claimed as new physical tournament
verification. Network-loss, incorrect-clock and process-kill scenarios were not
repeated in this pass. Dated December 8 physical results remain evidence of the
earlier five-minute policy, not of this change.

Two unrelated observations were not changed: immediately returning before an
asynchronous Add Friend request finished showed the old friend list until reopened;
the focused status for a previously tapped expired invitation remained above newer
rows until another notification was opened. Neither prevented the TTL tests.
