package com.omarchytv.home.link;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** Property tests for widget placement/atomicity, replay cache, auth crypto and QR encoding invariants. */
public class InvariantPropertiesTest {

    private static String state(JSONArray all) throws Exception {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.getJSONObject(i);
            b.append(o.optString("id")).append('|').append(o.optInt("page", 1)).append('|').append(o.optInt("x"))
             .append('|').append(o.optInt("y")).append('|').append(o.optInt("w", 1)).append('|').append(o.optInt("h", 1))
             .append('|').append(o.optString("title")).append('|').append(o.optString("type")).append('|')
             .append(o.opt("data")).append('\n');
        }
        return b.toString();
    }

    private static final String[] TYPES = {"lines", "stat", "text", "image", "chart", "page", "shortcuts",
            "homeassistant.scenes", "homeassistant.entities", "radio", "qr"};

    private static JSONObject validData(String type) throws Exception {
        switch (type) {
            case "image": return new JSONObject().put("url", "https://example.com/a.png");
            case "chart": return new JSONObject().put("points", new JSONArray().put(1).put(2.5));
            case "page": return new JSONObject().put("url", "http://192.168.1.10:8123/x");
            case "shortcuts": return new JSONObject().put("items", new JSONArray().put(new JSONObject()
                    .put("id", "nas").put("action", new JSONObject().put("type", "app").put("package", "com.example.app"))));
            case "homeassistant.scenes": return new JSONObject().put("items", "all");
            case "homeassistant.entities": return new JSONObject().put("items", new JSONArray().put("light.kitchen"));
            case "qr": return new JSONObject().put("preset", "skill");
            case "lines": return new JSONObject().put("lines", new JSONArray().put(new JSONObject().put("label", "Disk").put("value", "71%")));
            case "stat": return new JSONObject().put("value", "21").put("unit", "C");
            case "text": return new JSONObject().put("text", "hello\nworld");
            default: return new JSONObject();
        }
    }

    private static void checkLayout(JSONArray all) throws Exception {
        java.util.HashSet<String> ids = new java.util.HashSet<>();
        for (int i = 0; i < all.length(); i++) {
            JSONObject o = all.getJSONObject(i);
            String id = o.getString("id");
            assertTrue("duplicate id " + id, ids.add(id));
            int page = o.optInt("page", 1);
            assertTrue("page " + page, page >= 1 && page <= HomeWidgets.MAX_PAGE);
            int x = o.optInt("x"), y = o.optInt("y"), w = o.optInt("w", 1), h = o.optInt("h", 1);
            assertTrue(x >= 0 && y >= 0 && w >= 1 && h >= 1);
            assertTrue("x+w " + (x + w), x + w <= HomeWidgets.COLS);
            assertTrue("y+h " + (y + h), y + h <= HomeWidgets.ROWS);
            for (int k = i + 1; k < all.length(); k++) {
                JSONObject q = all.getJSONObject(k);
                if (q.optInt("page", 1) != page) continue;
                assertFalse("overlap " + id + " " + q.optString("id"),
                        HomeWidgets.overlap(x, y, w, h, q.optInt("x"), q.optInt("y"), q.optInt("w", 1), q.optInt("h", 1)));
            }
        }
    }

    @Test
    public void randomWidgetMutationsKeepLayoutAndFailedUpdatesAreAtomic() throws Exception {
        Random rng = new Random(0x157);
        JSONArray all = new JSONArray();
        for (int step = 0; step < 220; step++) {
            String before = state(all);
            int op = rng.nextInt(100);
            boolean failed = false;
            try {
                if (op < 48 || all.length() == 0) {
                    String type = TYPES[rng.nextInt(TYPES.length)];
                    JSONObject body = new JSONObject().put("id", "w" + step).put("type", type)
                            .put("page", 1 + rng.nextInt(3)).put("data", validData(type));
                    if (rng.nextInt(100) < 35) {
                        body.put("w", 1 + rng.nextInt(4)).put("h", 1 + rng.nextInt(3));
                    }
                    if (rng.nextInt(100) < 55) {
                        body.put("x", rng.nextInt(12)).put("y", rng.nextInt(6));
                    }
                    if (rng.nextInt(100) < 45) body.put("push", true);
                    HomeWidgets.create(all, body, "pc", step);
                } else if (op < 75) {
                    JSONObject victim = all.getJSONObject(rng.nextInt(all.length()));
                    JSONObject body = new JSONObject().put("page", 1 + rng.nextInt(3)).put("x", rng.nextInt(12))
                            .put("y", rng.nextInt(6)).put("w", 1 + rng.nextInt(4)).put("h", 1 + rng.nextInt(3));
                    if (rng.nextInt(100) < 45) body.put("push", true);
                    HomeWidgets.move(all, victim.getString("id"), body, step);
                } else {
                    JSONObject victim = all.getJSONObject(rng.nextInt(all.length()));
                    JSONObject body = new JSONObject().put("title", "t" + step);
                    if (rng.nextInt(100) < 65) {
                        body.put("data", validData(victim.getString("type")));
                    } else {
                        // invalid chart data on purpose: a rejected update must not change the title
                        JSONObject bad = new JSONObject();
                        if (victim.getString("type").equals("chart")) bad.put("points", new JSONArray());
                        else bad.put("url", "http://8.8.8.8/x");
                        body.put("data", bad);
                    }
                    HomeWidgets.update(all, victim.getString("id"), body, step);
                }
            } catch (HomeWidgets.Bad e) {
                failed = true;
                assertEquals("failed op " + op + " mutated state at step " + step + ": " + e.code, before, state(all));
            }
            assertTrue(failed || true);
            checkLayout(all);
        }
    }

    @Test
    public void failedPushRestoresEveryPushedWidget() throws Exception {
        JSONArray all = new JSONArray();
        for (int page = 1; page <= HomeWidgets.MAX_PAGE; page++) {
            all.put(new JSONObject().put("id", "full" + page).put("type", "radio").put("page", page)
                    .put("x", 0).put("y", 0).put("w", 12).put("h", 6).put("data", new JSONObject()));
        }
        String before = state(all);
        try {
            HomeWidgets.create(all, new JSONObject().put("id", "new").put("type", "text").put("page", 1)
                    .put("x", 0).put("y", 0).put("w", 12).put("h", 6).put("push", true)
                    .put("data", new JSONObject().put("text", "x")), "pc", 2);
            fail("the grid is full; push must fail");
        } catch (HomeWidgets.Bad e) {
            assertEquals(409, e.status);
            assertEquals("cell_taken", e.code);
        }
        assertEquals(before, state(all));
        checkLayout(all);
    }

    @Test
    public void cleanDataIsTextOnlyAndBounded() throws Exception {
        Random rng = new Random(0xC1EA);
        for (String type : TYPES) {
            for (int i = 0; i < 12; i++) {
                StringBuilder raw = new StringBuilder();
                for (int k = rng.nextInt(60); k > 0; k--) raw.append("a \n\r\t\u0000\u0007\u001b\u202e".charAt(rng.nextInt(9)));
                JSONObject d = validData(type);
                if (type.equals("text")) d.put("text", raw.toString());
                else if (type.equals("stat")) d.put("label", raw.toString());
                JSONObject out = HomeWidgets.cleanData(type, d);
                String s = out.toString();
                for (int k = 0; k < s.length(); k++) {
                    char c = s.charAt(k);
                    if (c == '\n' && type.equals("text")) continue;
                    assertFalse("control char " + (int) c + " in " + type, Character.isISOControl(c));
                }
                if (type.equals("text")) {
                    assertTrue(out.getString("text").length() <= 1024);
                    assertTrue(out.getString("text").split("\n", -1).length <= 30);
                }
            }
        }
        assertTrue(HomeWidgets.webUrl("https://example.com/a.png"));
        assertTrue(HomeWidgets.webUrl("http://192.168.1.10/x"));
        assertTrue(HomeWidgets.webUrl("http://100.100.1.1:8765/x"));
        assertFalse(HomeWidgets.webUrl("http://8.8.8.8/x"));
        assertFalse(HomeWidgets.webUrl("http://example.com/x"));
        assertFalse(HomeWidgets.webUrl("javascript:alert(1)"));
        assertFalse(HomeWidgets.webUrl("https://example.com/a b"));
        assertFalse(HomeWidgets.webUrl("https://example.com/a\nb"));
        assertFalse(HomeWidgets.webUrl("https://example.com/a\tb"));
    }

    @Test
    public void nonceCacheMatchesReferenceModelAndFailsClosed() {
        Random rng = new Random(0x240000L);
        int max = 20;
        long ttl = 240_000L;
        NonceCache c = new NonceCache(ttl, max);
        Map<String, Long> ref = new LinkedHashMap<>();
        long now = 1_000_000L;
        for (int step = 0; step < 2000; step++) {
            now += rng.nextInt(5000);
            // reference eviction: entries expire when now - ts > ttl, independent of insertion order for monotonic time
            final long at = now;
            ref.entrySet().removeIf(e -> at - e.getValue() > ttl);
            String key = "pc" + rng.nextInt(5) + " n" + rng.nextInt(60);
            NonceCache.Result want;
            if (ref.containsKey(key)) want = NonceCache.Result.REPLAY;
            else if (ref.size() >= max) want = NonceCache.Result.FULL;
            else { want = NonceCache.Result.FRESH; ref.put(key, now); }
            assertEquals("step " + step + " key " + key, want, c.check(key, now));
            assertEquals("size at step " + step, ref.size(), c.size());
            assertTrue(c.size() <= max);
        }
        // a clock jump backward keeps entries remembered (never reopens a replay window) and size stays bounded
        NonceCache d = new NonceCache(1000, 5);
        assertEquals(NonceCache.Result.FRESH, d.check("a", 10_000));
        assertEquals(NonceCache.Result.FRESH, d.check("b", 100));
        assertEquals(NonceCache.Result.REPLAY, d.check("a", 10_500));
        assertEquals(NonceCache.Result.REPLAY, d.check("b", 200));
        assertTrue(d.size() <= 5);
    }

    @Test
    public void linkCryptoRoundTripsAndRejectsTampering() throws Exception {
        Random rng = new Random(0xC0DE);
        for (int i = 0; i < 40; i++) {
            byte[] data = new byte[rng.nextInt(200)];
            rng.nextBytes(data);
            String b = LinkCrypto.b64u(data);
            assertArrayEquals(data, LinkCrypto.unb64u(b));
            byte[] ikm = LinkCrypto.sha256(data);
            byte[] k1 = LinkCrypto.hkdf(ikm, LinkCrypto.utf8("salt"), LinkCrypto.utf8("info"), 32);
            byte[] k2 = LinkCrypto.hkdf(ikm, LinkCrypto.utf8("salt"), LinkCrypto.utf8("info"), 32);
            assertArrayEquals(k1, k2);
            assertEquals(16, LinkCrypto.hkdf(ikm, new byte[0], new byte[0], 16).length);
            String code = String.format("%06d", rng.nextInt(1_000_000));
            java.math.BigInteger w = LinkCrypto.codeScalar(code);
            assertTrue(w.signum() >= 0 && w.compareTo(LinkCrypto.Q) < 0);
            assertEquals(w, LinkCrypto.codeScalar(code));
            java.math.BigInteger el = LinkCrypto.parseElement(LinkCrypto.elementBytes(LinkCrypto.G));
            assertEquals(LinkCrypto.G, el);
            byte[] token = k1, plain = LinkCrypto.sha256(data);
            byte[] sealed = LinkCrypto.seal(token, "aad" + i, plain);
            assertArrayEquals(plain, LinkCrypto.open(token, "aad" + i, sealed));
            byte[] bad = sealed.clone();
            bad[rng.nextInt(bad.length)] ^= 1;
            try {
                LinkCrypto.open(token, "aad" + i, bad);
                fail("tampered ciphertext accepted");
            } catch (java.security.GeneralSecurityException expected) {
                // ok
            }
        }
        for (String bad : new String[]{"", "12345", "1234567", "abcdef", "12345a"}) {
            try {
                LinkCrypto.codeScalar(bad);
                fail("bad pairing code accepted: " + bad);
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
        try {
            LinkCrypto.parseElement(new byte[256]);
            fail("zero element accepted");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }

    @Test
    public void qrEncodingIsDeterministicAndSquareForRandomTexts() {
        Random rng = new Random(0x0A0B);
        String alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:/?&=._-%";
        for (int i = 0; i < 40; i++) {
            StringBuilder s = new StringBuilder(i % 2 == 0 ? "https://example.com/" : "");
            int len = 1 + rng.nextInt(120);
            while (s.length() < len) s.append(alphabet.charAt(rng.nextInt(alphabet.length())));
            boolean[][] a = QrEncoder.encode(s.toString());
            boolean[][] b = QrEncoder.encode(s.toString());
            assertNotNull(a);
            assertEquals(a.length, a[0].length);
            assertTrue(a.length >= 21 && (a.length - 17) % 4 == 0);
            for (int r = 0; r < a.length; r++) for (int k = 0; k < a.length; k++) assertEquals(a[r][k], b[r][k]);
            int dark = 0;
            for (boolean[] row : a) for (boolean v : row) if (v) dark++;
            assertTrue("all-light matrix", dark > 20);
        }
        StringBuilder huge = new StringBuilder();
        for (int i = 0; i < 1000; i++) huge.append('x');
        assertNull(QrEncoder.encode(huge.toString()));
    }
}
