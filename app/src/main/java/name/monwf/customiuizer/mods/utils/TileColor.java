package name.monwf.customiuizer.mods.utils;

/** Pure ARGB and WCAG foreground selection helpers for control-center color hooks. */
public final class TileColor {
    public static final int BLACK = 0xff000000;
    public static final int WHITE = 0xffffffff;
    public static final int NATIVE_CARD_ENABLED = 0xebffffff;
    public static final int BLEND_SRC_OVER = 3;

    private TileColor() {}

    public static int argb(int color) {
        return color;
    }

    public static int alpha(int color) {
        return (color >>> 24) & 0xff;
    }

    public static int red(int color) {
        return (color >>> 16) & 0xff;
    }

    public static int green(int color) {
        return (color >>> 8) & 0xff;
    }

    public static int blue(int color) {
        return color & 0xff;
    }

    public static double relativeLuminance(int color) {
        return 0.2126 * linear(red(color)) + 0.7152 * linear(green(color)) + 0.0722 * linear(blue(color));
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    public static double contrastRatio(int first, int second) {
        double a = relativeLuminance(first);
        double b = relativeLuminance(second);
        double lighter = Math.max(a, b);
        double darker = Math.min(a, b);
        return (lighter + 0.05) / (darker + 0.05);
    }

    /** Uses the WCAG-preferred opaque black/white foreground for the solid background. */
    public static int readableForeground(int background) {
        return contrastRatio(BLACK, background) >= contrastRatio(WHITE, background) ? BLACK : WHITE;
    }

    /** Explicit user icon colors win; otherwise choose a contrasting foreground automatically. */
    public static int iconColor(int background, int requestedColor, boolean explicitColor) {
        return explicitColor ? argb(requestedColor) : readableForeground(background);
    }

    public static int cardBackground(boolean customEnabled, int customColor, int nativeColor) {
        return customEnabled ? argb(customColor) : nativeColor;
    }

    public static int secondaryText(int primary) {
        return (primary & 0x00ffffff) | 0x80000000;
    }

    public static String hex(int color) {
        return String.format("#%08X", argb(color));
    }

    /** Only ordinary, enabled, non-card, non-restricted tiles get the custom background. */
    public static boolean colorEnabledTileBackground(boolean card, boolean detail, int state, boolean restricted) {
        return !card && !detail && state == 2 && !restricted;
    }

    /** Single solid color drawn with SRC_OVER for MiBlur/MiBlend background config. */
    public static int[] solidBlendConfig(int color) {
        return new int[] { argb(color), BLEND_SRC_OVER };
    }

    /** Card coloring requires an explicit card-color enable and an enabled non-restricted card. */
    public static boolean colorEnabledCardBackground(boolean customEnabled, int state, boolean restricted) {
        return customEnabled && state == 2 && !restricted;
    }
}
