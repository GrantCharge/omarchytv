"""Property tests for invariants recovered from historical link fixes.

These are deterministic generator properties (not example-based): each property draws many inputs from a
fixed seed, so a failure prints the exact counterexample with ``seed``/``case``.
"""
import random
import threading
import time
import unittest

from omarchy_link import crypto, liftoff


class Spake2Properties(unittest.TestCase):
    """Pairing must agree for any code/identities and disagree for a different code or identity."""

    def test_pairing_agrees_and_binds_code_and_identities(self):
        rng = random.Random(0x5A9E2)
        for case in range(8):
            code = f"{rng.randrange(0, 10**6):06d}"
            pc_id, tv_id = f"pc{rng.randrange(1000)}", f"tv{rng.randrange(1000)}"
            pc = crypto.PcPairing(code, pc_id)
            tv = crypto.TvPairing(code, tv_id, pc_id, pc.message())
            keys = pc.finish(tv_id, tv.message())
            self.assertEqual(keys.token, tv.keys.token, (code, pc_id, tv_id))
            self.assertEqual(keys.confirm_pc, tv.keys.confirm_pc)
            self.assertEqual(keys.confirm_tv, tv.keys.confirm_tv)
            self.assertEqual(len(keys.token), 32)
            self.assertNotEqual(keys.confirm_pc, keys.confirm_tv)
            self.assertTrue(1 < int.from_bytes(pc.message(), "big") < crypto.P - 1)
            self.assertTrue(0 <= crypto.code_scalar(code) < crypto.Q)
            # A different code must not derive the same token.
            other = crypto.TvPairing(f"{(int(code) + 1) % 10**6:06d}", tv_id, pc_id, pc.message())
            self.assertNotEqual(keys.token, other.keys.token)

    def test_group_elements_and_codes_reject_bad_input(self):
        for bad in (b"", b"\x00" * 255, b"\x00" * 256, b"\xff" * 256, (crypto.P - 1).to_bytes(256, "big")):
            with self.assertRaises(ValueError):
                crypto.parse_element(bad)
        for bad in ("", "12345", "1234567", "12a456", "123 45"):
            with self.assertRaises(ValueError):
                crypto.code_scalar(bad)
        # whitespace is allowed only around / between the digits
        self.assertEqual(crypto.code_scalar(" 123 456 "), crypto.code_scalar("123456"))


class AuthProperties(unittest.TestCase):
    """OTV1 signing is deterministic, round-trips through parse_authorization, and is bound to every field."""

    def test_request_signature_covers_every_field(self):
        rng = random.Random(0xA071)
        token = crypto.sha256(b"secret")
        for case in range(30):
            method = rng.choice(["GET", "POST", "PUT", "DELETE", "PATCH"])
            target = "/v1/" + "".join(rng.choice("abc/._-?=&=%0123") for _ in range(rng.randrange(1, 30)))
            body = rng.randbytes(rng.randrange(0, 200))
            ts = rng.randrange(10**9, 10**10)
            nonce = crypto.b64u(rng.randbytes(16))
            auth, got_nonce = crypto.sign_request(token, "pc-1", method, target, body, ts, nonce)
            self.assertEqual(got_nonce, nonce)
            f = crypto.parse_authorization(auth)
            self.assertEqual((f["pc"], f["ts"], f["nonce"]), ("pc-1", str(ts), nonce))
            expected = crypto.b64u(crypto.hmac256(token, crypto.request_string(method, target, str(ts), nonce, body)))
            self.assertEqual(f["sig"], expected)
            for mut in (
                crypto.request_string(method.lower() if method != method.upper() else method + "X", target, str(ts), nonce, body),
                crypto.request_string(method, target + "x", str(ts), nonce, body),
                crypto.request_string(method, target, str(ts + 1), nonce, body),
                crypto.request_string(method, target, str(ts), nonce + "x", body),
                crypto.request_string(method, target, str(ts), nonce, body + b"x"),
            ):
                self.assertNotEqual(expected, crypto.b64u(crypto.hmac256(token, mut)))
            # response signature covers nonce, status and body and rejects any tamper
            sig = crypto.sign_response(token, nonce, 200, body)
            self.assertEqual(sig, crypto.b64u(crypto.hmac256(token, crypto.response_string(nonce, 200, body))))
            for n2, st2, b2 in ((nonce + "x", 200, body), (nonce, 201, body), (nonce, 200, body + b"x")):
                self.assertNotEqual(sig, crypto.sign_response(token, n2, st2, b2))
            payload = "msg-\u00e9-" + str(case)
            text = crypto.seal_message(crypto.sha256(token), payload.encode("utf-8"))
            self.assertEqual(crypto.open_message(crypto.sha256(token), text), payload.encode("utf-8"))
            with self.assertRaises(ValueError):
                crypto.open_message(crypto.sha256(b"other"), text)
            with self.assertRaises(ValueError):
                crypto.open_message(crypto.sha256(token), text + "x")

    def test_authorization_parser_rejects_incomplete_headers(self):
        for bad in ("", "Bearer x", "OTV1 pc=x", "OTV1 pc=x, ts=1, nonce=n", "OTV1 pc=x ts=1 nonce=n sig=s"):
            with self.assertRaises(ValueError, msg=bad):
                crypto.parse_authorization(bad)


@unittest.skipUnless(crypto.HAVE_AES, "python-cryptography is required for Link encryption")
class EncryptionProperties(unittest.TestCase):
    """AEAD sealing and A256GCM-STREAM chunks authenticate everything and round-trip arbitrary sizes."""

    def test_seal_round_trip_and_tamper_detection(self):
        rng = random.Random(0xEAC)
        token = crypto.sha256(b"token")
        for case in range(40):
            aad = "PUT /v1/" + str(case)
            plain = rng.randbytes(rng.randrange(0, 300))
            sealed = crypto.seal(token, aad, plain)
            self.assertEqual(crypto.unseal(token, aad, sealed), plain)
            self.assertGreaterEqual(len(sealed), len(plain) + 28)
            bad = bytearray(sealed)
            bad[rng.randrange(len(bad))] ^= 1 << rng.randrange(8)
            with self.assertRaises(Exception):
                crypto.unseal(token, aad, bytes(bad))
            with self.assertRaises(Exception):
                crypto.unseal(token, aad + "!", sealed)

    def test_stream_round_trip_every_boundary_and_tamper_detection(self):
        rng = random.Random(0x57EA4)
        token = crypto.sha256(b"stream token")
        sizes = [0, 1, crypto.STREAM_CHUNK - 1, crypto.STREAM_CHUNK, crypto.STREAM_CHUNK + 1,
                 2 * crypto.STREAM_CHUNK + 17]
        for i, size in enumerate(sizes + [rng.randrange(0, 3 * crypto.STREAM_CHUNK) for _ in range(3)]):
            nonce = f"n{i}"
            plain = rng.randbytes(size)
            chunks = list(crypto.seal_stream(token, nonce, plain, size))
            wire = b"".join(chunks)
            self.assertEqual(crypto.stream_wire_len(size), len(wire), (size, i))
            self.assertEqual(len(chunks), max(1, -(-size // crypto.STREAM_CHUNK)))
            if size:
                self.assertTrue(all(len(c) == crypto.STREAM_CHUNK + crypto.TAG for c in chunks[:-1]))
            # deterministic for (token, nonce)
            self.assertEqual(wire, b"".join(crypto.seal_stream(token, nonce, plain, size)))
            pos = 0

            def read(n):
                nonlocal pos
                part = wire[pos:pos + n]
                pos += len(part)
                return part

            out = bytearray()
            self.assertEqual(crypto.open_stream(token, nonce, read, len(wire), out.extend), size)
            self.assertEqual(bytes(out), plain)
            # every single-bit corruption at first/middle/last byte fails authentication or length checks
            for at in {0, len(wire) // 2, len(wire) - 1}:
                if at >= len(wire):
                    continue
                damaged = bytearray(wire)
                damaged[at] ^= 1
                pos = 0

                def read_bad(n, d=bytes(damaged)):
                    nonlocal pos
                    part = d[pos:pos + n]
                    pos += len(part)
                    return part

                with self.assertRaises(ValueError):
                    crypto.open_stream(token, nonce, read_bad, len(damaged), bytearray().extend)


class LiftoffProperties(unittest.TestCase):
    """The TV payload is a strict whitelist: no secrets/paths/control characters, bounded and time-limited."""

    def test_public_is_a_sanitized_bounded_view(self):
        rng = random.Random(0x11F7)
        now = 1_700_000_000.0
        allowed = {"id", "kind", "name", "stage", "state", "pct", "expectedS", "elapsedS", "tail", "code"}
        for case in range(50):
            st = rng.choice(["running", "ok", "failed", "bogus"])
            kind = rng.choice(["build", "update", "other"])
            dirty = "".join(rng.choice("aZ09 \x1b[]\n\t\x07é😀") for _ in range(rng.randrange(0, 100)))
            state = {"kind": kind, "state": st, "name": dirty, "stage": dirty, "updatedAt": now - rng.randrange(0, 200),
                     "endedAt": now - rng.randrange(0, 200), "startedAt": now - 1000,
                     "pid": 1 if st == "running" else None, "secret": "do-not-leak", "path": "/home/x/.ssh/key",
                     "tail": [dirty] * 20, "pct": rng.randrange(-50, 150), "expectedS": rng.randrange(-50, 100000),
                     "code": rng.randrange(0, 300)}
            out = liftoff.public(state, now)
            if st not in ("running", "ok", "failed") or kind not in ("build", "update"):
                self.assertIsNone(out, (st, kind))
                continue
            if out is None:
                continue
            self.assertTrue(set(out) <= allowed, set(out) - allowed)
            self.assertNotIn("secret", out)
            self.assertLessEqual(len(out.get("stage", "")), 40)
            self.assertTrue(isinstance(out.get("tail"), list) and len(out["tail"]) <= liftoff.TAIL_LINES)
            for line in out["tail"]:
                self.assertFalse(any(ord(ch) < 32 for ch in line), repr(line))
            if out.get("pct") is not None:
                self.assertTrue(0 <= out["pct"] <= 100)
            if out.get("expectedS") is not None:
                self.assertTrue(0 < out["expectedS"] < 86400)
            if st in ("ok", "failed") and now - float(state["endedAt"]) > liftoff.SHOW_DONE_S:
                self.assertIsNone(out)
            self.assertEqual(out.get("state"), st)

    def test_clean_always_one_printable_line_within_limit(self):
        rng = random.Random(0xC1EA)
        for case in range(100):
            raw = "".join(rng.choice("abc \x1b[31m\t\r\n\x00\x1b[0m😀") for _ in range(rng.randrange(0, 80)))
            limit = rng.randrange(1, 60)
            out = liftoff.clean(raw, limit)
            self.assertLessEqual(len(out), limit)
            self.assertNotIn("\n", out)
            self.assertNotIn("\x1b", out)
            self.assertTrue(all(ch.isprintable() for ch in out), repr(out))


if __name__ == "__main__":
    unittest.main()
