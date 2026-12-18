package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OverviewStyleTest {
    @Test
    public void restoreAfterCancel() {
        assertNull(OverviewStyle.blur(100, true));
        assertEquals(0f, OverviewStyle.blur(0, true), 0f);
        assertEquals(.5f, OverviewStyle.blur(50, true), 0f);
        assertNull(OverviewStyle.blur(50, false));
        assertFalse(OverviewStyle.hide(true, false));
        assertTrue(OverviewStyle.hide(true, true));
    }

    @Test
    public void disabledAndDefaultPercentagesPassThrough() {
        assertNull(OverviewStyle.blur(100, false));
        assertNull(OverviewStyle.blur(120, true));
        assertEquals(0f, OverviewStyle.blur(-5, true), 0f);
        assertEquals(.99f, OverviewStyle.blur(99, true), 0f);
        assertFalse(OverviewStyle.hide(false, true));
        assertFalse(OverviewStyle.hide(false, false));
    }
}
