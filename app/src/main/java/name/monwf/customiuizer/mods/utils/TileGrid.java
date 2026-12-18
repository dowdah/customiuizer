package name.monwf.customiuizer.mods.utils;

/** Geometry factors for control-center grids. Only 5/6 columns change native tile dimensions. */
public final class TileGrid {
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
}
