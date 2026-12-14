# Global first-win tournament invitation

Implemented on dev, 14 December 2026. Backend deployed to DEV only (receipt below).
Android changes are not published or physically tested yet.

- Reuses FirstWinTournamentPrompt, GameplayMilestones and PendingTournamentPromotion.
  Global local standalone games (types1/2) use the same post-win opportunity as BD;
  Global network/tournament results retain their existing result handling.
- Each genuine completed victory can check the current promotion, including when
  earlier wins happened before the tournament existed. The first_win Analytics
  milestone remains installation-scoped; recorded/legacy wins are not reset or relabelled. One prompt
  per device/tournament; Not now consumes exposure. No queued popup on later menus.
- Global accepts only a currently open, non-full, non-cash Global tournament,
  excluding existing participants. Logged-out users can read a small public offer;
  no automatic anonymous account is created. Selected tournament survives normal
  login/Terms/nickname and resumes existing RegulationActivity/join flow. Membership,
  capacity and deadline are rechecked before entering that flow. No automatic join.
- BD copy, cash eligibility, configured payouts, first_win Analytics and menu card
  remain unchanged. Existing age and consent
  gates remain in place; no additional ad/personalization permission is granted.

## Global menu card (14 December follow-up)

Both flavours now share the scrollable Bangladesh menu layout and 64dp player image.
Global displays one currently eligible Global registration promotion, choosing the
earliest registration deadline (ID breaks ties). This is an upcoming tournament
invitation, not a live-match card. Existing participant filtering, refresh, expiry,
and the PendingTournamentPromotion login/Terms/nickname/rules flow are reused.
Global cards omit cash prize, minimum-age and wallet copy; BD cards retain their
existing content and multiple-offer behaviour. Cross-market offers are rejected.
Menu clicks keep the existing menu attribution; first-win attribution is unchanged.
The Global projection requires the existing promotion backend change already
deployed to DEV; this menu change adds no backend deployment requirement.

## Copy and analytics

Title: `You won! 🏆`

Global message: `Ready for a new challenge? Join a tournament and play against other players.`

Below: actual tournament name and registration deadline. No invented prize, wallet,
entry fee or age claim. Buttons reuse `Join tournament` / `Not now`. New copy is
translated in all20 resource locales; existing title/buttons already have translations.

Existing `first_win_tournament_prompt`, controlled `action=shown|join|not_now` and
`source=first_win` now work in Global. Global payload omits BD prize/currency fields.
These historical prompt/source names are retained for funnel continuity; a prompt
can now follow a later victory. They do not mean another first_win milestone occurred.
Only real tournament_join_success records joining; it retains source=first_win via
the existing bounded, account-owned attribution. Existing Analytics consent gating
applies to all events; unit checks are not live DebugView or Ads attribution proof.

## Backend dependency and release order

The legacy callable name getBangladeshTournamentPromotion is retained. Calls without
market keep BD behavior; `market=global` selects the new Global projection. Other
market values default to BD; caches are partitioned by controlled market. The
response contains only tournament ID/name/regulation/deadline/market and server time,
never participant profiles, counts, addresses or tokens. Global uses a single-field
status query and the established visibility policy, including legacy Global records.

Deploy the existing tournament-promotion function group via the existing trigger610
and gcp/cloud-build/deploy_tournament_promotion.yaml. DEV deployment completed after
owner approval/commit; TEST/PROD still require promotion/approval. Do not deploy from local
files. No new callable, index, rules or join-backend deployment is required. Backend
must be updated before the Android release; an older backend returns BD offers and
the Global prompt rejects them safely, leaving the ordinary winner dialog.

Trigger-number correction:610-deploy-tournament-promotion is authoritative;
580-deploy-support-tickets deploys the help centre and is unrelated to this feature.

Physical DEV follow-up: win before any promotion exists, create an eligible tournament,
then win again; expect the invitation and only one first_win milestone. Also test
first lose then win a standalone game;
verify a single dialog; Not now then another win/restart does not repeat; separate
fresh fixture Join→normal authentication→Terms/nickname if needed→existing rules/join;
verify membership filtering, expired/full/no offers, denied-consent Analytics and
source attribution. Do not reset a real user's age/consent or production data.

## Automated verification

- Backend projection/market cache:11 passed, zero failures; index.js syntax check passed.
- Targeted Android suite (prompt lifecycle, Menu onboarding continuation, public
  promotion model/membership, gameplay milestones and analytics): Global64 passed,
  one BD-only cash-copy test skipped; BD64 passed, one Global-only copy test skipped.
  Zero failures/errors. Each skipped copy test passed in its applicable market.
- Both DEV variants compiled successfully for those tests. New copy XML validated
  in all20 locales. No physical test, live API, DebugView or Ads verification claimed.
- Earlier unrelated local friends-counter and participant-list changes were retained.
  Version configuration, branches, backend environments and campaigns were not changed.

## DEV deployment receipt — 14 December 2026

- Code commit730c0107f0f0c35256ef1fc55dce3dba190a23f7 pushed to origin/dev.
  Includes the preceding authorized friends-counter and participant-list work.
- Corrected the earlier instruction:580 is support-tickets;610 is the relevant
  tournament-promotion trigger.580 was not run for this change.
- Trigger610-deploy-tournament-promotion called via CLI with --branch=dev,
  --substitutions=_ENVIRONMENT=dev, --project=org-service-account-001, --region=global.
- Build10943af9-90f9-4c51-ba14-6e0af83f37a5 SUCCESS; resolved source and COMMIT_SHA
  exactly730c0107f0f0c35256ef1fc55dce3dba190a23f7. Build tests11passed/0failed.
  Deployment log explicitly targets soccer-dev-1744877837. Function ACTIVE.
- Deployed function source archive index.js, promotion.js and package.json compared
  byte-for-byte (line endings normalized) against that commit:all matched. Temporary
  downloaded archive removed after comparison.
- Unauthenticated read-only callable smoke tests:Global HTTP200/schema OK/1 open
  offer; default BD HTTP200/schema OK/0 open offers at this checkpoint. No player,
  tournament, Auth or configuration records written by the smoke tests. These are
  API checks, not Android onboarding, DebugView or device-delivery verification.
- No TEST/PROD deployment, Android publication, version bump or campaign edits.
