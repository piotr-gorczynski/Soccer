# 17.37 final verification — 13 December 2026

## Latest checkpoint — 13 December, after Bangladesh provider and enabled-state upgrade tests

**GO recommendation for 17.37 / 17.37-BD, production code 75, with the residual
coverage limitations below.** This supersedes earlier dated GO-to-TEST-only
checkpoints: the BD installation authorization and physical enabled-state migration
blockers have now been resolved. It is a technical recommendation, not permission
to promote branches, publish, deploy services or change campaigns. Recheck Play
versionCode availability immediately before an authorized upload.

- SM-A505FN only. Owner explicitly authorized deleting local BD test application
  data/replacing PROD BD with DEV, and subsequently deleting Global DEV/local data
  to resolve the existing installed-variant guard. No server-side PROD account or
  Firebase data was deleted. Global device tests below remain historical results;
  Global is no longer installed on this phone.
- BD DEV normal Facebook login: Piotr Górczyński FB, `facebook.com`; owner pressed
  Continue. FCM completed 21:04:56.965 Warsaw, FID saved 21:04:57.341, presence
  restored 21:04:57.862. Google: Piotr Górczyński, `google.com`; FCM completed
  21:09:17.255, saved 21:09:17.699, presence restored 21:09:17.857.
- BD normal Email: PlayerAK7VSF. Read-only Firebase DEV Auth/profile inspection
  confirmed verified email, enabled password-provider account, method=email,
  accepted BD Terms and usable FCM registration without a recorded registration
  error. BD Terms appeared and were accepted by the owner; existing nickname
  was reused. No password was collected by automation.
- Owner's genuine BD UMP grant was retained: `UMP_consentModeValues=1114`,
  language=en, personalised_ads=true, both persisted Measurement enable flags=true.
  No consent preference or age declaration was fabricated or edited.
- Physical migration fixture: historical source b45504e0 rebuilt as local DEV
  debug 17.36-BD / 72; verified Firebase DEV and matching debug certificate with
  local DEV 17.37-BD / 74. Fixture data originated on74, was retained through a
  supported debuggable downgrade (`install -r -d`) to72, then upgraded with
  `install -r` to74. This is a real older-runtime migration with enabled Analytics,
  not a Play-signed production-to-production update or a historical-user cohort.
  Version72 displayed PlayerAK7VSF and retained both Measurement flags=true.
- Upgrade to74 retained PlayerAK7VSF, language, personalization preference,
  UMP1114 and both enable flags. Menu returned without Terms/nickname onboarding.
  Sanitized new-process ordering: UMP update21:16:55.025 → authorization55.026 →
  app consent applied55.032 → Measurement enabled55.498 / initialized55.505.
  SDK storage consent subsequently showed ad_storage/analytics_storage granted;
  SDK DMA showed ad_user_data granted. No Measurement initialization was observed
  before the current UMP callback. UMP1114 explicitly grants the three ad purposes;
  its analytics digit4 means not configured, so Analytics uses the existing
  accepted TCF-purpose fallback (not digit4 as permission). Effective SDK
  analytics_storage was granted. This is not new independent DebugView verification of every
  purpose or a proof of absence of all network traffic.
- Additional enabled-state offline cold start: network-unavailable diagnostic,
  no Analytics authorization, collection=true application marker or Measurement
  initialization observed. UIAutomator returned unreliable/null-root data, so
  offline menu usability was NOT verified in this additional test. Previously
  documented offline gameplay tests remain separate evidence.
- After restoring Wi-Fi/mobile data and restarting, UMP updated21:19:10.640,
  authorization followed at10.640, collection=true at10.645; FCM completed
  21:19:12.661 and registration saved21:19:12.923. Final menu again displayed
  PlayerAK7VSF. Wi-Fi=1, mobile_data=1, airplane_mode=0 restored; temporary FA
  verbose property restored to empty, existing FA-SVC=VERBOSE/debug=.none. retained.

### Remaining limitations, not observed release regressions

- Global physical upgrade with previously enabled Analytics AND the Global age
  gate together was not run. BD verifies the shared consent migration; earlier
  genuine Global Play73→74 verifies preserved denied consent/auth/settings/age
  flow/FCM, and automated Global tests cover persisted-enabled age gating. These
  evidence levels must not be conflated.
- Genuine regional NOT_REQUIRED and live parental/mandatory-sharing cases remain
  unverified. Official fake-manager/regional simulations and real adult callbacks
  are documented separately. Do not weaken production gates to fill this gap.
- No fresh BD end-to-end tournament join was performed in this provider/upgrade
  session; earlier Global live join passed. Tournament rules/backend are unchanged.
- Earlier nickname retry remains an unconfirmed transient diagnostic limitation.
- Google Ads install/acquisition attribution still requires genuine post-release
  traffic and processed GA4/BQ/Ads data. DEV/sideload migration cannot prove it.

No failing release regression or new backend dependency was identified. Normal
Gradle stays75; both production flavours retain17.37 /17.37-BD. No further DEV
Play upload, backend deployment, branch promotion, publication or campaign edits.
Only verification documentation changed in this final checkpoint; prior automated
results and six-manifest environment/audience checks remain applicable.

## All 21 skipped cases reviewed

Source: actual XML reports for the expanded targeted DEV regression run, plus
JUnit assumptions in each test. No @Ignore, unsupported SDK or failed dependency
caused these 21 skips. Every skipped case passed in its applicable other market.
These are not 21 missing functional cases. They do not replace physical upgrade,
regional UMP, parental or provider integration coverage.

| Skipped variant | Test | Reason | Applicable variant result |
| --- | --- | --- | --- |
| Global | `AnalyticsRuntimeTest.bangladeshWaitsForCurrentConsentEvenWithSavedAcceptance` | BD-only behaviour; assumeFalse(GlobalAgePolicy.applies()) / bd() guard | Bangladesh: **passed** |
| Global | `FirstWinTournamentPromptTest.firstWinPrecedesPromptAndKeepsSeparateAnalytics` | BD-only behaviour; assumeFalse(GlobalAgePolicy.applies()) / bd() guard | Bangladesh: **passed** |
| Global | `RegulationGuidanceUiTest.recreationRestoresCounterScrollAndCheckedStateWithoutPreselectingFreshConsent` | BD-only behaviour; assumeFalse(GlobalAgePolicy.applies()) / bd() guard | Bangladesh: **passed** |
| Bangladesh | `AgeAccessEntryTest.notificationWithStoredAdultCannotOpenConversationBeforeCheck` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `AgeAccessEntryTest.restoredActivityWithStoredAdultCannotBypassUnresolvedPlayCheck` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `AnalyticsConsentLifecycleTest.protectedGlobalBandsNeverInitializeDespiteSavedAllConsent` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `AnalyticsRuntimeTest.noInitializationForColdStartUnknownOrTeenEvenWithPriorConsent` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `AnalyticsRuntimeTest.adultStartsOnlyAfterPlayAndConsentThenCanBeDisabledWithoutReinitialization` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `GlobalAgeActivityTest.blockedDeclarationDoesNotOfferAnotherAgeChoiceAfterRestart` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `GlobalAgeActivityTest.rotationDoesNotStartAnotherPlayPrompt` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `GlobalAgeActivityTest.pendingRecheckShowsOnlyNeutralLoadingThenResumesMenu` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `GlobalAgeActivityTest.mandatoryVerificationCannotReachLocalAgeChoices` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `GlobalAgeActivityTest.teenPlaySignalCannotReuseAnInconsistentAdultDeclaration` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `GlobalAgeActivityTest.noAgeIsPreselectedAndContinueIsDisabled` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `GlobalAgeActivityTest.teenDeclarationContinuesToMenuAndPersistsChoice` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `GlobalAgeConsentTest.unresolvedPlayCheckOverridesPreviouslyEnabledAdultCollection` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `GlobalAgeConsentTest.restrictiveBandsOverrideStaleConsentWithoutRequestingUmp` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `MenuAdNavigationTest.teenCannotSeeCachedAdDespitePreviouslyObtainedConsent` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `PlayAgeDebugFactoryTest.sharedAgeScenariosUseSdkEvaluation` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `PlayAgeDebugFactoryTest.sharingAndVerificationScenarios` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |
| Bangladesh | `PlayAgeDebugFactoryTest.approvalAndFailureScenarios` | Global-only age/access/ad protection; assumeTrue(GlobalAgePolicy.applies()) (or DEV Global factory guard) | Global: **passed** |

Global: 137 passed, 3 skipped. Bangladesh: 122 passed, 18 skipped. No errors/failures.
This was a targeted suite, not a claim that the full repository suite passed.

## Remaining release blockers (separate from attribution)

- Play 73 → 74 in-place upgrade: pending owner upload approval, regular Play update
  and inspection of retained account, settings, consent, age and FCM state.
- Specifically observe startup before current-process age/UMP resolution with a
  persisted collection flag. Current owner state is denied. A previously enabled
  collection case requires an owner-granted consent choice; do not mutate preferences.
- DEV tournament regulation acceptance and registration completion: owner action.
- External Google/Facebook/Email login: owner-selected test credentials and
  certificate-dependent end-to-end success. Preserve the existing anonymous account.
- Genuine regional NOT_REQUIRED: current Polish device reports REQUIRED/OBTAINED.
  Unit tests simulate status; not a genuine regional response. Official UMP debug
  geography is a simulation and must never be reported as genuine regional proof.
- Live parental states: current adult test account cannot produce parent pending,
  declined/approved child-account flows. Official SDK FakeAgeSignalsManager tests
  passed for those states; simulated tests remain clearly distinct from live tests.

## Post-release verification, not a pre-release test result

Google Ads acquisition attribution remains unverified until genuine production
traffic after release and completed GA4/BQ/Ads reporting. No artificial clicks,
reserved-event recreation or identifier reconstruction is permitted.


## Upgrade verification boundary and exact next steps

Code 74 is being prepared locally for Global DEV Internal testing only. It is not
consumed merely by local build; uploading to Play consumes that package versionCode.
Normal repository 17.37/74 remains unchanged pending approval. Once DEV 74 is
uploaded, reserve 75 for both production markets and recheck both Play catalogs.
Do not rebuild or publish a production artifact under the consumed Global 74.

1. Before approval/upload, preserve installed Play code 73 and the anonymous account.
   Current nickname is Player4S4D5S; actual age choice remains untouched; Analytics
   consent currently denied. Do not clear data, uninstall, sign out or fabricate IDs.
2. After owner approval, upload the exact hash-verified DEV AAB to the same Global
   application/internal track. Verify Play validates it, then use a normal Play
   update on SM-A505FN. Same package, greater code and normal Play signing make it
   eligible for in-place update; actual retained-state success is not proven until
   installation. Upload-key AAB signature is not the installed Play signing key.
3. Compare current Firebase account identity, nickname, language, existing settings,
   local age behaviour, denied UMP values and backend FCM-registration availability.
   Do not expose identifiers or tokens in documentation.
4. Observe startup order before current-process UMP resolution. The common manifest
   disables default collection and removes only the eager Analytics connector;
   current-process runtime flag starts false. Verify no premature enabled markers.
5. A previously enabled persisted collection flag is a separate case: ask owner to
   grant real UMP consent on code 73 before update if they choose to cover this
   stronger scenario. Do not alter SDK preferences to simulate a user choice.
   A denied-only upgrade cannot establish the enabled-flag migration case.
6. On the updated build, repeat only upgrade-specific checks, then complete owner
   regulation acceptance/provider login. Distinguish auth UI arrival/cancellation
   from successful Firebase provider sign-in and profile completion.

Official references reviewed:
- https://firebase.google.com/docs/analytics/android/configure-data-collection
- https://developer.android.com/google/play/release-audience-restriction
- https://cloud.google.com/docs

No backend source or dependency version changed relative to production preparation
commit b45504e0. Existing services remain required, but no new backend deployment
is introduced by this consent/restriction release. No claim is made that this
repository comparison independently audits all currently deployed service revisions.


## Exact prepared AAB, awaiting approval

- Artifact: mobile/build/age-signals-internal-test/74/GLOBAL-DEV-ONLY-17.37-DEV-AGE-TEST-code74.aab
- SHA-256: CDA882B3CA5348F3EDB2D5BAE7B52E6140F06DF8422DAEACD0D296468491DC13
- Build successful (7m53s); version 17.37-DEV-AGE-TEST, code 74, Global package
  piotr_gorczynski.soccer2. App source from f4ca2abe; the only additional working
  changes at build time were preparation-helper/documentation changes, not app code.
- bundletool validation PASS. Actual AAB manifest: INTERNAL_TESTING empty value,
  default Analytics collection false, eager Analytics connector absent, no
  AgeSignalsTestActivity in release. Actual AAB resource project_id is
  soccer-dev-1744877837; inspected project resource contains no TEST/PROD value.
- jarsigner verification PASS; upload certificate matches the previous code 73 AAB.
  Same package and increasing version permit normal Play update under its existing
  App Signing configuration. Actual code 73 -> 74 update and data persistence have
  NOT happened yet. Local upload-key signing alone does not prove installed signing.
- Installed SM-A505FN still code 73 from com.android.vending. Not uninstalled or
  cleared. Phone remains at the owner-acceptance tournament regulation checkpoint.
- Rechecked Play catalogs: Global highest listed bundle 73, production 72; BD
  highest listed bundle 72, production 72. No 74 observed. Recheck immediately
  before upload. No upload or internal release performed in this preparation.
- Repository production code remains 74 because it has not been consumed in Play.
  If owner approves uploading DEV 74, bump both production flavours to available
  code 75 before building production, keeping versionName 17.37 / 17.37-BD.

No release readiness declaration: upgrade/retained-enabled-flag, external providers,
tournament acceptance and real regional/parental coverage remain as above. Ads
attribution is a separate post-release verification item, not an already-passed test.


## Global DEV tournament registration — owner acceptance completed

13 December: owner reported pressing ACCEPT in the displayed Midnight Madness Cup
regulation on SM-A505FN. Fresh UI inspection confirmed participants increased
from 2/10 to 3/10, JOIN disabled and LEAVE enabled. This physically verifies the
registered state in the DEV application; it is not an independent Firestore audit.
No tournament dates or eligibility rules were changed. Analytics consent remains
withdrawn: inspected process has collection=false and no collection=true marker.
No tournament_join_success event was observed; under denied Analytics consent its
absence is expected and must not be reported as a successful telemetry check.
This completes Global DEV registration functionality, not BD registration.

Owner's ACCEPT refers to tournament regulation only. It is not approval to upload
or distribute AAB 74. That artifact remains local and awaiting separate approval.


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


## Physical in-place update verified after USB reconnection

Global SM-A505FN updated through regular Play from code 73 to 74. Android package
UID remained 10738 and firstInstallTime stayed 13 December 10:12:47;
lastUpdateTime became 15:10:31. No uninstall, app data clear or ADB APK installation.
The installed APK was pulled and inspected: Firebase DEV project, INTERNAL_TESTING
metadata, no AgeSignalsTestActivity, normal Play SHA-256 2464D6D4...33733C58 matching
code 73. Production was not installed/published or modified.

First post-update launch (15:16 Warsaw) retained Hello, Player4S4D5S; Account screen
confirmed nickname and anonymous login method without authentication/onboarding.
Settings text and switch states matched the exact pre-update UI baseline:
English, invite block off, privacy off, animations/moves/tips on. Tournament list
still shows Midnight Madness Cup 3/10, Join disabled and Leave enabled.
This verifies UI/account-session and registration continuity, not an exported
Firebase UID comparison or an independent server audit.

Real applicable-features and age-signals callbacks succeeded at 15:16:10.381/.561;
no new local age selection was needed. This is the existing adult test account;
it does not physically verify child/mandatory/parent states. Age decisions were
not edited or bypassed.

FCM registration completed, FID saved and presence restored in the new process.
No FCM identifier/token printed; successful submission/device delivery not claimed.
UMP refreshed at 15:16:11.827 with previous rejection (2224); Analytics authorized
at that same timestamp only after refresh. collection=false at .830; SDK storage
purposes and ad_user_data denied, _npa=1. Zero collection=true application markers.
No early Analytics authorization before the refresh observed. This is bounded
SDK/log evidence, not network-silence proof. The code 73 persisted collection state
at update was false; the migration case starting from persisted true is NOT passed.
It remains covered by automated gate/order tests but not by this physical upgrade.

Opened the existing Link to registered account screen without logging out or
removing the anonymous profile. Owner was asked to select/complete a test provider
manually. No external-provider success is claimed before that result is inspected.

After upgrade inspection, temporary diagnostic properties restored and read back:
debug.firebase.analytics.app=.none., log.tag.FA empty, existing FA-SVC=VERBOSE.
Network remains restored. Phone remains at owner-selected provider-link checkpoint.


## Provider-link attempts — controlled existing-credential collision

On SM-A505FN/code74 the owner completed Facebook continuation twice and Google
once. Sanitized log inspection found FirebaseAuthUserCollisionException during
Facebook link attempts (15:27:25, 15:29:45) and google.com provider link (15:30:02).
The credential is already associated with another Firebase account in DEV. No raw
exception text, account identifier or token was exported. Provider account linking
therefore did not succeed; this is a protected collision, not evidence that normal
provider sign-in is broken or verified. The Account screen still shows
Player4S4D5S / anonymous after returning. No merge, account removal or logout.

Next: either use an owner-selected unused provider/email to secure the anonymous
profile, then test normal sign-in; or explicitly authorize leaving the disposable
anonymous session to test existing provider accounts. Do not equate link failure
with a normal-login test, and do not silently merge/delete existing DEV identities.


## Normal Facebook and Google sign-in — physical PASS

13 December, Global DEV Internal code74, Samsung SM-A505FN only. Owner explicitly
authorized logging out the disposable anonymous DEV session to test normal login.
The anonymous logout warning was confirmed under that authorization; no account
removal or data clear was performed. Prior linking failures remain documented as
expected credential collisions and are distinct from these normal sign-in results.

- Facebook: owner pressed Continue as Piotr. Menu displayed Piotr Górczyński FB;
  Account confirmed method facebook.com. FCM registration completed, FID saved and
  presence restored (latest inspected sequence 19:48:11–12 Warsaw).
- After verifying Facebook, logged it out as requested and selected Login with
  Google. Existing authorized provider session completed without another manual
  account prompt. Menu displayed Piotr Górczyński; Account confirmed google.com.
  FCM registration/save/presence restoration confirmed again at 19:50:03–04.
- Both tests exercised actual normal provider sign-in on the Play-signed DEV build,
  not linking, SDK fakes, account merging or a new Terms acceptance. No error was
  shown in either final account state. Phone remains signed in with Google.
- No advertising/FCM/provider identifiers or raw exception text exported to these
  results. No confirmed push device delivery or GA4 login_success receipt claimed.
  Analytics consent had been withdrawn; prior successful DEV event collection is
  a separate already-documented test, not permission to re-enable collection.

External Facebook/Google functional coverage is now complete for Global DEV on
this adult test account. Email sign-in and BD-specific external-provider physical
coverage remain unverified. Other open items: physical upgrade starting with a
persisted enabled collection flag, genuine regional NOT_REQUIRED and live parental
scenarios. Actual production attribution remains a separate post-release check.


## Normal email/password authentication and onboarding — physical completion

Global DEV Internal code74, Samsung SM-A505FN. Owner registered an email/password
DEV account and completed the verification email. Read-only Firebase Admin lookup
confirmed password provider, emailVerified=true and disabled=false. Owner then
pressed normal Log in; Auth metadata showed a new sign-in, and DEV profile existed
with method=email. At that checkpoint Terms/nickname were still incomplete: do not
confuse successful credential authentication with complete onboarding.

Owner accepted Terms manually. Assistant confirmed suggested nickname PlayerAK7VSF.
The first attempt returned to the nickname screen and a subsequent profile read
still lacked nickname. One retry completed successfully and returned to Menu.
Exact first-attempt failure reason was not captured; no cause or timing claim is
made. This case passed with one retry, not as an uninterrupted first-attempt test.

Final Account UI: PlayerAK7VSF, Login method: email. Independent DEV Auth/Firestore
read: verified active password account, nickname PlayerAK7VSF, method=email,
termsAccepted=true, usable FCM registration present, no fcmErrorType. Logs showed
FCM registration, FID save and presence restoration. No raw FCM target, password,
Firebase UID or verification link exported. FCM device delivery and GA4 receipt
are not established by registration/profile evidence. Account remains signed in.

Global normal Facebook, Google and Email functional paths now have physical
success evidence on this device. A further email logout/re-login after nickname
completion has not been performed, nor have equivalent BD provider paths. Still
open: physical update starting with persisted collection=true, genuine regional
NOT_REQUIRED and live parental states; production acquisition attribution remains
a distinct post-release task. No application/backend changes or deployment made.


## Repeat email login after completed onboarding — physical PASS

13 December 2026, Global DEV code74, SM-A505FN. Owner logged out the completed
email account and subsequently entered its credentials in the normal email login
form. No password was collected by the assistant. Firebase Auth read confirmed a
new sign-in at 20:35:15 Warsaw. Menu showed Hello, PlayerAK7VSF.

Allowlisted activity lifecycle inspection after that sign-in found MenuActivity
markers from 20:35:16 and zero TermsActivity/PickNicknameActivity markers in the
observed log window. The DEV profile retained nickname PlayerAK7VSF, method=email,
termsAccepted=true and the original termsAcceptanceDate of 20:03:48 Warsaw.
No repeated Terms acceptance or nickname entry was needed or performed.

FCM registration completed at 20:35:17.265, FID save at .651 and presence restoration
at 20:35:18.150. Independent DEV profile read confirmed usable registration and no
fcmErrorType; verified password account remained active. This is registration/
presence evidence, not confirmed notification device delivery or GA4 receipt.
No backend changes, data deletion, production writes or campaign changes.

This closes the previously pending Global repeat-email-login coverage gap. Other
explicit gaps (persisted-enabled physical upgrade, genuine regional NOT_REQUIRED,
live parental scenarios and BD-specific provider paths) remain open. Google Ads
attribution remains separate and requires genuine production acquisition traffic.


## Final release readiness review — 17.37 / 75 (13 December 2026)

Recommendation: **GO for code promotion to TEST and further non-production
verification. NOT a production publication approval or a claim that every physical
scenario passed.** No confirmed new implementation/backend defect was identified
in this review. The requested physical verification remains incomplete for the
specific reasons below. No branch promotion/deployment/publication was performed.

### Fresh configuration and distribution checks
- Regenerated release merged manifests and Google Services resources separately
  for env=dev, env=test and env=prod, both markets. All Gradle tasks succeeded.
- All six manifests report code75 and 17.37 / 17.37-BD. Firebase project IDs match
  DEV soccer-dev-1744877837, TEST soccer-test-1753740291 and PROD
  soccer-prod-1754048346 respectively. No mixed-environment build invocation.
- Audience verifier passed all six: DEV/TEST INTERNAL_TESTING empty value;
  PROD unrestricted. Historical Internal74 remains DEV ONLY; no new upload.
- Fresh Play Console catalogs: production 17.36 / 72 and 17.36-BD/72; highest Global
  artifact74 Internal, highest BD 72. No75 listed in either package. Availability
  must be rechecked immediately before a future approved upload.
- Player-facing notes contain exactly the existing18 Global locale keys and2 BD
  keys (en-GB/bn-BD), emoji bullets, each locale <=500 characters. They describe
  all applicable Android changes since the actual current published 17.36 releases:
  consent/privacy lifecycle. Prior Invite fixes already shipped in17.36.

### Deployed PROD dependency review (read-only)
Using the existing owner's authorized Cloud SDK session, Functions v2 list on
soccer-prod-1754048346 returned all locations, no unreachable locations and no
next page. All16 direct callable names used by Android were present and ACTIVE:
acceptInvite, addFriend, cancelInvite, checkNickname, createInvite,
createSupportTicket, expireInvite, getBangladeshTournamentPromotion,
getInvitationStatus, joinTournament, leaveTournament, removeAccount, removeFriend,
reportPlayer, setPlayerBlock, trackAppVariant.
The 4 dynamically selected SupportGateway callables were also ACTIVE:
listSupportConversations, getSupportConversation, sendSupportMessage,
markSupportConversationRead. service-check, clockTimeoutMatches and
clockTimeoutTournamentMatches were ACTIVE. createInvite updated11 December,
acceptInvite9 December, status/expiry/cancellation/clock functions8 December; these
are the previously deployed invitation dependencies, not a new deployment request.
No changed/new callable contract or backend dependency since production-preparation
commit b45504e0; no firebase source diff against current origin/prod either.
Functions being ACTIVE does not prove every request path, push delivery or security
rule at runtime; no mutating PROD smoke test was performed.
Fresh git fetch found origin/prod=19433fec still has Android17.35/71 metadata;
actual Play production is17.36 / 72. Play, not that older branch version field, was
used as the published-release baseline. No branch was merged to fix this metadata.

### Remaining physical tests and actual blockers to completing verification
| Item | Result / boundary |
| --- | --- |
| Upgrade with persisted enabled Analytics | NOT executed. Installed Global74 is normal Play-signed; available local Global DEV APKs use a different signature. Replacing/clearing data is not an in-place upgrade and would invalidate the test. No newer Play DEV bundle uploaded;75 remains reserved. No actual user consent was fabricated or edited. Existing enabled-state gate/order unit tests and previous granted restart are not physical migration proof. |
| BD external providers | NOT executed. Android reports retained BD17.36 / 72 with a code path that pm path cannot resolve; the cached installed BD APK identifies Firebase PROD. This inconsistent device state does not establish a safe DEV-only target. An attempted install of the existing verified DEV BD74 APK was rejected BEFORE execution by automatic approval review because it could replace/disrupt PROD BD and its data. It was not retried via a workaround; no app/data was removed or replaced. Separate owner approval or an isolated authorized test installation is needed. |
| Regional NOT_REQUIRED | Automated tests simulate this and verify independent storage/advertiser choices and retention of earlier rejection. Current Polish live device yielded REQUIRED/OBTAINED. Genuine regional response remains unverified. UMP debug geography is simulated evidence, not genuine geography or permission. |
| Parental/mandatory age cases | Official SDK FakeAgeSignalsManager tests cover mandatory refusal/verification, under13/teen/adult and pending/declined/approved responses; real adult live callbacks passed. No live child/parent approval or mandatory-sharing jurisdiction case passed in this review. Production factory uses real manager only. |

These limitations block claiming COMPLETE requested physical release verification
and unconditional production readiness; they are not observed failing code tests
or a new backend requirement. TEST is the appropriate next verification stage.
Do not publish PROD based solely on this GO-to-TEST recommendation. The unexplained
one-retry nickname submission remains a recorded diagnostic limitation, not a
confirmed reproducible release regression; subsequent email onboarding/relogin passed.

### Current official documentation review
- Firebase configure-data-collection: manifest default=false and runtime enable/
  disable are separate controls; persisted SDK collection state makes the enabled
  upgrade case material. Firebase services initialize independently; Analytics
  connector is deferred until current age/consent resolution in this implementation.
- UMP consent-mode (updated11 December2026): Firebase initialized before UMP; four
  purposes handled independently; EU interpretation differs from non-EU defaults.
  Our existing storage-only NOT_REQUIRED policy does not grant ad_user_data or
  personalization wholesale. Required owner decisions/age protections unchanged.
- UMP setup: refresh consent each launch; official debug geography for tests must
  stay isolated; do not reset actual preferences merely to obtain a different result.
- Play age-signals test docs: FakeAgeSignalsManager is for unit/integration responses,
  not proof of actual Play ownership/mandatory sharing or parental approval.
- Audience restriction: metadata direct under application, empty value. New build
  required to change old artifact restrictions. PROD must not inherit DEV/TEST metadata.

Sources:
https://firebase.google.com/docs/analytics/android/configure-data-collection
https://developers.google.com/admob/android/privacy/consent-mode
https://developers.google.com/admob/android/privacy
https://developer.android.com/google/play/age-signals/test-age-signals-api
https://developer.android.com/google/play/release-audience-restriction
https://cloud.google.com/functions/docs/reference/rest/v2/projects.locations.functions/list

### Separate post-release work
Genuine Google Ads acquisition attribution remains unverified until real production
traffic after an approved rollout. Keep markets/versions/rollout timestamps separate;
check GA4 acquisition vs session attribution, BQ export completeness and Ads-attributed
conversions/reporting delay. No fake clicks, reserved-event recreation or identifier
reconstruction. This residual post-release task does not block promotion to TEST.
