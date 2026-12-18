package name.monwf.customiuizer.mods.utils;

/** Converts the three workspace offset keys into signed dp offsets, null for default 0. */
public final class WorkspaceSpacing {
    private WorkspaceSpacing() {}

    public static Integer dp(int stored) {
        return stored == 0 ? null : stored - 21;
    }
}
