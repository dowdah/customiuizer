package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BackAreaTest {
    @Test
    public void rotationAndNativeBase() {
        assertEquals(36, BackArea.width(24, 150));
        assertEquals(24, BackArea.width(24, 100));
        assertEquals(1800, BackArea.height(1080, 2400, 0, 75));
        assertEquals(810, BackArea.height(1080, 2400, 1, 75));
    }

    @Test
    public void coversReverseRotationsAndRanges() {
        assertEquals(1800, BackArea.height(1080, 2400, 2, 75));
        assertEquals(810, BackArea.height(1080, 2400, 3, 75));
        assertEquals(480, BackArea.height(1080, 2400, 0, 20));
        assertEquals(216, BackArea.height(1080, 2400, 1, 20));
        assertEquals(2280, BackArea.height(1080, 2400, 2, 95));
        assertEquals(1026, BackArea.height(1080, 2400, 3, 95));
        assertEquals(96, BackArea.width(24, 400));
    }
}
