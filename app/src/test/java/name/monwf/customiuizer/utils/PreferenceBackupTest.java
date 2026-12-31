package name.monwf.customiuizer.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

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

    @Test
    public void excludesShowUnverifiedAndInternalKeysWhileRetainingLegacyFeatures() {
        assertFalse(PreferenceBackup.isExportableKey(FeatureCatalog.SHOW_UNVERIFIED_KEY));
        assertFalse(PreferenceBackup.isExportableKey(PreferenceSync.LIMITED_BACK_TAP_SCOPE));
        assertFalse(PreferenceBackup.isExportableKey("pref_key_eufixer_ui_smartcards_status"));
        assertFalse(PreferenceBackup.isExportableKey("pref_key_systemui_restart_time"));
        assertFalse(PreferenceBackup.isExportableKey(null));

        assertTrue(PreferenceBackup.isExportableKey("pref_key_various_hide_report_ondetails"));
        assertTrue(PreferenceBackup.isExportableKey("pref_key_controls_gesture_double_backtap_action"));
        assertTrue(PreferenceBackup.isExportableKey("pref_key_eufixer_weather_fix"));
    }
}
