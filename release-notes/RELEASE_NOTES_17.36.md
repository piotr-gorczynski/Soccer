# 17.36 / 17.36-BD — versionCode 72

## Scope since 17.35

- Tournament Invite is disabled for offline opponents without usable push registration.
  Online opponents remain invitable without push; offline opponents with usable push
  remain invitable. Last seen is not online.
- Existing profile/presence listeners refresh availability. The click handler rechecks
  cached availability; createInvite independently enforces reachability server-side.
- Localized explanation when an opponent cannot receive invitations, across all 20
  application languages.
- Restored the existing localized message for a player who blocks friendly invitations,
  instead of a generic send failure. Account and individual-block errors remain distinct.

Database-copy tooling, inactive-account cleanup and tournament configuration changes
since 17.35 are operational/backend changes, not additional Android user-facing features.

## Google Play notes

- Global: all 18 established Google Play locale sections, matching 17.35.
- Bangladesh: English (en-GB) and Bengali (bn-BD).
- Every bullet starts with an emoji; each locale stays within 500 characters.
- Version configuration changed from 17.35/71 to 17.36/72. No upload or publication
  performed. Code 72 is the next repository version; availability in Play Console
  has not been independently checked in this preparation.

## Verification and backend

- Reachability regression tests: Global 21/21, Bangladesh 21/21; backend 35/35.
- Translation audit: zero missing keys/pairs in both flavours.
- Full repository test-suite success and physical verification of this change are not claimed.
- Trigger 350 deployed to DEV, TEST and PROD successfully. PROD build
  b78814dc-aa6d-499d-9404-b5a38561a2d2, revision
  19433feca8b7bab8224f718c78ae81315a54af5c, createInvite version 10.
  Deployed index.js and lifecycle.js match that revision. No further backend
  deployment is required for these Android changes.
