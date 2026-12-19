package name.monwf.customiuizer.mods;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.util.MiuiMultiWindowUtils;

import miui.app.IFreeformCallback;
import miui.app.MiuiFreeFormManager;

import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.WindowBounds;
import name.monwf.customiuizer.mods.utils.WindowHistory;
import name.monwf.customiuizer.mods.utils.XposedHelpers;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam;

/**
 * Android 16 freeform launch paths do not expose a reliable ordinary-vs-notification/explicit
 * source discriminator before windowing mode is chosen. Automatic history takeover is therefore
 * fail-closed: no observer, no history writes and no activity-option rewrite. Native windowing
 * and the separate notification/tile/share request paths remain authoritative.
 */
public final class GlobalWindowPlacement {
    public static final String KEY = "system_fw_remember_global_window";
    public static final String FILE = "butian_window_history";
    private static final String MODE_SUFFIX = ":mode";
    private static final String MODE_FREEFORM = "freeform";
    private static final String MODE_FULLSCREEN = "fullscreen";

    private static Context sContext;
    private static IFreeformCallback sCallback;
    private static boolean sEnabled;

    private GlobalWindowPlacement() {}

    /** Kept explicit so install and restore cannot silently claim unsupported automatic takeover. */
    public static boolean isAutomaticTakeoverSupported() {
        return false;
    }

    private static void logWindow(String message) {
        try {
            android.util.Log.e("ButianWindow", "ButianWindow " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianWindow " + message);
        } catch (Throwable ignored) {
        }
    }

    public static void install(SystemServerStartingParam param) {
        if (!isAutomaticTakeoverSupported()) {
            logWindow("automaticTakeover=disabled reason=unclassified_launch_source nativeOnly=true");
            return;
        }
        ModuleHelper.findAndHookMethodSilently("com.android.server.wm.ActivityTaskManagerService",
                param.getClassLoader(), "onSystemReady", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam hook) throws Throwable {
                        Object value = ModuleHelper.getObjectFieldSilently(hook.getThisObject(), "mContext");
                        if (value instanceof Context context) {
                            sContext = context.getApplicationContext() != null ? context.getApplicationContext() : context;
                            syncEnabled();
                        }
                    }
                });
        ModuleHelper.observePreferenceChange(new ModuleHelper.PreferenceObserver() {
            @Override
            public void onChange(String key) {
                if (("pref_key_" + KEY).equals(key)) syncEnabled();
            }
        });
    }

    private static SharedPreferences storage(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static void syncEnabled() {
        boolean enabled = MainModule.mPrefs.getBoolean(KEY, false);
        if (!enabled) {
            sEnabled = false;
            stopObserver();
            if (sContext != null) storage(sContext).edit().clear().apply();
            return;
        }
        if (sEnabled) return;
        sEnabled = true;
        if (sContext != null) startObserver(sContext);
    }

    private static void startObserver(Context context) {
        if (sCallback != null) return;
        IFreeformCallback observer = new IFreeformCallback.Stub() {
            @Override
            public void dispatchFreeFormStackModeChanged(int action, MiuiFreeFormManager.MiuiFreeFormStackInfo info) {
                try {
                    onFreeformChanged(action, info);
                } catch (Throwable t) {
                    XposedHelpers.log("Global window placement callback: " + t.getClass().getSimpleName());
                }
            }
        };
        try {
            MiuiFreeFormManager.registerFreeformCallback(observer);
            sCallback = observer;
        } catch (Throwable t) {
            sCallback = null;
            XposedHelpers.log("Global window placement observer unavailable: " + t.getClass().getSimpleName());
        }
    }

    private static void stopObserver() {
        IFreeformCallback callback = sCallback;
        sCallback = null;
        if (callback == null) return;
        try {
            MiuiFreeFormManager.unregisterFreeformCallback(callback);
        } catch (Throwable t) {
            XposedHelpers.log("Global window placement unregister: " + t.getClass().getSimpleName());
        }
    }

    private static void onFreeformChanged(int action, MiuiFreeFormManager.MiuiFreeFormStackInfo info) {
        if (!sEnabled || info == null || sContext == null || !MainModule.mPrefs.getBoolean(KEY, false)) return;
        if (sContext.getDisplay() == null || info.displayId != sContext.getDisplay().getDisplayId()) return;
        String pkg = info.packageName;
        if (pkg == null || pkg.isEmpty()) return;
        int userId = info.userId;
        if (userId < 0) return;
        Configuration configuration = sContext.getResources().getConfiguration();
        if (configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
                && configuration.orientation != Configuration.ORIENTATION_PORTRAIT) return;
        boolean landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE;
        String key = WindowHistory.key(userId, pkg, landscape);
        SharedPreferences preferences = storage(sContext);
        if (action == MiuiFreeFormManager.ACTION_FREEFORM_TO_FULLSCREEN
                || action == MiuiFreeFormManager.ACTION_MINIFREEFORM_TO_FULLSCREEN) {
            preferences.edit().remove(key).putString(key + MODE_SUFFIX, MODE_FULLSCREEN).apply();
            return;
        }
        if (!info.isInFreeFormMode() || info.inPinMode || info.isInMiniFreeFormMode()) return;
        WindowBounds bounds = boundsOf(info.bounds);
        if (bounds == null) return;
        WindowBounds clamped = clampOrigin(sContext, bounds);
        preferences.edit()
                .putString(key, clamped.encode())
                .putString(key + MODE_SUFFIX, MODE_FREEFORM)
                .apply();
    }

    private static WindowBounds boundsOf(Rect rect) {
        return rect == null ? null : new WindowBounds(rect.left, rect.top, rect.right, rect.bottom);
    }

    /** Only the top-left is restored; MIUI keeps deciding the actual window size. */
    private static WindowBounds clampOrigin(Context context, WindowBounds bounds) {
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        int left = Math.max(0, Math.min(bounds.left(), Math.max(0, width - 1)));
        int top = Math.max(0, Math.min(bounds.top(), Math.max(0, height - 1)));
        return new WindowBounds(left, top, left + Math.max(1, bounds.right() - bounds.left()),
                top + Math.max(1, bounds.bottom() - bounds.top()));
    }

    /**
     * Restores a previously stable ordinary freeform launch when no explicit mode or
     * notification placement applies. Unsupported contexts fail closed to native options.
     */
    public static ActivityOptions restoreOptions(Context context, int user, String pkg,
                                                 boolean landscape, boolean explicit,
                                                 boolean notification, boolean eligible,
                                                 ActivityOptions nativeOptions) {
        if (!isAutomaticTakeoverSupported()) return nativeOptions;
        if (context == null || pkg == null || nativeOptions == null
                || context.getDisplay() == null || context.getDisplay().getDisplayId() != 0) return nativeOptions;
        if (!WindowHistory.restore(MainModule.mPrefs.getBoolean(KEY, false), explicit, notification, eligible)) {
            return nativeOptions;
        }
        String key = WindowHistory.key(user, pkg, landscape);
        SharedPreferences preferences = storage(context);
        if (!MODE_FREEFORM.equals(preferences.getString(key + MODE_SUFFIX, null))) return nativeOptions;
        WindowBounds saved = WindowBounds.decode(preferences.getString(key, null));
        if (saved == null) return nativeOptions;
        WindowBounds clamped = clampOrigin(context, saved);
        try {
            ActivityOptions placed = MiuiMultiWindowUtils.getActivityOptions(context, pkg,
                    true, clamped.left(), clamped.top());
            return placed != null ? placed : nativeOptions;
        } catch (Throwable t) {
            XposedHelpers.log("Global window placement restore: " + t.getClass().getSimpleName());
            return nativeOptions;
        }
    }

}
