package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class WorkspaceSpacingTest {
    @Test
    public void zeroIsNotMinusTwentyOne() {
        assertNull(WorkspaceSpacing.dp(0));
        assertEquals(Integer.valueOf(-20), WorkspaceSpacing.dp(1));
        assertEquals(Integer.valueOf(0), WorkspaceSpacing.dp(21));
        assertEquals(Integer.valueOf(20), WorkspaceSpacing.dp(41));
    }

    @Test
    public void higherStoredValuesStayPositive() {
        assertEquals(Integer.valueOf(7), WorkspaceSpacing.dp(28));
        assertEquals(Integer.valueOf(60), WorkspaceSpacing.dp(81));
        assertEquals(Integer.valueOf(-22), WorkspaceSpacing.dp(-1));
    }
}
