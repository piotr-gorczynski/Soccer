# Global tournament automation

Implemented and deployed to **DEV only** through trigger 620. Real Scheduler
execution generated a Vertex AI title and one successor tournament; a second run
returned `not_due` without duplication. See the
[deployment report](../../../docs/GLOBAL_TOURNAMENT_AUTOMATION_DEV_DEPLOYMENT_2026-12-18.md)
and [design](../../../docs/GLOBAL_TOURNAMENT_AUTOMATION_DESIGN.md).
No Android release or existing start/end-function redeployment is needed.

## Behaviour

`createNextGlobalTournament`: Gen2, Node22, us-central1; daily `0 9 * * *`,
Europe/Warsaw. A Global-only predecessor becomes due on the calendar day before
registration closes. Catch up on a missed day while its match deadline is future.
The successor registers until that exact match deadline, then plays for168 hours.

Gemini receives the predecessor title, up to20 recent Global names, the NEW match
dates, northern/southern seasons and only explicitly approved overlapping events.
No live news/event lookup or user data is sent. The AI returns only a name; backend
code owns every date, rule, prize, capacity and market field. Empty/unsafe/malformed
or duplicate responses are rejected, with two bounded attempts and no static fallback.
AI safety settings also apply; lexical validation is not a guarantee of perfect
semantic moderation. Review generated names during the DEV pilot.

Atomic settings advancement, a180-second recoverable lease, a deterministic hashed
successor ID and a server-only ledger prevent duplicates. AI runs outside transaction
callbacks. A compatible manual successor is adopted, not rewritten. Multiple/conflicting
successors or stale context fail closed. Existing/manual tournament durations are
preserved; only generated successors use one week. Unsupported/cash/BD predecessors
and inactive/cash/BD regulations are rejected.

## Initial environment-local configuration

Deployment bootstrap creates `settings/globalTournamentAutomation` only if absent.
An explicit valid anchor from THAT project's Firestore is required for the first
deployment. Existing settings, anchor and enabled decisions are preserved on updates.
Default deployment substitution leaves the automation disabled until explicitly enabled.

```json
{
  "enabled": true,
  "anchorTournamentId": "<reviewed environment-local Global tournament>",
  "maxParticipants": 10,
  "matchDurationDays": 7,
  "timeZone": "Europe/Warsaw",
  "eventContext": []
}
```

Optional event example (operator-approved context, not a default news assertion):

```json
{
  "eventContext": [
    { "label": "New Year", "startDate": "2027-01-01", "endDate": "2027-01-03" }
  ]
}
```

Once created/adopted, the successor becomes the anchor automatically. There is no
weekly JSON task. Keep settings and ledger changes in trusted Admin tooling; current
Firestore rules forbid client writes, and the ledger is denied by the default rule.
No new rules deployment is required. Authenticated clients can already read settings;
do not put secrets or personal data in this configuration.

## Local verification

From repository root, Node22 and an installed official Firestore emulator/Java:

```powershell
npm ci --prefix firebase/functions/global-tournament-automation --ignore-scripts
npm test --prefix firebase/functions/global-tournament-automation
$env:JAVA_HOME = 'C:/Program Files/Android/Android Studio1/jbr'
node firebase/functions/global-tournament-automation/run-emulator-tests.js
python -m unittest discover -s gcp/cloud-build -p test_verify_global_tournament_automation.py
```

Set FIRESTORE_EMULATOR_JAR if the JAR is not in the standard local cache. Tests use
only loopback port8897 and fixed demo project `demo-soccer-global-automation`.
The runner refuses an occupied port and cleans up its own Java process. Test AI is
injected, not presented as live Vertex verification. Dependencies/lockfile are pinned;
@firebase/util1.15.1 is held for Node22 compatibility (newer transitive releases can
require Node24). Recheck this override when changing runtime/dependencies.

Verified locally:13 unit/SDK tests,12 real Firestore-emulator tests and3 deployment
verifier tests. Covers parallel calls, manual adoption during generation, AI failure,
stale leases, policy/deadline changes, rule write denial, timezone/DST/year boundaries,
schema compatibility with the existing Global promotion and private invocation checks.

## Next stage: reviewed DEV deployment through the trigger

Prepared files:

- `gcp/cloud-build/trigger_global_tournament_automation.json`
- `gcp/cloud-build/deploy_global_tournament_automation.yaml`
- `gcp/cloud-build/verify_global_tournament_automation.py`

Proposed trigger **620-deploy-global-tournament-automation**. Prefix620 was unused
in the existing global/us-central1 registry at implementation review. Recheck before
creating it. The manifest is NOT an already-created trigger. New resource creation,
API enabling and dedicated-runtime IAM grants happen only when deployment is approved
and the prepared YAML is executed.

The trigger defaults to DEV and pulls the matching remote branch. The caller must
supply a full `_EXPECTED_REVISION`; a moved branch fails rather than silently deploying
another commit. When COMMIT_SHA is supplied by Cloud Build it must also match. All
tests/deployment use the same detached checkout. Explicit project mapping prevents
accidental name-filter project selection.

The YAML runs locked installs, unit tests and the local emulator, provisions the
dedicated runtime with Firestore/Vertex/logging roles, initializes settings, and
deploys ONLY this function codebase. Firebase creates the scheduler. It then verifies
ACTIVE, runtime, revision, target project, schedule/timezone, Scheduler OIDC identity
and private Cloud Run invocation (including the IAM-disable annotation).

Before approved execution: review the DEV anchor/regulation, confirm Vertex model
availability and function/build-service-account permissions. `_AI_MODEL` defaults to
the repository's existing `gemini-3.5-flash`, `_AI_LOCATION=global`. Availability and a
genuine title response were verified on DEV with the deployed runtime identity.
No TEST/PROD run is authorized by implementation.

Deployment command pattern (executed on DEV; review each environment separately):

```powershell
gcloud builds triggers import --source=gcp/cloud-build/trigger_global_tournament_automation.json --project=org-service-account-001 --region=global
$globalAutomationRevision = (git ls-remote origin refs/heads/dev).Split()[0]
$devAnchorTournamentId = '<reviewed DEV Global tournament ID>'
gcloud builds triggers run 620-deploy-global-tournament-automation --branch=dev --project=org-service-account-001 --region=global --substitutions="_ENVIRONMENT=dev,_EXPECTED_REVISION=$globalAutomationRevision,_ANCHOR_TOURNAMENT_ID=$devAnchorTournamentId,_AUTOMATION_ENABLED=true"
```

After SUCCESS: compare deployed revision/project and run a controlled DEV due-tomorrow
fixture through `gcloud scheduler jobs run firebase-schedule-createNextGlobalTournament-us-central1 --location=us-central1 --project=soccer-dev-1744877837`.
Inspect the created name/fields/ledger, invoke again and verify no duplicate.
That is a real DEV smoke test, distinct from the completed local emulator tests.


### Live DEV AI preflight — 18 December 2026

The existing Vertex model is available. The first 512-token structured request
returned MAX_TOKENS due to default reasoning. Title generation now explicitly uses
thinkingLevel MINIMAL; incomplete responses remain rejected even if their text is
parseable JSON. The actual JavaScript SDK generator returned STOP and a valid title
in a live DEV preflight using existing deployment credentials. The scheduled
function's own runtime identity subsequently passed the deployment smoke test.

Official model guidance: https://docs.cloud.google.com/gemini/platform/models/guides/gemini-3-5-flash
