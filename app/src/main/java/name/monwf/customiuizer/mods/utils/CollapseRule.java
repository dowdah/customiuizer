package name.monwf.customiuizer.mods.utils;

/** Pure rules for collapsing the control center after completed tile/slider interactions. */
public final class CollapseRule {
    private CollapseRule() {}

    public static boolean tile(int state, String spec) {
        return state != 0 && spec != null && !spec.isBlank() && !"edit".equals(spec);
    }

    public static boolean stop(boolean tracking, boolean cancelled, boolean consumed) {
        return tracking && !cancelled && !consumed;
    }
}
