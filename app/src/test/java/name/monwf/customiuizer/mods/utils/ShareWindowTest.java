package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ShareWindowTest {
    @Test
    public void respectUserChoice() {
        assertTrue(ShareWindow.allow(true, true, true, false, true));
        assertTrue(ShareWindow.allow(true, false, false, false, true));
        assertFalse(ShareWindow.allow(true, true, false, false, true));
        assertFalse(ShareWindow.allow(true, false, false, true, true));
        assertFalse(ShareWindow.allow(true, true, true, false, false));
    }

    @Test
    public void disabledAndBlacklistedTargetsNeverTakeOver() {
        assertFalse(ShareWindow.allow(false, false, false, false, true));
        assertFalse(ShareWindow.allow(false, true, true, false, true));
        assertFalse(ShareWindow.allow(true, false, true, false, true));
        assertTrue(ShareWindow.allow(true, true, true, false, true));
    }
}
