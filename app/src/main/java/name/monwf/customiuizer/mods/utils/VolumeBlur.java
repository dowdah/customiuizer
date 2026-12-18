package name.monwf.customiuizer.mods.utils;

/** Resolves independent collapsed/expanded volume blur ratios; zero keeps the system default. */
public final class VolumeBlur {
    private VolumeBlur() {}

    public static Float ratio(boolean expanded, int collapsed, int open) {
        int value = expanded ? open : collapsed;
        if (value <= 0) return null;
        return Math.min(100, value) / 100f;
    }
}
