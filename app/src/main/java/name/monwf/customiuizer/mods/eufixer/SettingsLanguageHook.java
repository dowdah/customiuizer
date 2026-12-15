package name.monwf.customiuizer.mods.eufixer;

import android.content.Context;
import android.os.Bundle;
import android.widget.ArrayAdapter;

import java.util.List;
import java.util.Locale;

import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

public final class SettingsLanguageHook {

    private static final String TAG = "[EuFixer-Settings] ";

    private SettingsLanguageHook() {
    }

    public static void install(final PackageReadyParam lpparam) {
        if (!"com.android.settings".equals(lpparam.getPackageName())) {
            return;
        }

        final ClassLoader classLoader = lpparam.getClassLoader();
        XposedHelpers.log(TAG + "Target package loaded: com.android.settings");

        // 1. Hook LocalePicker.getAllAssetLocales to inject Singapore Simplified Chinese
        try {
            Class<?> localePickerClass = XposedHelpers.findClassIfExists(
                "com.android.internal.app.LocalePicker",
                classLoader
            );
            if (localePickerClass != null) {
                ModuleHelper.findAndHookMethod(
                    localePickerClass,
                    "getAllAssetLocales",
                    Context.class,
                    boolean.class,
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            if (!isSingaporeFixEnabled()) {
                                return;
                            }
                            injectIntoLocaleList(param, classLoader);
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked LocalePicker.getAllAssetLocales");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook LocalePicker.getAllAssetLocales: " + t);
        }

        // 2. Safeguard: Hook MiuiLocalePicker.constructLanguageList and restoreSelectedLanguage
        try {
            Class<?> miuiLocalePickerClass = XposedHelpers.findClassIfExists(
                "com.android.settings.MiuiLocalePicker",
                classLoader
            );
            if (miuiLocalePickerClass != null) {
                ModuleHelper.findAndHookMethod(
                    miuiLocalePickerClass,
                    "constructLanguageList",
                    ArrayAdapter.class,
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            if (!isSingaporeFixEnabled()) {
                                return;
                            }
                            injectIntoLocaleList(param, classLoader);
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked MiuiLocalePicker.constructLanguageList");

                // Ensure radio button matching in MiuiLocalePicker for zh-Hans-SG / zh-SG
                ModuleHelper.findAndHookMethod(
                    miuiLocalePickerClass,
                    "restoreSelectedLanguage",
                    Bundle.class,
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            if (!isSingaporeFixEnabled()) {
                                return;
                            }
                            String selected = (String) XposedHelpers.getObjectField(param.getThisObject(), "mSelectedLanguage");
                            if (selected != null && (selected.equals("zh_SG") || selected.equals("zh-SG") || selected.contains("zh_SG"))) {
                                XposedHelpers.setObjectField(param.getThisObject(), "mSelectedLanguage", "zh_SG_#Hans");
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked MiuiLocalePicker.restoreSelectedLanguage for zh_SG");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook MiuiLocalePicker: " + t);
        }

        // 3. Ensure language summary name displays '中文 (简体，新加坡)'
        try {
            Class<?> miuiUtilsClass = XposedHelpers.findClassIfExists(
                "com.android.settings.MiuiUtils",
                classLoader
            );
            if (miuiUtilsClass != null) {
                ModuleHelper.findAndHookMethod(
                    miuiUtilsClass,
                    "overlayLocaleLanguageLabel",
                    Context.class,
                    String.class,
                    String.class,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (!isSingaporeFixEnabled()) {
                                return;
                            }
                            String code = (String) param.getArgs()[1];
                            if (code != null && (code.contains("SG") || code.contains("sg"))) {
                                param.returnAndSkip("中文 (简体，新加坡)");
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked MiuiUtils.overlayLocaleLanguageLabel");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook MiuiUtils.overlayLocaleLanguageLabel: " + t);
        }
    }

    @SuppressWarnings("unchecked")
    private static void injectIntoLocaleList(MethodHookParam param, ClassLoader classLoader) {
        Object result = param.getResult();
        if (!(result instanceof List<?>)) return;
        List<Object> list = (List<Object>) result;

        int zhCnIndex = -1;
        for (int i = 0; i < list.size(); i++) {
            Object item = list.get(i);
            try {
                Locale loc = (Locale) XposedHelpers.callMethod(item, "getLocale");
                if (loc != null) {
                    String tag = loc.toLanguageTag();
                    if ("zh-Hans-SG".equalsIgnoreCase(tag) || "zh-SG".equalsIgnoreCase(tag)) {
                        return; // Already present
                    }
                    if ("zh-Hans-CN".equalsIgnoreCase(tag) || "zh-CN".equalsIgnoreCase(tag) || "zh_CN".equals(loc.toString())) {
                        zhCnIndex = i;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        try {
            Locale sgLocale = Locale.forLanguageTag("zh-Hans-SG");
            Class<?> localeInfoClass = XposedHelpers.findClass("com.android.internal.app.LocalePicker$LocaleInfo", classLoader);
            Object sgLocaleInfo = XposedHelpers.newInstance(localeInfoClass, "中文 (简体，新加坡)", sgLocale);

            if (zhCnIndex != -1 && zhCnIndex + 1 <= list.size()) {
                list.add(zhCnIndex + 1, sgLocaleInfo);
            } else {
                list.add(0, sgLocaleInfo);
            }
            XposedHelpers.log(TAG + "Successfully injected '中文 (简体，新加坡)' into locale list");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to instantiate and inject LocaleInfo: " + t);
        }
    }

    private static boolean isSingaporeFixEnabled() {
        return MainModule.mPrefs.getBoolean(EuFixerPrefs.KEY_SINGAPORE_LOCALE_FIX, false);
    }
}
