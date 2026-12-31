package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class WorkspaceSpacingTest {
    @Test
    public void zeroIsNotMinusTwentyOne() {
        assertNull(WorkspaceSpacing.dp(0));
        assertEquals(Integer.valueOf(-20), WorkspaceSpacing.dp(1));
        assertEquals(Integer.valueOf(0), WorkspaceSpacing.dp(21));
        assertEquals(Integer.valueOf(20), WorkspaceSpacing.dp(41));
    }

    @Test
    public void higherStoredValuesStayPositive() {
        assertEquals(Integer.valueOf(7), WorkspaceSpacing.dp(28));
        assertEquals(Integer.valueOf(60), WorkspaceSpacing.dp(81));
        assertEquals(Integer.valueOf(-22), WorkspaceSpacing.dp(-1));
    }

    @Test
    public void horizontalSizeIsAbsoluteAndSymmetric() {
        assertNull(WorkspaceSpacing.grid(1440, 4, 0, 3.5f));
        assertEquals(new WorkspaceSpacing.Grid(367, -14), WorkspaceSpacing.grid(1440, 4, 17, 3.5f));
        assertEquals(new WorkspaceSpacing.Grid(360, 0), WorkspaceSpacing.grid(1440, 4, 21, 3.5f));
        assertEquals(new WorkspaceSpacing.Grid(353, 14), WorkspaceSpacing.grid(1440, 4, 25, 3.5f));
        var odd = WorkspaceSpacing.grid(1443, 5, 25, 3.5f);
        assertEquals(1443, 2 * odd.side() + odd.cell() * 5);
        assertNull(WorkspaceSpacing.grid(128, 4, 41, 4f));
        assertNull(WorkspaceSpacing.grid(1440, 0, 21, 3.5f));
        assertNull(WorkspaceSpacing.grid(1440, 4, 99, 3.5f));
        assertNull(WorkspaceSpacing.grid(1440, 4, 21, Float.NaN));
    }

    @Test
    public void widgetMarginsPreserveHeightAndRejectInvalidGeometry() {
        long spec = (630L << 32) | 332L;
        assertEquals(spec, WorkspaceSpacing.widget(spec, 0, 3.5f));
        assertEquals(spec, WorkspaceSpacing.widget(spec, 21, 3.5f));
        assertEquals((602L << 32) | 332L, WorkspaceSpacing.widget(spec, 25, 3.5f));
        assertEquals((658L << 32) | 332L, WorkspaceSpacing.widget(spec, 17, 3.5f));
        assertEquals(spec, WorkspaceSpacing.widget(spec, 42, 3.5f));
        assertEquals(-1L, WorkspaceSpacing.widget(-1L, 17, 3.5f));
        long tiny = (36L << 32) | 72L;
        assertEquals(tiny, WorkspaceSpacing.widget(tiny, 41, 3.5f));
    }

    @Test
    public void wrapOnlyActualWorkspaceEdgesAndKeepNativeExclusions() {
        assertEquals(3, WorkspaceSpacing.page(0, 0, -1, 4, 0, 3, 1, false));
        assertEquals(0, WorkspaceSpacing.page(3, 3, 1, 4, 0, 3, 1, false));
        assertEquals(1, WorkspaceSpacing.page(0, 1, 1, 4, 0, 3, 1, false));
        assertEquals(0, WorkspaceSpacing.page(0, 0, 0, 4, 0, 3, 1, false));
        assertEquals(0, WorkspaceSpacing.page(0, 0, -1, 1, 0, 0, 1, false));
        assertEquals(0, WorkspaceSpacing.page(0, 0, -1, 4, 0, 3, 1, true));
        assertEquals(0, WorkspaceSpacing.page(0, 0, -1, 4, 0, 2, 1, false));
        assertEquals(0, WorkspaceSpacing.page(0, 0, -1, 4, 0, 3, 2, false));
    }

    @Test
    public void scrollAndEditOnlyDots() {
        assertEquals(false, WorkspaceSpacing.dots(false, false, false));
        assertEquals(true, WorkspaceSpacing.dots(false, true, false));
        assertEquals(false, WorkspaceSpacing.dots(false, true, true));
        assertEquals(true, WorkspaceSpacing.dots(true, false, true));
        assertEquals(true, WorkspaceSpacing.dots(true, false, false));
    }

    @Test
    public void cancelledOrShortDragNeverWraps() {
        assertEquals(0, WorkspaceSpacing.direction(3, 920, 1440, false));
        assertEquals(0, WorkspaceSpacing.direction(4, 80, 1440, false));
        assertEquals(0, WorkspaceSpacing.direction(4, Float.NaN, 1440, false));
        assertEquals(1, WorkspaceSpacing.direction(4, -950, 1440, false));
        assertEquals(-1, WorkspaceSpacing.direction(4, 950, 1440, false));
        assertEquals(1, WorkspaceSpacing.direction(1, 0, 1440, true));
        assertEquals(-1, WorkspaceSpacing.direction(2, 0, 1440, true));
    }
}
