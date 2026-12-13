# 17.37 / 17.37-BD — production versionCode 75

## Scope since the currently published 17.36 / 17.36-BD (72)

- Bangladesh now shares Global's deferred Analytics initialization boundary.
- Resolve current-process UMP consent before collecting Analytics. Preserve prior
  choices; withdrawal stops collection and network failure does not enable it.
- Handle four consent purposes separately. NOT_REQUIRED does not imply permission
  for advertiser data/personalization. Existing age protections remain intact.
- Apply consent/build metadata before enabling collection. No reserved-event replay
  or reconstruction of denied identifiers. Auth/Firestore/FCM remain independent.
- New DEV/TEST artifacts restricted to Play INTERNAL_TESTING; PROD unrestricted.
  Historical Global Internal73 and74 are DEV ONLY, never production artifacts.
- No changes to authentication methods, Terms, tournament rules, payouts or backend
  contracts. Invitation fixes already shipped in17.36 and are not new17.37 notes.

## Versions and notes

Normal Gradle:75, Global 17.37, BD 17.37-BD. Fresh Play check 13 December: both PROD
apps 72; highest Global bundle 74 Internal; highest BD 72. Code 75 not listed; recheck
before upload. Global notes retain 18 locale sections; BD en-GB/bn-BD; emoji bullets
and all sections within 500 characters. No production upload/publication performed.

## Verification

- Targeted regressions: Global 137 passed / 3 flavour skips, BD 122 passed / 18 flavour skips;
  all 21 skips passed in their applicable other market. Both DEV 74 APKs built.
- Global live SM-A505FN: regular Play 73→74 retained account/settings/denied consent/
  age flow/FCM/tournament registration. Normal Facebook, Google and Email login
  passed; repeat email login reused Terms/nickname. Nickname needed one retry;
  first-attempt cause remains unconfirmed. Registration is not push-delivery proof.
- New code 75 six-market/environment merged manifests and Google Services tasks
  succeeded. Firebase isolation and release audience checks passed for all six.
- Read-only PROD review confirmed all 20 callables plus service-check and both clock
  functions ACTIVE. No changed/new backend dependency; no deployment required.
- Subsequent owner-authorized BD DEV replacement on SM-A505FN: normal Facebook,
  Google and verified Email (PlayerAK7VSF) passed with FCM registration. Owner
  accepted BD Terms. Real grant/settings/account survived local debug72→74.
  Fixture originated on74 then downgraded to72 without clearing data; both APKs
  verified Firebase DEV and the same debug signature. This is not a Play update.
- With persisted enabled Analytics, current UMP callback preceded Analytics
  authorization/SDK initialization. Offline cold start did not initialize Analytics;
  offline UI could not be verified reliably. Network and diagnostic settings restored.

## Recommendation

**GO technical recommendation for PROD, with documented residual test limitations;
not authorization to publish or promote.** The previously blocked BD provider and
shared enabled-consent migration checks now passed. Global's combined enabled-state
upgrade/age-gate case has automated coverage, not a physical migration; its real
Play update covered denied consent. Regional NOT_REQUIRED and parental responses
remain automated/simulated, not genuine live coverage. No fresh BD tournament join
was performed in this final session; earlier Global live join passed. No observed
release regression/new backend dependency. No branch promotion/deployment performed.

Complete evidence, all 21 skip reasons, current source references, device-install
rejection and remaining approval boundaries:
[Final verification](../docs/RELEASE_17.37_FINAL_VERIFICATION.md).
Actual Google Ads attribution is a separate post-release check on genuine traffic.
