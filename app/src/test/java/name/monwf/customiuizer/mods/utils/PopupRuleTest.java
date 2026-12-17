package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PopupRuleTest {
    @Test
    public void denyWins() {
        assertTrue(PopupRule.expand(2, false));
        assertTrue(PopupRule.expand(3, true));
        assertFalse(PopupRule.expand(1, true));
        assertEquals("DENY", PopupRule.swipe(true, true, true));
        assertEquals("NATIVE", PopupRule.swipe(true, false, false));
        assertEquals("ALLOW", PopupRule.swipe(true, false, true));
    }

    @Test
    public void expansionKeepsTheOriginalListDirection() {
        assertFalse(PopupRule.expand(2, true));
        assertFalse(PopupRule.expand(3, false));
        assertFalse(PopupRule.expand(0, false));
        assertFalse(PopupRule.expand(4, true));
    }

    @Test
    public void disabledSwipeLeavesTheNativeDecisionAlone() {
        assertEquals("NATIVE", PopupRule.swipe(false, true, true));
        assertEquals("NATIVE", PopupRule.swipe(false, false, true));
        assertEquals("DENY", PopupRule.swipe(true, true, false));
    }

    @Test
    public void selectedRowStaysSystemExpandedAfterRendererCollapse() {
        assertTrue(PopupRule.systemExpand(3, true, false, false));
        assertTrue(PopupRule.systemExpand(2, false, false, false));
        assertFalse(PopupRule.systemExpand(3, false, false, false));
        assertFalse(PopupRule.systemExpand(2, true, false, false));
        assertFalse(PopupRule.systemExpand(1, true, false, false));
        assertFalse(PopupRule.systemExpand(3, true, true, false));
        assertFalse(PopupRule.systemExpand(3, true, false, true));
    }

    @Test
    public void heldSystemExpansionIsReleasedBeforeHeadsUpExpandClick() {
        assertTrue(PopupRule.releaseHeldSystemExpansion(3, true, true, false));
        assertTrue(PopupRule.releaseHeldSystemExpansion(2, false, true, false));
        assertFalse(PopupRule.releaseHeldSystemExpansion(3, true, true, true));
        assertFalse(PopupRule.releaseHeldSystemExpansion(3, true, false, false));
        assertFalse(PopupRule.releaseHeldSystemExpansion(3, false, true, false));
        assertFalse(PopupRule.releaseHeldSystemExpansion(2, true, true, false));
        assertFalse(PopupRule.releaseHeldSystemExpansion(1, true, true, false));
    }
}
