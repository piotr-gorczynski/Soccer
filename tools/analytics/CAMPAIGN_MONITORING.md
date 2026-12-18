# PROD acquisition campaign monitoring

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

[Recalculated metrics and repair evidence](BD_SUSPECTED_TEST_SENSITIVITY_2026-12-15.md)
[Aggregate results, both scenarios](BD_SUSPECTED_TEST_SENSITIVITY_2026-12-15.json)
