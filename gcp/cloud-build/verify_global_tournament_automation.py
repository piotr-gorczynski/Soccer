"""Read-only deployment assertions. No API enabling, IAM changes or invocations."""
import json
import re
import shutil
import subprocess
import sys


def verify(project, revision, read):
    if project not in {"soccer-dev-1744877837", "soccer-test-1753740291", "soccer-prod-1754048346"}:
        raise ValueError("Unexpected target project")
    if not re.fullmatch(r"[a-f0-9]{40}", revision):
        raise ValueError("Expected full source SHA")
    function = read(["functions", "describe", "createNextGlobalTournament", "--gen2", "--region=us-central1", f"--project={project}"])
    assert function["state"] == "ACTIVE", "Function is not ACTIVE"
    assert function["buildConfig"]["runtime"] == "nodejs22", "Wrong runtime"
    config = function["serviceConfig"]
    assert config["serviceAccountEmail"] == f"global-tournament-automation@{project}.iam.gserviceaccount.com", "Wrong runtime identity"
    assert config["environmentVariables"]["GLOBAL_TOURNAMENT_SOURCE_REVISION"] == revision, "Wrong deployed source revision"
    assert int(config["maxInstanceCount"]) == 1, "Wrong maximum instances"
    assert int(config["maxInstanceRequestConcurrency"]) == 1, "Wrong concurrency"
    job = read(["scheduler", "jobs", "describe", "firebase-schedule-createNextGlobalTournament-us-central1", "--location=us-central1", f"--project={project}"])
    assert job["state"] == "ENABLED" and job["schedule"] == "0 9 * * *", "Wrong daily job"
    assert job["timeZone"] == "Europe/Warsaw", "Wrong timezone"
    target = job["httpTarget"]
    assert target["uri"].rstrip("/") in {config["uri"].rstrip("/"), f"https://us-central1-{project}.cloudfunctions.net/createNextGlobalTournament"}, "Wrong invocation target"
    number = read(["projects", "describe", project])["projectNumber"]
    scheduler_account = f"{number}-compute@developer.gserviceaccount.com"
    assert target["oidcToken"]["serviceAccountEmail"] == scheduler_account, "Unexpected Scheduler OIDC identity"
    service = config["service"].rsplit("/", 1)[-1]
    service_config = read(["run", "services", "describe", service, "--region=us-central1", f"--project={project}"])
    assert service_config.get("metadata", {}).get("annotations", {}).get("run.googleapis.com/invoker-iam-disabled") != "true", "Cloud Run invocation authentication disabled"
    policy = read(["run", "services", "get-iam-policy", service, "--region=us-central1", f"--project={project}"])
    invokers = {member for binding in policy.get("bindings", []) if binding["role"] == "roles/run.invoker"
                for member in binding.get("members", [])}
    assert not {"allUsers", "allAuthenticatedUsers"} & invokers, "Public invocation is forbidden"
    assert f"serviceAccount:{scheduler_account}" in invokers, "Scheduler is not authorized to invoke"
    return {"status": "verified", "project": project, "revision": revision,
            "function": "createNextGlobalTournament", "schedule": job["schedule"],
            "timeZone": job["timeZone"], "publicInvocation": False}


def main():
    project, revision = sys.argv[1:]
    gcloud = shutil.which("gcloud")
    if not gcloud:
        raise RuntimeError("gcloud unavailable")

    def read(args):
        return json.loads(subprocess.check_output([gcloud, *args, "--format=json"], text=True))

    print(json.dumps(verify(project, revision, read)))


if __name__ == "__main__":
    main()
