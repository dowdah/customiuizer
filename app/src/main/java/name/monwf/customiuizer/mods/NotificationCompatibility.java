package name.monwf.customiuizer.mods;

import android.app.ActivityOptions;
import android.app.KeyguardManager;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.UserHandle;
import android.provider.Settings;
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
import name.monwf.customiuizer.mods.utils.ChannelTarget;
import name.monwf.customiuizer.mods.utils.NotificationLaunchScope;
import name.monwf.customiuizer.mods.utils.PopupRule;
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
        if (MainModule.mPrefs.getStringAsInt("system_expandnotifs", 1) > 1) {
            ModuleHelper.findAndHookMethodSilently(ROW, loader, "onNotificationUpdated", new MethodHook() {
                @Override
                protected void after(MethodHookParam param) {
                    Object row = param.getThisObject();
                    StatusBarNotification notification = notificationFromRow(row);
                    if (notification == null || !shouldSystemExpand(row, notification)) return;
                    XposedHelpers.callMethod(row, "setSystemExpanded", true);
                }
            });
            // RowAppearanceCoordinator.onAfterRenderEntry runs after row binding and calls
            // setSystemExpanded(false) again, undoing the update above. Hold the expanded
            // state for selected rows unless the keyguard or the user's own choice wins.
            ModuleHelper.findAndHookMethodSilently(ROW, loader, "setSystemExpanded", boolean.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (Boolean.TRUE.equals(param.getArgs()[0])) return;
                    Object row = param.getThisObject();
                    StatusBarNotification notification = notificationFromRow(row);
                    if (notification == null || !shouldSystemExpand(row, notification)) return;
                    param.getArgs()[0] = true;
                }
            });
        }
        if (MainModule.mPrefs.getStringAsInt("system_expandheadups", 1) > 1) {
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
                            || !shouldExpand("system_expandheadups", notification.getPackageName())) return;
                    String key = notification.getKey();
                    row.postDelayed(() -> {
                        StatusBarNotification current = notificationFromRow(row);
                        if (current == null || !key.equals(current.getKey()) || isOnKeyguard(row)
                                || key.equals(XposedHelpers.getAdditionalInstanceField(row, "nuwaHeadsUpExpandedKey"))
                                || !Boolean.TRUE.equals(ModuleHelper.callMethodSilently(row, "isHeadsUpState"))
                                || !shouldExpand("system_expandheadups", current.getPackageName())) return;
                        Object listener = XposedHelpers.getObjectField(row, "mExpandClickListener");
                        if (listener instanceof View.OnClickListener click) {
                            int headsUpMode = MainModule.mPrefs.getStringAsInt("system_expandheadups", 1);
                            boolean headsUpListed = MainModule.mPrefs.getStringSet("system_expandheadups_apps")
                                    .contains(current.getPackageName());
                            boolean systemExpanded = XposedHelpers.getBooleanField(row, "mIsSystemExpanded")
                                    || XposedHelpers.getBooleanField(row, "mIsSystemChildExpanded");
                            boolean userExpanded = XposedHelpers.getBooleanField(row, "mUserExpanded");
                            if (PopupRule.releaseHeldSystemExpansion(headsUpMode, headsUpListed,
                                    systemExpanded, userExpanded)) {
                                // B1-F1 holds system expansion; release it so the native expand
                                // click below sees a collapsed row and sets user expansion.
                                XposedHelpers.setBooleanField(row, "mIsSystemExpanded", false);
                                XposedHelpers.setBooleanField(row, "mIsSystemChildExpanded", false);
                            }
                            XposedHelpers.setAdditionalInstanceField(row, "nuwaHeadsUpExpandedKey", key);
                            if (!Boolean.TRUE.equals(ModuleHelper.callMethodSilently(row, "isExpanded", false))) {
                                click.onClick(row);
                            }
                        }
                    }, 60);
                }
            });
        }
    }

    private static boolean shouldExpand(String key, String packageName) {
        int mode = MainModule.mPrefs.getStringAsInt(key, 1);
        boolean selected = MainModule.mPrefs.getStringSet(key + "_apps").contains(packageName);
        return PopupRule.expand(mode, selected);
    }

    private static boolean shouldSystemExpand(Object row, StatusBarNotification notification) {
        int mode = MainModule.mPrefs.getStringAsInt("system_expandnotifs", 1);
        boolean listed = MainModule.mPrefs.getStringSet("system_expandnotifs_apps")
                .contains(notification.getPackageName());
        boolean hasUserChoice = XposedHelpers.getBooleanField(row, "mHasUserChangedExpansion");
        return PopupRule.systemExpand(mode, listed, isOnKeyguard(row), hasUserChoice);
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
                                        : placement.restore(context, launch.packageName(), launch.intent(),
                                                options, launch.userId()));
                            }
                        } catch (RuntimeException | LinkageError | XposedHelpers.InvocationTargetError e) {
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

            return scope.duringLaunch(packageName, new Launch(packageName, pending, userId(notification)), chain::proceed);
        });
        XposedHelpers.log("Nuwa notification click: native starter connected");
    }

    private record Launch(String packageName, PendingIntent intent, int userId) {}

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
            if (!(chain.getArgs().get(0) instanceof String pkg)) return chain.proceed();
            String decision = PopupRule.swipe(
                    MainModule.mPrefs.getBoolean("system_betterpopups_allowfloat"),
                    MainModule.mPrefs.getStringSet("system_betterpopups_allowfloat_apps_black").contains(pkg),
                    MainModule.mPrefs.getStringSet("system_betterpopups_allowfloat_apps").contains(pkg));
            if (PopupRule.DENY.equals(decision)) return false;
            if (!PopupRule.ALLOW.equals(decision)) return chain.proceed();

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

    /** Keeps the native info handler as the fallback for every row that we cannot safely redirect. */
    static void bindChannelSettings(Object menu) {
        if (menu == null) return;
        try {
            Object infoItem = XposedHelpers.getObjectField(menu, "mInfoItem");
            if (infoItem == null || infoItem == ModuleHelper.NOT_EXIST_SYMBOL) return;
            Object iconObject = XposedHelpers.getObjectField(infoItem, "mIcon");
            if (!(iconObject instanceof View icon)) return;
            ListenerState state = nativeListener(icon);
            if (!state.readable()) return;
            if (state.listener() instanceof ChannelClickListener existing) {
                existing.menu = menu;
                return;
            }
            icon.setOnClickListener(new ChannelClickListener(menu, state.listener()));
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification channel binding: " + e.getClass().getSimpleName());
        }
    }

    /**
     * Target of the info item injected by the extended row menu. It must follow the same
     * channel-settings rules as the native info item when system_notifchannelsettings is on,
     * and keep opening app info when that switch is off or the channel cannot be targeted.
     */
    static boolean openInfoTarget(Context context, Object menu, View trigger, String packageName, int user) {
        boolean channelSettingsEnabled = MainModule.mPrefs.getBoolean("system_notifchannelsettings");
        if (channelSettingsEnabled) {
            Object row = rowFromMenu(menu);
            NotificationChannel channel = channelFromRow(row);
            String channelId = channel == null ? null : channel.getId();
            boolean locked = isOnKeyguard(row) || isLocked(context);
            if (ChannelTarget.infoOpensChannel(channelSettingsEnabled, locked, packageName, channelId)
                    && openCurrentChannel(menu, trigger)) {
                return true;
            }
        }
        ModuleHelper.openAppInfo(context, packageName, user);
        return true;
    }

    private record ListenerState(boolean readable, View.OnClickListener listener) {}

    private static ListenerState nativeListener(View view) {
        try {
            Object info = XposedHelpers.getObjectField(view, "mListenerInfo");
            if (info == null) return new ListenerState(true, null);
            Object listener = XposedHelpers.getObjectField(info, "mOnClickListener");
            if (listener == null) return new ListenerState(true, null);
            if (listener instanceof View.OnClickListener click) return new ListenerState(true, click);
            return new ListenerState(false, null);
        } catch (Throwable e) {
            return new ListenerState(false, null);
        }
    }

    private static final class ChannelClickListener implements View.OnClickListener {
        Object menu;
        private final View.OnClickListener fallback;

        ChannelClickListener(Object menu, View.OnClickListener fallback) {
            this.menu = menu;
            this.fallback = fallback;
        }

        @Override
        public void onClick(View view) {
            if (view == null) return;
            boolean opened = false;
            try {
                opened = openCurrentChannel(menu, view);
            } catch (Throwable e) {
                XposedHelpers.log("Nuwa notification channel click: " + e.getClass().getSimpleName());
            }
            if (!opened) fallback(view);
        }

        private void fallback(View view) {
            if (fallback == null) return;
            try {
                fallback.onClick(view);
            } catch (Throwable e) {
                XposedHelpers.log("Nuwa notification channel fallback: " + e.getClass().getSimpleName());
            }
        }
    }

    private static boolean openCurrentChannel(Object menu, View view) {
        Object row = rowFromMenu(menu);
        StatusBarNotification current = notificationFromRow(row);
        NotificationChannel channel = channelFromRow(row);
        Context context = view.getContext();
        String channelId = channel == null ? null : channel.getId();
        boolean locked = isOnKeyguard(row) || isLocked(context);
        if (current == null || channel == null || context == null
                || !ChannelTarget.direct(locked, current.getPackageName(), channelId)) return false;
        UserHandle user = current.getUser();
        if (user == null || userId(user) < 0) return false;
        Intent settings = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, current.getPackageName())
                .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            XposedHelpers.callMethod(context, "startActivityAsUser", settings, user);
        } catch (RuntimeException | LinkageError | XposedHelpers.InvocationTargetError
                 | XposedHelpers.ClassNotFoundError e) {
            XposedHelpers.log("Nuwa notification channel settings unavailable: " + e.getClass().getSimpleName());
            return false;
        }
        collapsePanels(context);
        return true;
    }

    private static void collapsePanels(Context context) {
        try {
            Object statusBar = context.getSystemService(Context.STATUS_BAR_SERVICE);
            if (statusBar != null) ModuleHelper.callMethodSilently(statusBar, "collapsePanels");
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification channel collapse: " + e.getClass().getSimpleName());
        }
    }

    static StatusBarNotification notificationFromRow(Object row) {
        return notification(ModuleHelper.callMethodSilently(row, "getEntry"));
    }

    private static StatusBarNotification notification(Object entry) {
        if (entry == null || entry == ModuleHelper.NOT_EXIST_SYMBOL) return null;
        try {
            return XposedHelpers.getObjectField(entry, "mSbn") instanceof StatusBarNotification notification
                    ? notification : null;
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification target unavailable: " + e.getClass().getSimpleName());
            return null;
        }
    }

    static NotificationChannel channelFromRow(Object row) {
        Object entry = ModuleHelper.callMethodSilently(row, "getEntry");
        if (entry == null || entry == ModuleHelper.NOT_EXIST_SYMBOL) return null;
        try {
            return XposedHelpers.getObjectField(entry, "mRanking") instanceof Ranking ranking
                    ? ranking.getChannel() : null;
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification channel unavailable: " + e.getClass().getSimpleName());
            return null;
        }
    }

    static Object rowFromMenu(Object menu) {
        if (menu == null) return null;
        try {
            Object row = XposedHelpers.getObjectField(menu, "mParent");
            return row == ModuleHelper.NOT_EXIST_SYMBOL ? null : row;
        } catch (Throwable e) {
            return null;
        }
    }

    static int userId(StatusBarNotification notification) {
        return notification == null ? -1 : userId(notification.getUser());
    }

    static int userId(UserHandle handle) {
        if (handle == null) return -1;
        try {
            return XposedHelpers.callMethod(handle, "getIdentifier") instanceof Integer id ? id : -1;
        } catch (Throwable e) {
            return -1;
        }
    }

    static boolean isOnKeyguard(Object row) {
        if (row == null) return true;
        try {
            return XposedHelpers.getBooleanField(row, "mOnKeyguard");
        } catch (Throwable e) {
            return true;
        }
    }

    static boolean isLocked(Context context) {
        if (context == null) return true;
        try {
            KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
            return keyguard == null || keyguard.isKeyguardLocked();
        } catch (Throwable e) {
            return true;
        }
    }
}
