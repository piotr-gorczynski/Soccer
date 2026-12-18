# Global tournament succession automation

Status: implemented and locally verified; deployment is the next stage. No live
function, scheduler, trigger, Firestore document or IAM policy has been deployed.
See [implementation and DEV deployment guide](../firebase/functions/global-tournament-automation/README.md).

## Product rules

Run once daily at 09:00 Europe/Warsaw. On the calendar day immediately before
the current Global tournament's registrationDeadline, create its successor.

For predecessor P and successor N:

- N.registrationDeadline = P.matchesDeadline, exactly the same timestamp.
- N.matchesDeadline = N.registrationDeadline + 7 * 24 hours.
- N.visibleInFlavours = ["global"], exactly; never include BD.
- N.maxParticipants = 10, configurable in the environment's automation settings.
- N.regulation = P.regulation, provided it exists, is active and is suitable for
  a non-cash Global tournament. Never hardcode a PROD regulation ID in DEV.
- N.format = RoundRobin; N.status = registering; participantsCount = 0;
  createdAt = server timestamp; prizePool = {enabled: false}.
- Do not copy participants, matches, winners or payout data.
- Generate the English name using Gemini, including one leading emoji.

The seven-day duration is elapsed time (168 hours). The scheduler/calendar-day
decision uses Warsaw time, including DST. Registration copies the predecessor's
exact instant, so that boundary never shifts due to timezone conversion. Across
DST the new match deadline can differ by one local-clock hour; tests/documentation
must make that explicit rather than silently mixing calendar and elapsed weeks.

The current local Global JSON is Midnight Madness Cup: registration19 December
2026 22:59Z, matches2 January2027 22:59Z. If used as the predecessor, creation is
due18 December Warsaw, and the next tournament registers until2 January22:59Z
and ends9 January22:59Z. The title below is illustrative, not a live AI result:

```json
{
  "name": "⚽ Starlight Strikers Cup",
  "maxParticipants": 10,
  "registrationDeadline": "2027-01-02T22:59:00Z",
  "matchesDeadline": "2027-01-09T22:59:00Z",
  "regulation": "<active regulation ID read from the predecessor in DEV>",
  "visibleInFlavours": ["global"]
}
```

If the example payload's registration is19 December, its own one-week match
deadline must instead be26 December, not2 January. Existing tournaments are not
shortened automatically. Only newly generated successors get the seven-day rule.

## Repository integration

Existing creation schema: tools/create-tournament/create-tournament.js.
Existing start/end schedulers: firebase/functions/start-tournament/index.js and
firebase/functions/end-tournament/index.js. They continue to handle registration
closure, pairing and completion. Creation does not start matches or alter joining.

Existing AI integration: firebase/functions/check-nickname/index.js uses
@google/genai with Vertex AI and project-scoped credentials. Reuse that provider
pattern, not a new external AI account/key. Supply model/location through function
configuration, initially reviewing availability of the repository's existing
model before DEV deployment. The title function must not change nickname moderation.

Proposed new files:

- firebase/functions/global-tournament-automation/{index.js,automation.js,title.js,package.json}
- Tests beside the new function, using node:test and the Firestore emulator.
- gcp/cloud-build/deploy_global_tournament_automation.yaml
- gcp/cloud-build/trigger_global_tournament_automation.json
- A separate idempotent DEV settings bootstrap script invoked by the YAML.

Add only this codebase to firebase/firebase.json. No Android changes/version bump.
No changes to existing start/end functions or BD provisioning.

## State and selection

Store environment-local settings in settings/globalTournamentAutomation:

```json
{
  "enabled": true,
  "anchorTournamentId": "<explicitly verified initial Global tournament>",
  "maxParticipants": 10,
  "matchDurationDays": 7,
  "timeZone": "Europe/Warsaw"
}
```

The anchor is the next tournament in this single automated chain. On successful
creation/adoption, atomically advance anchorTournamentId to the successor.
Initial deployment requires one verified Global anchor and active regulation in
that environment. Bootstrap never overwrites existing settings. If absent,
ambiguous or invalid, report the issue rather than choosing an arbitrary document.

This makes the sequence explicit when several manually created tournaments exist.
Different environments have their own anchor and regulation IDs. Changing a
predecessor after its successor exists does not silently rewrite that successor.
Detect inconsistent dates and report an administrative conflict.

## One daily execution

1. Read enabled settings and anchor. If disabled, return disabled.
2. Verify Global-only visibility, valid timestamps, supported RoundRobin format,
   and matchesDeadline > registrationDeadline. Ignore BD/mixed-market documents.
3. If today precedes the day before registration closes, return not_due. Normal
   creation is on that previous calendar day. For a missed run, permit catch-up
   after this day only while P.matchesDeadline is still in the future; label it
   catch_up. A cancelled predecessor, unsupported status or expired new registration
   deadline creates nothing. Do not recover multiple expired generations at once.
4. Read and validate active Global non-cash regulation. Read existing Global
   future tournaments to detect manual successors, overlapping registration
   boundaries, existing deterministic successor IDs and normalized name collisions.
5. If exactly one valid manual successor already uses P.matchesDeadline as its
   registration boundary, adopt it instead of creating another. Ambiguous or
   conflicting manual successors require intervention. Do not alter their content.
6. Acquire a short transactional lease for P in a server-only automation ledger.
   This avoids overlapping AI calls. A stale lease can be recovered after expiry.
7. Ask Gemini for {"name":"..."} using structured output and a short bounded prompt.
   Pass only recent Global tournament names and non-personal seasonal context;
   no user/account data. Validate the response independently. At most two bounded
   attempts; no static/random title fallback if AI fails. Emit ai_failed and retry
   on the next daily run/catch-up rather than create an invalid tournament.
8. In a Firestore transaction, re-read settings, anchor, regulation, ledger, proposed
   successor and relevant manual-successor query. Confirm their state/dates remain
   valid and the lease is owned. Create only if absent, record the succession,
   and advance the anchor atomically. Do not invoke AI inside the transaction.
9. Log created/adopted/already_exists/not_due/conflict/ai_failed and identifiers,
   generated name, dates and deployed revision. Never log credentials/user data.

Use a deterministic new document ID global_next_<SHA-256(predecessorId), first 40 hex characters> and a ledger keyed
by the deterministic successor ID (and containing predecessorId). Reject a pre-existing document whose lineage/payload disagrees.
Do not overwrite it. Query reads in the final transaction protect against a manual
successor created between the initial scan and commit; emulator concurrency tests
must verify this with the selected Firestore SDK/query form.

The name context explicitly includes the previous title, up to20 recent titles,
the new match dates, seasonal descriptions for both hemispheres and optional
operator-approved events overlapping those dates. No current event is guessed.

## AI title contract

English, short football/grid/tactics competition name, one leading emoji, maximum
70 Unicode code points; no personal names, official sponsorship claims, prize
amounts, dates, gambling claims or offensive content. Recent names are treated as
data. Validate shape, length, characters and uniqueness after normalization; reject
multiline responses, extra JSON fields and blocked/empty model responses. Preserve
AI provenance/model and creation timestamp in the server-only ledger. Tournament
name remains compatible with existing clients.

AI output is only the name. Dates, regulation, capacity, flavour, status and prizes
are always constructed/validated by backend code, never accepted from the model.

## Deployment via YAML and Cloud Build trigger

Use a dedicated trigger, with its numeric prefix checked against the live registry
before creation. Do not assume a proposed number is unused. Model the manifest
after trigger_tournament_promotion.json: explicit sourceToBuild and gitFileSource
ref, Cloud Build service account, _ENVIRONMENT default dev.

The deployment YAML must:

1. Validate _ENVIRONMENT and map to the exact DEV/TEST/PROD project ID. The initial
   implementation/deployment is DEV only; no TEST/PROD trigger execution here.
2. Pull the matching remote branch and record its SHA; use that checkout for both
   tests and deployment. Compare the deployment revision with the requested remote
   head. Do not clone a moving branch later and silently deploy another revision.
3. Install Node22 dependencies, run unit tests and isolated emulator tests.
4. Verify required existing APIs/runtime identity. Manage the new runtime's minimal
   Firestore/Vertex permissions through reviewed YAML steps; no broad owner roles.
5. Deploy only the new codebase through Firebase CLI. A scheduled onSchedule
   function provisions its Cloud Scheduler job through the same deployment; do not
   create an extra parallel job manually. Set 0 9 * * *, Europe/Warsaw explicitly.
6. Bootstrap DEV settings with the reviewed DEV anchor; never use a PROD ID.
7. Verify function ACTIVE, job ENABLED, schedule/timezone, invocation authorization,
   exact source revision and target project. The job must not be publicly invocable.

Use firebase-functions/v2/scheduler, Node22, us-central1; maxInstances1/concurrency1
as an extra operational limit. Transactions/lineage remain the correctness guard
because scheduled execution may overlap or be retried. Short per-call AI timeout
and bounded retries prevent a long-running job from blocking the chain.

The deployment plan needs no additional index if the candidate scan uses a bounded
single-field flavour query and in-memory date/name checks. Do not claim an index is
ready until the implemented query is tested. Restrict automation settings/ledger
to backend writes and review existing Firestore rules against the new paths.

Local verification passed:13 unit/SDK tests,12 Firestore-emulator tests and3
deployment-verifier tests. YAML parsed with Cloud SDK and all7 rendered shell
steps passed bash -n. Actual DEV deployment, Vertex generation, private IAM/Scheduler
checks and repeated invocation are recorded in
[the deployment report](GLOBAL_TOURNAMENT_AUTOMATION_DEV_DEPLOYMENT_2026-12-18.md).

## Required tests and DEV acceptance

- Not due/today-before-boundary/due/catch-up/expired predecessor.
- Warsaw calendar boundary, year transition and DST; exact copied timestamp and
  exactly168-hour match duration.
- Global-only selection; BD/mixed visibility rejected; no prizes introduced.
- Missing/inactive/cash regulation rejected; no production ID fallback.
- Valid name, duplicate, malformed/unsafe/blocked response, timeout/AI outage.
- Repeated scheduler calls and concurrent runs create exactly one successor.
- Failure after AI, before commit and after commit; lease recovery.
- Manual successor adoption, ambiguous successor, concurrent manual creation.
- Predecessor deadline/regulation change while AI is running causes revalidation.
- Existing creation schema and promotion projection accept the generated document.
- DEV trigger pulls expected remote DEV SHA and deploys to exact DEV project.
- Controlled DEV anchor due tomorrow: run scheduler once, inspect all fields; run
  again, verify same successor and no duplicate. Use DEV fixtures only and record
  before/after state. Then verify the next daily run is not_due for the new anchor.

## Official implementation references

- [Scheduled Firebase functions and deployment](https://firebase.google.com/docs/functions/schedule-functions)
- [Firestore transaction retries and atomicity](https://firebase.google.com/docs/firestore/manage-data/transactions)
- [Gemini structured output](https://cloud.google.com/vertex-ai/generative-ai/docs/multimodal/control-generated-output)
