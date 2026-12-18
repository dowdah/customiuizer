package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VolumeKeyTest {
    @Test
    public void noStolenPress() {
        assertEquals(-1, VolumeKey.cursor(true, false, true, false));
        assertEquals(1, VolumeKey.cursor(true, true, true, false));
        assertEquals(0, VolumeKey.cursor(false, false, true, true));
        assertFalse(VolumeKey.media(true, true, false, 87));
        assertFalse(VolumeKey.media(false, true, true, 87));
        assertFalse(VolumeKey.media(false, true, false, 0));
        assertTrue(VolumeKey.media(false, true, false, 87));
    }

    @Test
    public void reverseAndHiddenCursorStayPassthrough() {
        assertEquals(1, VolumeKey.cursor(false, false, true, false));
        assertEquals(-1, VolumeKey.cursor(false, true, true, false));
        assertEquals(0, VolumeKey.cursor(true, false, false, false));
        assertEquals(0, VolumeKey.cursor(false, true, false, false));
        assertFalse(VolumeKey.media(false, false, false, 85));
        assertTrue(VolumeKey.media(false, true, false, 85));
        assertTrue(VolumeKey.media(false, true, false, 88));
    }
}
