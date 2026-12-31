package name.monwf.customiuizer.mods.utils;

/** Pure key and restore policy for the separate ordinary-launch window history. */
public final class WindowHistory {
    private WindowHistory() {}

    public static String key(int user, String pkg, boolean landscape) {
        return "butian_window_history:" + user + "|" + pkg + "|" + (landscape ? "landscape" : "portrait");
    }

    public static boolean direct(int uid, int realUid, int packageUid, boolean pending,
                                 boolean embedded) {
        // Framework sets callingUid=-1 when it has the process token, realCallingUid remains available.
        return realUid >= 0 && realUid == packageUid && (uid == -1 || uid == realUid)
                && !pending && !embedded;
    }

    public static boolean desktop(String caller, String action, boolean launcher, boolean explicitTarget) {
        return "com.miui.home".equals(caller) && "android.intent.action.MAIN".equals(action)
                && launcher && explicitTarget;
    }

    public static boolean restore(boolean enabled, boolean explicit, boolean notification, boolean eligible) {
        return enabled && !explicit && !notification && eligible;
    }

    public static boolean trackable(int owner, int taskUser, int activeUser, int display, int mode, boolean split) {
        return owner >= 0 && owner == taskUser && owner == activeUser && display == 0
                && !split && (mode == 1 || mode == 5);
    }
}
