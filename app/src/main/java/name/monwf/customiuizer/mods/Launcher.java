package name.monwf.customiuizer.mods;

import static name.monwf.customiuizer.mods.utils.XposedHelpers.findClass;
import static name.monwf.customiuizer.mods.utils.XposedHelpers.findClassIfExists;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.BroadcastOptions;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.res.Resources;
import android.database.Cursor;
import android.graphics.Rect;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Message;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.MiuiSettings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import miui.process.ForegroundInfo;
import miui.process.ProcessManager;
import miui.security.SecurityManager;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.DockLayout;
import name.monwf.customiuizer.mods.utils.FolderLayout;
import name.monwf.customiuizer.mods.utils.LauncherConfig;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.OverviewStyle;
import name.monwf.customiuizer.mods.utils.ShakeManager;
import name.monwf.customiuizer.mods.utils.ShortcutStyle;
import name.monwf.customiuizer.mods.utils.WallpaperZoom;
import name.monwf.customiuizer.mods.utils.WorkspaceSpacing;
import name.monwf.customiuizer.mods.utils.XposedHelpers;
import name.monwf.customiuizer.utils.Helpers;

public class Launcher {

    private static GestureDetector mDetectorHorizontal;
    private static final String KEY_CONFIG_RECEIVER = "nuwaLauncherConfigReceiver";
    private static final String KEY_PRIVACY_RECEIVER = "nuwaLauncherPrivacyReceiver";
    // HyperOS Launcher is final and declares only onCreate; lifecycle and the privacy
    // entry point are declared on its BaseLauncher superclass.
    private static final String BASE_LAUNCHER_CLASS = "com.miui.home.launcher.BaseLauncher";

    private static void registerLauncherReceiver(Activity act, String key, BroadcastReceiver receiver, IntentFilter filter, int flags) {
        try {
            if (XposedHelpers.getAdditionalInstanceField(act, key) != null) return;
            act.registerReceiver(receiver, filter, flags);
            XposedHelpers.setAdditionalInstanceField(act, key, receiver);
        } catch (Throwable t) {
            XposedHelpers.log(t);
        }
    }

    private static void unregisterLauncherReceiver(Activity act, String key) {
        try {
            Object existing = XposedHelpers.getAdditionalInstanceField(act, key);
            if (!(existing instanceof BroadcastReceiver receiver)) return;
            XposedHelpers.removeAdditionalInstanceField(act, key);
            act.unregisterReceiver(receiver);
        } catch (Throwable t) {
            XposedHelpers.log(t);
        }
    }

    private static boolean isTrustedConfigSender(Context context, BroadcastReceiver receiver) {
        try {
            int senderUid = receiver.getSentFromUid();
            if (senderUid == Process.INVALID_UID || !Helpers.modulePkg.equals(receiver.getSentFromPackage())) return false;
            if (!UserHandle.getUserHandleForUid(senderUid).equals(Process.myUserHandle())) return false;
            return context.getPackageManager().getApplicationInfo(Helpers.modulePkg, 0).uid == senderUid;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void HomescreenSwipesHook(final PackageReadyParam lpparam) {
        String workspace = "com.miui.home.launcher.Workspace";
        ModuleHelper.findAndHookMethodSilently(workspace, lpparam.getClassLoader(), "dispatchTouchEvent",
                MotionEvent.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        MotionEvent event = (MotionEvent) param.getArgs()[0];
                        Object view = param.getThisObject();
                        SwipeGesture gesture = (SwipeGesture) XposedHelpers.getAdditionalInstanceField(view, "nuwaSwipeGesture");
                        if (gesture == null || gesture.downTime != event.getDownTime()) {
                            gesture = new SwipeGesture(event);
                            XposedHelpers.setAdditionalInstanceField(view, "nuwaSwipeGesture", gesture);
                        }
                        gesture.fingers = Math.max(gesture.fingers, event.getPointerCount());
                        if (event.getActionMasked() == MotionEvent.ACTION_UP && !gesture.handled && gesture.onEmptyCell
                                && !workspaceIsEditingOrInFolder((ViewGroup) view)) {
                            float dx = event.getRawX() - gesture.startX;
                            float dy = event.getRawY() - gesture.startY;
                            ViewGroup workspaceView = (ViewGroup) view;
                            if (Math.abs(dy) >= Math.max(Helpers.dp2px(48), Math.abs(dx) * 1.5f)
                                    && dispatchWorkspaceSwipe(workspaceView, dy > 0 ? 11 : 10, gesture.fingers)) {
                                gesture.handled = true;
                                MotionEvent cancel = MotionEvent.obtain(event);
                                cancel.setAction(MotionEvent.ACTION_CANCEL);
                                try {
                                    workspaceView.dispatchTouchEvent(cancel);
                                } finally {
                                    cancel.recycle();
                                }
                                param.returnAndSkip(true);
                            }
                        }
                    }

                    @Override
                    protected void after(MethodHookParam param) {
                        MotionEvent event = (MotionEvent) param.getArgs()[0];
                        if (event.getActionMasked() != MotionEvent.ACTION_DOWN) return;
                        Object view = param.getThisObject();
                        SwipeGesture gesture = (SwipeGesture) XposedHelpers.getAdditionalInstanceField(view, "nuwaSwipeGesture");
                        if (gesture != null) gesture.onEmptyCell = isEmptyWorkspaceCell(view);
                    }
                });
        ModuleHelper.findAndHookMethod(workspace, lpparam.getClassLoader(), "onVerticalGesture", int.class,
                MotionEvent.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        ViewGroup view = (ViewGroup) param.getThisObject();
                        if (workspaceIsEditingOrInFolder(view)) return;
                        int direction = (int) param.getArgs()[0];
                        if (direction != 10 && direction != 11) return;
                        MotionEvent event = (MotionEvent) param.getArgs()[1];
                        SwipeGesture gesture = (SwipeGesture) XposedHelpers.getAdditionalInstanceField(view, "nuwaSwipeGesture");
                        boolean sameGesture = gesture != null && event != null && gesture.downTime == event.getDownTime();
                        int fingers = sameGesture ? gesture.fingers : event == null ? 1 : event.getPointerCount();
                        if (sameGesture && gesture.handled) {
                            param.returnAndSkip(true);
                            return;
                        }
                        if (dispatchWorkspaceSwipe(view, direction, fingers)) {
                            if (sameGesture) gesture.handled = true;
                            param.returnAndSkip(true);
                        }
                    }
                });

        ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.uioverrides.GlobalSearchSwipeController",
                lpparam.getClassLoader(), "isPullDownGestureGlobalSearch", new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        if (MainModule.mPrefs.getInt("launcher_swipedown_action", 1) > 1) {
                            param.returnAndSkip(false);
                        }
                    }
                });
        ModuleHelper.findAndHookMethodSilently("com.miui.home.settings.LauncherGestureController",
                lpparam.getClassLoader(), "onPullDownAction", new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        Object launcher = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mLauncher");
                        if (!(launcher instanceof Context context)) return;
                        Object workspaceView = ModuleHelper.callMethodSilently(launcher, "getWorkspace");
                        if (workspaceView instanceof ViewGroup view && workspaceIsEditingOrInFolder(view)) return;
                        if (GlobalActions.handleAction(context, "launcher_swipedown")) param.returnAndSkip(null);
                    }
                });

        ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.uioverrides.StatusBarSwipeController", lpparam.getClassLoader(), "canInterceptTouch", MotionEvent.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (MainModule.mPrefs.getInt("launcher_swipedown_action", 1) > 1) param.returnAndSkip(false);
            }
        });

        ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.uioverrides.AllAppsSwipeController", lpparam.getClassLoader(), "canInterceptTouch", MotionEvent.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (MainModule.mPrefs.getInt("launcher_swipeup_action", 1) > 1) param.returnAndSkip(false);
            }
        });

        // content_center, global_search, notification_bar
        ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.allapps.LauncherMode", lpparam.getClassLoader(), "getPullDownGesture", Context.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (MainModule.mPrefs.getInt("launcher_swipedown_action", 1) > 1) param.setResult("no_action");
            }
        });

        // content_center, global_search
        ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.allapps.LauncherMode", lpparam.getClassLoader(), "getSlideUpGesture", Context.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (MainModule.mPrefs.getInt("launcher_swipeup_action", 1) > 1) param.returnAndSkip("no_action");
            }
        });

        if (ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.DeviceConfig", lpparam.getClassLoader(), "isGlobalSearchEnable", Context.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (MainModule.mPrefs.getInt("launcher_swipeup_action", 1) > 1) param.returnAndSkip(false);
            }
        })) {
            ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.search.SearchEdgeLayout", lpparam.getClassLoader(), "isTopSearchEnable", new MethodHook() {
                @Override
                protected void before(final MethodHookParam param) throws Throwable {
                    if (MainModule.mPrefs.getInt("launcher_swipedown_action", 1) > 1) param.returnAndSkip(false);
                }
            });
            ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.search.SearchEdgeLayout", lpparam.getClassLoader(), "isBottomGlobalSearchEnable", new MethodHook() {
                @Override
                protected void before(final MethodHookParam param) throws Throwable {
                    if (MainModule.mPrefs.getInt("launcher_swipeup_action", 1) > 1) param.returnAndSkip(false);
                }
            });
            ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.DeviceConfig", lpparam.getClassLoader(), "isGlobalSearchBottomEffectEnable", Context.class, new MethodHook() {
                @Override
                protected void before(final MethodHookParam param) throws Throwable {
                    if (MainModule.mPrefs.getInt("launcher_swipeup_action", 1) > 1) param.returnAndSkip(false);
                }
            });
        } else if (!ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.DeviceConfig", lpparam.getClassLoader(), "allowedSlidingUpToStartGolbalSearch", Context.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (MainModule.mPrefs.getInt("launcher_swipeup_action", 1) > 1) param.returnAndSkip(false);
            }
        })) if (lpparam.getPackageName().equals("com.miui.home")) XposedHelpers.log("HomescreenSwipesHook", "Cannot disable swipe up search");
    }

    private static final class SwipeGesture {
        private final long downTime;
        private final float startX;
        private final float startY;
        private int fingers;
        private boolean handled;
        private boolean onEmptyCell;

        private SwipeGesture(MotionEvent down) {
            downTime = down.getDownTime();
            startX = down.getRawX();
            startY = down.getRawY();
        }
    }

    private static boolean dispatchWorkspaceSwipe(ViewGroup view, int direction, int fingers) {
        if (fingers < 1 || fingers > 2) return false;
        String key = (direction == 11 ? "launcher_swipedown" : "launcher_swipeup") + (fingers == 2 ? "2" : "");
        return GlobalActions.handleAction(view.getContext(), key);
    }

    private static boolean isEmptyWorkspaceCell(Object workspace) {
        Object index = ModuleHelper.callMethodSilently(workspace, "getCurrentScreenIndex");
        Object cell = index instanceof Integer page ? ModuleHelper.callMethodSilently(workspace, "getCellLayout", page) : null;
        return cell != null && cell != ModuleHelper.NOT_EXIST_SYMBOL
                && Boolean.FALSE.equals(ModuleHelper.callMethodSilently(cell, "lastDownOnOccupiedCell"));
    }

    private static boolean workspaceIsEditingOrInFolder(ViewGroup workspace) {
        if (Boolean.TRUE.equals(ModuleHelper.callMethodSilently(workspace, "isInNormalEditingMode"))
                || Boolean.TRUE.equals(ModuleHelper.callMethodSilently(workspace, "isInQuickEditingMode"))) return true;
        Object launcher = ModuleHelper.getObjectFieldSilently(workspace, "mLauncher");
        return launcher != null && launcher != ModuleHelper.NOT_EXIST_SYMBOL
                && (Boolean.TRUE.equals(launcherNoArgs(launcher, "isFolderOpened"))
                || Boolean.TRUE.equals(ModuleHelper.callMethodSilently(launcher, "isFolderAnimating")));
    }

    public static void HotSeatSwipesHook(final PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.overlay.assistant.AssistantOverlaySwipeController", lpparam.getClassLoader(), "canInterceptTouch", MotionEvent.class, new MethodHook() {
            private Rect mHotHeatTouchRect = null;
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                boolean canInterceptTouch = (boolean) param.getResult();
                if (canInterceptTouch) {
                    if (mHotHeatTouchRect == null) {
                        Object mLauncher = XposedHelpers.getObjectField(param.getThisObject(), "mLauncher");
                        FrameLayout mHotSeats = (FrameLayout) XposedHelpers.callMethod(mLauncher, "getHotSeats");
                        mHotHeatTouchRect = new Rect();
                        mHotSeats.getHitRect(mHotHeatTouchRect);
                    }
                    MotionEvent motionEvent = (MotionEvent) param.getArgs()[0];
                    if (mHotHeatTouchRect.contains((int) motionEvent.getX(), (int) motionEvent.getY())) {
                        param.setResult(false);
                    }
                }
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.hotseats.HotSeats", lpparam.getClassLoader(), "dispatchTouchEvent", MotionEvent.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                MotionEvent ev = (MotionEvent)param.getArgs()[0];
                if (ev == null) return;

                ViewGroup hotSeat = (ViewGroup)param.getThisObject();
                Context helperContext = hotSeat.getContext();
                if (helperContext == null) return;
                if (mDetectorHorizontal == null) mDetectorHorizontal = new GestureDetector(helperContext, new SwipeListenerHorizontal(hotSeat));
                mDetectorHorizontal.onTouchEvent(ev);
            }
        });
    }

    // Listener for horizontal swipes on hotseats
    private static class SwipeListenerHorizontal extends GestureDetector.SimpleOnGestureListener {

        private final int SWIPE_MIN_DISTANCE_HORIZ;
        private final int SWIPE_THRESHOLD_VELOCITY;

        final Context helperContext;

        SwipeListenerHorizontal(Object cellLayout) {
            helperContext = ((ViewGroup)cellLayout).getContext();
            float density = helperContext.getResources().getDisplayMetrics().density;
            SWIPE_MIN_DISTANCE_HORIZ = Math.round(75 * density);
            SWIPE_THRESHOLD_VELOCITY = Math.round(33 * density);
        }

        @Override
        public boolean onDown(MotionEvent e) {
            return false;
        }

        @Override
        public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
            if (e1 == null || e2 == null) return false;

            if (e2.getX() - e1.getX() > SWIPE_MIN_DISTANCE_HORIZ && Math.abs(velocityX) > SWIPE_THRESHOLD_VELOCITY)
                return GlobalActions.handleAction(helperContext, "launcher_swiperight");

            if (e1.getX() - e2.getX() > SWIPE_MIN_DISTANCE_HORIZ && Math.abs(velocityX) > SWIPE_THRESHOLD_VELOCITY)
                return GlobalActions.handleAction(helperContext, "launcher_swipeleft");

            return false;
        }
    }

    public static void ShakeHook(final PackageReadyParam lpparam) {
        final String shakeMgrKey = "MIUIZER_SHAKE_MGR";

        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Launcher", lpparam.getClassLoader(), "onResume", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                ShakeManager shakeMgr = (ShakeManager)XposedHelpers.getAdditionalInstanceField(param.getThisObject(), shakeMgrKey);
                if (shakeMgr == null) {
                    shakeMgr = new ShakeManager((Context)param.getThisObject());
                    XposedHelpers.setAdditionalInstanceField(param.getThisObject(), shakeMgrKey, shakeMgr);
                }
                Activity launcherActivity = (Activity)param.getThisObject();
                SensorManager sensorMgr = (SensorManager)launcherActivity.getSystemService(Context.SENSOR_SERVICE);
                shakeMgr.reset();
                sensorMgr.registerListener(shakeMgr, sensorMgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_NORMAL);
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Launcher", lpparam.getClassLoader(), "onPause", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (XposedHelpers.getAdditionalInstanceField(param.getThisObject(), shakeMgrKey) == null) return;
                Activity launcherActivity = (Activity)param.getThisObject();
                SensorManager sensorMgr = (SensorManager)launcherActivity.getSystemService(Context.SENSOR_SERVICE);
                sensorMgr.unregisterListener((ShakeManager)XposedHelpers.getAdditionalInstanceField(param.getThisObject(), shakeMgrKey));
            }
        });
    }

    public static void NoClockHideHook(final PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Launcher", lpparam.getClassLoader(), "updateStatusBarClock", long.class, HookerClassHelper.DO_NOTHING);
    }

    private static void modifyTitle(Object thisObject) {
        boolean isApplicatoin = (boolean)XposedHelpers.callMethod(thisObject, "isApplicatoin");
        if (!isApplicatoin) return;
        String pkgName = (String)XposedHelpers.callMethod(thisObject, "getPackageName");
        String actName = (String)XposedHelpers.callMethod(thisObject, "getClassName");
        UserHandle user = (UserHandle)XposedHelpers.getObjectField(thisObject, "user");
        int userHash = user == null ? 0 : user.hashCode();
        String newTitle = MainModule.mPrefs.getString(ShortcutStyle.key(pkgName, actName, userHash), "");
        if (!TextUtils.isEmpty(newTitle)) XposedHelpers.setObjectField(thisObject, "mLabel", newTitle);
    }

    public static void RenameShortcutsHook(final PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Launcher", lpparam.getClassLoader(), "onCreate", Bundle.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                ModuleHelper.observePreferenceChange(new ModuleHelper.PreferenceObserver() {
                    @Override
                    public void onChange(String key) {
                        try {
                            if (!key.contains("pref_key_launcher_renameapps_list")) return;
                            CharSequence newTitle = MainModule.mPrefs.getString(key, "");
                            HashSet<?> mAllLoadedApps = null;
                            if (XposedHelpers.findFieldIfExists(param.getThisObject().getClass(), "mAllLoadedShortcut") != null)
                                mAllLoadedApps = (HashSet<?>)XposedHelpers.getObjectField(param.getThisObject(), "mAllLoadedShortcut");
                            else if (XposedHelpers.findFieldIfExists(param.getThisObject().getClass(), "mAllLoadedApps") != null)
                                mAllLoadedApps = (HashSet<?>)XposedHelpers.getObjectField(param.getThisObject(), "mAllLoadedApps");
                            Activity act = (Activity)param.getThisObject();
                            if (mAllLoadedApps != null)
                                for (Object shortcut: mAllLoadedApps) {
                                    boolean isApplicatoin = (boolean)XposedHelpers.callMethod(shortcut, "isApplicatoin");
                                    if (!isApplicatoin) continue;
                                    String pkgName = (String)XposedHelpers.callMethod(shortcut, "getPackageName");
                                    String actName = (String)XposedHelpers.callMethod(shortcut, "getClassName");
                                    UserHandle user = (UserHandle)XposedHelpers.getObjectField(shortcut, "user");
                                    int userHash = user == null ? 0 : user.hashCode();
                                    if (("pref_key_" + ShortcutStyle.key(pkgName, actName, userHash)).equals(key)) {
                                        CharSequence newStr = TextUtils.isEmpty(newTitle) ? (CharSequence)XposedHelpers.getAdditionalInstanceField(shortcut, "mLabelOrig") : newTitle;
                                        XposedHelpers.setObjectField(shortcut, "mLabel", newStr);

                                        act.runOnUiThread(() -> {
                                            if (lpparam.getPackageName().equals("com.miui.home")) {
                                                XposedHelpers.callMethod(shortcut, "updateBuddyIconView", act);
                                            } else {
                                                Object buddyIconView = XposedHelpers.callMethod(shortcut, "getBuddyIconView");
                                                if (buddyIconView != null) XposedHelpers.callMethod(buddyIconView, "updateInfo", param.getThisObject(), shortcut);
                                            }
                                        });
                                        break;
                                    }
                                }
                        } catch (Throwable t) {
                            XposedHelpers.log(t);
                        }
                    }
                });
            }
        });

        ModuleHelper.hookAllConstructors("com.miui.home.launcher.ShortcutInfo", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "mLabelOrig", XposedHelpers.getObjectField(param.getThisObject(), "mLabel"));
                if (param.getArgs() != null && param.getArgs().length > 0) modifyTitle(param.getThisObject());
            }
        });

        ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.ShortcutInfo", lpparam.getClassLoader(), "loadToggleInfo", Context.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "mLabelOrig", XposedHelpers.getObjectField(param.getThisObject(), "mLabel"));
                modifyTitle(param.getThisObject());
            }
        });

        ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.ShortcutInfo", lpparam.getClassLoader(), "setLabelAndUpdateDB", CharSequence.class, Context.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "mLabelOrig", param.getArgs()[0]);
                modifyTitle(param.getThisObject());
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.home.launcher.ShortcutInfo", lpparam.getClassLoader(), "load", Context.class, Cursor.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                modifyTitle(param.getThisObject());
            }
        });

        ModuleHelper.hookAllMethodsSilently("com.miui.home.launcher.BaseAppInfo", lpparam.getClassLoader(), "resetTitle", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                modifyTitle(param.getThisObject());
            }
        });
    }

    // Best-match reflection enumerates every BaseLauncher return type, including
    // NewHomeView which this ROM does not ship. Resolve only the requested signature.
    private static Object launcherNoArgs(Object receiver, String name) {
        if (receiver == null || receiver == ModuleHelper.NOT_EXIST_SYMBOL) return null;
        try {
            for (Class<?> type = receiver.getClass(); type != null; type = type.getSuperclass()) {
                Method method = XposedHelpers.findMethodExactIfExists(type, name);
                if (method != null) return method.invoke(receiver);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // The missing feature must not disrupt the launcher gesture.
        }
        return null;
    }

    private static void closeSourceFolder(Object launcher) {
        if (MainModule.mPrefs.getStringAsInt("launcher_closefolders", 1) != 2) return;
        if (Boolean.TRUE.equals(launcherNoArgs(launcher, "isFolderOpened"))) {
            launcherNoArgs(launcher, "closeFolder");
        }
    }

    public static void CloseFolderOnLaunchHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        // BaseLauncher.launch also returns early during recents animation. Only the normal
        // path reaches openActivity. Check the clicked item, not a previous launch flag.
        boolean installed = ModuleHelper.findAndHookMethodSilently(BASE_LAUNCHER_CLASS, loader, "openActivity",
                Intent.class, View.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (!(param.getArgs()[1] instanceof View view) || view.getTag() == null) return;
                if (Boolean.TRUE.equals(launcherNoArgs(view.getTag(), "isInFolder"))) {
                    closeSourceFolder(param.getThisObject());
                }
            }
        });
        if (!installed) ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.Launcher", loader,
                "launch", "com.miui.home.launcher.ShortcutInfo", View.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (Boolean.TRUE.equals(ModuleHelper.getObjectFieldSilently(param.getThisObject(),
                        "mHasLaunchedAppFromFolder"))) closeSourceFolder(param.getThisObject());
            }
        });
    }

    public static void FSGesturesHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.DeviceConfig", lpparam.getClassLoader(), "usingFsGesture", HookerClassHelper.returnConstant(true));
        ModuleHelper.findAndHookMethod("com.miui.home.recents.BaseRecentsImpl", lpparam.getClassLoader(), "updateFsgWindowState", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                boolean fsg = MiuiSettings.Global.getBoolean(mContext.getContentResolver(), "force_fsg_nav_bar");
                if (fsg) return;

                Object mNavStubView = XposedHelpers.getObjectField(param.getThisObject(), "mNavStubView");
                if (mNavStubView != null) {
                    XposedHelpers.callMethod(param.getThisObject(), "removeNavStubView");
                    XposedHelpers.callMethod(param.getThisObject(), "clearBackStubWindow");
                }
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.launcher.utils.MiuiSettingsUtils", lpparam.getClassLoader(), "getGlobalBoolean", ContentResolver.class, String.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (!"force_fsg_nav_bar".equals(param.getArgs()[1])) return;

                for (StackTraceElement el: Thread.currentThread().getStackTrace()) {
                    if ("com.miui.home.recents.BaseRecentsImpl".equals(el.getClassName())) {
                        param.setResult(true);
                        return;
                    }
                }
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.home.recents.GestureStubView", lpparam.getClassLoader(), "onTouchEvent", MotionEvent.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                MotionEvent event = (MotionEvent)param.getArgs()[0];
                if (event.getAction() != MotionEvent.ACTION_DOWN) return;
                ForegroundInfo foregroundInfo = ProcessManager.getForegroundInfo();
                if (foregroundInfo != null) {
                    String pkgName = foregroundInfo.mForegroundPackageName;
                    if (MainModule.mPrefs.getStringSet("controls_fsg_horiz_apps").contains(pkgName)) param.returnAndSkip(false);
                }
            }
        });
    }

    @SuppressWarnings({"FieldCanBeLocal", "FieldMayBeFinal"})
    public static class DoubleTapController {
        private final long MAX_DURATION = 500;
        private float mActionDownRawX;
        private float mActionDownRawY;
        private int mClickCount;
        public final Context mContext;
        private final String mActionKey;
        private float mFirstClickRawX;
        private float mFirstClickRawY;
        private long mLastClickTime;
        private int mTouchSlop;

        DoubleTapController(Context context, String actionKey) {
            this.mContext = context;
            this.mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop() * 2;
            this.mActionKey = actionKey;
        }

        boolean isDoubleTapEvent(MotionEvent motionEvent) {
            int action = motionEvent.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                this.mActionDownRawX = motionEvent.getRawX();
                this.mActionDownRawY = motionEvent.getRawY();
                return false;
            } else if (action != MotionEvent.ACTION_UP) {
                return false;
            } else {
                float rawX = motionEvent.getRawX();
                float rawY = motionEvent.getRawY();
                if (Math.abs(rawX - this.mActionDownRawX) <= ((float) this.mTouchSlop) && Math.abs(rawY - this.mActionDownRawY) <= ((float) this.mTouchSlop)) {
                    if (SystemClock.elapsedRealtime() - this.mLastClickTime > MAX_DURATION || rawY - this.mFirstClickRawY > (float)this.mTouchSlop || rawX - this.mFirstClickRawX > (float)this.mTouchSlop) {
                        this.mClickCount = 0;
                    }
                    this.mClickCount++;
                    if (this.mClickCount == 1) {
                        this.mFirstClickRawX = rawX;
                        this.mFirstClickRawY = rawY;
                        this.mLastClickTime = SystemClock.elapsedRealtime();
                        return false;
                    } else if (Math.abs(rawY - this.mFirstClickRawY) <= ((float) this.mTouchSlop) && Math.abs(rawX - this.mFirstClickRawX) <= ((float) this.mTouchSlop) && SystemClock.elapsedRealtime() - this.mLastClickTime <= MAX_DURATION) {
                        this.mClickCount = 0;
                        return true;
                    }
                }
                this.mClickCount = 0;
                return false;
            }
        }

        void onDoubleTapEvent() {
            GlobalActions.handleAction(mContext, mActionKey);
        }
    }

    public static void LauncherDoubleTapHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Workspace", lpparam.getClassLoader(),
                "dispatchTouchEvent", MotionEvent.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        ViewGroup workspace = (ViewGroup) param.getThisObject();
                        Object existing = XposedHelpers.getAdditionalInstanceField(workspace, "mDoubleTapControllerEx");
                        DoubleTapController detector = existing instanceof DoubleTapController controller
                                ? controller : new DoubleTapController(workspace.getContext(), "launcher_doubletap");
                        if (existing == null) {
                            XposedHelpers.setAdditionalInstanceField(workspace, "mDoubleTapControllerEx", detector);
                        }
                        MotionEvent event = (MotionEvent) param.getArgs()[0];
                        int action = event.getActionMasked();
                        if (workspaceIsEditingOrInFolder(workspace) || event.getPointerCount() != 1
                                || action == MotionEvent.ACTION_CANCEL) {
                            detector.mClickCount = 0;
                            return;
                        }
                        if (action == MotionEvent.ACTION_UP && !isEmptyWorkspaceCell(workspace)) {
                            detector.mClickCount = 0;
                            return;
                        }
                        if (detector.isDoubleTapEvent(event)
                                && GlobalActions.handleAction(workspace.getContext(), "launcher_doubletap")) {
                            param.returnAndSkip(true);
                        }
                    }
                });
    }

    public static void HideNavBarHook(PackageReadyParam lpparam) {
        final boolean[] showNavBar = {true};
        ModuleHelper.findAndHookMethod("com.miui.home.recents.NavStubView", lpparam.getClassLoader(), "onSystemUiFlagsChanged", int.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                int flags = (int) param.getArgs()[0];
                boolean newState = (flags & 2) == 0;
                if (newState != showNavBar[0]) {
                    showNavBar[0] = newState;
                }
                param.getArgs()[0] = flags & -3;
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.home.recents.views.RecentsContainer", lpparam.getClassLoader(), "showLandscapeOverviewGestureView", boolean.class, HookerClassHelper.DO_NOTHING);
        ModuleHelper.findAndHookMethod("com.miui.home.recents.NavStubView", lpparam.getClassLoader(), "isImmersive", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.returnAndSkip(!showNavBar[0]);
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.home.recents.NavStubView", lpparam.getClassLoader(), "onPointerEvent", MotionEvent.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                boolean mIsInFsMode = XposedHelpers.getBooleanField(param.getThisObject(), "mIsInFsMode");
                if (!mIsInFsMode) {
                    MotionEvent motionEvent = (MotionEvent) param.getArgs()[0];
                    if (motionEvent.getAction() == 0) {
                        XposedHelpers.setObjectField(param.getThisObject(), "mHideGestureLine", true);
                    }
                }
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.home.recents.NavStubView", lpparam.getClassLoader(), "updateScreenSize", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                XposedHelpers.setObjectField(param.getThisObject(), "mHideGestureLine", false);
            }
        });
    }

    public static void HideSeekPointsHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        // Leave the ROM's delayed refresh, all-apps arrow and capsule untouched.
        // Only change visibility requests for page dots, including the delayed idle update.
        boolean modern = ModuleHelper.findAndHookMethodSilently(
                "com.miui.home.launcher.pageindicators.LauncherIndicator", loader,
                "animateIndicator", View.class, boolean.class, boolean.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        if (!MainModule.mPrefs.getBoolean("launcher_hideseekpoints")
                                || !Boolean.TRUE.equals(param.getArgs()[1])) return;
                        Object owner = param.getThisObject();
                        if (!(owner instanceof View indicator) || !indicator.isAttachedToWindow()) return;
                        if (param.getArgs()[0] != ModuleHelper.getObjectFieldSilently(owner, "mScreenIndicator")) return;
                        Object launcher = ModuleHelper.getObjectFieldSilently(owner, "mLauncher");
                        if (launcher == null || launcher == ModuleHelper.NOT_EXIST_SYMBOL) return;
                        Object editing = launcherNoArgs(launcher, "isInEditing");
                        Object scrolling = launcherNoArgs(owner, "isScreenViewScrolling");
                        if (editing instanceof Boolean edit && scrolling instanceof Boolean moving) {
                            param.getArgs()[1] = WorkspaceSpacing.dots(edit, moving,
                                    MainModule.mPrefs.getBoolean("launcher_hideseekpoints_edit"));
                        }
                    }
                });
        if (modern) return;
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.pageindicators.AllAppsIndicator", lpparam.getClassLoader(), "shouldHide", HookerClassHelper.returnConstant(true));
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.pageindicators.AllAppsIndicator", lpparam.getClassLoader(), "hideAllAppsArrow", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Object mLauncher = XposedHelpers.getObjectField(param.getThisObject(), "mLauncher");
                if (mLauncher == null) return;
                View workspace = (View) XposedHelpers.getObjectField(mLauncher, "mWorkspace");
                boolean isInEditingMode = (boolean)XposedHelpers.callMethod(workspace, "isInNormalEditingMode");
                Context mContext = workspace.getContext();
                Handler mHandler = (Handler)XposedHelpers.getAdditionalInstanceField(workspace, "mHandlerEx");
                if (mHandler == null) {
                    mHandler = new Handler(mContext.getMainLooper()) {
                        @Override
                        public void handleMessage(Message msg) {
                            View seekBar = (View)msg.obj;
                            if (seekBar != null) {
                                seekBar.animate().alpha(0.0f).setDuration(300).withEndAction(new Runnable() {
                                    @Override
                                    public void run() {
                                        seekBar.setVisibility(View.GONE);
                                    }
                                });
                            }
                        }
                    };
                    XposedHelpers.setAdditionalInstanceField(workspace, "mHandlerEx", mHandler);
                }
                if (mHandler.hasMessages(666)) mHandler.removeMessages(666);
                View mScreenSeekBar = (View)XposedHelpers.getObjectField(param.getThisObject(), "mScreenIndicator");
                mScreenSeekBar.animate().cancel();
                if (!isInEditingMode && MainModule.mPrefs.getBoolean("launcher_hideseekpoints_edit")) {
                    mScreenSeekBar.setAlpha(0.0f);
                    mScreenSeekBar.setVisibility(View.GONE);
                    return;
                }
                mScreenSeekBar.setVisibility(View.VISIBLE);
                mScreenSeekBar.animate().alpha(1.0f).setDuration(300);
                if (!isInEditingMode) {
                    Message msg = Message.obtain(mHandler, 666);
                    msg.obj = mScreenSeekBar;
                    mHandler.sendMessageDelayed(msg, 600);
                }
            }
        });
    }

    public static void InfiniteScrollHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        Class<?> workspace = findClassIfExists("com.miui.home.launcher.Workspace", loader);
        if (workspace == null) return;
        // Intercept only completed workspace flings. Slow drags do not call
        // getSnapToScreenIndex on this ROM, and snap unit rounding alone has no direction.
        ModuleHelper.findAndHookMethodSilently(workspace, "snapByVelocity", int.class, int.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                if (!MainModule.mPrefs.getBoolean("launcher_infinitescroll")) return;
                Object view = param.getThisObject();
                try {
                    int gesture = (int) param.getArgs()[1];
                    if (gesture == 3) return;
                    int from = XposedHelpers.getIntField(view, "mCurrentScreenIndex");
                    int count = (int) launcherNoArgs(view, "getScreenCount");
                    if (from != 0 && from != count - 1) return;
                    Object launcher = XposedHelpers.getObjectField(view, "mLauncher");
                    if (launcher == null || !Boolean.FALSE.equals(launcherNoArgs(launcher, "isInEditing"))
                            || !Boolean.FALSE.equals(launcherNoArgs(launcher, "isWorkspaceLoading"))) return;
                    boolean overlay = (boolean) launcherNoArgs(launcher, "isMinusScreenShowing")
                            || (float) launcherNoArgs(launcher, "getOverLayoutProgress") > 0f;
                    float delta = 0;
                    if (gesture == 4) {
                        Object tracker = XposedHelpers.getObjectField(view, "mGestureVelocityTracker");
                        Object x = XposedHelpers.getObjectField(tracker, "mTx");
                        float start = XposedHelpers.getFloatField(x, "start");
                        float end = XposedHelpers.getFloatField(x, "prev");
                        if (start < 0 || end < 0) return;
                        delta = end - start;
                    }
                    int direction = WorkspaceSpacing.direction(gesture, delta, ((View) view).getWidth(),
                            ((View) view).getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
                    int target = WorkspaceSpacing.page(from, from, direction, count,
                            XposedHelpers.getIntField(view, "mScreenScrollLeftIndex"),
                            XposedHelpers.getIntField(view, "mScreenScrollRightIndex"),
                            (int) launcherNoArgs(view, "getVisibleRange"), overlay);
                    if (target == from) return;
                    Method snap = XposedHelpers.findMethodExact(workspace, "snapToScreen",
                            int.class, int.class, boolean.class);
                    snap.invoke(view, target, param.getArgs()[0], true);
                    param.returnAndSkip(null);
                } catch (Throwable ignored) {
                    // Leave native scrolling intact on incompatible versions.
                }
            }
        });
    }

    public static void UnlockGridsHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.settings.MiuiHomeSettings", lpparam.getClassLoader(), "onCreatePreferences", Bundle.class, String.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                XposedHelpers.callMethod(XposedHelpers.getObjectField(param.getThisObject(), "mScreenCellsConfig"), "setVisible", true);
            }
        });
        Class <?> DeviceConfigClass = XposedHelpers.findClass("com.miui.home.launcher.DeviceConfig", lpparam.getClassLoader());
        ModuleHelper.findAndHookMethod(DeviceConfigClass, "loadCellsCountConfig", Context.class, boolean.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                int sCellCountY = (int) XposedHelpers.getStaticObjectField(DeviceConfigClass, "sCellCountY");
                if (sCellCountY > 6) {
                    int cellHeight = (int) XposedHelpers.callStaticMethod(DeviceConfigClass, "getCellHeight");
                    XposedHelpers.setStaticObjectField(DeviceConfigClass, "sFolderCellHeight", cellHeight);
                }
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.ScreenUtils", lpparam.getClassLoader(), "getScreenCellsSizeOptions", Context.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                ArrayList<CharSequence> arrayList = new ArrayList<>();
                int cellCountXMin = 3;
                int cellCountXMax = 8;
                int cellCountYMin = 4;
                int cellCountYMax = 10;
                while (cellCountXMin <= cellCountXMax) {
                    for (int i = cellCountYMin; i <= cellCountYMax; i++) {
                        arrayList.add(cellCountXMin + "x" + i);
                    }
                    cellCountXMin++;
                }
                param.returnAndSkip(arrayList);
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.home.launcher.compat.LauncherCellCountCompatNoWord", lpparam.getClassLoader(), "setLoadResCellConfig", boolean.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.getArgs()[0] = true;
            }
        });

        ModuleHelper.hookAllMethods("com.miui.home.launcher.DeviceConfig", lpparam.getClassLoader(), "isCellSizeChangedByTheme", new MethodHook() {
            XposedInterface.HookHandle nowordHook;
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                nowordHook = ModuleHelper.findAndHookMethod("com.miui.home.launcher.common.Utilities", lpparam.getClassLoader(), "isNoWordModel", HookerClassHelper.returnConstant(false));
            }
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (nowordHook != null) nowordHook.unhook();
                nowordHook = null;
            }
        });
    }

    private static final java.util.HashSet<String> loggedFolderItemWidths = new java.util.HashSet<>();

    private static void logFolderLayout(String message) {
        if (!name.monwf.customiuizer.BuildConfig.DEBUG) return;
        try {
            android.util.Log.i("ButianFolder", "ButianFolder " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianFolder " + message);
        } catch (Throwable ignored) {
        }
    }

    private static boolean installModernFolder(ClassLoader loader, int storedColumns) {
        Class<?> view = findClassIfExists("com.miui.home.folder.FolderView", loader);
        if (view == null) {
            logFolderLayout("modern FolderView not found; falling back to legacy");
            return false;
        }
        logFolderLayout("installModernFolder begin storedColumns=" + storedColumns
                + " folderWidth=" + MainModule.mPrefs.getBoolean("launcher_folderwidth"));
        // The opened HyperOS folder is FolderView -> FolderGridView extends GridView.
        // Intercept the real column sink so both native setNumColumns(3) calls (grid ctor and
        // FolderView.onFinishInflate) already execute with the selected 4/5/6 value before layout.
        boolean sinkHooked = ModuleHelper.findAndHookMethodSilently("android.widget.GridView", loader,
                "setNumColumns", int.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        Object grid = param.getThisObject();
                        String className = grid == null ? "null" : grid.getClass().getName();
                        if (!FolderLayout.isModernFolderGridClass(className)) return;
                        int requested = (Integer) param.getArgs()[0];
                        int target = FolderLayout.columns(storedColumns, requested);
                        logFolderLayout("GridView.setNumColumns grid=" + className
                                + " stored=" + storedColumns + " requested=" + requested + " applied=" + target);
                        if (target != requested) param.getArgs()[0] = target;
                    }
                });
        logFolderLayout("hook GridView.setNumColumns installed=" + sinkHooked);
        MethodHook grid = new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                Object rawContent = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mContent");
                if (rawContent instanceof GridView content) {
                    int current = content.getNumColumns();
                    int targetColumns = FolderLayout.columns(storedColumns, current);
                    if (current != targetColumns) {
                        content.setNumColumns(targetColumns);
                        logFolderLayout("FolderView grid callback current=" + current + " target=" + targetColumns
                                + " stored=" + storedColumns + " changed=true");
                    } else {
                        logFolderLayout("FolderView grid callback current=" + current + " target=" + targetColumns
                                + " stored=" + storedColumns + " changed=false");
                    }
                } else {
                    logFolderLayout("FolderView grid callback mContent unavailable");
                }
            }
        };
        boolean finishHooked = ModuleHelper.findAndHookMethodSilently(view, "onFinishInflate", grid);
        boolean resetHooked = ModuleHelper.findAndHookMethodSilently(view, "resetFolderGridViewLayoutParams", grid);
        logFolderLayout("hook FolderView onFinishInflate=" + finishHooked + " resetLayoutParams=" + resetHooked);
        boolean itemMeasureHooked = false;
        if (storedColumns > 3 || MainModule.mPrefs.getBoolean("launcher_folderwidth")) {
            // ShortcutIcon is the TextView (compound icon + title) used by folder items.
            // Its own onMeasure caps only against the workspace cell width, not the actual
            // fitted FolderGridView column width, so long labels overflow at 6 columns.
            itemMeasureHooked = ModuleHelper.findAndHookMethodSilently(
                    "com.miui.home.launcher.ShortcutIcon", loader, "onMeasure",
                    int.class, int.class, new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            try {
                                if (!(param.getThisObject() instanceof View item)) return;
                                Object rawParent = item.getParent();
                                if (!(rawParent instanceof GridView grid)) return;
                                if (!FolderLayout.isModernFolderGridClass(rawParent.getClass().getName())) return;
                                int columnWidth = FolderLayout.itemWidth(grid.getColumnWidth(), grid.getWidth(),
                                        grid.getNumColumns(), grid.getHorizontalSpacing(),
                                        grid.getPaddingLeft(), grid.getPaddingRight());
                                if (columnWidth <= 0) return;
                                int widthSpec = (Integer) param.getArgs()[0];
                                int mode = View.MeasureSpec.getMode(widthSpec);
                                int requested = View.MeasureSpec.getSize(widthSpec);
                                if ((mode == View.MeasureSpec.EXACTLY || mode == View.MeasureSpec.AT_MOST)
                                        && requested > 0 && requested < columnWidth) {
                                    columnWidth = requested;
                                }
                                if (mode != View.MeasureSpec.EXACTLY || requested != columnWidth) {
                                    param.getArgs()[0] = View.MeasureSpec.makeMeasureSpec(
                                            columnWidth, View.MeasureSpec.EXACTLY);
                                }
                                String key = grid.getNumColumns() + ":" + columnWidth + ":" + mode + ":" + requested;
                                synchronized (loggedFolderItemWidths) {
                                    if (!loggedFolderItemWidths.add(key)) return;
                                }
                                logFolderLayout("itemMeasure bound grid=" + rawParent.getClass().getSimpleName()
                                        + " columns=" + grid.getNumColumns() + " columnWidth=" + columnWidth
                                        + " requestedMode=" + mode + " requestedSize=" + requested
                                        + " applied=EXACTLY/" + columnWidth + " ellipsize=inside-cell");
                            } catch (Throwable t) {
                                logFolderLayout("itemMeasure bound error=" + t.getClass().getSimpleName());
                            }
                        }
                    });
        }
        if (storedColumns > 3 || MainModule.mPrefs.getBoolean("launcher_folderwidth")) {
            ModuleHelper.findAndHookMethodSilently("com.miui.home.folder.FolderConfig", loader,
                    "getFolderGridViewWidth", Context.class, new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            Context context = (Context) param.getArgs()[0];
                            android.view.WindowManager manager = context.getSystemService(android.view.WindowManager.class);
                            if (manager == null || !(param.getResult() instanceof Integer nativeWidth)) return;
                            int screenWidth = manager.getCurrentWindowMetrics().getBounds().width();
                            int gap = Math.round(Helpers.dp2px(24));
                            int maximumWidth = Math.max(nativeWidth, screenWidth - gap);
                            int width = MainModule.mPrefs.getBoolean("launcher_folderwidth")
                                    ? maximumWidth : Math.min(maximumWidth, Math.round(nativeWidth * storedColumns / 3f));
                            param.setResult(width);
                        }
                    });
        }
        Class<?> folderIcon = findClassIfExists("com.miui.home.folder.FolderIcon", loader);
        boolean setupHooked = false;
        if (folderIcon != null) {
            setupHooked = ModuleHelper.findAndHookMethodSilently("com.miui.home.folder.FolderAnimController", loader,
                    "setupView", boolean.class, folderIcon, new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            Object gridView = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mAnimaFolderGridView");
                            int nativeColumns = 3;
                            if (gridView != null && gridView != ModuleHelper.NOT_EXIST_SYMBOL) {
                                Object numColumns = ModuleHelper.callMethodSilently(gridView, "getNumColumns");
                                if (numColumns instanceof Integer count && count > 0) nativeColumns = count;
                            }
                            int columns = FolderLayout.columns(storedColumns, nativeColumns);
                            int maxRowValue = 0;
                            XposedHelpers.setIntField(param.getThisObject(), "mFolderColumnCount", columns);
                            if (gridView != null && gridView != ModuleHelper.NOT_EXIST_SYMBOL) {
                                Object maxRow = ModuleHelper.callMethodSilently(gridView, "getMaxRow");
                                if (maxRow instanceof Integer rows && rows > 0) {
                                    maxRowValue = rows;
                                    XposedHelpers.setIntField(param.getThisObject(), "DISPLAY_COUNT_MAX", rows * columns);
                                }
                            }
                            logFolderLayout("setupView stored=" + storedColumns + " nativeColumns=" + nativeColumns
                                    + " columns=" + columns + " maxRow=" + maxRowValue
                                    + " displayCount=" + (maxRowValue > 0 ? maxRowValue * columns : -1));
                        }
                    });
        }
        logFolderLayout("modern folder hooked sink=" + sinkHooked + " finish=" + finishHooked
                + " reset=" + resetHooked + " setupView=" + setupHooked
                + " itemMeasure=" + itemMeasureHooked + " stored=" + storedColumns);
        return true;
    }

    public static void FolderColumnsHook(PackageReadyParam lpparam) {
        int storedCols = MainModule.mPrefs.getInt("launcher_folder_cols", 3);
        logFolderLayout("FolderColumnsHook entered storedCols=" + storedCols);
        if (installModernFolder(lpparam.getClassLoader(), storedCols)) return;
        final int cols = FolderLayout.columns(storedCols, 3);
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Folder", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                GridView mContent = (GridView) XposedHelpers.getObjectField(param.getThisObject(), "mContent");
                int target = FolderLayout.columns(storedCols, mContent.getNumColumns());
                if (mContent.getNumColumns() != target) mContent.setNumColumns(target);
                if (MainModule.mPrefs.getBoolean("launcher_folderwidth")) {
                    List containers = List.of(
                        XposedHelpers.getObjectField(param.getThisObject(), "mHeader")
                    );
                    for (Object containerObj: containers) {
                        ViewGroup container = (ViewGroup) containerObj;
                        ViewGroup.LayoutParams lp = container.getLayoutParams();
                        lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                        container.setLayoutParams(lp);
                    }
                    ViewGroup folder = (ViewGroup) param.getThisObject();
                    FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) folder.getLayoutParams();
                    int horizMargin = (int) Helpers.dp2px(10);
                    layoutParams.leftMargin = horizMargin;
                    layoutParams.rightMargin = horizMargin;
                }
            }
        });
        ModuleHelper.findAndHookConstructor("com.miui.home.launcher.FolderGridView", lpparam.getClassLoader(), Context.class, AttributeSet.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                GridView mContent = (GridView)param.getThisObject();
                int target = FolderLayout.columns(storedCols, mContent.getNumColumns());
                if (mContent.getNumColumns() != target) mContent.setNumColumns(target);
            }
        });
        Class<?> FolderIconClass = findClass("com.miui.home.launcher.FolderIcon", lpparam.getClassLoader());
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.folder.FolderAnimController", lpparam.getClassLoader(), "setupView", boolean.class, FolderIconClass, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                int maxRow = (int)ModuleHelper.getObjectFieldByPath(param.getThisObject(), "mAnimaFolderGridView.mMaxRow");
                XposedHelpers.setObjectField(param.getThisObject(), "DISPLAY_COUNT_MAX", maxRow * cols);
                XposedHelpers.setObjectField(param.getThisObject(), "mFolderColumnCount", cols);
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.folder.FolderAnimController", lpparam.getClassLoader(), "getGridItemTranslationY", int.class, int.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                int startY = (int)param.getArgs()[0];
                int itemIndex = (int)param.getArgs()[1];
                HashMap<Integer, Integer> mEndLocY = (HashMap<Integer, Integer>)XposedHelpers.getObjectField(param.getThisObject(), "mEndLocY");
                int intValue = startY - mEndLocY.get(Integer.valueOf((itemIndex / cols) * cols)).intValue();
                int mNormalEditModeCloseState = XposedHelpers.getIntField(param.getThisObject(), "mNormalEditModeCloseState");
                if (mNormalEditModeCloseState != 0) {
                    int[] iArr = (int[]) XposedHelpers.getObjectField(param.getThisObject(), "mGridEndLoc");
                    if (iArr[1] != 0) {
                        intValue = startY - iArr[1];
                    }
                }
                param.returnAndSkip((double) intValue);
            }
        });
        if (MainModule.mPrefs.getBoolean("launcher_folderwidth")) {
            ModuleHelper.findAndHookMethod("com.miui.home.launcher.common.Utilities", lpparam.getClassLoader(), "getFolderGridViewWidth", Context.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) throws Throwable {
                    param.returnAndSkip(-1);
                }
            });
            ModuleHelper.findAndHookMethod("com.miui.home.launcher.Folder", lpparam.getClassLoader(), "showOrHideFolderBorderLine", boolean.class, new MethodHook() {
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    View gridBackground = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "mBackgroundView");
                    ViewGroup.LayoutParams layoutParams = gridBackground.getLayoutParams();
                    View mContent = (View) XposedHelpers.getObjectField(param.getThisObject(), "mContent");
                    layoutParams.width = mContent.getMeasuredWidth() - (int)Helpers.dp2px(4);
                }
            });
        }
    }

    private static void logTitle(String message) {
        if (!name.monwf.customiuizer.BuildConfig.DEBUG) return;
        try {
            android.util.Log.e("ButianTitle", "ButianTitle " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianTitle " + message);
        } catch (Throwable ignored) {
        }
    }

    private static int requestedTitleSizeSp() {
        return ShortcutStyle.titleSizeSp(MainModule.mPrefs.getInt("launcher_titlefontsize", 5));
    }

    /** Applies only the user's selected SP value (> default 5); retains native size otherwise. */
    private static boolean applyRequestedTitleSize(Object target, String path) {
        int sp = requestedTitleSizeSp();
        if (sp == 0) return false;
        if (!(target instanceof TextView textView)) {
            logTitle("skip path=" + path + " reason=target_not_TextView target="
                    + (target == null ? "null" : target.getClass().getName()));
            return false;
        }
        try {
            float targetPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp,
                    textView.getResources().getDisplayMetrics());
            float before = textView.getTextSize();
            boolean changed = Math.abs(before - targetPx) > 0.01f;
            if (changed) textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
            Object logged = null;
            try {
                logged = XposedHelpers.getAdditionalInstanceField(textView, "butianTitleAppliedLogged");
            } catch (Throwable ignored) {
            }
            if (changed || logged == null) {
                try {
                    XposedHelpers.setAdditionalInstanceField(textView, "butianTitleAppliedLogged", Boolean.TRUE);
                } catch (Throwable ignored) {
                }
                logTitle("applied path=" + path + " target=" + textView.getClass().getName()
                        + " unit=SP sp=" + sp + " beforePx=" + before + " afterPx=" + textView.getTextSize());
            }
            return true;
        } catch (Throwable t) {
            logTitle("apply error path=" + path + " exception=" + t.getClass().getName() + ":" + t.getMessage());
            return false;
        }
    }

    private static boolean shortcutTitleMetricHooksInstalled;
    private static volatile boolean shortcutTitleMetricHooksActive;

    private static void logIcon(String message) {
        if (!name.monwf.customiuizer.BuildConfig.DEBUG) return;
        try {
            android.util.Log.e("ButianIcon", "ButianIcon " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianIcon " + message);
        } catch (Throwable ignored) {
        }
    }

    private static float requestedIconScale() {
        return ShortcutStyle.scale(MainModule.mPrefs.getInt("launcher_iconscale", 45));
    }

    private static boolean wasLogged(Object target, String field) {
        try {
            return Boolean.TRUE.equals(XposedHelpers.getAdditionalInstanceField(target, field));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void markLogged(Object target, String field) {
        try {
            XposedHelpers.setAdditionalInstanceField(target, field, Boolean.TRUE);
        } catch (Throwable ignored) {
        }
    }

    private static String shortcutIconDrawableBounds(Object target) {
        Object raw = ModuleHelper.getObjectFieldSilently(target, "mIconDrawable");
        if (raw instanceof android.graphics.drawable.Drawable drawable) {
            Rect bounds = drawable.getBounds();
            return "[" + bounds.left + "," + bounds.top + "," + bounds.right + "," + bounds.bottom + "]";
        }
        return "unavailable";
    }

    /**
     * Real com.miui.home.ItemIcon subclasses (folder/progress icons) own a FrameLayout
     * mIconContainer. Scale only its inner icon layer around its center; the title has
     * a separate view and the root hit rect/layout size stays native.
     */
    private static boolean applyRequestedItemIconScale(Object target, String path) {
        float baseScale = requestedIconScale();
        if (baseScale == 1f || !(target instanceof ViewGroup item)) return false;
        try {
            Object rawContainer = ModuleHelper.getObjectFieldSilently(target, "mIconContainer");
            if (!(rawContainer instanceof ViewGroup container) || container.getChildCount() == 0) {
                if (!wasLogged(target, "butianIconScaleSkipLogged")) {
                    markLogged(target, "butianIconScaleSkipLogged");
                    logIcon("iconScale skipped path=" + path + " class=" + target.getClass().getName()
                            + " reason=mIconContainerUnavailable layoutUntouched=true");
                }
                return false;
            }
            View iconLayer = container.getChildAt(0);
            if (iconLayer == null) return false;
            container.setClipChildren(false);
            container.setClipToPadding(false);
            item.setClipChildren(false);
            item.setClipToPadding(false);
            float before = iconLayer.getScaleX();
            if (Math.abs(before - baseScale) > 0.0001f || Math.abs(iconLayer.getScaleY() - baseScale) > 0.0001f) {
                iconLayer.setScaleX(baseScale);
                iconLayer.setScaleY(baseScale);
            }
            if (!wasLogged(target, "butianIconScaleAppliedLogged")) {
                markLogged(target, "butianIconScaleAppliedLogged");
                logIcon("iconScale applied path=" + path + " class=" + target.getClass().getName()
                        + " layer=" + iconLayer.getClass().getSimpleName()
                        + " requestedRaw=" + MainModule.mPrefs.getInt("launcher_iconscale", 45)
                        + " baseScale=" + baseScale + " beforeScale=" + before
                        + " afterScale=" + iconLayer.getScaleX()
                        + " titleSeparate=true layoutUntouched=true");
            }
            return true;
        } catch (Throwable t) {
            logIcon("iconScale ItemIcon error path=" + path + " exception=" + t.getClass().getName() + ":" + t.getMessage());
            return false;
        }
    }

    /**
     * Real com.miui.home.launcher.ShortcutIcon extends TextView and draws its icon as
     * the top compound drawable. Use its own public setIconDrawableScale(intrinsic
     * mLauncherIconWidth/Height, not the view's layout bounds) to resize only the painted
     * icon. mRatio=0.5 centers the scaled bounds. Skip while a native folder transition
     * is animating intermediate values; once it returns to 1.0, reapply our idle scale.
     */
    private static boolean applyRequestedShortcutIconScale(Object target, String path) {
        float baseScale = requestedIconScale();
        if (baseScale == 1f || target == null) return false;
        try {
            Object rawScale = ModuleHelper.getObjectFieldSilently(target, "mIconDrawableScale");
            if (!(rawScale instanceof Float)) return false;
            float current = (Float) rawScale;
            boolean idleNative = Math.abs(current - 1f) <= 0.0001f;
            boolean idleRequested = Math.abs(current - baseScale) <= 0.0001f;
            if (!idleNative && !idleRequested) return false;
            float before = current;
            String beforeBounds = shortcutIconDrawableBounds(target);
            XposedHelpers.setFloatField(target, "mRatio", 0.5f);
            XposedHelpers.callMethod(target, "setIconDrawableScale", baseScale);
            Object afterRaw = ModuleHelper.getObjectFieldSilently(target, "mIconDrawableScale");
            float after = afterRaw instanceof Float ? (Float) afterRaw : -1f;
            if (!wasLogged(target, "butianIconScaleAppliedLogged")) {
                markLogged(target, "butianIconScaleAppliedLogged");
                logIcon("iconScale applied path=" + path + " class=" + target.getClass().getName()
                        + " requestedRaw=" + MainModule.mPrefs.getInt("launcher_iconscale", 45)
                        + " baseScale=" + baseScale + " drawableScaleBefore=" + before
                        + " drawableScaleAfter=" + after + " boundsBefore=" + beforeBounds
                        + " boundsAfter=" + shortcutIconDrawableBounds(target)
                        + " nativeDrawableApi=setIconDrawableScale intrinsicLayoutUntouched=true");
            }
            return true;
        } catch (Throwable t) {
            logIcon("iconScale ShortcutIcon error path=" + path + " exception=" + t.getClass().getName() + ":" + t.getMessage());
            return false;
        }
    }

    public static void IconScaleHook(PackageReadyParam lpparam) {
        final int requestedRaw = MainModule.mPrefs.getInt("launcher_iconscale", 45);
        final float baseScale = ShortcutStyle.scale(requestedRaw);
        if (baseScale == 1f) {
            logIcon("iconScale inactive requestedRaw=" + requestedRaw + " baseScale=1 native=true");
            return;
        }
        logIcon("iconScale active requestedRaw=" + requestedRaw + " baseScale=" + baseScale);
        ClassLoader loader = lpparam.getClassLoader();
        boolean itemFinish = ModuleHelper.findAndHookMethodSilently("com.miui.home.ItemIcon", loader,
                "onFinishInflate", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        applyRequestedItemIconScale(param.getThisObject(), "ItemIcon.onFinishInflate");
                    }
                });
        boolean shortcutDrawables = ModuleHelper.findAndHookMethodSilently(
                "com.miui.home.launcher.ShortcutIcon", loader, "applyCompoundDrawables",
                android.graphics.drawable.Drawable.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        applyRequestedShortcutIconScale(param.getThisObject(), "ShortcutIcon.applyCompoundDrawables");
                    }
                });
        boolean shortcutDraw = ModuleHelper.findAndHookMethodSilently(
                "com.miui.home.launcher.ShortcutIcon", loader, "onDraw", android.graphics.Canvas.class,
                new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        applyRequestedShortcutIconScale(param.getThisObject(), "ShortcutIcon.onDraw");
                    }
                });
        boolean titleCompensationHooks = baseScale > 1f && ensureShortcutTitleMetricHooks(loader);
        logIcon("iconScale hooks ItemIcon.onFinishInflate=" + itemFinish
                + " ShortcutIcon.applyCompoundDrawables=" + shortcutDrawables
                + " ShortcutIcon.onDraw=" + shortcutDraw
                + " titleCompensationHooks=" + titleCompensationHooks
                + " oldHooksInstalled=false");
        if (!itemFinish || !shortcutDrawables || !shortcutDraw || (baseScale > 1f && !titleCompensationHooks)) {
            logIcon("iconScale requiredHookIncomplete=true itemFinish=" + itemFinish
                    + " shortcutDrawables=" + shortcutDrawables + " shortcutDraw=" + shortcutDraw
                    + " titleCompensationHooks=" + titleCompensationHooks);
        }
    }

    public static void TitleFontSizeHook(PackageReadyParam lpparam) {
        final int requestedSp = requestedTitleSizeSp();
        if (requestedSp == 0) {
            logTitle("titleFontSize inactive requested<=5 native=true");
            return;
        }
        logTitle("titleFontSize active=true requestedSP=" + requestedSp);
        ClassLoader loader = lpparam.getClassLoader();

        // Real workspace ItemIcon: mTitleView/getTitleView() is com.miui.home.icon.TitleTextView (a TextView).
        boolean itemFinish = ModuleHelper.findAndHookMethodSilently("com.miui.home.ItemIcon", loader,
                "onFinishInflate", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        Object title = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mTitleView");
                        if (!(title instanceof TextView)) {
                            title = ModuleHelper.callMethodSilently(param.getThisObject(), "getTitleView");
                        }
                        applyRequestedTitleSize(title, "ItemIcon.onFinishInflate(mTitleView)");
                    }
                });
        boolean titleViewCtor = false;
        try {
            XposedHelpers.findAndHookConstructor("com.miui.home.icon.TitleTextView", loader,
                    Context.class, AttributeSet.class, new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            applyRequestedTitleSize(param.getThisObject(), "TitleTextView.<init>");
                        }
                    });
            titleViewCtor = true;
        } catch (Throwable t) {
            logTitle("hook TitleTextView.<init> error=" + t.getClass().getName() + ":" + t.getMessage());
        }
        boolean titleViewReset = ModuleHelper.findAndHookMethodSilently("com.miui.home.icon.TitleTextView", loader,
                "updateSizeOnIconSizeChanged", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        // Native update resets DeviceConfigs default first; reapply the selected SP.
                        applyRequestedTitleSize(param.getThisObject(), "TitleTextView.updateSizeOnIconSizeChanged");
                    }
                });
        logTitle("hooks ItemIcon.onFinishInflate(mTitleView)=" + itemFinish
                + " TitleTextView.<init>=" + titleViewCtor + " TitleTextView.updateSizeOnIconSizeChanged=" + titleViewReset);

        // Real launcher ShortcutIcon extends TextView: it draws compound icon + title itself, so size self.
        boolean shortcutFinish = ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.ShortcutIcon", loader,
                "onFinishInflate", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        applyRequestedTitleSize(param.getThisObject(), "ShortcutIcon.onFinishInflate(self)");
                    }
                });
        boolean shortcutCreate = ModuleHelper.hookAllMethodsSilently("com.miui.home.launcher.ShortcutIcon", loader,
                "createShortcutIcon", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        applyRequestedTitleSize(param.getResult(), "ShortcutIcon.createShortcutIcon(result)");
                    }
                });
        boolean shortcutXml = ModuleHelper.hookAllMethodsSilently("com.miui.home.launcher.ShortcutIcon", loader,
                "fromXml", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        applyRequestedTitleSize(param.getResult(), "ShortcutIcon.fromXml(result)");
                    }
                });
        boolean shortcutUpdate = ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.ShortcutIcon", loader,
                "updateSizeOnIconSizeChanged", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        // Native resets to DeviceConfigs default; reapply the user's SP value.
                        applyRequestedTitleSize(param.getThisObject(), "ShortcutIcon.updateSizeOnIconSizeChanged");
                    }
                });
        boolean shortcutTitleSize = ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.ShortcutIcon", loader,
                "updateTitleSize", new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        // Native updateTitleSize resets non-default text size to the default on every measure.
                        int sp = requestedTitleSizeSp();
                        if (sp == 0) return;
                        applyRequestedTitleSize(param.getThisObject(), "ShortcutIcon.updateTitleSize");
                        param.returnAndSkip(null);
                    }
                });
        boolean shortcutMeasure = ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.ShortcutIcon", loader,
                "onMeasure", int.class, int.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        // Final fallback if the private updateTitleSize was inlined into onMeasure by R8.
                        applyRequestedTitleSize(param.getThisObject(), "ShortcutIcon.onMeasure(self)");
                    }
                });
        logTitle("hooks ShortcutIcon.onFinishInflate(self)=" + shortcutFinish
                + " createShortcutIcon=" + shortcutCreate + " fromXml=" + shortcutXml
                + " updateSizeOnIconSizeChanged=" + shortcutUpdate
                + " updateTitleSize=" + shortcutTitleSize + " onMeasure=" + shortcutMeasure);
        if (!itemFinish || !titleViewReset || !shortcutTitleSize || !shortcutMeasure) {
            logTitle("titleFontSize requiredHookIncomplete=true itemFinish=" + itemFinish
                    + " titleViewReset=" + titleViewReset + " shortcutTitleSize=" + shortcutTitleSize
                    + " shortcutMeasure=" + shortcutMeasure);
        }
    }

    private static int requestedTitleTopMarginPx(android.content.Context context) {
        if (context == null) return 0;
        int raw = MainModule.mPrefs.getInt("launcher_titletopmargin", 0);
        return ShortcutStyle.titleTopMarginPx(raw, context.getResources().getDisplayMetrics().density);
    }

    /**
     * Actual ItemIcon titles are com.miui.home.icon.TitleTextView. Native onMeasure
     * resets the child's topMargin to DeviceConfigs.getTitleMarginTop() on every pass,
     * so apply the user's signed delta after that reset. Mutating the existing margin
     * params inside the measure pass lets the parent's subsequent layout consume it;
     * no new view/container or touch-area change is introduced.
     */
    private static boolean applyRequestedItemTitleTopMargin(Object target, String path) {
        if (!(target instanceof View title)) return false;
        int deltaPx = requestedTitleTopMarginPx(title.getContext());
        if (deltaPx == 0) return false;
        try {
            ViewGroup.LayoutParams rawParams = title.getLayoutParams();
            if (!(rawParams instanceof ViewGroup.MarginLayoutParams margins)) {
                if (!wasLogged(target, "butianTitleMarginSkipLogged")) {
                    markLogged(target, "butianTitleMarginSkipLogged");
                    logTitle("titleTopMargin skipped path=" + path + " target=" + target.getClass().getName()
                            + " reason=notMarginLayoutParams");
                }
                return false;
            }
            int nativeMarginPx = margins.topMargin;
            int targetMarginPx = nativeMarginPx + deltaPx;
            if (margins.topMargin != targetMarginPx) margins.topMargin = targetMarginPx;
            if (!wasLogged(target, "butianTitleMarginAppliedLogged")) {
                markLogged(target, "butianTitleMarginAppliedLogged");
                logTitle("titleTopMargin applied path=" + path + " target=" + target.getClass().getName()
                        + " requestedRaw=" + MainModule.mPrefs.getInt("launcher_titletopmargin", 0)
                        + " nativeTopMarginPx=" + nativeMarginPx + " deltaPx=" + deltaPx
                        + " appliedTopMarginPx=" + margins.topMargin + " titleOnly=true");
            }
            return true;
        } catch (Throwable t) {
            logTitle("titleTopMargin TitleTextView error path=" + path + " exception=" + t.getClass().getName() + ":" + t.getMessage());
            return false;
        }
    }

    /**
     * Bottom overflow of the scaled compound drawable beyond ShortcutIcon's native
     * mLauncherIconHeight box. Uses the icon's own intrinsic fields (not the view width,
     * which may be narrower in folders/dock) and the same bounds math as the native
     * setIconDrawableScale(float). Scale <= 1 returns zero and installs no compensation.
     */
    private static int requestedShortcutIconScaleCompensationPx(Object target) {
        float baseScale = requestedIconScale();
        if (baseScale <= 1f || target == null) return 0;
        Object rawWidth = ModuleHelper.getObjectFieldSilently(target, "mLauncherIconWidth");
        Object rawHeight = ModuleHelper.getObjectFieldSilently(target, "mLauncherIconHeight");
        if (!(rawWidth instanceof Integer nativeWidth) || !(rawHeight instanceof Integer nativeHeight)) {
            if (!wasLogged(target, "butianIconTitleCompSkipLogged")) {
                markLogged(target, "butianIconTitleCompSkipLogged");
                logIcon("iconScale titleCompensation skipped class=" + target.getClass().getName()
                        + " reason=iconDimensionsUnavailable baseScale=" + baseScale);
            }
            return 0;
        }
        int compensationPx = ShortcutStyle.shortcutIconTitleCompensationPx(nativeWidth, nativeHeight, baseScale);
        if (compensationPx == 0 && !wasLogged(target, "butianIconTitleCompSkipLogged")) {
            markLogged(target, "butianIconTitleCompSkipLogged");
            logIcon("iconScale titleCompensation skipped class=" + target.getClass().getName()
                    + " reason=noLowerOverflow nativeWidthPx=" + nativeWidth
                    + " nativeHeightPx=" + nativeHeight + " baseScale=" + baseScale);
        }
        return compensationPx;
    }

    /**
     * One shared pair of ShortcutIcon hooks owns both the explicit title margin and the
     * iconscale overlap compensation. Installing it once prevents double-counting when
     * both preferences are active. Inactive until both hooks registered successfully.
     */
    private static synchronized boolean ensureShortcutTitleMetricHooks(ClassLoader loader) {
        if (shortcutTitleMetricHooksInstalled) return shortcutTitleMetricHooksActive;
        shortcutTitleMetricHooksInstalled = true;
        boolean topPadding = ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.ShortcutIcon", loader,
                "getTopPadding", int.class, boolean.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        if (!shortcutTitleMetricHooksActive) return;
                        compensateShortcutTitleTopPadding(param.getThisObject(), param);
                    }
                });
        boolean measure = false;
        if (topPadding) {
            measure = ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.ShortcutIcon", loader,
                    "onMeasure", int.class, int.class, new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (!shortcutTitleMetricHooksActive) return;
                            // Must precede native getTopPadding(), which reads the adjusted gap.
                            applyRequestedShortcutTitleGap(param.getThisObject(), "ShortcutIcon.onMeasure");
                        }
                    });
        }
        shortcutTitleMetricHooksActive = topPadding && measure;
        logIcon("titleCompensation hooks ShortcutIcon.getTopPadding=" + topPadding
                + " ShortcutIcon.onMeasure=" + measure
                + " active=" + shortcutTitleMetricHooksActive + " installedOnce=true");
        return shortcutTitleMetricHooksActive;
    }

    /**
     * ShortcutIcon draws icon+title itself. Its compound drawable padding is the gap
     * under the native icon box. Add BOTH independent shifts to that gap exactly once:
     *   1) explicit launcher_titletopmargin signed delta;
     *   2) when iconscale > 1, the lower overflow of the centered scaled drawable.
     * Growing the gap makes native centering move the icon up by total/2; the paired
     * getTopPadding hook adds total/2 back, so the icon baseline is preserved and the
     * title moves by the full total. No icon size, view bounds or hit rect is changed.
     */
    private static boolean applyRequestedShortcutTitleGap(Object target, String path) {
        if (!(target instanceof TextView text)) return false;
        int explicitDeltaPx = requestedTitleTopMarginPx(text.getContext());
        int scaleCompensationPx = requestedShortcutIconScaleCompensationPx(target);
        int totalDeltaPx = explicitDeltaPx + scaleCompensationPx;
        if (totalDeltaPx == 0) return false;
        try {
            Object stored = null;
            try {
                stored = XposedHelpers.getAdditionalInstanceField(target, "butianNativeTitleGapPx");
            } catch (Throwable ignored) {
            }
            int nativeGapPx;
            if (stored instanceof Integer) {
                nativeGapPx = (Integer) stored;
            } else {
                // Before our first adjustment this is the gap set by ShortcutIcon's ctor
                // from DeviceConfigs.getTitleMarginTop() (3dp normally, 2dp for 2-line operators).
                nativeGapPx = text.getCompoundDrawablePadding();
                XposedHelpers.setAdditionalInstanceField(target, "butianNativeTitleGapPx", nativeGapPx);
            }
            int targetGapPx = ShortcutStyle.compoundTitleGapPx(nativeGapPx, totalDeltaPx);
            if (text.getCompoundDrawablePadding() != targetGapPx) {
                text.setCompoundDrawablePadding(targetGapPx);
            }
            if (!wasLogged(target, "butianTitleMetricGapLogged")) {
                markLogged(target, "butianTitleMetricGapLogged");
                logTitle("titleTopMargin applied path=" + path + " target=" + target.getClass().getName()
                        + " requestedRaw=" + MainModule.mPrefs.getInt("launcher_titletopmargin", 0)
                        + " nativeGapPx=" + nativeGapPx + " explicitMarginPx=" + explicitDeltaPx
                        + " scaleCompensationPx=" + scaleCompensationPx + " totalGapDeltaPx=" + totalDeltaPx
                        + " appliedGapPx=" + text.getCompoundDrawablePadding()
                        + " nativeIconBoundsApi=true viewBoundsUntouched=true");
            }
            if (scaleCompensationPx > 0 && !wasLogged(target, "butianIconTitleCompLogged")) {
                markLogged(target, "butianIconTitleCompLogged");
                Object rawWidth = ModuleHelper.getObjectFieldSilently(target, "mLauncherIconWidth");
                Object rawHeight = ModuleHelper.getObjectFieldSilently(target, "mLauncherIconHeight");
                logIcon("iconScale titleCompensation path=" + path + " class=" + target.getClass().getName()
                        + " requestedRaw=" + MainModule.mPrefs.getInt("launcher_iconscale", 45)
                        + " baseScale=" + requestedIconScale() + " nativeIconWidthPx=" + rawWidth
                        + " nativeIconHeightPx=" + rawHeight + " lowerOverflowPx=" + scaleCompensationPx
                        + " explicitMarginPx=" + explicitDeltaPx + " totalTitleShiftPx=" + totalDeltaPx
                        + " nativeGapPx=" + nativeGapPx + " appliedGapPx=" + text.getCompoundDrawablePadding()
                        + " lowerOverlapCompensated=true titleOnly=true layoutUntouched=true");
            }
            return true;
        } catch (Throwable t) {
            logTitle("titleTopMargin ShortcutIcon gap error path=" + path + " exception=" + t.getClass().getName() + ":" + t.getMessage());
            return false;
        }
    }

    private static void compensateShortcutTitleTopPadding(Object target, MethodHookParam param) {
        if (!(param.getArgs()[1] instanceof Boolean hidden) || hidden) return;
        if (!(target instanceof View view) || !(param.getResult() instanceof Integer centeredTopPx)) return;
        int explicitDeltaPx = requestedTitleTopMarginPx(view.getContext());
        int scaleCompensationPx = requestedShortcutIconScaleCompensationPx(target);
        int totalDeltaPx = explicitDeltaPx + scaleCompensationPx;
        if (totalDeltaPx == 0) return;
        int compensatedPx = ShortcutStyle.titleOnlyTopPaddingPx(centeredTopPx, totalDeltaPx);
        param.setResult(compensatedPx);
        if (!wasLogged(target, "butianTitleMetricPaddingLogged")) {
            markLogged(target, "butianTitleMetricPaddingLogged");
            logTitle("titleTopMargin padding path=ShortcutIcon.getTopPadding target=" + target.getClass().getName()
                    + " requestedRaw=" + MainModule.mPrefs.getInt("launcher_titletopmargin", 0)
                    + " centeredTopBeforeCompensationPx=" + centeredTopPx
                    + " explicitMarginPx=" + explicitDeltaPx + " scaleCompensationPx=" + scaleCompensationPx
                    + " totalTitleShiftPx=" + totalDeltaPx + " compensatedTopPaddingPx=" + compensatedPx
                    + " iconBaselinePreserved=true");
        }
    }

    public static void TitleTopMarginHook(PackageReadyParam lpparam) {
        final int requestedRaw = MainModule.mPrefs.getInt("launcher_titletopmargin", 0);
        final int deltaDp = ShortcutStyle.titleTopMarginDp(requestedRaw);
        final boolean explicitActive = requestedRaw > 0 && deltaDp != 0;
        final boolean scaleCompensation = requestedIconScale() > 1f;
        if (!explicitActive) {
            logTitle("titleTopMargin inactive requestedRaw=" + requestedRaw + " deltaDp=" + deltaDp
                    + " nativeExplicit=true scaleCompensation=" + scaleCompensation);
        } else {
            logTitle("titleTopMargin active requestedRaw=" + requestedRaw + " deltaDp=" + deltaDp);
        }
        ClassLoader loader = lpparam.getClassLoader();
        boolean titleMeasure = false;
        if (explicitActive) {
            titleMeasure = ModuleHelper.findAndHookMethodSilently("com.miui.home.icon.TitleTextView", loader,
                    "onMeasure", int.class, int.class, new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            // Runs after native reset of topMargin to DeviceConfigs.getTitleMarginTop().
                            applyRequestedItemTitleTopMargin(param.getThisObject(), "TitleTextView.onMeasure");
                        }
                    });
        }
        boolean shortcutTitleMetrics = false;
        if (explicitActive || scaleCompensation) shortcutTitleMetrics = ensureShortcutTitleMetricHooks(loader);
        logTitle("titleTopMargin hooks explicitActive=" + explicitActive + " requestedRaw=" + requestedRaw
                + " deltaDp=" + deltaDp + " TitleTextView.onMeasure=" + titleMeasure
                + " shortcutTitleMetrics=" + shortcutTitleMetrics
                + " shortcutAtomic=" + shortcutTitleMetricHooksActive
                + " scaleCompensation=" + scaleCompensation + " oldHooksInstalled=false");
        if ((explicitActive && !titleMeasure) || ((explicitActive || scaleCompensation) && !shortcutTitleMetrics)) {
            logTitle("titleTopMargin requiredHookIncomplete=true explicitActive=" + explicitActive
                    + " titleMeasure=" + titleMeasure + " shortcutTitleMetrics=" + shortcutTitleMetrics
                    + " scaleCompensation=" + scaleCompensation);
        }
    }

    private static void IconScaleLegacyDisabled(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.ShortcutIcon", lpparam.getClassLoader(), "restoreToInitState", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                ViewGroup mIconContainer = (ViewGroup)XposedHelpers.getObjectField(param.getThisObject(), "mIconContainer");
                if (mIconContainer == null || mIconContainer.getChildAt(0) == null) return;
                float multx = ShortcutStyle.scale(MainModule.mPrefs.getInt("launcher_iconscale", 45));
                mIconContainer.getChildAt(0).setScaleX(multx);
                mIconContainer.getChildAt(0).setScaleY(multx);
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.home.launcher.ItemIcon", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                float multx = ShortcutStyle.scale(MainModule.mPrefs.getInt("launcher_iconscale", 45));

                ViewGroup mIconContainer = (ViewGroup)XposedHelpers.getObjectField(param.getThisObject(), "mIconContainer");
                if (mIconContainer != null && mIconContainer.getChildAt(0) != null) {
                    mIconContainer.getChildAt(0).setScaleX(multx);
                    mIconContainer.getChildAt(0).setScaleY(multx);
                    mIconContainer.setClipToPadding(false);
                    mIconContainer.setClipChildren(false);
                }

                if (multx > 1) {
                    final TextView mMessage = (TextView)XposedHelpers.getObjectField(param.getThisObject(), "mMessage");
                    if (mMessage != null)
                        mMessage.addTextChangedListener(new TextWatcher() {
                            @Override
                            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                            @Override
                            public void onTextChanged(CharSequence s, int start, int before, int count) {}

                            @Override
                            public void afterTextChanged(Editable s) {
                                int maxWidth = mMessage.getResources().getDimensionPixelSize(mMessage.getResources().getIdentifier("icon_message_max_width", "dimen", lpparam.getPackageName()));
                                mMessage.measure(View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST));
                                mMessage.setTranslationX(-mMessage.getMeasuredWidth() * (multx - 1) / 2f);
                                mMessage.setTranslationY(mMessage.getMeasuredHeight() * (multx - 1) / 2f);
                            }
                        });
                }

                XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "mMessageAnimationOrig", XposedHelpers.getObjectField(param.getThisObject(), "mMessageAnimation"));
                XposedHelpers.setObjectField(param.getThisObject(), "mMessageAnimation", new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Runnable mMessageAnimationOrig = (Runnable)XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "mMessageAnimationOrig");
                            mMessageAnimationOrig.run();
                            boolean mIsShowMessageAnimation = XposedHelpers.getBooleanField(param.getThisObject(), "mIsShowMessageAnimation");
                            if (mIsShowMessageAnimation) {
                                View mMessage = (View)XposedHelpers.getObjectField(param.getThisObject(), "mMessage");
                                mMessage.animate().cancel();
                                mMessage.animate().scaleX(multx).scaleY(multx).setStartDelay(0).start();
                            }
                        } catch (Throwable t) {
                            XposedHelpers.log(t);
                        }
                    }
                });

//				if (mult <= 1) return;
//				TextView mMessage = (TextView)XposedHelpers.getObjectField(param.getThisObject(), "mMessage");
//				if (mMessage != null) {
//					int width = mMessage.getResources().getDimensionPixelSize(mMessage.getResources().getIdentifier("icon_message_max_width", "dimen", lpparam.getPackageName()));
//					mMessage.setTranslationX(-width/2f * (1f - 1f / mult));
//					mMessage.setTranslationY(width/2f * (1f - 1f / mult));
//				}
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.home.launcher.ItemIcon", lpparam.getClassLoader(), "getIconLocation", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                float multx = ShortcutStyle.scale(MainModule.mPrefs.getInt("launcher_iconscale", 45));
                Rect rect = (Rect)param.getResult();
                if (rect == null) return;
                rect.right = rect.left + Math.round(rect.width() * multx);
                rect.bottom = rect.top + Math.round(rect.height() * multx);
                param.setResult(rect);
            }
        });

        ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.gadget.ClearButton", lpparam.getClassLoader(), "onCreate", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                ViewGroup mIconContainer = (ViewGroup)XposedHelpers.getObjectField(param.getThisObject(), "mIconContainer");
                if (mIconContainer == null || mIconContainer.getChildAt(0) == null) return;
                float multx = ShortcutStyle.scale(MainModule.mPrefs.getInt("launcher_iconscale", 45));
                mIconContainer.getChildAt(0).setScaleX(multx);
                mIconContainer.getChildAt(0).setScaleY(multx);
            }
        });

//		ModuleHelper.findAndHookMethod("com.miui.home.launcher.Folder", lpparam.getClassLoader(), "onOpen", boolean.class, new MethodHook() {
//			@Override
//			protected void after(final MethodHookParam param) throws Throwable {
//				XposedHelpers.setFloatField(param.getThisObject(), "mItemIconToPreviewIconScale", -1.0f);
//			}
//		});
//
//		ModuleHelper.findAndHookMethod("com.miui.home.launcher.Folder", lpparam.getClassLoader(), "changeItemsInFolderDuringOpenAndCloseAnimation", float.class, new MethodHook() {
//			@Override
//			protected void after(final MethodHookParam param) throws Throwable {
//				float multx = (float)Math.sqrt(MainModule.mPrefs.getInt("launcher_iconscale", 100) / 100f);
//				ViewGroup mContent = (ViewGroup)XposedHelpers.getObjectField(param.getThisObject(), "mContent");
//				for (int i = 0; i < mContent.getChildCount(); i++) {
//					String cls = mContent.getChildAt(i).getClass().getSimpleName();
//					if ("ItemIcon".equals(cls) || "ShortcutIcon".equals(cls) || "FolderIcon".equals(cls)) {
//						View iconContainer = (View)XposedHelpers.callMethod(mContent.getChildAt(i), "getIconContainer");
//						float mult = (float)param.getArgs()[0] * multx;
//						iconContainer.setScaleX(mult);
//						iconContainer.setScaleY(mult);
//					}
//				}
//			}
//		});
    }

    private static void TitleFontSizeLegacyDisabled(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.ItemIcon", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                TextView mTitle = (TextView)XposedHelpers.getObjectField(param.getThisObject(), "mTitle");
                if (mTitle != null) mTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, MainModule.mPrefs.getInt("launcher_titlefontsize", 5));
            }
        });

        ModuleHelper.hookAllMethods("com.miui.home.launcher.ShortcutIcon", lpparam.getClassLoader(), "fromXml", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Object buddyIcon = XposedHelpers.callMethod(param.getArgs()[3], "getBuddyIconView", param.getArgs()[2]);
                if (buddyIcon == null) return;
                TextView mTitle = (TextView)XposedHelpers.getObjectField(buddyIcon, "mTitle");
                if (mTitle != null) mTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, MainModule.mPrefs.getInt("launcher_titlefontsize", 5));
            }
        });

        ModuleHelper.hookAllMethods("com.miui.home.launcher.ShortcutIcon", lpparam.getClassLoader(), "createShortcutIcon", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Object buddyIcon = param.getResult();
                if (buddyIcon == null) return;
                TextView mTitle = (TextView)XposedHelpers.getObjectField(buddyIcon, "mTitle");
                if (mTitle != null) mTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, MainModule.mPrefs.getInt("launcher_titlefontsize", 5));
            }
        });

        ModuleHelper.hookAllMethods("com.miui.home.launcher.common.Utilities", lpparam.getClassLoader(), "adaptTitleStyleToWallpaper", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                TextView mTitle = (TextView)param.getArgs()[1];
                if (mTitle != null && mTitle.getId() == mTitle.getResources().getIdentifier("icon_title", "id", "com.miui.home"))
                    mTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, MainModule.mPrefs.getInt("launcher_titlefontsize", 5));
            }
        });
    }

    private static void TitleTopMarginLegacyDisabled(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.ItemIcon", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                ViewGroup mTitleContainer = (ViewGroup)XposedHelpers.getObjectField(param.getThisObject(), "mTitleContainer");
                if (mTitleContainer == null) return;
                int stored = MainModule.mPrefs.getInt("launcher_titletopmargin", 0);
                if (stored == 0) return;
                ViewGroup.LayoutParams lp = mTitleContainer.getLayoutParams();
                int opt = Math.round((stored - 11) * mTitleContainer.getResources().getDisplayMetrics().density);
                if (lp instanceof RelativeLayout.LayoutParams) {
                    ((RelativeLayout.LayoutParams)lp).topMargin = opt;
                    mTitleContainer.setLayoutParams(lp);
                } else {
                    mTitleContainer.setTranslationY(opt);
                    mTitleContainer.setClipChildren(false);
                    mTitleContainer.setClipToPadding(false);
                    ((ViewGroup)mTitleContainer.getParent()).setClipChildren(false);
                    ((ViewGroup)mTitleContainer.getParent()).setClipToPadding(false);
                }
            }
        });
    }

    public static void PrivacyFolderHook(PackageReadyParam lpparam) {
        if (MainModule.mPrefs.getBoolean("launcher_privacyapps_gest")) {
            ModuleHelper.findAndHookMethod("com.miui.home.launcher.Launcher", lpparam.getClassLoader(), "onCreate", Bundle.class, new MethodHook() {
                @Override
                protected void after(final MethodHookParam param) throws Throwable {
                    final Activity act = (Activity)param.getThisObject();
                    IntentFilter intentFilter = new IntentFilter();
                    intentFilter.addAction("android.telephony.action.SECRET_CODE");
                    intentFilter.addDataAuthority("233233", null);
                    intentFilter.addDataScheme("android_secret_code");

                    BroadcastReceiver receiver = new BroadcastReceiver() {
                        @Override
                        public void onReceive(Context context, Intent intent) {
                            try {
                                if (intent == null || intent.getAction() == null) return;
                                if ("android.telephony.action.SECRET_CODE".equals(intent.getAction())) {
                                    XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "fromSecretCode", true);
                                    XposedHelpers.callMethod(param.getThisObject(), "startSecurityHide");
                                }
                            } catch (Throwable t) {
                                XposedHelpers.log(t);
                            }
                        }
                    };
                    registerLauncherReceiver(act, KEY_PRIVACY_RECEIVER, receiver, intentFilter, Context.RECEIVER_EXPORTED);
                }
            });
            ModuleHelper.findAndHookMethod(BASE_LAUNCHER_CLASS, lpparam.getClassLoader(), "onDestroy", new MethodHook() {
                @Override
                protected void after(final MethodHookParam param) throws Throwable {
                    unregisterLauncherReceiver((Activity)param.getThisObject(), KEY_PRIVACY_RECEIVER);
                }
            });
        }
        ModuleHelper.findAndHookMethod(BASE_LAUNCHER_CLASS, lpparam.getClassLoader(), "startSecurityHide", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                final Object launcher = param.getThisObject();
                final boolean fromSecretCode =
                        XposedHelpers.getAdditionalInstanceField(launcher, "fromSecretCode") != null;
                if (fromSecretCode) {
                    XposedHelpers.removeAdditionalInstanceField(launcher, "fromSecretCode");
                }
                final boolean customActionHandled = !fromSecretCode
                        && GlobalActions.handleAction((Activity) launcher, "launcher_spread");
                final boolean disableGesture = MainModule.mPrefs.getBoolean("launcher_privacyapps_gest");
                if (LauncherConfig.blockPrivacyGesture(fromSecretCode, customActionHandled, disableGesture)) {
                    param.returnAndSkip(null);
                }
            }
        });
    }

    public static void HorizontalSpacingHook(PackageReadyParam param) {
        // On nuwa the phone grid derives side padding from screen width. The resource
        // values alone are not read. Wait for the native row count and Dock calculations.
        Class<?> rules = XposedHelpers.findClassIfExists(
                "com.miui.home.common.gridconfig.PhoneDeviceRules", param.getClassLoader());
        if (rules != null) {
            java.lang.reflect.Field display = XposedHelpers.findFieldIfExists(rules, "mScreenWidth");
            java.lang.reflect.Field width = XposedHelpers.findFieldIfExists(rules, "mCellWidth");
            java.lang.reflect.Field side = XposedHelpers.findFieldIfExists(rules, "mWorkspaceCellSide");
            if (display == null || width == null || side == null || display.getType() != int.class
                    || width.getType() != int.class || side.getType() != int.class) return;
            boolean installed = ModuleHelper.findAndHookMethodSilently(rules, "calGridSize",
                    Context.class, int.class, int.class, int.class, boolean.class, int.class, new MethodHook() {
                @Override
                protected void after(MethodHookParam call) {
                    if (!(call.getArgs()[0] instanceof Context context)
                            || !(call.getArgs()[1] instanceof Integer columns)) return;
                    Object target = call.getThisObject();
                    try {
                        WorkspaceSpacing.Grid grid = WorkspaceSpacing.grid(display.getInt(target), columns,
                                MainModule.mPrefs.getInt("launcher_horizmargin", 0),
                                context.getResources().getDisplayMetrics().density);
                        if (grid == null) return;
                        int original = width.getInt(target);
                        width.setInt(target, grid.cell());
                        try {
                            side.setInt(target, grid.side());
                        } catch (IllegalAccessException | IllegalArgumentException ex) {
                            width.setInt(target, original);
                        }
                    } catch (IllegalAccessException | IllegalArgumentException ignored) {
                        // Do not change grid dimensions when the ROM contract differs.
                    }
                }
            });
            if (installed) return;
        }
        HorizontalSpacingRes();
    }

    public static void HorizontalSpacingRes() {
        Integer opt = WorkspaceSpacing.dp(MainModule.mPrefs.getInt("launcher_horizmargin", 0));
        if (opt == null) return;
        MainModule.resHooks.setThemeValueReplacement("com.miui.home", "dimen", "workspace_cell_padding_side", opt);
        MainModule.resHooks.setThemeValueReplacement("com.miui.home", "dimen", "workspace_cell_padding_side_no_word", opt);
        MainModule.resHooks.setThemeValueReplacement("com.miui.home", "dimen", "workspace_cell_padding_side_rotatable", opt);
    }

    public static void IndicatorHeightRes() {
        int opt = MainModule.mPrefs.getInt("launcher_indicatorheight", 9);
        MainModule.resHooks.setThemeValueReplacement("com.miui.home", "dimen", "stable_indicator_height", opt);
    }

    public static void ShowHotseatTitlesHook(PackageReadyParam lpparam) {
        MainModule.resHooks.setThemeValueReplacement("com.miui.home", "bool", "config_hide_hotseats_app_title", false);
        ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.Launcher", lpparam.getClassLoader(), "createItemIcon", ViewGroup.class, "com.miui.home.launcher.ItemInfo", boolean.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                param.getArgs()[2] = false;
            }
        });
    }

    public static void DockMarginBottomHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.common.gridconfig.PhoneDeviceRules", lpparam.getClassLoader(), "calHotseatMarginBottom", int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                int opt = MainModule.mPrefs.getInt("launcher_dock_bottommargin", 0);
                if (opt <= 0) return;
                param.returnAndSkip(Math.round(Helpers.dp2px(opt)));
            }
        });
    }
    public static void DockHeightHook(PackageReadyParam lpparam) {
        MethodHook hook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Integer dockHeight = DockLayout.height(MainModule.mPrefs.getInt("launcher_dock_height", 60));
                if (dockHeight == null) return;
                param.returnAndSkip(Math.round(Helpers.dp2px(dockHeight)));
            }
        };
        boolean hooked = ModuleHelper.findAndHookMethodSilently(
                "com.miui.home.common.gridconfig.GridSizeCalRules", lpparam.getClassLoader(),
                "getHotseatHeight", hook);
        if (hooked) {
            ModuleHelper.findAndHookMethodSilently("com.miui.home.common.device.DeviceConfigs",
                    lpparam.getClassLoader(), "getHotSeatsCellHeight", hook);
        }
        if (!hooked) {
            ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.DeviceConfig", lpparam.getClassLoader(),
                    "calcHotSeatsHeight", Context.class, boolean.class, hook);
        }
    }
    public static void WorkspaceCellPaddingTopHook(PackageReadyParam lpparam) {
        MethodHook hook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Integer opt = WorkspaceSpacing.dp(MainModule.mPrefs.getInt("launcher_topmargin", 0));
                if (opt == null) return;
                param.returnAndSkip(Math.round(Helpers.dp2px(opt)));
            }
        };

        boolean newLauncher = ModuleHelper.findAndHookMethodSilently(
                "com.miui.home.common.device.DeviceConfigs", lpparam.getClassLoader(),
                "getWorkspaceCellPaddingTop", hook);
        if (!newLauncher) {
            ModuleHelper.findAndHookMethodSilently("com.miui.home.launcher.DeviceConfig", lpparam.getClassLoader(),
                    "getWorkspaceCellPaddingTop", Context.class, hook);
        }
    }

    public static void IndicatorMarginTopHook(PackageReadyParam lpparam) {
        int opt = MainModule.mPrefs.getInt("launcher_indicator_topmargin", 0) - 21;
        MainModule.resHooks.setThemeValueReplacement("com.miui.home", "dimen", "slide_bar_margin_top", opt);
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.util.DimenUtils1X", lpparam.getClassLoader(), "getDimensionPixelSize", Context.class, String.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String resKey = (String) param.getArgs()[1];
                if ("slide_bar_margin_top".equals(resKey)) {
                    param.returnAndSkip(Math.round(Helpers.dp2px(opt)));
                }
            }
        });
    }

    public static void HorizontalWidgetSpacingHook(PackageReadyParam lpparam) {
        MethodHook adjust = new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (!(param.getResult() instanceof Long nativeSpec)) return;
                param.setResult(WorkspaceSpacing.widget(nativeSpec,
                        MainModule.mPrefs.getInt("launcher_horizwidgetmargin", 0),
                        Resources.getSystem().getDisplayMetrics().density));
            }
        };
        // The 3-argument method delegates to the 4-argument method on OS3. Hook only one.
        ClassLoader loader = lpparam.getClassLoader();
        String config = "com.miui.home.common.device.DeviceConfigs";
        if (!ModuleHelper.findAndHookMethodSilently(config, loader, "getMiuiWidgetSizeSpec",
                "com.miui.home.common.gridconfig.GridConfig", int.class, int.class, boolean.class, adjust)) {
            ModuleHelper.findAndHookMethodSilently(config, loader, "getMiuiWidgetSizeSpec",
                    int.class, int.class, boolean.class, adjust);
        }
    }

    public static void FixAppInfoLaunchHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.miui.home.launcher.shortcuts.ShortcutMenuManager", lpparam.getClassLoader(), "startAppDetailsActivity", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                ComponentName component = (ComponentName)XposedHelpers.callMethod(param.getArgs()[0], "getComponentName");
                if (component == null) return;
                View view = (View)param.getArgs()[1];
                if (view == null) return;
                UserHandle userHandle = (UserHandle)XposedHelpers.callMethod(param.getArgs()[0], "getUserHandle");
                ModuleHelper.openAppInfo(view.getContext(), component.getPackageName(), userHandle != null ? userHandle.hashCode() : 0);
                param.returnAndSkip(null);
            }
        });
    }

    public static void NoWidgetOnlyHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.CellLayout", lpparam.getClassLoader(), "setScreenType", int.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                param.getArgs()[0] = 0;
            }
        });
    }

    public static void NoUnlockAnimationHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.miui.launcher.utils.MiuiSettingsUtils", lpparam.getClassLoader(), "isSystemAnimationOpen", HookerClassHelper.returnConstant(false));
    }

    public static void NoZoomAnimationHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.miui.home.recents.util.SpringAnimationUtils", lpparam.getClassLoader(), "startShortcutMenuLayerFadeOutAnim", HookerClassHelper.DO_NOTHING);
        ModuleHelper.hookAllMethods("com.miui.home.recents.util.SpringAnimationUtils", lpparam.getClassLoader(), "startShortcutMenuLayerFadeInAnim", HookerClassHelper.DO_NOTHING);
    }

    public static void ReverseLauncherPortraitHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Launcher", lpparam.getClassLoader(), "onCreate", Bundle.class, new MethodHook() {
            @Override
            @SuppressLint("SourceLockedOrientationActivity")
            protected void after(MethodHookParam param) throws Throwable {
                Activity act = (Activity)param.getThisObject();
                act.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
            }
        });
    }

    public static void HideFromRecentsHook(PackageReadyParam lpparam) {
        Class<?> ActiviyManagerWrapper = findClassIfExists("com.android.systemui.shared.recents.system.ActivityManagerWrapper", lpparam.getClassLoader());
        Class<?> TaskInfoCompat = findClassIfExists("com.android.systemui.shared.recents.model.GroupedRecentTaskInfoCompat", lpparam.getClassLoader());
        if (TaskInfoCompat == null) {
            XposedHelpers.log("HideFromRecentsHook", "hook failed");
            return;
        }
        ModuleHelper.findAndHookMethod(ActiviyManagerWrapper, "needRemoveTask", TaskInfoCompat, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (param.getArgs()[0] != null) {
                    Object mainTask = XposedHelpers.getObjectField(param.getArgs()[0], "mMainTaskInfo");
                    ComponentName componentName = (ComponentName) XposedHelpers.getObjectField(mainTask, "topActivity");
                    String pkgName = null;
                    if (componentName != null) {
                        pkgName = componentName.getPackageName();
                    }
                    else {
                        Intent baseIntent = (Intent) XposedHelpers.getObjectField(mainTask, "baseIntent");
                        if (baseIntent != null && baseIntent.getComponent() != null) {
                            pkgName = baseIntent.getComponent().getPackageName();
                        }
                    }
                    if (pkgName != null) {
                        Set<String> selectedApps = MainModule.mPrefs.getStringSet("system_hidefromrecents_apps");
                        if (selectedApps.contains(pkgName)) {
                            param.setResult(true);
                        }
                    }
                }
            }
        });
    }

    public static void MaxHotseatIconsCountHook(PackageReadyParam lpparam) {
        MethodHook capacity = new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (param.getResult() instanceof Integer max) {
                    param.setResult(DockLayout.limit(max,
                            MainModule.mPrefs.getBoolean("launcher_unlockhotseat")));
                }
            }
        };
        String deviceConfig = "com.miui.home.launcher.DeviceConfig";
        if (ModuleHelper.findAndHookMethodSilently(deviceConfig, lpparam.getClassLoader(), "calHotseatMaxCount", capacity)) {
            XposedHelpers.log("Nuwa launcher Dock capacity connected");
        } else {
            ModuleHelper.findAndHookMethodSilently(deviceConfig, lpparam.getClassLoader(), "getHotseatMaxCount", capacity);
        }
    }

    private static final ThreadLocal<Float> recentsBlurOverride = new ThreadLocal<>();

    private static Object withRecentsBlurScope(XposedInterface.Chain chain) throws Throwable {
        Float override = OverviewStyle.blur(MainModule.mPrefs.getInt("system_recents_blur", 100), true);
        if (override == null) return chain.proceed();
        Float previous = recentsBlurOverride.get();
        recentsBlurOverride.set(override);
        try {
            return chain.proceed();
        } finally {
            if (previous == null) recentsBlurOverride.remove();
            else recentsBlurOverride.set(previous);
        }
    }

    private static Object overrideRecentsFastBlur(XposedInterface.Chain chain) throws Throwable {
        Float override = recentsBlurOverride.get();
        if (override == null || chain.getArgs().isEmpty()
                || !(chain.getArgs().get(0) instanceof Float)) return chain.proceed();
        Object[] args = chain.getArgs().toArray();
        args[0] = override;
        return chain.proceed(args);
    }

    public static void RecentsBlurRatioHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        Class<?> utilsClass = findClassIfExists("com.miui.home.launcher.common.BlurUtils", loader);
        boolean installed = false;
        if (utilsClass != null) {
            Class<?> baseLauncher = findClassIfExists("com.miui.home.launcher.BaseLauncher", loader);
            Class<?> launcherState = findClassIfExists("com.miui.home.launcher.LauncherState", loader);
            if (baseLauncher != null && launcherState != null) {
                Method enterRecents = XposedHelpers.findMethodExactIfExists(utilsClass, "fastBlurWhenEnterRecents",
                        baseLauncher, launcherState, boolean.class);
                if (enterRecents != null) {
                    XposedHelpers.moduleInst.hook(enterRecents).intercept(Launcher::withRecentsBlurScope);
                    installed = true;
                }
                Method resetTaskView = XposedHelpers.findMethodExactIfExists(utilsClass, "fastBlurWhenGestureResetTaskView",
                        baseLauncher, boolean.class);
                if (resetTaskView != null) {
                    XposedHelpers.moduleInst.hook(resetTaskView).intercept(Launcher::withRecentsBlurScope);
                    installed = true;
                }
            }
            Method fastBlur = XposedHelpers.findMethodExactIfExists(utilsClass, "fastBlur",
                    float.class, Window.class, boolean.class);
            if (fastBlur != null) {
                XposedHelpers.moduleInst.hook(fastBlur).intercept(Launcher::overrideRecentsFastBlur);
                installed = true;
            }
            Method fastBlurTimed = XposedHelpers.findMethodExactIfExists(utilsClass, "fastBlur",
                    float.class, Window.class, boolean.class, long.class);
            if (fastBlurTimed != null) {
                XposedHelpers.moduleInst.hook(fastBlurTimed).intercept(Launcher::overrideRecentsFastBlur);
                installed = true;
            }
        }
        // HyperOS 2+/Android 15+ recents use the three-layer BlurView shipped by
        // RecentBlurViewElement instead of common.BlurUtils.fastBlur. Scale the radius at the
        // final BlurView.setBlurRadius call so the visible overview blur follows the setting.
        Class<?> blurViewClass = findClassIfExists("com.miui.home.launcher.BlurView", loader);
        if (blurViewClass != null) {
            Method setBlurRadius = XposedHelpers.findMethodExactIfExists(blurViewClass, "setBlurRadius", int.class);
            if (setBlurRadius != null) {
                XposedHelpers.moduleInst.hook(setBlurRadius).intercept(Launcher::scaleRecentsBlurRadius);
                installed = true;
                XposedHelpers.log("Nuwa recents blur radius connected");
            }
        }
        XposedHelpers.log(installed ? "Nuwa recents blur scope connected"
                : "Nuwa recents blur scope unavailable");
    }

    private static Object scaleRecentsBlurRadius(XposedInterface.Chain chain) throws Throwable {
        Object[] args = chain.getArgs().toArray();
        if (args.length != 1 || !(args[0] instanceof Integer radius)) return chain.proceed();
        int scaled = OverviewStyle.scaleRadius(radius, MainModule.mPrefs.getInt("system_recents_blur", 100));
        if (scaled == radius) return chain.proceed();
        args[0] = scaled;
        return chain.proceed(args);
    }

    public static void CloseFolderOrDrawerOnLaunchShortcutMenuHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.shortcuts.AppShortcutMenuItem", lpparam.getClassLoader(), "getOnClickListener", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (!(param.getResult() instanceof View.OnClickListener listener)) return;
                param.setResult(new View.OnClickListener() {
                    public void onClick(View view) {
                        listener.onClick(view);
                        Class<?> appCls = findClassIfExists("com.miui.home.launcher.Application", lpparam.getClassLoader());
                        if (appCls == null) return;
                        Object launcher = XposedHelpers.callStaticMethod(appCls, "getLauncher");
                        if (launcher == null) return;
                        if (Boolean.TRUE.equals(launcherNoArgs(launcher, "isFolderOpened"))) {
                            closeSourceFolder(launcher);
                        } else if (MainModule.mPrefs.getBoolean("launcher_closedrawer")) {
                            launcherNoArgs(launcher, "hideAppView");
                        }
                    }
                });
            }
        });
    }

    public static void CloseDrawerOnLaunchHook(PackageReadyParam lpparam) {
        MethodHook hook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                XposedHelpers.callMethod(XposedHelpers.getObjectField(param.getThisObject(), "mLauncher"), "hideAppView");
            }
        };
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.allapps.category.fragment.AppsListFragment", lpparam.getClassLoader(), "onClick", View.class, hook);
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.allapps.category.fragment.RecommendCategoryAppListFragment", lpparam.getClassLoader(), "onClick", View.class, hook);
    }

    public static void AssistGestureActionHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.shared.recents.system.AssistManager", lpparam.getClassLoader(), "isSupportGoogleAssist", int.class, HookerClassHelper.returnConstant(true));
        final Class<?> FsGestureHelper = findClassIfExists("com.miui.home.recents.FsGestureAssistHelper", lpparam.getClassLoader());
        ModuleHelper.findAndHookMethod(FsGestureHelper, "canTriggerAssistantAction", float.class, float.class, int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                int i = (int) param.getArgs()[2];
                if ((i & 1024) == 0) {
                    int mAssistantWidth = XposedHelpers.getIntField(param.getThisObject(), "mAssistantWidth");
                    float f = (float) param.getArgs()[0];
                    float f2 = (float) param.getArgs()[1];
                    if (f < mAssistantWidth || f > f2 - mAssistantWidth) {
                        param.returnAndSkip(true);
                        return;
                    }
                }
                param.returnAndSkip(false);
            }
        });

        final int[] inDirection = {0};

        ModuleHelper.hookAllMethods(FsGestureHelper, "handleTouchEvent", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                MotionEvent motionEvent = (MotionEvent) param.getArgs()[0];
                if (motionEvent.getAction() == 0) {
                    float mDownX = XposedHelpers.getFloatField(param.getThisObject(), "mDownX");
                    int mAssistantWidth = XposedHelpers.getIntField(param.getThisObject(), "mAssistantWidth");
                    inDirection[0] = mDownX < mAssistantWidth ? 0 : 1;
                }
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.home.recents.SystemUiProxyWrapper", lpparam.getClassLoader(), "startAssistant", Bundle.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Bundle bundle = (Bundle) param.getArgs()[0];
                bundle.putInt("inDirection", inDirection[0]);
            }
        });
    }

    public static void SwipeAndStopActionHook(PackageReadyParam lpparam) {
        Class<?> ReadyStateEnum = findClassIfExists("com.miui.home.recents.GestureBackArrowView$ReadyState", lpparam.getClassLoader());
        if (ReadyStateEnum == null) return;
        Object[] states = ReadyStateEnum.getEnumConstants();
        Object recentState = null;
        Object backState = null;
        for (Object o:states) {
            String enumStr = o.toString();
            if ("READY_STATE_RECENT".equals(enumStr)) {
                recentState = o;
            }
            else if ("READY_STATE_BACK".equals(enumStr)) {
                backState = o;
            }
        }
        Object finalBackState = backState;
        Object finalRecentState = recentState;
        ModuleHelper.findAndHookMethod("com.miui.home.recents.GestureBackArrowView", lpparam.getClassLoader(), "setReadyFinish", ReadyStateEnum, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Object mReadyState = XposedHelpers.getObjectField(param.getThisObject(), "mReadyState");
                Object readyState = param.getArgs()[0];
                if (readyState != mReadyState) {
                    boolean disableVibrate = MainModule.mPrefs.getBoolean("controls_fsg_swipeandstop_disablevibrate");
                    View view = (View) param.getThisObject();
                    XposedHelpers.setObjectField(view, "mRecentTaskIcon", null);
                    if (mReadyState == finalBackState && readyState == finalRecentState) {
                        float mScale = XposedHelpers.getFloatField(view, "mScale");
                        XposedHelpers.callMethod(view, "changeScale", mScale, 1.17f, 200, false);
                        if (!disableVibrate) {
                            Helpers.performStrongVibration(view.getContext(), true);
                        }
                    } else if (mReadyState == finalRecentState) {
                        float mScale = XposedHelpers.getFloatField(view, "mScale");
                        XposedHelpers.callMethod(view, "changeScale", mScale, 1.0f, 200, true);
                    }
                    XposedHelpers.setObjectField(view, "mReadyState", readyState);
                }
            }
        });
        Class<?> GestureStubViewClass = findClass("com.miui.home.recents.GestureStubView", lpparam.getClassLoader());
        ModuleHelper.findAndHookMethod(GestureStubViewClass, "disableQuickSwitch", boolean.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.getArgs()[0] = false;
            }
        });
        ModuleHelper.findAndHookMethod(GestureStubViewClass, "isDisableQuickSwitch", HookerClassHelper.returnConstant(false));
        final Object[] gestureStubViews = {null};
        ModuleHelper.findAndHookMethod("com.miui.home.recents.GestureStubView$3", lpparam.getClassLoader(), "onSwipeStop", boolean.class, float.class, boolean.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                boolean isFinished = (boolean) param.getArgs()[0];
                if (isFinished) {
                    Object outerThis = XposedHelpers.getSurroundingThis(param.getThisObject());
                    gestureStubViews[0] = outerThis;
                }
            }
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                boolean isFinished = (boolean) param.getArgs()[0];
                if (isFinished) {
                    gestureStubViews[0] = null;
                }
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.home.recents.GestureStubView", lpparam.getClassLoader(), "getNextTask", Context.class, boolean.class, int.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                boolean nextTaskInfo = (boolean) param.getArgs()[1];
                if (!nextTaskInfo || gestureStubViews[0] == null) return;
                Object outerThis = gestureStubViews[0];
                ModuleHelper.callMethodSilently(outerThis, "onBackCancelled");
                Context mContext = (Context) XposedHelpers.getObjectField(outerThis, "mContext");
                int mGestureStubPos = (int) param.getArgs()[2];
                Bundle bundle = new Bundle();
                bundle.putInt("inDirection", mGestureStubPos);
                GlobalActions.handleAction(mContext, "controls_fsg_swipeandstop", false, bundle);
            }
        });
    }

    public static void DisableUnlockWallpaperScale(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.miwallpaper.manager.WallpaperServiceController", lpparam.getClassLoader(), "noNeedDesktopWallpaperScaleAnim",
            HookerClassHelper.returnConstant(true)
        );
    }

    private static boolean isRecentWallpaperRequest(Object request) {
        if (request == null) return false;
        try {
            Object companion = XposedHelpers.getStaticObjectField(request.getClass(), "Companion");
            Object recent = XposedHelpers.callMethod(companion, "getRecentStateParams");
            Object recentZoom = XposedHelpers.callMethod(recent, "getZoomOut");
            Object requestZoom = XposedHelpers.callMethod(request, "getZoomOut");
            return recentZoom instanceof Float expected && requestZoom instanceof Float actual
                    && Math.abs(expected - actual) < 0.0001f;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean suppressWallpaperZoom(Object request) {
        boolean desktop = MainModule.mPrefs.getBoolean("launcher_disable_wallpaperscale");
        boolean recents = MainModule.mPrefs.getBoolean("system_recents_disable_wallpaperscale");
        if (!desktop && !recents) return false;
        return WallpaperZoom.suppress(desktop, recents, !desktop && isRecentWallpaperRequest(request));
    }

    private static Float wallpaperZoomOut(Object wallpaperParam) {
        if (wallpaperParam == null) return null;
        try {
            Object zoom = XposedHelpers.callMethod(wallpaperParam, "getZoomOut");
            return zoom instanceof Float value ? value : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static Object homeWallpaperRequest(Object request) {
        if (request == null) return null;
        try {
            Object companion = XposedHelpers.getStaticObjectField(request.getClass(), "Companion");
            return XposedHelpers.callMethod(companion, "getHomeStateParams");
        } catch (Throwable t) {
            return null;
        }
    }

    public static void DisableLauncherWallpaperScale(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        Class<?> wallpaperParam = findClassIfExists("com.miui.home.recents.anim.WallpaperParam", loader);
        if (wallpaperParam == null) {
            XposedHelpers.log("Launcher wallpaper zoom request entry unavailable");
            return;
        }
        MethodHook requestHook = new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                Object request = param.getArgsCount() > 0 ? param.getArgs()[0] : null;
                if (!suppressWallpaperZoom(request)) return;
                boolean desktop = MainModule.mPrefs.getBoolean("launcher_disable_wallpaperscale");
                boolean recents = MainModule.mPrefs.getBoolean("system_recents_disable_wallpaperscale");
                boolean inOverview = !desktop && isRecentWallpaperRequest(request);
                Object home = homeWallpaperRequest(request);
                Float requestedZoom = wallpaperZoomOut(request);
                Float homeZoom = wallpaperZoomOut(home);
                if (home == null || requestedZoom == null || homeZoom == null) {
                    param.returnAndSkip(null);
                    return;
                }
                float target = WallpaperZoom.targetZoom(desktop, recents, inOverview, requestedZoom, homeZoom);
                if (Math.abs(target - requestedZoom) < 0.0001f) return;
                // Redirect suppressed zoom-ins to the HOME baseline instead of dropping the
                // call, so an already enlarged wallpaper is restored and never stays stuck.
                param.getArgs()[0] = home;
            }
        };
        int hooked = 0;
        for (String className : new String[] {
                "com.miui.home.recents.anim.LocalWallpaperElement",
                "com.miui.home.recents.anim.SystemWallpaperElement"
        }) {
            Class<?> elementClass = findClassIfExists(className, loader);
            if (elementClass == null) continue;
            if (XposedHelpers.findMethodExactIfExists(elementClass, "animTo", wallpaperParam) != null
                    && ModuleHelper.findAndHookMethodSilently(elementClass, "animTo", wallpaperParam, requestHook)) {
                hooked++;
            }
            if (XposedHelpers.findMethodExactIfExists(elementClass, "setTo", wallpaperParam) != null
                    && ModuleHelper.findAndHookMethodSilently(elementClass, "setTo", wallpaperParam, requestHook)) {
                hooked++;
            }
        }
        Class<?> legacyZoom = findClassIfExists("com.miui.home.launcher.wallpaper.WallpaperZoomManagerKt", loader);
        if (legacyZoom != null && MainModule.mPrefs.getBoolean("launcher_disable_wallpaperscale")) {
            XposedHelpers.setStaticBooleanField(legacyZoom, "ZOOM_ENABLED", false);
        }
        XposedHelpers.log(hooked > 0 ? "Nuwa wallpaper zoom request hooks: " + hooked
                : "Launcher wallpaper zoom request entry unavailable");
    }

    public static void HideStatusBarInRecentsHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        boolean stateHook = ModuleHelper.findAndHookMethodSilently(
                "com.miui.home.launcher.common.StatusBarUtils", loader,
                "isHideStatusBarWhenEnterRecents", HookerClassHelper.returnConstant(true));
        boolean windowHook = ModuleHelper.findAndHookMethodSilently(
                "com.miui.home.launcher.DeviceConfig", loader,
                "keepStatusBarShowingForBetterPerformance", HookerClassHelper.returnConstant(false));
        XposedHelpers.log(stateHook && windowHook ? "Nuwa recents status bar visibility hooks connected"
                : "Nuwa recents status bar visibility hooks partial: state=" + stateHook + " window=" + windowHook);
    }

    public static void DisableLauncherLogHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.miui.home.launcher.AnalyticalDataCollectorJobService", lpparam.getClassLoader(), "onStartJob", HookerClassHelper.returnConstant(false));
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.AnalyticalDataCollector", lpparam.getClassLoader(), "canTrackLaunchAppEvent", new MethodHook() {
            private boolean reported;

            @Override
            protected void before(MethodHookParam param) {
                if (!reported) {
                    reported = true;
                    XposedHelpers.log("Launcher app-launch analytics event suppressed");
                }
                param.returnAndSkip(false);
            }
        });
        Class <?> OneTrackInterfaceUtils = findClassIfExists("com.miui.home.launcher.common.OneTrackInterfaceUtils", lpparam.getClassLoader());
        if (OneTrackInterfaceUtils != null
                && ModuleHelper.getStaticObjectFieldSilently(OneTrackInterfaceUtils, "IS_ENABLE") instanceof Boolean) {
            XposedHelpers.setStaticObjectField(OneTrackInterfaceUtils, "IS_ENABLE", false);
            if (Boolean.FALSE.equals(ModuleHelper.getStaticObjectFieldSilently(OneTrackInterfaceUtils, "IS_ENABLE"))) {
                XposedHelpers.log("Launcher OneTrack collection disabled");
            }
        }
    }

    public static void LauncherPinchHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Workspace", lpparam.getClassLoader(), "onPinching", float.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                float dampingScale = (float)XposedHelpers.callMethod(param.getThisObject(), "getDampingScale", param.getArgs()[0]);
                float screenScaleRatio = (float)XposedHelpers.callMethod(param.getThisObject(), "getScreenScaleRatio");
                if (dampingScale < screenScaleRatio)
                    if (MainModule.mPrefs.getInt("launcher_pinch_action", 1) > 1) param.returnAndSkip(false);
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Workspace", lpparam.getClassLoader(), "onPinchingEnd", float.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                float dampingScale = (float)XposedHelpers.callMethod(param.getThisObject(), "getDampingScale", param.getArgs()[0]);
                float screenScaleRatio = (float)XposedHelpers.callMethod(param.getThisObject(), "getScreenScaleRatio");
                if (dampingScale < screenScaleRatio)
                    if (GlobalActions.handleAction(((View)param.getThisObject()).getContext(), "launcher_pinch")) {
                        XposedHelpers.callMethod(param.getThisObject(), "finishCurrentGesture");

                        Class<?> pinchingStateEnum = XposedHelpers.findClass("com.miui.home.launcher.Workspace$PinchingState", lpparam.getClassLoader());
                        Object stateFollow = XposedHelpers.getStaticObjectField(pinchingStateEnum, "FOLLOW");
                        Object stateReadyToEdit = XposedHelpers.getStaticObjectField(pinchingStateEnum, "READY_TO_EDIT");

                        Object mState = XposedHelpers.getObjectField(param.getThisObject(), "mState");
                        XposedHelpers.setObjectField(param.getThisObject(), "mState", stateFollow);
                        if (mState == stateReadyToEdit)
                            XposedHelpers.callMethod(XposedHelpers.getObjectField(param.getThisObject(), "mLauncher"), "changeEditingEntryViewToHotseats");
                        XposedHelpers.callMethod(param.getThisObject(), "resetCellScreenScale", param.getArgs()[0]);

                        param.returnAndSkip(null);
                    }
            }
        });
    }
    public static void ResizableWidgetsHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("android.appwidget.AppWidgetHostView", lpparam.getClassLoader(), "getAppWidgetInfo", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                AppWidgetProviderInfo widgetInfo = (AppWidgetProviderInfo) param.getResult();
                if (widgetInfo == null) return;
                widgetInfo.resizeMode = AppWidgetProviderInfo.RESIZE_VERTICAL | AppWidgetProviderInfo.RESIZE_HORIZONTAL;
                widgetInfo.minHeight = 0;
                widgetInfo.minWidth = 0;
                widgetInfo.minResizeHeight = 0;
                widgetInfo.minResizeWidth = 0;
                param.setResult(widgetInfo);
            }
        });
    }
    public static void WallpaperColorModeHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.WallpaperUtils", lpparam.getClassLoader(), "setCurrentStatusBarAreaColorMode", int.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                int val = MainModule.mPrefs.getStringAsInt("launcher_wallpaper_colormode", 1);
                if (val > 1) {
                    param.getArgs()[0] = val == 2 ? 2 : 0;
                }
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.WallpaperUtils", lpparam.getClassLoader(), "setCurrentWallpaperColorMode", int.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                int val = MainModule.mPrefs.getStringAsInt("launcher_wallpaper_colormode", 1);
                if (val > 1) {
                    param.getArgs()[0] = val == 2 ? 2 : 0;
                }
            }
        });
    }
    public static void setupLauncher(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.home.launcher.Launcher", lpparam.getClassLoader(), "onCreate", Bundle.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                final Activity act = (Activity)param.getThisObject();
                IntentFilter intentFilter = new IntentFilter();
                intentFilter.addAction(GlobalActions.EVENT_PREFIX + "FETCHAPPCONFIG");

                final BroadcastReceiver receiver = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent) {
                        try {
                            if (intent == null || intent.getAction() == null) return;
                            if (!(GlobalActions.EVENT_PREFIX + "FETCHAPPCONFIG").equals(intent.getAction())) return;
                            String datatype = intent.getStringExtra("DATATYPE");
                            int userId = intent.getIntExtra("userId", 0);
                            if (!LauncherConfig.accept(isTrustedConfigSender(context, this), datatype, userId)) return;
                            Intent pushIntent = new Intent(GlobalActions.EVENT_PREFIX + "PUSHAPPCONFIG");
                            pushIntent.setPackage(Helpers.modulePkg);
                            pushIntent.putExtra("DATATYPE", datatype);
                            if ("privacy".equals(datatype)) {
                                SecurityManager mSecurityManager = (SecurityManager) context.getSystemService("security");
                                HashMap<Integer, List<String>> privacyAppsMap = new HashMap<>();
                                privacyAppsMap.put(0, mSecurityManager.getAllPrivacyApps(0));
                                privacyAppsMap.put(999, mSecurityManager.getAllPrivacyApps(999));
                                pushIntent.putExtra("privacyAppsMap", privacyAppsMap);
                                context.sendBroadcast(pushIntent, null, BroadcastOptions.makeBasic().setShareIdentityEnabled(true).toBundle());
                            }
                            else if ("privacy_change".equals(datatype)) {
                                String pkgName = intent.getStringExtra("app");
                                boolean privacy = intent.getBooleanExtra("privacy", false);
                                SecurityManager mSecurityManager = (SecurityManager) context.getSystemService("security");
                                mSecurityManager.setPrivacyApp(pkgName, userId, privacy);
                                context.getContentResolver().notifyChange(Uri.parse("content://com.miui.securitycenter.provider/update_privacyapps_icon"), null);
                            }
                        } catch (Throwable t) {
                            XposedHelpers.log(t);
                        }
                    }
                };
                registerLauncherReceiver(act, KEY_CONFIG_RECEIVER, receiver, intentFilter, Context.RECEIVER_EXPORTED);
            }
        });
        ModuleHelper.findAndHookMethod(BASE_LAUNCHER_CLASS, lpparam.getClassLoader(), "onDestroy", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                unregisterLauncherReceiver((Activity)param.getThisObject(), KEY_CONFIG_RECEIVER);
            }
        });
    }
}
