package name.monwf.customiuizer.mods;

import org.junit.Test;

import kotlin.Pair;
import name.monwf.customiuizer.mods.MobileSignalVisibility.Policy;
import name.monwf.customiuizer.mods.MobileSignalVisibility.Projection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

public class MobileSignalVisibilityTest {
    private final Pair<Boolean, Boolean> visible = new Pair<>(true, true);
    private final Pair<Boolean, Boolean> hidden = new Pair<>(false, true);

    @Test
    public void wifiTransitionsDoNotRequireNewCellularValues() throws Exception {
        Projection sim = new Projection(new Policy(true, true, false), 1, hidden);
        assertSame(visible, sim.apply(visible, false, 2));
        assertEquals(hidden, sim.apply(visible, true, 2));
        assertSame(visible, sim.apply(visible, false, 2));
        assertEquals(hidden, sim.apply(visible, true, 2));
        assertSame(hidden, sim.apply(hidden, false, 2));
    }

    @Test
    public void alwaysHideRetainsBothPossibleSecondValues() throws Exception {
        Projection sim = new Projection(new Policy(true, false, false), 1, visible);
        assertEquals(hidden, sim.apply(visible, false, null));
        assertEquals(new Pair<>(false, false), sim.apply(new Pair<>(true, false), true, 1));
    }

    @Test
    public void secondaryOnlyIgnoresStaleWifiPreferenceAndFollowsDataSim() throws Exception {
        Policy policy = new Policy(false, true, true);
        Projection first = new Projection(policy, 1, visible);
        Projection second = new Projection(policy, 2, visible);
        assertSame(visible, first.apply(visible, true, 1));
        assertEquals(hidden, second.apply(visible, true, 1));
        assertSame(visible, first.apply(visible, false, null));
        assertSame(visible, second.apply(visible, false, -1));
        assertEquals(hidden, first.apply(visible, false, 2));
        assertSame(visible, second.apply(visible, false, 2));
    }

    @Test
    public void combinedOptionsRespectSystemHiddenAndBooleanModel() throws Exception {
        Projection sim = new Projection(new Policy(true, true, true), 1, false);
        assertEquals(false, sim.apply(true, true, 1));
        assertEquals(false, sim.apply(true, false, 2));
        assertEquals(false, sim.apply(false, false, 1));
        assertEquals(true, sim.apply(true, false, 1));
    }

    @Test
    public void rejectUnknownModelBeforeInstallingReplacement() {
        assertThrows(IllegalArgumentException.class,
                () -> new Projection(new Policy(true, true, false), 1, null));
        assertThrows(IllegalArgumentException.class,
                () -> new Projection(new Policy(true, true, false), 1, new Pair<>(true, 3)));
    }
}
