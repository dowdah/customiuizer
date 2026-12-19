package name.monwf.customiuizer.mods.utils;

/** Battery bar color priority and charging sweep eligibility. */
public final class BatteryBarState {
    private BatteryBarState() {}

    public static String colorRole(int level, int low, boolean saving, boolean charging) {
        if (charging) return "CHARGE";
        if (saving) return "SAVE";
        if (level <= low) return "LOW";
        return "NORMAL";
    }

    public static boolean animate(boolean active, boolean charging, boolean full, boolean visible) {
        return active && charging && !full && visible;
    }
}
