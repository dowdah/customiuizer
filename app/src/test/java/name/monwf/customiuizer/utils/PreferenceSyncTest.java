package name.monwf.customiuizer.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import name.monwf.customiuizer.mods.eufixer.EuFixerPrefs;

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
    public void syncsBackTapActionWithoutLimitedScopeFlag() {
        String action = "pref_key_controls_gesture_double_backtap_action";
        var remote = new FakeRemote();
        var pending = new HashSet<String>();
        var local = new AtomicReference<Map<String, ?>>(Map.of(action, 6));
        assertTrue(PreferenceSync.reconcileOnce(local::get, remote::open, pending));
        assertEquals(Map.of(action, 6), remote.saved);
        local.set(Map.of(action, 1));
        assertTrue(PreferenceSync.reconcileOnce(local::get, remote::open, pending));
        assertEquals(Map.of(action, 1), remote.saved);
    }

    @Test
    public void syncsAllEuFixerFeatureKeysAndExcludesUiActionKeys() {
        Map<String, Object> desired = new HashMap<>();
        for (String key : EuFixerPrefs.ALL_FEATURE_KEYS) {
            assertTrue("Expected feature key: " + key, PreferenceSync.isFeatureKey(key));
            desired.put(key, true);
        }
        desired.put("pref_key_eufixer_ui_smartcards_status", "ready");
        desired.put("pref_key_eufixer_ui_restart_weather", "clicked");
        assertFalse(PreferenceSync.isFeatureKey("pref_key_eufixer_ui_smartcards_status"));
        assertFalse(PreferenceSync.isFeatureKey("pref_key_eufixer_ui_restart_weather"));

        var remote = new FakeRemote();
        var pending = new HashSet<String>();
        assertTrue(PreferenceSync.reconcileOnce(() -> desired, remote::open, pending));
        assertEquals(EuFixerPrefs.ALL_FEATURE_KEYS.size(), remote.saved.size());
        for (String key : EuFixerPrefs.ALL_FEATURE_KEYS) {
            assertEquals(Boolean.TRUE, remote.saved.get(key));
        }
        assertFalse(remote.saved.containsKey("pref_key_eufixer_ui_smartcards_status"));
    }

    @Test
    public void inputMethodPackageAcceptsNullFlatAndSlashFlattenedValues() {
        assertNull(PreferenceSync.resolveIme(null));
        assertNull(PreferenceSync.resolveIme(() -> null));
        assertNull(PreferenceSync.resolveIme(() -> ""));
        assertNull(PreferenceSync.resolveIme(() -> "   "));
        assertNull(PreferenceSync.resolveIme(() -> "/com.example.Empty"));
        assertEquals("com.baidu.input_mi",
                PreferenceSync.resolveIme(() -> "com.baidu.input_mi"));
        String flattened = "com.sohu.inputmethod.sogou.xiaomi/com.sohu.inputmethod.sogou.xiaomi.SogouIME";
        String resolved = PreferenceSync.resolveIme(() -> flattened);
        assertEquals("com.sohu.inputmethod.sogou.xiaomi", resolved);
        assertEquals(Set.of("com.android.systemui", "com.sohu.inputmethod.sogou.xiaomi"),
                ScopeAudit.targets(Map.of("pref_key_controls_volumecursor", true), resolved).keySet());
        assertEquals("com.google.android.inputmethod.latin",
                PreferenceSync.resolveIme(() ->
                        "  com.google.android.inputmethod.latin/com.google.android.inputmethod.latin.LatinIME  "));
    }

    @Test
    public void inputMethodReadFailureRemainsUnknown() {
        String denied = PreferenceSync.resolveIme(() -> {
            throw new SecurityException("denied");
        });
        String unavailable = PreferenceSync.resolveIme(() -> {
            throw new IllegalStateException("setting unavailable");
        });
        assertNull(denied);
        assertNull(unavailable);

        var gboard = Map.of("pref_key_various_gboardpadding_port", 12);
        assertEquals(Set.of("pref_key_various_gboardpadding_port"), ScopeAudit.unresolved(gboard, denied));
        assertEquals(Set.of("pref_key_various_gboardpadding_port"), ScopeAudit.unresolved(gboard, unavailable));
        var cursor = Map.of("pref_key_controls_volumecursor", true);
        assertEquals(Set.of("com.android.systemui"), ScopeAudit.targets(cursor, denied).keySet());
        assertEquals(Set.of("pref_key_controls_volumecursor"), ScopeAudit.unresolved(cursor, denied));
    }

    @Test
    public void syncsShowUnverifiedKeyRemotelyWithoutTreatingItAsFeatureKey() {
        String key = FeatureCatalog.SHOW_UNVERIFIED_KEY;
        assertFalse(PreferenceSync.isFeatureKey(key));
        assertTrue(PreferenceSync.isRemoteKey(key));
        assertFalse(PreferenceSync.isRemoteKey("pref_key_miuizer_locale"));
        assertFalse(PreferenceSync.isRemoteKey("pref_key_eufixer_ui_smartcards_status"));
        assertFalse(PreferenceSync.isRemoteKey("pref_key_systemui_restart_time"));
        assertFalse(PreferenceSync.isFeatureKey(null));
        assertFalse(PreferenceSync.isRemoteKey(null));

        assertEquals(Set.of(key), PreferenceSync.differences(Map.of(key, true), Map.of()));
        assertEquals(Set.of(key), PreferenceSync.differences(Map.of(key, false), Map.of(key, true)));

        var remote = new FakeRemote();
        var pending = new HashSet<String>();
        var local = new AtomicReference<Map<String, ?>>(Map.of(key, true, SCREENSHOT, true));
        assertTrue(PreferenceSync.reconcileOnce(local::get, remote::open, pending));
        assertEquals(Boolean.TRUE, remote.saved.get(key));
        assertEquals(Boolean.TRUE, remote.saved.get(SCREENSHOT));

        local.set(Map.of(key, false, SCREENSHOT, true));
        assertTrue(PreferenceSync.reconcileOnce(local::get, remote::open, pending));
        assertEquals(Boolean.FALSE, remote.saved.get(key));
    }

    @Test
    public void inputMethodReadDoesNotSwallowErrors() {
        assertThrows(AssertionError.class, () -> PreferenceSync.resolveIme(() -> {
            throw new AssertionError("must propagate");
        }));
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
