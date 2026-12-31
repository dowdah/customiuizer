package name.monwf.customiuizer.mods.utils;

/** Converts the three workspace offset keys into signed dp offsets, null for default 0. */
public final class WorkspaceSpacing {
    private WorkspaceSpacing() {}

    public static Integer dp(int stored) {
        return stored == 0 ? null : stored - 21;
    }

    public record Grid(int cell, int side) {}

    /** Compute from the display, never from a width already adjusted by a previous layout. */
    public static Grid grid(int screenWidth, int columns, int stored, float density) {
        if (!usable(stored, density) || screenWidth <= 0 || columns < 1) return null;
        long available = screenWidth - 2L * Math.round(dp(stored) * density);
        long cell = available / columns;
        if (cell <= 0 || cell > Integer.MAX_VALUE) return null;
        return new Grid((int) cell, (int) ((screenWidth - cell * columns) / 2));
    }

    /** DeviceConfigs packs width in the high word and height in the low word. */
    public static long widget(long nativeSpec, int stored, float density) {
        if (!usable(stored, density) || nativeSpec <= 0 || (int) nativeSpec <= 0) return nativeSpec;
        long width = (nativeSpec >>> 32) - 2L * Math.round(dp(stored) * density);
        if (width <= 0 || width > Integer.MAX_VALUE) return nativeSpec;
        return (width << 32) | (nativeSpec & 0xffffffffL);
    }

    private static boolean usable(int stored, float density) {
        return stored >= 1 && stored <= 41 && Float.isFinite(density) && density > 0;
    }

    /** Direction codes from ScreenView. Code 3 is also used by ACTION_CANCEL. */
    public static int direction(int gesture, float delta, int screenWidth, boolean rtl) {
        int sign = rtl ? -1 : 1;
        if (gesture == 1) return -sign;
        if (gesture == 2) return sign;
        if (gesture == 4 && screenWidth > 0 && Float.isFinite(delta) && Math.abs(delta) >= screenWidth / 3f) {
            return delta < 0 ? sign : -sign;
        }
        return 0;
    }

    /** Only wrap a deliberate edge fling. An idle snap or a restricted range stays native. */
    public static int page(int current, int nativePage, int direction, int count,
                           int first, int last, int visible, boolean overlay) {
        if (count < 2 || visible != 1 || first != 0 || last < count - 1
                || nativePage != current || overlay) return nativePage;
        if (direction == -1 && current == 0) return count - 1;
        if (direction == 1 && current == count - 1) return 0;
        return nativePage;
    }

    public static boolean dots(boolean editing, boolean scrolling, boolean editOnly) {
        return editing || (scrolling && !editOnly);
    }
}
