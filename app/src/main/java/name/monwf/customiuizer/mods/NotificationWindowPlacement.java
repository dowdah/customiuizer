package name.monwf.customiuizer.mods;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.MiuiMultiWindowUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import miui.app.IFreeformCallback;
import miui.app.MiuiFreeFormManager;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.ChannelTarget;
import name.monwf.customiuizer.mods.utils.NotificationWindowTracker;
import name.monwf.customiuizer.mods.utils.WindowBounds;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

final class NotificationWindowPlacement {
    private static final String KEY = "system_fw_remember_notification_window";
    private static final String FILE = "pengeek_notification_window_placement";
    private static final long POLL_INTERVAL_MS = 700L;

    private final NotificationWindowTracker tracker = new NotificationWindowTracker();
    private final Handler main = new Handler(Looper.getMainLooper());
    private IFreeformCallback callback;
    private boolean polling;

    ActivityOptions restore(Context context, String packageName, PendingIntent pending,
                            ActivityOptions options, int notificationUserId) {
        if (!rememberEnabled() || context == null || pending == null || options == null
                || context.getDisplay() == null
                || context.getDisplay().getDisplayId() != NotificationWindowTracker.PRIMARY_DISPLAY) {
            return options;
        }
        int creatorUserId = NotificationCompatibility.userId(pending.getCreatorUserHandle());
        String creatorPackage = pending.getCreatorPackage();
        if (creatorUserId < 0 || notificationUserId != creatorUserId
                || !ChannelTarget.validPackage(creatorPackage)
                || !creatorPackage.equals(packageName)) {
            return options;
        }

        NotificationWindowTracker.Identity identity =
                new NotificationWindowTracker.Identity(creatorUserId, creatorPackage);
        beginTracking(context, identity);
        NotificationWindowTracker.Orientation orientation = displayOrientation(context);
        if (orientation == null) return options;

        SharedPreferences preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        WindowBounds saved = WindowBounds.decode(
                preferences.getString(positionKey(identity, orientation), null));
        if (saved == null) return options;
        try {
            // MIUI clamps the origin using the visual scale of its logical task rectangle.
            ActivityOptions placed = MiuiMultiWindowUtils.getActivityOptions(context, packageName,
                    true, Math.max(0, saved.left()), Math.max(0, saved.top()));
            return placed != null ? placed : options;
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification window restore: " + e.getClass().getSimpleName());
            return options;
        }
    }

    private void beginTracking(Context context, NotificationWindowTracker.Identity identity) {
        List<MiuiFreeFormManager.MiuiFreeFormStackInfo> baseline = activeWindows();
        if (baseline == null) return;
        Set<Integer> existingStackIds = new HashSet<>();
        for (var info : baseline) {
            if (info != null) existingStackIds.add(info.stackId);
        }
        if (!tracker.begin(identity, existingStackIds, SystemClock.uptimeMillis())) return;
        startObserving(context);
        ensurePolling(context);
    }

    private void startObserving(Context context) {
        if (callback != null) return;
        IFreeformCallback observer = new IFreeformCallback.Stub() {
            @Override
            public void dispatchFreeFormStackModeChanged(int action, MiuiFreeFormManager.MiuiFreeFormStackInfo info) {
                if (info == null) return;
                NotificationWindowTracker.Window window;
                WindowBounds bounds;
                try {
                    window = windowOf(info);
                    bounds = boundsOf(info.bounds);
                } catch (Throwable e) {
                    return;
                }
                int event = action;
                main.post(() -> onFreeformEvent(context, event, window, bounds));
            }
        };
        try {
            MiuiFreeFormManager.registerFreeformCallback(observer);
            callback = observer;
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa freeform placement observer: " + e.getClass().getSimpleName());
        }
    }

    private void onFreeformEvent(Context context, int action, NotificationWindowTracker.Window window,
                                 WindowBounds bounds) {
        if (!rememberEnabled()) {
            tracker.clear();
            stopObserving();
            return;
        }
        if (window.displayId() != NotificationWindowTracker.PRIMARY_DISPLAY) return;
        long now = SystemClock.uptimeMillis();
        if (endsTracking(action, window)) {
            tracker.onEnded(window, now);
            return;
        }
        NotificationWindowTracker.Position position =
                tracker.onActive(window, bounds, displayOrientation(context), now);
        remember(context, position);
    }

    private static boolean endsTracking(int action, NotificationWindowTracker.Window window) {
        return action == MiuiFreeFormManager.ACTION_FREEFORM_TO_FULLSCREEN
                || action == MiuiFreeFormManager.ACTION_FREEFORM_TO_MINIFREEFORM
                || action == MiuiFreeFormManager.ACTION_FREEFORM_PINED
                || action == MiuiFreeFormManager.ACTION_FREEFORM_PINED_TO_MINIFREEFORM_PINED
                || action == MiuiFreeFormManager.ACTION_MINIFREEFORM_TO_FULLSCREEN
                || action == MiuiFreeFormManager.ACTION_MINIFREEFORM_PINED
                || !window.freeform() || window.pinned() || window.mini();
    }

    private void ensurePolling(Context context) {
        if (polling) return;
        polling = true;
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!rememberEnabled()) {
                    tracker.clear();
                    polling = false;
                    stopObserving();
                    return;
                }
                long now = SystemClock.uptimeMillis();
                List<MiuiFreeFormManager.MiuiFreeFormStackInfo> windows = activeWindows();
                if (windows != null) {
                    Set<Integer> activeStackIds = new HashSet<>();
                    NotificationWindowTracker.Orientation orientation = displayOrientation(context);
                    for (var info : windows) {
                        if (info == null) continue;
                        activeStackIds.add(info.stackId);
                        NotificationWindowTracker.Window window;
                        WindowBounds bounds;
                        try {
                            window = windowOf(info);
                            bounds = boundsOf(info.bounds);
                        } catch (Throwable e) {
                            continue;
                        }
                        NotificationWindowTracker.Position position =
                                tracker.onActive(window, bounds, orientation, now);
                        remember(context, position);
                    }
                    tracker.retainActive(activeStackIds, now);
                }
                now = SystemClock.uptimeMillis();
                if (tracker.hasPending(now) || tracker.hasTracked()) {
                    main.postDelayed(this, POLL_INTERVAL_MS);
                } else {
                    polling = false;
                    stopObserving();
                }
            }
        }, POLL_INTERVAL_MS);
    }

    private static List<MiuiFreeFormManager.MiuiFreeFormStackInfo> activeWindows() {
        try {
            return MiuiFreeFormManager.getAllFreeFormStackInfosOnDisplay(
                    NotificationWindowTracker.PRIMARY_DISPLAY);
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa freeform placement query: " + e.getClass().getSimpleName());
            return null;
        }
    }

    private void stopObserving() {
        IFreeformCallback observer = callback;
        if (observer == null) return;
        callback = null;
        try {
            MiuiFreeFormManager.unregisterFreeformCallback(observer);
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa freeform placement unregister: " + e.getClass().getSimpleName());
        }
    }

    private static NotificationWindowTracker.Orientation displayOrientation(Context context) {
        if (context == null || context.getResources() == null) return null;
        int orientation = context.getResources().getConfiguration().orientation;
        if (orientation == Configuration.ORIENTATION_PORTRAIT) {
            return NotificationWindowTracker.Orientation.PORTRAIT;
        }
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            return NotificationWindowTracker.Orientation.LANDSCAPE;
        }
        return null;
    }

    private static NotificationWindowTracker.Window windowOf(
            MiuiFreeFormManager.MiuiFreeFormStackInfo info) {
        return new NotificationWindowTracker.Window(info.stackId, info.userId, info.packageName,
                info.displayId, info.isInFreeFormMode(), info.inPinMode, info.isInMiniFreeFormMode());
    }

    private static WindowBounds boundsOf(Rect rect) {
        return rect == null ? null : new WindowBounds(rect.left, rect.top, rect.right, rect.bottom);
    }

    private static void remember(Context context, NotificationWindowTracker.Position position) {
        if (position == null || !rememberEnabled()) return;
        try {
            SharedPreferences preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
            String key = positionKey(position.identity(), position.orientation());
            WindowBounds saved = WindowBounds.decode(preferences.getString(key, null));
            if (!NotificationWindowTracker.shouldPersist(position, saved)) return;
            String encoded = position.bounds().encode();
            if (!encoded.equals(preferences.getString(key, null))) {
                preferences.edit().putString(key, encoded).apply();
            }
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa freeform placement write: " + e.getClass().getSimpleName());
        }
    }

    private static boolean rememberEnabled() {
        return MainModule.mPrefs.getBoolean(KEY);
    }

    private static String positionKey(NotificationWindowTracker.Identity identity,
                                      NotificationWindowTracker.Orientation orientation) {
        return identity.userId() + ":" + identity.packageName()
                + (orientation == NotificationWindowTracker.Orientation.LANDSCAPE
                ? ":landscape" : ":portrait");
    }
}
