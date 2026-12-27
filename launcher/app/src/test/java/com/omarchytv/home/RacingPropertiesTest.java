package com.omarchytv.home;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;

/** Property tests for the racing model (2027 calendars, sorted sessions, date-only flags, soonest selection). */
public class RacingPropertiesTest {

    private static JSONObject session(long start, long end, String code, boolean dateOnly) throws Exception {
        JSONObject s = new JSONObject().put("code", code).put("name", code + " " + start)
                .put("start", Racing.iso(start));
        if (end >= 0) s.put("end", Racing.iso(end)); else s.put("end", JSONObject.NULL);
        if (dateOnly) s.put("dateOnly", true);
        return s;
    }

    @Test
    public void parseSortsIndependentlyOfInputOrderAndKeepsValidRows() throws Exception {
        Random rng = new Random(0x2027);
        long base = Racing.utc("2027-03-01T00:00:00Z");
        for (int trial = 0; trial < 25; trial++) {
            JSONArray meetings = new JSONArray();
            int count = 1 + rng.nextInt(12);
            long[] meetingStarts = new long[count];
            int[] expectedSessions = new int[count];
            for (int i = 0; i < count; i++) {
                // distinct meeting start times so sorting is deterministic
                long first = base + (long) (i * 17 + trial) * 86_400_000L + rng.nextInt(1000) * 60_000L;
                meetingStarts[i] = first;
                JSONArray ss = new JSONArray();
                int ns = 1 + rng.nextInt(8);
                expectedSessions[i] = ns;
                long t = first;
                for (int k = 0; k < ns; k++) {
                    long st = t;
                    long en = k % 3 == 0 ? -1 : st + (5 + rng.nextInt(180)) * 60_000L;
                    boolean day = rng.nextInt(6) == 0;
                    ss.put(session(st, en, rng.nextBoolean() ? "RACE" : ("S" + k), day));
                    t += (1 + rng.nextInt(24)) * 3600_000L;
                }
                // insert an invalid row that must be skipped
                ss.put(new JSONObject().put("code", "BAD").put("name", "bad").put("start", "tomorrow"));
                // shuffle the sessions in place
                JSONArray shuffled = new JSONArray();
                List<Integer> idx = new ArrayList<>();
                for (int k = 0; k < ss.length(); k++) idx.add(k);
                Collections.shuffle(idx, rng);
                for (int k : idx) shuffled.put(ss.get(k));
                JSONObject m = new JSONObject().put("slug", "m" + i).put("name", "Meeting " + i).put("sessions", shuffled);
                meetings.put(m);
            }
            // reverse the meeting order
            JSONArray reversed = new JSONArray();
            for (int i = meetings.length() - 1; i >= 0; i--) reversed.put(meetings.get(i));
            List<Racing.Meeting> a = Racing.parse(meetings), b = Racing.parse(reversed);
            assertEquals(count, a.size());
            assertEquals(a.size(), b.size());
            for (int i = 0; i < a.size(); i++) {
                assertEquals(a.get(i).name, b.get(i).name);
                assertEquals(a.get(i).sessions.get(0).start, b.get(i).sessions.get(0).start);
                List<Racing.Session> ss = a.get(i).sessions;
                assertEquals(expectedSessions[i], ss.size());
                for (int k = 1; k < ss.size(); k++) {
                    assertTrue("sessions sorted", ss.get(k - 1).start <= ss.get(k).start);
                }
                for (int k = 1; k < a.size(); k++) {
                    assertTrue("meetings sorted", a.get(k - 1).sessions.get(0).start <= a.get(k).sessions.get(0).start);
                }
            }
            // malformed outer rows never crash parse
            JSONArray junk = new JSONArray().put(JSONObject.NULL).put("x").put(new JSONObject()).put(new JSONObject().put("sessions", "no"));
            assertTrue(Racing.parse(junk).isEmpty());
        }
    }

    @Test
    public void dateOnlyIsPreservedAndUpcomingNextCurrentRaceAgree() throws Exception {
        long start = Racing.utc("2027-05-01T10:00:00Z");
        JSONArray meetings = new JSONArray()
                .put(new JSONObject().put("slug", "one").put("name", "One GP").put("sessions", new JSONArray()
                        .put(session(start, start + 3600_000L, "FP1", false))
                        .put(session(start + 2 * 3600_000L, -1, "RACE", false))
                        .put(session(start + 5 * 3600_000L, start + 6 * 3600_000L, "DAY", true))))
                .put(new JSONObject().put("slug", "two").put("name", "Two GP").put("sessions", new JSONArray()
                        .put(session(start + 10 * 3600_000L, start + 11 * 3600_000L, "RACE", false))));
        List<Racing.Meeting> list = Racing.parse(meetings);
        Racing.Meeting one = list.get(0), two = list.get(1);
        assertTrue(one.sessions.get(2).dateOnly);
        assertFalse(two.sessions.get(0).dateOnly);
        // race is the last RACE session, else the last session
        assertEquals("RACE", Racing.race(one).code);
        assertEquals("RACE", Racing.race(two).code);
        // current/next/upcoming agree at every sampled instant
        for (long now = start - 3600_000L; now <= start + 12 * 3600_000L; now += 15 * 60_000L) {
            List<Racing.Meeting> up = Racing.upcoming(list, now);
            Racing.Meeting nx = Racing.next(list, now);
            if (nx == null) assertTrue(up.isEmpty()); else assertSame(up.get(0), nx);
            for (Racing.Meeting m : list) {
                boolean notOver = m.lastEnd() > now;
                assertEquals(notOver, up.contains(m));
                Racing.Session cur = Racing.current(m, now);
                if (!notOver) assertNull(cur);
                else {
                    assertNotNull(cur);
                    assertTrue(cur.endOrDefault() > now);
                    for (Racing.Session s : m.sessions) {
                        if (s.endOrDefault() > now) { assertSame(s, cur); break; }
                    }
                }
            }
            // soonest: non-dateOnly session from the first upcoming meeting; live beats upcoming; earliest start otherwise
            Map<String, List<Racing.Meeting>> all = new LinkedHashMap<>();
            all.put("a", list);
            all.put("b", Racing.parse(new JSONArray()));
            Racing.Next best = Racing.soonest(all, now);
            if (best != null) {
                assertFalse(best.session.dateOnly);
                assertNotNull(Racing.current(best.meeting, now));
            }
        }
    }

    @Test
    public void lastEndIsTheLatestEndEvenForOverlappingSessions() throws Exception {
        long start = Racing.utc("2027-05-01T10:00:00Z");
        // A long earlier session overlaps a shorter last one; the meeting is not over until the latest end.
        JSONArray ss = new JSONArray()
                .put(session(start, start + 10 * 3600_000L, "ENDURANCE", false))
                .put(session(start + 3600_000L, start + 2 * 3600_000L, "RACE", false));
        Racing.Meeting m = Racing.parse(new JSONArray().put(new JSONObject().put("slug", "overlap")
                .put("name", "Overlap GP").put("sessions", ss))).get(0);
        assertEquals(start + 10 * 3600_000L, m.lastEnd());
        assertEquals(start + 10 * 3600_000L, Racing.next(java.util.Collections.singletonList(m), start + 5 * 3600_000L).lastEnd());
    }

    @Test
    public void soonestPrefersLiveThenEarliestStartAndSkipsDateOnly() throws Exception {
        long now = Racing.utc("2027-06-01T12:00:00Z");
        JSONArray aJson = new JSONArray().put(new JSONObject().put("slug", "live").put("name", "Live GP").put("sessions",
                new JSONArray().put(session(now - 30 * 60_000L, now + 30 * 60_000L, "RACE", false))));
        JSONArray bJson = new JSONArray().put(new JSONObject().put("slug", "next").put("name", "Next GP").put("sessions",
                new JSONArray().put(session(now + 60_000L, now + 3600_000L, "FP1", false))));
        JSONArray cJson = new JSONArray().put(new JSONObject().put("slug", "day").put("name", "Day GP").put("sessions",
                new JSONArray().put(session(now - 1000, now + 86_400_000L, "RACE", true))));
        Map<String, List<Racing.Meeting>> all = new LinkedHashMap<>();
        all.put("a", Racing.parse(aJson));
        all.put("b", Racing.parse(bJson));
        all.put("c", Racing.parse(cJson));
        Racing.Next n = Racing.soonest(all, now);
        assertNotNull(n);
        assertEquals("a", n.series);
        assertTrue(n.session.live(now));
        // with live series removed, the earliest non-dateOnly session wins
        all.put("a", Racing.parse(new JSONArray().put(JSONObject.NULL)));
        n = Racing.soonest(all, now);
        assertEquals("b", n.series);
        // only dateOnly sessions -> no bar countdown
        all.remove("b");
        assertNull(Racing.soonest(all, now));
        // null rows in the map do not crash? Racing.next handles empty list; parse never yields null elements
    }

    @Test
    public void timeFormattingAndZoneFallbackObeyTheirDomains() {
        Random rng = new Random(0x71A3);
        for (int i = 0; i < 100; i++) {
            long ms = rng.nextLong() % (500L * 86_400_000L);
            String c = Racing.clock(ms);
            assertTrue(c, c.matches("(\\d+d )?\\d{2}:\\d{2}:\\d{2}"));
            long nonNeg = Math.max(0, ms / 1000);
            long d = nonNeg / 86400;
            String want = (d > 0 ? d + "d " : "") + String.format(java.util.Locale.ROOT, "%02d:%02d:%02d",
                    nonNeg / 3600 % 24, nonNeg / 60 % 60, nonNeg % 60);
            assertEquals(want, c);
        }
        assertEquals(TimeZone.getDefault().getID(), Racing.zone(null).getID());
        assertEquals(TimeZone.getDefault().getID(), Racing.zone("Not/AZone").getID());
        assertEquals("Asia/Bangkok", Racing.zone("Asia/Bangkok").getID());
        assertEquals("bangkok", Racing.zoneLabel(TimeZone.getTimeZone("Asia/Bangkok")));
        assertEquals("UTC", Racing.zoneLabel(TimeZone.getTimeZone("UTC")).toUpperCase(java.util.Locale.ROOT));
        // iso/utc round-trip at second precision
        long t = Racing.utc("2027-11-21T20:00:00-08:00");
        assertEquals(t, Racing.utc(Racing.iso(t)));
        assertEquals(0, t % 1000);
        assertEquals(-1, Racing.utc("2027-11-21T20:00:00+99:99"));
    }
}
