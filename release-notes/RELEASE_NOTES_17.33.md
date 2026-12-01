# 17.33 / 17.33-BD — versionCode 69

## Shared Android fixes

- After a successful Firestore FCM-registration write, restore presence using current app visibility: Online in foreground, or offline with a fresh heartbeat for Last seen in background. Remove stale unavailable-presence markers.
- Reject delayed registration callbacks after logout, account/session change or FCM cleanup. Keep newer lifecycle writes authoritative; an older callback cannot disconnect a newer foreground/background transition.
- Resume background heartbeat work when registration recovers in background. Do not disconnect RTDB before the presence write is acknowledged.
- Scope tournament-notification Task listeners to their Activity. Check resumed lifecycle and attached window immediately before showing the dialog; handle BadTokenException without crashing.
- Mark the tournament-start message shown only after successful display, suppress duplicate dialogs and dismiss on Activity stop. Skipped/failed displays remain eligible for a later foreground check within the existing notification window.

## Global and Bangladesh

- Both fixes apply to both flavors. Tournament eligibility, Terms, regulations, scoring and payout rules are unchanged by this release increment.
- Global inherits the age-group and Play Age Signals work prepared in 17.32; its user-facing notes retain that information. See RELEASE_NOTES_17.32.md for its validation and unresolved live Age Signals coverage. This patch does not add age-verification or parental-approval coverage.
- Bangladesh keeps its existing age/eligibility behavior; no Global age gate is added to BD.
- The Help Centre tournament-reminder CLI/backend is already deployed separately on DEV, TEST and PROD. Its support notifications do not require this Android release.

## Validation

- Focused DEV Bangladesh suites: 22 tests passed, zero failures/errors, including 10 FCM-presence recovery tests and 6 tournament-dialog lifecycle tests.
- Physical SM-A505FN, anonymous DEV account Player33RQUY: simulated missing FCM registration, NotRegistered and zero heartbeat. Foreground re-registration restored Online without restarting the process or foreground lifecycle.
- Physical background recovery: registration completed after Home and a temporary network outage. FCM registration recovered, the error cleared and a fresh Last seen heartbeat was written while still backgrounded. Returning to Menu restored Online. Wi-Fi/mobile data were restored to their original enabled state.
- Logout/account-switch races are covered by automated tests; the physical test kept the anonymous account signed in. Physical Global retesting and production release-artifact generation were not performed in this version-preparation task.
- Version and Google Play locale-block length checks are performed for this metadata change; no additional behavior changes accompany the version bump.

## Distribution

- Build fresh `_prodGlobalRelease` and `_prodBangladeshRelease` artifacts for Google Play. Do not promote the DEV debug installation.
- No additional Cloud Function, rules or index deployment is needed for these two Android fixes.
- Production Google Play publication and TEST/PROD branch synchronization are separate operator steps; this task commits and pushes DEV only.
