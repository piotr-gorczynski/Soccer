# DEV deployment and live verification — 20 December 2026

## Scope and commits

Owner authorized committing all pending dev changes, then CLI deployments in order
300 → 560, followed by DEV verification. No TEST/PROD deployment, Android publication
or version bump was performed.

- `450e97bd`: inactivity/withdrawal and transactional starter implementation.
- `6cb218abca44cf6ed335ef7168e610e802446c19`: committed remaining Android presence
  refresh changes; all pending changes pushed and remote dev verified before builds.
- `9b9d824f29d80fe74599473ab2fc4243070436ff`: live verification revealed plain console
  summaries were split into text lines. Switched to the Firebase structured logger,
  added runtime tests, and used generic `fcm_not_registered` for presence (the
  anonymous-specific reason remains exclusively the withdrawal audit reason).

## Existing triggers and deployed source

Both trigger configurations were read before execution: Git source and YAML source
`refs/heads/dev`, environment substitution `dev`, existing deployment service account.
All target projects were confirmed as `soccer-dev-1744877837`.

| Trigger | Build | Source | Result | Deployed function version |
| --- | --- | --- | --- | --- |
| 300 | `4a07e9cc-26ce-45d1-9df3-8e5b1dafa112` | `6cb218ab…` | SUCCESS | startTournament 11 |
| 560 | `2ee91028-0185-494e-84fd-3c8d76116e17` | `6cb218ab…` | SUCCESS | verifyInactiveFcmRegistrations 2 |
| 560, logging correction | `342aa5f4-b51f-4a5d-9648-ac5258cb1480` | `9b9d824f…` | SUCCESS | verifyInactiveFcmRegistrations 3 |

Cloud Build sourceProvenance matched each expected full SHA. Independently downloaded
the deployed Gen1 source archives without logging signed URLs or credentials and
compared normalized source contents against Git: starter index/package/round-robin;
verifier index/package/verification and packaged activity helper. All matched.
The starter source is unchanged by the logging-only follow-up.

Commands used (project/account flags shown to prevent active-account ambiguity):

```powershell
gcloud builds triggers run 300-deploy-start-tournament --branch=dev --project=org-service-account-001 --region=global --account=cloud-build-sa@org-service-account-001.iam.gserviceaccount.com --substitutions='_ENVIRONMENT=dev'
gcloud builds triggers run 560-deploy-verify-inactive-fcm-registrations --branch=dev --project=org-service-account-001 --region=global --account=cloud-build-sa@org-service-account-001.iam.gserviceaccount.com --substitutions='_ENVIRONMENT=dev'
gcloud scheduler jobs run firebase-schedule-verifyInactiveFcmRegistrations-us-central1 --location=us-central1 --project=soccer-dev-1744877837 --account=cloud-build-sa@org-service-account-001.iam.gserviceaccount.com
gcloud scheduler jobs run firebase-schedule-startTournament-us-central1 --location=us-central1 --project=soccer-dev-1744877837 --account=cloud-build-sa@org-service-account-001.iam.gserviceaccount.com
```

Verifier Scheduler remains enabled, every 24 hours, Europe/Warsaw. Existing starter
Scheduler is reused. No direct local-source function deployment was used.

## Automated verification

- New Firestore-emulator integration scenarios: 33 passed, no skips.
- Runtime schedule/pagination/structured logging/sanitized failure tests: 2 passed.
- Existing presence, cleanup and cash-eligibility regressions: 44 passed.
- MatchAdapterTest: Global 6 passed and Bangladesh 6 passed, no skips.

The initial combined Gradle invocation accidentally applied the class filter only
to the final task, running the broader Global suite. It reported unrelated failures
in AccountEmailVerificationUiTest, AccountSignedOutTest, SDK selection and localized
anonymous-login tests. That broad run was stopped; both intended class-filtered tasks
were then run separately and passed. Do not describe the whole Android suite as green
or infer production Android release readiness from this backend verification.

## Live synthetic DEV cases

Fixture run prefix: `dev_fcm_smoke_1797793439872`, six Auth accounts and six isolated
non-cash tournament documents, clearly named `[DEV SMOKE]`. Auth creation/sign-in
timestamps were imported through the Admin testing setup, and RTDB/profile activity
was controlled. These are artificial test accounts, not genuine player journeys.
Random syntactically valid FIDs belonging to no device yielded a real FCM
`messaging/installation-id-not-registered` response; no real phone was targeted by
the controlled fixtures. No fake response was injected into the deployed function.

| Case | Expected and observed result of verifier |
| --- | --- |
| Anonymous Global, inactive 26h, definitive NotRegistered | Participant removed, count 2→1, one private audit |
| Anonymous BD, inactive 26h, definitive NotRegistered | Participant removed, count 2→1, one private audit |
| Anonymous, inactive 23h | Preserved; no verifier probe |
| Email account, inactive 26h, NotRegistered | Registration preserved; invalid target cleared |
| Anonymous, no FCM identifier and no confirmed proof | Registration preserved |
| Old anonymous Auth/profile but recent RTDB heartbeat | Registration preserved; no verifier probe |

All six Auth accounts and profiles remained present. Withdrawn cases retained their
historical RTDB activity and archived participant data. The old-target clearing and
withdrawal reason were verified directly in Firestore/RTDB, without exposing FCM IDs.
The fixtures remain on DEV for inspection; they are not production tournaments.

First live verifier execution: `2026-12-20T19:10:49Z` to `19:11:25Z`, status `ok`,
about 35.2 seconds. It scanned 252 Auth users, classified 245 inactive candidates,
received 27 definitive NotRegistered results, found 24 anonymous accounts among
those, and removed exactly the two synthetic registrations. Processing errors: 0.

There were also 28 non-definitive probe failures in existing DEV data. One remaining
non-fixture registration was sampled with the same silent probe and returned
`messaging/mismatched-credential`, consistent with copied cross-project registration
data. This sample does not prove that all 28 had the same cause. Such failures were
not treated as NotRegistered and did not trigger participant removal. FCM accepted
probes and live temporary-network/account-linking races remain covered by controlled
automated tests, not by a claimed physical-device reproduction.

## Live starter verification

Only the six synthetic registration deadlines were advanced for the start test;
no PROD deadlines were modified. The existing DEV Scheduler was invoked directly.
`startTournament` completed `ok` in about 6.15 seconds at `19:15:56Z`.
All six synthetic tournaments became running. The withdrawn cases had one remaining
participant and zero fixtures; the four preserved cases had two participants and
one fixture each. No removed UID appeared in a fixture. Counters matched membership.
Existing starter notification cleanup invalidated the remaining synthetic FIDs;
that does not retroactively change the earlier verifier-preservation result.

Final version 3 verifier was invoked again at `19:17:49Z` and completed `ok` at
`19:18:05Z` (15.2 seconds application duration). Cloud Logging now has actual
`jsonPayload.summary`, `inactivityThresholdHours=24` and durationMs fields. It scanned
252 users, reported zero new withdrawals and zero processingErrors; the same 28
non-definitive probe failures remain separate. Repeated starter execution completed
`ok` in 98 ms. Fresh assertions confirmed the same participant counts, exactly one
audit for each removed registration, zero duplicate fixtures and all accounts and
profiles preserved.

The older starter's presence cleanup still zeros heartbeat without the verifier's
new history preservation logic. Thus post-start presence of these fixtures is not
used as evidence of new player inactivity; this pre-existing path was not broadened
as part of the transactional starter change.

## Boundaries

The distributed Auth/RTDB/Firestore commit gap and required registration-policy
disclosure review remain as documented in `INACTIVE_FCM_TOURNAMENT_WITHDRAWAL.md`.
No cross-service atomicity or production-scale reliability guarantee is claimed.
Observed DEV runtime is not a forecast of PROD latency/cost; copied registrations
affect the probe-failure mix. All remote branch changes remain on dev only.
