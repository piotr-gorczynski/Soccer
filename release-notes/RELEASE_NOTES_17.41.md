# 17.41 / 17.41-BD — versionCode 79

## Changes since 17.40

- Fix missing invitation receipt and tap reporting when Android starts the app
  process for a push notification. The app can defer observations in memory
  when it has a previously stored analytics grant. It submits them only after
  the current UMP and age checks allow measurement and the signed-in account
  still matches.
- Google Play notes cover the same change in all 20 Global locales and in
  Bangladesh English and Bengali.

## Verification

- Physical Global DEV testing on SM-A505FN and SM-A405FN confirmed that the
  invitation appeared in Android notifications with the recipient app open and
  with its process closed. Firestore recorded both receipt and tap in the
  foreground test and in the cold-process retest with the fix.
- The Global DEV build and all 32 focused Android tests passed. The physical
  test used a DEV build with versionCode 78 and the fix. Bangladesh was not
  independently tested on devices for this change.

## Version and environment

- Gradle sets the shared versionCode to 79 and versionName to 17.41. The
  Bangladesh flavour appends `-BD`.
- The fix uses the existing push observation backend in DEV, TEST and PROD.
