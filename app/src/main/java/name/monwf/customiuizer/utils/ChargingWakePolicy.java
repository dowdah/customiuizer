package name.monwf.customiuizer.utils;

import java.util.Collection;

public final class ChargingWakePolicy {
    public static final String MODE = "pref_key_system_nolightuponcharges";
    public static final String LIMITED_FRAMEWORK = "pref_key_system_charge_only_framework";
    public static final String DEFAULT = "1";
    public static final String NO_WAKE = "2";

    private ChargingWakePolicy() {}

    public static boolean hasFrameworkScope(Collection<String> scope) {
        return scope.contains("android") || scope.contains("system");
    }

    public static boolean blocksWake(String mode, String reason) {
        if (!NO_WAKE.equals(mode) || reason == null) return false;
        return "android.server.power:PLUGGED".equals(reason)
                || reason.startsWith("android.server.power:PLUGGED:")
                || "com.android.systemui:RAPID_CHARGE".equals(reason)
                || "com.android.systemui:WIRELESS_CHARGE".equals(reason)
                || "com.android.systemui:WIRELESS_RAPID_CHARGE".equals(reason);
    }
}
