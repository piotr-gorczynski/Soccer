import copy
import unittest
from verify_global_tournament_automation import verify

PROJECT = "soccer-dev-1744877837"
SHA = "a" * 40


class VerificationTests(unittest.TestCase):
    def fixtures(self):
        return {
            "functions": {"state": "ACTIVE", "buildConfig": {"runtime": "nodejs22"}, "serviceConfig": {
                "serviceAccountEmail": f"global-tournament-automation@{PROJECT}.iam.gserviceaccount.com",
                "environmentVariables": {"GLOBAL_TOURNAMENT_SOURCE_REVISION": SHA},
                "maxInstanceCount": 1, "maxInstanceRequestConcurrency": 1,
                "uri": "https://test.a.run.app", "service": "projects/test/locations/us-central1/services/test"}},
            "scheduler": {"state": "ENABLED", "schedule": "0 9 * * *", "timeZone": "Europe/Warsaw",
                "httpTarget": {"uri": "https://test.a.run.app/", "oidcToken": {"serviceAccountEmail": "global-tournament-automation@soccer-dev-1744877837.iam.gserviceaccount.com"}}},
            "projects": {"projectNumber": "123"},
            "describe": {"metadata": {"annotations": {}}},
            "policy": {"bindings": [{"role": "roles/run.invoker", "members": ["serviceAccount:global-tournament-automation@soccer-dev-1744877837.iam.gserviceaccount.com"]}]}}

    def reader(self, data):
        def read(args):
            return data[("policy" if args[2] == "get-iam-policy" else "describe") if args[0] == "run" else args[0]]
        return read

    def test_valid_source_environment_schedule_and_private_invocation(self):
        self.assertEqual(verify(PROJECT, SHA, self.reader(self.fixtures()))["status"], "verified")

    def test_wrong_revision_public_access_and_disabled_auth_are_rejected(self):
        for change in ("revision", "public", "disabled_auth", "oidc", "timezone"):
            data = copy.deepcopy(self.fixtures())
            if change == "revision": data["functions"]["serviceConfig"]["environmentVariables"]["GLOBAL_TOURNAMENT_SOURCE_REVISION"] = "b" * 40
            if change == "public": data["policy"]["bindings"][0]["members"].append("allUsers")
            if change == "disabled_auth": data["describe"]["metadata"]["annotations"]["run.googleapis.com/invoker-iam-disabled"] = "true"
            if change == "oidc": data["scheduler"]["httpTarget"]["oidcToken"]["serviceAccountEmail"] = "other@example.com"
            if change == "timezone": data["scheduler"]["timeZone"] = "UTC"
            with self.subTest(change=change), self.assertRaises(AssertionError):
                verify(PROJECT, SHA, self.reader(data))

    def test_unknown_project_fails_before_network_read(self):
        with self.assertRaises(ValueError):
            verify("wrong-project", SHA, lambda args: self.fail("must not read"))


if __name__ == "__main__":
    unittest.main()

