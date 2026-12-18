package name.monwf.customiuizer.mods.utils;

/** Decides whether the current wallpaper zoom request should be suppressed. */
public final class WallpaperZoom {
    private WallpaperZoom() {}

    public static boolean suppress(boolean desktop, boolean recents, boolean inOverview) {
        return desktop || (recents && inOverview);
    }
}
