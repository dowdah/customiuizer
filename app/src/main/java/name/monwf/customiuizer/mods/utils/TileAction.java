package name.monwf.customiuizer.mods.utils;

/** Pure quick-tile haptic decision: 0 none, 2 light, 3 strong. */
public final class TileAction {
    /** VibrationEffect.EFFECT_CLICK / EFFECT_HEAVY_CLICK. */
    public static final int EFFECT_CLICK = 0;
    public static final int EFFECT_HEAVY_CLICK = 5;
    /** VibrationAttributes.FLAG_BYPASS_USER_VIBRATION_INTENSITY_OFF. */
    public static final int FLAG_BYPASS_USER_VIBRATION_INTENSITY_OFF = 2;
    /** If the native POST click was not suppressed, let its POP finish before our custom effect. */
    public static final int NATIVE_POP_FALLBACK_DELAY_MS = 160;

    private TileAction() {}

    public static int haptic(int mode, int state, boolean systemOn, boolean ignore) {
        if (state == 0) return 0;
        if (!systemOn && !ignore) return 0;
        if (mode == 2) return 2;
        if (mode == 3) return 3;
        return 0;
    }

    /** Light maps to the lighter completed CLICK (0), strong to HEAVY_CLICK (5). */
    public static int hapticEffectId(int action) {
        if (action == 2) return EFFECT_CLICK;
        if (action == 3) return EFFECT_HEAVY_CLICK;
        return -1;
    }

    public static double hapticIntensity(int action) {
        if (action == 2) return 0.625d;
        if (action == 3) return 1.0d;
        return 0.0d;
    }

    /** Exported only for ignoreOff; otherwise the system haptic setting remains authoritative. */
    public static int hapticAttributeFlags(boolean ignoreOff) {
        return ignoreOff ? FLAG_BYPASS_USER_VIBRATION_INTENSITY_OFF : 0;
    }

    /** Same strength-reason format consumed by miui.util.VibrateUtils. */
    public static String hapticReason(int action) {
        int effectId = hapticEffectId(action);
        if (effectId < 0) return null;
        return "TAG=haptic_feedback_config_strength;effectId=" + effectId
                + ";intensity=" + hapticIntensity(action) + ";keyword=MIUI_SDK";
    }

    /**
     * Native call sites whose HapticFeedbackImpl.postClick() is the tile POP replaced by custom
     * modes. Media/device-control/direct click haptics are deliberately not matched.
     */
    public static boolean isNativeTileClickFrame(String className, String methodName) {
        if ("miui.systemui.controlcenter.panel.main.qs.QSRecord$clickAction$1".equals(className)) {
            return "invoke".equals(methodName);
        }
        return "miui.systemui.controlcenter.panel.secondary.brightness.BrightnessPanelTilesDelegate".equals(className)
                && "onClickInternal".equals(methodName);
    }
}
