package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AutoRangeTest {
    @Test
    public void preserveSentinelAndOffEdge() {
        assertEquals(.25f, AutoRange.limit(.1f, .25f, null), 0f);
        assertEquals(.75f, AutoRange.limit(.9f, null, .75f), 0f);
        assertEquals(-1f, AutoRange.limit(-1f, .25f, .75f), 0f);
        assertEquals(.4f, AutoRange.limit(.4f, .8f, .2f), 0f);
        assertTrue(AutoRange.reset(true, false, 2, 1));
        assertFalse(AutoRange.reset(true, true, 2, 1));
        assertFalse(AutoRange.reset(true, false, 1, 1));
    }

    @Test
    public void invalidBoundsAndNonOffTransitionsStayNative() {
        assertEquals(.5f, AutoRange.limit(.5f, null, null), 0f);
        assertEquals(.5f, AutoRange.limit(.5f, Float.NaN, .8f), 0f);
        assertEquals(.5f, AutoRange.limit(.5f, .2f, Float.NaN), 0f);
        assertTrue(Float.isNaN(AutoRange.limit(Float.NaN, .2f, .8f)));
        assertEquals(.3f, AutoRange.limit(.2f, .3f, .8f), 0f);
        assertEquals(.8f, AutoRange.limit(.9f, .3f, .8f), 0f);
        assertFalse(AutoRange.reset(false, false, 2, 1));
        assertFalse(AutoRange.reset(true, false, 1, 2));
        assertFalse(AutoRange.reset(true, false, 2, 2));
        assertTrue(AutoRange.reset(true, false, 3, 1));
    }
}
