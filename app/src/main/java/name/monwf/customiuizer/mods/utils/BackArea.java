package name.monwf.customiuizer.mods.utils;

/** Scales the unscaled native back-gesture bounds for the current rotation. */
public final class BackArea {
    private BackArea() {}

    public static int width(int nativePx, int percent) {
        return scale(nativePx, percent);
    }

    public static int height(int screenW, int screenH, int rotation, int percent) {
        int base = rotation == 1 || rotation == 3 ? screenW : screenH;
        return scale(base, percent);
    }

    /**
     * MIUI's Notes compatibility branch replaces the native touch height with a fixed
     * status-bar expansion. A non-default coverage must suspend that branch so the computed
     * mGestureTouchHeight is actually consumed by GestureStubView.updateTouchRegion.
     */
    public static boolean overridesNativeExpansion(int percent) {
        return percent != 60;
    }

    private static int scale(int nativeValue, int percent) {
        if (nativeValue <= 0 || percent <= 0) return 0;
        return (int) Math.round(nativeValue * (percent / 100.0));
    }
}
