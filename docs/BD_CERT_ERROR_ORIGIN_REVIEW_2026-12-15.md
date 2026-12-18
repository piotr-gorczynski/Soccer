# Origin of the five BD certificate errors — 15 December 2026

## Conclusion and classification standard

No confirmed `ERROR_INVALID_CERT_HASH` affecting a genuine external BD player
installed through Google Play was found in the reviewed PROD daily exports
(15 November–14 December 2026). This is an absence of confirmed evidence, not proof
that every Play installation authenticates successfully.

All five observations are **Likely owner/test activity**, specifically suspected
automated application validation, with the operator unknown. They are **not
confirmed owner physical-device tests**. The multi-signal evidence below supports
the likely-test classification; neither model nor install source alone does so.
There is no exact Play/Test Lab run ID tying these sessions to Google. Do not label
them confirmed Google pre-launch tests or confirmed external-player failures.

No certificate, Firebase, OAuth, application code or production data was changed.
The previously prepared DEV repair was not applied during this origin review.
In the subsequent authorized follow-up it was applied and verified on DEV only;
see the [sensitivity and repair results](../tools/analytics/BD_SUSPECTED_TEST_SENSITIVITY_2026-12-15.md).

## Each event

Times derive from exported event_timestamp, with explicit UTC/Warsaw conversion.
Installation A and B are different SHA-256-correlated Analytics installation IDs;
raw identifiers are not included here. Six fractional digits retain the exported
microsecond precision and do not imply physical clock accuracy.

| # | UTC timestamp | Europe/Warsaw timestamp | Version | versionCode* | Installation | Classification |
|---|---|---|---|---:|---|---|
| 1 | 2026-11-28 09:06:53.879000 | 2026-11-28 10:06:53.879000 | 17.31-BD | 66 | A | Likely owner/test activity; suspected automated testing, operator unconfirmed |
| 2 | 2026-11-28 09:07:14.274000 | 2026-11-28 10:07:14.274000 | 17.31-BD | 66 | A | Likely owner/test activity; same installation/session as #1 |
| 3 | 2026-11-28 09:09:54.921000 | 2026-11-28 10:09:54.921000 | 17.31-BD | 66 | A | Likely owner/test activity; same installation/session as #1 |
| 4 | 2026-12-13 04:20:15.767002 | 2026-12-13 05:20:15.767002 | 17.36-BD | 72 | B | Likely owner/test activity; suspected automated testing, operator unconfirmed |
| 5 | 2026-12-13 04:23:09.581000 | 2026-12-13 05:23:09.581000 | 17.36-BD | 72 | B | Likely owner/test activity; same installation/session as #4 |

*versionCode is mapped from repository release records, not an independently
exported event field. Play Console independently displays 72 as 17.36-BD.

Every error is `method=google`, `step=authentication`, `_prod`, `release`,
`app_variant=bangladesh`, `install_source=manual_install`, Android 11,
hardware model **sdk_gphone_arm64**, system locale **en-us**, timezone offset
**-28800 seconds**. Manufacturer, marketing name and mobile_model_name are null;
the hardware-model field is populated and must not be omitted from diagnosis.

| Installation | IP-derived geography | Recorded app language | Correlated anonymous profile |
|---|---|---|---|
| A | United States / Georgia / Atlanta | en recorded later in same session; first two errors precede the language user property | oocbgh |
| B | United States / Virginia / Reston | en recorded later in same session; first error precedes the language user property | ovppyo |

A's current Firestore profile language is si, which is not evidence that the app
used Sinhala at error time. System locale is distinct from app language. Location
is IP-derived, not GPS or proof of the operator's physical location.

## Account and journey correlation

- Both errors initially have null Analytics user_id. Later events on the same
  installation include the app's pseudonymous account ID. Recomputing
  AnalyticsUserIdentity.forUid with `_prod` matches the two PROD profiles above.
- Firebase Auth confirms both accounts are anonymous: no email, no external
  providers, no display name. Creation/last-login times match the initial anonymous
  flow. Neither matches the checked explicit owner/reviewer profiles or owner
  email identities. Anonymous owner testing cannot be excluded from this alone.
- A: 211 events, 09:05:25–09:12:21 UTC on 28 November; B: 227 events,
  04:19:37–04:26:32 UTC on 13 December. No other observed version/date for these
  two installation IDs in the 1 November–14 December journey query.
- Both are approximately seven-minute, single-session journeys, with Facebook
  cancellation, Google certificate failure, anonymous fallback, tutorial/menu
  exploration, tournament screens, and **all five distinct signup-decline reasons**.
  No game-start/completion event appears in either journey. B selects four decline
  reasons in 18 seconds (04:23:40–04:23:58 UTC).
- The near-identical broad UI exploration, short session duration, anonymous
  profiles, emulator hardware, US geography/default locale and installer metadata
  together strongly suggest automated validation. No individual field establishes
  its operator. These are not five independent dissatisfied players.

## Physical-device and session history comparison

- Historical records identify SM-A505FN as Samsung/a50, Android 11, and SM-A405FN
  as Samsung, Android 9 in the supervised-device test records. The error hardware
  value differs from both. Android 11 alone would not exclude SM-A505FN.
- The 13 December release verification documents owner BD provider tests around
  21:04–21:19 Warsaw, using Firebase DEV. Errors #4/#5 are at 05:20/05:23 Warsaw,
  Firebase PROD. Global DEV Internal code74 tests earlier that day concern a
  different package/environment/version from 17.36-BD PROD/code72.
- Accessible root Codex session records contain SM-A505FN commands from
  09:07:44 UTC on 13 December, hours after the error session. No matching
  04:19–04:26 UTC owner device test was located. Archived 28 November continuation
  sessions are evening sessions; no matching 09:05–09:12 UTC owner test was found.
  This history is incomplete and its absence is not definitive proof.
- Local artifact reports confirm installed/updated DEV debug APKs, Play Global
  Internal codes73/74, and BD PROD-to-DEV replacement. None ties A/B to a Samsung
  app-instance ID or an owner UID. No stable Samsung Analytics installation ID
  matching A/B was found in the available evidence.

## Google Play automated report comparison

Read-only Play Console history shows pre-launch reports for code66 generated
22 November 17:24 and code72 generated 11 December 16:38 (UI-displayed times).
The inspected code72 report used **Google Medium Phone (16K), virtual, Android16,
arm64-v8a, en_US**. This does not match the Android11 error environment or its date.
Therefore that visible pre-launch execution cannot be used as confirmation of #4/#5.
Other review/validation infrastructure is possible, but remains a hypothesis.

Google documents automatic crawler interactions and test-only accounts, and an
official `firebase.test.lab` system property to identify Test Lab runs. This app
does not record that signal in the queried data. No test-run correlation ID is
available; no test/ownership classification was inferred solely from install_source.

## How manual_install is determined

Repository search found no application assignment of `manual_install` or
`app_info.install_source`. This is Firebase/Google Analytics SDK metadata.
Read-only bytecode inspection of the locally resolved Measurement SDK23.2.0,
`com.google.android.gms.measurement.internal.zzgi`, shows:

1. Read `PackageManager.getInstallerPackageName(packageName)`.
2. Null installer becomes `manual_install`.
3. `com.android.vending` is normalized separately (empty internal store marker).

This is the currently available dependency implementation, not a reconstruction
of every historical SDK. It explains the signal's meaning: unavailable installer
metadata, not a human/test classification or definitive distribution history.
ADB/Studio can produce it; an automated lab can too. Internal App Sharing and
testing tracks can use Play as installer; they must not automatically be grouped
with manual sideloads. Installer metadata is not signature attestation.

## Campaign-analysis correction

Maintain raw technical totals: five errors / two installations. Confirmed owner
physical testing: zero; likely automated test observations: five; confirmed genuine
external Google Play player failures: zero. Operator identity remains unresolved.

For 8–14 December, the two 17.36-BD errors belong in the **unconfirmed/probable-test
technical observations**, not the confirmed genuine-player onboarding-failure
numerator. Retain them for technical investigation and a sensitivity analysis.
Do not silently erase the raw count, claim all five were our physical tests, or
use them as evidence that production Play signing is broken. The earlier label
"not known test" meant no account match; it did not establish genuine player status.

## Evidence and official references

- Read-only BigQuery jobs: exact errors and same-installation journeys; PROD Auth
  and masked Firestore profile reads; SDK inspection; local release/test/session
  records; Play Console pre-launch report history/device table.
- [Release/testing record](RELEASE_17.37_FINAL_VERIFICATION.md)
- [Physical device history](GLOBAL_AGE_PROTECTION.md)
- [Firebase Analytics exported app/device metadata](https://support.google.com/analytics/answer/7029846?hl=en)
- [Google Play pre-launch testing](https://support.google.com/googleplay/android-developer/answer/9842757?hl=en)
- [Official Test Lab detection mechanism](https://firebase.google.com/docs/test-lab/troubleshooting)
