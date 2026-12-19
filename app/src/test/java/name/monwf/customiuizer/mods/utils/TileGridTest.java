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

    @Test
    public void gridUnitsKeepNativeComponentsAndScaleOnlySingleTiles() {
        assertEquals(12, TileGrid.totalSpanCount(6));
        assertEquals(20, TileGrid.totalSpanCount(5));
        assertEquals(4, TileGrid.totalSpanCount(4));
        assertEquals(2, TileGrid.singleTileSpan(6));
        assertEquals(4, TileGrid.singleTileSpan(5));
        assertEquals(1, TileGrid.singleTileSpan(4));
        assertEquals(2, TileGrid.effectiveSpan(6, TileGrid.ITEM_TYPE_QS_TILE, 1));
        assertEquals(4, TileGrid.effectiveSpan(5, TileGrid.ITEM_TYPE_QS_TILE, 1));
        assertEquals(1, TileGrid.effectiveSpan(4, TileGrid.ITEM_TYPE_QS_TILE, 1));
    }

    @Test
    public void cardsMediaAndSlidersPreserveNativeFractions() {
        // Six columns use 12 grid units: half-width cards/media=6, sliders=3, full-width=12.
        assertEquals(6, TileGrid.effectiveSpan(6, 2273, 2));
        assertEquals(3, TileGrid.effectiveSpan(6, 0, 1));
        assertEquals(12, TileGrid.effectiveSpan(6, 0, 4));
        assertEquals(12, 2 * TileGrid.effectiveSpan(6, 2273, 2));
        assertEquals(12, TileGrid.effectiveSpan(6, 0, 2)
                + 2 * TileGrid.effectiveSpan(6, 0, 1));
        assertEquals(12, 6 * TileGrid.effectiveSpan(6, TileGrid.ITEM_TYPE_QS_TILE, 1));
        // Five columns use 20 grid units, so the same native fractions stay integral.
        assertEquals(10, TileGrid.effectiveSpan(5, 2273, 2));
        assertEquals(5, TileGrid.effectiveSpan(5, 0, 1));
        assertEquals(20, TileGrid.effectiveSpan(5, 0, 4));
        assertEquals(20, TileGrid.effectiveSpan(5, 0, 2)
                + 2 * TileGrid.effectiveSpan(5, 0, 1));
        assertEquals(20, 5 * TileGrid.effectiveSpan(5, TileGrid.ITEM_TYPE_QS_TILE, 1));
    }
}
