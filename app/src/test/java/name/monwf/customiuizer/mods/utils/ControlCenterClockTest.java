package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import org.junit.Test;

public class ControlCenterClockTest {
    @Test
    public void onlyClockTweakAddsHeaderClockAndNineKeepsNativeSize() {
        assertTrue(ControlCenterClock.needsHeaderClock(true));
        assertFalse(ControlCenterClock.needsHeaderClock(false));
        assertEquals(168f, ControlCenterClock.fontSizePx(9, 168f, 3.5f), 0f);
        assertEquals(49f, ControlCenterClock.fontSizePx(14, 168f, 3.5f), 0f);
        assertEquals(280f, ControlCenterClock.fontSizePx(80, 168f, 3.5f), 0f);
    }

    @Test
    public void verticalOffsetMovesClockButKeepsGap() {
        assertEquals(42, ControlCenterClock.verticalGapPx(10, 3.5f));
        assertEquals(25, ControlCenterClock.verticalGapPx(15, 3.5f));
        assertEquals(7, ControlCenterClock.verticalGapPx(20, 3.5f));
        assertEquals(77, ControlCenterClock.verticalGapPx(0, 3.5f));
        assertEquals(0, ControlCenterClock.verticalGapPx(30, 3.5f));
        assertEquals(185, ControlCenterClock.top(266, 56, 15, 3.5f));
        assertEquals(282, ControlCenterClock.top(363, 56, 15, 3.5f));
        assertEquals(0, ControlCenterClock.top(40, 56, 15, 3.5f));
    }

    @Test
    public void centerAndStartPlacementStayInsideHeader() {
        assertEquals(625, ControlCenterClock.x(true, 1440, 190, 119));
        assertEquals(119, ControlCenterClock.x(false, 1440, 190, 119));
        assertEquals(5, ControlCenterClock.x(true, 200, 190, 119));
        assertEquals(10, ControlCenterClock.x(false, 200, 190, 119));
    }

    @Test
    public void centeredClockStaysAboveCarrierBand() {
        assertEquals(166, ControlCenterClock.centeredTop(402, 57, 15, 3.5f));
        assertEquals(38, ControlCenterClock.centeredTop(402, 168, 10, 3.5f));
        assertEquals(114, ControlCenterClock.centeredTop(402, 57, 0, 3.5f));
        assertEquals(184, ControlCenterClock.centeredTop(402, 57, 20, 3.5f));
    }

    @Test
    public void customPatternShowsRequestedSecondsAndRejectsInvalidPattern() {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        calendar.clear();
        calendar.set(2026, Calendar.DECEMBER, 18, 7, 38, 23);
        long now = calendar.getTimeInMillis();
        TimeZone utc = TimeZone.getTimeZone("UTC");
        assertEquals("07:38:23", ControlCenterClock.formatCustom("HH:mm:ss", now, utc, Locale.US));
        assertEquals("7:38", ControlCenterClock.formatCustom("h:mm", now, utc, Locale.US));
        assertEquals("2026/12/18", ControlCenterClock.formatCustom("yyyy/MM/dd", now, utc, Locale.US));
        assertEquals(null, ControlCenterClock.formatCustom("", now, utc, Locale.US));
        assertEquals(null, ControlCenterClock.formatCustom(null, now, utc, Locale.US));
        assertEquals(null, ControlCenterClock.formatCustom("HH:mm:ss '", now, utc, Locale.US));
    }
}
