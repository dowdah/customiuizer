package name.monwf.customiuizer.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import androidx.annotation.Keep;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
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

    /**
     * Immutable view of one scope observation. The UI receives the effective preferences and
     * input-method package computed by the same worker read as the snapshot, so it never has to
     * query the service or resolve the input method on the main thread.
     */
    public record ScopeState(ScopeAudit.Snapshot snapshot,
                             Map<String, Object> effectivePreferences,
                             String ime,
                             Set<String> unresolved) {
        public ScopeState {
            Objects.requireNonNull(snapshot, "snapshot");
            effectivePreferences = effectivePreferences == null
                    ? Map.of()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(effectivePreferences));
            unresolved = unresolved == null || unresolved.isEmpty()
                    ? Set.of()
                    : Collections.unmodifiableSet(new LinkedHashSet<>(unresolved));
        }

        public boolean known() {
            return snapshot.known();
        }

        public Map<String, Set<String>> missing() {
            return snapshot.missing();
        }
    }

    public static final String LIMITED_BACK_TAP_SCOPE = "pref_key_controls_nuwa_limited_backtap_framework";
    private static final String GROUP = AppHelper.prefsName + "_remote";
    private static final long BATCH_DELAY_MS = 150;
    private static final long RETRY_DELAY_MS = 3000;

    private final SharedPreferences local;
    private final Supplier<String> imeSource;
    private final MutableLiveData<Status> status = new MutableLiveData<>(Status.DISCONNECTED);
    private final ScopeAudit.Tracker scopeTracker = new ScopeAudit.Tracker();
    private final MutableLiveData<ScopeAudit.Snapshot> scope = new MutableLiveData<>(scopeTracker.snapshot());
    private final MutableLiveData<ScopeState> scopeState = new MutableLiveData<>();
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private final Set<String> unacknowledged = new HashSet<>();
    @Keep // Android keeps only a weak reference; the release shrinker must retain the owner field.
    private final SharedPreferences.OnSharedPreferenceChangeListener listener =
            (preferences, key) -> {
                if (key == null || isRemoteKey(key)) worker.execute(() -> schedule(BATCH_DELAY_MS));
            };
    private XposedService service;
    private long serviceGeneration;
    private ScheduledFuture<?> pending;

    public PreferenceSync(SharedPreferences local) {
        this(local, (Context) null);
    }

    public PreferenceSync(SharedPreferences local, Context context) {
        this(local, context == null ? null : () -> Settings.Secure.getString(
                context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD));
    }

    PreferenceSync(SharedPreferences local, Supplier<String> imeSource) {
        this.local = local;
        this.imeSource = imeSource;
        local.registerOnSharedPreferenceChangeListener(listener);
        XposedServiceHelper.registerListener(this);
    }

    public LiveData<Status> status() {
        return status;
    }

    public LiveData<ScopeAudit.Snapshot> scope() {
        return scope;
    }

    public LiveData<ScopeState> scopeState() {
        return scopeState;
    }

    public void requestSync() {
        worker.execute(() -> schedule(BATCH_DELAY_MS));
    }

    public void refreshScope() {
        worker.execute(() -> {
            if (service == null) {
                publishScope(scopeTracker.snapshot());
                return;
            }
            readScope(serviceGeneration);
        });
    }

    @Override
    public void onServiceBind(XposedService bound) {
        synchronized (scopeTracker) {
            long binding = scopeTracker.bind(bound);
            invalidateScope();
            worker.execute(() -> {
                if (binding != scopeTracker.generation()) return;
                service = bound;
                serviceGeneration = binding;
                AppHelper.moduleActive = true;
                schedule(0);
                readScope(binding);
            });
        }
    }

    @Override
    public void onServiceDied(XposedService dead) {
        synchronized (scopeTracker) {
            if (!scopeTracker.disconnect(dead)) return;
            invalidateScope();
            worker.execute(() -> {
                service = null;
                AppHelper.moduleActive = false;
                schedule(0);
            });
        }
    }

    // Callback thread: do not read preferences, IME settings or Binder here.
    private void invalidateScope() {
        ScopeAudit.Snapshot unknown = scopeTracker.snapshot();
        scope.postValue(unknown);
        scopeState.postValue(new ScopeState(unknown, Map.of(), null, Set.of()));
    }

    private void readScope(long generation) {
        if (generation != scopeTracker.generation()) return;
        Map<String, Object> effective = ScopeAudit.effectivePreferences(local.getAll());
        String ime = currentIme();
        ScopeAudit.Snapshot next;
        try {
            XposedService current = service;
            if (current == null) {
                next = scopeTracker.unknown(generation);
            } else {
                Set<String> granted = copyScope(current.getScope());
                next = scopeTracker.publish(generation, granted, effective, ime);
            }
        } catch (RuntimeException | LinkageError e) {
            AppHelper.log("PreferenceSync", "scope: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            next = scopeTracker.unknown(generation);
        }
        if (next.generation() == generation) publishScope(next, effective, ime);
    }

    private void publishScope(ScopeAudit.Snapshot snapshot) {
        publishScope(snapshot, ScopeAudit.effectivePreferences(local.getAll()), currentIme());
    }

    private void publishScope(ScopeAudit.Snapshot snapshot, Map<String, Object> effective, String ime) {
        ScopeState state = new ScopeState(snapshot, effective, ime, ScopeAudit.unresolved(effective, ime));
        synchronized (scopeTracker) {
            if (snapshot != scopeTracker.snapshot()) return;
            scope.postValue(snapshot);
            scopeState.postValue(state);
        }
    }

    static Set<String> copyScope(List<String> raw) {
        return raw == null ? null : new HashSet<>(raw);
    }

    private String currentIme() {
        return resolveIme(imeSource);
    }

    static String resolveIme(Supplier<String> flattenedInputMethod) {
        if (flattenedInputMethod == null) return null;
        try {
            String flattened = flattenedInputMethod.get();
            if (flattened == null) return null;
            String value = flattened.trim();
            int separator = value.indexOf('/');
            String pkg = (separator >= 0 ? value.substring(0, separator) : value).trim();
            return pkg.isEmpty() ? null : pkg;
        } catch (RuntimeException ignored) {
            return null;
        }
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
            clearLegacyLimitedFrameworkFlags();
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

    private void clearLegacyLimitedFrameworkFlags() {
        boolean hasChargeFlag = local.contains(ChargingWakePolicy.LIMITED_FRAMEWORK);
        boolean hasBackTapFlag = local.contains(LIMITED_BACK_TAP_SCOPE);
        if (!hasChargeFlag && !hasBackTapFlag) return;
        SharedPreferences.Editor editor = local.edit();
        if (hasChargeFlag) editor.remove(ChargingWakePolicy.LIMITED_FRAMEWORK);
        if (hasBackTapFlag) editor.remove(LIMITED_BACK_TAP_SCOPE);
        editor.apply();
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
        keys.removeIf(key -> !isRemoteKey(key) || Objects.equals(desired.get(key), current.get(key)));
        return keys;
    }

    public static boolean isRemoteKey(String key) {
        return key != null && (FeatureCatalog.SHOW_UNVERIFIED_KEY.equals(key) || isFeatureKey(key));
    }

    public static boolean isFeatureKey(String key) {
        return key != null
                && !key.equals("pref_key_systemui_restart_time")
                && !key.startsWith("pref_key_eufixer_ui_")
                && (key.startsWith("pref_key_system_") || key.startsWith("pref_key_systemui_")
                || key.startsWith("pref_key_controls_") || key.startsWith("pref_key_launcher_")
                || key.startsWith("pref_key_various_") || key.startsWith("pref_key_eufixer_"));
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
