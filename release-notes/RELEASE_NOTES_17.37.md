> Current status: Global DEV code 74 published to Internal testing only. Production candidate is code 75 for both markets; no production publication. Historical preparation checkpoints below retain their original code numbers.

# 17.37 / 17.37-BD — production versionCode 75

## Scope since production 17.36 / 17.36-BD (72)

- Bangladesh now uses the same deferred Analytics initialization boundary as Global.
  Firebase Auth, Firestore, FCM and Crashlytics initialization remains independent.
- Current-process UMP resolution is required before Analytics starts. Stored user
  choices survive restarts; network failure does not enable collection or block play.
- Four consent purposes are handled separately. NOT_REQUIRED is not blanket
  permission for advertiser data or personalization. Age protections remain intact.
- Build metadata and applicable consent precede collection. No reserved event replay,
  conversion reconstruction, provider/Terms/regulation/backend changes.
- DEV and TEST manifests restrict new artifacts to Play INTERNAL_TESTING; PROD does
  not contain this restriction. Historical code 73 remains DEV ONLY, NEVER PROMOTE.

## Version and distribution evidence

Play Console read 13 December 2026: both production tracks are full rollout code 72,
17.36 and 17.36-BD (11 December). Global latest bundle is Internal code 73;
Bangladesh latest bundle is 72. No 74 appeared in either latest-bundle catalog.
Repository next release is 17.37 / 17.37-BD, code 74. Recheck before any upload.
No upload, publication, TEST/PROD promotion or backend deployment is authorized here.

## Release notes

Global preserves all 18 established locale sections; Bangladesh en-GB and bn-BD.
Each bullet begins with an emoji; every locale is below the Play 500-character limit.
Only applicable Android changes since 17.36 are described; operational tournament
configuration changes are excluded from player-facing notes.

## Readiness

See docs/ANALYTICS_ATTRIBUTION_VERIFICATION_2026-12-11.md for physical, automated
and missing coverage. Preparation is not approval for production publication.
Production Google Ads attribution requires genuine traffic after release.


## Final preparation results — 17.37 (74)

- Expanded targeted regression: Global 140 cases, 137 passed, 3 skipped;
  Bangladesh 140 cases, 122 passed, 18 skipped; zero failures/errors. Skips are
  flavour-specific assumptions. Existing PlayAgeDebugFactoryTest additionally
  executes the official SDK FakeAgeSignalsManager for ages, sharing, parental
  approval and errors. Those tests are simulated, never live age verification.
- Both _devGlobalDebug and _devBangladeshDebug APK builds succeeded with code 74,
  versionName 17.37 / 17.37-BD. They were not installed over the Play-signed Global
  application; the existing account/data remain preserved on SM-A505FN.
- Six merged release manifests passed tools/analytics/verify-release-audience.py:
  both DEV/TEST markets restricted; both PROD markets unrestricted. This check is
  repeatable after the documented process*MainManifest tasks.
- PROD Google Services resources were regenerated separately with -Penv=prod;
  both release configurations point to soccer-prod-1754048346. DEV debug resources
  for both markets point to soccer-dev-1744877837. Never build mixed-environment
  artifact tasks with one -Penv; the existing configuration copies a shared JSON.
- No backend implementation changes, deployment, campaign edits or publication.
- Prepared code 74 is a release candidate with explicitly open manual/distribution
  checks, not a claim that the entire requested physical test matrix passed.


## Internal upgrade checkpoint

Global DEV AAB 74 prepared and verified locally, awaiting owner upload approval.
See docs/RELEASE_17.37_FINAL_VERIFICATION.md for artifact hash and the individual
21-skip audit. Each skipped test passed in the applicable other market.
Uploading DEV 74 will require production code 75 for both markets, subject to
availability; versionName remains 17.37 / 17.37-BD. No upload has occurred yet.


## Approved Internal testing release — 13 December 2026, 15:08 Warsaw

Owner explicitly approved upload and distribution of AAB 74 only through Global
Internal testing. Uploaded the previously hash-verified artifact (CDA882B3...491DC13)
and published release 4, name `74 DEV ONLY - INTERNAL - Upgrade consent test`,
track 4701642469766990532, Global app 4973134557844914625. Play confirmed
Available to internal testers, one version code. Previous code 73 was excluded
from the new release. No tester list, production track or backend was changed.
Only validation warning: missing native symbols; Java ReTrace mapping attached.

Code 74 is now consumed by DEV. Fresh catalogs showed Global highest 74 and BD
highest 72; no 75 listed. Both normal production configurations now use code 75,
retaining 17.37 / 17.37-BD. Recheck availability immediately before future upload.
The Internal AAB 74 remains unchanged and is never a production artifact.

Before update on SM-A505FN: installed Play code 73, package Android UID unchanged
from original installation, firstInstallTime 13 December 10:12:47, nickname
Player4S4D5S; Midnight Madness Cup showed 3/10, Join disabled/Leave enabled.
Settings baseline: English; friend-invitation block off; privacy consent switch
off; animations, possible moves and game tips on. No setting or user decision
was changed to prepare the update. Exact Firebase account UID was not exported.

Opened the real Store's Internal-testing app sheet and pressed Update, never
Uninstall. Store displayed Pending/Play Protect. ADB then stopped responding and
a targeted reconnect left SM-A505FN absent from inventory. Owner was asked to
reconnect/unlock only that device. This is NOT a passed upgrade test: installed
version, retained authentication/settings/consent/age/FCM and early-startup
Analytics must still be inspected after connectivity is restored. SM-A405FN
was not used. No data clear, uninstall, device reboot or age bypass was performed.
Temporary Global DEV Analytics diagnostics remain enabled pending this test;
restore debug app .none. and FA empty after completion (FA-SVC was VERBOSE already).

Release blockers remain upgrade verification (including persisted-enabled case),
external-provider logins and genuine regional/parental evidence. Global DEV
registration functionality passed earlier after owner acceptance. Actual Google
Ads attribution remains a distinct post-release task on genuine production traffic.


Global Play 73 → 74 physical update passed with retained anonymous session,
settings, denied consent, adult age flow, FCM registration and tournament membership.
Persisted-enabled upgrade and provider/regional/parental coverage remain open; see
docs/RELEASE_17.37_FINAL_VERIFICATION.md. No production readiness declaration.


Global Internal code74 normal Facebook and Google sign-in passed physically on
SM-A505FN, including subsequent FCM registration/presence restoration. Email and
remaining regional/parental/upgrade-enabled-state gaps remain explicitly open.


Global email/password authentication and Terms/nickname onboarding physically
completed on code74 with DEV Auth/Firestore/FCM confirmation. Nickname required
one retry; the first-attempt reason is unresolved. See final verification report.


Global repeat email login also passed: existing Terms/nickname reused, Menu
opened directly, FCM registration saved without error. See final verification log.
