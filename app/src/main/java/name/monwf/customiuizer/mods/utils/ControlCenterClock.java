package name.monwf.customiuizer.mods.utils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Layout and size policy for the clock shown by the HyperOS 3 ControlCenterHeaderView. */
public final class ControlCenterClock {
    public static final int DEFAULT_FONT_SIZE = 9;
    public static final int DEFAULT_VERTICAL_OFFSET = 10;
    private static final int BASE_GAP_DP = 12;
    private static final int CENTERED_GAP_DP = 56;

    private ControlCenterClock() {}

    public static boolean needsHeaderClock(boolean tweak) {
        return tweak;
    }

    /** Stored 9 keeps the native big-clock size; larger values are dp like the old dimen override. */
    public static float fontSizePx(int stored, float nativePx, float density) {
        if (density <= 0f) return nativePx;
        return stored > DEFAULT_FONT_SIZE ? stored * density : nativePx;
    }

    /**
     * The default offset (10) leaves a 12dp gap to the anchor. Raising the offset moves the
     * clock down, while keeping at least a 2dp gap at the maximum stored offset of 20.
     */
    public static int verticalGapPx(int storedOffset, float density) {
        if (density <= 0f) return 0;
        int gapDp = BASE_GAP_DP - (storedOffset - DEFAULT_VERTICAL_OFFSET);
        if (gapDp < 0) gapDp = 0;
        return Math.round(gapDp * density);
    }

    public static int top(int anchorBottom, int clockHeight, int storedOffset, float density) {
        int value = anchorBottom - clockHeight - verticalGapPx(storedOffset, density);
        return Math.max(0, value);
    }

    public static int x(boolean centered, int parentWidth, int clockWidth, int startX) {
        int desired = centered ? Math.round((parentWidth - clockWidth) / 2f) : startX;
        int max = Math.max(0, parentWidth - clockWidth);
        return Math.max(0, Math.min(desired, max));
    }

    /**
     * A centered clock shares the carrier's horizontal range, so it sits above the carrier row.
     * Anchor to the measured bottom of the existing date row instead of a guessed header height:
     * at the default offset the clock bottom is 56dp above that anchor; raising the offset moves
     * it down while keeping it clear of the carrier text.
     */
    public static int centeredTop(int dateViewBottom, int clockHeight, int storedOffset, float density) {
        float safeDensity = density <= 0f ? 1f : density;
        int gapDp = CENTERED_GAP_DP - (storedOffset - DEFAULT_VERTICAL_OFFSET);
        if (gapDp < 0) gapDp = 0;
        int bottom = dateViewBottom - Math.round(gapDp * safeDensity);
        return Math.max(0, bottom - clockHeight);
    }

    /** Formats a custom clock pattern directly, returning null when the pattern is invalid. */
    public static String formatCustom(String pattern, long nowMillis, TimeZone timeZone, Locale locale) {
        if (pattern == null || pattern.isEmpty()) return null;
        try {
            SimpleDateFormat formatter = new SimpleDateFormat(pattern, locale);
            formatter.setTimeZone(timeZone);
            return formatter.format(new Date(nowMillis));
        } catch (Throwable t) {
            return null;
        }
    }
}
