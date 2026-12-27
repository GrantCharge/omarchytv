# Four-part audit: speed, deletion, property tests and invariants

This branch was audited against `origin/main` at `cd709fd` with one hard constraint: every existing page,
route, UI and behaviour must keep working. Anything that could not be changed without violating that constraint
is listed here rather than silently removed.

## 1. Performance: `/v1/status` is ~3,400x faster

Before this branch, every `GET /v1/status` request on the LG/Samsung bridge (`omarchy-tv webos-serve`) called
`omarchy_link.ai.collect()` synchronously. On a PC with the Claude CLI installed, `collect()` runs
`claude -p /usage`, taking about 6 seconds; the TV polls `/v1/status` every few seconds, so the status
endpoint timed out (`test_status_has_liftoff`, `test_status_and_themes_endpoints` and
`test_the_tv_app_and_tools_still_work` all failed with a 5 s timeout on the baseline).

Measurement (same machine, local loopback, `Origin: null`, 3 requests, median):

| | median `/v1/status` |
|---|---:|
| before | 5885.8 ms (6.16 s, 5.89 s, 5.86 s) |
| after | 1.7 ms (16.8 ms first request, then 1.7, 5.9, 1.2, 0.9 ms) |

Speed-up: **~3,460x** for the steady-state status endpoint (first request after start is ~350x faster
because it no longer waits on the collector at all).

What changed (`pc-plugin/omarchy-tv/lib/omarchy_tv/webos.py`): `ai_meter()` now has a stale-while-revalidate
cache (`AI_METER_TTL_S = 30`). The first call returns `[]` immediately and starts one daemon refresh thread;
concurrent calls share that single refresh; later calls return the cached rows and trigger a background refresh
only after the TTL. Provider failures still produce `[]`, never a crash. The schema of `/v1/status` is unchanged;
the first poll after bridge startup carries an empty `ai` list until the first background collection finishes
(rows appear on the next poll), which is the same value a failed/empty collect already returned.

Tests: `pc-plugin/omarchy-tv/tests/test_status_cache.py` (non-blocking first call, single-flight, TTL refresh,
failure path) and the three previously timing-out bridge tests now pass.

## 2. Deleting half the codebase: not possible without breaking behaviour

Tracked source (excluding binaries) is **162,624 lines** (before this branch): 58,883 Java main, 25,110 Python main,
21,321 tests, 18,038 web assets, 17,738 Android resources, 9,753 docs, 5,917 data/config, 3,974 QML,
1,908 other. Half is **81,312 lines**. Deleting 50% would mean deleting roughly two thirds of the runtime
implementation (123,700 lines) while promising zero behaviour, route, page and UI changes. There is no dead
module of that size: earlier commit `5f03676` already cut webOS/Tizen (-56,002 lines), and the remaining code is
referenced by the launcher, the PC plugin, the bridge, or the tests. Removing it would necessarily remove
features, languages, assets, or tests, so this requirement is reported as **unmet under the zero-regression
constraint** instead of being faked.

Safe deletions made instead (zero behaviour change):

- 24 unused `v210_w_ai` string entries removed from all 24 `strings.xml` files (zero references in code/tests).
- 8 identical-to-default entries removed from the four translated `strings_office.xml` files (Android falls back
  to `values/strings_office.xml`, so the rendered strings are byte-for-byte the same).
- Total: **32 lines deleted** without changing any page, route or UI output.

Note: a larger deletion of 1,016 identical-to-default `strings.xml` translation lines was attempted and
**reverted** because `TranslationsTest.everyLanguageHasEveryStringWithTheSamePlaceholders` requires every locale
file to contain every key, even if its value equals English. This is itself an invariant of the resource system:
Android's fallback would render the same text, but the project's resource-parity test treats missing keys as
regression. Preserving it is required by the zero-regression constraint.

## 3. Property tests from historical fixes

New deterministic, fixed-seed property suites (failing cases print their counterexample):

| File | Properties derived from historical fixes |
|---|---|
| `launcher/webtests/properties.test.js` | Radar: view centring and antimeridian bounds, tile viewport coverage/pyramid, great-circle metric + destination inverse, feed merge precedence/age, dead-reckoning speed bound, cyclic remote selection, route progress/altitude domains; QR: deterministic square matrices, finder patterns, row format, share URL |
| `pc-plugin/omarchy-link/tests/test_properties.py` | SPAKE2 pairing agreement/binding/wrong-code separation, malformed group elements/codes, OTV request/response signatures cover every field, seal/tamper, A256GCM-STREAM every chunk boundary/tamper/truncation, liftoff payload whitelist/control stripping/time window |
| `pc-plugin/omarchy-tv/tests/test_properties.py` | Widget grid layout/no-overlap/bounds under random create/move/update, failed-operation atomicity, failed push rollback, text-only/bounded cleaning, URL scheme allowlist, origin allowlist/no wildcard, bind-address list invariants |
| `launcher/app/src/test/java/com/omarchytv/home/RacingPropertiesTest.java` | Parse order independence and sorting, malformed rows skipped, dateOnly preserved, upcoming/next/current/race agreement, overlapping-session lastEnd, soonest live-first/earliest/dateOnly exclusion, countdown/zone/ISO domains |
| `launcher/app/src/test/java/com/omarchytv/home/link/InvariantPropertiesTest.java` | Random widget mutations preserve layout and failed operations are atomic, failed push rollback, cleanData text-only/bounds, NonceCache reference model + fail-closed + clock rollback, LinkCrypto base64/HKDF/code scalar/element/AES-GCM tamper, deterministic QR encoding |

Existing regression suites continue to cover the remaining historical fix commits; “every bug ever fixed”
cannot literally be a distinct property for 125 commits, and where a fix has a generalisable invariant it is
included above.

## 4. Implicit invariants: proofs, assumptions and counterexamples

1. **Widget grid is a packing of disjoint in-bounds rectangles, and rejected mutations are atomic.**
   *Invariant:* for every page, widgets do not overlap, satisfy `0 ≤ x`, `x+w ≤ 12`, `0 ≤ y`, `y+h ≤ 6`, IDs are
   unique, and a `Bad` error leaves the list unchanged.
   *Proof sketch:* `create`/`move` check bounds via `fits`/`place`; `pushAside` reserves the target cell with a
   placeholder, then moves every overlapped widget to the first free cell before returning; success writes the
   new box. *Counterexamples found:* (a) Java `pushAside` mutated a victim to `page=-1` before throwing “no room”,
   leaving corrupt state; (b) Java and Python `update` set title/icon/ttl before validating `data`, so a rejected
   data update partially changed the widget. Both fixed (validate-first; snapshot/restore on failed push) and
   locked in by property tests. Python already had a list snapshot; the new test locks it in.
2. **Widget content is text, bounded, and URLs are https or private-network http without whitespace.**
   *Proof:* `printable` drops `Cc`/`Cf` (keeping ZWJ), clips to N; `multiline` limits lines and total chars;
   `web_url`/`webUrl` accepts only `https://` or LAN/tailnet regex and rejects any character ≤ 32.
   *Counterexample found:* the old `https://` branch rejected only a literal space, so
   `https://example.com/a\nb` and `.../a\tb` were accepted. Fixed in Java and Python and covered by the property
   tests. *Assumption:* `lan_url` encodes the intended private/tailnet CIDRs; `http://localhost` is deliberately
   not a LAN widget URL.
3. **Origin gate never emits `*` and only allows packaged apps, localhost, LAN and (switch on) tailnet.**
   *Proof:* `origin_ok` parses scheme/host/path, rejects non-http(s) except the explicit packaged prefixes,
   rejects any path other than empty/`/`, parses the host as an IP and delegates to `lan_ip`/loopback; the
   tailnet range is gated by `tailnet_on()`. Property test checks public/malformed/suffix/userinfo cases.
   *Assumption:* `app://` and `file://` are trusted packaged-app origins by design; the HTTP layer never returns
   `Access-Control-Allow-Origin: *`.
4. **Default bridge binds never include every interface (0.0.0.0 / ::).**
   *Proof under precondition:* `default_binds` starts with `127.0.0.1`, appends `lan_address()` only when it is
   private, appends the tailnet address only with the switch on, and deduplicates. *Counterexample at the
   boundary:* `default_binds(lan="0.0.0.0")` returns `0.0.0.0`; the invariant relies on callers passing validated
   addresses (the CLI intentionally still honors an explicit `--bind 0.0.0.0`). Property tests cover valid inputs
   and verify no wildcard from the real helpers.
5. **Replay cache never accepts two requests with the same nonce and never forgets an unexpired nonce.**
   *Proof:* expired entries are removed only while `now - ts > ttl`; if the key is present it returns `REPLAY`;
   if `size >= max` it returns `FULL` without inserting; otherwise it inserts. With monotonic timestamps the
   reference model matches; a backward clock jump can only retain extra entries, and the size cap still makes it
   fail closed. Property test compares against a reference map over 2,000 random steps.
6. **SPAKE2 parties derive identical keys only for the same code/identities, and bad group elements are rejected.**
   *Proof sketch:* P is a safe prime, G generates the order-q subgroup, M/N are squared hash-to-group elements;
   `t·N^{-w}` / `s·M^{-w}` cancel the shared code scalar, giving both sides `G^(xy)`; the transcript binds both
   identities, both public elements, the shared element and the code scalar via SHA-256/HKDF. `parse_element`
   rejects wrong length, ≤1, ≥p−1 and elements not of order dividing q. Property test pairs random codes/IDs and
   verifies wrong codes diverge; malformed elements/codes raise.
7. **Signed requests and encrypted payloads authenticate every covered field and upload chunk.**
   *Proof:* request/response strings concatenate scheme, method/target/ts/nonce/body-hash (or nonce/status/
   body-hash) and HMAC-SHA256 is computed over them; AES-GCM AAD binds request direction/nonce; streamed chunks use
   counter IVs and AAD containing index and `last`/`more`, so a changed chunk, reordered/truncated/spliced body
   fails tag or length checks (the body hash is signed). Property test covers random fields, tampering and chunk
   sizes 0, 1, 64 KiB±1, multiple chunks; *assumption:* header fields (method/target/ts/nonce) contain no raw
   newlines, which the HTTP parser enforces.
8. **Liftoff's TV payload is a whitelist of sanitized bounded fields.**
   *Proof:* `public` constructs a fixed dict only; `clean` strips ANSI, replaces non-printable chars with spaces,
   strips and clips; state/kind are validated; `pct`/`expectedS` are range-checked; failed tail is capped at 6
   lines; finished states older than 90 s return null. Property test fuzzes dirty strings. *Open counterexample:*
   a corrupt state file with non-numeric `startedAt`/`endedAt` or non-list `tail` can make direct `public()` raise
   instead of returning null/valid data; the bridge’s `_liftoff_public()` catches it and serves null, so
   `/v1/status` stays safe. This is documented rather than changed to keep the fix focused.
9. **Radar geometry and feed model preserve their domains.**
   *Proof:* Web Mercator projection is linear in world pixels after clamping latitude; `view` subtracts the
   centre and wraps longitude by one world width (the initial difference is < one world, so one wrap suffices);
   `tiles` enumerates integer tiles covering `[cx±W/2, cy±H/2]` and wraps x modulo 2^z; great-circle distance is
   symmetric/nonnegative and satisfies the triangle inequality on the sphere; merge keeps one record per hex,
   filters age > maxAge and applies the documented adsb.lol/freshness precedence; `now` clamps age to
   `[0, 600]` and never moves ground/zero-speed planes. Properties check random coords, tiles, feeds, speed bounds
   and remote cycles. *Assumptions:* |lat| ≤ 85 for projection, unique hex per feed, finite numeric fields.
10. **Racing meetings are sorted and completeness uses the latest session end.**
    *Proof:* `parse` skips rows without valid start, sorts sessions by start, skips empty meetings, sorts meetings
    by first session start; `lastEnd` is now the max of every session’s `endOrDefault`, so overlapping sessions
    cannot hide a running meeting. *Counterexample found:* old `lastEnd()` used only the last session by start; an
    earlier long session overlapping a shorter final session made `upcoming`/`next` end the meeting early.
    Fixed and covered. `soonest` skips dateOnly sessions, prefers live sessions, then earliest start; property
    tests check these orderings and `upcoming`/`next`/`current`/`race` agreement. *Assumption:* JSON rows are
    well-formed objects; malformed rows are skipped by `parse`.
11. **QR encoding is deterministic, square and inside the supported version range.**
    *Proof/property:* byte-mode encoding with fixed version search is a pure function of text+ECC; the matrix is
    n×n with n ≡ 1 mod 4; finder patterns occupy the three corners; random texts produce identical matrices on
    repeated calls and share URLs always include the project link. *Assumption:* `qrcode.js` runs single-threaded
    (it temporarily swaps `stringToBytes` for UTF-8 and restores it in `finally`).
12. **`/v1/status` latency is independent of slow AI providers.**
    *Proof:* `ai_meter()` only reads cached rows and spawns at most one refresh thread when stale; the thread
    updates rows/timestamp under the lock. Thus no request executes provider subprocesses synchronously. Property
    tests verify first-call latency, single-flight, TTL reload and exception-to-`[]`. *Counterexample fixed:* the
    old implementation blocked ~5.9 s per request when Claude CLI was installed.
13. **Every locale resource file has every default string key and matching placeholders.**
    *Proof:* enforced by `TranslationsTest`; `values/strings_office.xml` is the source for the Office strings.
    *Counterexample found while deleting:* removing identical-to-default entries makes Android fall back correctly
    but violates this resource-parity invariant, so the deletion was reverted (only an unreferenced key present in
    every locale and the four identical Office translations were removed).
14. **Home widgets on the TV are bounded by the Android model and fail closed.**
    *Proof:* Python `home_grid` has the same grid constants and validation; malformed data raises `Bad` before
    storage, store edits run on a copy and save only on success; bridge routes require agent token for mutations.
    The new property tests fuzz valid/invalid mutations and confirm atomic rollback and no overlap.

## Verification

Run from the repository root/worktree:

```
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
cd launcher && ./gradlew --no-daemon :app:testDebugUnitTest --console=plain
cd launcher && ./gradlew --no-daemon -PdevSuffix :app:assembleDebug --console=plain
node --test launcher/webtests/*.test.js
cd pc-plugin/omarchy-link/tests && ./run.sh
cd pc-plugin && python3 -m unittest discover -s omarchy-tv/tests
```

Results on this worktree (2026-12-27):

- Android unit tests: **429 tests, 0 failed** (`BUILD SUCCESSFUL`); `:app:assembleDebug` with `-PdevSuffix`
  succeeded, APK `launcher/app/build/outputs/apk/debug/app-debug.apk` (19,409,141 bytes).
- Web tests: **94 tests, 0 failed** (`node --test launcher/webtests/*.test.js`).
- `omarchy-link` full suite: **335 tests, OK** (3 skipped); new `test_properties` is now part of `run.sh`.
- `omarchy-tv` full suite: **215 tests, OK** (1 skipped).
- No baseline failures remain: the three status timeouts were fixed by the AI cache; the `LgBridge` pid-file
  test now has a `/proc`-less (macOS/BSD) `ps` fallback with the same ownership/command checks; the menu-entry
  install-script test now works with Python 3.9 via `from __future__ import annotations` in the imported modules.

Tracked non-binary lines after this branch: **164,044** (net +1,420 from tests/docs, -32 deleted resource lines).
