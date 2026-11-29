"""Read-only PROD GA4/BQ reporting using existing Cloud SDK credentials.

Run via analytics-cli.ps1 (uses Cloud SDK's bundled Python and dependencies).
No credential material or access tokens are printed or written by this script.
"""
import argparse
import json
import os
from pathlib import Path
import sys

sdk = Path(os.environ['SOCCER_ANALYTICS_CLOUD_SDK'])
sys.path[:0] = [str(sdk / 'lib'), str(sdk / 'lib' / 'third_party')]
from googlecloudsdk.core.credentials import store
from google.auth.transport.requests import AuthorizedSession, Request

PROJECT = 'soccer-prod-1754048346'
PROPERTY = '503154947'


def session(account, scope):
    credentials = store.Load(account=account, scopes=[scope], allow_account_impersonation=False)
    if hasattr(credentials, 'with_scopes'):
        credentials = credentials.with_scopes([scope])
    credentials.refresh(Request())
    client = AuthorizedSession(credentials)
    client.headers['x-goog-user-project'] = PROJECT
    return client


def response_json(response):
    if not response.ok:
        # Google API errors describe access/request failures; never print headers/tokens.
        error = response.json().get('error', {})
        raise RuntimeError(f"HTTP {response.status_code}: {error.get('message', 'Request failed')}")
    return response.json()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('command', choices=['check', 'report'])
    parser.add_argument('--request-file', type=Path, help='GA4 runReport request JSON')
    parser.add_argument('--output', type=Path, help='Save report JSON instead of printing it')
    args = parser.parse_args()
    if args.command == 'report' and args.request_file is None:
        parser.error('report requires --request-file')

    ga = session('cloud-build-sa@org-service-account-001.iam.gserviceaccount.com',
                 'https://www.googleapis.com/auth/analytics.readonly')
    body = (json.loads(args.request_file.read_text(encoding='utf-8-sig'))
            if args.request_file else {
                'dateRanges': [{'startDate': 'yesterday', 'endDate': 'yesterday'}],
                'metrics': [{'name': 'eventCount'}]})
    report = response_json(ga.post(
        f'https://analyticsdata.googleapis.com/v1beta/properties/{PROPERTY}:runReport',
        json=body, timeout=90))
    if args.command == 'check':
        bq = session('piotr.gorczynski@gmail.com', 'https://www.googleapis.com/auth/cloud-platform')
        tables = response_json(bq.get(
            f'https://bigquery.googleapis.com/bigquery/v2/projects/{PROJECT}/datasets/analytics_{PROPERTY}/tables',
            params={'maxResults': 1000}, timeout=60))
        output = {'ga4': 'OK', 'property': PROPERTY,
                  'yesterdayEventCount': report.get('rows', []),
                  'bigquery': 'OK', 'project': PROJECT,
                  'latestTables': sorted(t['tableReference']['tableId'] for t in tables.get('tables', []))[-5:]}
    else:
        output = report
    result = json.dumps(output, ensure_ascii=False, indent=2)
    if args.output:
        args.output.write_text(result + '\n', encoding='utf-8')
        print(f'Saved: {args.output}')
    else:
        print(result)


if __name__ == '__main__':
    try:
        main()
    except Exception as error:
        print(f'Analytics request failed: {error}', file=sys.stderr)
        sys.exit(1)
