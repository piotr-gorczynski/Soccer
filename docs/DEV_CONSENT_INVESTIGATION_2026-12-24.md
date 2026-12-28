# DEV consent investigation — 24 December 2026

**27 December follow-up:** [isolated BD Everywhere prototype and SDK results](BD_UMP_EVERYWHERE_DEV_2026-12-27.md).
The form was prepared for a separate DEV-only AdMob App ID; production/Global
settings remain unchanged. Importantly, Google's SDK team describes non-EEA debug
geography as suppressing messaging: the G/G/D/D tests below verify the debug
NOT_REQUIRED path, not genuine Bangladesh delivery or failure of Everywhere.
First-page refusal delivery passed after propagation. A later same-day test via
verified BD-IP VPN (geography0) also passed fresh delivery and four-signal consent
handling; see the linked report. Bengali support, physical local-country traffic
and production advertising attribution remain limitations.

## Status and scope

Controlled investigation on **SM-A505FN, Android 11**, DEV only, source version
17.40 / 17.40-BD (78). No production data/configuration writes, Ads changes,
backend deployments, Play uploads or release publication. SM-A405FN was not used.
The Bangladesh experiment continues. Successful measurement is not a substitute
for a genuinely played tournament, eligible winner and completed payout.

**Checkpoint:** Bangladesh physical matrix completed for the scenarios below.
Global adult comparison completed on 26 December after the owner confirmed 18+.
Actual SDK logs reproduce the same non-EEA consent split and cached-grant offline
startup in both flavours. Restricted-age coverage remains automated/simulated,
not a new live parental-account verification.

## Isolation and method

- Both normal DEV APKs built successfully. Generated Google-services resources
  point to `soccer-dev-1744877837` (project number491861032786), with distinct
  Global and BD Firebase App IDs. No production app was installed or overwritten:
  neither game package was installed when this investigation began.
- Global retained some data from an older uninstalled DEV build. That preliminary
  returning-user observation is not labelled a fresh install. Its data was then
  cleared to create a genuinely fresh Global DEV fixture.
- For controlled regions, temporary local DEV-only APKs wrap the **normal
  SoccerApp.requestConsent path** with official UMP ConsentDebugSettings. Only
  debug geography and diagnostic snapshots are added. No UMP/TCF consent value is
  written or fabricated. Actual forms/SDK callbacks make the decisions.
- The adapter uses the existing UMP3.2.0 supported EEA=1 and NOT_EEA=2 test values.
  The latest reference deprecates NOT_EEA in favour of OTHER=4; the exact value
  used in these observations is recorded, not silently called a country test.
- **Non-EEA is simulated, not an actual Bangladesh IP, Play account, locale or
  jurisdiction verification.** The initial unforced BD request returned EEA
  `gdprApplies=1`; it is not Bangladesh-region evidence.
- Instrumented APKs were archived only under ignored `mobile/build/consent-probe`.
  Temporary SoccerApp/debug manifest edits were restored **byte-for-byte** after
  building. No production fix is implemented. Normal APKs are separately archived.
- Actual app-process `FA` verbose logs establish SDK storage/DMA consent updates.
  `_npa=1/0` and the SDK manifest personalization message establish personalization,
  independently of the application's `personalised_ads` checkbox calculation.
  Only whitelisted consent preferences are inspected for corroboration; SDK
  internal preference encodings are not treated as a supported public API.
- Network was disabled briefly and restored: Wi-Fi enabled, mobile data enabled,
  airplane mode unchanged/off. No raw installation/ad IDs, FCM tokens or account
  credentials are included here. At the final26 December checkpoint, diagnostic flags were
  restored: FA empty, FA-SVC VERBOSE (pre-existing), debug Analytics app .none.
  Network verified Wi-Fi1/data1/airplane0. Normal DEV APK output files were restored
  from the archived baseline. The phone was restored in place to the normal Global
  DEV APK, preserving the owner's18+ declaration and final explicit refusal;
  Measurement remained disabled and all four signals denied. BD APK was uninstalled with
  test data retained because the existing two-flavour guard prevents coexistence.

## AdMob configuration verified live, without changes

Correct publisher account **pub-9113152787055223**. The initially selected
admin account was a different empty publisher account; it was not used as evidence
about this application's setup.

| Setting | Observed value |
| --- | --- |
| Published message |Soccer 2 GDPR Consent, English, Published|
| Assigned applications |Global `piotr_gorczynski.soccer2` and BD `piotr_gorczynski.soccer2.bd`, both selected|
| Global AdMob App ID |`ca-app-pub-9113152787055223~3266191463`|
| BD AdMob App ID |`ca-app-pub-9113152787055223~6764582760`|
| Consent mode for advertising purposes |ON|
| Consent mode for analytics purposes |OFF|
| Geographic targeting |**Countries subject to GDPR (EEA, UK and Switzerland)**|
| Everywhere |Available option, **not selected**|
| User choice buttons |Consent ON, Manage options ON, Do not consent ON|

The published message, both app assignments and targeting were inspected; no
checkbox/radio setting was changed and Publish changes was not pressed.

UMP3.2.0 meets Google's consent-mode minimum3.2.0. Firebase Analytics23.2.0 is
present. Firebase initializes independently before UMP; the application-owned
Analytics instance is gated separately. Analytics purpose is not configured in
UMP, hence the fourth digit4 in1114/2224/3334. Existing accepted/refused TCF
storage fallback determines Analytics in the tested EEA flow.

## Observed four-signal matrix

G=granted, D=denied. Column order differs from UMP's encoded digit order:
Analytics, ad storage, ad-user-data, personalization.

| Bangladesh DEV scenario | analytics_storage | ad_storage | ad_user_data | ad_personalization | Evidence |
| --- | --- | --- | --- | --- | --- |
| Fresh, before language/consent resolution |No SDK collection initialized|No grant|No grant|No grant|No Measurement prefs/authorization; defaults denied|
| EEA explicit Do not consent |D|D|D|D|UMP2224; SDK API storage denied, DMA denied, `_npa=1`, collection=false|
| Accept through privacy settings |G|G|G|G|UMP1114; SDK API storage granted, DMA granted, `_npa=0`, collection=true|
| Return/restart after acceptance |G|G|G|G|Fresh UMP callback precedes app authorization and SDK initialization|
| Network failure after previous grant |Persisted G|Persisted G|Persisted G|Persisted G|**Unexpected SDK initialization despite app gate**; see below|
| Fresh simulated non-EEA NOT_REQUIRED |G|G|D|D|UMP3334/status1/gdpr0; SDK API grants storage, manifest DMA/personalization denied|
| Restart fresh non-EEA fixture |G|G|D|D|Same SDK states; no form|
| Accepted EEA → simulated non-EEA, returning user |G|G|D|D|UMP3334; UMP/SDK API sets advertiser denial, app regrants only storage|
| Acceptance → withdrawal through privacy form |D|D|D|D|UMP2224; collection=false before app storage update, DMA denied, `_npa=1`|
| Restart after withdrawal |D|D|D|D|SDK/UMP denial preserved|
| Withdrawn EEA → simulated non-EEA |D|D|D|D|UMP3334/gdpr0; retained explicit TCF000... prevents storage fallback grant; SDK DMA denied|

Global preliminary returning installation, before clearing its old DEV data,
was not counted as fresh. The subsequent fresh fixture had no Measurement
preferences before the owner's age declaration. On 26 December the owner
confirmed 18+; the following actual SDK observations completed the adult comparison.

| Global DEV scenario (26 December) | analytics_storage | ad_storage | ad_user_data | ad_personalization |
| --- | --- | --- | --- | --- |
| Fresh simulated non-EEA NOT_REQUIRED, 10:24:25 |G|G|D|D|
| Non-EEA restart, 10:24:46 |G|G|D|D|
| EEA form accepted, 10:25:31 |G|G|G|G|
| Offline refresh after acceptance, 10:25:55–56 |Persisted G|Persisted G|Persisted G|Persisted G|
| Online accepted restart, 10:26:22–23 |G|G|G|G|
| Privacy-form withdrawal, 10:26:53 |D|D|D|D|
| Withdrawn restart, 10:27:13 |D|D|D|D|
| Withdrawn EEA → simulated non-EEA, 10:27:27 |D|D|D|D|

Fresh Global NOT_REQUIRED returned UMP3334/gdpr0 with no form. SDK explicitly
logged API storage grants, manifest DMA denial and manifest personalization denial.
Acceptance produced API DMA grant and `_npa=0`; withdrawal produced DMA denial,
`_npa=1` and collection=false. Returning to non-EEA retained the explicit refusal.
An additional official UMP reset retained refusal/TCF state and returned2224;
this is **not** claimed as an independent fresh-data rejection test.

Global offline evidence: UMP update failed at10:25:55.393; Measurement collection
enabled at10:25:56.892 and initialized at10:25:56.901, without the application
authorization marker in that process. This reproduces the BD discrepancy with
the stronger startup-gating claim. It does not prove offline delivery or override
of refusal. Exact internal SDK initialization caller remains untraced.

Conclusion: the non-EEA behavior is shared, not a BD-only implementation defect.
Different regional acquisition populations may expose it differently; that remains
a hypothesis for historical Global/BD reporting differences. These DEV tests do
not resolve Google Ads' cross-app attribution anomaly or prove Ads matching.

### Selected SDK evidence, phone local time (Europe/Warsaw)

**BD acceptance,14:13:29:**

```text
Setting storage consent(FE): source=API,ad_storage=granted,analytics_storage=granted
Setting DMA consent(FE): source=API,ad_user_data=granted
Setting user property(FE): non_personalized_ads(_npa), 0
Setting app measurement enabled (FE): true
```

**BD fresh simulated NOT_REQUIRED,14:17:04–05:**

```text
before apply UMP status=1 form=false values=3334 gdpr=0
Default ad personalization consent from Manifest: denied
Setting DMA consent(FE): source=MANIFEST,ad_user_data=denied
Setting storage consent(FE): source=API,ad_storage=granted,analytics_storage=granted
Setting app measurement enabled (FE): true
```

**BD withdrawal,14:19:19:**

```text
Setting DMA consent(FE): source=API,ad_user_data=denied
Setting user property(FE): non_personalized_ads(_npa), 1
Setting app measurement enabled (FE): false
Setting storage consent(FE): source=API,ad_storage=denied,analytics_storage=denied
```

These establish effective SDK handling. They do not prove Google Ads conversion
delivery, server-side eligibility or resolution of the three cross-app counts.

## Confirmed mechanism behind non-EEA advertiser-data denial

1. The published CMP message is geographically scoped to EEA/UK/Switzerland.
2. Official non-EEA simulation returns NOT_REQUIRED, no form, UMP3334. This means
   the three advertiser purposes are not applicable to that CMP flow; it does
   **not** mean the tester accepted advertising measurement.
3. Manifest defaults for all four consent types are denied.
4. `ConsentUtils.storageAllowed()` has a storage-only NOT_REQUIRED fallback.
   `consentMap()` omits advertiser purposes without supported explicit choices.
5. On a fresh installation, actual Firebase logs consequently show storage G/G,
   ad-user-data D, personalization D. The same code is shared by both flavours.

**Confidence: high for this reproduced mechanism.** It is a coherent explanation
for storage Yes in BQ alongside GA4's BD ad_user_data warning. It is not proof
that every historical production user followed this path or that all missing
Ads conversions/cross-app attribution are explained by consent.

Important additional observation: the application cannot assume that omitting an
advertiser purpose always preserves its former grant. After EEA acceptance then
non-EEA refresh, the UMP/SDK itself applied API advertiser denials. That transition
was observed in real SDK logs. The reverse transition with an explicit refusal
retained denials. Do not reconstruct or regrant a prior choice outside its scope.

## Separate startup finding: cached-grant network failure

Normal, uninstrumented BD DEV,14:14:25–30, airplane mode unchanged, Wi-Fi/data
disabled, accepted1114 preserved:

```text
14:14:25.581 UMP: Failed to update consent info: Error making request.
14:14:26.506 App measurement collection enabled
14:14:26.508 App measurement initialized
14:14:30.606 initializeWebViewAndAds: MobileAds initialized successfully
```

No application Analytics initialization-authorized marker occurred in that
process. This **fails the project's documented stronger claim that unresolved
refresh prevents all SDK Measurement initialization**. The app gate alone is not
an SDK-wide gate. A likely path is `failStartupConsent → finishStartupConsent →
canRequestAds` using cached accepted UMP state → MobileAds initialization, which
can initialize Measurement outside AnalyticsRuntime. Exact internal SDK call
origin was not stack-traced; classify that causal chain as supported hypothesis.

Google's UMP documentation permits checking cached canRequestAds after a refresh
failure. Thus this is a mismatch with the project's stricter startup contract,
**not proof that Google SDK behaviour is itself invalid, that a refusal was
overridden, or that data was delivered while offline**. Consent was legitimately
granted beforehand and remained unchanged. Global equivalent was reproduced on
26 December as recorded above.

If the intended contract remains fail-closed until fresh resolution, the smallest
client correction candidate is to gate optional ads/Measurement initialization
on current consent readiness, without clearing stored decisions or delaying core
Firebase/Auth/FCM/gameplay. Add a real cached-enabled network-failure regression;
existing mock-only tests do not catch third-party SDK creation.

## Smallest consent correction proposed, not applied

Prefer reusing the existing supported UMP consent form rather than interpreting
NOT_REQUIRED as permission:

1. Prepare a **BD-specific message** with suitable transparent wording and
   geographic targeting **Everywhere**, retaining equally accessible refusal and
   privacy-options withdrawal. Keep Global's existing message scope unchanged.
   Because the current published message is shared, do not casually change its
   geography and affect both apps. Assignment/split would need explicit approval.
2. Obtain actual purpose decisions; existing1114/2224 handling already demonstrated
   effective four-signal grant/denial. Keep unresolved, refusal, withdrawal and
   protected ages restricted. Do not force personalized ads merely for measurement.
3. Review wording/purposes and English/Bengali availability before publication.
   A server-side message-targeting correction may need **no Android release**,
   but must be verified with a separately scoped test message/environment first.
4. If separate advertising-measurement-only consent is preferred, an application
   consent UI/explicit purpose ledger would require Android work and a release;
   this is a larger alternative, not implemented here.
5. Do not change manifest defaults to blanket true, use automatic GA4 data
   labelling, turn on personalization, or erase refusals to improve reporting.

The cached-network initialization issue is a separate possible client fix and
would require an Android release if changed. Neither proposed fix demonstrates
future Google Ads attribution; genuine production acquisition remains necessary.

## Automated regression and limitations

Existing six focused classes, each flavour separately:

| Flavour | Cases | Passed | Skipped | Failures/errors |
| --- | ---: | ---: | ---: | ---: |
| Bangladesh |43|35|8|0|
| Global |43|43|0|0|

BD skips are Global-only: two GlobalAgeConsent tests, five official
PlayAgeDebugFactory scenarios, and the protected-Global-band Analytics lifecycle
test. These are intentional flavour assumptions, not missing BD test execution.
Classes: ConsentUtilsTest, AnalyticsConsentLifecycleTest, StartupConsentTest,
StartupConsentRetryTest, GlobalAgeConsentTest, PlayAgeDebugFactoryTest.

An initial combined invocation accidentally ran the broad BD suite because the
CLI filter attached only to the later task. It was interrupted after unrelated
Robolectric default-SDK initialization errors; no full-suite pass is claimed.
The correctly scoped runs above completed successfully on restored production
source. They mock SDK interactions; the physical offline finding demonstrates
their limit.

Remaining physical limitations: no new fresh-data Global initial rejection
(withdrawal and persisted rejection were observed), no Global accepted-to-non-EEA
transition in this run, and no new restricted-age physical transitions. Existing
automated official-fake age coverage passed as above. Real Bangladesh-region traffic, actual parental-control
accounts and real mandatory-sharing checks are not substituted by test fakes.

## Official documentation reviewed

- [UMP consent mode](https://developers.google.com/admob/android/privacy/consent-mode):
  UMP3.2.0 minimum; EU updates versus defaults outside EU.
- [UMP integration/testing](https://developers.google.com/admob/android/privacy):
  refresh on launch, official debug geography, cached canRequestAds after errors.
- [ConsentDebugSettings geography](https://developers.google.com/admob/android/reference/privacy/com/google/android/ump/ConsentDebugSettings.DebugGeography):
  exact simulated region values and NOT_EEA deprecation.
- [App consent](https://developers.google.com/tag-platform/security/guides/app-consent?platform=android):
  four independent purposes, persistent API overrides, supported verbose validation.
- [Message targeting](https://support.google.com/admob/answer/10114015#targeting):
  Everywhere option and regional scope of previous consent choices.

No attribution setting, tournament date, campaign budget or participant record
was modified. Continue the Bangladesh experiment and evaluate real tournament
play/winner/payout separately from measurement repair.
