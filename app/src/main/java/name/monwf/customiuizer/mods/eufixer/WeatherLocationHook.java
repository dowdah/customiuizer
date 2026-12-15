package name.monwf.customiuizer.mods.eufixer;

import android.annotation.SuppressLint;
import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.res.Configuration;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.LocaleList;
import android.os.Message;
import android.view.View;
import android.widget.LinearLayout;

import java.lang.reflect.Field;
import java.security.MessageDigest;
import java.util.Locale;

import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

public final class WeatherLocationHook {

    private static final String TAG = "[EuFixer-Weather] ";

    // Official Xiaomi release signature SHA-1 digest (used on all Stock China MIUI/HyperOS system apps)
    private static final String XIAOMI_OFFICIAL_SHA1 = "b3d1ce9c2c6403e9685324bcd57f677b13a53174";

    private static volatile Context sAppContext = null;
    private static volatile Boolean sIsStockChinaApp = null;
    private static volatile boolean sHasVerticalCarouselStub = false;

    private WeatherLocationHook() {
    }

    public static void install(final PackageReadyParam lpparam) {
        if (!"com.miui.weather2".equals(lpparam.getPackageName())) {
            return;
        }

        final ClassLoader classLoader = lpparam.getClassLoader();
        XposedHelpers.log(TAG + "Target package loaded: " + lpparam.getPackageName());

        // 1. Hook Application.onCreate to initialize context, detect APK type, and apply build patches
        try {
            ModuleHelper.findAndHookMethod(
                Application.class,
                "onCreate",
                new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        Application app = (Application) param.getThisObject();
                        sAppContext = app.getApplicationContext();
                        applyBuildPatches(app, classLoader);
                    }
                }
            );
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Hook Application.onCreate failed: " + t);
            applyBuildPatches(null, classLoader);
        }

        // 2. Hook X1.a.L() -> Always return "false" for isGlobal parameter in weather API requests
        try {
            Class<?> aClass = XposedHelpers.findClassIfExists("X1.a", classLoader);
            if (aClass != null) {
                ModuleHelper.findAndHookMethod(
                    aClass,
                    "L",
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (isWeatherFixEnabled()) {
                                param.returnAndSkip("false");
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked X1.a.L() -> 'false' (Pinned to domestic WeatherCN/Caiyun source)");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook X1.a.L(): " + t);
        }

        // 3. Hook Z1.Z.x(Context) -> Always return false for location_is_global
        try {
            Class<?> zClass = XposedHelpers.findClassIfExists("Z1.Z", classLoader);
            if (zClass != null) {
                ModuleHelper.findAndHookMethod(
                    zClass,
                    "x",
                    Context.class,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (isWeatherFixEnabled()) {
                                param.returnAndSkip(false);
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked Z1.Z.x() -> false (Pinned location_is_global to false)");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook Z1.Z.x(): " + t);
        }

        // 4. Hook WeatherScrollView.o0 for dynamic layout capability inspection
        try {
            Class<?> scrollViewClass = XposedHelpers.findClassIfExists("com.miui.weather2.view.WeatherScrollView", classLoader);
            Class<?> cityDataClass = XposedHelpers.findClassIfExists("com.miui.weather2.structures.CityData", classLoader);
            if (scrollViewClass != null && cityDataClass != null) {
                ModuleHelper.findAndHookMethod(
                    scrollViewClass,
                    "o0",
                    cityDataClass,
                    int.class,
                    int.class,
                    int.class,
                    int.class,
                    boolean.class,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (!isWeatherFixEnabled()) return;
                            View scrollView = (View) param.getThisObject();
                            int stubId = scrollView.getResources().getIdentifier("vertical_carousel_stub_id", "id", "com.miui.weather2");
                            if (stubId != 0) {
                                sHasVerticalCarouselStub = scrollView.findViewById(stubId) != null;
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked WeatherScrollView.o0 for dynamic layout capability inspection");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook WeatherScrollView.o0: " + t);
        }

        // 5. Hook Z1.U.c() method: Dual-mode intelligent dispatch
        try {
            Class<?> uClass = XposedHelpers.findClassIfExists("Z1.U", classLoader);
            if (uClass != null) {
                ModuleHelper.findAndHookMethod(uClass, "c", new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        if (!isWeatherFixEnabled()) {
                            return;
                        }

                        // 1. Stock China APK mode: always return false to use China native layout
                        if (isStockChinaWeatherApp(sAppContext)) {
                            param.returnAndSkip(false);
                            return;
                        }

                        // 2. If runtime view check confirmed absence of vertical_carousel_stub_id, return false
                        if (!sHasVerticalCarouselStub) {
                            param.returnAndSkip(false);
                            return;
                        }

                        // 3. For EU Weather APK layout:
                        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
                        for (StackTraceElement elem : stack) {
                            String className = elem.getClassName();
                            if (className.contains("DailyForecast")) {
                                param.returnAndSkip(false); // Domestic China mode for DailyForecast: hides '5天预报' title
                                return;
                            }
                            if (className.contains("WeatherScrollView")) {
                                param.returnAndSkip(true); // Maintain standard phone layout & dimensions for EU layout
                                return;
                            }
                        }
                        param.returnAndSkip(false); // Domestic China mode for data/services/jobs
                    }
                });
                XposedHelpers.log(TAG + "Hooked Z1.U.c() with dual-mode intelligent layout dispatch");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook Z1.U.c(): " + t);
        }

        // 6. Hook Z1.y.c(View) to prevent NullPointerException on missing warn_minute_rain_frame_layout (EU APK)
        try {
            Class<?> yClass = XposedHelpers.findClassIfExists("Z1.y", classLoader);
            if (yClass != null) {
                ModuleHelper.findAndHookMethod(
                    yClass,
                    "c",
                    View.class,
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            if (!isWeatherFixEnabled()) return;
                            if (param.getResult() == null) {
                                View view = (View) param.getArgs()[0];
                                if (view != null) {
                                    param.setResult(new LinearLayout(view.getContext()));
                                }
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked Z1.y.c to prevent NullPointerException");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook Z1.y.c: " + t);
        }

        // 7. Hook AMapLocationGetter (q1.a) handleMessage to respond INSTANTLY instead of 20s timeout
        try {
            Class<?> aMapGetterClass = XposedHelpers.findClassIfExists("q1.a", classLoader);
            if (aMapGetterClass != null) {
                ModuleHelper.findAndHookMethod(
                    aMapGetterClass,
                    "handleMessage",
                    Message.class,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (!isWeatherFixEnabled()) return;
                            Message msg = (Message) param.getArgs()[0];
                            if (msg != null && msg.what == -1) {
                                Object getter = param.getThisObject();
                                Context context = null;
                                try {
                                    for (Field f : getter.getClass().getDeclaredFields()) {
                                        f.setAccessible(true);
                                        if (Context.class.isAssignableFrom(f.getType())) {
                                            context = (Context) f.get(getter);
                                            break;
                                        }
                                    }
                                } catch (Throwable ignored) {
                                }

                                Object fixedLoc = createFixedAMapLocation(classLoader, context != null ? context : sAppContext);
                                if (fixedLoc != null) {
                                    XposedHelpers.log(TAG + "Instant AMapLocation dispatch (-2) to avoid 20s timeout");
                                    XposedHelpers.callMethod(getter, "i", fixedLoc, -2);
                                    param.returnAndSkip(null); // Cancel original startLocation
                                }
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked q1.a.handleMessage (Instant location injection registered)");

                // Fallback in q1.a.c just in case
                ModuleHelper.findAndHookMethod(
                    aMapGetterClass,
                    "c",
                    Context.class,
                    boolean.class,
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) throws Throwable {
                            if (!isWeatherFixEnabled()) return;
                            Object getter = param.getResult();
                            if (getter == null) {
                                return;
                            }

                            Field aMapLocField = null;
                            Field intStatusField = null;
                            for (Field f : getter.getClass().getDeclaredFields()) {
                                f.setAccessible(true);
                                String typeName = f.getType().getName();
                                if (typeName.contains("AMapLocation") && !typeName.contains("Client") && !typeName.contains("Option") && !typeName.contains("Listener")) {
                                    aMapLocField = f;
                                } else if (f.getType() == int.class && intStatusField == null) {
                                    intStatusField = f;
                                }
                            }

                            if (aMapLocField == null) {
                                return;
                            }

                            Object loc = aMapLocField.get(getter);
                            boolean needFix = false;
                            if (loc == null) {
                                needFix = true;
                            } else {
                                int errCode = (int) XposedHelpers.callMethod(loc, "getErrorCode");
                                if (errCode != 0) {
                                    needFix = true;
                                }
                            }

                            if (needFix) {
                                Context context = (Context) param.getArgs()[0];
                                Object fixedLoc = createFixedAMapLocation(classLoader, context != null ? context : sAppContext);
                                aMapLocField.set(getter, fixedLoc);
                                if (intStatusField != null) {
                                    intStatusField.setInt(getter, -2);
                                }
                                XposedHelpers.log(TAG + "Fallback AMapLocation injected into q1.a.c");
                            }
                        }
                    }
                );
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook q1.a: " + t);
        }

        // 8. Hook DailyForecast to guarantee cl_daily_forecast_title ('5天预报') is GONE to eliminate layout overlap
        try {
            Class<?> dailyClass = XposedHelpers.findClassIfExists("com.miui.weather2.view.onOnePage.DailyForecast", classLoader);
            Class<?> weatherDataClass = XposedHelpers.findClassIfExists("com.miui.weather2.structures.WeatherData", classLoader);
            if (dailyClass != null && weatherDataClass != null) {
                ModuleHelper.findAndHookMethod(
                    dailyClass,
                    "setData",
                    weatherDataClass,
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            if (!isWeatherFixEnabled()) return;
                            View dailyView = (View) param.getThisObject();
                            int titleId = dailyView.getResources().getIdentifier("cl_daily_forecast_title", "id", "com.miui.weather2");
                            if (titleId != 0) {
                                View titleView = dailyView.findViewById(titleId);
                                if (titleView != null) {
                                    titleView.setVisibility(View.GONE);
                                }
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked DailyForecast.setData to eliminate layout overlap");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook DailyForecast.setData: " + t);
        }

        // 9. Hook Z1.R0.o0/z0/m0 so zh-Hans-SG (and other Simplified Chinese locales) pass strict Locale.SIMPLIFIED_CHINESE checks
        try {
            Class<?> r0Class = XposedHelpers.findClassIfExists("Z1.R0", classLoader);
            if (r0Class != null) {
                ModuleHelper.findAndHookMethod(
                    r0Class,
                    "o0",
                    Context.class,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (!isWeatherFixEnabled()) return;
                            if (isSimplifiedChineseLocale(resolveLocale((Context) param.getArgs()[0]))) {
                                param.returnAndSkip(true);
                            }
                        }
                    }
                );
                ModuleHelper.findAndHookMethod(
                    r0Class,
                    "z0",
                    Context.class,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (!isWeatherFixEnabled()) return;
                            if (isSimplifiedChineseLocale(resolveLocale((Context) param.getArgs()[0]))) {
                                param.returnAndSkip(true);
                            }
                        }
                    }
                );
                ModuleHelper.findAndHookMethod(
                    r0Class,
                    "m0",
                    Context.class,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (!isWeatherFixEnabled()) return;
                            if (isChineseLocale(resolveLocale((Context) param.getArgs()[0]))) {
                                param.returnAndSkip(true);
                            }
                        }
                    }
                );
                XposedHelpers.log(TAG + "Hooked Z1.R0.o0/z0/m0 for Simplified Chinese locale compatibility");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook Z1.R0.o0/z0/m0: " + t);
        }
    }

    static boolean isSimplifiedChineseLocale(Locale locale) {
        if (locale == null || !"zh".equalsIgnoreCase(locale.getLanguage())) {
            return false;
        }
        String script = locale.getScript();
        if ("Hans".equalsIgnoreCase(script)) {
            return true;
        }
        if ("Hant".equalsIgnoreCase(script)) {
            return false;
        }
        String country = locale.getCountry();
        return "CN".equalsIgnoreCase(country)
            || "SG".equalsIgnoreCase(country)
            || "MY".equalsIgnoreCase(country)
            || country.isEmpty();
    }

    static boolean isChineseLocale(Locale locale) {
        return locale != null && "zh".equalsIgnoreCase(locale.getLanguage());
    }

    @SuppressWarnings("deprecation")
    private static Locale resolveLocale(Context context) {
        if (context == null || context.getResources() == null) {
            return null;
        }
        Configuration config = context.getResources().getConfiguration();
        if (config == null) {
            return null;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            LocaleList locales = config.getLocales();
            if (locales != null && !locales.isEmpty()) {
                return locales.get(0);
            }
        }
        return config.locale;
    }

    private static boolean isWeatherFixEnabled() {
        return MainModule.mPrefs.getBoolean(EuFixerPrefs.KEY_WEATHER_FIX, false);
    }

    private static boolean isStockChinaWeatherApp(Context context) {
        if (sIsStockChinaApp != null) {
            return sIsStockChinaApp;
        }
        if (context == null) {
            context = sAppContext;
        }
        if (context == null) {
            return false;
        }
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo pi;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pi = pm.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi.signingInfo != null) {
                    Signature[] sigs = pi.signingInfo.getApkContentsSigners();
                    for (Signature sig : sigs) {
                        String sha1 = getSignatureSha1(sig.toByteArray());
                        if (XIAOMI_OFFICIAL_SHA1.equalsIgnoreCase(sha1)) {
                            sIsStockChinaApp = true;
                            XposedHelpers.log(TAG + "Detected Xiaomi Official Stock China Weather APK (via SHA-1: " + sha1 + ")");
                            return true;
                        }
                    }
                }
            } else {
                pi = pm.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNATURES);
                for (Signature sig : pi.signatures) {
                    String sha1 = getSignatureSha1(sig.toByteArray());
                    if (XIAOMI_OFFICIAL_SHA1.equalsIgnoreCase(sha1)) {
                        sIsStockChinaApp = true;
                        XposedHelpers.log(TAG + "Detected Xiaomi Official Stock China Weather APK (via SHA-1: " + sha1 + ")");
                        return true;
                    }
                }
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to check package signatures: " + t);
        }
        sIsStockChinaApp = false;
        return false;
    }

    private static String getSignatureSha1(byte[] signatureBytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(signatureBytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    @SuppressLint("MissingPermission")
    private static Object createFixedAMapLocation(ClassLoader classLoader, Context context) {
        try {
            Class<?> aMapLocClass = XposedHelpers.findClass("com.amap.api.location.AMapLocation", classLoader);
            Object fixedLoc = XposedHelpers.newInstance(aMapLocClass, "gps");
            XposedHelpers.callMethod(fixedLoc, "setErrorCode", 0);
            XposedHelpers.callMethod(fixedLoc, "setLocationType", 1);

            double lat = 31.731;
            double lon = 119.94;
            String province = "江苏省";
            String city = "常州市";
            String district = "武进区";

            if (context != null) {
                try {
                    LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
                    if (lm != null) {
                        Location gpsLoc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                        if (gpsLoc == null) {
                            gpsLoc = lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER);
                        }
                        if (gpsLoc != null && gpsLoc.getAccuracy() < 500) {
                            lat = gpsLoc.getLatitude();
                            lon = gpsLoc.getLongitude();
                            XposedHelpers.log(TAG + "Using GPS hardware coordinates: " + lat + ", " + lon);
                        }
                    }
                } catch (Throwable ignored) {
                }
            }

            XposedHelpers.callMethod(fixedLoc, "setLatitude", lat);
            XposedHelpers.callMethod(fixedLoc, "setLongitude", lon);
            XposedHelpers.callMethod(fixedLoc, "setCountry", "中国");
            XposedHelpers.callMethod(fixedLoc, "setProvince", province);
            XposedHelpers.callMethod(fixedLoc, "setCity", city);
            XposedHelpers.callMethod(fixedLoc, "setDistrict", district);
            return fixedLoc;
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to create fixed AMapLocation: " + t);
            return null;
        }
    }

    private static void applyBuildPatches(Context context, ClassLoader classLoader) {
        if (context != null) {
            sAppContext = context.getApplicationContext();
        }
        if (!isWeatherFixEnabled()) {
            XposedHelpers.log(TAG + "Weather fix is disabled by user in settings");
            return;
        }

        // Trigger detection
        boolean isStockChina = isStockChinaWeatherApp(sAppContext);

        // Patch miui.os.Build.IS_INTERNATIONAL_BUILD static field
        try {
            Class<?> buildClass = XposedHelpers.findClassIfExists("miui.os.Build", classLoader);
            if (buildClass != null) {
                XposedHelpers.setStaticBooleanField(buildClass, "IS_INTERNATIONAL_BUILD", false);
                XposedHelpers.log(TAG + "Patched miui.os.Build.IS_INTERNATIONAL_BUILD = false (StockChinaApp=" + isStockChina + ")");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to patch miui.os.Build: " + t);
        }
    }
}
