package name.monwf.customiuizer.utils;

import static org.junit.Assert.assertEquals;

import java.util.Map;
import java.util.Set;

import org.junit.Test;

public final class PreferenceSyncTest {
    private static final String SCREENSHOT = "pref_key_system_hidestatusbar_whenscreenshot";
    private static final String BLUETOOTH = "pref_key_system_statusbaricons_bluetoothicn";

    @Test
    public void reconcilesExistingSettingsOnFirstConnection() {
        assertEquals(Set.of(SCREENSHOT, BLUETOOTH), PreferenceSync.differences(
                Map.of(SCREENSHOT, true, BLUETOOTH, true), Map.of(BLUETOOTH, false)));
    }

    @Test
    public void preservesInternalAndLocalUiSettingsWhileRemovingOldFeatureSetting() {
        assertEquals(Set.of(SCREENSHOT), PreferenceSync.differences(
                Map.of("pref_key_miuizer_locale", "auto"),
                Map.of(SCREENSHOT, true, "pref_key_internal_broadcast_token", "token",
                        "pref_key_systemui_restart_time", 42L)));
    }

    @Test
    public void retainsExplicitFalseAndTypedCollections() {
        assertEquals(Set.of(BLUETOOTH), PreferenceSync.differences(
                Map.of(BLUETOOTH, false, "pref_key_system_statusbar_apps", Set.of("one", "two")),
                Map.of("pref_key_system_statusbar_apps", Set.of("two", "one"))));
    }

    @Test
    public void identicalSnapshotsDoNotWriteAgain() {
        Map<String, ?> same = Map.of(SCREENSHOT, true);
        assertEquals(Set.of(), PreferenceSync.differences(same, same));
    }
}
