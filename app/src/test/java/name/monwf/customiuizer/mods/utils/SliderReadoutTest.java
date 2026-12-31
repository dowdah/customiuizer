package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntSupplier;

import org.junit.Test;

public class SliderReadoutTest {
    @Test
    public void progressAndStaleStop() {
        assertEquals(Integer.valueOf(49), SliderReadout.percent(499, 1000));
        assertEquals(Integer.valueOf(100), SliderReadout.percent(1001, 1000));
        assertEquals(Integer.valueOf(0), SliderReadout.percent(-1, 1000));
        assertNull(SliderReadout.percent(1, 0));
        assertFalse(SliderReadout.owns(2, 1));
    }

    @Test
    public void boundsAndCurrentOwner() {
        assertNull(SliderReadout.percent(1, -1));
        assertEquals(Integer.valueOf(50), SliderReadout.percent(500, 1000));
        assertEquals(Integer.valueOf(33), SliderReadout.percent(1, 3));
        assertTrue(SliderReadout.owns(2, 2));
        assertFalse(SliderReadout.owns(0, 0));
        assertFalse(SliderReadout.owns(0, 1));
    }

    @Test
    public void rangeIsResolvedOnlyForAnEnabledActiveReadout() {
        AtomicInteger resolved = new AtomicInteger();
        IntSupplier range = () -> {
            resolved.incrementAndGet();
            return 1023;
        };
        // Hook installation and unrelated BrightnessController callbacks have no visible
        // readout, so they must never initialize/read the Android BrightnessUtils class.
        assertNull(SliderReadout.activePercent(true, false, 500, range));
        assertNull(SliderReadout.activePercent(false, true, 500, range));
        assertNull(SliderReadout.activePercent(true, true, 500, null));
        assertTrue(resolved.get() == 0);
        assertEquals(Integer.valueOf(48), SliderReadout.activePercent(true, true, 500, range));
        assertEquals(1, resolved.get());
        assertEquals(Integer.valueOf(100), SliderReadout.activePercent(true, true, 2000, range));
        assertNull(SliderReadout.activePercent(true, true, 500, () -> 0));
    }

    @Test
    public void marginStartsBelowTheStatusAreaWithoutDoubleInsets() {
        assertEquals(140, SliderReadout.topMargin(0, 3f, 140, 0));
        assertEquals(218, SliderReadout.topMargin(26, 3f, 140, 0));
        assertEquals(150, SliderReadout.topMargin(50, 3f, 140, 140));
        assertEquals(150, SliderReadout.topMargin(51, 3f, 0, 0));
    }
}
