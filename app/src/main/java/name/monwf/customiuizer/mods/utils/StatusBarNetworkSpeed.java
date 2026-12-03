package name.monwf.customiuizer.mods.utils;

import java.util.function.LongFunction;

public final class StatusBarNetworkSpeed {
    private StatusBarNetworkSpeed() {}

    public static String format(int style, int icons, boolean hideSlow, long threshold,
                                long down, long up, LongFunction<String> formatRate) {
        if (style != 2) {
            long rate = style == 3 ? down : up + down;
            return hideSlow && rate < threshold ? "" : formatRate.apply(rate);
        }
        boolean slowUp = up < threshold;
        boolean slowDown = down < threshold;
        String send = hideSlow && slowUp ? "" : formatRate.apply(up) + icon(icons, true, slowUp);
        String receive = hideSlow && slowDown ? "" : formatRate.apply(down) + icon(icons, false, slowDown);
        return send.isEmpty() && receive.isEmpty() ? "" : send + "\n" + receive;
    }

    private static String icon(int icons, boolean upload, boolean slow) {
        return switch (icons) {
            case 2 -> upload ? (slow ? "△" : "▲") : (slow ? "▽" : "▼");
            case 3 -> upload ? (slow ? " ☖" : " ☗") : (slow ? " ⛉" : " ⛊");
            default -> "";
        };
    }

    public record RightMetrics(boolean showBattery, boolean showTemperature, int width) {}

    public static RightMetrics fit(int available, int network, int battery, int temperature) {
        boolean keepBattery = available >= network + battery + temperature;
        boolean keepTemperature = available >= network + temperature;
        int width = network + (keepBattery ? battery : 0) + (keepTemperature ? temperature : 0);
        return new RightMetrics(keepBattery, keepTemperature, width);
    }
}
