# PROD weekly monitoring — 24 December 2026

Read-only inspection. No application/backend changes, campaign changes, production
data writes, tournament changes or notifications. Local aggregate documentation only.

Follow-up: [BD attribution configuration and consent investigation](BD_ADS_ATTRIBUTION_INVESTIGATION_2026-12-24.md)
adds actual Ads action IDs, conversion-time counts and a confirmed BD-specific
ad_user_data diagnostic warning. The cross-app reporting cause remains unresolved.

## Coverage and measurement boundaries

- Google Ads attachment: `Campaign report (40).xml`, 17–23 December. Live Ads
  campaign table verified for the same dates, account 615-948-1090, CET.
- GA4 Data API property 503154947: 17–23 December, Europe/Warsaw. Values remain
  subject to processing and attribution updates.
- BigQuery: latest daily table `events_20261222`; no intraday export or 23 December
  daily table. A final direct table check returned HTTP 404. Behavioural window is
  **17–22 December**, with 3–22 December lookback for cohorts/account correlation.
  The main extraction scanned 5,744,788 bytes and returned 11,440 rows.
- Cloud Logging: 17–23 December in Europe/Warsaw, cloud_function/cloud_run_revision.
  Crashlytics: both PROD applications, all issue states, Crashes filter, explicit
  17–23 December UTC window (one-hour boundary difference from the other sources).
- Owner confirmed Global 17.40 and BD 17.40-BD, code 78, are in production. First
  GA4 observations are on 23 December; use that day as a transition, not a full
  week of version 78 exposure. No exact Play publication time was independently
  established from first-seen Analytics/Crashlytics times.
- Four explicitly known owner/reviewer profiles were correlated by the existing
  Analytics account identity and their observed installation IDs. Hash comparisons
  normalize hexadecimal case. The primary BQ view removes 494 week events from
  those identities; raw statistics are retained separately. The two previously
  reviewed suspected test installations have no events in this window. No blanket
  emulator, country or manual-install exclusion was applied.

## Ads attribution and acquisition cost

| Metric, 17–23 December | Global | Bangladesh |
| --- | ---: | ---: |
| Campaign ID |21693285723|24360439893|
| Current budget |1 PLN/day|1 PLN/day|
| Current status |Enabled / Eligible|Enabled / Eligible|
| Spend, live campaign rows |9.13 PLN|7.22 PLN|
| Impressions |15,986|6,252|
| Clicks |1,302|225|
| CTR, calculated |8.14%|3.60%|
| Attributed installation conversions |191|77|
| CPI, calculated from spend/installations |0.0478 PLN|0.0938 PLN|
| Own-app first_open, All conv. |40|0|
| first_win, All conv. |15|0 reported|
| login_success, All conv. |6|0 reported|
| tournament_join_success, All conv. |8|0 reported|

Live account total is 16.36 PLN; separately rounded campaign costs sum to 16.35 PLN.
Do not treat this rounding difference as an extra campaign. The attachment's
conversion-action rows show zero spend/clicks/impressions because those metrics
are not available at that segmentation; the live parent campaign rows supply cost.
[Google Ads segmentation documentation](https://support.google.com/google-ads/answer/2454072/use-segments-in-your-tables)
explains that conversion-based segments only support conversion-related columns.

Global cost per attributed first_win event is about 0.61 PLN; per attributed join
event about 1.14 PLN. These are **events, not unique converters or retained players**.
Neither installations and first_open nor primary Conversions and All conv. should
be added as separate users. Ads attribution and GA4/BQ event dates/counting differ;
no user-level test exclusion can be claimed for these aggregate Ads counts.

The Global campaign still receives three BD-package first_open All conv. despite
Bangladesh remaining explicitly listed among Global's 12 excluded locations.
This continues the prior cross-app attribution anomaly; it does not prove that
the Global campaign served an ad inside Bangladesh. No settings were saved.

## GA4 overview — raw, complete requested calendar range

Stream IDs: Global 12096448577; BD 15866019828. Raw reports include owner/reviewer
traffic; the cleaned BQ cohort analysis below has a shorter export window.

| Metric, 17–23 December | Global | BD |
| --- | ---: | ---: |
| Active users, summary request |90|67|
| first_open events / users |67 / 67|50 / 49|
| first_game_completed events / users |61 / 60|29 / 29|
| first_win events / users |21 / 20|4 / 4|
| login_success events / users |11 / 10|7 / 5|
| tournament_join_start events / users |17 / 11|7 / 5|
| tournament_join_success events / users |16 / 10|5 / 3|

The `first_game_completed` milestone is not an exhaustive count of all completed
games. Legacy `first_game_win` was not substituted for the controlled `first_win`.
GA4 summary reports about USD 0.0229 Global and USD 0.00424 BD totalAdRevenue.
These are GA4-reported values, not an independently retrieved AdMob earnings report
or a profitability calculation. Actual AdMob impressions/eCPM were not reverified.

## Measurable new-installation cohort — BQ 17–22 December

Known owner/reviewer identities excluded. Denominator is an identifiable automatic
first_open installation; missing identifiers are not reconstructed. Outcomes count
devices recording each milestone after first_open, not necessarily a mandatory
win → login → join sequence. Menu registration can happen without a first win.

| Milestone among new installations | Global | BD |
| --- | ---: | ---: |
| Identifiable first_open devices |63|40|
| First completed game |55 (87.3%)|27 (67.5%)|
| first_win |14 (22.2%)|4 (10.0%)|
| login_success |7 (11.1%)|1 (2.5%)|
| tournament_join_start |7 (11.1%)|1 (2.5%)|
| tournament_join_success |7 (11.1%)|1 (2.5%)|
| Subsequent app_remove observed before export ends |38 (60.3%)|21 (52.5%)|

The uninstall observation window varies from zero to five days; these last-row
percentages are **not fixed-horizon D7 churn**. They also do not establish that
all app_remove users are still uninstalled now. Absence of app_remove is not proof
that the application remains installed.

Across all non-known-test installations active in this six-day window, Global has
77 active devices, 12 also observed before the week and 15 active on multiple week
days. BD has 56, 10 and 6 respectively. Pre-week observation is limited by the
lookback; unidentified/unconsented traffic cannot be assigned reliable retention.

## Retention — mature cohorts only

Return requires session_start, screen_view or user_engagement on the target calendar
day; app_remove alone is not a return. A session on any later day is not D1/D7.

| Cohort / return window | Global | BD |
| --- | ---: | ---: |
| D1, first_open 17–21 December |8/57 = 14.0%|2/32 = 6.25%|
| Previous comparable D1, first_open 10–15 December |7/67 = 10.4%|0/15 = 0%|
| Mature D7, first_open 10–15 December |4/67 = 6.0%|0/15 = 0%|

Current-week D7 is not mature in the available export. Small denominators and
changing consent/version mix prevent a causal claim that a release improved D1.

## Post-win invitation and registration

Known test identities excluded; display/click counts are tournament-specific
observations and may include the same installation across different tournaments.

| Prompt path, BQ 17–22 December | Global | BD |
| --- | ---: | ---: |
| Shown |13|5|
| Join clicked |4|2|
| Not now |8|3|
| Later matching tournament join after a Join click |1|1|
| Join explicitly carrying source=first_win |1|1|

The prompt produces real measured registration in both flavours. Clicks/display
are not counted as joins. Samples are too small to rank prompt designs. BD loses
many users before their first completed game and first win, so shortening rules
alone is unlikely to solve the whole acquisition problem. With only one cleaned
BD cohort joiner, rules-stage percentages would be misleading.

BQ all-traffic, non-known-test registrations are 11 events / 8 devices for Global,
and 2 events / 1 device for BD. The BD device joined Champions Cup and a Global
tournament; two joins do not mean two people. Registrations on 23 December are
not yet in BQ, although the live backend and GA4 already show later activity.

## Consent and the remaining BD attribution gap

Identifiable non-known-test BD first_open: 17.37-BD 1, 17.38-BD 37, 17.39-BD 2;
all 40 have analytics_storage=Yes. The previously universal denied/unidentified
first_open pattern is no longer present in this newer cohort.

On 17.38-BD, 28 first_open events have first acquisition google/cpc, but only three
have the correct BD campaign ID in session attribution. Of four first_win events,
one has that session campaign; both join events from the one joiner have it.
Ads still reports no corresponding BD own-app first_open/win/login/join conversions.
Thus collection/identity and some GA4 session attribution work, but end-to-end Ads
import/attribution remains unresolved. Do not equate google/cpc alone with a verified
campaign, or replace Ads conversions with BQ events. In Global 17.38, 53/59 first_open
events and 16 first_win events have the correct Global session campaign.

## Application stability and authentication errors

- Crashlytics for each package: all issue states, Crashes, 17–23 December UTC,
  **no issues found**, crash-free users and sessions displayed as 100%.
- GA4 and BQ have no app_exception events in their respective windows. This alone
  would not prove stability; Crashlytics was checked independently. Crashlytics
  export to BQ is not configured in the inspected project datasets.
- Code 78 has only very early adoption. These findings do not establish long-term
  code 78 stability, or coverage of sessions that cannot report diagnostics.
- Global has four email_not_verified errors on one installation: this is a
  verification prerequisite, not a fatal crash. Two auth cancellations and one
  stated decline reason `other` are separately recorded.
- BD has three anonymous NETWORK_ERROR events on one identifiable installation,
  plus one unidentified network failure on older 17.31-BD. This does not establish
  a backend outage. Two `dont_use_google_email` decline responses and three provider
  cancellations are voluntary signals, not app crashes.
- Two additional ERROR_INVALID_CERT_HASH observations occurred on **19 December,
  14:56:39 and 15:05:59 Warsaw**, on two 17.38-BD installations. Both report
  manual_install, US, en-us, Android 11; model is unavailable in the selected model
  field. Each has the same 33-event journey composition, Facebook cancellation and
  Google certificate failure, without subsequent login_success. This resembles
  automated testing, but operator/test origin is **not confirmed**. Neither is one
  of the two historical suspected installation IDs. Both remain in primary raw and
  cleaned metrics; do not silently classify every manual install as a test.
  No confirmed external Google Play-installed failure was established. No certificate
  configuration was changed and the issue was not promoted to a confirmed outage.

## Backend health and actual multiplayer activity

- Seven-day Cloud Logging severity>=WARNING: 17 entries, not 17 failed users.
  Three ERROR entries are callable `checknickname` rejecting invalid GET requests
  on 18 December; accompanying warnings/HTTP 400 repeat those same requests.
  Four service-check requests lack X-Secret-Key and produce warnings/400. No new
  unhandled runtime exception, 5xx outage or match-flow server crash was identified
  in this inspection. The origin of invalid calls was not established.
- There are 97 invitation_lifecycle server log entries. These are stages, not
  unique invitations or games: 30 created-success, 27 FCM submission-success,
  three push-unavailable submissions, 22 expiry stages, five cancellations, three
  accepted stages, two match-started and two tournament-match-completed stages;
  three creation failures protect already active/completed fixtures.
- Authoritative Firestore records: **30 invitations**, 22 expired, five cancelled,
  three accepted. Twenty-seven involve the owner. The three invitations solely
  between non-known-test players are two cancelled and one expired, all initiated
  by PlayerWDYWZ3. There is no accepted independent-player pair in this window.
- Both completed fixtures in the currently running Global Midnight Madness Cup
  involve the owner: one goal result with 29 move documents, one timeout with two
  move documents. They are valid backend match results but not evidence of
  self-sustaining multiplayer between two acquired players. Other ended tournaments
  and top-level friendly match completion totals were not exhaustively audited.
- Client BQ invitation events: 83 raw from three installations; 58 are removed
  with the owner's installation, leaving 25 from two other installations. An actor
  can be genuine while interacting with the owner, so those 25 are not all treated
  as independent player-to-player demand. FCM submission is not confirmed delivery.

## Current tournament snapshot — morning 24 December

| Tournament | State | Participants | Non-known-test profiles | Push registrations |
| --- | --- | ---: | ---: | --- |
| Global New Year Gridiron Cup |registering|10|9|All 10 have a stored target, no error recorded|
| Global January Tactical Snowbowl |registering|6|5|All 6 have a stored target, no error recorded|
| Global Midnight Madness Cup |running|14|12|Seven stored targets; seven absent/NotRegistered|
| BD Winter Victory Cup |registering|2|1|Player98TXYP has a target; reviewer john has none/NotRegistered|

BD registration ends **28 December 23:59:59 Bangladesh time**, matches end
31 December 23:59:59 Bangladesh time. Player98TXYP joined on 23 December; last
heartbeat is 23 December 08:07:39 UTC. This account also joined a Global tournament.
An offline snapshot with a stored FCM target is not proof of logout or uninstall;
stored registration is not a new successful delivery check. No push was sent.

Global Midnight Madness Cup ends 24 December 23:59 Warsaw; it currently has 89
scheduled and two completed fixtures. New Year registration ends at the same time,
matches end 31 December 23:59 Warsaw. January registration ends 31 December 23:59,
matches end 7 January 23:59 Warsaw. No deadlines were modified.

## Recommendations

1. Keep the two campaigns separate. Maintain the current low-budget Global
   acquisition while monitoring retained players and independent completed matches,
   not only install price or join event totals.
2. Do not increase BD spend on the basis of these results. First audit the exact
   imported BD conversion action/link/attribution configuration against genuine
   consented acquisition. Collection now works better, yet Ads quality conversions
   remain unreported. This is a recommended next investigation, not a proven fix.
3. Prioritize BD's early engagement: only 27/40 identifiable new installations
   complete a first game, four win, and D1 is 2/32. Investigate game-start/drop-off
   and first-win timing before another scheduling or rules redesign.
4. Coordinate actual matches among registered players. Global registrations are
   substantially healthier than BD, but the independent invitation acceptance
   count remains zero. Any reminder or coordination change requires separate
   authorization; none was sent or implemented here.
5. Reassess code 78 after several full days and after the 23 December export
   arrives. Evaluate D7 only once the relevant cohorts mature; do not interpret
   missing exported events as zero activity.

Google documents that daily BQ export timing is not guaranteed and that recent
tables can receive late events. This report is a dated observation, not a final
immutable count. See [BigQuery Export](https://support.google.com/analytics/answer/9358801?hl=en)
and [GA4 data freshness](https://support.google.com/analytics/answer/11198161?hl=en).
