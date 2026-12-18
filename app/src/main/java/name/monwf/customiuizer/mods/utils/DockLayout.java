package name.monwf.customiuizer.mods.utils;

/** Dock capacity and height rules. Null height leaves the native value untouched. */
public final class DockLayout {
    private DockLayout() {}

    public static int limit(int nativeMax, boolean unlock) {
        return unlock ? Math.max(nativeMax, 7) : nativeMax;
    }

    public static Integer height(int stored) {
        return stored <= 60 ? null : stored;
    }
}
