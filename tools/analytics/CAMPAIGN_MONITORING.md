# PROD acquisition campaign monitoring

## BD Everywhere early checkpoint — 28 December 2026

[Read-only production follow-up](BD_EVERYWHERE_FOLLOWUP_2026-12-28.md): BQ ends
27 December, GA4 has incomplete 28 December data. Treat 27–28 December as the
activation transition, not a clean post-change cohort. Pre-change 20–26 December
BD first_open: 54/56 both storage signals Yes; transition 27 December: 4/4.
For Bangladesh-country traffic these are 41/42 and 4/4. Exact BD campaign session
attribution existed before activation (three first_open) and on 27 December (two).
Today's GA4 has two first_open, one explicitly associated with campaign 24360439893.
No causal uplift or Ads conversion-import success is established. BQ does not
expose ad_user_data/ad_personalization; known test identities were not joined in
this aggregate checkpoint. GA4/BQ 27 December attribution differs and needs recheck.
See the report for scope, version detail and remaining verification.

## Current baseline — owner changes on 6 December 2026

This section supersedes the older active-campaign table below. Verified read-only
in Google Ads account 615-948-1090 on 2026-12-06. Settings were not modified.

| Field | Global active campaign | Bangladesh active campaign |
| --- | --- | --- |
| Current name | Gridline Soccer Global Installs | Gridline Soccer Bangladesh Installs |
| Previous name | Soccer2 promo 1 | Not independently established in this check |
| Existing campaign ID | 21693285723 (same ID after rename) | 24360439893 |
| Package / environment | piotr_gorczynski.soccer2 / PROD | piotr_gorczynski.soccer2.bd / PROD |
| Daily budget | 1 PLN | 1 PLN (reduced from 6 PLN) |
| Bidding | Maximize conversions for installs | Maximize conversions for installs |
| Target CPI | None; optional target CPI unchecked | None; optional target CPI unchecked |
| Acquisition approach | Install volume / All users | Install volume / All users |
| Geography | All countries/territories subject to exclusions; Bangladesh explicitly excluded | Bangladesh only |
| Current status | Enabled; Eligible (Learning) | Enabled; Eligible (Learning) |
| Reactivation | 4 December 2026, retained historical milestone | 6 December 2026, 18:01:37 CET |

Total active configured daily budget: **2 PLN/day**. This is the sum of daily
budgets, not a claim that each calendar day's billed spend must equal 2 PLN.

### Exact Change history timestamps

Times below are Google Ads account time: **CET (UTC+01:00)**, matching
Europe/Warsaw on these dates. All recorded changes used Web client (manual).

| Timestamp CET | Timestamp UTC | Campaign | Verified change |
| --- | --- | --- | --- |
| 2026-12-06 18:01:14 | 2026-12-06 17:01:14Z | Bangladesh 24360439893 | Daily budget decreased from 6 PLN to 1 PLN |
| 2026-12-06 18:01:37 | 2026-12-06 17:01:37Z | Bangladesh 24360439893 | Paused → active |
| 2026-12-06 18:06:38 | 2026-12-06 17:06:38Z | Bangladesh 24360439893 | Bid strategy Target CPA → Maximize conversions; previous target 0.30 PLN; optimization goal changed to install conversion volume without target CPI |
| 2026-12-06 18:07:46 | 2026-12-06 17:07:46Z | Global 21693285723 | Campaign and budget names Soccer2 promo 1 → Gridline Soccer Global Installs; existing campaign ID retained |

The Global strategy was already Maximize conversions for installs with no target
CPI when verified on 4 December (see historical section). Do not invent a new
Global bidding-change timestamp on 6 December. Its rename is confirmed, while
6 December is the owner's chosen **comparison** baseline for both campaigns.
The exact Bangladesh rename timestamp was not visible in the history retrieved;
its current name is verified, but a precise rename time remains unverified.

### Paused quality-acquisition pilot — preserve separately

`Gridline Soccer BD - Tournament Players`, campaign **24579296399**, is still
paused: its campaign UI explicitly says the simulator is unavailable because the
campaign is paused. Retained configured budget is 5 PLN/day, excluded from the
active 2 PLN/day total. Do not delete, reactivate, rename or combine this pilot's
history with campaign 24360439893. Its install-volume / first_win quality-event
experiment remains a separate historical comparator. Existing exports, including
the 4 December report, remain historical snapshots with their original data
windows and attribution limitations; don't overwrite them with today's totals.

### Comparison windows and next assessment

- Use **6 December 2026** as the new bidding-strategy comparison baseline.
  Treat 6 December as a transition day. For exact BD post-strategy analysis, start
  at 18:06:38 CET; its first minutes after reactivation used the previous strategy.
  Daily-only reports must label 6 December mixed, not a complete new-strategy day.
- Keep pre-6 December results separate. Global's 4–5 December reactivation period
  is historical; Global's rename does not reset its campaign ID or attribution.
- Next weekly comparative assessment: **13 December 2026**, using 6–12 December
  daily results (transition day labeled), plus partial 13 December separately if
  useful. State freshness, conversion lag, limited budget and Learning status.
- For a 6 December first_open cohort, calendar-day D1 is 7 December and D7 is
  13 December. D7 on assessment day is incomplete until that day and processing
  finish; do not report the entire week's D7 as mature. Later cohorts mature later.
- Report Global and Bangladesh separately: attributed installs, spend, CPI,
  first_win, login_success, tournament_join_success, measurable D1/D7 retention,
  country, app version and AdMob revenue where available. Continue the detailed
  measurement/consent/attribution safeguards below. Secondary events belong in
  All conversions segmented by action; do not mistake total Conversions for wins.
- This task changes documentation only. The assessment date is recorded here;
  no automatic schedule or campaign change was created.

## Historical baseline: Global reactivation — 4 December 2026

The owner manually reactivated the existing Global campaign on 2026-12-04
(Europe/Warsaw). The exact reactivation time has not been supplied. Treat this
date as a partial transition day; use Change history to resolve the timestamp
before claiming exact post-reactivation attribution. Do not mix earlier results
into the new period. This is a reactivation, not a new campaign creation.

| Field | Global | Bangladesh |
| --- | --- | --- |
| Campaign | Soccer2 promo 1 | Gridline Soccer BD - Tournament Players |
| Campaign ID | 21693285723 | 24579296399 |
| Android package | piotr_gorczynski.soccer2 | piotr_gorczynski.soccer2.bd |
| Backend | PROD | PROD |
| Monitoring period | From 2026-12-04 reactivation | Separate pilot from 2026-11-30 |
| Daily budget | 1 PLN, verified 2026-12-04 | Last authorized baseline: 5 PLN; recheck on reporting |
| Acquisition approach | Install volume / All users | Install volume / Users likely to perform an in-app action; first_win quality action |
| Geography | All countries/territories subject to exclusions; Bangladesh explicitly excluded | Bangladesh |

Global's purpose is continuous, low-cost acquisition outside Bangladesh. Report
the two campaigns separately, including separate totals and acquisition cohorts.
Do not modify campaign status, budgets, bidding, targeting, conversion goals or
imports without explicit owner approval.

## Read-only Google Ads verification — 2026-12-04

Verified in the signed-in Google Ads UI:

- Global campaign Enabled / Eligible, budget PLN1.00/day.
- Bangladesh appears explicitly under **Excluded locations**, among 10 exclusions.
  Recheck this in every future campaign analysis. Distinguish Ads geographic
  delivery from GA4 country; a Global app user in Bangladesh does not by itself
  prove advertising leakage.
- Languages: All languages. Bidding: Install volume / All users; maximize
  conversions for installs, optional target CPI unchecked.
- Selected installation action: `Soccer 2 (Android) installs 2024-09-13T07:02:18.036`,
  Google Play. In All conversions it is enabled, Primary, One, 30-day click window,
  included in account-level goals. Tracking status: Awaiting conversions.
- Global Firebase `First open` is enabled, Secondary, One, 30-day click window,
  excluded from account-level goals; Awaiting conversions.
- Across all 25 listed account conversion actions, no Global `first_win`,
  `first_game_completed`, `login_success` or `tournament_join_success` action was
  present. The similarly named BD actions are not Global measurements. Report
  these Global events through GA4/BigQuery; Ads-attributed action measurement is
  currently a gap. Do not import them or change account goals automatically.
- Global `ad_impression` Firebase action exists, Primary but not in account-level
  goals, tracking status Awaiting conversions. Its Ads conversion value is not a
  verified AdMob revenue report and must not be used as one.
- Historical install attribution exists, but this does not verify attribution
  after today's reactivation. Historical totals viewed in the UI were deliberately
  not recorded as new-period performance. Await fresh, mature attributed installs
  and compare their campaign/action identity, date and package. Tracking status
  alone is insufficient to declare attribution either broken or healthy.

No campaign settings, conversion actions or targeting were changed during this
verification. No scheduled monitoring job was created.

## Required sections in every future campaign analysis

### Authorized conversion import — 4 December 2026

After the initial verification above, the owner explicitly authorized matching
Global's secondary measurements to BD. Imported exactly three Firebase actions
for `piotr_gorczynski.soccer2` (without `.bd`):

| Event | Category | Optimization | Count | Click window | Account-level goals |
| --- | --- | --- | --- | --- | --- |
| first_win | Engagement | Secondary | Every | 90 days | No |
| login_success | Engagement | Secondary | Every | 90 days | No |
| tournament_join_success | Sign-up | Secondary | Every | 90 days | No |

Verified all three persisted in All conversions; account action count increased
from 25 to 28. Each newly imported action shows Awaiting conversions and zero
attributed conversions at verification. The import selector listed Global
first_win as Inactive, login_success and tournament_join_success as Active.
Import success does not prove new attributed events are arriving. Record this
import date separately from campaign reactivation; do not assume historical
Ads conversions will be backfilled. Compare using All conversions segmented by
conversion action and app, not the aggregate Conversions column. Every counts
events, not unique converters, especially for repeated logins and multiple
tournament joins. No campaign bidding, budget, geographic targeting or existing
account-default goal settings were changed. No app/backend deployment is needed.

The earlier missing-import finding is historical and is superseded by this entry.

1. **Google Ads, per campaign:** spend (PLN), attributed installs, CPI, daily
   results, campaign/conversion-action identity, geography, date range and data
   freshness. Keep 4 December reactivation as historical; use the 6 December
   comparison baseline and transition-day rules above for the current comparison.
   Do not substitute GA4 first_open for attributed installs or double-count
   Google Play installs and Firebase first_open as separate acquired users.
2. **GA4 and BigQuery, per app package/verified stream:** first_open,
   first_game_completed, first_win, login_success, tournament_join_success,
   country, version and acquisition source. BD stream is 15866019828; resolve
   Global's actual stream from authoritative metadata/package before querying.
   Never implement Global as simply "not the BD stream". Separate organic,
   unattributed, paid and known test traffic where supported by evidence.
3. **Retention:** cohort on first_open after reactivation; D1/D7 = observed
   returning identified installations / measurable identified installations in
   the mature cohort. Report the identity coverage and cohort size. Missing
   user_pseudo_id/consent means unmeasurable, not zero retention. For a 4 December
   calendar-day cohort, D1 is 5 December and D7 is 11 December; allow processing
   delay and report incomplete cohorts as pending. Do not claim these figures
   on reactivation day. Explain calendar-day versus rolling-window definitions.
4. **AdMob:** report Global revenue and currency from the actual AdMob app/report
   when accessible. Separately label GA4 publisherAdRevenue/ad_impression values
   as analytics estimates; verify linkage, units and currency before comparison.
   Separate total Global app revenue from revenue attributable to the new cohort;
   do not calculate campaign ROAS from all existing users' revenue.
5. **Integrity:** confirm Bangladesh exclusion; inspect Ads conversion tracking
   status, new attributed installs and campaign identifiers in analytics. Report
   attribution gaps explicitly. GA4 raw events are not Ads-attributed conversions.
   Check for crashes, sign-up failures, app_remove and onboarding drop-offs using
   matching date windows, without treating app_remove / first_open as a cohort
   uninstall rate.

Global age/consent protections can disable optional analytics and ads (including
for ages 13–17). Explain this coverage limitation when comparing flavours; never
infer an individual player's age from missing analytics or revenue.

Each analysis must state query time, account/property timezone, latest available
BigQuery table, provisional days, attribution lag and missing access/data. Preserve
only necessary aggregates or privacy-safe exports under the existing retention
policy; do not put credentials, raw UID, FCM tokens or personal player data here.

## Pending measurement baseline — Analytics consent fix, 12 December 2026

17.36 / 17.36-BD (72) are already in Production (100% rollout, verified in Play
Console on 12 December). The local consent lifecycle change is not part of those
published artifacts. Do not label 17.36 or 12 December as its post-fix baseline.
Set the new measurement baseline only after an approved subsequent Android release
actually reaches production, separating package, version, consent coverage and
genuine acquisition cohorts from prior releases and DEV/debug traffic.

After the owner removed the prior PROD installation, BD DEV physical verification
on SM-A505FN confirmed UMP OBTAINED (1114), granted storage via explicit choices,
post-resolution Analytics startup, restart persistence, and DebugView receipt of
first_game_completed and first_win from a normal local game on 12 December.
Completed login_success was subsequently observed in DEV DebugView (15:12:35).
Manual withdrawal produced effective denial for all four purposes, persisted after
restart; gameplay and the test account remained functional with collection disabled.
Global DEV remains blocked by Play Age Signals APP_NOT_OWNED (-9), reproduced on
both the sideload and the Google Play Internal App Sharing installation.
Automatic first_open, acquisition/Ads attribution and the remaining physical matrix
are still unverified. These DEV events are test traffic, never campaign conversions.
See docs/ANALYTICS_ATTRIBUTION_VERIFICATION_2026-12-11.md. After physical verification
and release, inspect permitted identifier coverage, first acquisition/session
attribution and Ads-attributed conversions separately using genuine Play traffic.
No campaigns, conversion actions or budgets were changed.

13 December distribution checkpoint: with owner approval, Global
17.36-DEV-AGE-TEST / code 73 was published ONLY to regular Internal testing,
using Firebase DEV. Only the gorczynski adult tester list is selected. Normal
Play signing SHA-1/SHA-256 are now registered in DEV. On 13 December the owner
approved removing the disposable IAS Global DEV installation. Regular Play code 73
was installed on SM-A505FN, and its Play signature and DEV resources were verified.
At 10:14:06 real applicable-features and age-signals callbacks succeeded; the local
age declaration remains for the owner to choose. The downstream Global consent/
DebugView matrix is still pending. This is not a new PROD campaign
measurement baseline. Production remains 17.36 / 72; code 73 must never be promoted
as a PROD artifact. A subsequent production code needs a fresh catalog check.


13 December DEV verification: Global Internal testing code 73 passed real Age Signals, owner-selected denial/grant/withdrawal with restart persistence, DEV DebugView first_open, first_game_completed, first_win and login_success. FCM registration confirmed in DEV. PROD attribution baseline is unchanged; this does not verify Google Ads conversions. Full evidence and remaining coverage gaps: docs/ANALYTICS_ATTRIBUTION_VERIFICATION_2026-12-11.md.


### Prepared measurement release — 13 December 2026

17.37 / 17.37-BD (74) prepared, not published. Current production remains
17.36 / 17.36-BD (72); Internal Global 73 remains DEV ONLY and is never a
production comparison cohort. Both DEV regression builds/tests passed. Global
offline UMP refresh passed physically without collection or gameplay blocking.
Use actual future production rollout time as the new consent measurement baseline;
keep markets and versions separate. Google Ads attribution still unverified until
genuine production traffic, completed GA4 processing/BQ export and Ads attribution.
No campaign/conversion/budget changes made. No backend deployment required.


13 December 15:08 Warsaw: approved Global DEV code 74 published to Internal testing only. Normal 17.37 / 17.37-BD production candidate is now code 75; production still 17.36 / 17.36-BD (72). Internal update verification pending USB recovery. This is not a new production measurement baseline and does not verify Ads attribution.

Global Internal 73 → 74 update subsequently verified physically on SM-A505FN: retained anonymous session/settings/tournament membership/denied consent; real Age callbacks and FCM registration passed. No collection enabled before UMP refresh observed. This is DEV evidence only; production and Ads measurement baseline remain unchanged.


Earlier13 December readiness: GO for code promotion to TEST only; full production verification incomplete (enabled-state physical migration, BD provider installation safety, genuine regional/parental cases). Production candidate remains 17.37/17.37-BD / 75; current Play PROD remains 72. All20client callables plus service-check/clock dependencies ACTIVE on PROD. No new backend deployment required, no campaign settings changed. Production acquisition attribution remains post-release; no new PROD measurement baseline yet. See final verification report.

13 December evening: BD DEV provider/FCM checks and local debug72→74 enabled-state
consent migration passed after explicit owner authorization for local test-data
replacement. Data originated on74 before debug downgrade to72; this is SDK/runtime
migration evidence, not Play install attribution. Current UMP refresh preceded
Analytics initialization despite persisted enable flags. Technical recommendation
is now GO for PROD with documented residual regional/parental/Global combined
migration coverage limits. No production publication or campaign changes occurred.
75 remains reserved for production. Use actual future rollout time as measurement
baseline; exclude DEV/debug traffic and evaluate genuine Ads conversions separately
from SDK event collection/GA4 acquisition/session attribution and export delays.


## Measurement checkpoint — 15 December 2026

Owner confirmed17.37 /17.37-BD (75) production on14December (reported live since
13December); exact rollout timestamp not independently reverified in this analysis.
17.38 /17.38-BD (76) submitted for review, not confirmed published. Do not attribute
8–14December results to17.38. Early17.37-BD first_open identity/storage improvement
is observable (BQ3, GA4 9), but BD campaign attribution remains unverified.
See [report39 analysis](CAMPAIGN_ANALYSIS_2026-12-15.md) for separate Ads8–14Dec,
GA4 8–14Dec and BQ8–13Dec results and limitations. No campaign settings changed.


## Follow-up — 15 December 2026, confirmed rollout and action attribution

This checkpoint supersedes the earlier same-day pending-review/freshness assumptions.
Play Console confirms76/17.38-BD PROD100%, released15Dec10:45; Global76/17.38
PROD100%, released15Dec10:55 (console display times; timezone not labeled). Use
15Dec as transition day and16Dec as first complete calendar baseline; version-filter
all evaluations. Latest BQ table is now events_20261214 (arrived during investigation).

Ads8–14Dec action segmentation:Global231GooglePlay install Conversions (232Allconv.),
54Global first_open,12first_win,2login_success,0joins; BD78install,0own first_open/
win/login/join attributed conversions. Both markets' win/login/join are imported
Enabled Secondary, as intended. A separate3BD first_open are credited to the Global
campaign; unresolved cross-app attribution anomaly, not BD-campaign success.

Clean BQ17.37-BD cohort:8identified/consented first_open,1with correct BD24360439893
session attribution; olderBD85first_open lack identity. This is partial attribution
improvement, not proof of imported BD action conversions. Genuine newer cohort tiny.

64invitation events:61known owner/test,3other user interacting with owner;0accepted/
started/completed. Exclude these from spontaneous demand. BD17.36Google logged2
ERROR_INVALID_CERT_HASH errors for1installation; anonymous fallback succeeded before
regulation abandonment. Origin follow-up identifies sdk_gphone_arm64 and a short
exhaustive UI journey, classified as likely automated testing (operator unconfirmed),
not confirmed genuine-player onboarding failure. All5historical errors are from2
such installations; none is confirmed external Google Play acquisition or owner
Samsung testing. Keep raw observations separate from confirmed-player metrics.
Do not interpret voluntary exits as backend crashes. See
[origin review](../../docs/BD_CERT_ERROR_ORIGIN_REVIEW_2026-12-15.md).

Champions Cup4participants,1current push target(john),0matches. john has returned
(activity13Dec,Auth access15Dec), despite prior app_remove. Other3NotRegistered/no
target. No notification or deadline change. Actual AdMob8–14Dec:Global79impressions/
~USD0.09/eCPM1.17;BD22/~USD0.01/eCPM0.62. Estimated earnings, not finalized profit.

Full evidence, anonymous journeys, retention limitations and raw-vs-clean distinctions:
[follow-up report](PRODUCTION_MONITORING_FOLLOWUP_2026-12-15.md).
[Ads action export](ADS_CONVERSION_ACTIONS_2026-12-08_14.csv).
No campaign settings, code, production data or budgets modified. No push sent.


## Authorized certificate repair and historical sensitivity — 15 December 2026

Historical PROD `INVALID_CERT_HASH`: **low-priority monitoring**, superseding P0.
Preserve all five errors across two installations as raw observations; classify
separately as likely automated test activity, operator unknown. No confirmed
external Google Play-installed player case was found. Do not blanket-exclude
emulators or `manual_install`; this comparison uses only the two reviewed IDs.

DEV BD repair applied with owner authorization: added the missing local release
SHA-1/SHA-256 and debug SHA-256. Read-back complete; release/debug public Firebase
Auth certificate checks both HTTP 200. TEST and PROD certificate sets unchanged.
Nine targeted tests pass. No app release, backend deployment, OAuth provider
change, campaign change or production-data mutation.

Sensitivity (raw exports before other known-owner exclusions), 8–14 December BD:
- sign_up_error: 15 → 13 events; certificate errors specifically 2 → 0.
- signup_decline_reason: 7 → 2 events (2 → 1 identifiable installations).
- auth_cancelled: 4 → 2; login_success: 9 → 8.
- tournament_join_start: 4 → 2 events (3 → 2 installations).
- tournament_join_success: 1 → 1. No successful registration removed.
- Active installation IDs: 64 → 63. Measurable first_open D1/D7 unchanged.

Full 15 November–14 December BD: 63 → 58 sign_up_error, 31 → 21 decline
responses, 28 → 25 join starts, 16 → 16 join successes. Exactly 438 events are
removed only in the sensitivity scenario. Global aggregates remain unchanged.
Raw results are retained; neither scenario proves all remaining traffic genuine.
These BQ counts do not replace GA4 modeled users/retention or Ads conversions.

Previous Play key comparison completed 16 December using fingerprints supplied
by the owner from Previous app signing keys (100% install base): SHA-1
94a9a24a56ccc3e50b295fcff2d44093cdddfdcf; SHA-256
451ad58133f68d4c51e2c37e8ee2d3952ca08160c258023e8dd11c513eda5002.
Fresh read-only PROD checks confirm both Firebase registrations, matching BD
Android OAuth client and HTTP200 public Auth certificate validation. No PROD/TEST
configuration change needed. This is fingerprint comparison using owner-provided
Play values, not independent DER retrieval or verification of new quantum keys.
Historical errors remain low-priority monitoring with unknown test operator;
the actual signer of the two historical installations is still unavailable.

## Weekly checkpoint — 24 December 2026

Owner confirmed both 17.40 / 17.40-BD (78) are now PROD. GA4 first observations
are on 23 December: transition day, first full calendar day is 24 December;
do not treat the whole 17–23 December week as code 78 exposure. Exact Play
publication times were not independently established.

Read-only results: [weekly report](CAMPAIGN_ANALYSIS_2026-12-24.md).
Ads/GA4/logs cover 17–23 December; BQ has daily tables only through 22 December,
with a final HTTP 404 check for the 23 December table. No intraday table exists.

- Live Ads Global: 9.13 PLN, 191 installation conversions, CPI 0.0478 PLN;
  15 first_win, six login_success, eight tournament_join_success All conv.
- Live Ads BD: 7.22 PLN, 77 installations, CPI 0.0938 PLN; no reported own-app
  first_open/win/login/join conversions. The attachment's zero cost on conversion
  segments is not zero campaign spend. Account total 16.36 PLN differs from the
  sum of rounded campaign costs by one grosz.
- Both campaigns Enabled/Eligible, 1 PLN/day each. Global's Bangladesh exclusion
  independently rechecked in its location panel; settings closed without saving.
  Three BD first_open All conv. remain credited to Global: unresolved cross-app
  attribution anomaly, not proof of geographic targeting leakage.
- BQ 17–22 December after known owner/reviewer exclusions: Global new cohort
  63 devices, 55 first completions, 14 first wins, seven successful joiners;
  BD 40, 27, four and one. These are milestones after first_open, not necessarily
  one mandatory sequence. Raw/sensitivity views retained; no blanket manual-install
  or emulator exclusion. Known-owner/reviewer removal affects 494 week events.
- D1 for 17–21 December cohorts: Global 8/57 (14.0%), BD 2/32 (6.25%). Mature
  D7 for 10–15 December cohorts: Global 4/67 (6.0%), BD 0/15. Current-week D7
  is not mature; small, identifiable cohorts do not measure all unconsented users.
- Newer BD consented first_open identities are now present; correct BD session
  campaign is seen on three 17.38-BD first_open, one first_win and two join events
  from one device. This still does not establish imported Ads action attribution.
- Crashlytics, both packages/all issue states/Crashes, 17–23 December UTC: no issues,
  crash-free users/sessions displayed 100%. GA4/BQ app_exception also absent.
  Code 78 adoption is too small/new for a long-term stability conclusion.
- Backend has three ERROR entries rejecting invalid GET requests to checknickname;
  other warnings are related HTTP400 and missing X-Secret-Key requests. No new
  unhandled runtime/match-flow crash or 5xx outage identified in this inspection.
- Two additional 17.38-BD INVALID_CERT_HASH events on 19 December are from two
  US/en-us/Android11/manual_install installations with matching 33-event journey
  compositions. Model is unavailable; operator/test origin is not confirmed.
  They remain in primary statistics. No confirmed external Google Play case,
  no certificate modification, no blanket test exclusion.
- Firestore: 30 invitations, 22 expired/five cancelled/three accepted; 27 involve
  the owner. Three independent-player invitations are two cancelled/one expired.
  Two completed running Global fixtures both involve the owner, so no independent
  accepted-player pair is demonstrated by these records.
- Current BD Winter Victory Cup: two participants, including reviewer john; only
  Player98TXYP is outside the known test/reviewer set and has a stored push target.
  Registration ends 28 December 23:59:59 Bangladesh. Global future cups have ten
  and six participants (nine and five outside the known owner/reviewer set).

Recommendation: keep low-budget Global acquisition, do not increase BD spend yet;
prioritize the BD Ads attribution gap, early play/win drop-off and actual match
coordination. No campaign, backend, production data, deadline or notification changes.

[Recalculated metrics and repair evidence](BD_SUSPECTED_TEST_SENSITIVITY_2026-12-15.md)
[Aggregate results, both scenarios](BD_SUSPECTED_TEST_SENSITIVITY_2026-12-15.json)

## BD attribution root-cause follow-up — 24 December 2026

Read-only configuration and journey audit:
[full comparison and evidence](BD_ADS_ATTRIBUTION_INVESTIGATION_2026-12-24.md).
No campaigns, conversion actions, consent policies, production data or code changed.

- Confirmed correct campaign packages, actual mobile-app associations for all four
  Firebase conversion actions per app, Firebase PROD app IDs and GA4 streams.
  Both campaigns explicitly optimize their own Google Play installation action.
  Quality actions remain Secondary / Every / 90 days; first_open Secondary / One /
  30 days. All are enabled, created before the observation period. Awaiting
  conversions is not rejection or absence of import.
- Auto-tagging is enabled. Property 503154947 is linked to Ads customer 6159481090;
  all four key events are configured. Formal Ads conversion-tracking customer/MCC
  ownership and low-level campaign goal resources remain unverified via API.
- **New confirmed diagnostic difference:** GA4 Global consent stream Excellent;
  BD Urgent, specifically ad_user_data needs attention, with a zero-consent warning
  also outside EEA. Both storage signals can be Yes while advertiser-data consent
  remains denied. Shared code has storage-only NOT_REQUIRED fallback and denied
  advertiser defaults unless supported explicit UMP choices update them.
  This is a credible contributor, not proof of each historical user's four states
  or a complete explanation of the cross-app anomaly. Do not blanket-grant consent.
- Ads' separate Consent Mode diagnostic is Excellent for EEA and lists both apps
  as sending consented data; BD EEA row is 100%, dated 23 December. Its regional
  scope does not resolve the Bangladesh-region warning. GA4 automatic consent
  labelling is No for both apps; no setting was saved.
- Another confirmed difference: only Global has a GA4 Google Play product link.
  Firebase reports 1/2 apps linked; BD shows No matching Google Play app. This
  purchase/subscription integration is not a proven cause of missing first_open,
  win, login or join attribution. Investigate matching/permissions separately.
- Conversion-time account totals for 17–23 December: Global first_open 45,
  first_win 17, login 7, join 9; BD first_open 4, win/login/join0. Date semantics matter
  but do not eliminate missing BD quality conversions. These are account totals;
  the four BD first_opens were not allocated to campaigns on that time basis.
  Interaction-date reporting still shows three BD first_open under Global.
- BQ still ends at 22 December. Among consented Play installs outside known
  owner/reviewer identities, 17–22 December: Global 63 first_opens, 56 exact Global
  campaign matches; BD 37, three exact BD matches. The prior BD 40 includes three
  manual installations and remains valid for its broader cohort.
- One 17 December BD Play journey has exact campaign 24360439893 across first_open,
  firebase_campaign (click ID present), first_win, anonymous login and two joins.
  This confirms collection and session campaign attribution, not Ads attribution.
  Raw click/install/FCM identifiers are not included in the report.
- No wrong-package Firebase initialization or BD events labelled with Global
  campaign ID found in the 3–22 December BQ extraction. Cross-app Ads counts remain
  unresolved; Global still explicitly excludes Bangladesh. Do not infer targeting
  leakage or intended cross-app behaviour without the credited-interaction trace.

Next investigation: controlled DEV regional four-consent verification and Google
support trace of action 7806590351 / original Firebase App ID binding, with the
other action IDs and UTC journey timestamps supplied in the full report. No
support request sent. Any code/consent correction requires a separate proposal;
no new Android release is justified solely by the visible import settings.

## Controlled DEV consent checkpoint — 24 December 2026

[Physical SDK evidence, matrix and proposed correction](../../docs/DEV_CONSENT_INVESTIGATION_2026-12-24.md).
SM-A505FN only; both DEV APKs built, Firebase DEV verified. No production settings,
consent configuration, Ads actions/budgets, tournaments or releases changed.

- Confirmed AdMob advertising Consent Mode ON, analytics Consent Mode OFF; both
  packages selected in the same Published message. **Geography is EEA/UK/Switzerland
  only**, Everywhere available but not selected. No setting saved/published.
- Actual BD SDK verbose logs: EEA refusal D/D/D/D, acceptance G/G/G/G, withdrawal
  D/D/D/D, restart persistence. Fresh official non-EEA simulation returns
  NOT_REQUIRED /3334 and SDK **analytics/ad storage G/G, ad-user-data/personalization
  D/D**. This confirms the mechanism rather than inferring it from BQ storage fields.
- Returning refusal remains denied after simulated regional transition. Prior EEA
  acceptance does not guarantee advertiser grants outside scope: UMP/SDK applied
  advertiser denials on the observed non-EEA refresh. Do not blanket-regrant them.
- Separate physical finding: after previous legitimate grant and offline UMP
  refresh failure, Measurement initialized enabled without the application gate's
  authorization marker; MobileAds initialized too. This contradicts the stronger
  documented SDK-wide startup claim, although consent remained legitimately
  granted and no offline delivery or overridden refusal was established.
  Exact internal SDK call origin is not stack-traced; cached canRequestAds path
  is the supported hypothesis. Global network equivalent reproduced26 December.
- Focused existing regression: BD35 passed/8 Global-only skips; Global43 passed,
  no failures. Mock tests do not certify SDK-side automatic initialization.
- Global adult comparison completed26 December after owner confirmed18+: fresh
  and returning simulated non-EEA G/G/D/D; EEA acceptance G/G/G/G; withdrawal,
  restart and refusal-to-non-EEA D/D/D/D. Actual SDK logs, not just app calculations.
  The mechanism is shared across flavours. Different regional traffic mix remains
  a hypothesis for historical differences, not proof of attribution root cause.
  Fresh-data Global initial refusal, accepted-to-non-EEA Global transition and new
  physical restricted-age transitions were not completed in this run. Real
  Bangladesh-region and production Google Ads attribution remain unverified.
- Smallest correction candidate: separate BD UMP message with **Everywhere** and
  actual opt-in/refusal/withdrawal, suitable transparent English/Bengali wording,
  keeping Global's existing scope. No automatic advertising grant. This may need
  no Android release; optional-SDK startup gating would be a separate client fix.

**Business objective unchanged:** continue Bangladesh toward a genuinely played
tournament, eligible winner and completed payout. Consent/attribution repair is
technical measurement work, not evidence that that business milestone is achieved.

## BD UMP Everywhere preparation — 27 December 2026

[Isolated DEV form, SDK evidence and activation blockers](../../docs/BD_UMP_EVERYWHERE_DEV_2026-12-27.md).

- Created an unlisted **DEV-only** AdMob application and published Everywhere
  message only for its new App ID. Existing shared PROD/Global message, account
  consent settings, campaigns, conversion actions and budgets remain unchanged.
- Temporary local BD DEV Debug fixture uses Firebase DEV and Google's sample ad
  unit. Merged and packaged manifests verify the isolated AdMob ID; tracked
  runtime/build source restored after compiling. No Android publication/deployment.
- Actual current-network form (gdprApplies=1): no Measurement before first choice;
  granular refusal D/D/D/D, acceptance G/G/G/G, accepted restart, withdrawal and
  denied restart verified with SDK verbose logs.
- Non-EEA debug still returned NOT_REQUIRED/3334. Google's SDK team documents
  that OTHER debug geography suppresses messaging: this does **not** prove actual
  Everywhere failure or successful real Bangladesh delivery. Reinterpret earlier
  simulated results as debug-path evidence; historical attribution remains open.
- Configured first-page Do not consent=On/all regions initially lagged in the
  retrieved form, then appeared after re-fetch. Actual button tested at20:07:18:
  all four signals denied, collection=false. Granular refusal/withdrawal passed
  too. Delayed propagation is consistent; the exact cache layer was not diagnosed.
- Bengali is not a supported European-message language in the UI/official list.
  English fallback and a real non-EEA DEV observation require review before any
  production activation. No automatic advertiser consent grant is proposed.

The Bangladesh tournament/winner/payout objective continues independently of
consent-measurement work. No campaign performance improvement is claimed here.

## BD-IP VPN consent verification passed — 27 December 2026, 20:45–20:49

[Physical test evidence and limits](../../docs/BD_UMP_EVERYWHERE_DEV_2026-12-27.md).

- Installed free BBVPN6.5.3 from Google Play on the authorized SM-A505FN; no
  account, paid plan, trial or purchase. Selected Bangladesh/Dhaka; Android tunnel
  active and independent HTTPS country-only checks returned **BD** before/after.
- Existing isolated BD DEV UMP App ID/Firebase DEV only; geography0 (no debug
  country), fresh local DEV data. Actual Everywhere form arrived with Consent,
  Do not consent and Manage options. No Analytics initialization before choice.
- Actual Firebase SDK states: first-page refusal D/D/D/D, acceptance G/G/G/G,
  accepted restart preserved grants, withdrawal D/D/D/D, denied restart preserved
  refusal. No manual fabrication of consent or advertising conversions.
- This closes the **VPN-based** delivery test. It is not a physical Bangladesh
  mobile-network verification or proof of Google's exact country classification;
  UMP gdprApplies=1 under Everywhere is not a country/jurisdiction determination.
- VPN disconnected normally and app stopped; network/diagnostics restored. BD DEV
  final state denied2224/Measurement disabled. VPN remains installed, disconnected.
- Production/Global consent messages, campaigns, conversion actions and backend
  unchanged. No release/version changes. Production message activation still
  requires approval and an English-only/Bengali-language decision. Google Ads
  attribution remains unverified until genuine post-change acquisition is observed.

## BD PROD UMP Everywhere activated — follow-up verified 28 December 2026

[Activation, Global isolation and refusal-preservation evidence](../../docs/BD_UMP_PROD_ACTIVATION_2026-12-28.md).

- Owner accepted English-only and authorized production activation. Published
  **Gridline Soccer Bangladesh PROD - Everywhere - English** for production BD
  App ID6764582760 only; Everywhere and first-page refusal/all regions verified
  by reopening the saved message. No automatic advertiser grant or consent reset.
- Removed only BD from the former shared message. **Soccer 2 GDPR Consent** stays
  Published for Global App ID3266191463, with original content/buttons and
  EEA/UK/Switzerland scope unchanged. Its modified date reflects BD detachment.
  The isolated DEV test message remains separate and unchanged.
- UI last-modified date27 December; exact server publish time not exposed.
  Follow-up began28 December10:54Z. Keep transition days separate in comparison;
  do not invent a precise attribution cutoff. AdMob propagation may take an hour.
- Existing DEV refusal2224 and four denials survived an in-place standard DEV APK
  replacement using the production BD AdMob App ID and Firebase DEV. Final live
  no-reset refresh **passed28 December11:56Z** after owner unlocked SM-A505FN:
  UMP2224/TCF refusal retained, all four effective SDK consents denied, collection
  disabled, menu shown without asking again. Actual SDK logs, not just stored prefs.
- No Android/backend deployment, Firebase PROD data, campaign, conversion action
  or budget changes. Actual production Google Ads attribution remains unverified.
