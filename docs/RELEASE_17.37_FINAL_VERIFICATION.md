# 17.37 final verification — 13 December 2026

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
