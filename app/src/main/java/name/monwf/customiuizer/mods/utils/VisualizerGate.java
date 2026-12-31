package name.monwf.customiuizer.mods.utils;

/** Decides whether audio capture is allowed for the currently visible surface. */
public final class VisualizerGate {
    private VisualizerGate() {}

    public static boolean surface(boolean visible, boolean locked, boolean customLock, boolean allowCustom,
                                  boolean expanded, boolean allowDrawer) {
        return visible && (locked ? (!customLock || allowCustom) : expanded && allowDrawer);
    }

    public static boolean active(boolean screen, boolean playing, boolean surface,
                                 boolean requireController, boolean controllerPlaying) {
        return screen && playing && surface && (!requireController || controllerPlaying);
    }
}
