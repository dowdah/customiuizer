package name.monwf.customiuizer.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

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

    @Test
    public void commitsMissingStoredValuesAndVerifiesFreshBinderSnapshot() {
        String style = "pref_key_system_detailednetspeed_style";
        String alarm = "pref_key_system_statusbaricons_alarmn";
        var remote = new FakeRemote();
        var pending = new HashSet<String>();
        Map<String, ?> local = Map.of(style, "2", alarm, 12);

        assertTrue(PreferenceSync.reconcileOnce(() -> local, remote::open, pending));
        assertEquals(local, remote.saved);
        assertEquals(2, remote.opens);
        assertTrue(pending.isEmpty());
    }

    @Test
    public void cachedCommitWithoutServerWriteStaysPendingAndRetries() {
        var remote = new FakeRemote();
        var pending = new HashSet<String>();
        Map<String, ?> local = Map.of(SCREENSHOT, true);
        remote.persistWrites = false;

        assertThrows(IllegalStateException.class,
                () -> PreferenceSync.reconcileOnce(() -> local, remote::open, pending));
        assertEquals(Set.of(SCREENSHOT), pending);
        assertTrue(remote.saved.isEmpty());

        remote.persistWrites = true;
        assertTrue(PreferenceSync.reconcileOnce(() -> local, remote::open, pending));
        assertEquals(local, remote.saved);
        assertTrue(pending.isEmpty());
    }

    @Test
    public void newerLocalEditRequiresAnotherReconciliation() {
        var remote = new FakeRemote();
        var pending = new HashSet<String>();
        var local = new AtomicReference<Map<String, ?>>(Map.of(SCREENSHOT, true));
        remote.afterWrite = () -> local.set(Map.of(SCREENSHOT, false, BLUETOOTH, true));

        assertFalse(PreferenceSync.reconcileOnce(local::get, remote::open, pending));
        assertEquals(Set.of(SCREENSHOT, BLUETOOTH), pending);
        assertEquals(Map.of(SCREENSHOT, true), remote.saved);
        assertTrue(PreferenceSync.reconcileOnce(local::get, remote::open, pending));
        assertEquals(local.get(), remote.saved);
    }

    @Test
    public void syncsBackTapActionAndClearsItsTemporaryScopeFlag() {
        String action = "pref_key_controls_gesture_double_backtap_action";
        String flag = PreferenceSync.LIMITED_BACK_TAP_SCOPE;
        var remote = new FakeRemote();
        var pending = new HashSet<String>();
        var local = new AtomicReference<Map<String, ?>>(Map.of(action, 6, flag, true));
        assertTrue(PreferenceSync.reconcileOnce(local::get, remote::open, pending));
        assertEquals(Map.of(action, 6, flag, true), remote.saved);
        local.set(Map.of(action, 1));
        assertTrue(PreferenceSync.reconcileOnce(local::get, remote::open, pending));
        assertEquals(Map.of(action, 1), remote.saved);
    }

    private static final class FakeRemote {
        private Map<String, Object> saved = Map.of();
        private boolean persistWrites = true;
        private Runnable afterWrite = () -> {};
        private int opens;

        SharedPreferences open() {
            opens++;
            var client = new HashMap<>(saved);
            return (SharedPreferences) Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),
                    new Class<?>[]{SharedPreferences.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "getAll" -> Map.copyOf(client);
                        case "edit" -> editor(client);
                        default -> throw new AssertionError(method.getName());
                    });
        }

        private SharedPreferences.Editor editor(Map<String, Object> client) {
            return (SharedPreferences.Editor) Proxy.newProxyInstance(SharedPreferences.Editor.class.getClassLoader(),
                    new Class<?>[]{SharedPreferences.Editor.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "putBoolean", "putInt", "putString" -> client.put((String) args[0], args[1]);
                            case "remove" -> client.remove((String) args[0]);
                            case "commit" -> {
                                if (persistWrites) saved = Map.copyOf(client);
                                afterWrite.run();
                                return true;
                            }
                            default -> throw new AssertionError(method.getName());
                        }
                        return proxy;
                    });
        }
    }
}
