package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BatteryBarStateTest {
    @Test
    public void priorityAndStop() {
        assertEquals("CHARGE", BatteryBarState.colorRole(15, 15, true, true));
        assertEquals("SAVE", BatteryBarState.colorRole(15, 15, true, false));
        assertEquals("LOW", BatteryBarState.colorRole(15, 15, false, false));
        assertTrue(BatteryBarState.animate(true, true, false, true));
        assertFalse(BatteryBarState.animate(true, true, true, true));
        assertFalse(BatteryBarState.animate(true, true, false, false));
    }

    @Test
    public void normalAndStoppedStates() {
        assertEquals("NORMAL", BatteryBarState.colorRole(60, 15, false, false));
        assertEquals("LOW", BatteryBarState.colorRole(15, 15, false, false));
        assertEquals("CHARGE", BatteryBarState.colorRole(100, 15, true, true));
        assertFalse(BatteryBarState.animate(false, true, false, true));
        assertFalse(BatteryBarState.animate(true, false, false, true));
        assertFalse(BatteryBarState.animate(false, true, true, false));
    }
}
