package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ShortcutRuleTest {
    @Test
    public void routeOneGesture() {
        assertEquals("controls_gesture_double_backtap", ShortcutRule.actionKey("back_double_tap"));
        assertEquals("controls_gesture_triple_backtap", ShortcutRule.actionKey("back_triple_tap"));
        assertEquals("controls_powerdt", ShortcutRule.actionKey("power_double_tap"));
        assertNull(ShortcutRule.actionKey("other"));
        assertEquals(1000, ShortcutRule.torchDelay(500, false));
        assertEquals(2000, ShortcutRule.torchDelay(500, true));
    }

    @Test
    public void unknownGesturesStayNative() {
        assertNull(ShortcutRule.actionKey(null));
        assertNull(ShortcutRule.actionKey(""));
        assertNull(ShortcutRule.actionKey("back_single_tap"));
        assertEquals(500, ShortcutRule.torchDelay(0, false));
        assertEquals(500, ShortcutRule.torchDelay(0, true));
        assertEquals(850, ShortcutRule.torchDelay(350, false));
        assertEquals(3650, ShortcutRule.torchDelay(1050, true));
    }
}
