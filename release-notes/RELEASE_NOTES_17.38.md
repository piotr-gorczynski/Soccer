# 17.38 / 17.38-BD — versionCode 76

## Changes since production 17.37 / 75

- Refresh Invite Friend invitation counters when returning from the waiting screen;
  ignore stale counter callbacks.
- Registering tournaments expose a translated PARTICIPANTS button, alongside
  Join/Leave with wrapping. Preview names and presence without wins/results.
- Global gains the existing post-win tournament onboarding and menu promotion.
  Shared scrollable menu uses a 64dp player; Global selects the nearest eligible
  Global registration deadline and omits Bangladesh cash/payout copy.
- Both flavours check promotions after subsequent wins, including wins after a
  tournament was created. One prompt per device/tournament; Not now suppresses
  repeats. first_win Analytics remains installation-scoped. Historical funnel
  event/source names remain unchanged and must not be interpreted as another win.
- Shared login layout puts Start Playing first and retains all translations.
  Payout help remains BD-only; authentication providers and protections unchanged.
- DEV Global Debug defaults to official SDK Age Signals simulation for local
  installs. Explicit real override remains available; TEST/PROD and every Release
  build retain the real client. This is not a production bypass.
- Include owner-edited local Bangladesh tournament configurations. Committing JSON
  does not update a remote tournament or deploy backend configuration.

## Verification

- Post-win prompt and milestones: 58 passed, 2 market-specific skips across flavours.
- Login context/layout: 16 passed across flavours.
- Menu promotion/layout/navigation: 45 passed, 1 Global-only skip in BD.
- Prior DEV age simulation/isolation checks: 13 passed; PROD Release client compiled
  and inspected as real-only, with no debug test activity.
- Owner confirmed latest menu and post-win behaviour on phone.
- Global notes include 20 locales; BD en-GB/bn-BD. Emoji bullets, each section <=500 chars.

## Release and backend dependency

Normal Gradle code advances 75 to 76; names 17.38 and 17.38-BD.
No Play upload/publication or branch promotion is part of this preparation.
Code 76 is new in this repository; recheck Play availability before upload.
The earlier Global projection in getBangladeshTournamentPromotion is deployed to
DEV only. Promote/deploy the reviewed backend via trigger 610 from the respective
remote branch before releasing Global menu/post-win invitations to PROD. The menu,
login, counter and prompt-frequency updates introduce no additional backend changes.
Preserve existing DEV/TEST INTERNAL_TESTING restrictions and Firebase isolation.
