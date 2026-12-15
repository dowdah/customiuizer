package name.monwf.customiuizer.mods.eufixer;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;

import java.lang.reflect.Method;
import java.util.ArrayDeque;

import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

public final class PowerShortcutHook {
    private static final String TAG = "[EuFixer-SmartCards] ";
    private static final String POWER_SETTING = "double_click_power_key";
    private static final String POWER_ACTION = "double_click_power";
    private static final String MI_PAY = "mi_pay";
    private static final String SMART_CARD = "com.miui.tsmclient";
    private static final String NFC = "com.android.nfc";
    private static final String SINGLE_KEY_OBSERVER = "com.android.server.policy.MiuiSingleKeyObserver";
    private static final ThreadLocal<ArrayDeque<Boolean>> ALLOW_SHORTCUT_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);

    private PowerShortcutHook() {
    }

    public static void install(SystemServerStartingParam target) {
        if (Process.myUid() != Process.SYSTEM_UID
                || !"nuwa".equals(Build.DEVICE)
                || !"OS3.0.312.0.WMBCNXM".equals(Build.VERSION.INCREMENTAL)) {
            return;
        }

        ClassLoader loader = target.getClassLoader();
        try {
            Class<?> properties = XposedHelpers.findClass("android.os.SystemProperties", null);
            if (!"nuwa_xiaomieu_global".equals(
                    XposedHelpers.callStaticMethod(properties, "get", "ro.product.mod_device"))) {
                return;
            }

            Class<?> actions = XposedHelpers.findClass(
                    "com.miui.server.input.util.ShortCutActionsUtils", loader);
            Class<?> features = XposedHelpers.findClass(
                    "miui.hardware.input.shortcut.MiInputShortcutFeature", loader);
            Method trigger = XposedHelpers.findMethodExact(actions, "triggerFunction",
                    String.class, String.class, Bundle.class, boolean.class, String.class);

            // Keep the region check callable even if the ROM optimized the shortcut dispatcher.
            XposedHelpers.deoptimize(trigger);

            ModuleHelper.findAndHookMethod(features, "isInternationalRegionWithCardSupport",
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            ArrayDeque<Boolean> stack = ALLOW_SHORTCUT_STACK.get();
                            if (!stack.isEmpty() && Boolean.TRUE.equals(stack.peek())
                                    && isPowerShortcutEnabled()
                                    && Boolean.FALSE.equals(param.getResult())) {
                                param.setResult(true);
                                XposedHelpers.log(TAG + "Allowed the configured power double-click");
                            }
                        }
                    });

            ModuleHelper.hookMethod(trigger, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    boolean allow = false;
                    Object[] args = param.getArgs();
                    if (isPowerShortcutEnabled()
                            && args != null && args.length >= 2
                            && MI_PAY.equals(args[0])
                            && (POWER_SETTING.equals(args[1]) || POWER_ACTION.equals(args[1]))) {
                        try {
                            if (isConfiguredAndReady((Context) XposedHelpers.getObjectField(
                                    param.getThisObject(), "mContext"))) {
                                allow = true;
                            }
                        } catch (Throwable error) {
                            XposedHelpers.log(TAG + "Skipped power shortcut: " + error);
                        }
                    }
                    ALLOW_SHORTCUT_STACK.get().push(allow);
                }

                @Override
                protected void after(MethodHookParam param) {
                    ArrayDeque<Boolean> stack = ALLOW_SHORTCUT_STACK.get();
                    if (!stack.isEmpty()) {
                        stack.pop();
                    }
                    if (stack.isEmpty()) {
                        ALLOW_SHORTCUT_STACK.remove();
                    }
                }
            });
            XposedHelpers.log(TAG + "Power shortcut hook installed in system_server");
            preserveSelectedShortcut(loader);
        } catch (Throwable error) {
            XposedHelpers.log(TAG + "Could not install power shortcut hook: " + error);
        }
    }

    private static void preserveSelectedShortcut(ClassLoader loader) {
        Class<?> singleKeyObserver = XposedHelpers.findClass(SINGLE_KEY_OBSERVER, loader);
        XposedHelpers.deoptimize(XposedHelpers.findMethodExact(
                singleKeyObserver, "setDefaultFunction", boolean.class));

        Class<?> observer = XposedHelpers.findClass("com.android.server.policy.MiuiShortcutObserver", loader);
        ModuleHelper.findAndHookMethod(observer, "isFeasibleFunction",
                String.class, String.class, Context.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        Object[] args = param.getArgs();
                        if (!isPowerShortcutEnabled()
                                || !Boolean.FALSE.equals(param.getResult())
                                || !singleKeyObserver.isInstance(param.getThisObject())
                                || args == null || args.length < 3
                                || !POWER_SETTING.equals(args[0]) || !MI_PAY.equals(args[1])) {
                            return;
                        }
                        try {
                            if (isConfiguredAndReady((Context) args[2])) {
                                param.setResult(true);
                                XposedHelpers.log(TAG + "Preserved the selected power double-click setting");
                            }
                        } catch (Throwable error) {
                            XposedHelpers.log(TAG + "Skipped retaining power shortcut: " + error);
                        }
                    }
                });
        XposedHelpers.log(TAG + "Power shortcut settings hook installed");
    }

    private static boolean isPowerShortcutEnabled() {
        return MainModule.mPrefs.getBoolean(EuFixerPrefs.KEY_POWER_SHORTCUT, false);
    }

    private static boolean isConfiguredAndReady(Context context) throws PackageManager.NameNotFoundException {
        if (context == null || !Integer.valueOf(0).equals(
                XposedHelpers.callStaticMethod(ActivityManager.class, "getCurrentUser"))
                || !MI_PAY.equals(Settings.System.getString(context.getContentResolver(), POWER_SETTING))) {
            return false;
        }

        PackageManager packages = context.getPackageManager();
        ApplicationInfo card = packages.getApplicationInfo(SMART_CARD, 0);
        return card.enabled
                && (card.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                && card.uid == packages.getPackageUid(NFC, 0);
    }
}
