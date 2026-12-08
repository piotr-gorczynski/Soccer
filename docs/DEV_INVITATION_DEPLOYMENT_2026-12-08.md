# DEV deployment report — invitation reliability, 8 December 2026

Requested source:91055678737552a7997a971397e4057b5701bfd3 (remote dev verified). Target:soccer-dev-1744877837 only. Cloud Build control project:org-service-account-001. No TEST/PROD deployment or publication. Gradle unchanged17.34/code70.

## Deployment ledger

| Order | Trigger | Build | Result |
|---|---|---|---|
|1|340-deploy-firestore-indexes|448995e3-74ad-4f2b-8a20-2eadeb2bfd66|SUCCESS; all required composite indexes READY, including new from/status/expireAt DESC|
|2|240-deploy-accept-invite|18e01252-5a46-43db-9f41-d47c78388d17|SUCCESS; acceptInvite ACTIVE version22; deployed index.js and lifecycle.js equal commit91055678|
|3|350-deploy-create-invite|780f6440-dcf6-4bd6-8e73-fa0cf1b33422|SUCCESS; createInvite ACTIVE version24; deployed source equals91055678|
|4|360-deploy-cancel-invite|348cfdc7-a3df-4c8d-9e4c-035b1f66a1b8|SUCCESS; cancelInvite ACTIVE version4; deployed source equals91055678|
|5|390-deploy-expire-invite|734463a6-8a03-444c-820c-ac04dd448012|SUCCESS; expireInvite ACTIVE version3 and getInvitationStatus ACTIVE version1; both sources match91055678|
|6|400-deploy-expire-stale-invites|a8bbc2f7-a454-485d-ad8d-c32e0d798a11|SUCCESS; expireStaleInvites ACTIVE version3; source equals91055678|
|7|270-deploy-send-invite-notification|818c988b-7ea1-4cd3-bdac-04f8dfc9d69b|SUCCESS; sendInviteNotification ACTIVE version16; source equals91055678|
|8|250-deploy-clock-timeout|2d81897e-4a98-4c8a-b3b5-2e3ddf4c9a27|SUCCESS; clockTimeoutMatches and clockTimeoutTournamentMatches ACTIVE version4; both sources equal91055678|

Each deployment uses:

```powershell
gcloud builds triggers run <trigger-name> --branch=dev --substitutions=_ENVIRONMENT=dev --project=org-service-account-001 --format=json
```

All trigger sourceToBuild and gitFileSource use refs/heads/dev in the Soccer GitHub repository. Each build's resolved revision/COMMIT_SHA must equal91055678 and _ENVIRONMENT=dev. Remote branch is rechecked before each invocation. Existing YAMLs clone dev; deployed function source files are downloaded through the supported authenticated Cloud Functions source API and compared to git show91055678 in memory. This independently verifies the code actually deployed, including canonical lifecycle.js packaging. No source ZIPs, download URLs or credentials are retained. Direct managed-upload bucket read returned403; no IAM grant was added to bypass it.

Index state checked using the DEV Firestore Admin API. All14 required composite index definitions are READY, including new outgoing recovery index. No production indexes or security rules changed.

## Prepared applications

Both DEV debug assemble tasks succeeded. Embedded resource project_id independently checked with aapt:soccer-dev-1744877837 in both APKs.

| Variant | Package | Version | APK |
|---|---|---|---|
|_devGlobalDebug|piotr_gorczynski.soccer2|17.34 /70|mobile/app/build/outputs/apk/_devGlobal/debug/app-_dev-global-debug.apk|
|_devBangladeshDebug|piotr_gorczynski.soccer2.bd|17.34-BD /70|mobile/app/build/outputs/apk/_devBangladesh/debug/app-_dev-bangladesh-debug.apk|

Global APK SHA256:D43A9D5BA5C452D493C87CEE4D5A9EEEE45909E8B80E2D673755140C6DA44F58

Bangladesh APK SHA256:04BD104B4260FA58AD47C506DC15C89049F3523EB354886CC0C541488308220D

No device installation or physical test performed in this deployment task. Same package names as PROD:use deliberate DEV installation and dedicated accounts; do not uninstall a real anonymous production account to solve a signature mismatch.

## Backend smoke tests

PASS:12 live authenticated smoke check groups on temporary DEV-only accounts and fixtures:

1. Unauthenticated getInvitationStatus rejected with HTTP401/UNAUTHENTICATED/authentication_required.
2. Three concurrent createInvite requests return one invitation.
3. Real outgoing recovery query with expireAt DESC succeeds against the new index.
4. Valid party reads status; authenticated stranger is rejected; sender cannot accept; premature expiry rejected.
5. Simultaneous/duplicate acceptance creates one initial move and preserves clocks/turn.
6. Active/completed fixtures reject new invitations.
7. Pending invitations cannot reset fixtures that became active/completed meanwhile.
8. Expired acceptance rejected; fixture remains scheduled.
9. Repeated cancellation is idempotent.
10. Live acceptance/cancellation race produces a coherent result (acceptance won this run).
11. Legacy playing is protected as active.
12. Friendly acceptance retains null legacy matchPath and records acceptedMatchPath.

All requests used real deployed callable endpoints and Firebase ID tokens minted for three synthetic DEV accounts. Profiles had no FCM targets; no existing users or production documents were used. Tests do not establish device delivery or real match gameplay.

Cleanup was independently checked. Initial Auth deletion generated three expected accountDeleted tombstones and RTDB offline markers through existing onAccountDeleted. All three handlers finished successfully; only these synthetic tombstones/markers were then removed. Final independent check found zero synthetic Auth users, profiles, invitations, tournament or friendly match records.

Controlled Cloud Logging observations for the synthetic tournament:

| Stage/outcome/reason | Observations |
|---|---:|
|created/success/none|6|
|created/failure/match_already_active|2|
|created/failure/match_already_completed|1|
|accepted/success/none|2|
|cancelled/success/none|3|
|expired/success/none|1|
|fcm_submitted/skipped/push_unavailable|4|
|fcm_submitted/skipped/invitation_expired|1|
|match_started/success/none|2|
|match_completed/success/none|5|

These are synthetic test observations, not played-match or business conversion totals. Some completed transitions were deliberately seeded for guards; friendly events have no tournament_id and are outside this filtered count. FCM skip paths are confirmed; successful FCM submission/device receipt/TTL delivery require a usable real DEV registration and physical testing. Scheduled expireStaleInvites executions after deployment finished with status ok (no expired candidates in the sampled run).

getInvitationStatus is ACTIVE on DEV, callable-tagged, with allUsers cloudfunctions.invoker transport IAM matching existing callable architecture. Firebase handler still requires authentication and sender/recipient membership; both positive and negative checks passed. No broader IAM changes were made.


## Two-device procedure

[Exact two-device test procedure](DEV_INVITATION_TWO_DEVICE_TEST.md). Run first Global, then Bangladesh with separate DEV account pairs. Covers online/background/closed/offline, delayed notifications, notification identity, Back/Home/recreation, timeout/retry, Auth/Terms, acceptance/completion and consent/age gating.

## Local changes

Existing tools/copy-prod-to-test, tools/copy-test-to-dev and tools/firebase-copy modifications are preserved, not deployed or executed. Deployment helpers and temporary API results are under ignored mobile/build; credentials/tokens are never printed. This report and manual procedure are new documentation, not committed/pushed by this deployment task.


## Final status and remaining verification

All eight triggers ran in requested order via CLI, with branch=dev and _ENVIRONMENT=dev, and returned SUCCESS. Final remote dev still equals91055678737552a7997a971397e4057b5701bfd3. Function source-content comparison passed for all nine deployed functions (not just trigger metadata). Both DEV APKs built successfully and target the DEV Firebase project. No version changes, TEST/PROD deployment or Android publication.

No backend deployment blocker remains. Physical two-device tests are pending, including live notifications/receipt/TTL, Auth/Terms return, UI lifecycle and real played match completion. Use dedicated DEV accounts and an isolated running fixture after signing into both devices; the CLI smoke fixtures were removed. The existing build step uses Node18 to install Node22-targeted functions and emits engine/dependency deprecation warnings; all deployments succeeded without changing those committed dependencies.

The first exact-source check stopped because the managed upload bucket rejects direct object reads (HTTP403). Supported Cloud Functions generateDownloadUrl resolved this with existing permissions; no function was redeployed or extra grant added for that check. The initial trigger run attempt with unsupported --async was rejected before creating a build; all actual invocations used the CLI command above.
