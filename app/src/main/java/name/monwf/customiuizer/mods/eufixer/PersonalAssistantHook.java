package name.monwf.customiuizer.mods.eufixer;

import android.app.Application;
import android.content.Context;

import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

public final class PersonalAssistantHook {

    private static final String TAG = "[EuFixer-Assistant] ";

    private PersonalAssistantHook() {
    }

    public static void install(final PackageReadyParam lpparam) {
        if (!"com.miui.personalassistant".equals(lpparam.getPackageName())) {
            return;
        }

        final ClassLoader classLoader = lpparam.getClassLoader();
        XposedHelpers.log(TAG + "Target package loaded: " + lpparam.getPackageName());

        // 1. Hook Application.onCreate to apply miui.os.Build patches early
        try {
            ModuleHelper.findAndHookMethod(
                Application.class,
                "onCreate",
                new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        if (isAssistantFixEnabled()) {
                            applyBuildPatches((Context) param.getThisObject(), classLoader);
                        }
                    }
                }
            );
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Hook Application.onCreate failed: " + t);
            if (isAssistantFixEnabled()) {
                applyBuildPatches(null, classLoader);
            }
        }

        // 2. Hook eu.xiaomi.personalassistant.InterceptManager
        // Disable Xiaomi.eu's URL rewriting so widget store requests target official Xiaomi servers
        try {
            Class<?> interceptManagerClass = XposedHelpers.findClassIfExists(
                "eu.xiaomi.personalassistant.InterceptManager",
                classLoader
            );
            if (interceptManagerClass != null) {
                ModuleHelper.findAndHookMethod(
                    interceptManagerClass,
                    "b",
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (isAssistantFixEnabled()) {
                                param.returnAndSkip(false);
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked InterceptManager.b() -> false (Disabled Xiaomi.eu URL interception)");

                ModuleHelper.findAndHookMethod(
                    interceptManagerClass,
                    "a",
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (isAssistantFixEnabled()) {
                                param.returnAndSkip(null);
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked InterceptManager.a() -> No-Op (Prevented endpoint hijacking)");
            } else {
                XposedHelpers.log(TAG + "InterceptManager not found (possibly not a Xiaomi.eu modified APK)");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook InterceptManager: " + t);
        }
    }

    private static boolean isAssistantFixEnabled() {
        return MainModule.mPrefs.getBoolean(EuFixerPrefs.KEY_ASSISTANT_FIX, false);
    }

    private static void applyBuildPatches(Context context, ClassLoader cl) {
        try {
            Class<?> miuiBuildClass = XposedHelpers.findClassIfExists("miui.os.Build", cl);
            if (miuiBuildClass != null) {
                XposedHelpers.setStaticBooleanField(miuiBuildClass, "IS_INTERNATIONAL_BUILD", false);
                XposedHelpers.setStaticBooleanField(miuiBuildClass, "IS_GLOBAL_BUILD", false);
                XposedHelpers.log(TAG + "Patched miui.os.Build: IS_INTERNATIONAL_BUILD=false, IS_GLOBAL_BUILD=false");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to patch miui.os.Build fields: " + t);
        }
    }
}
