package name.monwf.customiuizer.mods.utils;

/** Pure rules for brightness percentage readouts and their drag-session ownership. */
public final class SliderReadout {
    private SliderReadout() {}

    public static Integer percent(int gamma, int max) {
        if (max <= 0) return null;
        int clamped = Math.max(0, Math.min(gamma, max));
        return (int) ((long) clamped * 100L / max);
    }

    public static boolean owns(long active, long event) {
        return active > 0L && active == event;
    }
}
