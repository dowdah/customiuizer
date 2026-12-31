package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SplitRouteTest {
    @Test
    public void recycledMenuAndUnsupportedTask() {
        assertTrue(SplitRoute.offer(true, true, true));
        assertFalse(SplitRoute.offer(true, false, true));
        assertFalse(SplitRoute.offer(true, true, false));
        assertFalse(SplitRoute.offer(false, true, true));
    }

    @Test
    public void allConditionsRequired() {
        assertFalse(SplitRoute.ADDS_CAPABILITY);
        assertFalse(SplitRoute.offer(false, false, false));
        assertFalse(SplitRoute.offer(true, false, false));
        assertFalse(SplitRoute.offer(false, true, false));
        assertTrue(SplitRoute.offer(true, true, true));
    }

    @Test
    public void staleSmallWindowCallbackUsesOnlyLiveBindingAndFreshCapability() {
        Object task = new Object();
        assertTrue(SplitRoute.bound(true, task, task));
        assertFalse(SplitRoute.bound(false, task, task));
        assertFalse(SplitRoute.bound(true, task, new Object()));
        assertFalse(SplitRoute.bound(true, null, null));
        assertFalse(SplitRoute.bound(true, new String("same"), new String("same")));
    }
}
