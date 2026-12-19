package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TileActionTest {
    @Test
    public void honorHapticSetting() {
        assertEquals(0, TileAction.haptic(2, 1, false, false));
        assertEquals(2, TileAction.haptic(2, 1, false, true));
        assertEquals(3, TileAction.haptic(3, 2, true, false));
        assertEquals(0, TileAction.haptic(3, 0, true, true));
    }

    @Test
    public void unavailableAndDefaultModesStaySilent() {
        assertEquals(0, TileAction.haptic(2, 0, true, false));
        assertEquals(0, TileAction.haptic(1, 1, true, true));
        assertEquals(0, TileAction.haptic(4, 2, true, true));
        assertEquals(2, TileAction.haptic(2, 2, true, false));
        assertEquals(3, TileAction.haptic(3, 1, false, true));
    }

    @Test
    public void mapsLightAndStrongToDistinctEngineEffects() {
        assertEquals(0, TileAction.hapticEffectId(2));
        assertEquals(5, TileAction.hapticEffectId(3));
        assertEquals(-1, TileAction.hapticEffectId(1));
        assertEquals(0.625d, TileAction.hapticIntensity(2), 0.0);
        assertEquals(1.0d, TileAction.hapticIntensity(3), 0.0);
        assertEquals("TAG=haptic_feedback_config_strength;effectId=0;intensity=0.625;keyword=MIUI_SDK",
                TileAction.hapticReason(2));
        assertEquals("TAG=haptic_feedback_config_strength;effectId=5;intensity=1.0;keyword=MIUI_SDK",
                TileAction.hapticReason(3));
        assertEquals(null, TileAction.hapticReason(1));
        assertTrue(TileAction.hapticEffectId(2) < TileAction.hapticEffectId(3));
        assertTrue(TileAction.hapticIntensity(2) < TileAction.hapticIntensity(3));
    }

    @Test
    public void exportsBypassFlagOnlyWhenIgnoreOffIsRequested() {
        assertEquals(0, TileAction.hapticAttributeFlags(false));
        assertEquals(2, TileAction.hapticAttributeFlags(true));
        assertEquals(160, TileAction.NATIVE_POP_FALLBACK_DELAY_MS);
    }

    @Test
    public void recognizesOnlyNativeTileClickFramesForPopupReplacement() {
        assertTrue(TileAction.isNativeTileClickFrame(
                "miui.systemui.controlcenter.panel.main.qs.QSRecord$clickAction$1", "invoke"));
        assertTrue(TileAction.isNativeTileClickFrame(
                "miui.systemui.controlcenter.panel.secondary.brightness.BrightnessPanelTilesDelegate", "onClickInternal"));
        assertEquals(false, TileAction.isNativeTileClickFrame(
                "miui.systemui.controlcenter.panel.main.media.MediaPlayerController", "postClick"));
        assertEquals(false, TileAction.isNativeTileClickFrame(
                "miui.systemui.controlcenter.panel.main.devicecontrol.DeviceControlsEntryController", "click"));
        assertEquals(false, TileAction.isNativeTileClickFrame(
                "miui.systemui.controlcenter.panel.main.qs.QSRecord$longClickAction$1", "invoke"));
        assertEquals(false, TileAction.isNativeTileClickFrame(
                "miui.systemui.controlcenter.panel.secondary.brightness.BrightnessPanelTilesDelegate", "loadTileViews"));
    }
}
