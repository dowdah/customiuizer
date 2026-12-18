package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TileGridTest {
    @Test
    public void columnsStayAligned() {
        assertEquals(1f, TileGrid.scale(4), 0f);
        assertEquals(54.4f, TileGrid.iconDp(5), .01f);
        assertEquals(57.67f, TileGrid.rowDp(6), .01f);
        assertEquals(1f, TileGrid.scale(0), 0f);
    }

    @Test
    public void onlyFiveAndSixColumnsScale() {
        assertEquals(.8f, TileGrid.scale(5), 0f);
        assertEquals(4f / 6f, TileGrid.scale(6), 0.0001f);
        assertEquals(68f, TileGrid.iconDp(4), 0f);
        assertEquals(86f, TileGrid.rowDp(4), 0f);
        assertEquals(1f, TileGrid.scale(-3), 0f);
        assertEquals(1f, TileGrid.scale(7), 0f);
    }
}
