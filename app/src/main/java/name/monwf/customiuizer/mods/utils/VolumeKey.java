package name.monwf.customiuizer.mods.utils;

/** Pure volume-key policy for input-method cursor movement and screen-off media long press. */
public final class VolumeKey {
    private VolumeKey() {}

    public static int cursor(boolean up, boolean reverse, boolean shown, boolean excluded) {
        if (!shown || excluded) return 0;
        int direction = up ? -1 : 1;
        return reverse ? -direction : direction;
    }

    public static boolean recentlyPaused(long now, long pausedAt) {
        return pausedAt > 0 && now >= pausedAt && now - pausedAt < 600000L;
    }

    public static boolean media(boolean interactive, boolean allowed, boolean chord, int action) {
        return !interactive && allowed && !chord && (action == 85 || action == 87 || action == 88);
    }
}
