package name.monwf.customiuizer.mods.utils;

/** Pure quick-tile haptic decision: 0 none, 2 light, 3 strong. */
public final class TileAction {
    private TileAction() {}

    public static int haptic(int mode, int state, boolean systemOn, boolean ignore) {
        if (state == 0) return 0;
        if (!systemOn && !ignore) return 0;
        if (mode == 2) return 2;
        if (mode == 3) return 3;
        return 0;
    }
}
