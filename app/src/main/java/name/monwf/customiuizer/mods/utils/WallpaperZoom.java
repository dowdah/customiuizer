package name.monwf.customiuizer.mods.utils;

/** Decides whether the current wallpaper zoom request should be suppressed. */
public final class WallpaperZoom {
    private WallpaperZoom() {}

    public static boolean suppress(boolean desktop, boolean recents, boolean inOverview) {
        return desktop || (recents && inOverview);
    }

    /**
     * Zoom target for a wallpaper state request. Suppressed requests must still run with the
     * HOME baseline instead of being dropped, so HOME initial/restore requests keep executing
     * and an earlier enlarged state cannot stay stuck when both switches are enabled.
     */
    public static float targetZoom(boolean desktop, boolean recents, boolean inOverview,
                                   float requestedZoom, float homeZoom) {
        return suppress(desktop, recents, inOverview) ? homeZoom : requestedZoom;
    }
}
