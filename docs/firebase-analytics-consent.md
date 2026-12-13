# Firebase Analytics consent lifecycle — Global and Bangladesh

## Final physical checkpoint — 13 December 2026 evening

Bangladesh DEV72→74 local debug migration on SM-A505FN retained owner-granted
UMP1114, English, personalization preference, email account PlayerAK7VSF and both
persisted Measurement enable flags=true. Fixture initially created on74, retained
through a supported debug downgrade to historical-source72, then upgraded to74;
both APKs use Firebase DEV and the same debug signature. Not a Play upgrade.
New process: UMP callback21:16:55.025 → authorization55.026 → consent-applied55.032
→ SDK initialization55.505. SDK observed granted analytics/ad storage and ad user
data. UMP1114 grants the first three ad purposes; analytics digit4 is not configured,
so analytics uses the existing accepted TCF fallback, never digit4 as permission.
Offline enabled-state startup had no authorization/initialization; offline UI dump
was unreliable. Restored online startup/FCM passed. All network/diagnostic changes
restored. Normal BD Facebook, Google and Email/BD Terms passed, with FCM registration.

Global enabled-state upgrade plus age gating remains automated, not a physical
combined migration. Earlier Global live Play upgrade preserved denied consent and
real age flow. Genuine regional NOT_REQUIRED and parental/mandatory-sharing cases
remain unobserved, distinct from official simulations. No Ads attribution proof.
Full current recommendation/evidence: RELEASE_17.37_FINAL_VERIFICATION.md; earlier
dated entries below are historical checkpoints, not the current release status.

Implementation review: 11 December 2026. Supersedes the earlier eager BD
Measurement startup. The historical October device result below is not validation
of this new lifecycle or a Bangladesh-region attribution test.

## Firebase initialization versus Analytics collection

Both flavours now default firebase_analytics_collection_enabled to false and
remove only AnalyticsConnectorRegistrar from ComponentDiscoveryService. The
FirebaseInitProvider and registrars for required services remain. Auth, Firestore,
RTDB, Functions and FCM are not disabled or delayed by this gate.

AnalyticsRuntime uses the existing lazy Global instance mechanism for both
flavours. No application Analytics instance is requested until a successful UMP
callback in the current process and the existing age policy permits it. Saved UMP
choices are not erased; on restart they must be refreshed before the application
starts collecting again. The manifest also protects a fresh install. Removal of
the eager connector matters for upgrades with a previously persisted enabled flag.
This does not prove that every SDK automatic event is deferred identically on every
Play Services version; fresh-install/upgrade device checks remain a release gate.

SoccerApp applies restrictions at process startup. Successful consent-info refresh,
form dismissal and privacy-options completion mark the process as having fresh
consent information and apply the policy. A failed network refresh does not mark
it ready or change the stored UMP decision. Existing bounded retries and offline
menu/gameplay continuation are retained. First custom events before collection is
allowed are dropped; nothing is queued or replayed by application code.

When a resolved decision is available, setConsent runs before enabling collection.
Build metadata and permitted identity synchronization also run before enabling
collection. This preserves first_open/app-environment diagnostics where the SDK
emits automatic events. Withdrawal disables collection before updating consent and
refreshes cached AnalyticsManager references. There is no resetAnalyticsData,
reserved-event recreation, referrer replay or identifier reconstruction.

## Four-purpose policy

All four SDK defaults remain denied. Global's existing age/Play-access restrictions
have priority: unresolved access, under 13, and ages 13–17 do not initialize optional
Analytics or request UMP. If an instance already exists, collection is disabled,
identity cleared and all four purposes denied. BD keeps its existing age scope;
this change neither collects age nor changes tournament eligibility.

The supported UMP_consentModeValues string is read according to Google's documented
order: ad_storage, ad_user_data, ad_personalization, analytics_storage. UMP remains
the source of purpose decisions; the app never writes this preference or TCF data.

| State/value | Application treatment |
| --- | --- |
| 1: explicit grant | Apply granted for that purpose after fresh, resolved UMP information |
| 2: explicit denial | Apply denied; never replace it with a regional fallback |
| 0: not ready | Denied for this update; Analytics cannot start when its purpose is not ready |
| 3: not applicable / 4: not configured / missing | Not an advertiser grant; retain SDK denied defaults or a stored explicit advertiser decision |
| Malformed nonempty value | Fail closed |
| UNKNOWN / REQUIRED | No permission to start collection, regardless of stale accepted TCF values |

For ANALYTICS_STORAGE and AD_STORAGE only, when UMP does not supply a configured
purpose, retain existing explicit TCF choices (legacy purpose 1 for Analytics,
legacy purpose 4 for ad storage). This compatibility fallback is not a statement
that purpose 4 defines ad storage; configured UMP purpose values now take precedence.
With no purpose evidence, OBTAINED does not grant storage. NOT_REQUIRED retains the
existing storage-only regional fallback; it never grants AD_USER_DATA or
AD_PERSONALIZATION. Existing explicit rejections take precedence. Review regional
policy separately before expanding any grant.

AD_USER_DATA and AD_PERSONALIZATION are set only from supported UMP explicit
purpose evidence. Missing/not-applicable/not-configured advertiser values are omitted
from setConsent, preserving stored explicit decisions and denied defaults. This is
intentional: NOT_REQUIRED is not consent to advertiser data or personalization.
The application's personalised-ads preference no longer treats a bare resolved
UMP status as a personalization grant. Existing explicit purpose choices remain.
Analytics collection does not require personalized ads: e.g. analytics grant plus
advertiser denials collects Analytics while preserving those advertiser denials.

## Live configuration checked read-only on 11 December 2026

- AdMob: the published GDPR message includes both Global and BD packages.
  Owner account: Consent mode for advertising purposes ON; analytics purposes
  OFF. No account setting or message was modified. The compatibility Analytics
  fallback is therefore still needed; the code does not silently enable this setting.
- UMP 3.2.0 and Firebase Analytics 23.2.0 are already present. No dependency upgrade.
- GA4 property 503154947: Global stream 12096448577 and BD stream 15866019828 match
  their packages and Firebase app IDs in the PROD google-services configuration.
- The property is linked to Ads customer 6159481090. Account-level ads-personalization
  linkage is not an individual user's consent and is never used as one.
- Both apps' first_win, login_success and tournament_join_success imports are enabled
  Secondary / Every / 90-day click window, excluded from account-level goals.
  first_open imports are Secondary / One / 30 days. No conversion configuration changed.
- BD first_win action 7913330128 resolves to the correct BD package, PROD Firebase
  project and event first_win, data-driven attribution, 90-day post-install window.
  It is Active; the UI shows last recorded conversion 7 December, 13:00 account time.
  Account-wide All conversions shows one BD first_win for 4–10 December. This does
  not prove attribution to the currently active BD campaign (its export showed zero),
  and cannot be an effect of this unshipped code. Do not mix campaign/account totals.

## Automated verification for this implementation

- Global: 112 tests discovered, 94 passed, 18 flavour-specific skips, zero failures/errors.
- Bangladesh: 112 discovered, 107 passed, 5 flavour-specific skips, zero failures/errors.
- Coverage includes consent lifecycle, runtime gating, identity, network retry,
  Analytics producers, anonymous Auth callbacks, FCM presence/registration, pending
  tournament onboarding and first-win gameplay/prompt rules.
- DEV Global and Bangladesh debug APK assembly passed. Version remains 17.36/72.
- An initial broader run exposed five failures in an old Auth test fixture which
  constructed AnalyticsManager without a valid/authorized Analytics context. The
  fixture now explicitly injects authorized Analytics; runtime denial is separately
  tested. No Auth implementation was changed. The repeated suite above passed.
- This is not a full-repository test-suite pass or a physical-device certification.

## Remaining attribution boundary

Physical DEV follow-up on 12 December: SM-A505FN BD confirmed grant (UMP 1114),
all-purpose effective denial after manual withdrawal (UMP 2224 with explicit TCF
denial), restart persistence, offline fail-closed/recovery, functional local
gameplay and anonymous onboarding with saved Terms/nickname/FCM. DEV DebugView
received first_game_completed, first_win and login_success. Denied consent was
preserved at test end. Global sideload is blocked by Play Age Signals -9
APP_NOT_OWNED, without an age override. These partial results do not close fresh
automatic first_open, NOT_REQUIRED, upgrade or genuine Ads attribution checks.
See the dated verification document for exact evidence and limitations.

Outside UMP's GDPR scope there may be no explicit advertiser-purpose source. Those
purposes stay restricted; this implementation does not invent a marketing consent
or automatically grant them to raise Ads conversions. Full BD conversion attribution
therefore remains to be demonstrated on prospective legitimately permitted traffic.
Delaying collection alone is not evidence that Play install-referrer attribution
will survive every denied/offline/upgrade sequence.

See [the verification procedure](ANALYTICS_ATTRIBUTION_VERIFICATION_2026-12-11.md).
Automated tests mock SDK calls and do not certify automatic first_open,
firebase_campaign, Play distribution, device identifiers or Ads delivery.

## Real-device verification — PASS (2026-10-11)

User-reported verification on `piotr_gorczynski.soccer2.bd`, after enabling
**Consent mode for advertising purposes** in AdMob:

| Action | ANALYTICS_STORAGE | AD_STORAGE | AD_USER_DATA | AD_PERSONALIZATION | `_npa` |
| --- | --- | --- | --- | --- | --- |
| Reject all | DENIED | DENIED | DENIED | DENIED | 1 |
| Accept all | GRANTED | GRANTED | GRANTED | GRANTED | 0 |
| Withdraw consent | DENIED | DENIED | DENIED | DENIED | 1 |

- [x] Full Reject -> Accept -> Withdraw lifecycle verified on a real device.
- [x] All four effective consent signals transition correctly.
- [x] `_npa` transitions 1 -> 0 -> 1.
- [x] UMP explicitly updates Firebase for AD_STORAGE, AD_USER_DATA and
  AD_PERSONALIZATION; ConsentUtils updates ANALYTICS_STORAGE / AD_STORAGE.

This closes the previously open advertiser-consent verification for the tested
Bangladesh flow. It does not claim additional fresh-install, restart, region,
or Global-flavor device coverage. Automated consent/startup regression tests
passed 20/20 across `_devGlobalDebug` and `_devBangladeshDebug`.


## Official references (reviewed 11 December 2026)

- https://firebase.google.com/docs/analytics/android/configure-data-collection
- https://firebase.google.com/docs/reference/android/com/google/firebase/analytics/FirebaseAnalytics
- https://developers.google.com/admob/android/privacy/consent-mode
- https://developers.google.com/admob/android/privacy
- https://developers.google.com/funding-choices/fc-sdks
- https://support.google.com/analytics/answer/13802165
- https://support.google.com/analytics/answer/7029846
- https://support.google.com/google-ads/answer/2544985
- https://cloud.google.com/docs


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
