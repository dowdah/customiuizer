package name.monwf.customiuizer.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Set;

import org.junit.Test;

public final class ChargingWakePolicyTest {
    @Test
    public void noWakeBlocksBothPhysicalTransitionsAndChargingAnimationWake() {
        assertTrue(ChargingWakePolicy.blocksWake("2", "android.server.power:PLUGGED:true"));
        assertTrue(ChargingWakePolicy.blocksWake("2", "android.server.power:PLUGGED:false"));
        assertTrue(ChargingWakePolicy.blocksWake("2", "com.android.systemui:WIRELESS_RAPID_CHARGE"));
    }

    @Test
    public void defaultsAndOrdinaryWakeEventsRemainAvailable() {
        assertFalse(ChargingWakePolicy.blocksWake("1", "android.server.power:PLUGGED:true"));
        assertFalse(ChargingWakePolicy.blocksWake("3", "android.server.power:PLUGGED:false"));
        assertFalse(ChargingWakePolicy.blocksWake("2", "android.policy:POWER"));
        assertFalse(ChargingWakePolicy.blocksWake("2", null));
    }

    @Test
    public void onlyTheFrameworkScopeCountsAsFrameworkAccess() {
        assertFalse(ChargingWakePolicy.hasFrameworkScope(Set.of("com.android.systemui", "com.miui.screenshot")));
        assertTrue(ChargingWakePolicy.hasFrameworkScope(Set.of("android")));
        assertTrue(ChargingWakePolicy.hasFrameworkScope(Set.of("system")));
    }
}
