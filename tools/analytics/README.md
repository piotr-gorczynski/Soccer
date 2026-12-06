# Read-only PROD analytics CLI

Campaign baselines and reporting rules for **Global and Bangladesh** are recorded
in [CAMPAIGN_MONITORING.md](CAMPAIGN_MONITORING.md). Global was reactivated on
4 December 2026; keep post-reactivation results separate from history and BD.

From the repository root in PowerShell:

```powershell
.\tools\analytics\analytics-cli.ps1 check
.\tools\analytics\analytics-cli.ps1 report --request-file .\tools\analytics\bangladesh-week.json --output .\mobile\build\ga4-report.json
```

`check` verifies GA4 runReport and BigQuery export table listing. `report` accepts a
GA4 Data API runReport JSON request for PROD property 503154947; the example filters
the Bangladesh stream, so it does not mix Global traffic into BD results.

Uses the existing Cloud SDK credential store, without changing the active account:

- GA4: existing `cloud-build-sa@org-service-account-001.iam.gserviceaccount.com`,
  scoped to `analytics.readonly` for these requests.
- BigQuery check: existing `piotr.gorczynski@gmail.com` Cloud credentials.
- API quota project: `soccer-prod-1754048346`.

On 23 November 2026, Analytics Data API was enabled in PROD. No GA4/IAM role was
added or changed: the existing Cloud Build account already had GA4 access.
Existing gcloud commands and BigQuery query scripts remain usable. The helper
does not create credentials, expose keys, or print access tokens. No app release
or Cloud Function deployment is required.

The helper relies on Cloud SDK's bundled Python and internal credential loader,
so SDK upgrades may require adapting the loader. Missing/expired credentials
fail explicitly; the tool does not initiate login or change permissions.

GA4 report processing and BigQuery export can have different freshness and user
identity handling. GA4 user/event counts are not Ads-attributed conversions.
