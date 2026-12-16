# BD suspected-test sensitivity — 15 December 2026

## Interpretation

Historical PROD INVALID_CERT_HASH is **low-priority monitoring**, superseding P0. Five raw errors remain in the statistics, classified separately as likely automated test activity, operator unknown. No confirmed genuine external Play-installed case was identified. This does not prove universal login reliability.

Two explicitly reviewed BD installation IDs are compared only as a sensitivity scenario. No general emulator/manual_install exclusion is introduced. Other owner/reviewer exclusions are NOT applied in the tables below, so neither scenario is a clean genuine-user population. Global is an unchanged control. All figures come from the same read-only daily-export query, 15 November–14 December, 20,973 source events.

## Event and audience counts

### 20261115–20261214 (BD)

| Metric | With suspected installations | Without only those installations |
|---|---:|---:|
| All events | 14376 | 13938 |
| Identifiable installations, any event | 364 | 362 |
| Active installations* | 326 | 324 |
| onboarding_step: events / identifiable installations | 330 / 89 | 306 / 87 |
| login_attempt: events / identifiable installations | 171 / 65 | 159 / 63 |
| login_success: events / identifiable installations | 34 / 31 | 32 / 29 |
| sign_up_error: events / identifiable installations | 63 / 10 | 58 / 8 |
| auth_cancelled: events / identifiable installations | 29 / 15 | 24 / 13 |
| signup_decline_reason: events / identifiable installations | 31 / 14 | 21 / 12 |
| anonymous_login_warning: events / identifiable installations | 177 / 52 | 165 / 50 |
| tournament_join_start: events / identifiable installations | 28 / 17 | 25 / 15 |
| tournament_regulation_step: events / identifiable installations | 70 / 17 | 62 / 15 |
| tournament_join_success: events / identifiable installations | 16 / 10 | 16 / 10 |

Observed join-success/start audience ratio: 10/17 (58.82%) → 10/15 (66.67%).

### 20261123–20261129 (BD)

| Metric | With suspected installations | Without only those installations |
|---|---:|---:|
| All events | 2885 | 2674 |
| Identifiable installations, any event | 93 | 92 |
| Active installations* | 79 | 78 |
| onboarding_step: events / identifiable installations | 98 / 25 | 86 / 24 |
| login_attempt: events / identifiable installations | 28 / 13 | 21 / 12 |
| login_success: events / identifiable installations | 6 / 5 | 5 / 4 |
| sign_up_error: events / identifiable installations | 5 / 2 | 2 / 1 |
| auth_cancelled: events / identifiable installations | 8 / 4 | 5 / 3 |
| signup_decline_reason: events / identifiable installations | 9 / 3 | 4 / 2 |
| anonymous_login_warning: events / identifiable installations | 34 / 12 | 28 / 11 |
| tournament_join_start: events / identifiable installations | 6 / 4 | 5 / 3 |
| tournament_regulation_step: events / identifiable installations | 16 / 4 | 13 / 3 |
| tournament_join_success: events / identifiable installations | 3 / 2 | 3 / 2 |

Observed join-success/start audience ratio: 2/4 (50.0%) → 2/3 (66.67%).

### 20261208–20261214 (BD)

| Metric | With suspected installations | Without only those installations |
|---|---:|---:|
| All events | 2413 | 2186 |
| Identifiable installations, any event | 77 | 76 |
| Active installations* | 64 | 63 |
| onboarding_step: events / identifiable installations | 49 / 17 | 37 / 16 |
| login_attempt: events / identifiable installations | 31 / 10 | 26 / 9 |
| login_success: events / identifiable installations | 9 / 7 | 8 / 6 |
| sign_up_error: events / identifiable installations | 15 / 3 | 13 / 2 |
| auth_cancelled: events / identifiable installations | 4 / 2 | 2 / 1 |
| signup_decline_reason: events / identifiable installations | 7 / 2 | 2 / 1 |
| anonymous_login_warning: events / identifiable installations | 31 / 7 | 25 / 6 |
| tournament_join_start: events / identifiable installations | 4 / 3 | 2 / 2 |
| tournament_regulation_step: events / identifiable installations | 9 / 3 | 4 / 2 |
| tournament_join_success: events / identifiable installations | 1 / 1 | 1 / 1 |

Observed join-success/start audience ratio: 1/3 (33.33%) → 1/2 (50.0%).

*Active means session_start, user_engagement or screen_view. IDs are installations, not GA4 modeled people. Join ratio is same-window audience overlap, not an ordered attribution funnel or an Ads conversion rate. Prompt/start events never imply successful registration.

## What was contaminated

- Exactly 438 exported events belong to the two installations: 211 on 28 November and 227 on 13 December. They contribute 24 onboarding_step, 12 login_attempt, 2 anonymous login_success, 5 Google authentication errors, 5 Facebook cancellations, 10 decline-reason responses, 12 anonymous warnings, 3 tournament_join_start and 8 regulation diagnostic events. They contribute no tournament_join_success.
- All five decline reasons occur once on each installation. In 8–14 December, removing the single suspected session changes decline reasons from 7 to 2: 71.4% of these raw responses are from that session. This is not evidence that five genuine players independently cited five different objections.
- 17.31-BD / code66: suspect A contributes three Google certificate failures and three Facebook cancellations; one anonymous successful login; one Kickoff Cup join start and one declined rules exit at 1/3.
- 17.36-BD / code72: suspect B contributes two Google certificate failures and two Facebook cancellations; one anonymous successful login; two Champions Cup join starts and two declined rules exits (0/3 and 1/3).
- Relevant tournament IDs: Kickoff 7FCcRetIwLaZcU3Xai2x; Champions l1kAScjn368ivJLLXpgn. Version/method/code/stage/reason/tournament breakdowns for both scenarios are retained in the aggregate JSON.
- After removing these two cases, 58 sign_up_error observations remain in the 30-day BD export (13 in 8–14 December). Their origin/reliability is not established by this investigation. Do not describe them all as genuine acquisition failures.

## Retention and acquisition

Neither suspected installation has an identifiable automatic first_open in the reviewed export. They therefore do not enter measurable first_open D1/D7 cohort denominators. Do not invent first_open from their first visible event. Every per-date D1/D7 result is identical between scenarios.

- BD, full window: mature D1 0/3; no mature identifiable D7 cohort. D7 is unavailable, not 0%.
- Global control, full window: mature D1 12/97; mature D7 1/26; unchanged.
- Global control, 8–14 December: mature D1 11/71; no D7-mature cohort within that window ending14 December.
- BD weekly active installation count (raw, before other test exclusions): 64→63 for8–14 December; 79→78 for23–29 November. Both suspect sessions occur on one day only, so they do not add a multi-day return.
- Historical denied-consent first_open events without installation IDs remain in raw counts. These cannot be assigned to these suspects or individually measured for retention. GA4 modeled/identity-deduplicated retention and Ads conversions are not rewritten using this BQ sensitivity analysis.
- All Global aggregates and all measurable first_open cohort counts remain unchanged. No campaign, conversion action or GA4 configuration was changed.

## DEV repair verification

Authorized application added only three missing DEV Bangladesh fingerprints: local release SHA-1, local release SHA-256 and debug SHA-256. Read-back now finds both release/debug SHA-1 and SHA-256. Final dry-run reports no missing certificates. Public Firebase Auth project-config validation returns HTTP200 for both release and debug, compared with release HTTP400 INVALID_CERT_HASH before repair. This is certificate/config validation, not a new end-to-end account login.

First SHA-1 POST returned HTTP404 after the certificate had actually persisted. Independent GET confirmed persistence; the idempotent rerun added the remaining SHA-256 entries. The script now handles this partial outcome only after successful certificate read-back, without claiming OAuth side effects. Five repair tests and four sensitivity tests pass. TEST and PROD certificate sets read back unchanged. No OAuth provider or Android application configuration was changed.

## Previous Play certificate — completed 16 December

The previous key is displayed at100% install base, first used11October2026 13:34. The quantum-ready key is displayed at0%. The browser download control did not yield a file (including a native accessibility click); copied fingerprints were not readable. Existing Play API access is disabled/insufficiently scoped, and existing owner credential read also returns403 insufficient scopes. No API or permission changes were made. A final ADB read could not connect to its server, so no additional installed-APK signer was retrieved.

The owner subsequently supplied the previous-key fingerprints: SHA-1 `94a9a24a56ccc3e50b295fcff2d44093cdddfdcf` and SHA-256 `451ad58133f68d4c51e2c37e8ee2d3952ca08160c258023e8dd11c513eda5002`. Fresh read-only PROD verification on 16 December confirms both registered, a matching BD Android OAuth client, and HTTP200 public Firebase Auth certificate validation. Previous-key fingerprint comparison is complete using owner-supplied Play values; no DER download or independent verification of the new quantum-ready keys is claimed. No configuration change was needed.

## Reproduction

```powershell
$env:SOCCER_ANALYTICS_CLOUD_SDK='C:/Program Files (x86)/Google/Cloud SDK/google-cloud-sdk'
& "$env:SOCCER_ANALYTICS_CLOUD_SDK/platform/bundledpython/python.exe" tools/analytics/suspected-installation-sensitivity.py --suspects-file mobile/build/bd-cert-suspect-hashes.json --output tools/analytics/BD_SUSPECTED_TEST_SENSITIVITY_2026-12-15.json
python gcp/cloud-build/repair_bd_dev_certificates.py
```

The input case manifest is local/ignored and contains only the two reviewed installation digests, not model/source predicates. Account and installation identifiers are not committed. The JSON contains aggregates only. See [origin evidence](../../docs/BD_CERT_ERROR_ORIGIN_REVIEW_2026-12-15.md) and [full aggregate result](BD_SUSPECTED_TEST_SENSITIVITY_2026-12-15.json).
