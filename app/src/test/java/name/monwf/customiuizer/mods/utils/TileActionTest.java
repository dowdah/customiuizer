package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TileActionTest {
    @Test
    public void honorHapticSetting() {
        assertEquals(0, TileAction.haptic(2, 1, false, false));
        assertEquals(2, TileAction.haptic(2, 1, false, true));
        assertEquals(3, TileAction.haptic(3, 2, true, false));
        assertEquals(0, TileAction.haptic(3, 0, true, true));
    }

    @Test
    public void unavailableAndDefaultModesStaySilent() {
        assertEquals(0, TileAction.haptic(2, 0, true, false));
        assertEquals(0, TileAction.haptic(1, 1, true, true));
        assertEquals(0, TileAction.haptic(4, 2, true, true));
        assertEquals(2, TileAction.haptic(2, 2, true, false));
        assertEquals(3, TileAction.haptic(3, 1, false, true));
    }
}
