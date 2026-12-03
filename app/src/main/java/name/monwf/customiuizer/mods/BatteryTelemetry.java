package name.monwf.customiuizer.mods;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.Properties;

import name.monwf.customiuizer.mods.utils.ModuleHelper;

record BatteryTelemetry(Integer currentMicroamps, Integer voltageMicrovolts,
                        Integer temperatureTenths, boolean plugged, boolean charging) {
    static BatteryTelemetry read(Context context) {
        Properties values = new Properties();
        try (FileInputStream stream = new FileInputStream("/sys/class/power_supply/battery/uevent")) {
            values.load(stream);
        } catch (IOException | RuntimeException ignored) {
        }
        Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        Integer current = number(values.getProperty("POWER_SUPPLY_CURRENT_NOW"));
        if (current == null) {
            BatteryManager manager = context.getSystemService(BatteryManager.class);
            if (manager != null) {
                int fallback = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if (fallback != Integer.MIN_VALUE) current = -fallback;
            }
        }
        Integer voltage = number(values.getProperty("POWER_SUPPLY_VOLTAGE_NOW"));
        Integer temperature = number(values.getProperty("POWER_SUPPLY_TEMP"));
        boolean plugged = false;
        boolean charging = false;
        if (battery != null) {
            plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            charging = battery.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
                    == BatteryManager.BATTERY_STATUS_CHARGING;
            if (voltage == null || voltage <= 0) {
                int millivolts = battery.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
                voltage = millivolts > 0 ? millivolts * 1000 : null;
            }
            if (!validTemperature(temperature)) {
                temperature = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
            }
        }
        if (voltage != null && voltage <= 0) voltage = null;
        return new BatteryTelemetry(current, voltage, validTemperature(temperature) ? temperature : null,
                plugged, charging);
    }

    static Integer cpuTemperatureMillidegrees() {
        int zone = ModuleHelper.getCPUThermalId();
        if (zone < 0) return null;
        try (RandomAccessFile reader = new RandomAccessFile("/sys/class/thermal/thermal_zone" + zone + "/temp", "r")) {
            Integer value = number(reader.readLine());
            return value != null && value >= -50000 && value <= 175000 ? value : null;
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private static boolean validTemperature(Integer value) {
        return value != null && value >= -500 && value <= 1500;
    }

    private static Integer number(String value) {
        if (value == null) return null;
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
