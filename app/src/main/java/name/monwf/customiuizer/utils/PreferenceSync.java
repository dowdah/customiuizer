package name.monwf.customiuizer.utils;

import android.content.SharedPreferences;

import androidx.annotation.Keep;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import io.github.libxposed.service.FreshRemotePreferences;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class PreferenceSync implements XposedServiceHelper.OnServiceListener {
    public enum Status { DISCONNECTED, PENDING, SYNCED, RETRYING }

    public static final String LIMITED_BACK_TAP_SCOPE = "pref_key_controls_nuwa_limited_backtap_framework";
    private static final String GROUP = AppHelper.prefsName + "_remote";
    private static final long BATCH_DELAY_MS = 150;
    private static final long RETRY_DELAY_MS = 3000;

    private final SharedPreferences local;
    private final MutableLiveData<Status> status = new MutableLiveData<>(Status.DISCONNECTED);
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private final Set<String> unacknowledged = new HashSet<>();
    @Keep // Android keeps only a weak reference; the release shrinker must retain the owner field.
    private final SharedPreferences.OnSharedPreferenceChangeListener listener =
            (preferences, key) -> {
                if (key == null || isFeatureKey(key)) worker.execute(() -> schedule(BATCH_DELAY_MS));
            };
    private XposedService service;
    private ScheduledFuture<?> pending;

    public PreferenceSync(SharedPreferences local) {
        this.local = local;
        local.registerOnSharedPreferenceChangeListener(listener);
        XposedServiceHelper.registerListener(this);
    }

    public LiveData<Status> status() {
        return status;
    }

    public void requestSync() {
        worker.execute(() -> schedule(BATCH_DELAY_MS));
    }

    @Override
    public void onServiceBind(XposedService bound) {
        worker.execute(() -> {
            service = bound;
            AppHelper.moduleActive = true;
            schedule(0);
        });
    }

    @Override
    public void onServiceDied(XposedService dead) {
        worker.execute(() -> {
            if (service != dead) return;
            service = null;
            AppHelper.moduleActive = false;
            schedule(0);
        });
    }

    private void schedule(long delayMs) {
        if (pending != null) pending.cancel(false);
        if (service == null) {
            status.postValue(Status.DISCONNECTED);
            return;
        }
        status.postValue(Status.PENDING);
        pending = worker.schedule(this::reconcile, delayMs, TimeUnit.MILLISECONDS);
    }

    private void reconcile() {
        try {
            updateFrameworkScopeModes();
            if (reconcileOnce(local::getAll, () -> FreshRemotePreferences.open(service, GROUP), unacknowledged)) {
                status.postValue(Status.SYNCED);
            } else {
                schedule(BATCH_DELAY_MS);
            }
        } catch (RuntimeException e) {
            AppHelper.log("PreferenceSync", e.getClass().getSimpleName() + ": " + e.getMessage());
            status.postValue(Status.RETRYING);
            pending = worker.schedule(this::reconcile, RETRY_DELAY_MS, TimeUnit.MILLISECONDS);
        }
    }

    private void updateFrameworkScopeModes() {
        if (ChargingWakePolicy.hasFrameworkScope(service.getScope())) return;
        boolean noWake = ChargingWakePolicy.NO_WAKE.equals(
                local.getString(ChargingWakePolicy.MODE, ChargingWakePolicy.DEFAULT));
        boolean backTap = local.getInt("pref_key_controls_gesture_double_backtap_action", 1) > 1
                || local.getInt("pref_key_controls_gesture_triple_backtap_action", 1) > 1;
        SharedPreferences.Editor editor = local.edit();
        boolean changed = setLimitedScope(editor, ChargingWakePolicy.LIMITED_FRAMEWORK, noWake);
        changed |= setLimitedScope(editor, LIMITED_BACK_TAP_SCOPE, backTap);
        if (changed) editor.apply();
    }

    private boolean setLimitedScope(SharedPreferences.Editor editor, String key, boolean enabled) {
        if (local.getBoolean(key, false) == enabled) return false;
        if (enabled) editor.putBoolean(key, true);
        else editor.remove(key);
        return true;
    }

    static boolean reconcileOnce(Supplier<Map<String, ?>> local, Supplier<SharedPreferences> openRemote,
                                 Set<String> unacknowledged) {
        Map<String, ?> desired = local.get();
        SharedPreferences remote = openRemote.get();
        Map<String, ?> confirmed = remote.getAll();
        Set<String> changed = differences(desired, confirmed);
        unacknowledged.addAll(changed);
        if (!changed.isEmpty()) {
            SharedPreferences.Editor editor = remote.edit();
            for (String key : changed) {
                Object value = desired.get(key);
                if (value == null) editor.remove(key);
                else put(editor, key, value);
            }
            if (!editor.commit()) throw new IllegalStateException("LSPosed rejected preference write");
            confirmed = openRemote.get().getAll();
            if (!differences(desired, confirmed).isEmpty()) {
                throw new IllegalStateException("LSPosed readback differs after commit");
            }
        }
        // A fresh Binder snapshot also acknowledges a previous commit whose reply was lost.
        unacknowledged.clear();
        unacknowledged.addAll(differences(local.get(), confirmed));
        return unacknowledged.isEmpty();
    }

    static Set<String> differences(Map<String, ?> desired, Map<String, ?> current) {
        Set<String> keys = new HashSet<>(desired.keySet());
        keys.addAll(current.keySet());
        keys.removeIf(key -> !isFeatureKey(key) || Objects.equals(desired.get(key), current.get(key)));
        return keys;
    }

    public static boolean isFeatureKey(String key) {
        return !key.equals("pref_key_systemui_restart_time")
                && (key.startsWith("pref_key_system_") || key.startsWith("pref_key_systemui_")
                || key.startsWith("pref_key_controls_") || key.startsWith("pref_key_launcher_")
                || key.startsWith("pref_key_various_"));
    }

    @SuppressWarnings("unchecked")
    public static void put(SharedPreferences.Editor editor, String key, Object value) {
        if (value instanceof Boolean bool) editor.putBoolean(key, bool);
        else if (value instanceof Float number) editor.putFloat(key, number);
        else if (value instanceof Integer number) editor.putInt(key, number);
        else if (value instanceof Long number) editor.putLong(key, number);
        else if (value instanceof String text) editor.putString(key, text);
        else if (value instanceof Set<?> set) editor.putStringSet(key, (Set<String>) set);
        else throw new IllegalArgumentException("Unsupported preference type");
    }
}
