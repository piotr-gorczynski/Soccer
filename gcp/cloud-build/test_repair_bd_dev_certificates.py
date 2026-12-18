import unittest
import urllib.error
import repair_bd_dev_certificates as repair


class RepairTests(unittest.TestCase):
    def client(self, wrong_app=False):
        self.calls = []
        self.certs = set()

        def request(method, path, payload=None):
            self.calls.append((method, path))
            self.assertTrue(path.startswith(f"projects/{repair.PROJECT}/androidApps/{repair.APP_ID}"))
            if not path.endswith("/sha"):
                return {"packageName": "wrong" if wrong_app else repair.PACKAGE,
                        "appId": repair.APP_ID}
            if method == "POST":
                self.certs.add((payload["certType"], payload["shaHash"]))
                return {}
            return {"certificates": [{"certType": k, "shaHash": h} for k, h in self.certs]}
        return request

    def test_default_is_read_only(self):
        result = repair.reconcile(self.client())
        self.assertFalse(result["writes"])
        self.assertEqual(len(result["missingBefore"]), 4)
        self.assertTrue(all(method == "GET" for method, _ in self.calls))

    def test_apply_is_dev_only_and_idempotent(self):
        client = self.client()
        repair.reconcile(client, apply=True)
        self.assertEqual(self.certs, repair.CERTIFICATES)
        self.assertEqual(repair.reconcile(client, apply=True)["missingBefore"], [])
        self.assertEqual(sum(m == "POST" for m, _ in self.calls), 4)

    def test_wrong_app_refuses_writes(self):
        with self.assertRaises(ValueError):
            repair.reconcile(self.client(wrong_app=True), apply=True)
        self.assertTrue(all(method == "GET" for method, _ in self.calls))

    def test_partial_post_error_requires_independent_readback(self):
        client = self.client()
        def partial(method, path, payload=None):
            result = client(method, path, payload)
            if method == "POST":
                raise urllib.error.HTTPError("https://firebase.googleapis.com", 404, "error", None, None)
            return result
        result = repair.reconcile(partial, apply=True)
        self.assertEqual(len(result["warnings"]), 4)
        self.assertEqual(self.certs, repair.CERTIFICATES)

    def test_post_error_without_persistence_fails(self):
        client = self.client()
        def failure(method, path, payload=None):
            if method == "POST":
                raise urllib.error.HTTPError("https://firebase.googleapis.com", 404, "error", None, None)
            return client(method, path, payload)
        with self.assertRaises(urllib.error.HTTPError):
            repair.reconcile(failure, apply=True)


if __name__ == "__main__":
    unittest.main()
