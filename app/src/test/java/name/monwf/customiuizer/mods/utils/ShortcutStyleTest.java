package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class ShortcutStyleTest {
    @Test
    public void keepUserAndAreaScale() {
        assertEquals(1f, ShortcutStyle.scale(45), 0f);
        assertEquals(1.2f, ShortcutStyle.scale(144), .001f);
        assertEquals("launcher_renameapps_list:p|A|999", ShortcutStyle.key("p", "A", 999));
        assertNotEquals(ShortcutStyle.key("p", "A", 0), ShortcutStyle.key("p", "A", 999));
    }

    @Test
    public void scaleOnlyChangesNonDefaultPositiveValues() {
        assertEquals(1f, ShortcutStyle.scale(100), 0f);
        assertEquals(1.4142135f, ShortcutStyle.scale(200), .001f);
        assertEquals(.70710677f, ShortcutStyle.scale(50), .001f);
        assertEquals(1f, ShortcutStyle.scale(0), 0f);
        assertEquals(1f, ShortcutStyle.scale(-10), 0f);
        assertEquals("launcher_renameapps_list:com.x|.Main|1", ShortcutStyle.key("com.x", ".Main", 1));
    }

    @Test
    public void titleSizeOnlyActivatedAboveNativeDefault() {
        assertEquals(0, ShortcutStyle.titleSizeSp(5));
        assertEquals(0, ShortcutStyle.titleSizeSp(4));
        assertEquals(0, ShortcutStyle.titleSizeSp(0));
        assertEquals(0, ShortcutStyle.titleSizeSp(-1));
        assertEquals(6, ShortcutStyle.titleSizeSp(6));
        assertEquals(9, ShortcutStyle.titleSizeSp(9));
    }
}
