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

    public static String key(String pkg, String activity, int userHash) {
        return "launcher_renameapps_list:" + pkg + "|" + activity + "|" + userHash;
    }
}
