package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WindowHistoryTest {
    @Test
    public void userOrientationAndIntent() {
        assertNotEquals(WindowHistory.key(0, "a", true), WindowHistory.key(999, "a", true));
        assertNotEquals(WindowHistory.key(0, "a", false), WindowHistory.key(0, "a", true));
        assertFalse(WindowHistory.restore(true, true, false, true));
        assertFalse(WindowHistory.restore(true, false, true, true));
        assertTrue(WindowHistory.restore(true, false, false, true));
        assertNull(WindowBounds.decode("1,2,1,5"));
    }

    @Test
    public void disabledAndIneligibleNeverRestoreOrCollide() {
        assertNotEquals(WindowHistory.key(0, "a|landscape", false), WindowHistory.key(0, "a", true));
        assertNotEquals(WindowHistory.key(0, "a", true), WindowHistory.key(0, "a|x", false));
        assertFalse(WindowHistory.restore(false, false, false, true));
        assertFalse(WindowHistory.restore(true, false, false, false));
        assertTrue(WindowHistory.restore(true, false, false, true));
    }

    @Test
    public void onlyVerifiedDirectProcessRequests() {
        assertTrue(WindowHistory.direct(-1, 10400, 10400, false, false));
        assertTrue(WindowHistory.direct(10400, 10400, 10400, false, false));
        assertFalse(WindowHistory.direct(-1, 10400, 10401, false, false));
        assertFalse(WindowHistory.direct(10401, 10400, 10400, false, false));
        assertFalse(WindowHistory.direct(-1, -1, -1, false, false));
        assertFalse(WindowHistory.direct(-1, 10400, 10400, true, false));
        assertFalse(WindowHistory.direct(-1, 10400, 10400, false, true));
    }

    @Test
    public void recentsAndNotificationAreNotDesktopIconClicks() {
        String main = "android.intent.action.MAIN";
        assertTrue(WindowHistory.desktop("com.miui.home", main, true, true));
        assertFalse(WindowHistory.desktop("com.miui.home", main, false, true));
        assertFalse(WindowHistory.desktop("com.miui.home", main, true, false));
        assertFalse(WindowHistory.desktop("com.android.systemui", main, true, true));
        assertFalse(WindowHistory.desktop("com.miui.home", "android.intent.action.VIEW", true, true));
    }

    @Test
    public void splitAndUserChangesCannotReplaceTheLastOrdinaryMode() {
        assertTrue(WindowHistory.trackable(0, 0, 0, 0, 1, false));
        assertTrue(WindowHistory.trackable(0, 0, 0, 0, 5, false));
        assertFalse(WindowHistory.trackable(0, 0, 0, 0, 1, true));
        assertFalse(WindowHistory.trackable(0, 0, 0, 0, 6, false));
        assertFalse(WindowHistory.trackable(0, 0, 0, 0, 2, false));
        assertFalse(WindowHistory.trackable(0, 999, 0, 0, 5, false));
        assertFalse(WindowHistory.trackable(0, 0, 999, 0, 5, false));
        assertFalse(WindowHistory.trackable(0, 0, 0, 1, 5, false));
        assertFalse(WindowHistory.trackable(-1, -1, -1, 0, 5, false));
    }
}
