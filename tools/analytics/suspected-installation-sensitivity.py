"""Read-only BQ sensitivity analysis for an explicitly supplied installation set.

No model/installer-based exclusions. Input: JSON array of SHA-256(user_pseudo_id)
hex digests. Keep that pseudonymous input outside Git. Only aggregates are saved.
Uses existing analytics-cli credentials; no account or credential changes.
"""

import argparse
from collections import Counter, defaultdict
from datetime import datetime, timedelta
import importlib.util
import json
from pathlib import Path
import re


def summarize(rows, excluded, start, end):
    selected = [r for r in rows if start <= r["date"] <= end
                and r.get("installation") not in excluded]
    counters = defaultdict(lambda: {"events": 0, "installations": set()})
    by_installation = defaultdict(list)
    event_counts = Counter()
    stage_installations = defaultdict(set)
    for r in selected:
        installation = r.get("installation")
        if installation:
            by_installation[installation].append(r)
        event_counts[r["event"]] += 1
        p = {x["key"]: x.get("value") for x in r.get("params", [])}
        dimensions = {k: p.get(k) for k in
                      ("method", "code", "reason", "action", "stage", "step",
                       "outcome", "checked_count", "tournament_id") if p.get(k) is not None}
        if r["event"] in {
            "onboarding_step", "login_attempt", "login_success", "sign_up_error",
            "auth_cancelled", "anonymous_login_warning", "signup_decline_reason",
            "tournament_join_start", "tournament_join_success", "tournament_regulation_step",
        }:
            key = (r["version"], r["event"], json.dumps(dimensions, sort_keys=True))
            counters[key]["events"] += 1
            if installation:
                counters[key]["installations"].add(installation)
        if installation:
            stage_installations[r["event"]].add(installation)
    stages = {k: len(v) for k, v in stage_installations.items() if k in {
        "onboarding_step", "login_attempt", "login_success", "sign_up_error",
        "auth_cancelled", "anonymous_login_warning", "signup_decline_reason",
        "tournament_join_start", "tournament_join_success", "tournament_regulation_step",
    }}
    joiners = stage_installations["tournament_join_start"]
    joined_after_start = len(joiners & stage_installations["tournament_join_success"])
    activity_names = {"session_start", "user_engagement", "screen_view"}
    activity_installations = {r["installation"] for r in selected
                              if r.get("installation") and r["event"] in activity_names}
    # Cohorts require an identifiable automatic first_open; a first observed event
    # is deliberately NOT substituted for first_open on older denied-consent builds.
    cohorts = defaultdict(set)
    active = defaultdict(set)
    for r in rows:
        i = r.get("installation")
        if i and i not in excluded:
            if r["event"] in activity_names:
                active[r["date"]].add(i)
            if r["event"] == "first_open" and start <= r["date"] <= end:
                cohorts[r["date"]].add(i)
    retention = []
    for day, installs in sorted(cohorts.items()):
        result = {"cohort": day, "identifiable_first_open": len(installs)}
        for n in (1, 7):
            target = (datetime.strptime(day, "%Y%m%d") + timedelta(days=n)).strftime("%Y%m%d")
            result[f"d{n}_mature"] = target <= end
            result[f"d{n}_returned"] = len(installs & active[target]) if target <= end else None
        retention.append(result)
    return {
        "events": len(selected), "identifiable_installations": len(by_installation),
        "activity_installations": len(activity_installations),
        "observed_on_multiple_days": sum(len({r["date"] for r in rs}) > 1
                                         for rs in by_installation.values()),
        "events_without_installation_id": sum(not r.get("installation") for r in selected),
        "event_counts": dict(sorted(event_counts.items())),
        "stage_installations": stages,
        "join_start_installations": len(joiners), "join_success_among_start_installations": joined_after_start,
        "join_success_among_start_pct": round(100 * joined_after_start / len(joiners), 2) if joiners else None,
        "breakdown": [{"version": v, "event": e, "dimensions": json.loads(d),
                       "events": c["events"], "installations": len(c["installations"])}
                      for (v, e, d), c in sorted(counters.items())],
        "retention": retention,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--suspects-file", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    hashes = json.loads(args.suspects_file.read_text(encoding="utf-8-sig"))
    if not isinstance(hashes, list) or not hashes or not all(
            isinstance(h, str) and re.fullmatch(r"[a-fA-F0-9]{64}", h) for h in hashes):
        raise ValueError("Expected an explicit nonempty array of SHA-256 hex digests")
    hashes = sorted({h.lower() for h in hashes})
    spec = importlib.util.spec_from_file_location("analytics_cli", Path(__file__).with_name("analytics-cli.py"))
    api = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(api)
    session = api.session("piotr.gorczynski@gmail.com", "https://www.googleapis.com/auth/cloud-platform")
    base = f"https://bigquery.googleapis.com/bigquery/v2/projects/{api.PROJECT}"
    sql = """SELECT TO_JSON_STRING(STRUCT(event_date AS date,event_name AS event,
      app_info.id AS package,app_info.version AS version,
      TO_HEX(SHA256(user_pseudo_id)) AS installation,
      ARRAY(SELECT AS STRUCT key,COALESCE(value.string_value,CAST(value.int_value AS STRING)) AS value
      FROM UNNEST(event_params) WHERE key IN
      ('method','code','reason','action','stage','step','outcome','checked_count','tournament_id')) AS params)) AS payload
      FROM `soccer-prod-1754048346.analytics_503154947.events_*`
      WHERE _TABLE_SUFFIX BETWEEN '20261115' AND '20261214'
      AND app_info.id IN ('piotr_gorczynski.soccer2','piotr_gorczynski.soccer2.bd')"""
    d = api.response_json(session.post(base + "/queries", json={
        "query": sql, "useLegacySql": False, "maximumBytesBilled": "2000000000",
        "timeoutMs": 20000, "maxResults": 10000}, timeout=90))
    job = d["jobReference"]
    params = {"location": job.get("location", "US"), "maxResults": 10000}
    url = base + "/queries/" + job["jobId"]
    while not d.get("jobComplete"):
        d = api.response_json(session.get(url, params=params, timeout=90))
    rows = []
    while True:
        rows.extend(json.loads(r["f"][0]["v"]) for r in d.get("rows", []))
        if not d.get("pageToken"):
            break
        d = api.response_json(session.get(url, params={**params, "pageToken": d["pageToken"]}, timeout=90))
    for row in rows:
        if row.get("installation"):
            row["installation"] = row["installation"].lower()
    observed = {r["installation"] for r in rows if r["package"].endswith(".bd")}
    if not set(hashes).issubset(observed):
        raise RuntimeError("Not every supplied installation was found in the BD export; refusing a misleading comparison")
    output = {"suspected_installations": len(hashes), "exclusion_policy": "Explicit supplied set only; sensitivity, not confirmed bots",
              "scope": "Raw export; other owner/reviewer exclusions are not applied here",
              "windows": []}
    for start, end in (("20261115", "20261214"), ("20261123", "20261129"), ("20261208", "20261214")):
        for package in ("piotr_gorczynski.soccer2.bd", "piotr_gorczynski.soccer2"):
            market = [r for r in rows if r["package"] == package]
            # The supplied cases concern BD only; leave Global untouched.
            excluded = set(hashes) if package.endswith(".bd") else set()
            output["windows"].append({"start": start, "end": end, "package": package,
                                      "with_suspects": summarize(market, set(), start, end),
                                      "without_suspects": summarize(market, excluded, start, end)})
    args.output.write_text(json.dumps(output, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Saved aggregate sensitivity report: {args.output}; {len(rows)} source events processed")


if __name__ == "__main__":
    main()
