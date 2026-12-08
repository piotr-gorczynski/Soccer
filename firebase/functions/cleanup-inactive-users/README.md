# Incomplete anonymous account cleanup

The function has an explicit 540-second timeout. The default 60 seconds interrupted
the production scan before it reached all users. This provides more execution time;
it does not change eligibility or eliminate the need to optimize larger scans.

The daily `cleanupInactiveUsers` job additionally handles accounts whose Auth
provider list is empty (and which have no email/phone), without a nonblank nickname,
after strictly more than 30 days without known activity. Terms acceptance and FCM
availability do not affect this specific rule.

Activity is the latest of Auth creation/sign-in/token refresh, RTDB heartbeat or
preserved `last_activity_at`, per-variant last-seen timestamps and Terms acceptance.
`offline_marked_at` is a backend decision, not user activity. Unknown activity and
online/deleted accounts are excluded. Recent incomplete accounts cannot fall
through to the legacy cleanup path.

Named/registered accounts now use the same latest-activity calculation instead
of only Auth's last sign-in. RTDB `status/{uid}/last_activity_at` remains valid
when heartbeat is zero. A recent signal from either market or Auth token refresh
protects the account. Unknown activity, read failures and online/deleted status
skip legacy deletion and forced-offline actions. Activity is re-read after the
relationship scan before either action, so a return during the scan can stop it.
The legacy Terms/NotRegistered/provider rules and relationship protections remain.

Presence updates skip an already `offline` account, even if its heartbeat is
nonzero, without writing or starting a transaction. Missing/online/deleted records
are also preserved. Other eligible presence updates use an RTDB transaction that
rechecks state and activity to avoid overwriting a concurrent return. It preserves
the maximum heartbeat/activity timestamp before zeroing heartbeat. Per-account
outcomes and the final presence summary distinguish `marked_offline`,
`already_offline` and `state_changed_or_missing`; skipped accounts are not logged
as successfully forced offline. No FCM target or error is changed by this step.

Existing invitation, match, tournament participation and friendship checks remain;
payments, support tickets and outgoing friendships also block this new deletion
path. Auth/profile/activity are re-read after those checks before using the existing
account-deletion handler. Read errors skip deletion. These final reads reduce races
but do not make Auth/Firestore/RTDB deletion one atomic operation.

The existing Auth-deletion handler retains/minimizes historical and legal profile
records. Other account cleanup rules are unchanged.

Tests: `node --test firebase/functions/cleanup-inactive-users/*.test.js`

Deploy using trigger 500 with matching source branch and `_ENVIRONMENT`; its YAML
must include `incomplete-anonymous.js`. Unit tests do not perform real deletions.
