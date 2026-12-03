package name.monwf.customiuizer.mods.utils;

import java.util.concurrent.TimeUnit;

public final class AlarmIconTiming {
    private AlarmIconTiming() {}

    public static boolean withinWindow(long now, int hours, long... alarmTimes) {
        if (hours <= 0) return false;
        long window = TimeUnit.HOURS.toMillis(hours);
        for (long time : alarmTimes) {
            if (time > now && time - now <= window) return true;
        }
        return false;
    }
}
