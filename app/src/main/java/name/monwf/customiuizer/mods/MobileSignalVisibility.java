package name.monwf.customiuizer.mods;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

import static name.monwf.customiuizer.mods.utils.XposedHelpers.callMethod;
import static name.monwf.customiuizer.mods.utils.XposedHelpers.callStaticMethod;
import static name.monwf.customiuizer.mods.utils.XposedHelpers.findClass;
import static name.monwf.customiuizer.mods.utils.XposedHelpers.getObjectField;

final class MobileSignalVisibility {
    private static final String MODELS =
            "com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.MobileIconsViewModel";

    record Policy(boolean hideSignal, boolean wifiOnly, boolean hideSecondary) {
        boolean suppress(int subId, Object wifi, Object activeSubId) {
            if (hideSignal && (!wifiOnly || Boolean.TRUE.equals(wifi))) return true;
            // A missing active subscription during handover must not hide both SIMs.
            return hideSecondary && subId >= 0 && activeSubId instanceof Integer active
                    && active >= 0 && active != subId;
        }
    }

    static void install(ClassLoader loader, boolean hideSignal, boolean wifiOnly, boolean hideSecondary) {
        Policy policy = new Policy(hideSignal, wifiOnly, hideSecondary);
        try {
            XposedHelpers.findAndHookMethod(MODELS, loader, "createViewModel", int.class, new MethodHook() {
                @Override
                protected void after(MethodHookParam param) {
                    try {
                        // The factory returns (AOSP VM, per-subscription scope, MIUI VM).
                        Object scope = callMethod(param.getResult(), "getSecond");
                        Object vm = callMethod(param.getResult(), "getThird");
                        Object source = getObjectField(vm, "isVisible");
                        Object wifi = getObjectField(getObjectField(vm, "iconInteractor"), "wifiAvailable");
                        Object data = getObjectField(param.getThisObject(), "activeMobileDataSubscriptionId");
                        int subId = (Integer) param.getArgs()[0];
                        Object mapped = combine(loader, policy, subId, scope, source, wifi, data);
                        XposedHelpers.setObjectField(vm, "isVisible", mapped);
                        XposedHelpers.log("Mobile signal flow bound for subId=" + subId);
                    } catch (Throwable error) {
                        XposedHelpers.log("Mobile signal unavailable, keeping native visibility", error);
                    }
                }
            });
        } catch (Throwable error) {
            XposedHelpers.log("Mobile signal factory hook unavailable", error);
        }
    }

    private static Object combine(ClassLoader loader, Policy policy, int subId, Object scope,
                                  Object source, Object wifi, Object data) throws ReflectiveOperationException {
        Class<?> flows = findClass("kotlinx.coroutines.flow.FlowKt", loader);
        Class<?> sharing = findClass("kotlinx.coroutines.flow.SharingStarted$Companion", loader);
        Class<?> function = findClass("kotlin.jvm.functions.Function4", loader);
        Object original = callMethod(source, "getValue");
        Projection projection = new Projection(policy, subId, original);
        Object initial = projection.apply(original, callMethod(wifi, "getValue"), callMethod(data, "getValue"));

        // Only the transform is an interface. Both the field and getter require the
        // host's concrete ReadonlyStateFlow. stateIn owns collection and cancellation.
        Object transform = Proxy.newProxyInstance(loader, new Class<?>[]{function}, (proxy, method, args) ->
                switch (method.getName()) {
                    case "invoke" -> projection.apply(args[0], args[1], args[2]);
                    case "hashCode" -> java.lang.System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "MobileSignalVisibility(" + subId + ")";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        Object combined = callStaticMethod(flows, "combine", source, wifi, data, transform);
        Object started = callStaticMethod(sharing, "WhileSubscribed$default", 3);
        return callStaticMethod(flows, "stateIn", combined, scope, started, initial);
    }

    static final class Projection {
        private final Policy policy;
        private final int subId;
        private final Method second;
        private final Constructor<?> pair;

        Projection(Policy policy, int subId, Object original) throws ReflectiveOperationException {
            this.policy = policy;
            this.subId = subId;
            if (original instanceof Boolean) {
                second = null;
                pair = null;
                return;
            }
            // Inspect the host type. R8 can rewrite a Kotlin class-name literal to
            // the module's obfuscated name, which differs from SystemUI's copy.
            if (original == null) throw new IllegalArgumentException("Missing mobile visibility");
            Class<?> type = original.getClass();
            second = type.getMethod("getSecond");
            if (!(type.getMethod("getFirst").invoke(original) instanceof Boolean)
                    || !(second.invoke(original) instanceof Boolean)) {
                throw new IllegalArgumentException("Unsupported mobile visibility model");
            }
            pair = type.getConstructor(Object.class, Object.class);
        }

        Object apply(Object original, Object wifi, Object activeSubId) {
            if (!policy.suppress(subId, wifi, activeSubId)) return original;
            if (pair == null) return Boolean.FALSE;
            try {
                // Pair.second is the AOSP signal state, independent of MIUI slot visibility.
                return pair.newInstance(Boolean.FALSE, second.invoke(original));
            } catch (ReflectiveOperationException | IllegalArgumentException error) {
                XposedHelpers.log("Mobile signal transform failed", error);
                return original;
            }
        }
    }
}
