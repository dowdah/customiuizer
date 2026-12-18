package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WallpaperZoomTest {
    @Test
    public void onlyRequestedStates() {
        assertFalse(WallpaperZoom.suppress(false, true, false));
        assertTrue(WallpaperZoom.suppress(false, true, true));
        assertTrue(WallpaperZoom.suppress(true, false, false));
        assertTrue(WallpaperZoom.suppress(true, false, true));
        assertFalse(WallpaperZoom.suppress(false, false, true));
    }

    @Test
    public void desktopSwitchIsGlobal() {
        assertTrue(WallpaperZoom.suppress(true, true, false));
        assertTrue(WallpaperZoom.suppress(true, true, true));
        assertFalse(WallpaperZoom.suppress(false, false, false));
    }
}
