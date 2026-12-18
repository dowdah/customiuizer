package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class TileStyleTest {
    @Test
    public void keepNativeCards() {
        assertEquals(16f, TileStyle.radiusDp(5), .01f);
        assertEquals(List.of("wifi", "cell", "bt", "flashlight"), TileStyle.cards(List.of("wifi", "cell", "bt"), true));
        assertEquals(List.of("wifi"), TileStyle.cards(List.of("wifi"), false));
    }

    @Test
    public void preservesOrderAndDeduplicates() {
        assertEquals(13.33f, TileStyle.radiusDp(6), .01f);
        assertEquals(20f, TileStyle.radiusDp(4), 0f);
        assertEquals(List.of("cell", "wifi", "bt", "flashlight"),
                TileStyle.cards(List.of("cell", "wifi", "cell"), true));
        assertEquals(List.of("wifi", "flashlight", "bt"),
                TileStyle.cards(List.of("wifi", "flashlight", "flashlight", "bt"), true));
        assertEquals(List.of(), TileStyle.cards(null, false));
    }
}
