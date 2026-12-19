package name.monwf.customiuizer.mods.utils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Reconciles custom tile specs with the stock quick-settings list without duplicates. */
public final class CustomTiles {
    public static final String FIVE_G = "custom_5G";
    public static final String FPS = "custom_FPS";
    public static final String FLOATING_TIME = "custom_floatingtime";

    private CustomTiles() {}

    public static List<String> split(String csv) {
        ArrayList<String> result = new ArrayList<>();
        if (csv == null) return result;
        for (String spec : csv.split(",")) {
            if (spec != null && !spec.isBlank()) result.add(spec.trim());
        }
        return result;
    }

    /** Ordered custom tile keys that may be injected; unavailable FPS is never included by callers. */
    public static List<String> enabledKeys(boolean fiveG, boolean fps, boolean time) {
        ArrayList<String> result = new ArrayList<>();
        if (fiveG) result.add(FIVE_G);
        if (fps) result.add(FPS);
        if (time) result.add(FLOATING_TIME);
        return result;
    }

    public static List<String> merge(List<String> stock, boolean fiveG, boolean fps, boolean time) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        if (stock != null) {
            for (String spec : stock) {
                if (spec != null && !spec.isBlank()) result.add(spec);
            }
        }
        result.addAll(enabledKeys(fiveG, fps, time));
        return new ArrayList<>(result);
    }
}
