# 17.35 invitation backend promotion plan — approval required

Prepared 8 December 2026. **No commands in the deployment sections below have been run.**
Banner-fix commit: `dd5e9ba347c2362861e1b2c58a1c74b58c90dfcf`.
Required earlier backend implementation: `91055678737552a7997a971397e4057b5701bfd3`.

## Environments and verified trigger configuration

Cloud Build control project: `org-service-account-001`, global triggers, service account
`cloud-build-sa@org-service-account-001.iam.gserviceaccount.com`.
All eight existing triggers were described through CLI: enabled (disabled unset), default
`_ENVIRONMENT=dev`, GitHub repository `https://github.com/piotr-gorczynski/Soccer`.
Both sourceToBuild.ref and gitFileSource.revision currently contain `refs/heads/dev`.
No trigger configuration was changed.

| Order | Trigger | Configuration file | Resulting resources |
| --- | --- | --- | --- |
| 1 | 340-deploy-firestore-indexes | gcp/cloud-build/deploy_firestore_indexes.yaml | Firestore composite indexes |
| 2 | 240-deploy-accept-invite | gcp/cloud-build/deploy_accept_invite.yaml | acceptInvite |
| 3 | 350-deploy-create-invite | gcp/cloud-build/deploy_create_invite.yaml | createInvite |
| 4 | 360-deploy-cancel-invite | gcp/cloud-build/deploy_cancel_invite.yaml | cancelInvite |
| 5 | 390-deploy-expire-invite | gcp/cloud-build/deploy_expire_invite.yaml | expireInvite, getInvitationStatus |
| 6 | 400-deploy-expire-stale-invites | gcp/cloud-build/deploy_expire_stale_invites.yaml | expireStaleInvites |
| 7 | 270-deploy-send-invite-notification | gcp/cloud-build/deploy_send_invite_notification.yaml | sendInviteNotification |
| 8 | 250-deploy-clock-timeout | gcp/cloud-build/deploy_clock_timeout.yaml | clockTimeoutMatches, clockTimeoutTournamentMatches |

Target identities independently checked with `gcloud projects describe`:

| Stage | Remote branch | Environment substitution | Exact target project |
| --- | --- | --- | --- |
| TEST | test | _ENVIRONMENT=test | soccer-test-1753740291 (ACTIVE) |
| PROD | prod | _ENVIRONMENT=prod | soccer-prod-1754048346 (ACTIVE) |

YAMLs resolve projects by the `soccer-${_ENVIRONMENT}` name prefix, then take the first
result. Before **each** deployment, list matching projects and require exactly the intended
project; stop on ambiguity. Defaults are insufficient for TEST/PROD.

## Source and configuration gates before each trigger

1. Owner approves promotion. Preserve unrelated local database-copy edits; the existing sync
   scripts require a clean tree. Resolve their handling separately, without accidentally
   committing them as part of this release or discarding them. Do not silently run sync now.
2. After authorized dev→test or test→prod synchronization, fetch the remote branch and record
   its full SHA. Verify it contains both invitation commits and the release preparation.
   Keep that branch unchanged for the deployment sequence.
3. Describe the named trigger again; verify repository, YAML path, global region, service
   account, enabled status and environment settings. Compare the approved YAML and canonical
   helper files on the actual remote target branch.
4. Important: the triggers have an explicit configuration-file revision of dev. Do not
   assume a branch flag also changes this separately configured YAML source. Require the
   YAML on remote dev and on the target branch to be byte-identical to the approved version
   and freeze both refs during execution. If they differ, stop for an approved trigger/ref
   correction rather than silently deploying a different pipeline.
5. Invoke the existing trigger with BOTH the explicit requested branch and environment.
   The YAML itself clones `-b ${_ENVIRONMENT}` from remote GitHub for deployed application
   files. No local-working-tree upload or `gcloud builds submit` is allowed.
6. Record the returned build ID. Inspect substitutions, source/sourceProvenance/resolved
   revision and logs for the branch/project actually cloned. A trigger name or SUCCESS alone
   does not establish source identity. Stop on mismatch; cancel a mismatching build before
   deployment if still possible. Do not proceed to publication if any identity is unresolved.
7. After success, verify the deployed function source against `git show <approved-SHA>:...`
   including bundled lifecycle.js. Use the supported Cloud Functions generateDownloadUrl
   flow as in DEV; compare in memory, without retaining source URLs or credential material.

## TEST: commands after approval and remote synchronization

Run from `C:\Users\Dom\StudioProjects\Soccer`. These are separate gated steps, not an
unattended loop. Complete each post-check before running the next line.

```powershell
gcloud builds triggers run 340-deploy-firestore-indexes --branch=test --substitutions=_ENVIRONMENT=test --region=global --project=org-service-account-001 --format=json
# Wait until every required target index is READY before proceeding.
gcloud builds triggers run 240-deploy-accept-invite --branch=test --substitutions=_ENVIRONMENT=test --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 350-deploy-create-invite --branch=test --substitutions=_ENVIRONMENT=test --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 360-deploy-cancel-invite --branch=test --substitutions=_ENVIRONMENT=test --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 390-deploy-expire-invite --branch=test --substitutions=_ENVIRONMENT=test --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 400-deploy-expire-stale-invites --branch=test --substitutions=_ENVIRONMENT=test --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 270-deploy-send-invite-notification --branch=test --substitutions=_ENVIRONMENT=test --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 250-deploy-clock-timeout --branch=test --substitutions=_ENVIRONMENT=test --region=global --project=org-service-account-001 --format=json
```

Inspect each returned build using:

```powershell
gcloud builds describe <BUILD_ID> --region=global --project=org-service-account-001 --format=json
gcloud builds log <BUILD_ID> --region=global --project=org-service-account-001
```

After 340, inspect the target Firestore Admin index list and require READY, including the
outgoing invitation index on from/status/expireAt DESC. A successful submission is not
proof of index readiness. Do not interpret 'index already exists' as proof of all indexes.

After 390, verify getInvitationStatus ACTIVE, callable transport IAM as intended, Firebase
authentication and sender/recipient membership checks. Unauthenticated requests must be
rejected; another authenticated user must not read an invitation. Do not remove handler
authorization or grant broader application data access to make a smoke test pass.

Then run authorized isolated TEST fixtures for duplicate send/accept, active/completed
guards, expiry/cancel races, server clocks and actual two-device notifications/gameplay.
Do not use copied production FCM addresses or send notifications to real participants.

## PROD: only after TEST passes and separate promotion approval

After authorized remote test→prod synchronization, repeat all preflight/source checks and
the same index readiness barrier with target `soccer-prod-1754048346`.

```powershell
gcloud builds triggers run 340-deploy-firestore-indexes --branch=prod --substitutions=_ENVIRONMENT=prod --region=global --project=org-service-account-001 --format=json
# Wait until every required PROD index is READY before proceeding.
gcloud builds triggers run 240-deploy-accept-invite --branch=prod --substitutions=_ENVIRONMENT=prod --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 350-deploy-create-invite --branch=prod --substitutions=_ENVIRONMENT=prod --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 360-deploy-cancel-invite --branch=prod --substitutions=_ENVIRONMENT=prod --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 390-deploy-expire-invite --branch=prod --substitutions=_ENVIRONMENT=prod --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 400-deploy-expire-stale-invites --branch=prod --substitutions=_ENVIRONMENT=prod --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 270-deploy-send-invite-notification --branch=prod --substitutions=_ENVIRONMENT=prod --region=global --project=org-service-account-001 --format=json
gcloud builds triggers run 250-deploy-clock-timeout --branch=prod --substitutions=_ENVIRONMENT=prod --region=global --project=org-service-account-001 --format=json
```

Require SUCCESS, exact intended target and approved deployed source for every function.
Start PROD verification with read-only configuration/index/source/auth checks. Do not seed
production fixtures, invoke broad schedulers or send real-user test notifications without
authorization. Record existing versions/source references before deployment; rollback uses
an approved remote revision through the same triggers, never local files. The independent
branch clone means --sha alone does not pin the files cloned inside these existing YAMLs.

## Android publication gate

Only after the backend sequence and source/auth checks pass on PROD: validate fresh signed
PROD Global and BD bundles, package IDs, version 17.35 / 17.35-BD, code 71 and embedded PROD
Firebase resources. Recheck code availability if another upload intervened. Run appropriate
release-variant validation before upload. Obtain publication approval; this plan is not
permission to upload, submit for review, roll out or modify Play settings.

## References and evidence

- [Existing DEV deployment/source verification ledger](DEV_INVITATION_DEPLOYMENT_2026-12-08.md)
- [Banner physical tests and limitations](DEV_INVITATION_BANNER_FIX_2026-12-08.md)
- [Cloud Build trigger run CLI](https://cloud.google.com/sdk/gcloud/reference/builds/triggers/run)
- [Manual triggers and invocation overrides](https://cloud.google.com/build/docs/manually-build-code-source-repos)
- [GitFileSource revision semantics](https://cloud.google.com/build/docs/api/reference/rest/v1/projects.locations.triggers#GitFileSource)
- [Firebase callable authentication](https://firebase.google.com/docs/functions/callable)

Only reviewed summaries are committed. Raw trigger exports, source URLs and credentials
are not retained in the release documentation.
