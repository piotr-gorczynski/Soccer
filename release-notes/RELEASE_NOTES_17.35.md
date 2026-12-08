# 17.35 / 17.35-BD — versionCode 71

## Verified production baseline

Checked Google Play Console on 8 December 2026 using the owner's developer account:

| Application | Current production | Status | Console release time |
| --- | --- | --- | --- |
| piotr_gorczynski.soccer2 | 70 (17.34) | Available on Google Play, full rollout | 7 December 2026, 20:25 |
| piotr_gorczynski.soccer2.bd | 70 (17.34-BD) | Available on Google Play, full rollout | 7 December 2026, 20:01 |

Times above are as displayed by the Console. All app bundles was searched for code 71
separately for each package; both returned No results. Code 71 was applied only after
these checks. Availability is a point-in-time check, not a Play reservation; recheck if
another release is uploaded before these bundles.

## All changes since each production release

The production branch baseline is `25e6f543` (contains the 17.34 preparation `db29a3ef`).
Changes after that baseline are the earlier invitation implementation `91055678`, followed
by the reviewed banner fixes/tests/reports `dd5e9ba3`. The 17.34 translations, age-screen
flash fix and deleted-account login explanation are already production features and are
not repeated as new 17.35 changes.

Both flavours receive:

- Shared invitation sending progress, debounce, bounded request UI and retry/recovery.
- Clearer lobby availability explanations, including offline opponents; completed/active
  fixtures cannot be reinitialized. Legacy playing is treated as active.
- Server-anchored five-minute countdowns, explicit cancellation, and recovery after
  lifecycle/network interruptions. Home/background does not cancel invitations.
- Notification identity per invitation and accurate focus through the existing entry gates.
- One banner controller disposing timers/listeners and rejecting stale callbacks; terminal
  cancellation, expiry and acceptance cannot be overwritten by obsolete countdowns/errors.
- Consumption of accepted notification context before gameplay; completed results untouched.
- Localized invitation messages across all 20 application languages and controlled
  invitation lifecycle diagnostics, respecting the existing age and consent policy.

Earlier backend changes, already tested/deployed on DEV, include transactional creation,
acceptance, cancellation and expiry, idempotency, protected active/completed fixtures,
status endpoint, outgoing recovery index, bounded notification TTL and completion logs.
They must still be promoted/deployed to TEST and PROD before Android publication.
The banner-fix commit itself introduces no backend changes.

No tournament rules, five-minute TTL, scoring, scheduling, payouts or age/consent
requirements changed in this preparation. Unrelated database-copy changes remain local.

## Google Play notes

- [Global: 18 established language sections](GOOGLE_PLAY_RELEASE_NOTES_v17.35.txt).
- [Bangladesh: English and Bengali](GOOGLE_PLAY_RELEASE_NOTES_v17.35-BD.txt).
- All bullets begin with emojis; locale sets match 17.34. Longest section is 301 characters
  for Global and 226 for Bangladesh, within the 500-character limit.
- Translation audit: zero missing resource pairs for both application flavours.

## Verification

- Both physical DEV two-device banner regressions passed on SM-A405FN and SM-A505FN.
  These physical tests used 17.34/70 code before this metadata-only version bump.
- Focused invitation tests after the telemetry review: **68 passed per flavour**, no failures
  or skips. This is not a claim that the repository's entire test suite is green.
- Producer coverage added for viewed, failed and tournament match stages; see
  [Analytics review](../docs/INVITATION_ANALYTICS_RELEASE_REVIEW_2026-12-08.md).
- Individual live client stages confirmed: attempted, created, opened, accepted, cancelled,
  expired. Remaining live-stage/consent/device limits are explicitly documented; DEV has no
  BigQuery dataset available. Backend diagnostic logs are separate evidence.
- Prior 17.34/70 DEV APK builds passed. A first 17.35 signed-bundle build invocation was not
  executed because automatic approval review could not complete due to an account usage
  limit. This was an approval-service failure, not a compilation failure. No successful
  17.35/71 build is claimed unless subsequently recorded below.

## Publication gate

See [deployment sequence and approval checks](../docs/RELEASE_17.35_DEPLOYMENT_PLAN.md).
The release is prepared on dev only. TEST/PROD synchronization, backend deployment,
signed PROD bundle validation/upload and Google Play publication remain approval-gated.
No TEST/PROD deployment, merge or Android publication was performed in this preparation.
