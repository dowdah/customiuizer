package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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
}
