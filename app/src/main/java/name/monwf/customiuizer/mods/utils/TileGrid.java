package name.monwf.customiuizer.mods.utils;

/** Geometry factors for control-center grids. Only 5/6 columns change native tile dimensions. */
public final class TileGrid {
    private static final int NATIVE_SPAN_COUNT = 4;
    /** QSRecord.ITEM_TYPE_TILE: ordinary single-cell tile (card records use 2273). */
    public static final int ITEM_TYPE_QS_TILE = 8453;

    private TileGrid() {}

    public static float scale(int cols) {
        return cols == 5 || cols == 6 ? 4f / cols : 1f;
    }

    public static float iconDp(int cols) {
        return 68f * scale(cols);
    }

    public static float rowDp(int cols) {
        return 85f * scale(cols) + 1f;
    }

    private static int columns(int cols) {
        return cols == 5 || cols == 6 ? cols : NATIVE_SPAN_COUNT;
    }

    /** GridLayoutManager span count keeping both native 4-column items and requested columns integral. */
    public static int totalSpanCount(int cols) {
        int columns = columns(cols);
        int a = NATIVE_SPAN_COUNT;
        int b = columns;
        while (b != 0) {
            int remainder = a % b;
            a = b;
            b = remainder;
        }
        return NATIVE_SPAN_COUNT / a * columns;
    }

    /** One ordinary single-cell QS tile becomes one of the requested columns. */
    public static int singleTileSpan(int cols) {
        return totalSpanCount(cols) / columns(cols);
    }

    /** Native non-tile components keep their span fraction from the original 4-column grid. */
    public static int preservedComponentSpan(int cols, int nativeSpan) {
        int span = Math.max(1, Math.min(NATIVE_SPAN_COUNT, nativeSpan));
        return span * (totalSpanCount(cols) / NATIVE_SPAN_COUNT);
    }

    public static int effectiveSpan(int cols, boolean normalSingleTile, int nativeSpan) {
        return normalSingleTile ? singleTileSpan(cols) : preservedComponentSpan(cols, nativeSpan);
    }

    public static int effectiveSpan(int cols, int itemType, int nativeSpan) {
        return effectiveSpan(cols, itemType == ITEM_TYPE_QS_TILE, nativeSpan);
    }
}
