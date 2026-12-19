package name.monwf.customiuizer.mods.utils;

/** Pure target policy for opening ACTION_SEND receivers in freeform. */
public final class ShareWindow {
    private ShareWindow() {}

    public static boolean allow(boolean enabled, boolean whitelist, boolean listed,
                                boolean sameApp, boolean eligible) {
        if (!enabled || !eligible || sameApp) return false;
        return whitelist ? listed : !listed;
    }
}
