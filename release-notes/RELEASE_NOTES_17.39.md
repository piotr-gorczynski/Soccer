# 17.39 / 17.39-BD — versionCode 77

## Android changes since production 17.38 / 76

- Consent-aware push receipt and tap observations for Global and Bangladesh (#1297).
  Existing invitations, tournament starts, support messages and winner notifications
  retain their navigation. No new consent grants or advertising conversions.
- Refresh tournament presence subscriptions when returning to the lobby, avoiding
  stale player statuses and callbacks.
- New friendly and tournament invitations expire after three minutes, using the
  server deadline. Existing invitations retain their stored deadline; match clocks
  are unchanged. The waiting layout no longer has a fixed five-minute placeholder.
  Existing published clients already read the authoritative server deadline.
- `push_observation` records independent `received` and `tapped` stages, after
  authenticated server validation and current Analytics/age checks. Queued work
  rechecks consent and account identity; revocation clears pending observations.
- FCM acceptance is not device delivery; receipt is not notification display or
  reading; tapping is not a match, successful join or help-message read. Missing
  observations remain unknown. Server acknowledgement time is not device action time.

## Verification

- Existing implementation verification: 68 Node regressions and 13 Firestore demo
  emulator tests passed. Global Android selection: 46 passed, 1 intentional flavour
  skip; BD: 44 passed, 3 intentional flavour skips. All 22 new feature tests pass in
  each flavour. These skips do not omit new push tests.
- Physical DEV: SM-A505FN and SM-A405FN, Global and BD, eight support notifications
  covering foreground/background. Each had FCM acceptance, independent receipt/tap
  acknowledgement and correct Help Centre routing, with no implicit read on receipt.
- Additional real BD invitation: background receipt, notification tap to the pending
  invitation and subsequent cancellation verified. Global invitation, tournament-start
  and winner notifications were not physically exercised in this session.
- SDK Analytics event logs were observed. Independent GA4 DebugView/BigQuery ingestion
  and Google Ads attribution were not verified by these physical tests.
- Force-stop/uninstall, cold process, delayed delivery and all permission/consent
  changes while queued remain physical-test limitations; automated coverage is not
  presented as live delivery verification.
- ADD was correctly disabled for an existing friend; no ADD product fix was needed.
- Public notes retain all 20 Global locales and BD en-GB/bn-BD, with emoji bullets.
- Release preparation: both DEV Debug APKs built successfully with versionCode 77
  and names 17.39 / 17.39-BD. Locale sets match the preceding release; BD sections
  match their Global counterparts. Longest public section is 255 UTF-16 characters,
  below the 500-character limit. `git diff --check` passes.

## Release and backend dependency

Gradle advances 76 to 77; names are 17.39 and 17.39-BD. Code 77 is new in this
repository; Google Play availability must be checked before upload. Firebase
environment isolation and DEV/TEST INTERNAL_TESTING restrictions remain unchanged.

Push backend commit `94e131c5` was deployed and verified on DEV via existing
Cloud Build triggers, in order: **630 → 270 → 300 → 550 → 580**. All builds succeeded
using that remote revision and the DEV target. Callable unauthenticated access was
rejected; private storage, retention scheduler and deployed source were checked.

Before Android PROD publication, promote and deploy those backend dependencies
to TEST, verify, then PROD using the respective remote branches and environment
substitutions. Trigger 630 provides the acknowledgement/retention functions; the
other triggers package the shared tracking module into existing senders. Existing
clients/payloads remain compatible, but complete observations need both new sides.
No TEST/PROD deployment, branch promotion or Play publication is performed as part
of this release preparation. Earlier unrelated backend changes require their own
promotion/deployment review; this version bump does not deploy them.

### Three-minute invitation follow-up — 23 December 2026

- Change `5d0dcdec` and physical-test report `5a21f352` were promoted through TEST
  (`ec19de6a`) to PROD (`16aefd64`). Existing triggers **350 → 270** succeeded in
  both environments; deployed source files matched the respective remote commits.
  PROD `createInvite` version 11 and `sendInviteNotification` version 13 are ACTIVE.
- Backend rollout does not require waiting for a new Android release: verified
  published client code uses `expireAtMs` and `serverNowMs`. Existing PROD status
  and acceptance handlers were also checked to use the stored invitation deadline.
- Physical DEV Global and BD checks passed on SM-A505FN and SM-A405FN: real
  three-minute expiry, background notification routing, acceptance before expiry
  and completed test matches. Physical checks used friendly invitations;
  tournament deadlines and exact-boundary rejection have automated coverage.
  See `docs/INVITATION_VALIDITY_2026-12-23.md` for evidence and limitations.
- Public notes add a translated emoji bullet in all 20 Global locales and both BD
  locales. Version names and versionCode remain unchanged.
