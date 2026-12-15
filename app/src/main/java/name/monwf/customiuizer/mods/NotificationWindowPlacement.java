package name.monwf.customiuizer.mods;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.MiuiMultiWindowUtils;

import java.util.HashSet;
import java.util.Set;

import miui.app.IFreeformCallback;
import miui.app.MiuiFreeFormManager;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.WindowBounds;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

final class NotificationWindowPlacement {
    private static final String KEY = "system_fw_remember_notification_window";
    private static final String FILE = "pengeek_notification_window_placement";
    private final Set<String> tracked = new HashSet<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private IFreeformCallback callback;
    private boolean polling;
    private int readyWindowPolls;

    ActivityOptions restore(Context context, String packageName, PendingIntent pending, ActivityOptions options) {
        if (!MainModule.mPrefs.getBoolean(KEY) || pending.getCreatorUserHandle() == null
                || context.getDisplay() == null || context.getDisplay().getDisplayId() != 0) return options;
        int userId = (int) XposedHelpers.callMethod(pending.getCreatorUserHandle(), "getIdentifier");
        String app = appKey(userId, pending.getCreatorPackage());
        if (app == null) return options;
        startObserving(context);
        tracked.add(app);
        ensurePolling(context);
        boolean landscape = context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        SharedPreferences preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        WindowBounds saved = WindowBounds.decode(preferences.getString(positionKey(app, landscape), null));
        if (saved == null) return options;
        // MIUI clamps the origin using the visual scale of its logical task rectangle.
        ActivityOptions placed = MiuiMultiWindowUtils.getActivityOptions(context, packageName,
                true, Math.max(0, saved.left()), Math.max(0, saved.top()));
        return placed != null ? placed : options;
    }

    private void startObserving(Context context) {
        if (callback != null) return;
        SharedPreferences preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        IFreeformCallback observer = new IFreeformCallback.Stub() {
            @Override
            public void dispatchFreeFormStackModeChanged(int action, MiuiFreeFormManager.MiuiFreeFormStackInfo info) {
                if (info == null || info.bounds == null || info.displayId != 0) return;
                main.post(() -> {
                    if (!MainModule.mPrefs.getBoolean(KEY) || !tracked.contains(appKey(info.userId, info.packageName))) return;
                    if (action == MiuiFreeFormManager.ACTION_FREEFORM_END_RESIZE && info.isInFreeFormMode()) {
                        Configuration configuration = info.configuration;
                        boolean landscape = configuration != null
                                ? configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                                : context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
                        remember(preferences, info, landscape);
                    }
                });
            }
        };
        try {
            MiuiFreeFormManager.registerFreeformCallback(observer);
            callback = observer;
        } catch (RuntimeException | LinkageError e) {
            XposedHelpers.log("Nuwa freeform placement observer: " + e.getClass().getSimpleName());
        }
    }

    private void ensurePolling(Context context) {
        readyWindowPolls = 4;
        if (polling) return;
        polling = true;
        SharedPreferences preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                boolean active = false;
                if (MainModule.mPrefs.getBoolean(KEY)) {
                    try {
                        for (var info : activeWindows()) {
                            if (!info.isInFreeFormMode() || info.inPinMode
                                    || !tracked.contains(appKey(info.userId, info.packageName))) continue;
                            boolean landscape = context.getResources().getConfiguration().orientation
                                    == Configuration.ORIENTATION_LANDSCAPE;
                            remember(preferences, info, landscape);
                            active = true;
                        }
                        if (active || readyWindowPolls-- > 0) {
                            main.postDelayed(this, 700);
                            return;
                        }
                    } catch (RuntimeException | LinkageError e) {
                        XposedHelpers.log("Nuwa freeform placement polling: " + e.getClass().getSimpleName());
                    }
                }
                polling = false;
            }
        }, 700);
    }

    private static java.util.List<MiuiFreeFormManager.MiuiFreeFormStackInfo> activeWindows() {
        var windows = MiuiFreeFormManager.getAllFreeFormStackInfosOnDisplay(0);
        return windows != null ? windows : java.util.List.of();
    }

    private static void remember(SharedPreferences preferences, MiuiFreeFormManager.MiuiFreeFormStackInfo info,
                                 boolean landscape) {
        Rect rect = info.bounds;
        String app = appKey(info.userId, info.packageName);
        if (app != null && rect != null && !rect.isEmpty()) {
            String key = positionKey(app, landscape);
            String encoded = bounds(rect).encode();
            if (!encoded.equals(preferences.getString(key, null))) preferences.edit().putString(key, encoded).apply();
        }
    }

    private static String appKey(int userId, String packageName) {
        return packageName == null || packageName.isEmpty() ? null : userId + ":" + packageName;
    }

    private static String positionKey(String app, boolean landscape) {
        return app + (landscape ? ":landscape" : ":portrait");
    }

    private static WindowBounds bounds(Rect rect) {
        return new WindowBounds(rect.left, rect.top, rect.right, rect.bottom);
    }
}
