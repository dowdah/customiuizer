package name.monwf.customiuizer.mods.utils;

/** Scoped recents blur ratio and status-bar visibility rules. */
public final class OverviewStyle {
    private OverviewStyle() {}

    public static Float blur(int percent, boolean overview) {
        if (!overview || percent >= 100) return null;
        return Math.max(0, percent) / 100f;
    }

    /**
     * Scales a real recents blur radius for the three-layer BlurView path. The default and
     * disabled percentages keep the radius unchanged; every animation update must use the
     * current setting so 0 hides the blur completely and 50 settles at half radius.
     */
    public static int scaleRadius(int radius, int percent) {
        int safeRadius = Math.max(0, radius);
        Float ratio = blur(percent, true);
        if (ratio == null) return safeRadius;
        return Math.round(safeRadius * ratio);
    }

    public static boolean hide(boolean enabled, boolean overview) {
        return enabled && overview;
    }
}
