package name.monwf.customiuizer.mods;

import static name.monwf.customiuizer.mods.utils.XposedHelpers.*;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.MiuiMultiWindowUtils;

import java.util.Map;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam;
import miui.app.MiuiFreeFormManager;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.WindowBounds;
import name.monwf.customiuizer.mods.utils.WindowHistory;

/** A request is eligible only after System has checked its pre-resolution intent and sender.
 * Never infer ownership from the next freeform callback for the same package. */
public final class GlobalWindowPlacement {
    public static final String KEY = "system_fw_remember_global_window";
    public static final String FILE = "butian_window_history";
    private static final String WM = "com.android.server.wm.";
    private static final Map<Object,Owner> requests = new WeakHashMap<>();
    private static final Map<Object,Owner> tasks = new WeakHashMap<>();
    private static volatile SharedPreferences storage;
    private static volatile boolean installed;
    private static Handler handler;
    private static final class Owner {
        final int user;
        final String pkg;
        final boolean landscape;
        final String key;
        int generation;
        Owner(int user, String pkg, boolean landscape) {
            this.user = user;
            this.pkg = pkg;
            this.landscape = landscape;
            this.key = WindowHistory.key(user, pkg, landscape);
        }
    }

    private GlobalWindowPlacement() {}

    public static boolean enabled() {
        return installed && storage != null && MainModule.mPrefs.getBoolean(KEY, false);
    }

    private static synchronized void clear() {
        requests.clear();
        if (handler != null) handler.removeCallbacksAndMessages(null);
        tasks.clear();
        if (storage != null) storage.edit().clear().apply();
    }

    public static void install(SystemServerStartingParam param) {
        ClassLoader loader = param.getClassLoader();
        ModuleHelper.observePreferenceChange(key -> {
            if (("pref_key_" + KEY).equals(key) && !MainModule.mPrefs.getBoolean(KEY, false)) clear();
        });
        ModuleHelper.findAndHookMethodSilently(WM + "ActivityTaskManagerService", loader, "onSystemReady",
                new MethodHook() {
                    @Override protected void after(MethodHookParam hook) {
                        try {
                            Context context = (Context) getObjectField(hook.getThisObject(), "mContext");
                            handler = new Handler(Looper.getMainLooper());
                            storage = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
                            if (!MainModule.mPrefs.getBoolean(KEY, false)) clear();
                        } catch (Throwable ignored) { storage = null; }
                    }
                });
        if (!MainModule.mPrefs.getBoolean(KEY, false)) return;
        // ActivityStarter pools Request objects. A rejected launch may never reach postStart.
        boolean reset = ModuleHelper.findAndHookMethodSilently(WM + "ActivityStarter$Request", loader,
                "reset", new MethodHook() {
                    @Override protected void before(MethodHookParam hook) {
                        forgetRequest(hook.getThisObject());
                    }
                });
        boolean outcome = ModuleHelper.findAndHookMethodSilently(WM + "ActivityStarter", loader,
                "postStartActivityProcessing", WM + "ActivityRecord", int.class, WM + "Task", new MethodHook() {
                    @Override protected void after(MethodHookParam hook) {
                        if (!enabled()) return;
                        try {
                            Object starter = hook.getThisObject();
                            Object record = hook.getArgs()[0];
                            Object task = record == null ? null : callMethod(record, "getTask");
                            if (task == null) task = getObjectField(starter, "mTargetTask");
                            bind(getObjectField(starter, "mRequest"), task, (int) hook.getArgs()[1]);
                        } catch (Throwable ignored) { /* Unsupported request structure. */ }
                    }
                });
        boolean bounds = ModuleHelper.findAndHookMethodSilently(WM + "Task", loader, "onConfigurationChanged",
                Configuration.class, new MethodHook() {
                    @Override protected void after(MethodHookParam hook) {
                        if (enabled()) onTaskChanged(hook.getThisObject());
                    }
                });
        installed = reset && outcome && bounds;
    }

    static synchronized void forgetRequest(Object request) {
        requests.remove(request);
    }

    private static void onTaskChanged(Object task) {
        Owner owner;
        synchronized (GlobalWindowPlacement.class) {
            owner = tasks.get(task);
        }
        if (owner == null) return;
        boolean split;
        try {
            split = (boolean) callMethod(task, "inSplitScreenWindowingMode")
                    || (int) callMethod(task, "getWindowingMode") == 6;
        } catch (Throwable ignored) { return; }
        synchronized (GlobalWindowPlacement.class) {
            if (tasks.get(task) != owner) return;
            // Split exit can transiently report fullscreen. Resume tracking only after
            // a fresh, attributable launch. Preserve the last stable ordinary mode.
            if (split) {
                tasks.remove(task);
                handler.removeCallbacksAndMessages(owner);
            } else schedule(task);
        }
    }

    static ActivityOptions begin(Object request, Context context, int user, String pkg, boolean forceShare) {
        if (!enabled()) return null;
        int orientation = context.getResources().getConfiguration().orientation;
        if (orientation != Configuration.ORIENTATION_PORTRAIT
                && orientation != Configuration.ORIENTATION_LANDSCAPE) return null;
        Owner owner = new Owner(user, pkg, orientation == Configuration.ORIENTATION_LANDSCAPE);
        WindowBounds saved;
        synchronized (GlobalWindowPlacement.class) {
            if (!enabled()) return null;
            requests.put(request, owner);
            if (forceShare || !"freeform".equals(storage.getString(owner.key + ":mode", null))) return null;
            saved = WindowBounds.decode(storage.getString(owner.key, null));
        }
        if (saved == null) return null;
        // Task callbacks can arrive under the WM lock. Do not hold our lock across WM calls.
        ActivityOptions options = MiuiMultiWindowUtils.getActivityOptions(context, pkg, true,
                Math.max(0, saved.left()), Math.max(0, saved.top()));
        synchronized (GlobalWindowPlacement.class) {
            return enabled() && requests.get(request) == owner ? options : null;
        }
    }

    private static synchronized void bind(Object request, Object task, int result) {
        Owner owner = requests.remove(request);
        if (task == null) return;
        // Reused tasks, including a notification reusing the same Activity, lose the old association.
        Owner old = tasks.remove(task);
        if (old != null && handler != null) handler.removeCallbacksAndMessages(old);
        if (!enabled() || owner == null || (result != 0 && result != 2 && result != 3)) return;
        tasks.put(task, owner);
        schedule(task);
    }

    private static synchronized void schedule(Object task) {
        Owner owner = tasks.get(task);
        if (owner == null || handler == null) return;
        int generation = ++owner.generation;
        handler.removeCallbacksAndMessages(owner);
        handler.postDelayed(() -> {
            try { sample(task, owner, generation); }
            catch (Throwable ignored) { /* Never change a task when a ROM field is missing. */ }
        }, owner, 700);
    }

    private static void sample(Object task, Owner owner, int generation) {
        synchronized (GlobalWindowPlacement.class) {
            if (!enabled() || tasks.get(task) != owner || generation != owner.generation) return;
        }
        Object service = getObjectField(task, "mAtmService");
        WindowBounds saved = null;
        synchronized (getObjectField(service, "mGlobalLock")) {
            Object top = callMethod(task, "getTopNonFinishingActivity");
            int mode = (int) callMethod(task, "getWindowingMode");
            if (top == null || !owner.pkg.equals(getObjectField(top, "packageName"))
                    || !WindowHistory.trackable(owner.user, getIntField(task, "mUserId"),
                            (int) callMethod(service, "getCurrentUserId"), (int) callMethod(task, "getDisplayId"),
                            mode, (boolean) callMethod(task, "inSplitScreenWindowingMode"))
                    || !(boolean) callMethod(task, "isVisibleRequested") || !(boolean) callMethod(task, "isVisible")
                    || (boolean) callMethod(service, "isInSplitScreenWindowingMode")
                    || (boolean) callMethod(getObjectField(task, "mTransitionController"), "inTransition", task)) return;
            Context context = (Context) getObjectField(service, "mContext");
            int orientation = context.getResources().getConfiguration().orientation;
            if (orientation != (owner.landscape ? Configuration.ORIENTATION_LANDSCAPE
                    : Configuration.ORIENTATION_PORTRAIT)) return;
            if (mode == 5) {
                Object manager = getObjectField(service, "mMiuiFreeFormManagerService");
                Object stack = callMethod(manager, "getMiuiFreeFormActivityStack", callMethod(task, "getRootTaskId"));
                if (stack == null) return;
                Object value = callMethod(stack, "getMiuiFreeFormStackInfo");
                if (!(value instanceof MiuiFreeFormManager.MiuiFreeFormStackInfo info)
                        || info.inPinMode || !info.isInFreeFormMode() || info.isInMiniFreeFormMode()
                        || info.displayId != 0 || info.userId != owner.user || !owner.pkg.equals(info.packageName)) return;
                Rect r = info.bounds;
                if (r == null || r.isEmpty()) return;
                saved = new WindowBounds(r.left, r.top, r.right, r.bottom);
            } else if (mode != 1) return;
        }
        synchronized (GlobalWindowPlacement.class) {
            if (!enabled() || tasks.get(task) != owner || generation != owner.generation) return;
            SharedPreferences.Editor editor = storage.edit();
            if (saved == null) editor.remove(owner.key).putString(owner.key + ":mode", "fullscreen");
            else editor.putString(owner.key, saved.encode()).putString(owner.key + ":mode", "freeform");
            editor.apply();
        }
    }
}
