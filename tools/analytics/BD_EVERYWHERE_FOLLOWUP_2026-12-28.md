# BD Everywhere — first production data checkpoint, 28 December 2026

Read-only GA4 Data API and BigQuery REST queries through existing CLI credentials,
approximately 13:08–13:15 Europe/Warsaw. BD stream 15866019828, package
piotr_gorczynski.soccer2.bd, PROD dataset analytics_503154947. No configuration,
consent, campaign or production data changes.

## Comparison boundaries

The AdMob UI showed 27 December as the message modification date, but an exact
server publication timestamp was unavailable. Keep 27–28 December as a transition;
20–26 December is the pre-change comparison. Latest BQ table: events_20261227;
no 28 December daily or intraday table. GA4 includes incomplete 28 December data.
GA4 reporting timezone: Europe/Warsaw. There is no complete clean post-change day
in the available exports, so no causal uplift can be calculated.

## Storage consent and first-open evidence

BQ first_open observations, explicit debug events and explicit non-PROD/non-release
metadata excluded. Missing build/environment metadata retained for automatic events.
Known owner/reviewer installation identities were not joined for this checkpoint;
these are observed traffic counts, not a verified genuine-player cohort. Country
does not identify the operator and is not a blanket test filter.

| Scope | 20–26 December | 27 December, transition |
| --- | ---: | ---: |
| Entire BD application: first_open events |56|4|
| Both exported storage signals Yes |54/56|4/4|
| Missing user_pseudo_id |2|0|
| First-user google/cpc |34|3|
| Explicit BD Google Ads session campaign 24360439893 |3|2|
| Bangladesh-country first_open subset |42|4|
| Both storage signals Yes in Bangladesh-country subset |41/42|4/4|

For 17.40-BD specifically, 23 pre-change first_open events already had both
storage signals Yes, including 19 located in Bangladesh. Thus granted storage
on 27 December is not new evidence attributable to Everywhere. The two missing
identities in the full pre-change sample belong to versions 17.24-BD and 17.31-BD.

BQ privacy_info exposes analytics_storage, ads_storage and uses_transient_token;
it does not expose ad_user_data or ad_personalization. These queries cannot verify
the four-signal production state or compute a UMP acceptance rate. Events omitted
because collection is disabled are not represented in this denominator.

## Attribution and engagement

27 December BQ: four identifiable first_open, three first_game_completed, no
first_win, login_success or tournament_join_success in the filtered event set.
Two first_open and two first_game_completed carry explicit BD campaign session
ID 24360439893. One additional first_open has generic google/cpc acquisition.
Explicit BD campaign attribution also exists on 23–25 December, before Everywhere.

28 December incomplete GA4: two first_open, one first_game_completed, one
login_success; no first_win or tournament_join_success returned. One first_open
and the first_game_completed are google/cpc with session campaign 24360439893.
The other first_open is direct; login_success is not set. These are event counts,
not an ordered user journey or confirmed Google Ads conversion imports.

GA4 currently classifies all four 27 December first_open and three game-completed
events as direct, while BQ has campaign attribution for two of each. This reporting
discrepancy is recorded without assuming either a cause or final reconciliation.
Recheck after processing; do not combine inconsistent fields into one funnel.

No Google Ads conversion-action report was queried in this checkpoint. Neither
GA4 nor BQ campaign association proves that Google Ads accepted/imported a
conversion. DEV consent tests remain separate evidence from production attribution.

## Assessment and next checkpoint

Too early to confirm improvement after Everywhere. Current observations show
identified, storage-consented traffic and some exact BD campaign attribution,
but both existed before the change. Sample size, transition timing, missing
post-change BQ export and absent advertiser-consent fields prevent an uplift claim.

Recheck complete exports from 29 December onward, separately by version and
acquisition cohort, together with actual Ads action-level reporting and GA4
advertising-consent diagnostics. Preserve refusals and age restrictions; no
synthetic clicks or conversions. Technical attribution and genuinely played
tournaments with eligible payouts remain separate success measures.
