package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TileColorTest {
    @Test
    public void parsesSignedArgbChannels() {
        int magenta = TileColor.argb(-2817793);
        assertEquals(0xffd500ff, magenta);
        assertEquals(0xff, TileColor.alpha(magenta));
        assertEquals(0xd5, TileColor.red(magenta));
        assertEquals(0x00, TileColor.green(magenta));
        assertEquals(0xff, TileColor.blue(magenta));
        assertEquals("#FFD500FF", TileColor.hex(magenta));
    }

    @Test
    public void choosesHigherContrastForegroundForBackgrounds() {
        assertEquals(21.0, TileColor.contrastRatio(0xff000000, 0xffffffff), 0.001);
        assertEquals(TileColor.contrastRatio(0xff000000, 0xffd500ff),
                TileColor.contrastRatio(0xffd500ff, 0xff000000), 0.0001);
        assertEquals(0xff000000, TileColor.readableForeground(0xffd500ff));
        assertEquals(0xff000000, TileColor.readableForeground(0xff277af7));
        assertEquals(0xff000000, TileColor.readableForeground(TileColor.NATIVE_CARD_ENABLED));
        assertEquals(0xffffffff, TileColor.readableForeground(0xff000000));
        assertEquals(0xffffffff, TileColor.readableForeground(0xff102050));
        assertTrue(TileColor.contrastRatio(TileColor.readableForeground(0xffd500ff), 0xffd500ff) >= 4.5);
    }

    @Test
    public void explicitColorsWinAndCardsCoordinateTextAndIcons() {
        int magenta = 0xffd500ff;
        assertEquals(0xff000000, TileColor.iconColor(magenta, 0xffffffff, false));
        assertEquals(0xff00ff00, TileColor.iconColor(magenta, 0xff00ff00, true));
        assertEquals(magenta, TileColor.cardBackground(true, magenta, TileColor.NATIVE_CARD_ENABLED));
        assertEquals(TileColor.NATIVE_CARD_ENABLED, TileColor.cardBackground(false, magenta, TileColor.NATIVE_CARD_ENABLED));
        int lightCard = TileColor.cardBackground(true, 0xffffe066, TileColor.NATIVE_CARD_ENABLED);
        int cardIcon = TileColor.iconColor(lightCard, 0xffffffff, false);
        int primary = TileColor.readableForeground(lightCard);
        assertEquals(0xff000000, cardIcon);
        assertEquals(0xff000000, primary);
        assertEquals(0x80000000, TileColor.secondaryText(primary));
        assertEquals(0x80ffffff, TileColor.secondaryText(0xffffffff));
    }

    @Test
    public void onlyEnabledNormalTilesUseSolidSrcOverBackground() {
        assertTrue(TileColor.colorEnabledTileBackground(false, false, 2, false));
        assertFalse(TileColor.colorEnabledTileBackground(true, false, 2, false));
        assertFalse(TileColor.colorEnabledTileBackground(false, true, 2, false));
        assertFalse(TileColor.colorEnabledTileBackground(false, false, 1, false));
        assertFalse(TileColor.colorEnabledTileBackground(false, false, 0, false));
        assertFalse(TileColor.colorEnabledTileBackground(false, false, 2, true));
        assertArrayEquals(new int[] { 0xffd500ff, 3 }, TileColor.solidBlendConfig(0xffd500ff));
    }

    @Test
    public void cardTintRequiresExplicitEnableAndEnabledState() {
        assertTrue(TileColor.colorEnabledCardBackground(true, 2, false));
        assertFalse(TileColor.colorEnabledCardBackground(false, 2, false));
        assertFalse(TileColor.colorEnabledCardBackground(true, 1, false));
        assertFalse(TileColor.colorEnabledCardBackground(true, 0, false));
        assertFalse(TileColor.colorEnabledCardBackground(true, 2, true));
    }
}
