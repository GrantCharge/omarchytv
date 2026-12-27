package com.omarchytv.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Layout → App size: 4 / 5 / 6 / 7 per row, 16:9 banners that always fit their column with a gutter. */
public class AppSizeTest {
    @Test
    public void presetsFitTheirColumns() {
        float gridDp = 960 - 2 * 56;   // 1920x1080 at density 2: screen minus the 56dp side margins
        for (int cols = 4; cols <= 7; cols++) {
            float w = AppAdapter.TILE_W_DP * AppAdapter.scaleFor(1f, cols);
            float h = AppAdapter.TILE_H_DP * AppAdapter.scaleFor(1f, cols);
            assertTrue(cols + " per row fits", w <= gridDp / cols - 12);
            assertEquals(16f / 9f, w / h, 0.01f);
            assertEquals(cols + " per row keeps the Large gutter", 14f, gridDp / cols - w, 0.6f);
        }
        assertEquals(1f, AppAdapter.scaleFor(1f, 4), 0f);          // Large = the v2.8 size
        assertEquals(0.92f * AppAdapter.PRESET[3], AppAdapter.scaleFor(0.92f, 7), 1e-6f);   // tile scale stays a fine adjust
        assertEquals(4, LauncherConfig.APP_SIZES.length);
    }

    /** v2.x home row: App size sets how many 16:9 tiles show at once; more per row = smaller tiles, lower row. */
    @Test
    public void homeRowFollowsAppSize() {
        for (int cols = 4; cols <= 7; cols++) assertEquals(cols, HomeV29.rowCols(cols));
        assertEquals(6, HomeV29.rowCols(0));   // no config yet: the v2.9 row
        assertEquals(4, HomeV29.rowCols(2));
        assertEquals(7, HomeV29.rowCols(12));
        int inner = 1920 - 64 - 56 - 4, gap = 20;   // 1920x1080: margins, window padding, border
        int prevW = Integer.MAX_VALUE;
        for (int cols = 4; cols <= 7; cols++) {
            int w = HomeV29.tileW(inner, gap, cols);
            assertTrue(cols + " tiles fit the row", cols * w + (cols - 1) * gap <= inner);
            assertTrue(cols + " tiles fill the row", (cols + 1) * w + cols * gap > inner);
            assertTrue(cols + " per row is smaller", w < prevW);
            prevW = w;
        }
        assertEquals(282, HomeV29.tileW(inner, gap, 6));   // unchanged v2.9 size at the default
    }

    /** Racing, weather and the PC column fill the row beside the 32+640 term box; the AI panel is gone. */
    @Test
    public void racingSlotFitsBesideTheTermBox() {
        int termRight = HomeV29.HOME_MARGIN + HomeV29.TERM_W;
        assertEquals(672, termRight);
        assertEquals(1200, HomeV29.widgetsWidth(false));
        assertEquals(1200, HomeV29.widgetsWidth(true));
        assertEquals(544, HomeV29.raceColWidth());
        assertEquals(688, HomeV29.widgetsLeft(false));
        assertEquals(688, HomeV29.widgetsLeft(true));
        assertTrue("racing-off row stays right of the term box", HomeV29.widgetsLeft(false) >= termRight + HomeV29.WIDGET_GAP);
        assertTrue("racing-on row stays right of the term box", HomeV29.widgetsLeft(true) >= termRight + HomeV29.WIDGET_GAP);
        int gap = HomeV29.WIDGET_GAP;
        int sum = HomeV29.raceColWidth() + HomeV29.weatherColWidth(true) + HomeV29.sideColWidth(true) + 2 * gap;
        assertEquals("three columns fill the 1200 row", 1200, sum);
        // racing on, PC column off (the TV's home row): racing fits its content and weather takes the rest
        int raceNoPc = HomeV29.raceColWidth(true, true, false, false);
        int weatherNoPc = HomeV29.widgetsWidth(true) - gap - raceNoPc;
        assertEquals("racing fallback covers the longest possible label", HomeV29.RACE_COL_W, raceNoPc);
        assertEquals(398, weatherNoPc);
        assertTrue("weather is wider beside the fit racing widget", weatherNoPc > HomeV29.weatherColWidth(true));
        assertEquals("racing and weather fill the row", HomeV29.widgetsWidth(true), raceNoPc + gap + weatherNoPc);
        // measured shorter rows (e.g. current season) shrink racing further and hand the space to weather
        int fitRace = HomeV29.raceColWidth(true, true, false, 696);
        assertEquals(696, fitRace);
        assertEquals(488, HomeV29.widgetsWidth(true) - gap - fitRace);
        int maxRace = HomeV29.raceColWidth(true, true, false, 2000);
        assertEquals(HomeV29.widgetsWidth(true) - gap - HomeV29.weatherColWidth(true), maxRace);
        assertEquals(HomeV29.weatherColWidth(true), HomeV29.widgetsWidth(true) - gap - maxRace);
        // racing off: weather and the PC column fill the row
        int sumOff = HomeV29.weatherColWidth(false) + HomeV29.sideColWidth(false) + gap;
        assertEquals("weather and PC fill the racing-off row", 1200, sumOff);
        assertEquals("the row ends on screen", HomeV29.HOME_W - HomeV29.HOME_MARGIN, HomeV29.widgetsLeft(false) + sumOff);
        assertTrue("weather still fits a city and condition line", HomeV29.weatherColWidth(true) - 36 >= 246);
        assertEquals(252, HomeV29.sideColWidth(false));
    }

    /** Racing and weather grow into room freed by the PC column or the term box; racing off ignores the term setting. */
    @Test
    public void racingTakesTheFullColumnWhenThereIsRoom() {
        // every panel and the term box on: the base widths, the row 1200 and clear of the term box
        assertEquals(544, HomeV29.raceColWidth(true, true, true, true));
        assertEquals(1200, HomeV29.widgetsWidth(true, true));
        // pc off: racing stays at its content width and weather gets the freed room
        int raceNoPc = HomeV29.raceColWidth(true, true, false, false);
        int weatherNoPc = HomeV29.widgetsWidth(true) - HomeV29.WIDGET_GAP - raceNoPc;
        assertEquals(HomeV29.weatherColWidth(true), 372);
        assertEquals(HomeV29.RACE_COL_W, raceNoPc);
        assertEquals(398, weatherNoPc);
        assertTrue(weatherNoPc > 372);
        // weather off: racing takes the weather room too
        assertEquals(1200 - HomeV29.WIDGET_GAP - HomeV29.sideColWidth(true), HomeV29.raceColWidth(true, false, true, false));
        // no term/radar box: the row grows left and racing takes the extra room with the PC column
        assertEquals(1200 + 120, HomeV29.widgetsWidth(true, false));
        int raceNoTerm = HomeV29.raceColWidth(false, true, true, false);
        int sum = raceNoTerm + HomeV29.weatherColWidth(true) + HomeV29.sideColWidth(true) + 2 * HomeV29.WIDGET_GAP;
        assertEquals(HomeV29.widgetsWidth(true, false), sum);
        // no term/radar box and pc off: racing still fits content, weather takes the whole extra row
        assertEquals(HomeV29.RACE_COL_W, HomeV29.raceColWidth(false, true, false, false));
        int weatherNoTerm = HomeV29.widgetsWidth(true, false) - HomeV29.WIDGET_GAP - HomeV29.RACE_COL_W;
        assertEquals(518, weatherNoTerm);
        // racing off: the term setting changes nothing
        assertEquals(1200, HomeV29.widgetsWidth(false, false));
    }
}
