package name.monwf.customiuizer.mods.utils;

/** Whether the current recents task may be offered to split screen. */
public final class SplitRoute {
    private SplitRoute() {}

    public static boolean offer(boolean enabled, boolean supported, boolean currentTask) {
        return enabled && supported && currentTask;
    }
}
