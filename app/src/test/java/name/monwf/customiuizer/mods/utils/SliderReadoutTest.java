package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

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
}
