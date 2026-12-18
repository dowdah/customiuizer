package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PanelClockTest {
    @Test
    public void neverStyleStatusClock() {
        assertEquals("HH:mm", PanelClock.pattern("ccClock", true, "HH:mm", "MM-dd"));
        assertEquals("MM-dd", PanelClock.pattern("ccDate", false, "", "MM-dd"));
        assertNull(PanelClock.pattern("clock", true, "HH:mm", ""));
        assertNull(PanelClock.pattern("ccClock", true, "", ""));
    }

    @Test
    public void drawerAndMissingFormatsStayNative() {
        assertNull(PanelClock.pattern("drawerDate", true, "HH:mm", "MM-dd"));
        assertNull(PanelClock.pattern("ccClock", false, "HH:mm", "MM-dd"));
        assertNull(PanelClock.pattern("ccClock", true, null, "MM-dd"));
        assertNull(PanelClock.pattern("ccDate", true, "HH:mm", null));
        assertNull(PanelClock.pattern(null, true, "HH:mm", "MM-dd"));
        assertEquals("yyyy年M月d日", PanelClock.pattern("ccDate", false, "", "yyyy年M月d日"));
    }
}
