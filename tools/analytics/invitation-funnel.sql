-- Standard SQL. Read-only; replace project/dataset for DEV/TEST.
-- Daily export only to avoid daily/intraday double counting; report freshness separately.
-- Client observations only: backend FCM submissions/commits stay in Cloud Logging.
DECLARE date_from STRING DEFAULT '20261207';
DECLARE date_to STRING DEFAULT '20261214';
WITH observations AS (
  SELECT event_date, app_info.id AS package_name, app_info.version AS version,
    user_pseudo_id,
    (SELECT value.string_value FROM UNNEST(event_params) WHERE key='app_environment') AS environment,
    (SELECT value.string_value FROM UNNEST(event_params) WHERE key='stage') AS stage,
    (SELECT value.string_value FROM UNNEST(event_params) WHERE key='outcome') AS outcome,
    (SELECT value.string_value FROM UNNEST(event_params) WHERE key='reason') AS reason,
    (SELECT value.string_value FROM UNNEST(event_params) WHERE key='tournament_id') AS tournament_id,
    (SELECT value.string_value FROM UNNEST(event_params) WHERE key='cancellation_source') AS cancellation_source
  FROM `soccer-prod-1754048346.analytics_503154947.events_*`
  WHERE _TABLE_SUFFIX BETWEEN date_from AND date_to
    AND event_name='invitation_lifecycle'
    AND app_info.id IN ('piotr_gorczynski.soccer2','piotr_gorczynski.soccer2.bd')
)
SELECT event_date, package_name, version, environment, tournament_id,
       stage, outcome, reason, cancellation_source,
       COUNT(*) AS observations, COUNT(DISTINCT user_pseudo_id) AS distinct_devices
FROM observations
WHERE environment='prod'
GROUP BY ALL
ORDER BY event_date, package_name, version, tournament_id, stage;
-- Counts are not exactly-once invites/matches. No invitation identifier is logged;
-- no exact per-invitation attribution is possible. Use Firestore for exact game totals.
-- Consent/age gating and delayed exports affect coverage. app_exception counts do not
-- establish Crashlytics crash-free user/session rates.
