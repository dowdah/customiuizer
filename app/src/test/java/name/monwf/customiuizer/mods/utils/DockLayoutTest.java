package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class DockLayoutTest {
    @Test
    public void keepLargerNativeLimit() {
        assertEquals(7, DockLayout.limit(5, true));
        assertEquals(8, DockLayout.limit(8, true));
        assertEquals(5, DockLayout.limit(5, false));
        assertNull(DockLayout.height(60));
        assertEquals(Integer.valueOf(80), DockLayout.height(80));
    }

    @Test
    public void heightDefaultAndBounds() {
        assertNull(DockLayout.height(0));
        assertNull(DockLayout.height(58));
        assertEquals(Integer.valueOf(62), DockLayout.height(62));
        assertEquals(Integer.valueOf(120), DockLayout.height(120));
        assertEquals(7, DockLayout.limit(4, true));
        assertEquals(10, DockLayout.limit(10, false));
    }
}
