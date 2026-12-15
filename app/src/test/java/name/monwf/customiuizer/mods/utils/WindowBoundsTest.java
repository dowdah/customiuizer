package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class WindowBoundsTest {
    @Test
    public void retainsTheLogicalWindowSizeAndVisualOriginFromMiui() {
        WindowBounds saved = new WindowBounds(238, 612, 1678, 2916);
        assertEquals(saved, WindowBounds.decode(saved.encode()));
    }

    @Test
    public void rejectsInvalidRecords() {
        assertNull(WindowBounds.decode("2,1,1,5"));
        assertNull(WindowBounds.decode("2,x,3,5"));
        assertNull(WindowBounds.decode(null));
    }
}
