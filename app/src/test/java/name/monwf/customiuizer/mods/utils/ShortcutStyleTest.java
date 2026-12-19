package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ShortcutStyleTest {
    @Test
    public void keepUserAndAreaScale() {
        assertEquals(1f, ShortcutStyle.scale(45), 0f);
        assertEquals(1.2f, ShortcutStyle.scale(144), .001f);
        assertEquals("launcher_renameapps_list:p|A|999", ShortcutStyle.key("p", "A", 999));
        assertNotEquals(ShortcutStyle.key("p", "A", 0), ShortcutStyle.key("p", "A", 999));
    }

    @Test
    public void scaleOnlyChangesNonDefaultPositiveValues() {
        assertEquals(1f, ShortcutStyle.scale(100), 0f);
        assertEquals(1.4142135f, ShortcutStyle.scale(200), .001f);
        assertEquals(.70710677f, ShortcutStyle.scale(50), .001f);
        assertEquals(1f, ShortcutStyle.scale(0), 0f);
        assertEquals(1f, ShortcutStyle.scale(-10), 0f);
        assertEquals("launcher_renameapps_list:com.x|.Main|1", ShortcutStyle.key("com.x", ".Main", 1));
    }

    @Test
    public void titleSizeOnlyActivatedAboveNativeDefault() {
        assertEquals(0, ShortcutStyle.titleSizeSp(5));
        assertEquals(0, ShortcutStyle.titleSizeSp(4));
        assertEquals(0, ShortcutStyle.titleSizeSp(0));
        assertEquals(0, ShortcutStyle.titleSizeSp(-1));
        assertEquals(6, ShortcutStyle.titleSizeSp(6));
        assertEquals(9, ShortcutStyle.titleSizeSp(9));
    }

    @Test
    public void titleTopMarginRawPreservesSignedDpOffsets() {
        assertEquals(0, ShortcutStyle.titleTopMarginDp(0));
        assertEquals(0, ShortcutStyle.titleTopMarginDp(11));
        assertEquals(-10, ShortcutStyle.titleTopMarginDp(1));
        assertEquals(-1, ShortcutStyle.titleTopMarginDp(10));
        assertEquals(1, ShortcutStyle.titleTopMarginDp(12));
        assertEquals(10, ShortcutStyle.titleTopMarginDp(21));
        assertEquals(-30, ShortcutStyle.titleTopMarginPx(1, 3f));
        assertEquals(0, ShortcutStyle.titleTopMarginPx(11, 2.75f));
        assertEquals(28, ShortcutStyle.titleTopMarginPx(21, 2.75f));
    }

    @Test
    public void compoundTextViewTitleMarginMovesOnlyTitleNotIconSlot() {
        int nativeGap = 9;
        int positive = 30;
        assertEquals(39, ShortcutStyle.compoundTitleGapPx(nativeGap, positive));
        // Native centered top was 100px; new gap makes TextView center 15px higher.
        // Compensation restores the original 100px icon top while the title moves +30px.
        assertEquals(100, ShortcutStyle.titleOnlyTopPaddingPx(85, positive));
        int negative = -24;
        assertEquals(-15, ShortcutStyle.compoundTitleGapPx(nativeGap, negative));
        // Smaller gap makes native centering 12px lower; compensation restores the original top.
        assertEquals(100, ShortcutStyle.titleOnlyTopPaddingPx(112, negative));
        assertEquals(100, ShortcutStyle.titleOnlyTopPaddingPx(100, 0));
    }

    @Test
    public void shortcutIconScaleCompensationOnlyForGrowthAndFollowsRealSize() {
        float scale145 = ShortcutStyle.scale(145);
        // Device log: native 210px drawable -> [-21..231], width 252px. Lower overflow is 21px.
        assertEquals(21, ShortcutStyle.shortcutIconTitleCompensationPx(210, 210, scale145));
        assertTrue(ShortcutStyle.shortcutIconTitleCompensationPx(252, 252, scale145)
                > ShortcutStyle.shortcutIconTitleCompensationPx(210, 210, scale145));
        assertEquals(0, ShortcutStyle.shortcutIconTitleCompensationPx(210, 210, 1f));
        assertEquals(0, ShortcutStyle.shortcutIconTitleCompensationPx(210, 210, 0.5f));
        assertEquals(0, ShortcutStyle.shortcutIconTitleCompensationPx(0, 210, scale145));
    }

    @Test
    public void shortcutCompensationAndExplicitMarginAddWithoutDoubleCountingGap() {
        int nativeGap = 9;
        int compensation = ShortcutStyle.shortcutIconTitleCompensationPx(210, 210, ShortcutStyle.scale(145));
        int explicitPositive = 30;
        int totalPositive = compensation + explicitPositive;
        assertEquals(60, ShortcutStyle.compoundTitleGapPx(nativeGap, totalPositive));
        // Positive explicit margin adds to the restored native gap: 9 + 30 = 39px.
        assertEquals(39, ShortcutStyle.compoundTitleGapPx(nativeGap, totalPositive) - compensation);
        int explicitNegative = -3;
        int totalCombined = compensation + explicitNegative;
        assertEquals(27, ShortcutStyle.compoundTitleGapPx(nativeGap, totalCombined));
        // Native centering moved up by total/2 after gap growth; restoring total/2 keeps icon fixed.
        assertEquals(100, ShortcutStyle.titleOnlyTopPaddingPx(100 - (totalCombined + 1) / 2, totalCombined));
    }
}
