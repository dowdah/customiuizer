package name.monwf.customiuizer.mods.utils;

/** Policy for launcher privacy configuration messages. */
public final class LauncherConfig {
    private LauncherConfig() {}

    public static boolean accept(boolean trusted, String kind, int user) {
        if (!trusted || user < 0) return false;
        return "privacy".equals(kind) || "privacy_change".equals(kind);
    }

    /**
     * Whether the launcher privacy-apps entry must be consumed without opening the hidden
     * apps folder. The secret dial code and a configured replacement action always win.
     */
    public static boolean blockPrivacyGesture(boolean fromSecretCode, boolean customActionHandled,
                                              boolean disableGesture) {
        return !fromSecretCode && (customActionHandled || disableGesture);
    }
}
