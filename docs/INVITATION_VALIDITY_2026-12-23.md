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

Physical two-device three-minute testing remains a later DEV deployment step;
the current manual procedure has been updated. Dated December 8 physical results
document the earlier five-minute policy and must not be rewritten as new evidence.
