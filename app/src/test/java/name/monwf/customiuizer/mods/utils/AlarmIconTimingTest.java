package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.TimeUnit;

import org.junit.Test;

public final class AlarmIconTimingTest {
    private static final long NOW = TimeUnit.DAYS.toMillis(365);
    private static final long WINDOW = TimeUnit.HOURS.toMillis(12);

    @Test
    public void checksTheClosestFutureAlarmAndIncludesTheBoundary() {
        assertTrue(AlarmIconTiming.withinWindow(NOW, 12, NOW + WINDOW + 1, NOW + WINDOW));
        assertFalse(AlarmIconTiming.withinWindow(NOW, 12, NOW + WINDOW + 1));
    }

    @Test
    public void missingPastOrDisabledAlarmsDoNotActivateTheWindow() {
        assertFalse(AlarmIconTiming.withinWindow(NOW, 12, 0, NOW - 1, NOW));
        assertFalse(AlarmIconTiming.withinWindow(NOW, 0, NOW + 1));
    }
}
