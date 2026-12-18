package name.monwf.customiuizer.mods.utils;

/** Pure routing keys and power flash delay rules for hardware shortcuts. */
public final class ShortcutRule {
    private ShortcutRule() {}

    public static String actionKey(String gesture) {
        if ("back_double_tap".equals(gesture)) return "controls_gesture_double_backtap";
        if ("back_triple_tap".equals(gesture)) return "controls_gesture_triple_backtap";
        if ("power_double_tap".equals(gesture)) return "controls_powerdt";
        return null;
    }

    public static int torchDelay(int timeout, boolean extended) {
        return timeout * (extended ? 3 : 1) + 500;
    }
}
