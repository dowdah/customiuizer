package name.monwf.customiuizer.mods;

import android.app.ActivityOptions;
import android.app.KeyguardManager;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.service.notification.NotificationListenerService.Ranking;
import android.service.notification.StatusBarNotification;
import android.util.MiuiMultiWindowUtils;
import android.view.View;

import java.lang.reflect.Method;
import java.util.AbstractList;
import java.util.List;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.NotificationLaunchScope;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

public final class NotificationCompatibility {
    private static final String ROW = "com.android.systemui.statusbar.notification.row.ExpandableNotificationRow";
    private static final String ENTRY = "com.android.systemui.statusbar.notification.collection.NotificationEntry";
    private static final String STARTER = "com.android.systemui.statusbar.phone.StatusBarNotificationActivityStarter";
    private static final String MINI_WINDOW = "com.android.systemui.statusbar.notification.policy.AppMiniWindowManagerImpl";

    private NotificationCompatibility() {}

    public static void install(PackageReadyParam param) {
        ClassLoader loader = param.getClassLoader();
        if (MainModule.mPrefs.getStringAsInt("system_expandnotifs", 1) > 1
                || MainModule.mPrefs.getStringAsInt("system_expandheadups", 1) > 1) {
            installExpansion(loader);
        }
        boolean remember = MainModule.mPrefs.getBoolean("system_fw_remember_notification_window");
        NotificationWindowPlacement placement = remember ? new NotificationWindowPlacement() : null;
        if (MainModule.mPrefs.getBoolean("system_notify_openinfw") || remember) {
            installClick(loader, placement);
        }
        if (MainModule.mPrefs.getBoolean("system_betterpopups_allowfloat")) {
            installSwipe(loader);
        }
    }

    private static void installExpansion(ClassLoader loader) {
        ModuleHelper.findAndHookMethodSilently(ROW, loader, "onNotificationUpdated", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                Object row = param.getThisObject();
                StatusBarNotification notification = notificationFromRow(row);
                if (notification == null || isOnKeyguard(row)
                        || !matchesExpansion("system_expandnotifs", notification.getPackageName())) return;
                boolean hasUserChoice = XposedHelpers.getBooleanField(row, "mHasUserChangedExpansion");
                if (!hasUserChoice) XposedHelpers.callMethod(row, "setSystemExpanded", true);
            }
        });
        ModuleHelper.findAndHookMethodSilently(ROW, loader, "setHeadsUp", boolean.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                View row = (View) param.getThisObject();
                if (!Boolean.TRUE.equals(param.getArgs()[0])) {
                    XposedHelpers.removeAdditionalInstanceField(row, "nuwaHeadsUpExpandedKey");
                    return;
                }
                StatusBarNotification notification = notificationFromRow(row);
                if (notification == null || isOnKeyguard(row)
                        || !matchesExpansion("system_expandheadups", notification.getPackageName())) return;
                String key = notification.getKey();
                row.postDelayed(() -> {
                    StatusBarNotification current = notificationFromRow(row);
                    if (current == null || !key.equals(current.getKey()) || isOnKeyguard(row)
                            || key.equals(XposedHelpers.getAdditionalInstanceField(row, "nuwaHeadsUpExpandedKey"))
                            || !Boolean.TRUE.equals(ModuleHelper.callMethodSilently(row, "isHeadsUpState"))
                            || !matchesExpansion("system_expandheadups", current.getPackageName())) return;
                    Object listener = XposedHelpers.getObjectField(row, "mExpandClickListener");
                    if (listener instanceof View.OnClickListener click) {
                        XposedHelpers.setAdditionalInstanceField(row, "nuwaHeadsUpExpandedKey", key);
                        if (!Boolean.TRUE.equals(ModuleHelper.callMethodSilently(row, "isExpanded", false))) {
                            click.onClick(row);
                        }
                    }
                }, 60);
            }
        });
    }

    private static boolean matchesExpansion(String key, String packageName) {
        int mode = MainModule.mPrefs.getStringAsInt(key, 1);
        boolean selected = MainModule.mPrefs.getStringSet(key + "_apps").contains(packageName);
        return (mode == 2 && !selected) || (mode == 3 && selected);
    }

    private static void installClick(ClassLoader loader, NotificationWindowPlacement placement) {
        Class<?> entryClass = XposedHelpers.findClassIfExists(ENTRY, loader);
        Class<?> rowClass = XposedHelpers.findClassIfExists(ROW, loader);
        if (entryClass == null || rowClass == null) {
            XposedHelpers.log("Nuwa notification click: notification row unavailable");
            return;
        }
        Method starter = XposedHelpers.findMethodExactIfExists(STARTER, loader, "startNotificationIntentPublic",
                PendingIntent.class, Intent.class, entryClass, rowClass, boolean.class, boolean.class, boolean.class);
        if (starter == null) {
            XposedHelpers.log("Nuwa notification click: native starter unavailable");
            return;
        }

        NotificationLaunchScope<Launch> scope = new NotificationLaunchScope<>();
        java.util.Map<Object, Long> lockedClicks = java.util.Collections.synchronizedMap(new WeakHashMap<>());
        ModuleHelper.findAndHookMethodSilently("com.android.systemui.statusbar.notification.NotificationClicker",
                loader, "onClick", View.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        if (param.getArgs()[0] instanceof View view && rowClass.isInstance(view)) {
                            Object entry = ModuleHelper.callMethodSilently(view, "getEntry");
                            if (isOnKeyguard(view) || isLocked(view.getContext())) {
                                lockedClicks.put(entry, android.os.SystemClock.uptimeMillis());
                            } else {
                                lockedClicks.remove(entry);
                            }
                        }
                    }
                });
        if (!ModuleHelper.findAndHookMethodSilently(MiuiMultiWindowUtils.class, "getActivityOptions",
                Context.class, String.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        Launch launch = scope.take((String) param.getArgs()[1]);
                        if (launch == null || !(param.getArgs()[0] instanceof Context context)) return;
                        try {
                            ActivityOptions options = param.getResult() instanceof ActivityOptions existing
                                    ? existing : MiuiMultiWindowUtils.getActivityOptions(context, launch.packageName(), true, false);
                            if (options != null) {
                                param.setResult(placement == null ? options
                                        : placement.restore(context, launch.packageName(), launch.intent(), options));
                            }
                        } catch (RuntimeException | LinkageError e) {
                            XposedHelpers.log("Nuwa notification window options: " + e.getClass().getSimpleName());
                        }
                    }
                })) {
            XposedHelpers.log("Nuwa notification click: native option lookup unavailable");
            return;
        }
        XposedHelpers.moduleInst.hook(starter).intercept(chain -> {
            Object entry = chain.getArgs().get(2);
            Object row = chain.getArgs().get(3);
            Long lockedAt = lockedClicks.remove(entry);
            if (lockedAt != null && android.os.SystemClock.uptimeMillis() - lockedAt < 30_000L
                    || !(row instanceof View view) || isOnKeyguard(row) || isLocked(view.getContext())
                    || !(chain.getArgs().get(0) instanceof PendingIntent pending) || !pending.isActivity()) {
                return chain.proceed();
            }
            StatusBarNotification notification = notification(entry);
            if (notification == null || !pending.equals(notification.getNotification().contentIntent)) return chain.proceed();
            String packageName = notification.getPackageName().equals(notification.getOpPkg())
                    ? pending.getCreatorPackage() : notification.getPackageName();
            if (packageName == null
                    || !MainModule.mPrefs.getBoolean("system_notify_openinfw")
                    || !matchesClickList(packageName)) return chain.proceed();

            return scope.duringLaunch(packageName, new Launch(packageName, pending), chain::proceed);
        });
        XposedHelpers.log("Nuwa notification click: native starter connected");
    }

    private record Launch(String packageName, PendingIntent intent) {}

    private static boolean matchesClickList(String packageName) {
        boolean whitelist = MainModule.mPrefs.getBoolean("system_notify_openinfw_in_whitelist");
        return whitelist == MainModule.mPrefs.getStringSet("system_notify_openinfw_apps").contains(packageName);
    }

    private static void installSwipe(ClassLoader loader) {
        Method canSlide = XposedHelpers.findMethodExactIfExists(MINI_WINDOW, loader, "canNotificationSlide",
                String.class, PendingIntent.class);
        if (canSlide == null) return;
        ThreadLocal<String> selectedPackage = new ThreadLocal<>();
        XposedHelpers.moduleInst.hook(canSlide).intercept(chain -> {
            if (!MainModule.mPrefs.getBoolean("system_betterpopups_allowfloat")
                    || !(chain.getArgs().get(0) instanceof String pkg)) return chain.proceed();
            if (MainModule.mPrefs.getStringSet("system_betterpopups_allowfloat_apps_black").contains(pkg)) return false;
            if (!MainModule.mPrefs.getStringSet("system_betterpopups_allowfloat_apps").contains(pkg)) return chain.proceed();

            Object settings = XposedHelpers.getObjectField(chain.getThisObject(), "notificationSettingsManager");
            wrapSlideList(settings, "mAllowNotificationSlide", selectedPackage);
            wrapSlideList(settings, "mAllowNotificationSlideLocal", selectedPackage);
            String previous = selectedPackage.get();
            selectedPackage.set(pkg);
            try {
                return chain.proceed();
            } finally {
                if (previous == null) selectedPackage.remove();
                else selectedPackage.set(previous);
            }
        });
    }

    private static void wrapSlideList(Object settings, String field, ThreadLocal<String> selectedPackage) {
        Object list = XposedHelpers.getObjectField(settings, field);
        if (list instanceof List<?> values && !(values instanceof SlideList)) {
            XposedHelpers.setObjectField(settings, field, new SlideList(values, selectedPackage));
        }
    }

    private static final class SlideList extends AbstractList<Object> {
        private final List<Object> original;
        private final ThreadLocal<String> selectedPackage;

        @SuppressWarnings("unchecked")
        SlideList(List<?> original, ThreadLocal<String> selectedPackage) {
            this.original = (List<Object>) original;
            this.selectedPackage = selectedPackage;
        }

        @Override public Object get(int index) { return original.get(index); }
        @Override public int size() { return original.size(); }
        @Override public void add(int index, Object item) { original.add(index, item); }
        @Override public Object set(int index, Object item) { return original.set(index, item); }
        @Override public Object remove(int index) { return original.remove(index); }
        @Override public boolean contains(Object item) {
            String selected = selectedPackage.get();
            return selected != null && selected.equals(item) || original.contains(item);
        }
    }

    static StatusBarNotification notificationFromRow(Object row) {
        return notification(ModuleHelper.callMethodSilently(row, "getEntry"));
    }

    private static StatusBarNotification notification(Object entry) {
        if (entry == null || entry == ModuleHelper.NOT_EXIST_SYMBOL) return null;
        return XposedHelpers.getObjectField(entry, "mSbn") instanceof StatusBarNotification notification ? notification : null;
    }

    static NotificationChannel channelFromRow(Object row) {
        Object entry = ModuleHelper.callMethodSilently(row, "getEntry");
        if (entry == null || entry == ModuleHelper.NOT_EXIST_SYMBOL) return null;
        return XposedHelpers.getObjectField(entry, "mRanking") instanceof Ranking ranking ? ranking.getChannel() : null;
    }

    static boolean isOnKeyguard(Object row) {
        return row != null && XposedHelpers.getBooleanField(row, "mOnKeyguard");
    }

    private static boolean isLocked(Context context) {
        KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
        return keyguard == null || keyguard.isKeyguardLocked();
    }
}
