package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class CustomTilesTest {
    @Test
    public void uniqueAfterReload() {
        var one = CustomTiles.merge(List.of("wifi", "custom_5G"), true, true, true);
        assertEquals(List.of("wifi", "custom_5G", "custom_FPS", "custom_floatingtime"), one);
        assertEquals(one, CustomTiles.merge(one, true, true, true));
    }

    @Test
    public void preservesStockOrderAndSkipsDisabledSpecs() {
        assertEquals(List.of("wifi", "cell"), CustomTiles.merge(List.of("wifi", "cell"), false, false, false));
        assertEquals(List.of("wifi", "custom_floatingtime"), CustomTiles.merge(List.of("wifi", "wifi"), false, false, true));
        assertEquals(List.of(), CustomTiles.merge(null, false, false, false));
    }
}
