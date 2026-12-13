> Latest checkpoint — 13 December evening: BD DEV normal Facebook/Google/Email
> and FCM passed. Owner-granted consent, account and settings survived a local
> debug older-runtime72→74 migration, with data initially created on74 and
> retained through a debug downgrade to72. Current UMP callback preceded new
> Analytics initialization despite persisted collection=true. Offline startup
> did not initialize Analytics; offline UI was not reliably captured. No Play
> attribution proof. See RELEASE_17.37_FINAL_VERIFICATION.md for exact timing,
> fixture limits and the GO recommendation with residual coverage limitations.
>
> Earlier checkpoint — 13 December 2026: Global regular Play Internal code 73
> passes real Age Signals, consent denial/grant/withdrawal and persistence,
> DEV first_open/game completion/win/login_success and FCM registration.
> Bangladesh previously passed the documented consent/game/login checks.
> Global offline UMP refresh has now also been physically verified. Historical
> pending statements below describe their dated checkpoints, not current results.
> Production attribution and the explicitly listed coverage gaps remain open.

# Analytics and Ads attribution verification — 11 December 2026

## Evidence levels and current status

1. Application tests: consent gates, callback ordering, metadata before enable,
   events after permission, withdrawal, restart simulation, age restrictions and
   preserved Firebase components. These are mocks/Robolectric, not Google's SDK behavior.
2. DEV physical-device SDK test: BD grant/withdrawal/restart/offline and normal
   gameplay/Auth/FCM checks partially verified on SM-A505FN on 12 December (below).
   Global code 73 installed through regular Internal testing passed real Play
   applicable-features and age-signals callbacks on 13 December; the owner must
   make the truthful local age/consent choices before downstream verification.
   Earlier sideload/IAS APP_NOT_OWNED results remain historical evidence. Automatic
   first_open/firebase_campaign and the remaining matrix are not yet verified.
3. Prospective Play/GA4/Ads validation: genuine acquisition and legitimate natural
   actions in the correct production app; not yet executed for the new implementation.

The implementation is on dev; the normal release configuration remains 17.36 / 72.
The approved Global DEV-only code 73 is published only to Internal testing. There
has been no PROD publication or backend deployment for this consent change.
No guarantee of recovered historical attribution. Existing installation first_open
must not be recreated. Do not reset Analytics data or replay a denied referrer.

## Devices and isolation

Use disposable DEV app data on a dedicated test device/profile. Preserve any real
anonymous account: an upgrade is an APK update with the same package and signing
key, not uninstall/reinstall or clear-data. Use a separate disposable installation
for the fresh-install case. Global and BD should have independent test profiles
when the installed-variant gate would otherwise block gameplay.

First prove in generated BuildConfig, packaged Firebase resources and startup build
metadata that the APK uses DEV Firebase. Do not send synthetic production login,
join or win conversions to test attribution. DebugView does not establish Ads credit.

Use supported Firebase DebugView for SDK observations on the dedicated DEV device:

```powershell
adb -s <serial> shell setprop debug.firebase.analytics.app piotr_gorczynski.soccer2.bd
adb -s <serial> shell setprop log.tag.FA VERBOSE
adb -s <serial> shell setprop log.tag.FA-SVC VERBOSE
```

Use the Global package piotr_gorczynski.soccer2 for its separate run. Inspect logs
locally and record only timestamp, build/environment, controlled consent states,
event names and whether an identifier exists. Do not paste raw advertising IDs,
app-instance IDs, referrer/click identifiers, FCM targets, credentials or payloads.
Afterward restore debug.firebase.analytics.app to .none. and log verbosity to INFO.

## SDK matrix — run both flavours

| Case | Expected observation |
| --- | --- |
| Fresh start before UMP response | No application Analytics initialization or collection; defaults denied |
| Explicit Analytics grant | Consent applied before collection enabled; allowed custom events arrive |
| Reject all | Collection remains disabled; no custom event replay later |
| Analytics accepted, personalization rejected | Analytics can run; personalization remains denied |
| NOT_REQUIRED outside GDPR | Storage-only legacy policy as documented; no blanket advertiser grant |
| Existing TCF rejection + NOT_REQUIRED | Rejection preserved |
| UMP offline/timeout | Gameplay/menu continue; no new grant; bounded retry can recover |
| Privacy settings withdraw | Collection disabled, identity cleared, subsequent custom events stop |
| Privacy settings accept again | Only permitted new events resume; no reset/replay |
| Restart with stored grant/denial | Choices preserved; successful current-process refresh required |
| Upgrade old DEV version with granted/denied SDK state | Same account/game data retained; no eager connector startup |
| Global under 13/13–17/unresolved Play access | Existing age restrictions intact; no optional Analytics/ad collection |

For a controlled GDPR/NOT_REQUIRED SDK test, use Google's supported UMP test-device
and debug-geography APIs in an instrumentation/test-only harness, or a genuine
appropriate region. No production geography override or private preference editing.
The current APK has no new UI to spoof geography. Simulated policy tests do not
replace this SDK test.

For each real-device case record effective ANALYTICS_STORAGE, AD_STORAGE,
AD_USER_DATA and AD_PERSONALIZATION separately from UMP status. NOT_REQUIRED,
OBTAINED and canRequestAds() are not four-purpose consent values. Inspect SDK
Setting consent messages; the app's legacy personalized-ads label is not sufficient.

On an eligible fresh install, check whether the SDK automatically emits first_open
only when collection is enabled, and whether permitted installation identity and
firebase_campaign are available. On an upgrade, do not expect a new first_open.
On an organic DEV install do not expect a Google Ads campaign or gclid.

Play one game and win a later game naturally; verify first_game_completed and
first_win separately. The legacy first_game_win can also mean a loss. On DEV finish
anonymous/provider authentication, Terms/nickname and the existing tournament
registration; verify login_success and tournament_join_success, exact DEV participant
records and ordinary FCM registration without exposing targets. Smoke-test Auth,
Firestore reads, RTDB presence and FCM recovery when Analytics stays disabled too.

## Prospective attribution — no manufactured clicks

After approved Play distribution, observe a genuine cohort of legitimate new
installations on the intended release and normal advertising traffic. Do not click
our own ads, synthesize install referrers, call Measurement Protocol, or generate
production wins/logins/joins for conversion testing. Use only naturally occurring
user actions and consent choices.

Record the package, version, date/time range, campaign ID and import action identity.
Verify separately:

1. SDK/GA4 receipt of automatic first_open and firebase_campaign, with legitimate
   consent/identifier coverage; use permitted boolean coverage, not raw identifiers.
2. GA4 first-user acquisition source/campaign and session attribution for subsequent
   first_game_completed, first_win, login_success and tournament_join_success.
3. Google Ads All conversions segmented by action AND campaign. Secondary actions
   are not bidding goals and not necessarily included in Conversions. Compare by
   conversion time as well as interaction time; use the existing conversion windows.

The package/Firebase app ID must match the stream and existing import. Account-wide
conversion credit, an import's Active status, or a modeled conversion is not proof
that an individual event or current campaign has been attributed successfully.
Analytics consent Yes alone does not prove ad_user_data grant. BigQuery privacy_info
exposes storage states, not all four effective SDK purposes.

Allow processing: Ads documents different import times (roughly 12/24 hours for
Analytics imports depending on attribution), and late corrections can occur. Use a
24–48-hour checkpoint as a practical first review, not a guarantee or automatic
failure threshold. BigQuery daily tables can receive late events for up to three
days. Check latest available tables, timezone and cohort maturity; do not combine
daily and intraday exports for the same date.

Run the aggregate query tools/analytics/consent-attribution-audit.sql with an explicit
new-version time window, initially on DEV export if available and later approved
PROD observational data. It does not retrieve raw identifiers. Separate geographic
country from app flavour and campaign targeting. Known test/reviewer traffic must
not count as organic or paid acquisition success.

## Release gate

### Physical verification attempt — 12 December 2026

Follow-up after the owner removed the prior PROD installation:

- Confirmed newly installed Global debug APK on SM-A505FN resolves to DEV project
  soccer-dev-1744877837. Before language/age resolution no stored UMP purpose values
  and no application Analytics initialization/collection-enabled signal were observed.
- Global Play Age Signals request and retry returned -9 (APP_NOT_OWNED). Google's
  error reference states that this means the app was not installed by Google Play.
  No age/access override was used; downstream Global SDK verification is blocked.
- Preserved that fresh Global DEV data using Android's package uninstall -k command;
  installed the verified Bangladesh DEV debug APK to avoid the flavour conflict.
- BD English selection reached the menu and then the genuine UMP consent form.
  Stored values observed: consent_status=2 (REQUIRED), IABTCF_gdprApplies=1,
  UMP_consentModeValues=0000. No application Analytics initialization or collection
  enabled signal was observed before resolution. This is a GDPR-required case,
  not NOT_REQUIRED and not a resolved grant/denial.
- The consent form is awaiting the owner's decision. Automatic review rejected
  automated submission of a denial under the instruction preserving actual choices;
  no consent decision was submitted. All subsequent event/registration checks remain
  pending. The prior blocked-installation observations below describe the initial
  attempt and no longer describe the current installed package.

After the owner selected Consent (same BD DEV installation):

- UMP consent_status=3 (OBTAINED), GDPR applies=1, mode values=1114, explicit
  TCF purpose choices present. This is not a NOT_REQUIRED regional test.
- Effective policy: AD_STORAGE granted, AD_USER_DATA granted, AD_PERSONALIZATION
  granted from UMP; ANALYTICS_STORAGE granted from the existing explicit TCF
  compatibility fallback because UMP Analytics is not configured (fourth digit 4).
  Stored SDK storage consent G111 and measurement_enabled=true were observed.
  On restart SDK logs confirmed granted storage and ad_user_data, and DebugView
  reported non_personalized_ads=0. No new purpose grant was invented by the test.
- Application Analytics initialization and collection=true were observed only after
  the owner resolved the form. A force-stop/relaunch retained consent and initialized
  Analytics after UMP refreshed. No new first_open is expected on that restart.
- A real two-player local game was played through normal touch input to a Player 1
  goal. DEV DebugView visibly received first_game_completed and first_win at
  14:58:38 Europe/Warsaw on 12 December, plus the legacy first_game_win event.
  Screen, engagement, onboarding_step and anonymous_login_warning events also arrived.
- Automatic first_open itself is not confirmed in DebugView: first_open_time is
  a user property and log mentions of that property are not first_open events.
  The original consent click occurred with DebugView temporarily off, so do not
  infer event loss from its absence in the debug stream. firebase_campaign is
  unobserved, which does not establish a defect for an organic sideload.
- Anonymous Start Playing progressed through authentication to application Terms.
  Acceptance is awaiting manual action; login_success, nickname completion, FCM
  registration and tournament registration are not yet verified for this account.
- Neither GA4 acquisition attribution nor Google Ads conversion attribution is
  verified by these DEV event observations. All unexercised matrix cases remain open.

After the owner accepted application Terms:

- Confirmed suggested nickname PlayerPVCGB3 through the ordinary UI. Menu displays
  that nickname. Read-only DEV Firestore/Auth checks found exactly one matching
  anonymous account, language en, termsAccepted=true and an acceptance timestamp.
- DEV account has a stored FCM installation registration and no fcmErrorType.
  Client logs confirm FID saved and presence restored after FCM registration.
  This verifies registration, not notification delivery; no test push was sent.
- Tournament list opens and reads DEV data. The visible BD Champions Cup is already
  running, so a new BD registration is not yet exercised; no regulation accepted
  or registration backend write manufactured.
- DebugView confirms login/sign_up (authentication), not yet the final login_success
  for nickname completion. The persisted explicit-login marker was consumed, but
  that is not proof of server receipt. Diagnostic toggling around manual Terms is
  a measurement limitation; no successful login event is recreated or replayed.
- Offline cold-start test: Wi-Fi and mobile data temporarily disabled, app force-
  stopped/relaunched. A UMP failure was observed; no Analytics initialization or
  collection-enabled application signal occurred during the 12-second observation.
  Menu remained available. Network restored in finally to Wi-Fi=1, mobile_data=1,
  airplane_mode=0. Following reconnection/retry, initialization and collection=true
  were observed, with Terms/nickname/FCM retained.
- Opened existing privacy options for the owner to exercise withdrawal. No decision
  submitted by automation. Denial persistence and subsequent suppressed events
  remain pending until the owner changes the consent decision.

Withdrawal and denial persistence — completed 12 December:

- The owner initially selected Consent by mistake, then manually selected Do not
  consent after the same privacy form was reopened. No preference editing or
  automated decision submission was used.
- After withdrawal: UMP=2224, TCF purposes all zero, measurement_enabled=false,
  SDK storage consent G100. SDK logs explicitly show ad_storage=denied,
  analytics_storage=denied, ad_user_data=denied; non_personalized_ads=true confirms
  personalization disabled. All four effective purposes are denied.
- Force-stop/relaunch retained these denials and the logged-in PlayerPVCGB3 account.
  The new process recorded collection=false and no collection=true signal.
- Played another normal local game to a Player 1 goal. Gameplay remained functional;
  collection stayed disabled. DebugView showed no post-withdrawal events through
  the inspected 15:22 time window. This is a bounded observation, not an absolute
  guarantee of absence of all future uploads or earlier buffered events.
- DebugView subsequently displayed login_success at 15:12:35, before withdrawal.
  This closes its earlier receipt limitation: first_game_completed, first_win and
  completed login_success are now all observed in DEV DebugView. Do not count the
  delayed pre-withdrawal event as a post-withdrawal collection violation.
- At the end, retained the owner's denied consent, restored diagnostic properties
  (debug.firebase.analytics.app=.none., FA empty, FA-SVC original VERBOSE), and
  verified Wi-Fi/mobile data enabled as before. No production settings, backend,
  campaign or conversion-action changes. Global downstream, NOT_REQUIRED, retained-
  state upgrade, fresh automatic-event timing and genuine Play attribution remain
  open; do not mark the entire release gate passed.

License-testing investigation — 12 December:

- Official Play guidance supports live Age Signals calls from sideloaded debug
  builds for license testers; a new Play upload is not necessarily required.
  See https://support.google.com/googleplay/android-developer/answer/6062777 and
  https://developer.android.com/google/play/age-signals/test-age-signals-api.
- Read-only Console inspection: Email lists selected as the tester source, response
  RESPOND_NORMALLY, but none of the four existing lists checked. Existing list
  gorczynski contains the owner's piotr.gorczynski@gmail.com account.
- Device Play profile visibly confirms that same owner account is active. The
  informational Play privacy-update notice was dismissed without changing settings.
- Restored previously verified Global DEV APK (BD DEV data retained using uninstall
  -k). Live Age Signals still returns APP_NOT_OWNED (-9). Therefore matching the
  active owner account alone did not resolve this device's failure.
- No license list or response setting was changed. Proposed next diagnostic step:
  activate only the existing gorczynski list, leave RESPOND_NORMALLY unchanged,
  then repeat the official live API test after propagation. Await owner approval
  before saving this account-level tester configuration. No age override or fake
  live outcome, new tester, app publication or backend deployment is involved.

Approved license change and retry — 12 December:

- Owner explicitly approved activation. Checked only existing gorczynski list,
  retained RESPOND_NORMALLY, confirmed Save in the account-wide dialog. Console
  displayed Your changes have been saved; other lists remain unselected.
- Initial live Global DEV retry still returned -9. Restarted Play Store without
  clearing its data or changing its account, rebuilt current _devGlobalDebug
  successfully, verified packaged project soccer-dev-1744877837 and updated the
  installed APK with -r (17.36 / 72), preserving application data.
- A subsequent fresh-process live request also returned APP_NOT_OWNED (-9), with
  no application Analytics initialization observed. The license-setting change
  is confirmed saved, but its propagation/effectiveness on this device is not.
- Do not claim Global consent tests passed, spoof the installer, inject a real age
  decision, or treat a debug fake response as live verification. A later retry or
  separately approved Google Play test distribution may still be necessary.
- No release uploaded/published, version bumped, backend deployed, or Ads settings
  changed. SM-A405FN was not used. BD DEV account data remains retained.

Google Play distribution preparation — 12 December:

- Owner requested the next official Play installation step. Global Internal app
  sharing was not enrolled; the owner manually accepted its additional Terms.
- Started its Get started flow. Console now reports Generating keys and says
  generation/registration for Android developer verification can take up to 48 hours.
  The upload UI is not yet available. No artifact has been uploaded or shared,
  and there is no download link or Play-installed new build to verify yet.
- Prepared _devGlobalDebug APK 17.36 / 72, package piotr_gorczynski.soccer2;
  packaged Firebase project and RTDB resolve to soccer-dev-1744877837. APK signature
  verification passed. Version 72 is the test artifact's existing code, not a new
  production release. The candidate subsequent public release remains separate.
- APK SHA256: EC6F136C293AAF053ACD65497403C336B023110F7A74E6B77C6487A374A69EBC.
- Once enabled, restrict download access to the intended existing tester before
  sharing; account for Google re-signing with its internal-sharing certificate.
  Do not remove retained app data or claim signature-compatible upgrades without
  checking the processed artifact. No PROD application/data, Ads settings or backend
  deployments were changed. Phone Analytics diagnostic property remains .none.

Internal-sharing setup follow-up:

- Key generation completed during this same session; after reloading Console,
  Uploaders and testers settings and an internal test certificate became available.
  The earlier 48-hour notice is no longer the blocker.
- Proposed owner-only download access using the existing gorczynski list
  (piotr.gorczynski@gmail.com). Automatic review rejected confirming Restrict access
  because this specific internal-sharing recipient/access change had not been
  explicitly approved (the license-testing approval was separate).
- The restriction remains unsaved in the confirmation dialog, awaiting explicit
  owner approval. Do not retry through a different mechanism or upload an artifact
  under unresolved download permissions. No APK uploaded or download link created.

Approved access and upload completed — 12 December:

- Owner manually confirmed Restrict access. Verified restriction selected; then,
  with explicit owner approval, selected only gorczynski in the Downloaders Email
  lists tab and saved. Console confirmed Permissions updated. No other downloader
  or uploader list was enabled.
- Owner manually accepted the uploader's separate Terms/18+ confirmation.
- Uploaded the verified Global DEV debug APK using the official Internal app
  sharing uploader, owner account. Display label only: 17.36 DEV - Analytics consent
  verification (no Gradle version change). Console confirms APK uploaded, package
  piotr_gorczynski.soccer2, uploaded 12 December 19:50 (Console display), expires
  10 February 2027 19:50. A restricted Play test download link has been generated.
  No production/internal-track release was created or published.
- Opened that exact generated link on SM-A505FN through com.android.vending.
  The phone is locked (keyguard showing, display off), so installation is waiting
  for owner unlock. No Play installation or successful live Age Signals response
  is claimed yet. Signature change from Google's re-signing must still be handled
  without affecting PROD or the retained BD DEV account.

Play installation completed — 12 December:

- Owner unlocked SM-A505FN. Play initially required its on-device Internal app
  sharing option; enabled it through Google's documented Settings/About/version
  seven-tap flow, then General/Developer options/Internal app sharing. No age,
  parental-control, integrity or unknown-source settings were altered.
- Play reported a signature conflict with the ADB-installed Global DEV. Read-only
  SHA256 check confirmed an exact match to the verified DEV APK, and no Firebase
  signed-in user was stored. Automatic review required explicit data-loss approval;
  the owner then explicitly approved uninstalling this Global DEV and its local
  test data. Removed only that package; retained BD DEV data was not removed.
- Installed from the exact generated restricted Play link through normal Install
  confirmations. Android now reports installerPackageName=com.android.vending.
  Installed APK still resolves to soccer-dev-1744877837 and its DEV RTDB.
- Signature SHA256 matches the Console internal-sharing certificate:
  08ABE8DFCCD8675FDB29DF404F8BF4772631434D81BFA59276B4615C1BF18E1A.
  Play processed versionName is the supplied sharing label
  17.36 DEV - Analytics consent verification; versionCode remains 72.
- Fresh launch, English selection, and a subsequent Try again both returned
  APP_NOT_OWNED (-9) from live Age Signals despite the confirmed Play installer,
  enabled license tester and matching package. No Analytics initialization occurred.
  The earlier assumption that Play delivery would resolve -9 is not confirmed.
  This is an unresolved Play API entitlement/recognition problem, not evidence
  of an Analytics-consent failure. No actual age response was overridden.
- Global downstream consent/DebugView regression remains blocked. Do not silently
  publish a different testing/production track or promise it will resolve the API
  error. Preserve this reproduction for further Play entitlement/API investigation.

- ADB identity confirmed SM-A505FN (a50); SM-A405FN was not used.
- The installed BD package is 17.36-BD / 72, non-debuggable. Its APK resources
  resolve to soccer-prod-1754048346, so it is not an eligible DEV test installation.
- DEV and PROD currently share application IDs. Both markets also enforce an
  installed-variant conflict check. Installing the DEV APK over this package, or
  removing BD to exercise Global, would violate the requested PROD preservation.
- Android reports one supported user and only the owner profile. Secure Folder
  is installed; an ADB-accessible isolated test profile is not yet established.
- No APK installed, application data cleared, consent/age altered, network changed
  or Analytics diagnostic property changed. No new physical consent states or
  DebugView events have been verified. Fresh/upgrade and both-flavour checks remain
  blocked pending an isolated DEV test location on this same phone.
- Play Console read-only verification: Global 17.36 / 72 and BD 17.36-BD / 72
  are both Production, 100% rollout, released 11 December (UI: 17:19 and 17:17
  respectively). Therefore this unshipped fix requires a subsequent release.
  The next candidate is 17.37 / 73; code 73 availability across all tracks has
  not yet been established. Do not apply a version bump or claim release readiness
  before physical verification and the artifact-code check are complete.

A successful mocked test suite or sideloaded DEV build does not close attribution.
Fresh-install + retained-state upgrade + real four-purpose device observations are
pending. Full Ads attribution stays pending until prospective legitimate Play
traffic yields evidence, or its absence is explained by consent/volume/window.
No campaign, import, AdMob message, cloud setting or budget changes are authorized
by this verification procedure.

## 12 December — APP_NOT_OWNED investigation after Play delivery

This dated update supersedes the earlier initial device-blocker snapshot above:
the owner subsequently removed the production installation, authorized the DEV
tests, and approved the Global DEV uninstall needed for internal-sharing signing.
The completed BD observations and remaining Global blocker are recorded earlier
in this document; the initial snapshot is not the final physical-test result.

Confirmed observations:

- SM-A505FN runs Android 11. Play Store is 54.9.11-29, code 85491120;
  Play services is 26.48.32. The installed Global package is
  piotr_gorczynski.soccer2, code 72, delivered by com.android.vending and still
  configured for Firebase DEV. No production data was used for this reproduction.
- License testing has the existing owner email list enabled, with normal license
  responses. Internal-sharing download permission is restricted to that list.
  The visible Play Store account matches the configured tester. This UI evidence
  cannot prove which account/entitlement the private Play service evaluates.
- The Play service binds successfully and calls
  OnGetApplicableAgeFeaturesCallback.onError(-9). Failure precedes the age-sharing
  prompt and checkAgeSignals. The application does not fabricate this error.
- SDK 0.0.6 bytecode sends Context.getPackageName() to the Play service. No Firebase
  project, OAuth client ID or custom signing fingerprint is passed by our client.
  Its getApplicableAgeFeatures minimum Store code is 85410000; this device exceeds
  it. A service-binding or minimum-Store-version failure is not the observed error.
- Normal Play app-signing SHA256 is
  2464D6D435870AEABE876A1F8BB9E916C7AAE1868C86E0FA37DA015163733C58.
  Internal sharing uses the different 08ABE8DF... certificate recorded above.
  This is expected for internal sharing, not proof of a signing misconfiguration.
- Automatic protection is off and Play Integrity API is not integrated in the
  inspected Global Console configuration. Neither was enabled or modified.
- PlayAgeSignalsClient requests applicable features, then sharing access, then
  signals only after SHARED. It fails closed on errors. Generic RETRY hides the
  failing stage/error in application UI; the SDK log supplies this reproduction's
  stage. No age or consent override was added.

Conclusion and limits:

The immediate blocker is Play's ownership/license recognition for this installation,
not an observed Analytics-consent error. The underlying Google-side reason remains
unresolved. Internal-sharing entitlement/signing handling, tester propagation or
account association, and a Store/service regression remain hypotheses. Official
documentation explicitly supports licensed testers using debug-signed sideloaded
builds, so a different certificate alone cannot establish the root cause. The
earlier November successful real callback observation also does not isolate a
Store regression because the installation/account conditions differ.

The next discriminating distribution test is a DEV-Firebase build through the
normal internal testing track with Play app signing and explicit tester opt-in,
after artifact/version-code verification and owner approval. Do not promise this
will fix -9 or publish it implicitly. If that still fails, provide the sanitized
method/error, package, distribution route, SDK/Store versions and timestamps to
Google Play support. A simulated SDK test can separately cover consent paths but
must not be reported as live Age Signals or genuine installation attribution.

References checked on 12 December:

- https://developer.android.com/google/play/age-signals/test-age-signals-api
- https://developer.android.com/google/play/age-signals/reference/com/google/android/play/agesignals/model/AgeSignalsErrorCode
- https://support.google.com/googleplay/android-developer/answer/6062777
- https://support.google.com/googleplay/android-developer/answer/9844679

This investigation changed documentation only; no application, age policy, Play
configuration, release track or backend changes were made.

## 12 December — production impact and regular Internal testing preparation

### Production impact reviewed before release preparation

Read-only scope: Global package `piotr_gorczynski.soccer2`, PROD GA4 property
503154947 and BigQuery project soccer-prod-1754048346, 13 November–12 December
2026 (30 calendar dates, Europe/Warsaw; 12 December is incomplete). The newest
available daily export was events_20261211; no 12 December or intraday table was
available during this review. GA4 Data API additionally contained 12 December data.
Only aggregate results were retained in this report, without installation/account
identifiers. The BigQuery query excluded debug_mode=1. These are observed app
installations/events, not independently verified unique people or Ads conversions.

| Global version | BQ observed installation IDs | BQ first_open events | BQ first_game_completed | BQ first_win | BQ login_success | BQ app_remove |
|---|---:|---:|---:|---:|---:|---:|
| 17.34 | 11 | 8 | 7 | 2 | 0 | 5 |
| 17.35 | 41 | 40 | 33 | 9 | 3 | 26 |
| 17.36 | 1 | 1 | 1 | 0 | 0 | 1 |

BQ first/last observation dates: 17.34 6–11 December, 17.35 8–11 December,
17.36 11 December. GA4 agreed on the first_open/game-completed/win/login totals
for 17.34 and 17.35. Including the newer 12 December observations, GA4 reported
17.36 first_open=5, first_game_completed=5 and first_win=2. This discrepancy is
expected from the export/reporting windows, not proof of data loss. No
tournament_join_success or app_exception was observed for these three versions
in the inspected BQ window; no app_exception appeared in the corresponding GA4
report. These counts are not an ordered onboarding cohort or a failure rate.

Onboarding evidence: 17.35 had three login_success and three auth_cancelled
events; 17.34 and 17.36 had no login_success in these reports. No Age Signals
error/stage event was found. One 17.35 installation had a GlobalAgeActivity screen
context; that can occur after measurement was previously enabled and cannot count
all age-gate entrants. Missing login or tournament events cannot be attributed to
the age gate. The large app_remove count also does not establish an age-error cause.

Additional sources and gaps:

- PROD Crashlytics Global was inspected for 13 November–12 December with crashes,
  non-fatals and ANRs selected, including Open and Closed/muted issue states.
  No matching issue rows were returned. The Console showed recent 17.36 activity,
  so a blank issue list is not proof of absent SDK initialization. It is also not
  proof of successful age checks. No independent Crashlytics BQ export exists in
  the inspected PROD dataset inventory.
- A read-only PROD Cloud Logging search from 12 November 23:00 UTC for
  APP_NOT_OWNED, AgeSignalsException, getApplicableAgeFeatures, PlayAgeSignals and
  age_verification returned no matching entries. Android SDK/logcat messages are
  not automatically copied to backend Cloud Logging. The backend has no existing
  remote diagnostic of this pre-menu Play ownership decision.
- Production source at the 17.34, 17.35 and 17.36 preparation commits contains
  the same PlayAgeSignalsClient implementation (last modified with the 17.32 age
  protection work). It discards exception details and maps API failures to RETRY;
  it does not record an exception in Crashlytics or send a diagnostic to GA4/backend.
- A cold process starts with PlayAgeAccess unapproved. Menu/BaseActivity guards
  require an approved check, and foregrounding after at least 15 minutes resets
  approval. Failure at the features stage prevents access to Menu/gameplay. The
  30-second timeout also ends in Retry/Close, not automatic entry. Persisted local
  age declarations do not bypass the check. Therefore genuine PROD users with
  the same error WOULD be blocked, including returning users needing a new check.
- Global Analytics is intentionally initialized only after permitted age and
  consent decisions. A user blocked before that point can be absent from GA4/BQ.
  Crashlytics does not receive these handled errors, and anonymous pre-login users
  need not leave an account/backend record. Actual APP_NOT_OWNED frequency, total
  gate entrants, age-verification failures, and gate abandonment are unmeasurable
  with current remote telemetry. Do not report zero affected users.

Assessment: non-universal but potentially material startup-blocking risk. Successful
post-gate gameplay proves that some installations pass; it does not validate all
users or establish that the DEV-only ownership problem is absent on PROD. Do not
weaken the age gate or enable Analytics early to fill this telemetry gap. A future
minimal operational-diagnostic design needs its own privacy/age review; no such
collection was introduced here.

### Tester and device configuration

- ADB identity rechecked: SM-A505FN, Android 11. SM-A405FN was not used.
- Play Store account chooser shows only the intended owner/tester Google account;
  no second Google account was listed. No account was switched, added or removed.
- Play Protect certification: device certified (Store Settings > About).
- Store 54.9.11-29 [0] [PR] 1037598933 / code 85491120; active Play services
  26.48.32 (150400-1038320082) / code 264832022. Older system-image versions in
  dumpsys are not the active updates.
- License testing: existing `gorczynski` list enabled, containing the intended
  account; RESPOND_NORMALLY retained. Internal-sharing permission is separate.
- IMPORTANT: regular Internal testing currently selects only the existing
  supervised-test list. The owner's `gorczynski` list is NOT selected there.
  Regular-track access must be authorized/configured and tester opt-in completed
  before installation. This is a confirmed preparation blocker, not proof of the
  cause of APP_NOT_OWNED in internal sharing. No tester list was changed.
- The running IAS installation remains code 72, installer com.android.vending,
  Firebase DEV. A fresh retry still presents the age-check error screen. No age,
  privacy choice, Store data or security setting was overridden or cleared.

### Internal-track artifact preparation and promotion boundary

Live Global Console review: production 17.36/code 72, fully rolled out, updated
11 December 17:19; prior artifacts 17.35/71 and 17.34/70. Regular Internal testing
is active with 17.32-age-test/code 67 from 27 November. All app bundles lists 72 as
the highest uploaded code; searching 73 returns No results. Code 73 is therefore
selected for this LOCAL test candidate; recheck immediately before a future upload.
Internal App Sharing's reused 72 is not a regular-track artifact.

Reproducible local preparation:

```powershell
# From C:\Users\Dom\StudioProjects\Soccer
.\tools\analytics\prepare-global-age-internal-test.ps1 -VersionCode 73 -BaseVersion 17.36
```

The helper builds only `_devGlobalRelease`, using the existing release/upload
keystore and current working-tree Analytics consent changes. An invocation-scoped
Gradle overlay sets code 73, version name `17.36-DEV-AGE-TEST`, visible app label
`Gridline Soccer DEV ONLY`, and manifest metadata `soccer.internal_test_dev_only=true`.
Normal Gradle release configuration remains 17.36 / 72. The overlay rejects any
different Gradle task or environment. FakeAgeSignalsManager/debug test activities
are not part of this release build. Crashlytics mapping/symbol upload tasks are
disabled for local preparation; there is no Play upload command in the helper.
The artifact and sanitized hash/metadata go under ignored
`mobile/build/age-signals-internal-test/73/`.

IMPORTANT LIMIT: a signed bundle with the same registered package CAN be promoted
between tracks in Play Console. Neither a filename, manifest marker, local Gradle
guard nor release name prevents a Console user from promoting it. A technical
guarantee would require a separately registered DEV package, which would change
this ownership test. Consequently keep the artifact local until explicit approval,
use Internal testing only, name the release DEV ONLY / NEVER PROMOTE, restrict
testers, and require an environment/artifact review before every production release.
Do not claim this AAB is technically impossible to publish to production.

### DEV Firebase / signing compatibility

Read-only Firebase Management API confirms Global DEV application registration,
project soccer-dev-1744877837. Its registered certificate list contains ONLY SHA-1
8DA652889D39BF993165895AE478EC9F716AE491 (debug). No SHA-256 is listed.
Normal Google Play App Signing certificate, independently matched against Console:

- SHA-1: 57AC01940E4484557695B37812EAEF838D914771
- SHA-256: 2464D6D435870AEABE876A1F8BB9E916C7AAE1868C86E0FA37DA015163733C58

These Play fingerprints are missing from DEV, as is IAS's different fingerprint.
The local upload certificate is a third certificate; registering only the local
upload/debug certificate does not register Play's installed certificate.
The local DEV google-services JSON also has no OAuth client entries for Global.
This missing client configuration does not explain an Age Signals ownership error:
that service is in Play, not Firebase. It DOES leave certificate-dependent
Firebase/OAuth authentication unverified and is a blocker for claiming full login
compatibility through the regular track. The app uses Firebase's generic OAuth
activity flow; official Firebase setup requires the installed signing SHA-1.

Anonymous/email authentication, Firestore, RTDB, Functions and FCM are not expected
to require this SHA registration by themselves; this is a code/config review, not
a completed on-device integration test of the new Play-signed artifact. Facebook's
native SDK also requires the installed signing key hash in its Facebook app. Normal
Play signing matches production's certificate and the same Facebook app ID, but
the Facebook dashboard key-hash list was not independently audited here. No App
Check SDK dependency was found in the application. Do not claim every external
integration has been physically verified.

No Firebase certificate/provider, IAM, tester enrollment, campaign, production
data, release track or backend configuration was changed. Additional configuration
and upload/release remain subject to owner approval.

### After approval: regular-track test and support evidence

1. Recheck code 73 availability and exact AAB hash/environment; obtain approval
   for Internal testing release and the required tester/DEV certificate changes.
2. Add only the intended account list to regular Internal testing and complete the
   opt-in with that same account. Do not assume License testing enrolls it.
3. Configure the normal Play installed fingerprints for Global DEV and refresh
   the Firebase client config as needed, then rebuild/reverify the candidate if
   packaged configuration changes. Do not modify PROD Firebase or production tracks.
4. Because IAS uses a different signing key, switching to the normal-track key
   may require uninstalling the disposable Global DEV installation. Ask for the
   specific data-loss approval then; do not remove production apps or BD test data.
5. Install from regular Google Play testing on SM-A505FN. Verify installed code,
   signing certificate, com.android.vending and packaged Firebase DEV resources.
6. Observe applicable-features success/failure, sharing-access success/failure,
   and only then permitted signals. The owner makes actual age/consent decisions.
   Never write raw age results, installId, account identifiers or advertising IDs
   to logs, Analytics, support drafts or git.
7. If successful, complete the fresh/upgrade/deny/grant/NOT_REQUIRED/restart/
   offline/privacy-settings Analytics matrix and gameplay/login/FCM/tournament
   tests already defined above. Distinguish DebugView event delivery, GA4
   attribution and actual Ads attribution. This DEV install is not an Ads conversion.
8. If -9 persists, prepare a support request with subject `Play Age Signals API:
   APP_NOT_OWNED from getApplicableAgeFeatures on licensed Google Play tester`.
   Include package, SDK 0.0.6, Android 11, Store/services versions, exact test-track
   artifact/version, sanitized callback/error and timestamps, certified-device and
   license/tester-enrollment evidence. State that service binding succeeds and
   ask whether that method applies the license-tester entitlement consistently.
   Clearly distinguish IAS and regular-track reproductions. Do not send a report
   automatically or attach an unreviewed full bugreport/logcat.

Current references: official Age Signals testing/release notes and request flow,
Play application licensing and internal testing guides (links requested above),
https://firebase.google.com/docs/auth/android/google-signin and
https://firebase.google.com/docs/auth/android/microsoft-oauth (generic OAuth SHA setup).

Additional read-only compatibility checks: Firebase Auth's DEV Google and Facebook
provider configurations both returned enabled=true. DEV API-key metadata was read
without retrieving/printing key material: no Android package/certificate allowlist
or other client restriction is configured; Firebase Auth, Secure Token, Firestore,
RTDB, installation and FCM registration services are among its API targets. No key
restriction was loosened. Thus the missing Play certificate in the Firebase Android
app registration remains the identified certificate-dependent configuration gap,
not an observed API-key fingerprint rejection. All provider flows still require
physical verification after the real age gate succeeds.

Code 73 remains available only as of this preparation. Once uploaded, it is consumed
for this package even if used only for Internal testing. A later PROD artifact must
use its own new code and PROD Firebase configuration, never promote this DEV AAB.
Regular-track enrollment/opt-in on the phone has not been completed: the account is
not selected in the current Internal track configuration. A read-only attempt to
open the opt-in page timed out; no Join action or terms acceptance occurred.
The IAS live API retry at 20:30:02 Warsaw still returned
OnGetApplicableAgeFeaturesCallback.onError(-9). This is a real SDK failure, not a
fake-manager result. No production error count can be inferred from this DEV result.

### Completed local artifact verification

Build finished successfully on 12 December at 20:38 Warsaw in 11m 26s:

`mobile/build/age-signals-internal-test/73/GLOBAL-DEV-ONLY-17.36-DEV-AGE-TEST-code73.aab`

- SHA-256: `6A2C50B6BBF067137870EF4727B1ABD957EB3FE38926A871038E1CA33EE3DB63`.
- Source baseline b45504e03ad0f2b69bd1add95b5da5324030d54d plus the current
  uncommitted consent fix. This is not a reproducible clean-commit release yet.
- JAR signature verification passed with the existing upload certificate
  SHA-256 88A8EC9F05A763A73AC089836A8B1A4AFC3A7966444E607CE87210ED7D027A2F.
  Standard self-signed/no-timestamp certificate warnings were present. Google Play
  signs installed APKs with its different app-signing certificate.
- Bundletool 1.18.3 validation passed (exit 0). Initial validator execution using
  all cached jars hit Guava/protobuf classpath conflicts; selecting JRE Guava and
  full protobuf before Android/lite libraries resolved the tooling problem without
  changing the artifact. Do not misreport those host-tool errors as AAB defects.
- Manifest dumped from the actual AAB confirms package piotr_gorczynski.soccer2,
  versionCode 73, versionName 17.36-DEV-AGE-TEST, literal label Gridline Soccer DEV
  ONLY and internal-test metadata. No debuggable flag or AgeSignalsTestActivity.
- Actual AAB resource dump confirms project_id soccer-dev-1744877837,
  firebase_database_url https://soccer-dev-1744877837-default-rtdb.firebaseio.com
  and the registered Global DEV Firebase app ID. No tokens/API keys were printed.
- Generated BuildConfig confirms _devGlobal / environment _dev / market global,
  DEBUG=false and Google's sample ad unit. src/release uses the real Age client.
- Crashlytics mapping upload was explicitly SKIPPED. No artifact was uploaded to
  Google Play and no Android release, backend function or production data changed.
- The helper's early guards were exercised: code 72 is rejected, and an incorrect
  base version is rejected before Gradle runs. PowerShell syntax and git diff
  whitespace checks passed. Normal mobile/app/build.gradle remains 17.36/code 72.

Approval handoff: the bundle is locally ready, but full Global live verification
and release readiness remain blocked. Before approving distribution, review
selection of only the intended adult tester list for this DEV test (the current
supervised-test list must not inadvertently receive this new build), the missing
DEV Play certificate configuration, and the same-package promotion limitation.
Do not delete the supervised tester group or alter Family Link. No account data
deletion approval is assumed for switching installation signatures.

## 13 December — approved Internal testing distribution

The owner explicitly approved DEV Play certificate registration, restriction to
the gorczynski tester list, and publication ONLY to the regular Internal track.

- The first SHA-1 create request returned HTTP 404 `OAuth Brand not provisioned`,
  but the fingerprint itself had been persisted. A read-after-error verified this
  partial outcome; no duplicate, rollback, credential deletion or PROD change was
  attempted. The pre-existing debug fingerprint also has a Console conflict warning.
  OAuth client auto-provisioning is not proven healthy by fingerprint registration.
- On continuation, the helper skipped the already registered normal Play SHA-1,
  added normal Play SHA-256, and verified BOTH through the Firebase Management API.
  No IAS/upload certificate was substituted for the installed Play certificate.
- Refreshed DEV google-services configuration was semantically unchanged; no
  rebuild was needed. Google/Facebook provider sign-in still requires a physical
  test after the real age gate succeeds; no OAuth branding setup was performed.
- After reloading Console, regular Internal testing selects only gorczynski (one
  intended adult account). Supervised-test/testers/Wall lists are unchecked; groups
  and their members were not deleted. Licence testing and Family Link were unchanged.
- Rechecked Global artifact catalog before upload: highest existing code 72.
  Uploaded the verified 73 AAB with SHA-256
  6A2C50B6BBF067137870EF4727B1ABD957EB3FE38926A871038E1CA33EE3DB63.
- Published regular Internal testing release `73 DEV ONLY - NEVER PROMOTE - Age
  Signals`, release ID 3, track 4701642469766990532. Console confirmed `Available
  to internal testers`, one version code, released 13 December 10:05 Warsaw.
  No prior code 67 bundle is included. Only warning: native debug symbols were
  not uploaded. Java ReTrace mapping is attached to the AAB in Play.
- On the opt-in page, the browser's default admin account was not eligible. Viewing
  the same page with the intended Gmail account (authuser=1) confirms `You're a
  tester`. No new agreement, sign-out or account creation was required. This is
  distinct from the phone, where only that one Google account was observed.
- The SM-A505FN Store page now identifies the app as the internal-test beta.
  Its installed package is still IAS code 72, with the IAS signing certificate.
  Presence of a beta badge alone does not prove installation of code 73. The
  regular Play install and live API/Analytics matrix are still pending.

The previous tool session was interrupted by an automatic approval-review usage
limit while reading saved tester settings; continuation rechecked the persisted
state instead of blindly repeating mutations. No backend deployment or production
release/settings/data modification occurred.

## 13 December — regular Play installation and live Age Signals success

The owner explicitly approved removal of only Global DEV and its local test data
on SM-A505FN, followed by installation of code 73 through regular Internal testing.

- Rechecked device model/serial before acting. Both phones were connected; every
  ADB command explicitly targeted SM-A505FN. SM-A405FN was not used.
- Pulled the existing Global APK and confirmed IAS code 72, DEV Firebase resources
  and IAS SHA-256 08ABE8DF... before removal. Uninstalled ONLY
  piotr_gorczynski.soccer2 on SM-A505FN. No Firebase Auth account/server record was
  deleted and neither BD data nor other devices/apps were removed.
- Store's app details showed 17.36-DEV-AGE-TEST, updated 13 December, with the
  internal-tester banner before installation. Used normal Store Install on that
  phone, not an ADB-installed APK or Internal App Sharing link.
- Verified the installed package through ADB and a fresh APK pull: code 73,
  versionName 17.36-DEV-AGE-TEST, installerPackageName=com.android.vending, visible
  label Gridline Soccer DEV ONLY, normal Play App Signing SHA-256
  2464D6D435870AEABE876A1F8BB9E916C7AAE1868C86E0FA37DA015163733C58.
  Actual installed resources resolve to soccer-dev-1744877837 and DEV RTDB/storage;
  no TEST/PROD project resource was observed in the inspected configuration.
- First launch showed language selection. Selected English (an ordinary reversible
  preference already authorized for autonomous testing), not an age/consent choice.
- At 10:14:06 Warsaw, live SDK logs confirmed service binding and
  OnGetApplicableAgeFeaturesCallback.onCompleteGetApplicableAgeFeatures, followed
  by OnCheckAgeSignalsCallback.onCompleteCheckAgeSignals. The release factory uses
  the real manager; no fake scenario/activity was enabled or packaged. Since this
  client calls checkAgeSignals only after SHARED access, the real access flow reached
  that branch. No raw age bounds/source/approval/installId were recorded or exported.
- The application displayed its neutral local declaration with all choices
  unchecked and Continue disabled. The assistant did not select an age. The owner
  was asked to choose their truthful band and continue, then pause before UMP choice.
- Before that local choice, inspected process logs contained one features success,
  one signals success, zero features APP_NOT_OWNED errors, zero application
  Analytics-initialization authorization markers and zero collection=true markers.
  This is scoped local evidence, not proof of network silence or an Ads attribution
  test. The complete consent/DebugView/functional matrix remains pending.

Result: regular Internal testing resolved the observed ownership blocker for this
specific device/account/install. The previous IAS failure remains reproducible
historical evidence; the precise private Play entitlement reason is not established.
Do not claim that Firebase certificate changes caused the Age Signals success or
that every production installation is protected from -9.

Temporary diagnostic state for the next consent phase: debug.firebase.analytics.app
was changed from .none. to the Global package, log.tag.FA from empty to VERBOSE;
FA-SVC was already VERBOSE and remains so. These flags target the verified DEV
installation. Restore .none./empty/VERBOSE after testing. No network settings were
changed. No Google Ads click or production conversion was generated.

### Global code 73 — after local declaration, before the first UMP choice

The owner reported selecting their truthful local age band and pressing Continue.
Read-only device inspection confirmed code 73/DEV still installed and MenuActivity
hosting the real UMP form. Screenshot showed Consent / Do not consent / Manage
options; its WebView was not represented by the UIAutomator accessibility text.
No button was selected by the assistant. UMP form loading around 10:24:32 is not
itself a granted or denied decision.

Before a UMP choice, a scoped process-log inspection showed zero application
Analytics authorization markers, zero collection=true markers, zero automatic
first_open logging markers and zero Setting consent messages. No APP_NOT_OWNED
marker occurred in that inspected window. DEV DebugView (property 503027670,
Firebase project soccer-dev-1744877837) displayed Waiting for debug events / no
development devices logging events in the last 30 minutes. This bounded observation
does not prove network silence or rule out reporting delay. Do not equate missing
SDK consent log messages with an independently observed four-purpose DENIED state.

The owner was asked to press Do not consent for the fresh-denial scenario, then
report completion. Denial persistence, gameplay under denial, subsequent privacy
settings grant/withdrawal and post-consent events have NOT yet been verified for
this Global installation. No consent preference or actual age was overridden.


### Global code 73 — denial, grant and gameplay verification (13 December)

Physical SM-A505FN, regular Play Internal testing, verified DEV Firebase:
- Owner selected the local age band and denied UMP at 10:46 Warsaw. Analytics SDK
  initialization followed the resolved decision, but collection remained disabled.
  API analytics_storage/ad_storage and ad_user_data were denied; _npa=1.
- Force-stop/restart at 10:47 preserved denial. Real Age Signals features and
  signals callbacks succeeded. Menu and two local game moves worked. The game
  was left unfinished; no completed-game/win claim applies to this denial test.
  DEV DebugView showed zero events in the bounded observation window.
- Owner granted consent through Settings at 10:52. SDK storage purposes and
  ad_user_data became granted, _npa=0 and measurement enabled. No preference was
  rewritten by automation.
- DEV DebugView on Samsung SM-A505FN confirmed automatic first_open (1),
  session_start and screen_view. first_open appeared after grant, but its event
  timestamp was 10:46:41, near SDK initialization during denial. Observation time
  and event timestamp differ; this does not establish a pre-grant upload. No
  reserved event was recreated and no advertising identifier reconstructed.
  Event details confirmed app_environment=_dev and app_build_type=release.
- A normal local two-player game ended in Player 1 victory at 10:56:48.
  DEV DebugView confirmed first_game_completed (1), first_win (1) and the legacy
  first_game_win (1). A Google sample interstitial was closed without clicking
  its advertising content. No production conversion or artificial ad click.
- Restart at 10:58 again passed real Age Signals, authorized Analytics and kept
  collection enabled with ad_user_data granted. This confirms grant persistence
  locally; it does not verify Google Ads attribution or Play acquisition source.

Anonymous login is in progress. Terms, login_success/FCM verification, withdrawal
and the remaining matrix must not be reported as completed yet. Diagnostic flags
remain enabled temporarily for the next event checks and must be restored.


### Global code 73 — anonymous authentication and FCM verified

After the owner accepted Terms, the assistant confirmed the suggested test nickname
Player4S4D5S. DEV DebugView on the physical Samsung confirmed login_success (1),
event time 11:21:01 Warsaw, and has_nickname=true. A read-only Firestore query in
soccer-dev-1744877837 confirmed the profile exists, Terms acceptance fields exist,
a usable FCM registration is stored and no fcmErrorType is present. No registration
identifier/token was printed. Client logs also confirmed FCM registration completion
and presence restoration. These checks do not confirm notification device delivery.
Settings privacy form was reopened for an owner-selected withdrawal test; that
subsequent withdrawal is pending and must not yet be reported as verified.


### Global code 73 — withdrawal and restart verified (13 December, 13:35–13:37 Warsaw)

Owner pressed Do not consent in Settings. UMP stored 2224. SDK then recorded
collection=false, API analytics_storage=denied, ad_storage=denied,
ad_user_data=denied and non_personalized_ads (_npa)=1 (personalization disabled).
After force-stop/restart, real features/signals callbacks succeeded again, the
same denied states and collection=false were reapplied, and the menu retained
Player4S4D5S. No collection=true application marker occurred in that new process.
A local game could be opened and left through the normal confirmation; SDK logs
included measurement-disabled messages. No completed-game claim applies to this
short test. This is local SDK evidence, not a network capture or independently
confirmed absence of received events in DebugView for the withdrawal window.
Temporary Analytics debug-app flag was restored to .none., FA verbosity cleared,
and the pre-existing FA-SVC=VERBOSE retained. Network settings were not changed.

Remaining physical coverage gaps: NOT_REQUIRED in the actual regional context,
Global consent-resolution network failure, retained-state upgrade from a previous
production-equivalent DEV build, other age/parental scenarios, live provider login,
and a complete eligible tournament registration. Genuine acquisition/Google Ads
attribution remains a post-release test; DEV sideload/Internal testing events do
not establish Ads-attributed conversions. No backend deployment was performed.


## Release 17.37 follow-up verification — 13 December 2026

### Additional physical scenario (Global only, SM-A505FN)
- Verified installed code 73 and DEV label before testing. Preserved the owner's
  actual age, denied consent, anonymous account and all application data.
- Temporarily disabled Wi-Fi and mobile data, force-stopped and relaunched.
- Real Age Signals features and signals callbacks succeeded; current UMP refresh
  started and failed. Zero consent-refresh-success and zero collection=true
  markers appeared in the inspected process. Menu and the saved nickname remained
  usable. Existing declined consent was not replaced or granted.
- Restored the original Wi-Fi=1/mobile-data=1 settings in a finally block.
- Opened DEV Midnight Madness Cup Join; real RegulationActivity rendered. Acceptance
  was left to the owner. Tournament completion remains pending until verified.

### Outstanding scenarios and concrete limitations
| Scenario | Evidence / limitation |
| --- | --- |
| Upgrade with retained auth/settings/age/consent | Automated stored-consent/restart tests exist. No physical production-equivalent upgrade passed in this task. Installed Global code 73 is Play-signed; local APK uses a different signer. Do not uninstall or claim an in-place upgrade. A newly approved Internal testing bundle is required. |
| Genuine regional UMP NOT_REQUIRED | Current device in Poland receives REQUIRED/OBTAINED. Automated NOT_REQUIRED tests cover storage-only fallback, prior rejection and no implicit advertiser-purpose grant. A simulated response is not a genuine regional response. |
| Age/parental matrix | Real adult-device features/signals callbacks passed. Unit tests cover mandatory refusal/verification, under-13, teens, parent pending/declined/approved, SDK failures and timeouts. These are mocks, not live parental verification. Actual child/parent accounts and owner interaction remain required. |
| External authentication | Anonymous login and FCM passed physically. Google/Facebook/Email success and certificate-dependent provider flows remain unverified. Do not discard the anonymous account to test providers; link/sign-in requires an owner-selected test account. |
| DEV tournament registration | Regulation displayed; waiting for owner acceptance, then verify participant record/UI. No production data was changed. |
| Google Ads attribution | Not verified. No artificial clicks/conversions or reconstruction of denied identifiers. |

CLI read-only DEV lookup encountered expired admin credentials; the other stored
account lacked Firestore permission. No permissions were expanded or backend/data
changes made to work around this limitation. Earlier FCM profile verification
remains the evidence for that already-passed scenario.

### Release environment safety
Official reference: https://developer.android.com/google/play/release-audience-restriction
DEV and TEST source-set manifests now declare INTERNAL_TESTING directly under
application with an empty value. PROD does not inherit these environment source
sets. It restricts new builds to Internal testing/Internal App Sharing, excluding
Closed/Open testing and Production. Do not use DEV/TEST for existing Closed testing
workflows; use an explicitly reviewed production-environment artifact instead.
The already-uploaded Global code 73 predates this metadata: labels alone do NOT
prevent promotion. It remains DEV ONLY / NEVER PROMOTE and cannot be retrofitted.

### Genuine production acquisition verification after approval/publication
1. Record each market's actual rollout time/version and keep pre-change cohorts
   separate in CAMPAIGN_MONITORING. Exclude DEV, TEST and debug devices.
2. Use genuine Play acquisitions; do not generate advertising clicks. Check allowed
   consent states, automatic first_open/firebase_campaign and permitted identifiers.
3. Inspect first-user acquisition separately from session source; compare
   first_game_completed, first_win, login_success and tournament_join_success.
4. Check GA4 processing and BigQuery daily export completeness before concluding
   absence. Separately inspect Google Ads attributed conversions/import eligibility
   and its reporting delays; raw event counts are not attributed conversions.
5. Denied/age-restricted cohorts may remain unidentifiable. Never recreate reserved
   events, replay historical conversions or reconstruct denied identifiers.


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
