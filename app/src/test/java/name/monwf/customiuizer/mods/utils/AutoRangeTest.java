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

    @Test
    public void unknownPanelStateAndSentinelsDoNotCauseChanges() {
        assertFalse(AutoRange.reset(true, false, -1, 1));
        assertFalse(AutoRange.reset(true, false, 0, 1));
        assertTrue(Float.isInfinite(AutoRange.limit(Float.POSITIVE_INFINITY, .1f, .8f)));
        assertEquals(.2f, Math.min(.2f, AutoRange.limit(.1f, .5f, null)), 0f);
    }

    @Test
    public void onlyActivePanelAndAutoSamplesAreLimited() {
        assertTrue(AutoRange.sample(1, 2, false, .6f, .6f, Float.NaN));
        assertTrue(AutoRange.sample(1, 2, false, .4f, .6f, .4f));
        assertFalse(AutoRange.sample(1, 2, false, .7f, .6f, .4f));
        assertFalse(AutoRange.sample(2, 2, false, .6f, .6f, .4f));
        assertFalse(AutoRange.sample(1, 2, true, .6f, .6f, .4f));
        for (int screen : new int[]{0, 1, 3, 4}) {
            assertFalse(AutoRange.sample(1, screen, false, .6f, .6f, .4f));
        }
    }

    @Test
    public void malformedOrConflictingPercentagesFallBackBeforeConversion() {
        assertTrue(AutoRange.validPercents(0, 100));
        assertTrue(AutoRange.validPercents(null, 0));
        assertTrue(AutoRange.validPercents(98, null));
        assertFalse(AutoRange.validPercents(-1, 30));
        assertFalse(AutoRange.validPercents(99, 100));
        assertFalse(AutoRange.validPercents(25, 101));
        assertFalse(AutoRange.validPercents(70, 40));
    }
}
