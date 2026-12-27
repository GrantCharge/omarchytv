"""The bridge's /v1/status stays responsive while omarchy-link's AI collector runs.

collect() may call `claude -p /usage` (seconds) or network providers.  The status route owns a
stale-while-revalidate cache: the first call never blocks, one background refresh runs at a time,
and results are reused for AI_METER_TTL_S.
"""
import os
import sys
import threading
import time
import unittest
from unittest import mock

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "lib"))
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", "omarchy-link", "lib"))
from omarchy_link import ai as ai_mod  # noqa: E402
from omarchy_tv import webos  # noqa: E402


class AiMeterCacheTest(unittest.TestCase):
    def setUp(self):
        self.saved = (webos._ai_meter_rows, webos._ai_meter_at, webos._ai_meter_refreshing, webos.AI_METER_TTL_S)
        webos._ai_meter_rows, webos._ai_meter_at, webos._ai_meter_refreshing = [], 0.0, False

    def tearDown(self):
        webos._ai_meter_rows, webos._ai_meter_at, webos._ai_meter_refreshing, webos.AI_METER_TTL_S = self.saved

    def test_first_call_returns_immediately_and_caches_the_background_result(self):
        gate = threading.Event()
        calls = []

        def slow_collect():
            calls.append("call")
            gate.wait(5)
            return {"ai": [{"name": "Claude session", "used": 5.0, "limit": 100.0, "unit": "%"}]}

        with mock.patch.object(ai_mod, "collect", slow_collect):
            t0 = time.monotonic()
            self.assertEqual(webos.ai_meter(), [])
            self.assertLess(time.monotonic() - t0, 0.2, "the first call must not wait for collect()")
            self.assertEqual(webos.ai_meter(), [], "a second call while refreshing must also not block")
            self.assertEqual(calls, ["call"], "concurrent calls trigger only one collector")
            gate.set()
            rows = []
            for _ in range(200):
                rows = webos.ai_meter()
                if rows:
                    break
                time.sleep(0.01)
            self.assertEqual(rows[0]["name"], "Claude session")
            self.assertEqual(calls, ["call"], "within the TTL no second collect() runs")
            self.assertEqual(webos.ai_meter()[0]["used"], 5.0)

    def test_ttl_refreshes_without_blocking(self):
        values = iter([[{"name": "first"}], [{"name": "second"}]])

        def collect():
            return {"ai": next(values)}

        with mock.patch.object(ai_mod, "collect", collect):
            webos.ai_meter()
            for _ in range(200):
                if webos.ai_meter():
                    break
                time.sleep(0.01)
            self.assertEqual(webos.ai_meter(), [{"name": "first"}])
            old_at = webos._ai_meter_at
            webos.AI_METER_TTL_S = 0.0
            webos.ai_meter()
            webos.AI_METER_TTL_S = 30.0
            for _ in range(200):
                with webos._ai_meter_lock:
                    if not webos._ai_meter_refreshing and webos._ai_meter_at != old_at:
                        break
                time.sleep(0.01)
            self.assertEqual(webos.ai_meter(), [{"name": "second"}])

    def test_collector_failure_is_an_empty_list_not_a_crash(self):
        def boom():
            raise RuntimeError("provider exploded")

        with mock.patch.object(ai_mod, "collect", boom):
            self.assertEqual(webos.ai_meter(), [])
            for _ in range(200):
                with webos._ai_meter_lock:
                    if not webos._ai_meter_refreshing and webos._ai_meter_at:
                        break
                time.sleep(0.01)
            self.assertEqual(webos.ai_meter(), [])


if __name__ == "__main__":
    unittest.main()
