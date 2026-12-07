# 17.34 / 17.34-BD — versionCode 70

Previous owner-confirmed production release: 17.33 / 17.33-BD, versionCode 69.

## Android changes

- Complete the previously missing 51 interface resource keys across application locales. Translation audit reports no missing pairs for either flavor.
- Global: show the existing loading UI during age rechecks instead of briefly displaying the previous age screen when returning to the app. Age and consent requirements remain unchanged.
- Both flavors: inspect the server-confirmed accountDeleted flag before login profile writes. A deleted profile ends the matching session, clears its cached identity and pending login, and displays a localized explanation. Do not restore deleted accounts or weaken backend rules. Network errors and permission failures alone do not imply deletion; stale responses cannot sign out a newer account.
- Deleted-account message translated into all 20 application languages.

## Google Play notes

- Global: all 18 locale sections from the previous Google Play notes; each point begins with an emoji.
- Bangladesh: English and Bengali only, with an emoji at the start of every point.
- Global age-screen fix is not advertised in Bangladesh notes.

## Validation and limitations

- DeletedProfileLoginTest: four tests passed on each DEV flavor (eight executions), covering deleted/active/missing profiles, stale sessions and ordinary profile-read failures.
- Additional existing analytics suites were attempted: seven failures on Global and eight on Bangladesh, primarily missing mocked analytics calls. These suites are not green; this release preparation does not claim full regression coverage or verified live analytics.
- Previous age-screen fix: 16 focused tests passed (GlobalAgeActivity, GlobalAgePolicy and AgeAccessEntry).
- Translation audit: zero missing resource pairs for both flavors.
- Release-note locale sets, emoji prefixes and 500-character section limits checked during preparation.
- Production artifacts and physical Facebook login with this patch have not been tested in this preparation task.

## Distribution

- Build fresh PROD Global and Bangladesh release artifacts for Google Play.
- These Android changes require no new Google Cloud Function, rules or index deployment.
- Commit and push DEV only. Branch synchronization and Google Play rollout remain separate operator steps.
