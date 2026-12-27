package com.omarchytv.home;

import static org.junit.Assert.*;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class RacingTest {

    private static final TimeZone BKK = Racing.zone("Asia/Bangkok");

    private static JSONObject asset() throws Exception {
        File f = new File("src/main/assets/racing_" + Racing.YEAR + ".json");
        return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void parsesEveryOffsetForm() {
        long t = Racing.utc("2026-11-22T04:00:00Z");
        assertEquals(t, Racing.utc("2026-11-21T20:00:00-08:00"));
        assertEquals(t, Racing.utc("2026-11-21T20:00:00-0800"));
        assertEquals(t, Racing.utc("2026-11-22T05:00:00+01:00"));
        assertEquals(-1, Racing.utc("tomorrow"));
        assertEquals("2026-11-22T04:00:00Z", Racing.iso(t));
    }

    @Test
    public void thaiTimeIs24HourAndCrossesMidnight() {
        // Las Vegas: Saturday 20:00 local is Sunday 11:00 in Thailand
        assertEquals("sun 22 nov 11:00", Racing.when(Racing.utc("2026-11-21T20:00:00-08:00"), BKK, Locale.ENGLISH));
        // São Paulo: Sunday 14:00 local is Monday 00:00 in Thailand
        assertEquals("mon 9 nov 00:00", Racing.when(Racing.utc("2026-11-08T17:00:00Z"), BKK, Locale.ENGLISH));
        assertEquals(TimeZone.getDefault().getID(), Racing.zone("Not/AZone").getID());   // 2.15: the TV's own zone
        assertEquals(TimeZone.getDefault().getID(), Racing.zone("").getID());
    }

    @Test
    public void countdownClock() {
        assertEquals("00:00:00", Racing.clock(-5));
        assertEquals("00:01:05", Racing.clock(65_000));
        assertEquals("23:59:59", Racing.clock(86_399_000));
        assertEquals("1d 00:00:00", Racing.clock(86_400_000));
        assertEquals("12d 04:12:09", Racing.clock(((12 * 24 + 4) * 3600 + 12 * 60 + 9) * 1000L));
    }

    @Test
    public void bundledCalendarOnlyShowsWhatIsLeft() throws Exception {
        JSONObject a = asset();
        assertEquals(Racing.YEAR, a.getInt("year"));
        List<Racing.Meeting> f1 = Racing.parse(a.getJSONArray("f1")), mgp = Racing.parse(a.getJSONArray("motogp"));
        assertTrue(f1.size() > 20);
        assertTrue(mgp.size() > 20);
        // Sunday 7 Nov 2027, 19:25 in Thailand: the São Paulo race is still to come, MotoGP rests until Australia
        long now = Racing.utc("2027-11-07T19:25:00+07:00");
        List<Racing.Meeting> f1Left = Racing.upcoming(f1, now), mgpLeft = Racing.upcoming(mgp, now);
        assertEquals("São Paulo GP", f1Left.get(0).name);
        assertEquals(4, f1Left.size());
        assertEquals("Abu Dhabi GP", f1Left.get(3).name);
        assertEquals("Australia GP", mgpLeft.get(0).name);
        assertEquals(2, mgpLeft.size());
        assertEquals("Valencia GP", mgpLeft.get(1).name);
        for (Racing.Meeting m : f1Left) assertEquals("RACE", Racing.race(m).code);
        // the bar counts down to the soonest session: the F1 race in Brazil
        Racing.Next n = Racing.soonest(f1, mgp, now);
        assertNotNull(n);
        assertTrue(n.session.start >= now || n.session.live(now));
        // after Abu Dhabi and Valencia, 2027 is over
        long after = Racing.utc("2027-12-31T00:00:00Z");
        assertTrue(Racing.upcoming(f1, after).isEmpty());
        assertNull(Racing.soonest(f1, mgp, after));
    }

    @Test
    public void bundledSnapshotHasVerifiedImcaAndNascarStartTimes() throws Exception {
        JSONObject a = asset();
        Racing.Meeting daytona = null;
        for (Racing.Meeting m : Racing.parse(a.getJSONArray("imsa"))) if ("daytona".equals(m.slug)) daytona = m;
        assertNotNull(daytona);
        Racing.Session rolex = Racing.race(daytona);
        assertFalse(rolex.dateOnly);
        assertEquals(Racing.utc("2027-01-30T18:40:00Z"), rolex.start);
        assertEquals("sun 31 jan 01:40", Racing.when(rolex.start, BKK, Locale.ENGLISH));

        Racing.Meeting clash = null;
        for (Racing.Meeting m : Racing.parse(a.getJSONArray("nascar"))) if ("5697".equals(m.slug)) clash = m;
        assertNotNull(clash);
        Racing.Session race = Racing.race(clash);
        assertFalse(race.dateOnly);
        assertEquals(Racing.utc("2027-02-14T01:00:00Z"), race.start);
        assertEquals("sun 14 feb 08:00", Racing.when(race.start, BKK, Locale.ENGLISH));

        // Supercars Sydney has no published start time yet: stays date only
        Racing.Meeting sydney = Racing.parse(a.getJSONArray("supercars")).get(0);
        assertEquals("sydney", sydney.slug);
        Racing.Session sr = Racing.race(sydney);
        assertTrue(sr.dateOnly);
        assertEquals(Racing.utc("2027-02-28T00:00:00Z"), sr.start);
        assertEquals("sun 28 feb", Racing.day(sr.start, Locale.ENGLISH));
    }

    @Test
    public void runningSessionWinsTheBar() throws Exception {
        List<Racing.Meeting> f1 = Racing.parse(asset().getJSONArray("f1"));
        Racing.Meeting vegas = null;
        for (Racing.Meeting m : f1) if (m.name.startsWith("Las Vegas")) vegas = m;
        assertNotNull(vegas);
        Racing.Session race = Racing.race(vegas);
        long during = race.start + 10 * 60_000L;
        assertTrue(race.live(during));
        Racing.Next n = Racing.soonest(f1, Racing.parse(new JSONArray()), during);
        assertEquals(race.start, n.session.start);
    }

    @Test
    public void motoGpFeedKeepsMotoGpClassAndDropsCancelled() throws Exception {
        JSONArray events = new JSONArray("[{\"kind\":\"GP\",\"id\":\"x\",\"name\":\"QATAR AIRWAYS GRAND PRIX OF QATAR \",\"broadcasts\":["
                + "{\"type\":\"SESSION\",\"shortname\":\"FP1\",\"name\":\"Free Practice Nr. 1\",\"status\":\"FINISHED\",\"date_start\":\"2026-11-06T14:45:00+0300\",\"date_end\":\"2026-11-06T15:30:00+0300\",\"category\":{\"acronym\":\"MGP\"}},"
                + "{\"type\":\"SESSION\",\"shortname\":\"FP1\",\"name\":\"Free Practice Nr. 1\",\"status\":\"FINISHED\",\"date_start\":\"2026-11-06T13:00:00+0300\",\"date_end\":\"2026-11-06T13:35:00+0300\",\"category\":{\"acronym\":\"MT3\"}},"
                + "{\"type\":\"SESSION\",\"shortname\":\"WUP\",\"name\":\"Warm Up\",\"status\":\"NOT-STARTED\",\"date_start\":\"2026-11-08T12:40:00+0300\",\"date_end\":\"2026-11-08T12:50:00+0300\",\"category\":{\"acronym\":\"MGP\"}},"
                + "{\"type\":\"SESSION\",\"shortname\":\"RAC\",\"name\":\"Grand Prix\",\"status\":\"NOT-STARTED\",\"date_start\":\"2026-11-08T19:00:00+0300\",\"date_end\":\"2026-11-08T19:00:00+0300\",\"category\":{\"acronym\":\"MGP\"}}]},"
                + "{\"kind\":\"GP\",\"id\":\"y\",\"name\":\"RED BULL GRAND PRIX OF AUSTRALIA\",\"broadcasts\":["
                + "{\"type\":\"SESSION\",\"shortname\":\"RAC\",\"name\":\"Grand Prix - Cancelled\",\"status\":\"CANCELLED\",\"date_start\":\"2026-10-25T16:30:00+1100\",\"category\":{\"acronym\":\"MGP\"}}]},"
                + "{\"kind\":\"TEST\",\"id\":\"z\",\"name\":\"VALENCIA TEST\",\"broadcasts\":[]}]");
        List<Racing.Meeting> m = Racing.parse(Racing.parseMotoGp(events));
        assertEquals(1, m.size());
        assertEquals("Qatar GP", m.get(0).name);
        assertEquals(2, m.get(0).sessions.size());
        assertEquals("FP1", m.get(0).sessions.get(0).code);
        assertEquals("RACE", m.get(0).sessions.get(1).code);
        assertEquals(Racing.utc("2026-11-08T16:00:00Z"), m.get(0).sessions.get(1).start);
        assertEquals(0, m.get(0).sessions.get(1).end);   // no length given: counts as 2 h
    }

    @Test
    public void f1PageSessionsAreReadAndDeduplicated() throws Exception {
        String s = "{\\\"session\\\":\\\"r\\\",\\\"shortName\\\":\\\"R\\\",\\\"description\\\":\\\"Race\\\",\\\"startTime\\\":\\\"2026-11-21T20:00:00\\\","
                + "\\\"endTime\\\":\\\"2026-11-21T22:00:00\\\",\\\"gmtOffset\\\":\\\"-08:00\\\",\\\"state\\\":\\\"upcoming\\\",\\\"sessionType\\\":\\\"Race\\\"}";
        String q = "{\\\"session\\\":\\\"q\\\",\\\"shortName\\\":\\\"Q\\\",\\\"description\\\":\\\"Qualifying\\\",\\\"startTime\\\":\\\"2026-11-20T20:00:00\\\","
                + "\\\"endTime\\\":\\\"2026-11-20T21:00:00\\\",\\\"gmtOffset\\\":\\\"-08:00\\\",\\\"state\\\":\\\"upcoming\\\",\\\"sessionType\\\":\\\"Qualifying\\\"}";
        JSONArray a = Racing.parseF1Page("<script>self.__next_f.push([1,\"" + s + "," + q + "," + s + "\"])</script>");
        assertEquals(2, a.length());
        assertEquals("QUALI", a.getJSONObject(0).getString("code"));
        assertEquals("RACE", a.getJSONObject(1).getString("code"));
        assertEquals("2026-11-22T04:00:00Z", a.getJSONObject(1).getString("start"));
    }

    // ---- 2.15 every series: parsers on real answers of the official sources (src/test/resources/racing) ----

    private static String fixture(String name) throws Exception {
        try (java.io.InputStream in = RacingTest.class.getResourceAsStream("/racing/" + name)) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    @Test
    public void motogpApiGivesEachClassItsOwnWeekend() throws Exception {
        org.json.JSONArray ev = new org.json.JSONArray(fixture("motogp-event.json"));
        for (String cls : new String[]{"MGP", "MT2", "MT3"}) {
            org.json.JSONArray a = Racing.parseMotoGp(ev, cls);
            assertEquals(cls, 1, a.length());
            org.json.JSONArray ss = a.getJSONObject(0).getJSONArray("sessions");
            assertTrue(cls, ss.length() >= 3);
            assertEquals(cls, "RACE", ss.getJSONObject(ss.length() - 1).getString("code"));
        }
        assertNotEquals(Racing.parseMotoGp(ev, "MGP").toString(), Racing.parseMotoGp(ev, "MT3").toString());
    }

    @Test
    public void nascarKeepsPracticeQualifyingAndRaceOnly() throws Exception {
        org.json.JSONObject d = new org.json.JSONObject(fixture("nascar.json"));
        for (String k : new String[]{"series_1", "series_2", "series_3"}) {
            org.json.JSONArray a = Racing.parseNascar(d.getJSONArray(k));
            assertEquals(k, 2, a.length());
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONArray ss = a.getJSONObject(i).getJSONArray("sessions");
                for (int j = 0; j < ss.length(); j++) {
                    assertTrue(ss.getJSONObject(j).getString("code").matches("P\\d|QUALI|RACE"));
                    assertFalse(ss.getJSONObject(j).optBoolean("dateOnly", false));   // live feed gives real UTC times
                }
                assertEquals("RACE", ss.getJSONObject(ss.length() - 1).getString("code"));
                assertFalse(a.getJSONObject(i).getString("name").isEmpty());
            }
        }
        java.util.List<Racing.Meeting> m = Racing.parse(Racing.parseNascar(d.getJSONArray("series_1")));
        assertEquals("Homestead-Miami Speedway", m.get(m.size() - 1).name);
    }

    @Test
    public void wecRoundsFromTheOfficialSite() throws Exception {
        org.json.JSONArray a = Racing.parseWecPage(fixture("wec.html"));
        assertEquals(9, a.length());
        assertEquals("Qatar 1812km", a.getJSONObject(0).getString("name"));
        assertEquals("24 Hours of Le Mans", a.getJSONObject(4).getString("name"));
        assertEquals("6 Hours of Spa Francorchamps", Racing.wecName("totalenergies-6-hours-of-spa-francorchamps-2027"));
        assertEquals("FP1", a.getJSONObject(0).getJSONArray("sessions").getJSONObject(0).getString("code"));
    }

    @Test
    public void everySeriesHasALabelAndUnknownOnesAreRefused() {
        assertEquals(7, Racing.SERIES.length);
        // 2.16: flagship classes only
        for (String gone : new String[]{"moto2", "moto3", "nascar2", "truck", "fe"}) assertFalse(Racing.known(gone));
        for (String[] s : Racing.SERIES) assertTrue(Racing.known(s[0]) && !Racing.label(s[0]).isEmpty());
        assertFalse(Racing.known("drag-racing"));
        assertEquals("NASCAR Cup", Racing.label("nascar"));
    }

    @Test
    public void racingLabelsShortenWecAndNameTheF1TestLocation() {
        assertEquals("Qatar", HomeV29.shortName(new Racing.Meeting("qatar-1812km-2027", "Qatar 1812km", java.util.Collections.emptyList())));
        assertEquals("Qatar", HomeV29.shortName(new Racing.Meeting("qatar", "Qatar 1812 km", java.util.Collections.emptyList())));
        assertEquals("6 Hours of Imola", HomeV29.shortName(new Racing.Meeting("imola", "6 Hours of Imola", java.util.Collections.emptyList())));
        assertEquals("24 Hours of Le Mans", HomeV29.shortName(new Racing.Meeting("le-mans", "24 Hours of Le Mans", java.util.Collections.emptyList())));
        assertEquals("Pre-Season Testing - Bahrain",
                HomeV29.shortName(new Racing.Meeting("pre-season-testing", "Pre-Season Testing", java.util.Collections.emptyList())));
        assertEquals("Pre-Season Testing",
                HomeV29.shortName(new Racing.Meeting("other-test", "Testing", java.util.Collections.emptyList())));
        assertEquals("São Paulo", HomeV29.shortName(new Racing.Meeting("sao-paulo", "São Paulo GP", java.util.Collections.emptyList())));
    }
}
