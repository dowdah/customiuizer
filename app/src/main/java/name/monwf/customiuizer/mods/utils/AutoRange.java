package name.monwf.customiuizer.mods.utils;

/** Pure automatic-brightness range and screen-off reset rules. */
public final class AutoRange {
    private AutoRange() {}

    // AutomaticBrightnessController.configure: AUTO_BRIGHTNESS_ENABLED and Display.STATE_ON.
    // The same clamp is used for hysteresis thresholds and for early wake estimates.
    public static boolean sample(int state, int display, boolean nightWake, float input,
                                 float raw, float previous) {
        return state == 1 && display == 2 && !nightWake && Float.isFinite(input)
                && input >= 0f && (input == raw || input == previous);
    }

    public static boolean validPercents(Integer min, Integer max) {
        return (min == null || min >= 0 && min <= 98)
                && (max == null || max >= 0 && max <= 100)
                && (min == null || max == null || min <= max);
    }

    public static float limit(float value, Float min, Float max) {
        if (!Float.isFinite(value) || value < 0f) return value;
        if (min != null && (!Float.isFinite(min) || min < 0f || min > 1f)) return value;
        if (max != null && (!Float.isFinite(max) || max < 0f || max > 1f)) return value;
        if (min != null && max != null && min > max) return value;
        float result = value;
        if (min != null && result < min) result = min;
        if (max != null && result > max) result = max;
        return result;
    }

    public static boolean reset(boolean auto, boolean reportOnly, int previous, int next) {
        return auto && !reportOnly && previous > 1 && next == 1;
    }
}
