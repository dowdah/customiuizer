package name.monwf.customiuizer.mods.eufixer;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

/**
 * Redirects Xiaomi.eu Global XMSF (6.2.67-G / 60002067) from the Global Singapore MiPush cluster
 * to Mainland China MiPush endpoints without altering system-wide region properties or GMS/FCM.
 */
public final class XmsfChinaPushHook {

    private static final String TAG = "[EuFixer-XMSF] ";
    public static final String TARGET_PACKAGE = "com.xiaomi.xmsf";
    public static final long SUPPORTED_XMSF_VERSION_CODE = 60002067L;

    public static final String CHINA_REGION = "China";
    public static final String CHINA_COUNTRY_CODE = "CN";
    public static final String CHINA_CHAT_HOST = "app.chat.xiaomi.net";
    public static final String CHINA_RESOLVER_HOST = "resolver.msg.xiaomi.net";
    public static final String CHINA_REGISTER_ORIGIN = "https://register.xmpush.xiaomi.com";

    private static final Set<String> GLOBAL_CHAT_HOSTS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "app.chat.global.xiaomi.net",
            "sg.app.chat.global.xiaomi.net",
            "fr.app.chat.global.xiaomi.net",
            "ru.app.chat.global.xiaomi.net",
            "idmb.app.chat.global.xiaomi.net"
    )));

    private static final Set<String> GLOBAL_RESOLVER_HOSTS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "resolver.msg.global.xiaomi.net",
            "fr.resolver.msg.global.xiaomi.net",
            "ru.resolver.msg.global.xiaomi.net",
            "mb.resolver.msg.global.xiaomi.net"
    )));

    private static final Set<String> GLOBAL_REGISTER_ORIGINS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "https://register.xmpush.global.xiaomi.com",
            "https://fr.register.xmpush.global.xiaomi.com",
            "https://ru.register.xmpush.global.xiaomi.com",
            "https://idmb.register.xmpush.global.xiaomi.com"
    )));

    private static final Set<String> GLOBAL_RESOLVER_SEED_FALLBACKS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "47.241.174.254:443",
            "47.241.56.51:443",
            "fr-resolver-msg-global-xiaomi-n-916220403.eu-central-1.elb.amazonaws.com",
            "107.155.52.31:443",
            "resolver-msg-xiaomi-net-665721575.ap-south-1.elb.amazonaws.com"
    )));

    private static final AtomicBoolean HOOKS_INSTALLED = new AtomicBoolean(false);

    private XmsfChinaPushHook() {
    }

    public static void install(final PackageReadyParam lpparam, final String processName) {
        if (!TARGET_PACKAGE.equals(lpparam.getPackageName()) || !TARGET_PACKAGE.equals(processName)) {
            return;
        }

        final ClassLoader classLoader = lpparam.getClassLoader();
        XposedHelpers.log(TAG + "Target package loaded: " + lpparam.getPackageName());

        try {
            ModuleHelper.findAndHookMethod(
                    Application.class,
                    "onCreate",
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            Application app = (Application) param.getThisObject();
                            installHooksIfSupported(app, classLoader);
                        }
                    }
            );
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook Application.onCreate: " + t);
        }
    }

    private static void installHooksIfSupported(Context context, ClassLoader cl) {
        if (!HOOKS_INSTALLED.compareAndSet(false, true)) {
            return;
        }
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(TARGET_PACKAGE, 0);
            long versionCode = info.getLongVersionCode();
            if (!isSupportedXmsfVersion(versionCode)) {
                XposedHelpers.log(TAG + "Skipped hooks: unsupported XMSF version "
                        + info.versionName + " (" + versionCode + ")");
                return;
            }
            XposedHelpers.log(TAG + "Verified XMSF " + info.versionName + " (" + versionCode + "), installing China MiPush hooks");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to inspect XMSF version, aborting hooks: " + t);
            return;
        }

        hookPushService(cl);
        hookRegionStorage(cl);
        hookRegionHelpers(cl);
        hookHostManagerAndResolver(cl);
        hookChatHostHolder(cl);
        hookRegisterAndPsc(cl);
        clearSystemInterceptList(cl);
        hookGaidSuppression(cl);
    }

    private static void hookPushService(final ClassLoader cl) {
        try {
            Class<?> serviceClass = XposedHelpers.findClassIfExists("com.xiaomi.push.service.XMPushService", cl);
            if (serviceClass == null) {
                XposedHelpers.log(TAG + "XMPushService class not found");
                return;
            }

            deoptimizeMethod(serviceClass, "onCreate");
            deoptimizeMethod(serviceClass, "x");
            deoptimizeMethod(serviceClass, "B");

            ModuleHelper.findAndHookMethod(serviceClass, "o", new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (isChinaFixEnabled()) {
                        param.returnAndSkip(true);
                    }
                }
            });

            ModuleHelper.findAndHookMethod(serviceClass, "x", new MethodHook() {
                @Override
                protected void after(MethodHookParam param) {
                    if (!isChinaFixEnabled()) {
                        return;
                    }
                    try {
                        Class<?> b1Class = XposedHelpers.findClassIfExists("x4.b1", cl);
                        if (b1Class != null) {
                            XposedHelpers.callStaticMethod(b1Class, "b", CHINA_CHAT_HOST);
                        }
                        Class<?> hostManagerClass = XposedHelpers.findClassIfExists("x3.e", cl);
                        if (hostManagerClass != null) {
                            XposedHelpers.callStaticMethod(hostManagerClass, "a", CHINA_CHAT_HOST, CHINA_CHAT_HOST);
                        }
                    } catch (Throwable t) {
                        XposedHelpers.log(TAG + "Failed post-setup in XMPushService.x(): " + t);
                    }
                }
            });

            XposedHelpers.log(TAG + "Hooked XMPushService.o() and XMPushService.x()");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook XMPushService: " + t);
        }
    }

    private static void hookRegionStorage(ClassLoader cl) {
        try {
            Class<?> regionStoreClass = XposedHelpers.findClassIfExists("x4.a", cl);
            if (regionStoreClass == null) {
                XposedHelpers.log(TAG + "x4.a class not found");
                return;
            }

            ModuleHelper.findAndHookMethod(regionStoreClass, "c", new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (isChinaFixEnabled()) {
                        param.returnAndSkip(CHINA_REGION);
                    }
                }
            });

            ModuleHelper.findAndHookMethod(regionStoreClass, "a", new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (isChinaFixEnabled()) {
                        param.returnAndSkip(CHINA_COUNTRY_CODE);
                    }
                }
            });

            ModuleHelper.findAndHookMethod(regionStoreClass, "e", String.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (isChinaFixEnabled()) {
                        param.getArgs()[0] = CHINA_COUNTRY_CODE;
                    }
                }
            });

            ModuleHelper.findAndHookMethod(
                    regionStoreClass,
                    "f",
                    Context.class,
                    String.class,
                    String.class,
                    String.class,
                    Object.class,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (!isChinaFixEnabled()) {
                                return;
                            }
                            Object[] args = param.getArgs();
                            String fileName = (String) args[2];
                            String value = (String) args[1];
                            args[1] = sanitizePersistedValue(fileName, value);
                        }
                    }
            );

            XposedHelpers.log(TAG + "Hooked x4.a region/country persistence");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook x4.a: " + t);
        }
    }

    private static void hookRegionHelpers(ClassLoader cl) {
        try {
            Class<?> utilClass = XposedHelpers.findClassIfExists("n3.d", cl);
            if (utilClass == null) {
                XposedHelpers.log(TAG + "n3.d class not found");
                return;
            }

            ModuleHelper.findAndHookMethod(utilClass, "f", new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (isChinaFixEnabled()) {
                        param.returnAndSkip(CHINA_COUNTRY_CODE);
                    }
                }
            });

            ModuleHelper.findAndHookMethod(utilClass, "i", String.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (isChinaFixEnabled()) {
                        param.returnAndSkip(CHINA_REGION);
                    }
                }
            });

            ModuleHelper.findAndHookMethod(utilClass, "h", String.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    Object[] args = param.getArgs();
                    if (isChinaFixEnabled() && args[0] instanceof String
                            && isMiuiRegionProperty((String) args[0])) {
                        param.returnAndSkip(CHINA_COUNTRY_CODE);
                    }
                }
            });

            XposedHelpers.log(TAG + "Hooked n3.d region helpers");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook n3.d: " + t);
        }
    }

    private static void hookHostManagerAndResolver(ClassLoader cl) {
        try {
            Class<?> hostManagerClass = XposedHelpers.findClassIfExists("x3.e", cl);
            if (hostManagerClass == null) {
                XposedHelpers.log(TAG + "x3.e class not found");
                return;
            }

            deoptimizeMethod(hostManagerClass, "i", ArrayList.class, String.class, String.class);

            ModuleHelper.findAndHookMethod(hostManagerClass, "f", new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (isChinaFixEnabled()) {
                        param.returnAndSkip(CHINA_RESOLVER_HOST);
                    }
                }
            });

            ModuleHelper.findAndHookMethod(hostManagerClass, "e", String.class, boolean.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    Object[] args = param.getArgs();
                    if (isChinaFixEnabled() && args[0] instanceof String) {
                        args[0] = rewritePushHost((String) args[0]);
                    }
                }
            });

            ModuleHelper.findAndHookMethod(hostManagerClass, "h", String.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    Object[] args = param.getArgs();
                    if (isChinaFixEnabled() && args[0] instanceof String) {
                        args[0] = rewritePushHost((String) args[0]);
                    }
                }
            });

            ModuleHelper.findAndHookMethod(hostManagerClass, "a", String.class, String.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (!isChinaFixEnabled()) {
                        return;
                    }
                    Object[] args = param.getArgs();
                    String host = (String) args[0];
                    String fallback = (String) args[1];
                    if (isGlobalResolverSeed(fallback)) {
                        param.returnAndSkip(null);
                        return;
                    }
                    args[0] = rewritePushHost(host);
                    args[1] = rewritePushHost(fallback);
                }
            });

            XposedHelpers.log(TAG + "Hooked x3.e GSLB and host resolution");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook x3.e: " + t);
        }
    }

    private static void hookChatHostHolder(ClassLoader cl) {
        try {
            Class<?> b1Class = XposedHelpers.findClassIfExists("x4.b1", cl);
            if (b1Class == null) {
                XposedHelpers.log(TAG + "x4.b1 class not found");
                return;
            }

            ModuleHelper.findAndHookMethod(b1Class, "a", new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (isChinaFixEnabled()) {
                        param.returnAndSkip(CHINA_CHAT_HOST);
                    }
                }
            });

            ModuleHelper.findAndHookMethod(b1Class, "b", String.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (!isChinaFixEnabled()) {
                        return;
                    }
                    Object[] args = param.getArgs();
                    String host = (String) args[0];
                    args[0] = normalizeChatHostInput(host);
                }
            });

            XposedHelpers.log(TAG + "Hooked x4.b1 chat host holder");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook x4.b1: " + t);
        }
    }

    private static void hookRegisterAndPsc(ClassLoader cl) {
        try {
            Class<?> regHelperClass = XposedHelpers.findClassIfExists("x4.n", cl);
            if (regHelperClass != null) {
                deoptimizeMethod(regHelperClass, "C", Context.class, String.class, String.class, String.class);
                ModuleHelper.findAndHookMethod(regHelperClass, "h", Context.class, boolean.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        if (isChinaFixEnabled()) {
                            boolean encrypt = Boolean.TRUE.equals(param.getArgs()[1]);
                            param.returnAndSkip(buildRegisterUrl(encrypt));
                        }
                    }
                });
                XposedHelpers.log(TAG + "Hooked x4.n.h() registration URL");
            } else {
                XposedHelpers.log(TAG + "x4.n class not found");
            }

            Class<?> httpUtilClass = XposedHelpers.findClassIfExists("b1.k", cl);
            if (httpUtilClass != null) {
                ModuleHelper.findAndHookMethod(
                        httpUtilClass,
                        "a",
                        Context.class,
                        String.class,
                        ArrayList.class,
                        new MethodHook() {
                            @Override
                            protected void before(MethodHookParam param) {
                                Object[] args = param.getArgs();
                                if (isChinaFixEnabled() && args[1] instanceof String) {
                                    args[1] = rewritePushUrl((String) args[1]);
                                }
                            }
                        }
                );
                XposedHelpers.log(TAG + "Hooked b1.k.a() for PSC URL rewriting");
            }
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook registration/PSC helpers: " + t);
        }
    }

    private static void clearSystemInterceptList(ClassLoader cl) {
        if (!isChinaFixEnabled()) {
            return;
        }
        try {
            Class<?> interceptSetClass = XposedHelpers.findClassIfExists("x4.q0", cl);
            if (interceptSetClass == null) {
                return;
            }
            int clearedFields = 0;
            int removedCount = 0;
            for (Field field : interceptSetClass.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                Object setObj = field.get(null);
                if (setObj instanceof Set<?>) {
                    removedCount += ((Set<?>) setObj).size();
                    ((Set<?>) setObj).clear();
                    clearedFields++;
                }
            }
            XposedHelpers.log(TAG + "Cleared x4.q0 Slim intercept list ("
                    + removedCount + " entries across " + clearedFields + " field(s))");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to clear x4.q0 Slim intercept list: " + t);
        }
    }

    private static void hookGaidSuppression(ClassLoader cl) {
        try {
            Class<?> deviceIdClass = XposedHelpers.findClassIfExists("n3.a", cl);
            if (deviceIdClass == null) {
                XposedHelpers.log(TAG + "n3.a class not found");
                return;
            }
            deoptimizeMethod(deviceIdClass, "e", Context.class);
            ModuleHelper.findAndHookMethod(deviceIdClass, "e", Context.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) {
                    if (isChinaFixEnabled() && isBlockGaidEnabled()) {
                        param.returnAndSkip(null);
                    }
                }
            });
            XposedHelpers.log(TAG + "Hooked n3.a.e() for GAID suppression");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook n3.a.e(): " + t);
        }
    }

    private static void deoptimizeMethod(Class<?> clazz, String methodName, Class<?>... paramTypes) {
        try {
            Method m = clazz.getDeclaredMethod(methodName, paramTypes);
            XposedHelpers.deoptimize(m);
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Deoptimize skipped for " + clazz.getName() + "." + methodName + ": " + t);
        }
    }

    private static boolean isChinaFixEnabled() {
        return MainModule.mPrefs.getBoolean(EuFixerPrefs.KEY_XMSF_CHINA_FIX, false);
    }

    private static boolean isBlockGaidEnabled() {
        return MainModule.mPrefs.getBoolean(EuFixerPrefs.KEY_XMSF_BLOCK_GAID, false);
    }

    // ---- Pure Java helpers (unit-testable without Android/Xposed runtime) ----

    public static boolean isSupportedXmsfVersion(long versionCode) {
        return versionCode == SUPPORTED_XMSF_VERSION_CODE;
    }

    public static boolean isMiuiRegionProperty(String propName) {
        return "ro.miui.region".equals(propName) || "ro.product.locale.region".equals(propName);
    }

    public static String rewritePushHost(String host) {
        if (host == null || host.isEmpty()) {
            return host;
        }
        if (GLOBAL_CHAT_HOSTS.contains(host)) {
            return CHINA_CHAT_HOST;
        }
        if (GLOBAL_RESOLVER_HOSTS.contains(host)) {
            return CHINA_RESOLVER_HOST;
        }
        return host;
    }

    public static String normalizeChatHostInput(String host) {
        if (host == null || host.isEmpty()) {
            return CHINA_CHAT_HOST;
        }
        return rewritePushHost(host);
    }

    public static boolean isGlobalResolverSeed(String fallback) {
        return fallback != null && GLOBAL_RESOLVER_SEED_FALLBACKS.contains(fallback);
    }

    public static String rewritePushUrl(String url) {
        if (url == null || url.isEmpty()) {
            return url;
        }
        for (String resolverHost : GLOBAL_RESOLVER_HOSTS) {
            String prefix = "https://" + resolverHost;
            if (url.startsWith(prefix)) {
                return "https://" + CHINA_RESOLVER_HOST + url.substring(prefix.length());
            }
        }
        for (String registerOrigin : GLOBAL_REGISTER_ORIGINS) {
            if (url.startsWith(registerOrigin)) {
                return CHINA_REGISTER_ORIGIN + url.substring(registerOrigin.length());
            }
        }
        return url;
    }

    public static String buildRegisterUrl(boolean encrypt) {
        return CHINA_REGISTER_ORIGIN + (encrypt ? "/pass/v2/register/encrypt" : "/pass/v2/register");
    }

    public static String sanitizePersistedValue(String fileName, String value) {
        if ("mipush_region".equals(fileName)) {
            return CHINA_REGION;
        }
        if ("mipush_country_code".equals(fileName)) {
            return CHINA_COUNTRY_CODE;
        }
        return value;
    }
}
