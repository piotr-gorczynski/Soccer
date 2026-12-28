# Bangladesh UMP Everywhere — isolated DEV verification

**Later authorization and activation:** the owner accepted English-only and
authorized PROD BD Everywhere. [Production activation/read-back record](BD_UMP_PROD_ACTIVATION_2026-12-28.md)
supersedes the DEV-only restriction for that later operation. Earlier test scope
and limitations below are preserved as historical evidence.

**Latest result:** the Bangladesh-IP VPN verification below passed on27 December
(20:45–20:49 Europe/Warsaw). The form was delivered with debug geography disabled,
and actual SDK accept/refuse/withdraw/restart states were verified. This closes
the VPN-based delivery check, not a physical Bangladesh-network or Ads-attribution
check. English-only message suitability still needs a production decision.

## Authorization and isolation

Prepare the Bangladesh-only Everywhere correction and test on DEV. Do not change
Global or production consent settings. Do not deploy backend services, publish an
Android release, change campaign settings or automatically grant consent.

The market-level AdMob App IDs are currently shared across environment flavours.
Consequently, assigning an Everywhere message to the existing BD AdMob App ID
would affect production. The DEV Firebase project alone does not isolate UMP.

An independent, unlisted Android AdMob test application was created:

| Item | Value |
| --- | --- |
| Name | Gridline Soccer Bangladesh DEV - UMP testing only |
| App ID | `ca-app-pub-9113152787055223~4743485661` |
| Store association | None; do not link this test entry to the production store listing |
| New ad units | None; DEV retains Google's sample ad unit |
| Firebase used by the local APK | `soccer-dev-1744877837` |
| Target device | SM-A505FN, Android 11 |
| Version | 17.40-BD / 78; no version change |

The test App ID is injected only into a temporary local debug-manifest overlay;
an ignored Gradle init script refuses any task other than
`:app:assemble_devBangladeshDebug`. Normal build configuration and both production
AdMob App IDs remain unchanged. Temporary diagnostic source/manifest edits are
restored byte-for-byte after building. Never publish this fixture.

## Prepared message

| Setting | DEV test value |
| --- | --- |
| Message name | BD DEV ONLY - Everywhere consent verification |
| Assignment | Only the independent DEV test application above |
| Geographic scope | Everywhere |
| Consent button | On |
| Manage options | On |
| Do not consent | On for all regions, including Everywhere else |
| Close (do not consent) | Off; explicit refusal remains available on the first screen |
| Language | English; default UMP disclosures and partner/purpose controls retained |
| Privacy policy | Existing Bangladesh privacy-en.html URL |
| Status | Published for the isolated DEV App ID only |

The existing **Soccer 2 GDPR Consent** message remains published for its original
two production App IDs, with last-modified date21 July2025. No account-wide consent
mode switches, partner settings or existing messages were changed.

The current AdMob European-message language picker has no Bengali/Bangla option.
Google's supported-language list confirms that limitation. Do not describe the
English test as a verified Bengali experience. A production proposal needs an
explicit language decision; replacing an unrelated language with Bengali text is
not a validated solution.

## Test evidence

Build succeeded. Merged **and packaged** APK manifests confirm the new test App ID,
debuggable=true and the existing INTERNAL_TESTING audience restriction; generated
Google-services resources confirm Firebase DEV. A late Gradle flavour-placeholder
override proved ineffective on the first attempt; it was caught by manifest
verification, replaced with the debug-manifest overlay, rebuilt and verified
before consent testing. No Global or production build was prepared with that ID.

Actual SM-A505FN observations (27 December, Europe/Warsaw; G=granted, D=denied):

| Scenario | Analytics storage | Ad storage | Ad user data | Personalization | Evidence |
| --- | --- | --- | --- | --- | --- |
| Returning prior refusal under official non-EEA simulation |D|D|D|D|19:58:48, UMP3334; prior explicit TCF refusal retained; SDK collection=false|
| Fresh official non-EEA simulation |G|G|D|D|20:00:11, UMP3334/status1/gdpr0, form=false; same debug behavior as baseline|
| Fresh actual network, before choosing |No collection initialized|No grant|No grant|No grant|20:01:45, UMP0000/status2/gdpr1/form=true, no Measurement preferences|
| Manage options → Confirm choices, consent purposes unselected |D|D|D|D|20:03:29, UMP2224, SDK DMA denial, `_npa=1`, collection=false|
| Privacy form → Consent |G|G|G|G|20:03:54, UMP1114, SDK DMA grant, `_npa=0`, collection=true|
| Accepted restart |G|G|G|G|20:04:12, SDK API grants and collection=true retained|
| Privacy form → Manage options → Confirm choices, consent purposes unselected |D|D|D|D|20:04:57, UMP2224, SDK DMA denial, `_npa=1`, collection=false|
| Withdrawn restart |D|D|D|D|Verified after restart; no change to explicit refusal|
| First-page Do not consent after propagation |D|D|D|D|20:07:18, actual button appeared; UMP2224, SDK DMA denial, `_npa=1`, collection=false|

Only real UMP forms and callbacks updated choices; no fabricated consent values,
synthetic Ads clicks or production conversions. Local disposable BD DEV data was
cleared for fresh fixtures; no server account/data was deleted. Global DEV was
uninstalled retaining its data to satisfy the existing two-flavour guard.

### Limits that prevent calling the production correction verified

1. **Non-EEA debug simulation is not an Everywhere delivery test.** It suppressed
   the form and returned NOT_REQUIRED despite Everywhere. Google's SDK team's
   published explanation says OTHER debug geography force-suppresses messaging;
   NOT_EEA=2 is the deprecated predecessor used by this fixture. This is consistent
   with an intended debug limitation, not proof Everywhere is broken. Conversely,
   displaying the form on the current unforced network returned gdprApplies=1 and
   proves neither genuine Bangladesh delivery nor non-EEA advertiser grants.
   The earlier simulated G/G/D/D results establish the debug NOT_REQUIRED code
   path; they cannot alone prove what real Bangladesh traffic will receive.
2. **First-page Do not consent delivery initially lagged, then passed.** Reopening the saved
   Published DEV message confirmed Do not consent=On and Everywhere selected,
   but the phone's retrieved form had only Consent and Manage options. Refusal
   and withdrawal were tested through granular Manage options, not a nonexistent
   first-page button. A further supported reset/re-fetch delivered all three
   first-page controls by20:07; pressing Do not consent at20:07:18 yielded all
   four denials and collection=false. The initial mismatch is resolved. Delayed
   propagation is consistent with the observation and AdMob's up-to-one-hour
   warning, but the exact cache layer was not diagnosed.
3. **Bengali is unsupported by this UMP message picker.** English fallback is
   observed, not natural-language accessibility for Bangladesh players. Decide
   whether that is acceptable or requires a different supported CMP/localized
   consent approach before changing production. Do not relabel an unrelated
   supported language to pretend Bengali is supported.
4. No new physical underage/parental-control scenario was performed; age policy
   and production code are unchanged. Existing age regression evidence remains
   in the preceding investigation. Network-initialization behavior is separate
   and was not corrected by this message-targeting work.

Recommendation at the earlier checkpoint: DEV prototype prepared, with the
non-EEA delivery observation still pending. **The later verified BD-IP VPN run
below closes that VPN test; production activation still needs approval and the
language decision.** Keep denied defaults; never compensate for the testing
limitation by granting ad-user-data or personalization automatically.

## Bangladesh-IP VPN follow-up — 27 December, 20:45–20:49

The owner explicitly authorized finding/installing a free VPN and testing on
SM-A505FN without a subscription or changes to PROD/Global.

- Installed **BBVPN v6.5.3**, package `bbv.avdev.bbvpn`, developer Bohdan Borkovych,
  directly through its Google Play listing. No account, payment, Premium trial or
  subscription was created. Declined optional advertising consent in BBVPN.
- Selected its free **Bangladesh / Dhaka** server. Android confirmed a connected
  VPN. The app-filter UI provides per-app exclusions; no whitelist was configured,
  so this was a brief device VPN route, not a claim of per-app-only isolation.
- Chrome's HTTPS `ipinfo.io/country` response was **BD** before testing; a second
  request with a distinct URL after testing also returned **BD**. Only country,
  not the raw public IP, is included in documentation/evidence.
- UMP debug geography was0 before the returning-user run and remained disabled
  by default after clearing only disposable local BD DEV data. No VPN debug
  geography override, modified age, fabricated consent preference or artificial
  Ads click was used. No new server account/data was created/deleted.
- The tested APK remains the existing isolated App ID
  `ca-app-pub-9113152787055223~4743485661`, Firebase DEV, version78/17.40-BD.
  Existing production/Global messages, publisher switches and code are unchanged.

Actual four-signal SDK evidence, in Analytics/ad-storage/ad-user-data/personalization
order:

| Scenario | Effective state | Evidence/time |
| --- | --- | --- |
| Returning with earlier explicit refusal |D/D/D/D|20:45:32, UMP2224, collection=false; no forced regrant|
| Fresh launch before choosing |No grant; collection not initialized|20:46:35–40, geography0, UMP0000/status2, form=true, no Measurement preferences|
| First-page Do not consent |D/D/D/D|20:47:08, UMP2224, API storage/DMA denied, `_npa=1`, collection=false|
| Privacy form → Consent |G/G/G/G|20:47:37, UMP1114, API storage/DMA granted, `_npa=0`, collection=true|
| Cold restart after acceptance |G/G/G/G|20:48:00, same SDK grants retained|
| Privacy form → Do not consent (withdrawal) |D/D/D/D|20:48:26, UMP2224, API storage/DMA denied, `_npa=1`, collection=false|
| Cold restart after withdrawal |D/D/D/D|20:48:34, denial retained; SDK reports no app-instance ID/event sending while denied|

The fresh form visibly contained **Consent**, **Do not consent** and **Manage
options**, without an intervening test-geography selection. It was served while
the VPN was active and egress was geolocated BD. This confirms delivery through
this BD-IP VPN path. It does not prove a physical Dhaka server, a local mobile
carrier, Google's exact country classification or all future Bangladesh users.
UMP reported `gdprApplies=1` with this Everywhere message; this flag alone is not
country evidence or a legal-jurisdiction determination.

Outcome: **PASS for the requested BD-IP VPN form-delivery and consent lifecycle
test.** Bengali-message availability, genuine Google Ads attribution, the separate
cached-grant offline SDK initialization finding and new parental-account scenarios
remain outside this result. No production activation is implied or performed.

Cleanup: BBVPN disconnected normally; Android confirmed no connected VPN. Restore
FA empty, Analytics debug app.none., pre-existing FA-SVC VERBOSE; Wi-Fi/mobile data
remain enabled. BBVPN stays installed but disconnected, with no paid entitlement.
BD DEV ends with explicit refusal2224 and Measurement disabled. No backend deploy,
Android upload, version change, campaign change, commit or push.

## Production boundary

No production activation is authorized. Any later activation must assign a
separate BD-only message to the production BD App ID while retaining Global's
existing message and checking that app assignments do not overlap. Preserve
existing choices and age protections. Real Google Ads attribution still requires
genuine post-change production acquisition data.

At test end the phone retains the **isolated BD DEV diagnostic APK**, geography
override disabled (0), final explicit refusal2224 and Measurement disabled. Global
DEV data remains retained, with its app uninstalled. No PROD account/data deletion.
Diagnostic properties restored to FA empty, FA-SVC VERBOSE (pre-existing), Analytics
debug app .none.; network verified Wi-Fi1/data1/airplane0. Normal DEV APK output
was restored from the baseline; the isolated artifact is archived only in ignored
`mobile/build/consent-probe/bd-everywhere-dev-only.apk`. Tracked Android source,
manifest and Gradle configuration have no changes. Documentation remains local;
no commit/push was requested or performed.

## Official references

- [Create a message and Everywhere targeting](https://support.google.com/admob/answer/10113207)
- [Message formatting and geographic scope](https://support.google.com/admob/answer/10114015)
- [Supported European-message languages](https://support.google.com/admob/answer/10107561?hl=en)
- [UMP consent-mode interpretation](https://developers.google.com/admob/android/privacy/consent-mode)
- [Google SDK team: non-EEA debug geography suppresses messaging](https://groups.google.com/g/google-admob-ads-sdk/c/gTihURGEXQw)
- [BBVPN official Google Play listing](https://play.google.com/store/apps/details?id=bbv.avdev.bbvpn)
- [BBVPN privacy policy](https://bbvpn.net/privacy-policy)
