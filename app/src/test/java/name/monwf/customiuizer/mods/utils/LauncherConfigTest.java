package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LauncherConfigTest {
    @Test
    public void onlyExpectedConfig() {
        assertFalse(LauncherConfig.accept(false, "privacy_change", 0));
        assertTrue(LauncherConfig.accept(true, "privacy", 0));
        assertFalse(LauncherConfig.accept(true, "other", 0));
        assertFalse(LauncherConfig.accept(true, "privacy_change", -1));
    }
}
