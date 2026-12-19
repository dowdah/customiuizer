package name.monwf.customiuizer.mods.utils;

/** Icon scale and per-user/per-activity label key rules. */
public final class ShortcutStyle {
    private ShortcutStyle() {}

    public static float scale(int stored) {
        if (stored == 45 || stored <= 0) return 1f;
        return (float) Math.sqrt(stored / 100f);
    }

    /** Returns the selected title SP only when it exceeds the native default of 5. */
    public static int titleSizeSp(int stored) {
        return stored > 5 ? stored : 0;
    }

    /**
     * Additional title top margin in dp. The seekbar stores 0 for off/default and
     * 1..21 as signed offsets from the native value (11 = no offset).
     */
    public static int titleTopMarginDp(int storedRaw) {
        if (storedRaw <= 0) return 0;
        return storedRaw - 11;
    }

    public static int titleTopMarginPx(int storedRaw, float density) {
        return Math.round(titleTopMarginDp(storedRaw) * density);
    }

    /**
     * ShortcutIcon is one compound TextView: grow/shrink only the gap between its
     * icon drawable and title without changing the view's slot or touch bounds.
     */
    public static int compoundTitleGapPx(int nativeGapPx, int deltaPx) {
        return nativeGapPx + deltaPx;
    }

    /**
     * The gap change makes native centering move the icon by -delta/2. Compensate
     * the top padding by +delta/2 so the icon baseline stays put and only the title
     * moves by the requested delta.
     */
    public static int titleOnlyTopPaddingPx(int nativeCenteredTopPx, int deltaPx) {
        return Math.round(nativeCenteredTopPx + deltaPx / 2f);
    }

    /**
     * ShortcutIcon.setIconDrawableScale centers the painted drawable around its intrinsic
     * mLauncherIconWidth/Height. For a scale above 1 the bottom edge therefore paints
     * below the native icon box and eats the compound title gap. Reproduce the native
     * integer bounds math to return exactly that lower overflow in px. Shrinking (<=1)
     * never needs compensation.
     */
    public static int shortcutIconTitleCompensationPx(int nativeWidthPx, int nativeHeightPx, float scale) {
        if (scale <= 1f || nativeWidthPx <= 0 || nativeHeightPx <= 0) return 0;
        int topOffsetPx = (int) ((nativeWidthPx - nativeWidthPx * scale) * 0.5f);
        int scaledBottomPx = (int) (nativeHeightPx * scale) + topOffsetPx;
        return Math.max(0, scaledBottomPx - nativeHeightPx);
    }

    public static String key(String pkg, String activity, int userHash) {
        return "launcher_renameapps_list:" + pkg + "|" + activity + "|" + userHash;
    }
}
