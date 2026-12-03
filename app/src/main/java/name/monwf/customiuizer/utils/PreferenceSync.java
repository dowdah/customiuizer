package name.monwf.customiuizer.utils;

import android.content.SharedPreferences;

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

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class PreferenceSync implements XposedServiceHelper.OnServiceListener {
    public enum Status { DISCONNECTED, PENDING, SYNCED, RETRYING }

    private static final String GROUP = AppHelper.prefsName + "_remote";
    private static final long BATCH_DELAY_MS = 150;
    private static final long RETRY_DELAY_MS = 3000;

    private final SharedPreferences local;
    private final MutableLiveData<Status> status = new MutableLiveData<>(Status.DISCONNECTED);
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private final Set<String> unacknowledged = new HashSet<>();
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
            SharedPreferences remote = service.getRemotePreferences(GROUP);
            Map<String, ?> desired = local.getAll();
            Map<String, ?> current = remote.getAll();
            Set<String> changed = differences(desired, current);
            changed.addAll(unacknowledged);
            unacknowledged.addAll(changed);
            if (!changed.isEmpty()) {
                SharedPreferences.Editor editor = remote.edit();
                for (String key : changed) {
                    Object value = desired.get(key);
                    if (value == null) editor.remove(key);
                    else put(editor, key, value);
                }
                // API 101 updates its local cache before committing to the service.
                // Keep every unacknowledged key until the Binder commit returns successfully.
                if (!editor.commit()) throw new IllegalStateException("LSPosed rejected preference write");
                if (!differences(desired, remote.getAll()).isEmpty()) {
                    throw new IllegalStateException("LSPosed preference cache differs after commit");
                }
            }
            unacknowledged.clear();
            status.postValue(Status.SYNCED);
        } catch (RuntimeException e) {
            AppHelper.log("PreferenceSync", e.getClass().getSimpleName() + ": " + e.getMessage());
            status.postValue(Status.RETRYING);
            pending = worker.schedule(this::reconcile, RETRY_DELAY_MS, TimeUnit.MILLISECONDS);
        }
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
