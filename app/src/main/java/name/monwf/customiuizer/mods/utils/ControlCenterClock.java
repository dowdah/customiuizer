package name.monwf.customiuizer.mods.utils;

/** Layout and size policy for the clock shown by the HyperOS 3 ControlCenterHeaderView. */
public final class ControlCenterClock {
    public static final int DEFAULT_FONT_SIZE = 9;
    public static final int DEFAULT_VERTICAL_OFFSET = 10;
    private static final int BASE_GAP_DP = 12;

    private ControlCenterClock() {}

    public static boolean needsHeaderClock(boolean tweak) {
        return tweak;
    }

    /** Stored 9 keeps the native big-clock size; larger values are dp like the old dimen override. */
    public static float fontSizePx(int stored, float nativePx, float density) {
        if (density <= 0f) return nativePx;
        return stored > DEFAULT_FONT_SIZE ? stored * density : nativePx;
    }

    /**
     * The default offset (10) leaves a 12dp gap to the anchor. Raising the offset moves the
     * clock down, while keeping at least a 2dp gap at the maximum stored offset of 20.
     */
    public static int verticalGapPx(int storedOffset, float density) {
        if (density <= 0f) return 0;
        int gapDp = BASE_GAP_DP - (storedOffset - DEFAULT_VERTICAL_OFFSET);
        if (gapDp < 0) gapDp = 0;
        return Math.round(gapDp * density);
    }

    public static int top(int anchorBottom, int clockHeight, int storedOffset, float density) {
        int value = anchorBottom - clockHeight - verticalGapPx(storedOffset, density);
        return Math.max(0, value);
    }

    public static int x(boolean centered, int parentWidth, int clockWidth, int startX) {
        int desired = centered ? Math.round((parentWidth - clockWidth) / 2f) : startX;
        int max = Math.max(0, parentWidth - clockWidth);
        return Math.max(0, Math.min(desired, max));
    }
}
