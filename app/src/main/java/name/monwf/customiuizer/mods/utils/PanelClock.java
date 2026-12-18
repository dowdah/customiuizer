package name.monwf.customiuizer.mods.utils;

/** Limits clock/date custom formats to the two control-center clock views. */
public final class PanelClock {
    private PanelClock() {}

    public static String pattern(String view, boolean tweak, String time, String date) {
        if ("ccClock".equals(view)) {
            return tweak && time != null && !time.isEmpty() ? time : null;
        }
        if ("ccDate".equals(view)) {
            return date != null && !date.isEmpty() ? date : null;
        }
        return null;
    }
}
