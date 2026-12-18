package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CollapseRuleTest {
    @Test
    public void onceOnly() {
        assertFalse(CollapseRule.tile(0, "wifi"));
        assertFalse(CollapseRule.tile(2, "edit"));
        assertTrue(CollapseRule.tile(1, "torch"));
        assertTrue(CollapseRule.stop(true, false, false));
        assertFalse(CollapseRule.stop(true, true, false));
        assertFalse(CollapseRule.stop(true, false, true));
    }

    @Test
    public void rejectsMissingOrUnavailableInteractions() {
        assertFalse(CollapseRule.tile(0, "torch"));
        assertFalse(CollapseRule.tile(2, null));
        assertFalse(CollapseRule.tile(2, " "));
        assertTrue(CollapseRule.tile(2, "wifi"));
        assertFalse(CollapseRule.stop(false, false, false));
        assertFalse(CollapseRule.stop(false, true, false));
    }
}
