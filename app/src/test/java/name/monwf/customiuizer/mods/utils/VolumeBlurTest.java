package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class VolumeBlurTest {
    @Test
    public void independentDefaults() {
        assertNull(VolumeBlur.ratio(false, 0, 80));
        assertEquals(.8f, VolumeBlur.ratio(true, 20, 80), .001f);
        assertEquals(.2f, VolumeBlur.ratio(false, 20, 0), .001f);
        assertNull(VolumeBlur.ratio(true, 20, 0));
    }

    @Test
    public void clampsUpperBoundAndLeavesNonPositiveAtDefault() {
        assertEquals(1f, VolumeBlur.ratio(true, 20, 140), .001f);
        assertNull(VolumeBlur.ratio(false, -1, 80));
        assertNull(VolumeBlur.ratio(true, 80, -1));
    }
}
