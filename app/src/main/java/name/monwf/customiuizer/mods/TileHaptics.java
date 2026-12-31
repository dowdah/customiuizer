package name.monwf.customiuizer.mods;

import android.content.Context;
import android.provider.Settings;
import android.view.View;
import java.lang.reflect.Method;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.TileAction;
import name.monwf.customiuizer.mods.utils.XposedHelpers;
import name.monwf.customiuizer.utils.Helpers;

/** Replace only the plugin's synchronous postClick enqueue, while the same tile owns the call. */
final class TileHaptics {
    private TileHaptics() {}
    private record Click(Object feedback, Context context, int state) {}
    private static final ThreadLocal<Click> active = new ThreadLocal<>();

    static void install(ClassLoader loader) {
        SystemUI.installPanelFeature(loader, "tile-haptic-feedback", () -> {
            Method post = XposedHelpers.findMethodExact("miui.systemui.util.HapticFeedbackImpl", loader, "postClick");
            XposedHelpers.moduleInst.hook(post).intercept(chain -> {
                Click click = active.get();
                if (click != null && click.feedback == chain.getThisObject()) {
                    active.remove();
                    if (replace(click)) return null;
                }
                return chain.proceed();
            });
        });
        String panel = "miui.systemui.controlcenter.panel.";
        SystemUI.installPanelFeature(loader, "tile-click-main", () -> scope(
                XposedHelpers.findMethodExact(panel + "main.qs.QSRecord$clickAction$1", loader,
                        "invoke", View.class), true));
        SystemUI.installPanelFeature(loader, "tile-click-secondary", () -> scope(
                XposedHelpers.findMethodExact(panel + "secondary.brightness.BrightnessPanelTilesDelegate", loader,
                        "onClickInternal", "com.android.systemui.plugins.qs.QSTile",
                        "miui.systemui.controlcenter.qs.tileview.QSTileItemView"), false));
    }

    private static void scope(Method method, boolean main) {
        XposedHelpers.moduleInst.hook(method).intercept(chain -> {
            Click previous = active.get();
            active.remove();
            try {
                try {
                    Object host = chain.getThisObject();
                    if (main) host = XposedHelpers.getObjectField(host, "this$0");
                    Object tile = main ? XposedHelpers.callMethod(host, "getTile") : chain.getArgs().get(0);
                    Object state = tile == null ? null : XposedHelpers.callMethod(tile, "getState");
                    Object view = chain.getArgs().get(main ? 0 : 1);
                    if (state != null && view instanceof View v) {
                        active.set(new Click(XposedHelpers.getObjectField(host, "hapticFeedback"),
                                v.getContext(), XposedHelpers.getIntField(state, "state")));
                    }
                } catch (Throwable ignored) {
                    // A changed plugin still owns its click and its native haptic.
                }
                return chain.proceed();
            } finally {
                if (previous == null) active.remove();
                else active.set(previous);
            }
        });
    }

    private static boolean replace(Click click) {
        try {
            int mode = MainModule.mPrefs.getStringAsInt("system_qshaptics", 1);
            boolean ignore = MainModule.mPrefs.getBoolean("system_qshaptics_ignore");
            boolean enabled = Settings.System.getInt(click.context.getContentResolver(),
                    Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0;
            int action = TileAction.haptic(mode, click.state, enabled, ignore);
            if (action == 0) return false;
            // Measured on nuwa: LONG_PRESS produces CLICK, VIRTUAL_KEY produces HEAVY_CLICK.
            Helpers.performVibration(click.context, action == 2, ignore);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
