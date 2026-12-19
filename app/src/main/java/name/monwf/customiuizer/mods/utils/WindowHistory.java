package name.monwf.customiuizer.mods.utils;

/** Pure key and restore policy for the separate ordinary-launch window history. */
public final class WindowHistory {
    private WindowHistory() {}

    public static String key(int user, String pkg, boolean landscape) {
        return "butian_window_history:" + user + "|" + pkg + "|" + (landscape ? "landscape" : "portrait");
    }

    public static boolean restore(boolean enabled, boolean explicit, boolean notification, boolean eligible) {
        return enabled && !explicit && !notification && eligible;
    }
}
