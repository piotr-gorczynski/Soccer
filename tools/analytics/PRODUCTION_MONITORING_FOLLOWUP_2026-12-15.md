# Production monitoring follow-up — 15 December 2026

Read-only investigation. Ads/GA4/AdMob:8–14December2026. BQ daily export advanced
from13December to14December during this investigation. Final query window8–14Dec;
retention/account correlation lookback15November–14December. Dates for journeys and
activity below are Europe/Warsaw unless explicitly marked UTC. Query checkpoint
15December about12:02 CET. Production activity on15December is not in this BQ export.
Only documentation/aggregate local reports changed. No source code, production
records, campaign goals/budgets, deadlines, releases or notifications modified.

## Production release baseline — verified in Play Console

| App | Production version | Released on (console display) | Rollout |
| --- | --- | --- | --- |
| Global |76 (17.38)|15Dec2026 10:55|100%|
| Bangladesh |76 (17.38-BD)|15Dec2026 10:45|100%|

Available on Google Play, previous75/17.37 deactivated. These are the release-detail
page's displayed timestamps; the page did not explicitly label its timezone.
Use15December as transition day and16December as first complete calendar reporting
day, while separating version cohorts. Do not mix8–14December with17.38 results.
Global76 release detail currently says notes provided for18languages, whereas the
repository prepared20sections; no Play metadata edited during this investigation.

## Google Ads — conversion action segmentation

Account615-948-1090, CET, date8–14December. Live campaign table segmented by
Conversion action with both Conversions and All conv. Secondary events are in
All conv., not bidding Conversions. See accompanying CSV.

| Campaign | Spend PLN | Installation Conversions | Installation All conv. | Own-app first_open All conv. | first_win | login_success | tournament_join_success |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
|Global21693285723|9.53|231|232|54|12|2|0|
|Bangladesh24360439893|7.28|78|78|0|0|0|0|

Install actions verified Google Play/Primary/One/30-day click window. Both flavours'
Firebase first_open imported and Active/Secondary/One/30-day. Global first_win and
login_success Active/Secondary/Every/90-day; both join actions and BD first_win /
login_success imported Enabled/Secondary/Every/90-day, Awaiting conversions.
Zero means no attributed conversion reported for that action/window, not no app event.
Global CPI based on bidding installs9.53/231=0.0413PLN; BD7.28/78=0.0933PLN.
Global cost per attributed first_win event9.53/12=0.794PLN; not cost per unique player.
Imported first_win uses Every; 12events does not prove12different converters.

Anomaly: the Global campaign also reports3BD-package Firebase first_open conversions
(All conv.), giving Global303All conv.=232installs+54Global opens+3BD opens+12wins+2logins.
Do not credit these3 to BD campaign24360439893. Aggregate reports do not establish
whether this is cross-app user behavior or an attribution/linkage issue. No changes
made to goals or linking, and no inferred individual identity from Ads aggregates.
Do not add installs and first_open as separate acquired players. All conv. may differ
from Conversions; no cause asserted for the extra Global installation All conv.

### BD17.37 attribution improvement — BQ with known test installations excluded

|Version group|first_open events|identified first_open|first_open with Ads session|
|---|---:|---:|---:|
|Older BD|85|0|0|
|17.37-BD|8|8|1|
|17.38-BD|0 in8–14Dec window|—|—|

All8non-known-test17.37-BD first_open have analytics_storage=Yes and ads_storage=Yes.
Four firebase_campaign observations are identifiable; one has campaign24360439893.
The same campaign appears on one first_open, so this is a real improvement in GA4
session attribution to the correct BD campaign, not just SDK event receipt.
Two first_win installations and one login_success on17.37-BD have no Ads session
attribution. No imported BD first_win/login/join conversions reported in Ads yet.
Thus: storage/identity lifecycle improved; end-to-end BD conversion attribution
not yet proven. Sample8 is too small for a performance conclusion.
Global17.37:8first_open and8firebase_campaign, all session-attributed to21693285723;
2first_win session-attributed to that campaign after known-owner exclusion.
Ads cannot be version-segmented here; BQ version/session evidence is not an Ads
conversion count and must not be used to overwrite Ads action reporting.

## Abandonment: verified observations, not inferred motives

Known test mapping: three Firestore profiles with explicit owner/reviewer names or
owner emails. AnalyticsUserIdentity.java confirms u1_SHA256('soccer-analytics-v1:'+env+':'+UID).
Correlated consented user_id plus all observed pseudonymous installations for those
accounts; excluded from genuine-demand aggregates. Anonymous/denied/unknown accounts
cannot always be classified. A real user interacting with owner is not labeled a
fake account, but that interaction is excluded from spontaneous multiplayer demand.

After exclusion, BD sign_up_error:15observations,3identifiable installations:
-17.35-BD Google2 and Email7 provider_error/code ao0, one identified installation
  across providers plus unidentified repetitions. ao0 comes from the fallback
  exception simple class name; obfuscation makes the true cause unavailable.
-17.33/17.34/17.35-BD anonymous NETWORK_ERROR:4events, one identified installation.
-17.36-BD Google ERROR_INVALID_CERT_HASH:2events from one installation. Follow-up
  origin review classifies this as likely automated testing, operator unconfirmed:
  sdk_gphone_arm64/Android11, US/en-US, approximately seven-minute exhaustive UI
  journey. Not a confirmed genuine-player onboarding failure. Retain the raw count
  separately; exact cause remains unestablished. Do not claim it was fixed in17.37.
- No comparable non-known-test sign_up_error found in Global or17.37 in this window.
  Missing Analytics does not prove there were no failures.

Distinct measurable journey examples, included in the appended table:
- BD17.36 Journey12: Facebook cancelled; Google certificate error; anonymous login
  succeeded. Champions rules opened twice, exits marked declined at0/3 then1/3;
  confirmations were visible on second visit. No join success. Later multiple
  stated decline reasons from this same user, not five distinct dissatisfied users.
  Auth failure and subsequent voluntary regulation exits are separate facts.
- BD17.36 Journey11: anonymous login success, rules load then explicit declined exit
  at0/3 after3seconds; app_remove next day. No reason for declining is recorded.
- BD17.35 Journey17: Facebook cancellation then Google/Email opaque ao0 failures;
  no recorded recovery. Technical cause unknown; no tournament ID on auth events.
- BD17.33 Journey16: anonymous proceed then NETWORK_ERROR, next warning cancelled.
- Global17.35 Journeys1/5: cancelled Google flow, then anonymous login success;
  cancellation is not permanent abandonment.
- Global17.33 Journey8 reports privacy_concerns and just_playing_offline.
- Global17.36 Journey7 reports too_complicated, then app_remove12seconds later.
- BD17.37 Journey18 dismisses anonymous warning; no subsequent success in export.

No forced connection of an auth event to a tournament when tournament_id is absent;
only within-installation temporal sequence is reported. 'declined' and cancel/dismiss
are observed choices; psychological motives remain unknown unless explicitly selected.
A warning proceed without login_success does not distinguish an interruption from
an unobserved failure. Missing IDs prevent individual reconstruction.

## Multiplayer — reconciliation of64invitation_lifecycle events

BQ now matches the complete8–14Dec interval:
- Global56events /2identified installations: known owner/test account installations.
- BD5events /2installations: known owner/test account installations.
- BD3events /1other installation: attempted→created→cancelled(button), account also
  logs Email login and joins Global Midnight Madness Cup from BD17.36.
- Total61/64(95.3%) events directly known test; remaining3are an owner-involved
  interaction per Firestore records, not independent spontaneous-player demand.
- Combined stages:attempted23,created16,expired12,cancelled3,viewed2,opened1,failed7.
  No accepted,match_started,match_completed. The7failures are temporary_failure on
  owner's Global17.35, not evidence that7genuine players could not send invitations.
- Unique invitation IDs are absent from Analytics;16created events are not a proven
  count of distinct invites. One invite can generate several lifecycle stages.
- Firestore:24invitation documents created since8Dec (read on15Dec), all involve a
  known owner/reviewer endpoint;16expired,8cancelled,0accepted. Window includes15Dec,
  so do not equate this directly with the8–14Dec Analytics stage counts.
- Across946retained match documents, no match created in8–14Dec or completed with
  recorded completion/update timestamp in that window. Deleted history cannot be
  reconstructed from current Firestore documents alone.

## Retention and game types

GA4 weekly active users8–14Dec:Global98,BD65 (raw reporting, includes known tests).
GA4 newVsReturning:Global new84/returning34;BD new52/returning22. A user can appear
in both categories during the week; do not sum them as disjoint populations or equate
these categories with a first_open cohort. TotalUsers Global102,BD80.

BQ after known-test exclusion, observed active installation IDs:Global92,BD61,
where activity=session_start/user_engagement/screen_view. These are installation
counts, not GA4 modeled/identity-deduplicated people. 101Global and752BD activity
events lack identity; no per-user retention can be calculated for those events.

D1, Warsaw calendar days, mature new-installation cohorts8–13Dec:
- Global11/71=15.5%; consented/measurable installations only, all acquisition sources.
- BD0/3, a tiny13Dec17.37 cohort;14Dec cohort5is not mature. Do not generalize to BD.
D7:Global0/10 for the mature7Dec cohort (first full new-strategy day). Including
the mixed6Dec transition cohort gives0/18 for6–7Dec. No measurable mature BD
first_open cohort due old denied-storage initialization; BD D7 is unavailable, not0%.
8–14Dec cohorts are not D7-mature in an export ending14Dec.

First completed game milestone (not total games played):Global type2(Android)60
observations/60installations, type1(local PvP)3/3; BD type2=39observations/19IDs,
type1=11/5. Missing identity accounts for excess BD observations. No type3 milestone
or accepted/completed online lifecycle in clean sample. Existing client emits
first_game_completed only once per installation; total Android/local-game completions
cannot be reconstructed from it. Backend only covers persisted multiplayer games.

## Champions Cup current PROD

Tournament l1kAScjn368ivJLLXpgn:registering,4participants,0scheduled match documents,
0tournament invitations,0completed matches. Registration is still open, so the absence
of tournament matches at this point is expected and is not itself a failure.
Friendly invitations involving a member
are not Champions Cup matches. Registration16Dec2026 17:59:59UTC =23:59:59Bangladesh;
match deadline18Dec17:59:59UTC =23:59:59Bangladesh (18:59:59Warsaw on each date).

|Nickname|Registered Warsaw|Latest observed evidence|Push now|Account|
|---|---|---|---|---|
|RF Shawon|1Dec01:26:44|BQ activity1Dec07:46;app_remove1Dec21:16; no recent return|No;NotRegistered5Dec|Google|
|john|7Dec10:30:34|BQ activity13Dec22:38;app_remove13Dec22:38;Auth sign-in15Dec10:13:25|Target available,no FCM error|Email|
|PlayerGLKVWY|30Nov22:54:05|BQ activity30Nov23:02;no later return confirmed|No;NotRegistered5Dec|Anonymous|
|Player6NE8AD|8Dec16:29:56|Auth sign-in8Dec16:29:13;no correlated BQ journey|No;NotRegistered8Dec18:00:36|Anonymous|

All four presence records currently offline. john has heartbeat13Dec22:38:42 and a
later Auth sign-in15Dec10:13:25. His earlier app_remove does not prove current permanent
unavailability: later account access and current push target are newer evidence.
Auth sign-in does not alone prove completed menu onboarding, foreground presence or
confirmed notification delivery. RF had activity after registration on1Dec but no
recent return; GLKVWY activity after registration may be same initial session.
No correlated app_remove for GLKVWY; none ascertainable for6NE8AD without a mapping.
Missing app_remove is not proof of continued installation. No known test profile
matched these four, but identity alone cannot guarantee genuine participation.

## FCM registration effectiveness and limitations

Current all-PROD snapshot:349Firestore profiles,59with target,159NotRegistered flags.
This includes historical/dormant/removed accounts;59/349 is not an acquisition
registration success rate. Champions1/4has a target. No FCM registration lifecycle
Analytics event exists in the queried data; client-registration attempts/success
and OS-notification-permission acceptance rate cannot be reconstructed.
BigQuery dataset listing exposes only analytics_503154947, no accessible firebase_messaging
delivery export in this project. No send/dry-run send/healthcheck was triggered. FCM acceptance != device delivery;
this investigation has no independent new per-device delivery acknowledgement.

## Actual AdMob report (not GA4 revenue)

Owner's existing publisher account (not the empty admin publisher), Ads Activity
Mediation report,8–14Dec verified in date picker. Reporting currencyUSD; home page
usesPLN. Dashboard/report times use AdMob reporting/account timezone, not verified
as Warsaw. Values are estimated earnings, not finalized payout or profit.

|App|Estimated earnings USD (rounded UI)|Impressions|Observed eCPM USD|
|---|---:|---:|---:|
|Global|0.09|79|1.17|
|Bangladesh|0.01|22|0.62|
|Total|0.11|101|1.05|

Rounding explains displayed row sums differing from total. Home page also shows
PLN0.38Global +PLN0.06BD, totalPLN0.44 for same Last7Days view. Do not derive precise
exchange rates from rounded UI figures. These totals include established users;
no campaign-attributed profitability/ROAS conclusion. GA4 previously reported only
USD0.041149Global and0.008266BD: different capture/linkage/coverage, not settlement.

## Remaining monitoring gaps and priorities

1.Low-priority monitoring (supersedes P0): verify the BD17.36 Google certificate failure against signing/distribution/OAuth
   evidence before proposing a fix. ao0 errors need better diagnosis; no code changed.
2.Evaluate only true17.38 acquisition cohorts after15Dec publication; full first-day
   baseline16Dec. Confirm BD Ads first_win/login imports when real volume arrives.
3.Review the3BD first_open credited to Global campaign; do not change goals on assumption.
4.Recruitment has not yet produced two currently push-reachable Champions players.
   john returned; other members lack usable push. Do not change deadlines/send reminders
   automatically. One reachable user is not proof that no second user could return.
5.Telemetry gap found by code inspection:trackTournamentPromotionClick and
   trackTournamentCardImpression still return early outside BD.17.38Global menu
   card exposures/clicks cannot be compared through those events. Post-win prompt
   analytics is separate and implemented in both. No unsolicited fix implemented.
6.Auth events often omit tournament ID; campaign attribution is not account identity;
   individual Ads conversion joins unavailable. Genuine-user exclusion remains partial.

## Official interpretation references

- Secondary actions/All conversions:https://support.google.com/google-ads/answer/11461796
- All conversions segmentation:https://support.google.com/google-ads/answer/3419678
- AdMob estimates vs finalized:https://support.google.com/admob/answer/6147072
- AdMob eCPM:https://support.google.com/admob/answer/15337570
- Firebase FCM acceptance/delivery:https://firebase.google.com/docs/cloud-messaging/understand-delivery
- Google Cloud log queries:https://docs.cloud.google.com/logging/docs/view/logging-query-language
- Auth error interpretation:https://github.com/firebase/firebase-js-sdk/blob/main/packages/auth/src/core/errors.ts

## Deidentified measurable journeys

No raw account IDs, installation IDs, emails, tokens or advertising IDs retained in
this document. Journey labels apply only within this investigation. Known tests
are explicitly marked; unidentified observations remain aggregate only.

### Journey-2 — 17.35 — known owner/test

- 2026-12-09 09:23:24; auth_cancelled; method=facebook; step=cancelled; reason=cancelled; code=UNKNOWN
- 2026-12-09 09:23:36; login_success; method=google

### Journey-12 — 17.36-BD — likely automated test, operator unconfirmed

- 2026-12-13 05:20:14; auth_cancelled; method=facebook; step=cancelled; reason=cancelled; code=UNKNOWN
- 2026-12-13 05:20:15; sign_up_error; method=google; step=authentication; reason=provider_error; code=ERROR_INVALID_CERT_HASH
- 2026-12-13 05:20:37; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-13 05:20:39; anonymous_login_warning; method=anonymous; action=cancel
- 2026-12-13 05:20:40; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-13 05:20:41; anonymous_login_warning; method=anonymous; action=proceed
- 2026-12-13 05:21:09; login_success; method=anonymous
- 2026-12-13 05:21:11; tournament_join_start; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-13 05:21:11; tournament_regulation_step; stage=load; reason=none; outcome=success; checked_count=0; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-13 05:21:12; tournament_regulation_step; stage=exit; reason=none; outcome=declined; checked_count=0; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-13 05:21:37; tournament_join_start; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-13 05:21:37; tournament_regulation_step; stage=load; reason=none; outcome=success; checked_count=0; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-13 05:21:39; tournament_regulation_step; stage=confirmations_visible; reason=none; outcome=shown; checked_count=0; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-13 05:21:42; tournament_regulation_step; stage=exit; reason=none; outcome=declined; checked_count=1; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-13 05:23:00; signup_decline_reason; reason=dont_use_google_email
- 2026-12-13 05:23:07; auth_cancelled; method=facebook; step=cancelled; reason=cancelled; code=UNKNOWN
- 2026-12-13 05:23:09; sign_up_error; method=google; step=authentication; reason=provider_error; code=ERROR_INVALID_CERT_HASH
- 2026-12-13 05:23:13; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-13 05:23:14; anonymous_login_warning; method=anonymous; action=dismiss
- 2026-12-13 05:23:40; signup_decline_reason; reason=privacy_concerns
- 2026-12-13 05:23:43; signup_decline_reason; reason=just_playing_offline
- 2026-12-13 05:23:47; signup_decline_reason; reason=other
- 2026-12-13 05:23:58; signup_decline_reason; reason=too_complicated

### Journey-13 — 17.36-BD — not known test

- 2026-12-11 21:03:09; login_success; method=email
- 2026-12-11 21:06:20; tournament_join_start; tournament=jyMdy03nLS11qqtahaDM
- 2026-12-11 21:06:21; tournament_regulation_step; stage=load; reason=none; outcome=success; checked_count=0; tournament=jyMdy03nLS11qqtahaDM
- 2026-12-11 21:06:21; tournament_regulation_step; stage=accept_ready; reason=none; outcome=ready; checked_count=0; tournament=jyMdy03nLS11qqtahaDM
- 2026-12-11 21:06:29; tournament_join_success; tournament=jyMdy03nLS11qqtahaDM
- 2026-12-11 21:14:20; app_remove

### Journey-15 — 17.35-BD — known owner/test

- 2026-12-08 19:32:06; login_success; method=facebook
- 2026-12-08 20:51:41; app_remove

### Journey-6 — 17.36 — not known test

- 2026-12-12 23:59:55; auth_cancelled; method=facebook; step=cancelled; reason=cancelled; code=UNKNOWN
- 2026-12-13 00:00:14; signup_decline_reason; reason=dont_use_google_email
- 2026-12-13 00:01:56; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-13 00:01:58; anonymous_login_warning; method=anonymous; action=cancel
- 2026-12-13 00:02:39; signup_decline_reason; reason=just_playing_offline
- 2026-12-13 00:04:24; signup_decline_reason; reason=other

### Journey-17 — 17.35-BD — not known test

- 2026-12-08 13:41:15; signup_decline_reason; reason=dont_use_google_email
- 2026-12-08 13:41:49; auth_cancelled; method=facebook; step=cancelled; reason=cancelled; code=UNKNOWN
- 2026-12-08 13:41:51; sign_up_error; method=google; step=authentication; reason=provider_error; code=ao0
- 2026-12-08 13:42:06; sign_up_error; method=email; step=authentication; reason=provider_error; code=ao0

### Journey-5 — 17.35 — not known test

- 2026-12-10 20:15:06; auth_cancelled; method=google; step=authentication; reason=cancelled; code=ERROR_WEB_CONTEXT_CANCELED
- 2026-12-10 20:15:11; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-10 20:15:12; anonymous_login_warning; method=anonymous; action=proceed
- 2026-12-10 20:15:51; login_success; method=anonymous

### Journey-16 — 17.33-BD — not known test

- 2026-12-12 08:27:33; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-12 08:27:35; anonymous_login_warning; method=anonymous; action=proceed
- 2026-12-12 08:27:35; sign_up_error; method=anonymous; stage=authentication; step=authentication; reason=network; code=NETWORK_ERROR; outcome=failure
- 2026-12-12 08:27:38; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-12 08:27:40; anonymous_login_warning; method=anonymous; action=cancel

### Journey-10 — 17.37-BD — known owner/test

- 2026-12-14 09:45:00; login_success; method=facebook
- 2026-12-14 15:14:10; app_remove

### Journey-18 — 17.37-BD — not known test

- 2026-12-14 13:00:28; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-14 13:00:29; anonymous_login_warning; method=anonymous; action=dismiss

### Journey-1 — 17.35 — not known test

- 2026-12-10 18:31:01; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-10 18:31:09; anonymous_login_warning; method=anonymous; action=cancel
- 2026-12-10 18:31:57; auth_cancelled; method=google; step=authentication; reason=cancelled; code=ERROR_WEB_CONTEXT_CANCELED
- 2026-12-10 18:31:59; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-10 18:32:00; anonymous_login_warning; method=anonymous; action=proceed
- 2026-12-10 18:32:56; login_success; method=anonymous

### Journey-9 — 17.36-BD — not known test

- 2026-12-12 09:43:12; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-12 09:43:13; anonymous_login_warning; method=anonymous; action=proceed
- 2026-12-12 09:45:35; app_remove

### Journey-4 — 17.37 — known owner/test

- 2026-12-14 09:36:48; login_success; method=google

### Journey-8 — 17.33 — not known test

- 2026-12-11 02:43:16; signup_decline_reason; reason=privacy_concerns
- 2026-12-11 02:43:23; signup_decline_reason; reason=just_playing_offline

### Journey-2 — 17.37 — known owner/test

- 2026-12-14 08:52:08; login_success; method=google
- 2026-12-14 09:32:17; app_remove

### Journey-11 — 17.36-BD — not known test

- 2026-12-13 11:24:04; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-13 11:24:06; anonymous_login_warning; method=anonymous; action=proceed
- 2026-12-13 11:24:37; login_success; method=anonymous
- 2026-12-13 11:24:38; tournament_join_start; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-13 11:24:39; tournament_regulation_step; stage=load; reason=none; outcome=success; checked_count=0; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-13 11:24:42; tournament_regulation_step; stage=exit; reason=none; outcome=declined; checked_count=0; tournament=l1kAScjn368ivJLLXpgn
- 2026-12-14 10:04:08; app_remove

### Journey-19 — 17.35-BD — not known test

- 2026-12-09 13:06:02; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-09 13:10:48; app_remove

### Journey-3 — 17.36 — not known test

- 2026-12-13 10:30:40; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-13 10:30:46; anonymous_login_warning; method=anonymous; action=proceed

### Journey-7 — 17.36 — not known test

- 2026-12-13 07:15:35; signup_decline_reason; reason=too_complicated
- 2026-12-13 07:15:47; app_remove

### Journey-14 — 17.34-BD — not known test

- 2026-12-08 11:55:55; anonymous_login_warning; method=anonymous; action=shown
- 2026-12-08 11:55:57; anonymous_login_warning; method=anonymous; action=cancel
- 2026-12-08 12:41:13; app_remove

