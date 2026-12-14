# Global age protection — implementation in progress

## Local Android Studio testing — 14 December 2026

DEV Global **Debug** now defaults to Google's official FakeAgeSignalsManager with
optional sharing/NOT_SHARED. This avoids APP_NOT_OWNED for a sideloaded local build.
It is a simulation, not live Play verification. Local age declaration, under13
blocking, teen ad/Analytics restrictions and actual UMP decisions remain unchanged;
no adult declaration is selected or written automatically. Existing declarations
are preserved. Controlled debug logs identify the simulation.

No manual commenting/uncommenting before release is required. TEST/PROD Debug
remain real, and every Release variant uses the separate src/release factory that
always creates the real Play client. The test Activity exists only in debug sources.
Explicit SDK scenarios remain available in DEV Debug. To request the real service:
`adb -s <device> shell am start -n piotr_gorczynski.soccer2/.AgeSignalsTestActivity --es scenario real`.
This override persists; that real API test still needs a legitimate Play install.
For simulated optional-sharing checks, the existing `scenario optional` entry is
available; its deliberate scenario reset requires choosing the actual age again.

### Release checklist

- Build the intended `_prodGlobalRelease` with `-Penv=prod`; verify Firebase PROD.
- Verify Release PlayAgeClientFactory uses the real API and the merged release
  manifest has no AgeSignalsTestActivity. Debug preferences must have no effect.
- Verify DEV/TEST audience restriction and absence of that restriction from PROD.
- Never treat DEV Debug simulation as evidence of live age/parental verification.
  Use the regular Play testing track for actual SDK integration checks when needed,
  rather than for every unrelated Android Studio UI change.
- Do not remove production age checks or change a user's age/consent to test a feature.

Verification:13 targeted DEV tests passed (default/explicit SDK selection, unchanged
declarations, underage/teen/mandatory behavior). DEV APK built and installed with
`install -r` on SM-A505FN after matching debug certificate/Firebase DEV checks.
No app data cleared. Log confirms optional debug simulation; physical UI now shows
the unselected local age choices instead of APP_NOT_OWNED. Owner must choose their
age; no selection was made by automation.

PROD Global Release Java compilation passed. Compiled factory contains the real
client and no FakeAgeSignalsManager/debug-preferences branch; merged PROD manifest
does not contain AgeSignalsTestActivity. A dedicated Release unit-test task is not
available in this project, so this is compiled/source/manifest isolation evidence,
not a live production SDK call. Generated shared Firebase config restored to DEV.
No version bump, Play upload, backend deployment or production configuration change.

## Current release preparation — 27 November 2026

Repository version is now 17.32/code 68. Global internal test 17.32-age-test/code 67
was published with the DEV backend and installed through Google Play on the supervised
SM-A405FN. Real feature/access callbacks completed and the local declaration was
shown. The user selected under 13; entry remained blocked after process restart.
No app data was cleared. SHARED age bounds, mandatory verification and parental
approval/revocation remain unverified on physical devices. Earlier dated sections
below describe historical preparation, not the current publication state.

See release-notes/RELEASE_NOTES_17.32.md for scope, distribution and remaining checks.

## Play Console and test-tool review — 27 November 2026

- Global Age signals page is accessible. Custom ranges are unset; Console reports
  target/content-rating minimum thresholds 13, 16, 18 and default ranges
  0–12 / 13–15 / 16–17 / 18+. Existing evaluation supports those defaults.
- Significant changes tab displayed no existing entries, with a Submit button.
  No change was submitted: this affects real parental requests, not a test override.
- Revoked app approvals tab offers a download for the last three months. No
  participant/child approval was revoked and no download was requested.
- Correction to earlier RTDN wording: the current official revoked-approval guide
  documents a Console CSV of revoked installID values retained for 90 days, with
  optional prior backend storage for this permitted purpose. It does not document
  an RTDN subscription for Age Signals revocations. Do not assume that interface;
  design any required backend/manual handling against the currently supported CSV.
- Account Licence testing lists no selected tester email groups, including the
  approved internal-track group. Internal testing access is distinct from licence
  tester status. No licence testers or response settings were changed.
- Official live developer documentation banner states v0.0.6 responses will roll
  out to all users by 11 December 2026. Regional protections documentation describes
  optional global sharing and mandatory Brazil/California sharing from January 2027.
  This rollout is a possible explanation for local-declaration results, not proof
  of the exact child's eligibility or returned raw response.
- Official testing guide documents FakeAgeSignalsManager for controlled responses.
  Licence testers permit live API testing with sideloaded/debug-signed apps; they
  do not provide an age, mandatory-region or parental-status override. No such
  override control was found on the inspected Age signals/License testing pages.
- Next reproducible device coverage can use a separate debug-only test harness
  with controlled SDK responses on the adult test device, clearly labelled as
  simulated. Do not reset/bypass the child's genuine under-13 declaration or
  ship a fake response manager in a production candidate. Real SHARED/verification/
  parental-flow evidence still needs Google availability and appropriate accounts.

References:
https://developer.android.com/google/play/age-signals/test-age-signals-api
https://developer.android.com/distribute/age-appropriate-experiences/regional-protections

Product decision: Global is 13+. Worldwide, players aged 13–17 and players with
unknown age receive no advertisements or optional Firebase Analytics collection.
Adults still require the existing consent checks. Bangladesh behavior stays separate.

## Implemented foundation

- Neutral, unselected local age-band declaration before the launcher opens Menu.
- Under 13 cannot proceed through that gate; their choice persists locally.
- Central deny-by-default policy gates ad requests, consent UI and analytics consent.
- Global provider-time defaults disable Analytics collection, Facebook automatic
  app events and advertiser ID collection. Facebook authentication stays available.
- No age band, birthday or Play age data is added to analytics events.
- Crash diagnostics remain separate; unknown/teen accounts have no app-supplied
  Crashlytics account ID.

## Not release-ready / remaining work

The local declaration is **not age verification or parental authorization**.
The Play client integration below is implemented, but needs real Play-distributed
device validation before release. It is not a blanket assertion of legal compliance.

- Validate real mandatory-sharing and supervised-account responses using a Play
  internal testing release; a sideloaded APK/fake SDK response cannot prove these.
- Configure/validate any required significant-change declarations in Play Console.
- Revoked app approval notifications are a separate server-side integration;
  no RTDN subscriber/installId registry is introduced by this client change.
- Review every cold-start/deep-link/task-restoration path and protect account
  creation before relying on the gate as a complete access boundary.
- Review residual diagnostics, third-party automatic initialization and remote
  configuration targeting for minors; test upgrades with existing consent.
- Localize age UI, review Terms/privacy disclosures and applicable regional
  parental authorization requirements before release.
- Physical-device tests for teen/adult/unknown, offline, restart and Play-managed
  verification; confirm absence of ad requests and optional analytics network traffic.

Do not describe this first stage as full legal compliance or publish it as such.

## Play Age Signals client — 2026-11-25

- Official `com.google.android.play:age-signals:0.0.6` client, invoked only in Global.
- Checks applicable features, requests access, then queries shared signals.
  Optional NOT_SHARED falls back to the local declaration. Mandatory NOT_SHARED
  and VERIFICATION_REQUIRED stop entry and offer Google Play plus Retry.
- SHARED without usable bounds, invalid/future values, SDK failures and a 30-second
  timeout do not grant access. There is no error-to-adult or unknown-region fallback.
  This deliberately blocks entry when Play availability/app ownership prevents a
  successful check; verify supported distribution/device behavior before release.
- Under 13 is blocked. Custom bands spanning 13 do not establish minimum-age
  eligibility. A band potentially including minors cannot reuse an inconsistent
  local adult declaration; the user must make an eligible local declaration.
- PENDING/DECLINED significant changes stop entry with parent-review guidance;
  local buttons never grant parental authorization. APPROVED/null are interpreted
  as documented by the SDK, not as independently collected parental consent.
- ViewModel retains pending/result state across rotation, avoids duplicate prompts,
  and ignores late callbacks after timeout/retry. Retry after returning from Play.
- Only a process-local access decision is retained. No Play age bounds, range
  source, approval date or installId is persisted, logged or exported to other SDKs.
- Rechecks each process start and after at least 15 minutes in the background.
  While unresolved, optional collection stays disabled, including for a stored adult.
- Base activity guard covers restored screens; Menu and notification entry use their
  own early-return guards. No Bangladesh access checks or legal screens are changed.
- English and Polish UI; other locales use the English fallback for new strings.

Validation: both dev debug APKs assembled successfully. Focused automated suites
passed 54 tests in Global and 47 in Bangladesh (101 passed; 9 flavor-specific skips;
zero failures). Covers mandatory/optional sharing, verification, SDK errors,
unknown/custom age ranges, parental change status, duplicate/late requests,
timeout, rotation, privacy consent, cached ads, notification routing and tournament
login context. Play-backed device verification is still outstanding.

## Live Play service and backend validation — 2026-11-25

Updated the connected SM-A505FN to the current `_devGlobalDebug` APK, preserving
app data. This was the real SDK factory, not FakeAgeSignalsManager.

- Play Store 54.4.11 connected to its real
  `com.google.android.finsky.ageverification.service.AgeSignalsService`.
  Native callbacks completed applicable-feature and access requests; the app
  reached the local declaration path. This does **not** verify a SHARED age-range
  response, mandatory verification or supervised-parent approval on this account.
- With the test declaration removed: no selection, Continue disabled, Analytics
  measurement false even after a previously granted adult consent.
- 13–17: Menu and practice game open; no interstitial display marker; Firebase
  logs say events are not sent because measurement is disabled. Measurement and
  consent storage settings remain false/denied after previously granted consent.
- Under 13: blocked with only Close, including a force-stop/relaunch.
- Adult positive control: UMP Consent enabled measurement; GA4 DEV Realtime then
  returned first_open, session_start and screen_view for Global stream 12095852657.
  Before that positive control, DEV Realtime returned no events. This is functional
  evidence, not a complete network-traffic audit or per-user GA4 attribution proof.
- Correct Firebase backend is soccer-dev-1744877837, GA4 property 503027670.
  Authenticated service-check returns HTTP 200 / active in both DEV and PROD.
  PROD has a distinct property/stream; its events are not evidence of this DEV test.
- DEV property has no BigQuery links (Admin API returned an empty list) and no
  Analytics dataset in its GCP project. PROD export exists, latest observed daily
  table events_20261123. BigQuery cannot validate this live DEV session.
- Global internal testing in Play Console still contains version 2 (2.0), released
  2024-06-06; production is 66 (17.31). Neither contains these local changes.
  No unrelated old release was installed and no new release was published.
- Google documents that license testers can use sideloaded debug builds with the
  live API; see [live SDK testing](https://developer.android.com/google/play/age-signals/test-age-signals-api#testing-with-license-testers).
  The actual license-testing account configuration was not changed or independently verified.
- No fatal-exception marker was observed in the tested app processes. Restored
  UMP Do not consent, disabled the temporary GA4 debug property, and left the phone
  in Menu with the 13–17 declaration. Only test-created age preference was reset.

Still required before asserting full end-to-end coverage: real SHARED responses,
mandatory verification and supervised approval/revocation with appropriate test
accounts/regions; backend revoked-approval notifications remain a separate task.

## Supervised Samsung preparation — 2026-11-27

- SM-A405FN (Android 9/API 28) authorized over USB. Play Store 54.4.11 has the
  AgeSignalsService installed. No child age response has been tested on it yet.
- Existing Global 17.31/code 66 is a Play-installed release first installed in
  September 2024. Its signing certificate differs from both local debug and
  upload-key release APKs. It was not uninstalled or overwritten; app data was
  not read/reset. A Play-distributed update is needed to preserve that installation.
- Prepared signed Global DEV AAB 17.32-age-test/code 67 using a temporary Gradle
  init script in mobile/build; repository version remains 17.31/code 66.
  Internal-testing purpose only, backend soccer-dev-1744877837. This test build
  disables R8 minification/resource shrinking; the initial optimized build was
  cancelled after prolonged compilation. Functional source is unchanged.
- Artifact: mobile/app/build/outputs/bundle/_devGlobalRelease/app-_dev-global-release.aab
  (22,489,671 bytes), SHA-256
  8338228AEBBA9022142D3E6364830681BE600AA63D35468F797BAB843D22E061.
  Build/lint succeeded and JAR signature verification returned exit 0 / jar verified.
- Nothing uploaded/published. Play Console browser control timed out during this
  session. Publication in Global's internal testing track, test-account access,
  and the Play update on the supervised device are the next steps requiring approval.
- If code 67 is published to Global internal testing, a different Global artifact
  must use a fresh versionCode afterwards (for example 68); do not promote this
  dev-backend artifact to production.

Sources: [integration](https://developer.android.com/google/play/age-signals/use-age-signals-api),
[request flow](https://developer.android.com/google/play/age-signals/request-age-signals),
[response meanings](https://developer.android.com/google/play/age-signals/understand-age-signals-responses),
[permitted uses](https://developer.android.com/google/play/age-signals/overview#terms-service).

## Physical-device validation — 2026-11-24

Installed `_devGlobalDebug`, version 17.31/code 66, on Samsung SM-A505FN.

- Unknown: all age options unselected; Continue disabled.
- 13–17: opens Menu without UMP advertising consent UI; practice game opens.
  After process restart, the declaration persists and Menu opens directly.
  Advertising-consent setting is disabled.
- Device Measurement preferences show collection disabled; Firebase logs explicitly
  say events are not sent because measurement is disabled. Ad loading is gated,
  and no interstitial display or fatal exception marker was observed in the tested processes.
- Under 13: displays only the unavailable message and Close; the same block
  remains after force-stop/relaunch.
- 18+: existing UMP form appears; selecting Do not consent returns to Menu with
  Analytics collection still disabled. Positive advertising consent was not granted.
- Only the test-created local age declaration was reset between scenarios; no
  account was created and no production backend was modified. Device left in
  Menu with the 13–17 declaration.

These are first-stage functional checks, not a network traffic audit or a test of
Play-managed age assurance. Automated checks: 63 passed across Global/BD,
5 Global-only checks skipped in BD.
