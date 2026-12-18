package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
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

    @Test
    public void suppressedRequestsRedirectToHomeBaselineInsteadOfBeingDropped() {
        float home = 1.0f;
        float app = 1.14f;
        float recent = 1.06f;
        // Desktop-only and both-on: app/recent zoom-ins resolve to the HOME baseline.
        assertEquals(home, WallpaperZoom.targetZoom(true, false, false, app, home), 0f);
        assertEquals(home, WallpaperZoom.targetZoom(true, true, false, app, home), 0f);
        assertEquals(home, WallpaperZoom.targetZoom(true, true, true, recent, home), 0f);
        // HOME initial/restore requests still execute with the normal baseline even with both on.
        assertEquals(home, WallpaperZoom.targetZoom(true, true, false, home, home), 0f);
        // Recents-only: desktop/app zoom stays native, only the overview request is redirected.
        assertEquals(app, WallpaperZoom.targetZoom(false, true, false, app, home), 0f);
        assertEquals(home, WallpaperZoom.targetZoom(false, true, true, recent, home), 0f);
        // All disabled: untouched.
        assertEquals(app, WallpaperZoom.targetZoom(false, false, true, app, home), 0f);
        assertEquals(recent, WallpaperZoom.targetZoom(false, false, true, recent, home), 0f);
    }
}
