package name.monwf.customiuizer.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PreferenceBackupTest {
    @Test
    public void convertsTheExplicitLegacyVibrationPreference() {
        assertEquals(Boolean.FALSE, PreferenceBackup.migrateVibration(false, Boolean.TRUE));
        assertEquals(Boolean.TRUE, PreferenceBackup.migrateVibration(false, Boolean.FALSE));
    }

    @Test
    public void prefersTheNewKeyAndRejectsAnInvalidLegacyType() {
        assertNull(PreferenceBackup.migrateVibration(true, Boolean.TRUE));
        assertNull(PreferenceBackup.migrateVibration(false, "false"));
        assertNull(PreferenceBackup.migrateVibration(false, null));
    }
}
