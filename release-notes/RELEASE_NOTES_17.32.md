# 17.32 / 17.32-BD — versionCode 68

## Version and distribution

- Shared Gradle version: 17.32, code 68. Code 67 is already used by the Global internal test 17.32-age-test, connected to DEV.
- Build a fresh `_prodGlobalRelease` artifact for a production candidate. Never promote the DEV internal-test artifact to production.
- This prepares release metadata; it does not publish a release or certify legal compliance.

## Global

- Add a neutral age-group gate: under 13, 13–17, and 18+. Under-13 access is blocked and the declaration persists across restarts.
- Integrate Play Age Signals 0.0.6. Request applicable features and sharing access, and evaluate shared age ranges when available.
- Mandatory sharing/verification and pending or declined parental significant-change approval prevent entry; provide Play/Family Link guidance and retry. SDK errors and a 30-second timeout do not grant access.
- Disable advertisements and optional Firebase Analytics for unknown age and players aged 13–17; adults retain existing consent requirements.
- Disable Global automatic Facebook app events and advertiser-ID collection. Retain Facebook authentication.
- Keep raw Play age signals out of logs, analytics, persistent storage and other SDKs. Crash diagnostics remain separate; omit app-supplied Crashlytics account identity for unknown/teen users.
- Recheck at process start and after at least 15 minutes in background; guard restored activities and notification entry.
- New age UI is available in English and Polish, with English fallback elsewhere.
- Defer Global Measurement initialization until this process has approved adult access and analytics consent. Remove only Global's eager AnalyticsConnector registrar; Auth/Firestore/FCM/Crashlytics core initialization remains. Clear identity on withdrawal without forcing a new Measurement instance. Adult event metadata is attached when analytics becomes eligible.
- Integration trade-off: Global's automatic Firebase Analytics connector features (for example Analytics breadcrumbs in Crashlytics and Analytics-backed experiment integrations) are unavailable. Direct adult Analytics events and standalone crash diagnostics remain separate. Bangladesh retains its existing connector.

## Bangladesh

- No new age gate or change to tournament eligibility, Terms, regulations, gameplay or payouts.
- Shared version advances to 17.32-BD; age-protection changes are Global-only. A BD production release is not required solely for this feature.

## Validation and remaining release checks

- Earlier focused suites: Global 54 passed, 1 skipped; Bangladesh 47 passed, 8 skipped; no failures. Version-bump verification is recorded below after execution.
- Initial post-bump invocation accidentally selected the entire Global suite because CLI test filters were scoped only to the following Bangladesh task. That run was interrupted after unrelated account-UI and Robolectric SDK-configuration failures; it is not a passing full-suite result. A corrected focused run applies the same explicit filters to each flavor task.
- Corrected post-bump focused run on 27 November: BUILD SUCCESSFUL; Global 54 passed / 1 skipped, Bangladesh 47 passed / 8 skipped (101 passed, 9 skipped, zero failures/errors). Both flavor BuildConfig files regenerated for code 68. Release-note locale blocks are below Google's 500-character limit; git diff --check passed. No production AAB was built or published in this version-preparation task.
- SM-A505FN: real Play service reached the local-declaration path; tested teen/adult/unknown privacy behavior and under-13 restart block.
- 27 November: Global internal test code 67 published for the approved supervised test account and updated through Google Play on SM-A405FN, preserving app data. Real applicable-feature/access callbacks completed; local declaration was shown. Under-13 choice blocked entry, including after process restart.
- These devices did not establish live SHARED age ranges, mandatory verification or parental approval/revocation coverage. Do not report those as physically verified.
- Revoked-approval processing is not implemented in this client-only change. The documented interface is a Play Console CSV of revoked install IDs, not an assumed RTDN subscription; see docs/GLOBAL_AGE_PROTECTION.md. Review regional applicability, significant-change declarations, privacy policy and Play Console declarations before production publication.
- No Cloud Function, rules or index deployment is required for the implemented Android age-protection changes. The separate presence fix below does require a backend deployment. Revoked-approval handling, if required, remains additional work.
- Added DEV-only debug Age Signals device scenarios, with a separate real-only release factory and no test Activity in the release manifest. Physical SM-A505FN simulated age/sharing/parent-status/error paths passed; teen Menu/restart/practice and disabled measurement were observed. Original TEEN declaration and real Play API were restored. Additional focused tests: 19 passed, zero errors. See docs/AGE_SIGNALS_DEVICE_TESTS.md; simulated responses are not real supervised-account validation.
- Startup fix validation: 64 focused tests passed, 12 flavor skips, zero failures/errors. Global 37 passed/1 skipped; Bangladesh 27 passed/11 skipped. Updated the existing SM-A505FN debug installation with an actual prior adult UMP grant and true/G111 flags. Unresolved and teen cold-start processes had zero Measurement initialization/module-load markers; after adult selection the authorization marker preceded Measurement initialization and true/G111 flags. No fatal markers observed in inspected processes. Restored UMP refusal and original TEEN declaration. GA4 DEV Realtime at this check showed only an older session_start, not independent confirmation of upload from this new test.

## Separate backend presence fix

- Mark stale players without either push target as unavailable for invitations, preserving the last activity timestamp separately and recording `missing_push_target` instead of inventing an FCM error.
- Handle the initial null RTDB transaction cache by allowing a server compare/retry instead of aborting. Preserve newer heartbeats and deleted records; restore Last seen when a push target returns.
- Validation: 15 unit tests passed; a real Admin SDK integration test on the local RTDB emulator passed for cold cache, heartbeat refresh, restoration and server-side deletion.
- Deploy `expirePresence` using trigger 370 with matching source branch and `_ENVIRONMENT`. This does not change the account-deletion policy or require an Android update.

## Google Play declarations to review

- Global Target audience and content must match the intended audience: 13–15, 16–17, 18+, without under-13 targeting. Age groups are not the same as an IARC content rating.
- Keep Contains ads declared while ads remain available to eligible adults.
- Review Data safety and privacy disclosures against actual SDK collection, including diagnostics and adult analytics. Do not mark all data collection absent solely because teens have optional Analytics disabled.
- Review Play Console Age signals settings and whether this release constitutes a significant change requiring parental approval in applicable regions. There is no universal checkbox certifying compliance.
- Do not copy Global audience declarations into the Bangladesh cash-prize app automatically.

Official references checked 27 November 2026:

- https://support.google.com/googleplay/android-developer/answer/9867159
- https://developer.android.com/google/play/age-signals/overview#data-safety
- https://developer.android.com/google/play/age-signals/notify-significant-changes

Google states that the Age Signals client library itself collects no data. Assess
the application's own handling and other SDKs separately when completing Data safety.
Declaring a significant change is separate from publishing an app release and can
trigger parental approval requests in applicable regions; do not submit it blindly
as a compliance checkbox.
