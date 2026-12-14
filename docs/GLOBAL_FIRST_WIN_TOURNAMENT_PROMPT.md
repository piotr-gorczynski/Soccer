# Global first-win tournament invitation

Implemented on dev, 14 December 2026. Not deployed, published or physically tested.

- Reuses FirstWinTournamentPrompt, GameplayMilestones and PendingTournamentPromotion.
  Global local standalone games (types1/2) use the same first-win opportunity as BD;
  Global network/tournament results retain their existing result handling.
- Only a genuine first completed victory is eligible. A first loss does not consume
  the victory; existing recorded/legacy wins are not reset or relabelled. One prompt
  per device/tournament; Not now consumes exposure. No queued popup on later menus.
- Global accepts only a currently open, non-full, non-cash Global tournament,
  excluding existing participants. Logged-out users can read a small public offer;
  no automatic anonymous account is created. Selected tournament survives normal
  login/Terms/nickname and resumes existing RegulationActivity/join flow. Membership,
  capacity and deadline are rechecked before entering that flow. No automatic join.
- BD copy, cash eligibility, configured payouts, first-win semantics and menu card
  remain unchanged. Global does not get a new menu card. Existing age and consent
  gates remain in place; no additional ad/personalization permission is granted.

## Copy and analytics

Title: `You won! 🏆`

Global message: `Ready for a new challenge? Join a tournament and play against other players.`

Below: actual tournament name and registration deadline. No invented prize, wallet,
entry fee or age claim. Buttons reuse `Join tournament` / `Not now`. New copy is
translated in all20 resource locales; existing title/buttons already have translations.

Existing `first_win_tournament_prompt`, controlled `action=shown|join|not_now` and
`source=first_win` now work in Global. Global payload omits BD prize/currency fields.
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
and gcp/cloud-build/deploy_tournament_promotion.yaml, first from dev to DEV after
approval/commit, then TEST/PROD after promotion/approval. Do not deploy from local
files. No new callable, index, rules or join-backend deployment is required. Backend
must be updated before the Android release; an older backend returns BD offers and
the Global prompt rejects them safely, leaving the ordinary winner dialog.

Trigger-number correction:610-deploy-tournament-promotion is authoritative;
580-deploy-support-tickets deploys the help centre and is unrelated to this feature.

Physical DEV follow-up: fresh first-win state; first lose then win a standalone game;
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
