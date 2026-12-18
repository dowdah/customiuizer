package name.monwf.customiuizer.mods.utils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Pure tile radius and native card-style list rules. */
public final class TileStyle {
    private TileStyle() {}

    public static float radiusDp(int cols) {
        return 20f * TileGrid.scale(cols);
    }

    public static List<String> cards(List<String> nativeSpecs, boolean enabled) {
        Set<String> result = new LinkedHashSet<>();
        if (nativeSpecs != null) {
            for (String spec : nativeSpecs) {
                if (spec != null && !spec.isBlank()) result.add(spec);
            }
        }
        if (enabled) {
            result.add("bt");
            result.add("flashlight");
        }
        return new ArrayList<>(result);
    }
}
