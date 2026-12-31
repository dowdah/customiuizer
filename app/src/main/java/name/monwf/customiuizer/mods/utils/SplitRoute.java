package name.monwf.customiuizer.mods.utils;

/**
 * Defensive gate for the ROM's existing recents split button only. It never grants split-screen
 * capability to an unsupported task and does not alter system resize/split restriction lists.
 */
public final class SplitRoute {
    public static final boolean ADDS_CAPABILITY = false;

    private SplitRoute() {}

    public static boolean bound(boolean showing, Object menuTask, Object viewTask) {
        return showing && menuTask != null && menuTask == viewTask;
    }

    public static boolean offer(boolean enabled, boolean supported, boolean currentTask) {
        return enabled && supported && currentTask;
    }
}
