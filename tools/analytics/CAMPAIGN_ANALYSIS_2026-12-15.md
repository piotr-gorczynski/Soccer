# Campaign report 39 — 15 December 2026

Historical initial checkpoint. The later [production follow-up](PRODUCTION_MONITORING_FOLLOWUP_2026-12-15.md) supersedes pending17.38/freshness assumptions and adds14December export, test exclusions and actual Ads action/AdMob reports.

Read-only analysis at 11:25 Europe/Warsaw. Source XML: Campaign report (39).xml,
8–14 December. GA4 property 503154947, timezone Europe/Warsaw, USD reporting.
Global stream 12096448577; BD stream 15866019828. BigQuery analytics_503154947
latest daily table events_20261213; no 14 December daily/intraday table available.
GA4 window 8–14 December and BQ window 8–13 December are intentionally separate.
No campaigns, conversion actions, budgets, tournament dates or notifications changed.

## Google Ads export

| Campaign | Spend PLN | Conversions | Cost/conversion PLN | Impressions | Clicks | CTR |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Bangladesh Installs | 7.28 | 78 | 0.0933 | 6631 | 220 | 3.32% |
| Global Installs | 9.53 | 231 | 0.0413 | 18616 | 1736 | 9.33% |

Both export rows: Enabled/Eligible, App installs, Maximize Conversions, 1 PLN/day.
Total spend 16.81 PLN. These are exported Conversions, not verified per-action
attributed installs/wins/joins. No conversion-action segmentation is attached.
Do not call cost/conversion proven CPI until installation-only actions are confirmed.
Do not equate conversion rate with clicks-to-installs: App campaigns include other
eligible interactions. Ads conversion dates, modeling and lag differ from GA4/BQ.
Current targeting and pilot status were not reverified live in Ads during this task.

## GA4 — 8–14 December

| Event | Global events / users | BD events / users |
| --- | ---: | ---: |
| first_open | 82 / 82 | 9 / 9 |
| first_game_completed | 63 / 63 | 24 / 24 |
| first_win | 18 / 18 | 8 / 8 |
| login_success | 5 / 3 | 9 / 5 |
| tournament_join_success | 0 / 0 | 1 / 1 |
| tournament_card_impression | 0 / 0 | 184 / 50 |
| tournament_promo_click | 0 / 0 | 7 / 5 |
| first_win_tournament_prompt (all actions) | 0 / 0 | 16 / 8 |
| app_remove | 54 / 54 | 39 / 37 |

These event-specific user counts are not an ordered acquisition cohort. Known
reviewer/owner production activity cannot be completely excluded. No app_exception
row appeared; this is not a clean Crashlytics bill of health or proof of no crashes.

## BigQuery — 8–13 December, known debug/non-PROD metadata excluded

Global: 73 first_open events, 71 identified installations; 65 first_open events
have Google Ads session attribution. 16 identified first_win installations, 14
with Ads session attribution. These are GA4 export session signals, not confirmed
Ads-imported conversion totals. One observed first_open/campaign pair on17.37 has
consented storage, identity and Ads session attribution; too small for a rollout verdict.

Identified Global first_open cohort:71. Subsequently completed a first game55
(77.5%), won15 (21.1%), logged in2 (2.8%), joined0. Scope is events observed by13Dec,
not a fixed follow-up duration. Established users excluded from this cohort.
D1 calendar-day retention:8/58 (13.8%) for mature first_open cohorts8–12Dec;
return defined as session_start/user_engagement/screen_view on the next Warsaw date.
Consent and missing identifiers limit coverage; paid-only retention not computed.
D7 for8–14Dec cohorts is not measurable with exports ending13Dec.

BD:85 first_open events;82 denied analytics/ads storage with no installation ID;
3 identifiable first_open events, all17.37-BD with analytics_storage=Yes and
ads_storage=Yes. All62 firebase_campaign events lack identifiers and have denied
storage. 12 first_win events,6 identifiable installations and6 unidentified events;
8 login_success events from6 installations. No observed BD first_win Ads-session
attribution. Nine first_open events on17.37-BD appear in GA4 through14Dec, but the
BQ post-fix sample through13Dec is only3. These three are not proven campaign users
(the country values are US/unknown). No defensible BD cohort conversion/retention
rate or campaign cost per winner/join can be calculated from this evidence.
The four consent purposes cannot all be read from BQ privacy_info alone.

### Champions Cup funnel

ID l1kAScjn368ivJLLXpgn, per BQ8–13Dec:
- Card:141 events,42 identifiable installations.
- Card click:7 events,4 installations (4/42=9.5% descriptive reach-to-click).
- Post-win prompt:6 shown;5 Not now;1 Join.
- Regulation load:3 events /2 installations; confirmations_visible:1 installation.
- No accept_ready or join_success observed for this tournament in the window.
These are per-stage aggregates with potentially overlapping card/prompt audiences;
not a proven ordered cohort. Exit alone does not establish a crash or backend error.
There is no evidence here proving the reason for abandonment.

The single BD-app tournament_join_success was for jyMdy03nLS11qqtahaDM,
Midnight Madness Cup, whose current PROD configuration is Global. Do not count it
as a Champions Cup or BD campaign success; this is historical client telemetry,
not proof that a new cross-flavour bug was introduced in17.38.

Authoritative PROD read at analysis time: Champions Cup registering,4 participants,
registration16Dec17:59:59Z (23:59:59 Bangladesh), matches18Dec17:59:59Z.
Current membership is not new campaign acquisitions or proof of active participants.
Midnight Madness Cup registering,5 participants. ID caZ8vUWXoge6ENPOTmIl does not
exist in PROD; it was discussed as a DEV test tournament.

## Geography and monetization

GA4 Global new users: Argentina7, Egypt6, Kenya5, Madagascar5, Nigeria5; small
samples, no country-level spend export to calculate quality CPA. Global stream
Bangladesh:0 new users but3 active users; existing cross-border users do not prove
that campaign exclusion is broken. Current Ads geographic exclusions not rechecked.
GA4 totalAdRevenue: Global USD0.041149, BD USD0.008266; analytics-reported revenue,
not reconciled AdMob settlement, not revenue from only paid/new users. No ROAS claim.
app_remove counts are not cohort uninstall rates and must not be divided by Ads
Conversions or first_open from a different cohort/window.

## Recommendation

Keep the current1PLN/day per market while verifying new-release measurement;
no evidence here supports scaling or optimizing directly toward tournament joins.
The main observed bottleneck is tournament intent and completion, not expensive
acquisition. Prioritize a genuine post17.38 cohort, the new Global menu/post-win
flow, and the per-tournament post-win retry, without relaxing eligibility/consent.
Recheck Champions Cup registration completion manually if needed: named participants
and current presence were outside this report, and no notification was sent.
After publication and available daily export, compare version-specific consent,
identity, campaign/session attribution and actual joins. Do not treat 17.38 as live
before confirmed rollout. Import/action-segmented Ads reporting remains necessary
for campaign-attributed first_win, login_success and tournament_join_success CPA.

Official interpretation references:
- https://support.google.com/google-ads/answer/7130502
- https://support.google.com/google-ads/answer/9347141
- https://developers.google.com/analytics/devguides/reporting/data/v1/api-schema

Only aggregate findings retained here. Temporary queries/results are in ignored
mobile/build; no raw identifiers, click IDs, tokens or credential exports included.


## Subsequent origin review and sensitivity correction — 15 December

Historical PROD certificate errors are low-priority monitoring, not P0. The five
raw observations remain preserved, but are likely automated testing with an
unknown operator. They are not confirmed genuine-player failures. No general
emulator or manual-install exclusion is applied. The comparison using only those
two installations is in [the sensitivity report](BD_SUSPECTED_TEST_SENSITIVITY_2026-12-15.md).
For 8–14 December BD: decline responses 7→2, auth errors 15→13, join starts 4→2,
join successes unchanged at 1. Measurable D1/D7 cohorts and Global are unchanged.
This does not alter Ads-attributed conversions or campaign settings.
