package name.monwf.customiuizer.mods.utils;

/** Policy for launcher privacy configuration messages. */
public final class LauncherConfig {
    private LauncherConfig() {}

    public static boolean accept(boolean trusted, String kind, int user) {
        if (!trusted || user < 0) return false;
        return "privacy".equals(kind) || "privacy_change".equals(kind);
    }
}
