-- Read-only aggregate audit. Set dates and release versions for the approved cohort.
-- Daily tables only: never combine daily/intraday exports for the same date.
-- Does not retrieve any advertising ID, click ID, app-instance ID, UID or FCM target.
DECLARE date_from STRING DEFAULT '20261211';
DECLARE date_to STRING DEFAULT '20261213';
DECLARE versions ARRAY<STRING> DEFAULT []; -- e.g. ['17.36', '17.36-BD']

WITH observations AS (
  SELECT event_date, event_name, app_info.id AS package_name,
    app_info.version AS version, geo.country AS country,
    privacy_info.analytics_storage, privacy_info.ads_storage,
    (SELECT value.string_value FROM UNNEST(event_params) WHERE key='app_environment') AS environment,
    (SELECT value.string_value FROM UNNEST(event_params) WHERE key='app_build_type') AS build_type,
    traffic_source.source AS first_source, traffic_source.medium AS first_medium,
    user_pseudo_id,
    collected_traffic_source.gclid IS NOT NULL AS has_click_identifier,
    session_traffic_source_last_click.google_ads_campaign.campaign_id IS NOT NULL AS has_ads_session
  FROM `soccer-prod-1754048346.analytics_503154947.events_*`
  WHERE _TABLE_SUFFIX BETWEEN date_from AND date_to
    AND app_info.id IN ('piotr_gorczynski.soccer2','piotr_gorczynski.soccer2.bd')
    AND (ARRAY_LENGTH(versions)=0 OR app_info.version IN UNNEST(versions))
    AND event_name IN ('first_open','firebase_campaign','first_game_completed',
                       'first_win','login_success','tournament_join_success')
)
SELECT event_date, package_name, version, country,
  COALESCE(environment,'unknown') AS environment,
  COALESCE(build_type,'unknown') AS build_type,
  event_name, analytics_storage, ads_storage, first_source, first_medium,
  COUNT(*) AS observations, COUNT(DISTINCT user_pseudo_id) AS identified_installations,
  COUNTIF(user_pseudo_id IS NULL) AS missing_installation_identity,
  COUNTIF(has_click_identifier) AS observations_with_click_identifier,
  COUNTIF(has_ads_session) AS observations_with_ads_session
FROM observations
WHERE (environment IS NULL OR environment='_prod')
  AND (build_type IS NULL OR build_type='release')
GROUP BY ALL
ORDER BY event_date, package_name, event_name, observations DESC;
-- Unknown metadata is retained so automatic startup events aren't hidden.
-- It is not proof of a release/PROD origin. Exclude known test traffic separately.
-- Counts aren't an ordered cohort and aren't Google Ads attributed conversions.
-- privacy_info does not expose AD_USER_DATA or AD_PERSONALIZATION.
