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
}
