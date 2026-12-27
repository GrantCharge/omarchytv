"""Property tests for the PC bridge's pure models (home grid, origin gate, bind addresses, text sanitizing).

Derived from historical fixes: widget placement/rollback, security audit origin allowlist and fail-closed binds,
and text-only widget content.
"""
import copy
import json
import os
import random
import sys
import unicodedata
import unittest
from unittest import mock

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "lib"))
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", "omarchy-link", "lib"))
from omarchy_tv import agent_inbox, home_grid as hg, webos  # noqa: E402

VALID_DATA = {
    "lines": {"lines": [{"label": "Disk", "value": "71%", "tone": "up"}]},
    "stat": {"value": "21", "unit": "°C", "trend": "up"},
    "text": {"text": "hello\nworld"},
    "image": {"url": "https://example.com/a.png", "fit": "contain"},
    "chart": {"points": [1, 2.5, -3], "kind": "bars"},
    "page": {"url": "http://192.168.1.10:8123/x"},
    "shortcuts": {"items": [{"id": "nas", "action": {"type": "app", "package": "com.example.app"}}]},
    "homeassistant.scenes": {"items": "all"},
    "homeassistant.entities": {"items": ["light.kitchen"]},
    "radio": {},
    "qr": {"preset": "skill"},
}


def snapshot(all_):
    return json.dumps(all_, sort_keys=True)


def check_layout(tc, all_):
    ids = set()
    for page in range(1, hg.MAX_PAGE + 1):
        on = [o for o in all_ if o.get("page", 1) == page]
        tc.assertLessEqual(len(on), hg.MAX_PER_PAGE, page)
        for i, o in enumerate(on):
            tc.assertNotIn(o["id"], ids, "duplicate id " + o["id"])
            ids.add(o["id"])
            tc.assertTrue(0 <= o["x"] and 0 <= o["y"], o)
            tc.assertTrue(o["w"] >= 1 and o["h"] >= 1, o)
            tc.assertLessEqual(o["x"] + o["w"], hg.COLS, o)
            tc.assertLessEqual(o["y"] + o["h"], hg.ROWS, o)
            for q in on[i + 1:]:
                tc.assertFalse(hg.overlap(o["x"], o["y"], o["w"], o["h"], q["x"], q["y"], q["w"], q["h"]),
                               "overlap %s %s" % (o["id"], q["id"]))
    listed = hg.listing(all_, 0)
    tc.assertEqual(listed, sorted(all_, key=lambda o: (o.get("page", 1), o.get("y", 0), o.get("x", 0))))


class HomeGridProperties(unittest.TestCase):
    def test_random_mutations_preserve_layout_and_atomic_errors(self):
        rng = random.Random(0x157)
        all_ = []
        for step in range(180):
            before = snapshot(all_)
            op = rng.choices(["create", "move", "update", "delete"], [45, 25, 25, 5])[0]
            try:
                if op == "create":
                    t = rng.choice(list(VALID_DATA))
                    body = {"id": f"w{step}", "type": t, "page": rng.randint(1, 3), "data": copy.deepcopy(VALID_DATA[t])}
                    if rng.random() < 0.35:
                        body["w"] = rng.randint(1, 4)
                        body["h"] = rng.randint(1, 3)
                    if rng.random() < 0.5:
                        body["x"] = rng.randint(0, 11)
                        body["y"] = rng.randint(0, 5)
                    if rng.random() < 0.4:
                        body["push"] = True
                    hg.create(all_, body, "pc", step)
                elif op == "move" and all_:
                    wid = rng.choice(all_)["id"]
                    body = {"page": rng.randint(1, 3), "x": rng.randint(0, 11), "y": rng.randint(0, 5),
                            "w": rng.randint(1, 4), "h": rng.randint(1, 3)}
                    if rng.random() < 0.5:
                        body["push"] = True
                    hg.move(all_, wid, body, step)
                elif op == "update" and all_:
                    wd = rng.choice(all_)
                    body = {"title": "t" + str(step)}
                    if rng.random() < 0.6:
                        body["data"] = copy.deepcopy(VALID_DATA[wd["type"]])
                    else:
                        body["data"] = {"bogus": True}   # almost always invalid: must not apply the title either
                    hg.update(all_, wd["id"], body, step)
                elif op == "delete" and all_:
                    victim = rng.choice(all_)["id"]
                    all_[:] = [o for o in all_ if o["id"] != victim]
            except hg.Bad:
                self.assertEqual(snapshot(all_), before, f"failed {op} at step {step} mutated the array")
            check_layout(self, all_)

    def test_failed_push_rolls_back_every_widget(self):
        with mock.patch.object(hg, "MAX_PAGE", 3):
            all_ = [{"id": f"full{i}", "type": "radio", "page": i, "x": 0, "y": 0, "w": 12, "h": 6,
                     "title": "", "icon": "", "data": {}, "updatedAt": 1, "owner": "pc"} for i in range(1, 4)]
            before = snapshot(all_)
            with self.assertRaises(hg.Bad) as e:
                hg.create(all_, {"id": "new", "type": "text", "page": 1, "x": 0, "y": 0, "w": 12, "h": 6,
                                 "push": True, "data": {"text": "x"}}, "pc", 2)
            self.assertEqual(e.exception.status, 409)
            self.assertEqual(snapshot(all_), before)
            check_layout(self, all_)


class ContentSafetyProperties(unittest.TestCase):
    def test_printable_is_bounded_and_never_contains_controls(self):
        rng = random.Random(0x5AFE)
        for case in range(100):
            raw = "".join(rng.choice("a Z9\r\n\t\x00\x07\x1b\u200b\u200d\u202e😀é") for _ in range(rng.randrange(0, 80)))
            n = rng.randrange(0, 30)
            out = hg.printable(raw, n)
            self.assertLessEqual(len(out), n)
            self.assertEqual(out, out.strip())
            for ch in out:
                cat = unicodedata.category(ch)
                self.assertNotEqual(cat, "Cc", repr(out))
                if cat == "Cf":
                    self.assertEqual(ch, "\u200d", repr(out))

    def test_clean_data_never_returns_control_characters_or_long_strings(self):
        rng = random.Random(0xC1E4)
        for t, base in VALID_DATA.items():
            for _ in range(15):
                d = copy.deepcopy(base)
                def dirty(o):
                    if isinstance(o, dict):
                        return {k: dirty(v) for k, v in o.items()}
                    if isinstance(o, list):
                        return [dirty(v) for v in o]
                    if isinstance(o, str):
                        return "".join(rng.choice("abc \x00\n\x1b😀") for _ in range(rng.randrange(0, 30)))
                    return o
                try:
                    out = hg.clean_data(t, dirty(d))
                except hg.Bad:
                    continue   # dirtying a URL/entity makes that widget data invalid; rejecting is fine
                # Text fields are bounded and control-free (newlines are allowed in multiline text).
                def check(o):
                    if isinstance(o, dict):
                        for v in o.values():
                            check(v)
                    elif isinstance(o, list):
                        for v in o:
                            check(v)
                    elif isinstance(o, str):
                        self.assertLessEqual(len(o), 1024, repr(o))
                        for ch in o:
                            cat = unicodedata.category(ch)
                            if t == "text" and ch == "\n":
                                continue
                            self.assertNotEqual(cat, "Cc", repr(o))
                check(out)
                if t == "text":
                    self.assertLessEqual(len(out["text"]), 1024)
                    self.assertLessEqual(out["text"].count("\n") + 1, 30)

    def test_urls_allow_only_https_or_private_lan_http(self):
        rng = random.Random(0x0A11)
        for _ in range(80):
            pub = ".".join(str(rng.randrange(1, 255)) for _ in range(4))
            if pub.split(".")[0] in ("10", "192", "172", "100", "127") or pub.startswith(("10.", "127.")):
                continue
            for url, ok in ((f"http://{pub}/x", False), (f"https://{pub}/x", True),
                            (f"http://192.168.{rng.randrange(256)}.{rng.randrange(1, 255)}:8123/x", True),
                            (f"javascript:alert(1)", False), (f"data:text/html,x", False), (f"file:///etc/passwd", False),
                            ("https://example.com/a b", False), ("https://example.com/a\nb", False),
                            ("https://example.com/a\tb", False), ("https://example.com/a", True)):
                self.assertEqual(hg.web_url(url), ok, url)
        self.assertTrue(hg.lan_url("http://10.0.0.1/x"))
        self.assertTrue(hg.lan_url("http://100.100.1.1:8765/x"))
        self.assertFalse(hg.lan_url("http://8.8.8.8/x"))
        self.assertFalse(hg.lan_url("http://localhost:8123"))
        self.assertFalse(hg.lan_url("javascript:alert(1)"))


class OriginAndBindProperties(unittest.TestCase):
    def test_origin_gate_refuses_public_and_malformed_origins_and_never_wildcards(self):
        rng = random.Random(0x0A16)
        with mock.patch.object(agent_inbox, "tailnet_on", return_value=False):
            for o in ("null", "file://", "file:///x.html", "app://x.y", "http://localhost:1", "http://127.0.0.1:2",
                      "http://192.168.1.20:8765", "http://10.0.0.7", "http://172.16.0.1", "http://[fd00::5]:8765"):
                self.assertTrue(webos.origin_ok(o), o)
            for o in ("https://evil.example", "http://8.8.8.8", "http://100.100.1.1:9", "http://192.168.1.20.evil.example",
                      "javascript:alert(1)", "", "http://192.168.1.20/path", "ftp://192.168.1.20", "*",
                      "http://192.168.1.20@evil.example", "http://evil.example#x"):
                self.assertFalse(webos.origin_ok(o), o)
            for _ in range(100):
                pub = f"{rng.randrange(1, 224)}.{rng.randrange(256)}.{rng.randrange(256)}.{rng.randrange(1, 255)}"
                o = f"http://{pub}:{rng.randrange(65536)}"
                self.assertFalse(webos.origin_ok(o), o)
        with mock.patch.object(agent_inbox, "tailnet_on", return_value=True):
            self.assertTrue(webos.origin_ok("http://100.100.1.1:8765"))
            self.assertFalse(webos.origin_ok("http://100.64.0.1.evil.example"))

    def test_default_binds_never_wildcard_dedup_and_keep_localhost_first(self):
        for on in (False, True):
            for lan in ("", "192.168.1.5", "10.0.0.9", "127.0.0.1"):
                for tail in ("", "100.101.102.103", "192.168.1.5"):
                    for tn in (False, True):
                        out = webos.default_binds(tailnet_on=tn, lan=lan, tailnet=tail)
                        expected = ["127.0.0.1"]
                        if lan:
                            expected.append(lan)
                        if tn and tail:
                            expected.append(tail)
                        expected = list(dict.fromkeys(expected))
                        self.assertEqual(out, expected)
                        self.assertNotIn("0.0.0.0", out)
                        self.assertNotIn("::", out)


if __name__ == "__main__":
    unittest.main()
