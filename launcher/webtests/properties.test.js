// Property tests for radar arithmetic and QR encoding (historical fixes: label geometry, date line wraparound,
// feed merging/precedence, remote wrap, route progress, and Android/web QR parity).
const test = require("node:test");
const assert = require("node:assert");
const fs = require("fs");
const path = require("path");
const vm = require("vm");

const ASSETS = path.join(__dirname, "../../launcher/app/src/main/assets");
global.window = global;
require(path.join(ASSETS, "radar/radar-icons.js"));
const C = require(path.join(ASSETS, "radar/radar-core.js"));

function mulberry32(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = (rng, lo, hi) => lo + rng() * (hi - lo);

test("radar property: view centers exactly and keeps every projected longitude inside the world width", () => {
  const rng = mulberry32(0x1);
  for (let i = 0; i < 80; i++) {
    const lat = rand(rng, -80, 80), lon = rand(rng, -180, 180);
    const range = C.RANGES[Math.floor(rng() * C.RANGES.length)];
    const W = Math.round(rand(rng, 320, 3840)), H = Math.round(rand(rng, 240, 2160));
    const v = C.view(lat, lon, range, W, H);
    const c = v.project(lat, lon);
    assert.ok(Math.abs(c[0] - W / 2) < 1e-6, `${lat},${lon} x`);
    assert.ok(Math.abs(c[1] - H / 2) < 1e-6, `${lat},${lon} y`);
    assert.ok(v.z >= 2 && v.z <= 12 && v.tile >= 181 && v.tile <= 362);
    for (let k = 0; k < 10; k++) {
      const p = v.project(rand(rng, -85, 85), rand(rng, -180, 180));
      assert.ok(Math.abs(p[0] - W / 2) <= v.world / 2 + 1e-6, `lon wrap ${p[0]} ${v.world}`);
    }
  }
});

test("radar property: tiles cover the viewport and stay inside the tile pyramid", () => {
  const rng = mulberry32(0x2);
  for (let i = 0; i < 40; i++) {
    const lat = rand(rng, -75, 75), lon = rand(rng, -180, 180);
    const W = Math.round(rand(rng, 320, 1920)), H = Math.round(rand(rng, 240, 1080));
    const v = C.view(lat, lon, C.RANGES[Math.floor(rng() * C.RANGES.length)], W, H);
    const ts = C.tiles(v);
    const bound = (Math.ceil(W / v.tile) + 2) * (Math.ceil(H / v.tile) + 2);
    assert.ok(ts.length > 0 && ts.length <= bound, `${ts.length} vs ${bound}`);
    const n = 2 ** v.z;
    for (const t of ts) {
      assert.ok(Number.isInteger(t.x) && t.x >= 0 && t.x < n && Number.isInteger(t.y) && t.y >= 0 && t.y < n);
      assert.strictEqual(t.z, v.z);
      assert.ok(Math.abs(t.size - v.tile) < 1e-6);
    }
    for (let k = 0; k < 10; k++) {
      const x = rand(rng, 0, W), y = rand(rng, 0, H);
      assert.ok(ts.some((t) => x >= t.px - 1e-6 && x <= t.px + t.size + 1e-6 && y >= t.py - 1e-6 && y <= t.py + t.size + 1e-6),
        `point ${x},${y} not covered`);
    }
  }
});

test("radar property: great-circle distance is a metric and bearing/distance agree via destination", () => {
  const rng = mulberry32(0x3);
  function dest(lat, lon, brg, d) {
    // radar-core uses a 12742 km sphere and 1.852 km/nm, so match its radius for the inverse check
    const t = d * 2 * 1.852 / 12742, b = brg * Math.PI / 180, la = lat * Math.PI / 180, lo = lon * Math.PI / 180;
    const la2 = Math.asin(Math.sin(la) * Math.cos(t) + Math.cos(la) * Math.sin(t) * Math.cos(b));
    const lo2 = lo + Math.atan2(Math.sin(b) * Math.sin(t) * Math.cos(la), Math.cos(t) - Math.sin(la) * Math.sin(la2));
    return [la2 * 180 / Math.PI, ((lo2 * 180 / Math.PI + 540) % 360) - 180];
  }
  for (let i = 0; i < 80; i++) {
    const a = [rand(rng, -65, 65), rand(rng, -180, 180)];
    const b = [rand(rng, -65, 65), rand(rng, -180, 180)];
    const c = [rand(rng, -65, 65), rand(rng, -180, 180)];
    const ab = C.distNm(a[0], a[1], b[0], b[1]);
    assert.ok(ab >= 0 && isFinite(ab));
    assert.ok(Math.abs(C.distNm(b[0], b[1], a[0], a[1]) - ab) < 1e-6);
    assert.ok(Math.abs(C.distNm(a[0], a[1], a[0], a[1])) < 1e-9);
    if (ab > 1 && Math.abs(a[0]) < 60 && Math.abs(b[0]) < 60) {
      const bc = C.distNm(b[0], b[1], c[0], c[1]), ac = C.distNm(a[0], a[1], c[0], c[1]);
      assert.ok(ac <= ab + bc + 1e-6, `triangle ${ab} ${bc} ${ac}`);
    }
    const brg = rand(rng, 0, 360), d = rand(rng, 1, 400);
    const p = dest(a[0], a[1], brg, d);
    assert.ok(Math.abs(C.distNm(a[0], a[1], p[0], p[1]) - d) < 1e-3, `dist to destination ${d}`);
    const back = C.bearing(a[0], a[1], p[0], p[1]);
    const diff = Math.abs(((back - brg + 540) % 360) - 180);
    assert.ok(diff < 1e-3, `bearing to destination ${brg} ${back}`);
    assert.ok(back >= 0 && back < 360);
  }
  assert.deepStrictEqual(["N", "NE", "E", "SE", "S", "SW", "W", "NW"].map((_, i) => C.compass(i * 45)), ["N", "NE", "E", "SE", "S", "SW", "W", "NW"]);
});

test("radar property: feed merge keeps one plane per hex, respects maxAge and feed precedence", () => {
  const rng = mulberry32(0x4);
  const t = 10000;
  for (let trial = 0; trial < 50; trial++) {
    const adsb = [], os = [];
    for (let i = 0; i < 20; i++) {
      const hex = "h" + i;
      if (rng() < 0.7) adsb.push({ hex, at: t - Math.floor(rng() * 150), src: "adsb.lol" });
      if (rng() < 0.7) os.push({ hex, at: t - Math.floor(rng() * 150), src: "OpenSky" });
    }
    const out = C.merge(adsb, os, t, 90);
    const seen = new Set();
    for (const p of out) {
      assert.ok(!seen.has(p.hex), "duplicate hex " + p.hex);
      seen.add(p.hex);
      assert.ok(t - p.at <= 90);
      const a = adsb.find((x) => x.hex === p.hex), o = os.find((x) => x.hex === p.hex);
      const aOk = a && t - a.at <= 90, oOk = o && t - o.at <= 90;
      assert.ok(aOk || oOk);
      if (aOk && (!oOk || t - a.at < 60 || a.at >= o.at)) assert.strictEqual(p.src, "adsb.lol");
      else assert.strictEqual(p.src, "OpenSky");
    }
    const want = new Set([...adsb, ...os].filter((p) => t - p.at <= 90).map((p) => p.hex));
    assert.deepStrictEqual([...seen].sort(), [...want].sort());
  }
});

test("radar property: dead reckoning moves at most its reported ground speed for at most 10 minutes", () => {
  const rng = mulberry32(0x5);
  for (let i = 0; i < 80; i++) {
    const lat = rand(rng, -60, 60), lon = rand(rng, -180, 180), gs = rand(rng, 0, 600), track = rand(rng, 0, 360);
    const age = rand(rng, -2000, 5000);
    const t = 1000000;
    const p = { lat, lon, gs, track, at: t - age };
    const q = C.now(p, t);
    if (p.at >= t || gs <= 0) {
      assert.deepStrictEqual(q, [lat, lon]);
    } else {
      const moved = C.distNm(lat, lon, q[0], q[1]);
      const clamped = Math.max(0, Math.min(600, age));
      assert.ok(moved <= gs * clamped / 60 + 0.05, `moved ${moved} > ${gs * clamped / 60}`);
    }
    if (age <= 0) assert.deepStrictEqual(q, [lat, lon]);
    assert.deepStrictEqual(C.now({ ...p, ground: true }, t), [lat, lon]);
    assert.deepStrictEqual(C.now({ ...p, track: null }, t), [lat, lon]);
  }
});

test("radar property: the remote is a cyclic walk on unique planes and nearest/farthest first", () => {
  const rng = mulberry32(0x6);
  for (let trial = 0; trial < 60; trial++) {
    const n = 1 + Math.floor(rng() * 30);
    const L = [];
    for (let i = 0; i < n; i++) L.push({ hex: "p" + i, brg: rand(rng, 0, 360), nm: rand(rng, 1, 300) });
    const nearest = L.reduce((a, b) => (b.nm < a.nm ? b : a));
    const farthest = L.reduce((a, b) => (b.nm > a.nm ? b : a));
    assert.strictEqual(C.pick(L, "", 1), nearest.hex);
    assert.strictEqual(C.pick(L, "", -1), farthest.hex);
    const ring = L.slice().sort((a, b) => a.brg - b.brg || a.nm - b.nm).map((x) => x.hex);
    for (const cur of L) {
      const at = ring.indexOf(cur.hex);
      assert.strictEqual(C.pick(L, cur.hex, 1), ring[(at + 1) % n]);
      assert.strictEqual(C.pick(L, cur.hex, -1), ring[(at - 1 + n) % n]);
    }
    assert.strictEqual(C.pick([], "x", 1), "");
  }
});

test("radar property: progress, altitude and formatting stay in their domains", () => {
  const rng = mulberry32(0x7);
  for (let i = 0; i < 100; i++) {
    const ft = rand(rng, -5000, 60000), lat = rand(rng, -60, 60), lon = rand(rng, -170, 170);
    const m = /^rgb\((\d+),(\d+),(\d+)\)$/.exec(C.altColor(ft));
    assert.ok(m);
    m.slice(1).forEach((v) => assert.ok(+v >= 0 && +v <= 255));
    assert.ok(/^(\d{1,3}(,\d{3})*|\d+) ft$/.test(C.altText({ alt: rand(rng, 0, 50000) })));
    const h = C.hhmm(rand(rng, -100, 100000));
    assert.ok(/^\d{2,}:\d{2}$/.test(h) && +h.split(":")[1] <= 59);
    const p = C.progress({ oLat: lat, oLon: lon, dLat: Math.max(-85, Math.min(85, lat + rand(rng, -10, 10))),
      dLon: lon + rand(rng, -10, 10) }, lat + rand(rng, -2, 2), lon + rand(rng, -2, 2), rand(rng, 0, 900));
    if (p) {
      assert.ok(p.frac >= 0 && p.frac <= 1);
      assert.ok(p.flown >= 0 && p.left >= 0);
      if (p.eta != null) assert.ok(p.eta >= 0 && isFinite(p.eta));
    }
    assert.strictEqual(C.progress({}, 1, 2, 300), null);
    assert.ok(["light", "bizjet", "glider", "turboprop", "widebody", "quadjet", "helicopter", "uav", "fastjet", "airliner"].includes(C.classify("", "")));
  }
});

function loadQR() {
  const c = {};
  c.window = c;
  vm.createContext(c);
  ["games/qrcode.js", "games/qr.js", "games/i18n.js"].forEach((f) =>
    vm.runInContext(fs.readFileSync(path.join(ASSETS, f), "utf8"), c, { filename: f }));
  return c;
}

test("QR property: random payloads produce deterministic square matrices with finder patterns", () => {
  const c = loadQR(), rng = mulberry32(0x8);
  const alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:/?&=._-%#~";
  for (let i = 0; i < 40; i++) {
    let text = i % 3 === 0 ? "https://example.com/" : "";
    const len = Math.floor(rand(rng, 1, 120));
    for (let k = 0; k < len; k++) text += alphabet[Math.floor(rng() * alphabet.length)];
    const ecc = i % 2 ? "M" : "L";
    const m = c.OmarchyQR.matrix(text, ecc);
    assert.ok(m && m.n >= 21 && (m.n - 17) % 4 === 0 && m.n <= 105, "size " + (m && m.n));
    const again = c.OmarchyQR.matrix(text, ecc);
    assert.strictEqual(again.n, m.n);
    for (let r = 0; r < m.n; r++) for (let k = 0; k < m.n; k++) assert.strictEqual(again.dark(r, k), m.dark(r, k));
    for (const [r, k] of [[0, 0], [0, m.n - 7], [m.n - 7, 0]]) {
      for (let j = 0; j < 7; j++) {
        assert.ok(m.dark(r, k + j) && m.dark(r + 6, k + j) && m.dark(r + j, k) && m.dark(r + j, k + 6));
      }
      assert.ok(m.dark(r + 3, k + 3));
    }
    const rows = Array.from(c.OmarchyQR.rows(text, ecc));
    assert.strictEqual(rows.length, m.n);
    assert.ok(rows.every((row) => row.length === m.n && /^[01]+$/.test(row)));
    assert.ok(rows.join("").split("1").length > 10);
    const url = c.OmarchyQR.shareUrl(text);
    assert.ok(url.indexOf("https://x.com/intent/post?text=") === 0);
    assert.ok(url.indexOf("github.com%2Fpiermark%2Fomarchytv") > 0);
  }
});
