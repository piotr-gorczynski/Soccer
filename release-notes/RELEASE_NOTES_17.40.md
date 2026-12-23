# 17.40 / 17.40-BD — versionCode 78

## Changes since production 17.39 / 77

- New friendly and tournament invitations are valid for three minutes, using the
  authoritative server deadline. Previously created invitations retain their
  stored deadline; match clocks are unchanged.
- The waiting layout no longer contains a fixed five-minute placeholder. Existing
  published clients already read `expireAtMs` and `serverNowMs`, so the backend
  change also works before users upgrade to this release.
- Public Google Play notes describe this change in all 20 Global locales and in
  Bangladesh English/Bengali, preserving emoji bullets. The published 17.39 notes
  are restored to their original content; its push-observation changes are not
  presented as new features again.

## Verification

- Implementation source: `5d0dcdec`; physical DEV test report: `5a21f352`.
  Node regressions: 43 passed. Isolated Firestore demo emulator: six passed.
  Focused Android regressions: Global 56 and Bangladesh 56 passed, without skips.
- Physical DEV on SM-A505FN and SM-A405FN passed for both flavours: actual
  three-minute expiry, background push routing, acceptance before expiry and
  completed test matches. These used friendly invitations and versionCode 77 DEV
  APKs containing the fix, not the previously published code 77 production APKs.
  Tournament creation/deadline boundaries have automated coverage. No new physical
  results are claimed for the metadata-only version bump to 78.
- See `docs/INVITATION_VALIDITY_2026-12-23.md` for detailed evidence and limitations.
- Release metadata/manifest Gradle checks succeeded for both PROD flavours. Merged
  manifests confirm code 78, names 17.40 / 17.40-BD and no INTERNAL_TESTING restriction;
  generated Firebase resources reference `soccer-prod-1754048346`. All public locale
  blocks validate below 500 UTF-16 characters (longest: 67); BD texts match Global.
  This preparation did not build fresh code 78 AABs or repeat the functional suite.

## Version and environment

- Owner confirmed both code 77 applications are already in production. Do not
  upload another modified bundle with code 77. Gradle now uses code 78 and version
  names 17.40 / 17.40-BD. This retains the existing 17.x naming sequence.
- Build fresh `_prodGlobalRelease` and `_prodBangladeshRelease` AABs for upload.
  Firebase PROD isolation and DEV/TEST INTERNAL_TESTING restrictions are unchanged.
- Google Play availability of code 78 was not independently confirmed in this
  preparation; the Console and CLI access limitations were reported separately.

## Backend dependency — already deployed

- Triggers **350 → 270** succeeded on DEV, TEST and PROD. PROD revision
  `16aefd64` contains the change; the deployed source was compared with that
  revision. `createInvite` version 11 and `sendInviteNotification` version 13 are
  ACTIVE. PROD status and acceptance handlers also respect stored deadlines.
- Subsequent release-note synchronization does not change backend source. No
  additional backend deployment is required for 17.40 or this version bump.
- No Android publication, branch promotion or backend deployment is performed by
  this release preparation.
