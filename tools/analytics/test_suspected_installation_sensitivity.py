import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location("sensitivity", Path(__file__).with_name("suspected-installation-sensitivity.py"))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


def event(day, name, installation, params=None):
    return {"date": day, "event": name, "installation": installation,
            "version": "test", "params": [{"key": k, "value": v} for k, v in (params or {}).items()]}


class SensitivityTests(unittest.TestCase):
    def test_only_explicit_installation_is_excluded_and_missing_ids_remain(self):
        rows = [event("20261201", "sign_up_error", "suspect"),
                event("20261201", "sign_up_error", "other-emulator"),
                event("20261201", "sign_up_error", None)]
        result = module.summarize(rows, {"suspect"}, "20261201", "20261202")
        self.assertEqual(result["event_counts"]["sign_up_error"], 2)
        self.assertEqual(result["events_without_installation_id"], 1)

    def test_no_first_open_cohort_is_invented(self):
        rows = [event("20261201", "screen_view", "suspect")]
        self.assertEqual(module.summarize(rows, set(), "20261201", "20261202")["retention"], [])

    def test_background_remove_is_not_a_retention_return(self):
        rows = [event("20261201", "first_open", "one"),
                event("20261202", "app_remove", "one")]
        result = module.summarize(rows, set(), "20261201", "20261202")
        self.assertEqual(result["retention"][0]["d1_returned"], 0)
        self.assertFalse(result["retention"][0]["d7_mature"])

    def test_join_success_is_not_inferred_from_start(self):
        rows = [event("20261201", "tournament_join_start", "one"),
                event("20261201", "tournament_join_success", "two")]
        result = module.summarize(rows, set(), "20261201", "20261202")
        self.assertEqual(result["join_success_among_start_installations"], 0)


if __name__ == "__main__":
    unittest.main()
