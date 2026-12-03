package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class StatusBarNetworkSpeedTest {
    @Test
    public void dualRowsKeepUploadAboveDownloadAndMarkSlowRates() {
        assertEquals("511△\n1024▼",
                StatusBarNetworkSpeed.format(2, 2, false, 1024, 1024, 511, Long::toString));
        assertEquals("1024 ☗\n511 ⛉",
                StatusBarNetworkSpeed.format(2, 3, false, 1024, 511, 1024, Long::toString));
    }

    @Test
    public void slowDirectionsCanBeHiddenIndividuallyWithoutMovingTheOtherRow() {
        assertEquals("\n1024▼",
                StatusBarNetworkSpeed.format(2, 2, true, 1024, 1024, 511, Long::toString));
        assertEquals("1024▲\n",
                StatusBarNetworkSpeed.format(2, 2, true, 1024, 511, 1024, Long::toString));
        assertEquals("",
                StatusBarNetworkSpeed.format(2, 2, true, 1024, 511, 511, Long::toString));
    }

    @Test
    public void singleRowUsesTotalOrDownloadAccordingToStyle() {
        assertEquals("1024",
                StatusBarNetworkSpeed.format(1, 2, true, 1024, 512, 512, Long::toString));
        assertEquals("",
                StatusBarNetworkSpeed.format(3, 2, true, 1024, 512, 512, Long::toString));
    }

    @Test
    public void bothNetworkRowsHavePriorityOverBatteryThenTemperature() {
        assertEquals(new StatusBarNetworkSpeed.RightMetrics(true, true, 100),
                StatusBarNetworkSpeed.fit(100, 40, 35, 25));
        assertEquals(new StatusBarNetworkSpeed.RightMetrics(false, true, 65),
                StatusBarNetworkSpeed.fit(65, 40, 35, 25));
        assertEquals(new StatusBarNetworkSpeed.RightMetrics(false, false, 40),
                StatusBarNetworkSpeed.fit(35, 40, 35, 25));
    }
}
