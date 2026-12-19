package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VisualizerGateTest {
    @Test
    public void noBackgroundCapture() {
        assertTrue(VisualizerGate.active(true, true, true, false, false));
        assertFalse(VisualizerGate.active(false, true, true, false, true));
        assertFalse(VisualizerGate.active(true, true, true, true, false));
        assertFalse(VisualizerGate.active(true, false, true, false, true));
        assertFalse(VisualizerGate.active(true, true, false, false, true));
    }

    @Test
    public void controllerPlayingRequirementIsExplicit() {
        assertTrue(VisualizerGate.active(true, true, true, true, true));
        assertFalse(VisualizerGate.active(false, false, false, true, true));
        assertFalse(VisualizerGate.active(true, true, true, true, false));
        assertFalse(VisualizerGate.active(true, true, false, true, true));
    }
}
