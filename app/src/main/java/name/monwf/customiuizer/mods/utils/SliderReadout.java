package name.monwf.customiuizer.mods.utils;

import java.util.function.IntSupplier;

/** Pure rules for brightness percentage readouts and their drag-session ownership. */
public final class SliderReadout {
    private SliderReadout() {}

    public static Integer percent(int gamma, int max) {
        if (max <= 0) return null;
        int clamped = Math.max(0, Math.min(gamma, max));
        return (int) ((long) clamped * 100L / max);
    }

    public static int topMargin(int dp, float density, int reservedTop, int rootTop) {
        int offset = Math.round(Math.max(0, Math.min(50, dp)) * density);
        return Math.max(0, reservedTop - Math.max(0, rootTop)) + offset;
    }

    public static boolean owns(long active, long event) {
        return active > 0L && active == event;
    }

    /**
     * Resolves the brightness range only while a readout is actually showing for an enabled
     * drag. The supplier must stay untouched during hook installation and unrelated updates.
     */
    public static Integer activePercent(boolean showPct, boolean activeReadout, int gamma,
                                        IntSupplier maxGamma) {
        if (!showPct || !activeReadout || maxGamma == null) return null;
        return percent(gamma, maxGamma.getAsInt());
    }
}
