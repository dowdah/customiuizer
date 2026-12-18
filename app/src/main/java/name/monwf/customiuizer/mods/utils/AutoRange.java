package name.monwf.customiuizer.mods.utils;

/** Pure automatic-brightness range and screen-off reset rules. */
public final class AutoRange {
    private AutoRange() {}

    public static float limit(float value, Float min, Float max) {
        if (Float.isNaN(value) || value < 0f) return value;
        if (min != null && (!Float.isFinite(min) || min < 0f || min > 1f)) return value;
        if (max != null && (!Float.isFinite(max) || max < 0f || max > 1f)) return value;
        if (min != null && max != null && min > max) return value;
        float result = value;
        if (min != null && result < min) result = min;
        if (max != null && result > max) result = max;
        return result;
    }

    public static boolean reset(boolean auto, boolean reportOnly, int previous, int next) {
        return auto && !reportOnly && previous != 1 && next == 1;
    }
}
