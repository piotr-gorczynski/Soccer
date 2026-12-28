# Bangladesh Ads attribution investigation — 24 December 2026

**27 December DEV-only follow-up:** [BD Everywhere message prototype](../../docs/BD_UMP_EVERYWHERE_DEV_2026-12-27.md).
The later same-day VPN run passed: independently checked BD egress, geography0,
fresh form delivered and SDK accept/refuse/withdraw/restart states correct. This
closes the requested VPN delivery test, not the historical Ads attribution issue.
Separate AdMob App ID isolates this from production and Global. Actual form
choices work on the original network and the later BD-IP VPN path; physical local
Bangladesh delivery and production advertiser attribution remain unverified.
Non-EEA debug geography suppresses messaging according to Google's SDK team; do
not use the simulated NOT_REQUIRED result as proof the Everywhere change failed
or as complete proof of the historical production discrepancy's root cause.

Read-only inspection of PROD, Google Ads account **615-948-1090**, Firebase project
`soccer-prod-1754048346`, GA4 property **503154947**. No campaign, conversion,
consent, Firebase, application-code or production-data changes; no deployments.
Only reporting views and local aggregate documentation were used.

Follow-up: [controlled DEV consent investigation](../../docs/DEV_CONSENT_INVESTIGATION_2026-12-24.md)
reproduces the fresh simulated non-EEA storage-G/G versus advertiser-D/D mechanism
in actual Firebase SDK logs and confirms the published UMP message is EEA-only.
It also records an unexpected SDK startup after cached-grant network failure.
Global adult physical comparison completed26 December and reproduces the same
fresh/returning non-EEA G/G/D/D, EEA acceptance G/G/G/G, withdrawal D/D/D/D and
cached-grant offline SDK startup. This is shared behavior, not a BD-only code
defect. The cross-app Ads anomaly and genuine Bangladesh production attribution
remain open; different acquisition-region mix is a hypothesis, not a proven cause.

## Conclusion

**The discrepancy is real, but its complete root cause is not yet proven.**
The visible Ads conversion actions, campaign application associations, Firebase
registrations and GA4 streams are correct. Secondary status does not explain the
absence of BD quality conversions in All conversions.

The strongest newly confirmed difference is **GA4's BD-specific advertising
measurement consent warning for `ad_user_data`**, including a zero-consent warning
outside the EEA. Global's stream is rated Excellent. This is a credible contributor
to export/matching losses, consistent with the code's storage-only NOT_REQUIRED
fallback, but it does not prove the effective `ad_user_data` state of individual
historical installations. It must not be fixed by granting consent indiscriminately.

A separate confirmed difference is the missing **BD Google Play ↔ GA4 product
link**. This integration concerns purchases/subscriptions; it is **not a proven
explanation** for missing first_open, first_win, login or tournament-join imports.

The three BD first_open conversions credited to Global remain an **unresolved
cross-app reporting anomaly**. Neither current package configuration nor location
targeting provides evidence explaining them. Do not count them as BD-campaign
conversions or assume Global served ads in Bangladesh.

## Evidence and date boundaries

- Ads live UI: 17–23 December, CET; conversion detail pages and diagnostic panels
  inspected on 24 December. Status panels can include a last conversion after the
  report interval and must not be treated as the report's conversion totals.
- GA4 Admin read-only API: properties, streams, Ads links, key events, attribution
  and Google signals settings. Firebase Management read-only API: Android app
  registrations and Analytics mappings. Firebase/GA4 UI verified Play links and
  per-stream consent diagnostics independently.
- BigQuery TABLES inventory still ends at **events_20261222**, with no intraday
  table. Expanded extraction: **3–22 December**, 11,440 rows, 8,180,919 bytes scanned.
  Weekly comparison below is **17–22 December**, not the full Ads week.
- Known owner/reviewer accounts and their observed installation identities were
  excluded using the same normalized hashed identity mapping as the weekly report.
  No blanket emulator/manual_install exclusion. Play installation plus absence from
  the known-test set is a stronger acquisition cohort, not proof of a human's identity.
- Raw advertising click IDs, installation IDs, account IDs and FCM tokens are not
  included in this report. Click identifiers were checked only as presence booleans.
- Version 17.40 / code 78 is not yet represented in this BQ export. No claim is made
  that code 78 fixes or changes this discrepancy.

## Side-by-side application, campaign and integration configuration

| Setting | Global | Bangladesh |
| --- | --- | --- |
| Campaign |21693285723 — Gridline Soccer Global Installs|24360439893 — Gridline Soccer Bangladesh Installs|
| Campaign mobile app, actual settings panel |`piotr_gorczynski.soccer2`|`piotr_gorczynski.soccer2.bd`|
| Current bidding |Maximize conversions for installs; Install volume; All users; no target CPI|Same|
| Explicit install action selected in Bidding |6883364633, Google Play|7851358932, Google Play|
| Budget |1 PLN/day|1 PLN/day|
| Geography, current UI |All countries/territories with 12 exclusions, explicitly including Bangladesh|Bangladesh only|
| Firebase Android app state |ACTIVE|ACTIVE|
| Firebase App ID |`1:249008569891:android:146dac0286b9c53f91bb96`|`1:249008569891:android:76386af0099ba9ba91bb96`|
| GA4 stream |12096448577|15866019828|
| Stream creation, UTC |2025-08-30 21:31:35.982|2026-09-29 11:47:54.410|
| GA4 property / Firebase project |503154947 / soccer-prod-1754048346|Same|
| Ads property link |Customer 6159481090; linked 2025-09-02 19:57:53.195UTC; current adsPersonalizationEnabled=true|Same property-level link|
| Auto-tagging |Enabled at Ads account level|Same account setting|
| GA4 ↔ Google Play product link |Present, packageGlobal; linked 2 September 2025|Absent from GA4 list; Firebase says1/2apps linked, BD: No matching Google Play app|
| GA4 per-stream consent diagnostics |Excellent; analytics, ad storage, ad-user-data and personalization signals active|Urgent; analytics/ad-storage/personalization signals active; ad_user_data needs attention|
| Default EEA data label in GA4 UI |No automatic marking as consented|Same|

Live Firebase registrations and all 11,440 exported events use the expected Firebase
App ID for their package. No wrong-package Firebase initialization or stream swap
was found in this window. Local PROD Google-services client metadata also matches.
The Ads link's personalization setting is not an individual user's consent grant.

### Conversion actions — actual Ads IDs and associations

For all Firebase rows, Source=Firebase, platform=Android, project=
`soccer-prod-1754048346`; **each detail page explicitly shows its own correct
Global or BD mobile app/package**, not merely a matching action name.

| Event | Global Ads ID | BD Ads ID | Optimization / counting / windows | Creation dates shown in Ads: Global / BD |
| --- | ---: | ---: | --- | --- |
| Google Play installation |6883364633|7851358932|Primary; One; click30d, engaged-view2d, view1d; Last click|2024-09-13 /2026-10-17|
| first_open |7287745398|7806590351|Secondary; One; click30d, engaged-view2d, view1d; Last click; Google paid channels|Not exposed in inspected Global detail /2026-10-15|
| first_win |7913330125|7913330128|Secondary; Every; click90d, post-install90d, engaged-view1d, view1d; Data-driven; Google paid channels|2026-12-04 /2026-11-22|
| login_success |7894825907|7894825910|Same as first_win|2026-12-04 /2026-11-22|
| tournament_join_success |7894826801|7894826804|Same as first_win; Sign-ups category|2026-12-04 /2026-11-22|

All ten actions are enabled. Global Firebase actions and BD first_open are Active;
BD win/login/join are Awaiting conversions, **not rejected or unimported**. Detail
pages report last BD first_win 7 December, login 6 December, join 1 December,
first_open 18 December. Thus BD quality imports have worked historically.

Account-default goals include Downloads (two Primary installation actions) and
Purchases. Firebase first_open/win/login/join rows show **No** in Included in
account-level goals, consistently for both apps. The App campaign Bidding panels
explicitly select their own Google Play installation action. They do not optimize
toward first_win/login/join. No separate custom quality goal was shown in those
panels; the low-level campaign goal resources were not independently enumerated.

All actions were inspected in account6159481090, the same customer linked from
GA4/Firebase. The API field identifying the formal conversion-tracking customer
owner/MCC was not obtained; **do not claim a completed cross-account ownership
audit from the account header alone**. Editable local action settings and the
existing link give no positive evidence of an ownership mismatch.

Both app-attribution-sharing checkboxes are enabled (in-app attribution across
install/re-engagement/deep-link campaigns; installs across install/pre-registration
campaigns). This setting is about campaign subtypes; it does not establish that
conversion events from a different package should be credited to Global.

### Event eligibility and reporting configuration

All four events exist as GA4 key events, ONCE_PER_EVENT, before the observation
window. These **GA4 key-event IDs are not Ads action IDs**:

| Event | GA4 key-event ID | Created, UTC |
| --- | --- | --- |
| first_open |12096448580|2025-08-30 21:31:35.982806|
| first_win |16392202739|2026-11-22 13:46:47.040168|
| login_success |16299234201|2026-11-08 19:11:24.512881|
| tournament_join_success |16299165270|2026-11-08 19:11:40.652589|

The property has data-driven paid-and-organic reporting attribution, 30-day
acquisition and 90-day other-event lookback. App conversions imported to Ads use
Google paid channels; these are different scopes. Google signals is disabled
property-wide for **both** apps; that is not a BD-only difference.
Existing imported actions establish import presence, but do not guarantee that
each collected event qualifies for Google Ads attribution. The initial import
propagation delay cannot alone explain an issue weeks after creation.
[Import requirements](https://support.google.com/google-ads/answer/16559211),
[app conversion attribution](https://support.google.com/google-ads/answer/10632359),
[Firebase integration](https://firebase.google.com/docs/ads).

## Ads counts: date semantics checked

17–23 December, **account-wide totals per app action**, not a user-level join to BQ:

| App / action | All conv. (interaction-date basis) | All conv. by conversion time |
| --- | ---: | ---: |
| Global first_open |40|45|
| Global first_win |15|17|
| Global login_success |6|7|
| Global tournament_join_success |8|9|
| BD first_open |3|4|
| BD first_win |0|0|
| BD login_success |0|0|
| BD tournament_join_success |0|0|

The three interaction-date BD first_open conversions were confirmed in Global's
campaign rows; BD's active campaign reports zero for its own Firebase actions.
The four conversion-time BD first_open are an **account total**; their campaign
allocation on that time basis was not independently retrieved. Do not silently
assign all four to either active campaign.

Date basis matters, but it does **not** eliminate the zero BD quality-event result:
those actions are also zero on conversion time. Ads download counts are not
first-open counts: downloading and actually opening the app are distinct actions.
[Google's comparison guidance](https://support.google.com/google-ads/answer/13070342).

## BigQuery: consented Google Play installations and later events

17–22December, outside known owner/reviewer identities, `analytics_storage=Yes`
and `ads_storage=Yes`, installer `com.android.vending`:

| Version | Global first_open / exact Global campaign ID | BD first_open / exact BD campaign ID |
| --- | ---: | ---: |
| 17.37 /17.37-BD |2 /1|1 /0|
| 17.38 /17.38-BD |59 /53|34 /3|
| 17.39 /17.39-BD |2 /2|2 /0|
| Total |63 /56|37 /3|

The prior weekly report's40 identifiable BD first_opens includes three manual
installations; this stricter table has37. Those manual installations are not
automatically labelled tests or removed from the original raw analysis.

For 17.38 specifically, including all non-known-test installers, BD has28
first-user google/cpc first_opens, but only3 with the exact BD Ads campaign ID.
Global has53 such first-opens with its exact campaign ID. Generic google/cpc is
therefore insufficient evidence of this specific campaign.

For 17.38 quality events, all the following were Play installations with both
storage signals Yes:

| Event | Global events / devices / exact campaign events | BD events / devices / exact campaign events |
| --- | ---: | ---: |
| first_win |16 /15 /16|4 /4 /1|
| login_success |10 /9 /8|2 /2 /1|
| tournament_join_success |11 /8 /10|2 /1 /2|

BQ events and Ads counts are not interchangeable. The two BD joins are two
tournaments on one installation, not two acquired players. One tournament ID is
Global-visible, but both events originate in the **BD application/stream**.

Across 3–22 December, six non-known-test BD installations have exact campaign
`24360439893`; all are Play installs in Bangladesh with both storage signals Yes.
Their firebase_campaign event has a click identifier present. Six corresponding
first_opens occur14,15,16,17(two),18December. Three produce first_win, one logs in
and joins two tournaments. No BD event in the extraction has Global campaign ID
21693285723. This contradicts a simple explanation that the exported BD sessions
are labelled Global.

Strongest observed journey, UTC,17December,17.38-BD:

| Time | Event | Campaign attribution |
| --- | --- | --- |
|08:51:11.076|first_open|24360439893, first acquisition google/cpc, correct campaign name|
|08:51:13.333|firebase_campaign|Same; click identifier present|
|08:54:31.798|first_win|Same exact BD campaign|
|08:55:22.253|login_success|Same; anonymous method|
|08:55:52.705|tournament_join_success|Same; Champions Cup|
|08:56:11.504|tournament_join_success|Same; second tournament|

No raw click ID or installation identifier is needed to demonstrate this path.
BQ's Ads customer field is `(not set)` for these six installations; most attributed
Global events also have `(not set)`, including 4,287 events versus 11 with the numeric
customer ID. This missing field is **not BD-specific proof of a broken account link**.

## Consent finding and interpretation

GA4 Admin → Consent settings, inspected separately for each stream:

- **Global:** Excellent; all four signal categories active.
- **BD:** Urgent; zero-consent-rate warning in some regions including outside EEA;
  advertising signals inactive; specifically **ad_user_data needs attention**.
  The panel lists Conversion export and Ads measurement among impacted uses.
  analytics_storage, ad_storage and personalization signal categories are active.
- **Ads diagnostics, independently:** App consent setup Excellent **in the EEA**;
  both packages listed as sending consented data, last updated 23 December.
  BD EEA consent-rate row says 100%, dated 23 December. This narrower diagnostic
  does not establish Bangladesh-region consent, and prevents a claim that BD
  always denies all advertising consent.
- GA4 default consent labelling is No automatic marking for **both** streams;
  it is not the distinguishing configuration and should not be flipped to Yes
  as a measurement shortcut.

Code review explains a possible mechanism, not a reconstruction of past choices:
`AndroidManifest.xml:25–37` starts collection disabled and all four defaults denied.
`ConsentUtils.storageAllowed()` permits storage-only NOT_REQUIRED fallback;
`consentMap()` updates AD_USER_DATA/AD_PERSONALIZATION only from supported explicit
UMP values. If those values are absent/not-applicable, the advertiser-data default
can remain denied while both storage signals become granted. The implementation
is shared by Global and BD; different regional consent paths can produce different
outcomes. Neither `NOT_REQUIRED` nor analytics_storage=Yes is an advertising-data
consent grant.

Google's current UMP guidance explicitly distinguishes EU-managed updates from
default consent policy outside EU. `setConsent` updates only specified values and
persists them. Personalized advertising is distinct from measurement: do not
recommend enabling personalization to repair conversions.
[UMP consent mode](https://developers.google.com/admob/android/privacy/consent-mode),
[app consent API](https://developers.google.com/tag-platform/security/guides/app-consent?platform=android),
[Firebase collection policy](https://firebase.google.com/docs/analytics/android/configure-data-collection).

**Confidence:** high in the current diagnostic/code difference; medium that it
materially contributes to BD losses; **unproven** that it explains every missing
conversion or the cross-app counts. The diagnostic has a processing window and
can lag changes 48–72 hours. BQ exports only storage/transient-token fields, not
per-event AD_USER_DATA/AD_PERSONALIZATION. No historical per-user state can be
deduced from those columns.
[GA4 consent diagnostics](https://support.google.com/analytics/answer/14275483).

## Findings, confidence, corrective recommendations and release impact

| Finding / classification | Evidence and confidence | Recommended next action, not performed | Android release? |
| --- | --- | --- | --- |
| Correct package/stream/action configuration — confirmed |Live campaign/action details; Firebase and GA4 APIs; BQ app IDs; high|Retain these associations; no evidence supporting replacement imports|No|
| BD storage collection improved — confirmed |Consented17.37+ Play first_opens with IDs and some exact campaign sessions; high|Keep release cohorts separate; do not infer Ads success from collection|No change justified|
| BD ad_user_data problem — confirmed diagnostic; causal contribution hypothesis |GA4 BD Urgent vs Global Excellent; matching NOT_REQUIRED code path; medium causal confidence|Review actual Bangladesh-region UMP/default states and legitimate choices for all four types in controlled DEV; verify AdMob consent-mode configuration and only then design a compliant correction|If application mapping/default policy must change, yes; server-side setting correction alone may not require one|
| Secondary setting suppresses all reporting — rejected explanation |Global Secondary actions have All conv.; same settings in BD; high|Keep quality actions Secondary; do not change bidding goals for diagnosis|No|
| Missing BD Play product link — confirmed configuration difference |GA4 has only Global link; Firebase1/2 apps, BD No matching Play app; high|Check Play permissions/matching and whether BD is linked elsewhere before proposing link; independent from conversion investigation|No|
| Missing import/recent import delay — unsupported explanation |BD imports createdOct/Nov and have historical conversions; high|Keep IDs; inspect Google's internal import binding if escalation needed|No|
| Date/count/window mismatch — confirmed general difference, insufficient explanation |Matched settings; conversion-time quality counts still0; high|Use both time bases and matched windows, avoid exact event-count equivalence claims|No|
| BD conversions credited Global — confirmed symptom, cause unresolved |3BD first_open underGlobal; correct current app mappings; no BQ BD→Global campaign IDs; high symptom confidence|Ask Google to trace action 7806590351 to original Firebase App ID/stream and credited interactions; do not relabel or recreate actions speculatively|No evidence requiring one|
| Automatic cross-app attribution as intended behaviour — unproven |No specific official mechanism found establishing this package crossing; no per-conversion Ads interaction trace|Google support investigation using actionIDs, both Firebase App IDs and example UTC times; no support request sent|No, unless a client defect is subsequently established|
| Geography causing anomaly — unsupported |Global explicitly excludes Bangladesh; campaign attribution is not current location proof|Preserve targeting; inspect actual credited interaction/app binding before alleging leakage|No|

The Play product link is documented primarily for purchase/subscription data;
Google's app-measurement guide asks for it **if the app has in_app_purchase events**.
It should not be represented as a confirmed prerequisite for these four actions.
[Play integration scope](https://support.google.com/analytics/answer/11548051),
[app measurement setup](https://support.google.com/google-ads/answer/13823256).

## Remaining access/telemetry limitations and smallest useful next steps

1. **Formal tracking-owner/MCC resource and low-level campaign goal resources**
   were not retrieved through Google Ads API. UI account, link and explicit App
   install-action selection were verified; this is not a complete API ownership audit.
2. **Per-conversion Ads user/click lineage is unavailable** in the inspected UI.
   Cannot join the three cross-app counts to BQ installations. Other app
   interactions, historical bindings, modelled attribution, prior-period clicks or
   a Google import/reporting defect remain possibilities, not findings.
3. **All conv. by time** verified account-wide for each action; campaign allocation
   of the four BD first_opens on that time basis remains unverified.
4. **AdMob server-side consent-mode/message configuration** was not independently
   inspected. No assertion is made that it is enabled identically for both apps.
5. **Current region/user-specific four-consent states** and historical UMP decisions
   cannot be read from BQ storage fields. Investigate on DEV using supported
   regional test mechanisms; no artificial ad clicks, fake PROD conversions or
   retroactive reconstruction of denied identifiers.
6. API attempt for GA4 `googlePlayLinks` returned 404 (unsupported endpoint, not
   evidence of no links); GA4/Firebase UI independently established the actual list.
7. Freshness: no 23 December BQ export and no mature code 78 cohort. Do not wait for
   a new release to investigate the existing consent diagnostic, but do not claim
   the latest release has been evaluated for acquisition attribution yet.

Recommended priority: **controlled DEV four-consent regional verification and a
Google support trace of the cross-app action/import binding**, followed by a
specific proposed correction for approval. Do not delete/reimport conversions,
enable Google signals/personalization, change account goals or relax age/privacy
protections as exploratory fixes. Documentation only is changed in this task.

The export inventory was checked using documented BigQuery metadata views:
[Google Cloud TABLES view](https://cloud.google.com/bigquery/docs/information-schema-tables).
