package name.monwf.customiuizer.mods.utils;

/** Scoped recents blur ratio and status-bar visibility rules. */
public final class OverviewStyle {
    private OverviewStyle() {}

    public static Float blur(int percent, boolean overview) {
        if (!overview || percent >= 100) return null;
        return Math.max(0, percent) / 100f;
    }

    public static boolean hide(boolean enabled, boolean overview) {
        return enabled && overview;
    }
}
