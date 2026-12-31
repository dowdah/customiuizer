package name.monwf.customiuizer.mods;

import static android.content.Context.RECEIVER_NOT_EXPORTED;
import static java.lang.System.currentTimeMillis;
import static java.lang.System.nanoTime;
import static name.monwf.customiuizer.mods.GlobalActions.ACTION_PREFIX;
import static name.monwf.customiuizer.mods.utils.XposedHelpers.findClass;
import static name.monwf.customiuizer.mods.utils.XposedHelpers.findClassIfExists;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.WallpaperColors;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.DialogInterface;
import android.service.notification.NotificationListenerService.Ranking;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Insets;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Parcel;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.text.TextUtils;
import android.util.ArrayMap;
import android.util.DisplayMetrics;
import android.util.Pair;
import android.util.SparseIntArray;
import android.util.TypedValue;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.SurfaceControl;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Collections;
import java.util.WeakHashMap;
import java.util.Set;
import java.util.function.Consumer;

import io.github.libxposed.api.XposedInterface;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import miui.process.ForegroundInfo;
import miui.process.ProcessManager;
import miui.telephony.TelephonyManager;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.R;
import name.monwf.customiuizer.mods.utils.HookerClassHelper;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.CollapseRule;
import name.monwf.customiuizer.mods.utils.CustomTiles;
import name.monwf.customiuizer.mods.utils.FreeformRequestPolicy;
import name.monwf.customiuizer.mods.utils.PrefLookup;
import name.monwf.customiuizer.mods.utils.ResourceHooks;
import name.monwf.customiuizer.mods.utils.SliderReadout;
import name.monwf.customiuizer.mods.utils.StatusBarNetworkSpeed;
import name.monwf.customiuizer.mods.utils.StepCounterController;
import name.monwf.customiuizer.mods.utils.TileGrid;
import name.monwf.customiuizer.mods.utils.TileColor;
import name.monwf.customiuizer.mods.utils.TileStyle;
import name.monwf.customiuizer.mods.utils.VolumeBlur;
import name.monwf.customiuizer.mods.utils.XposedHelpers;
import name.monwf.customiuizer.utils.BatteryIndicator;
import name.monwf.customiuizer.utils.Helpers;
import name.monwf.customiuizer.utils.PrefMap;

public class SystemUI {
    private final static String StatusBarCls = "com.android.systemui.statusbar.phone.CentralSurfacesImpl";
    private static final Map<ClassLoader, Set<String>> panelFeatures = new WeakHashMap<>();

    /**
     * Installs one control-center feature at most once per live plugin loader. Failed installs
     * stay unrecorded so a later loader can retry; the weak map never pins an old loader.
     */
    public static void installPanelFeature(ClassLoader loader, String feature, Runnable install) {
        if (loader == null || feature == null || feature.isEmpty() || install == null) return;
        synchronized (panelFeatures) {
            Set<String> installed = panelFeatures.get(loader);
            if (installed != null && installed.contains(feature)) return;
            try {
                install.run();
            } catch (Throwable t) {
                XposedHelpers.log("Panel feature " + feature + " unavailable: " + t.getClass().getSimpleName());
                return;
            }
            if (installed == null) {
                installed = new HashSet<>();
                panelFeatures.put(loader, installed);
            }
            installed.add(feature);
        }
    }

    public static void setupStatusBar(Context mContext) {
        if (MainModule.mPrefs.getBoolean("system_statusbar_topmargin")) {
            int topMargin = MainModule.mPrefs.getInt("system_statusbar_topmargin_val", 1);
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "status_bar_padding_top", topMargin);
        }
        if (MainModule.mPrefs.getBoolean("system_statusbar_horizmargin")) {
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "status_bar_padding_start", 0);
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "status_bar_padding_end", 0);
        }
        if (MainModule.mPrefs.getBoolean("system_cc_enable_style_switch")) {
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "integer", "force_use_control_panel", 0);
        }
        if (MainModule.mPrefs.getBoolean("system_volumetimer")) {
            int[] module_volume_timer_segments = {0, 1800, 3600, 7200, 10800, 14400, 18000, 21600, 28800, 36000, 43200};
            MainModule.resHooks.setThemeValueReplacement("miui.systemui.plugin", "integer-array", "miui_volume_timer_segments", module_volume_timer_segments);
        }
        int iconSize = MainModule.mPrefs.getInt("system_statusbar_iconsize", 6);
        if (iconSize > 6) {
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "status_bar_icon_size", iconSize);
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "status_bar_clock_size", iconSize + 0.4f);
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "status_bar_icon_drawing_size", iconSize);
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "status_bar_icon_drawing_size_dark", iconSize);
            float notifyPadding = 2.5f * iconSize / 13;
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "status_bar_notification_icon_padding", notifyPadding);
            float iconHeight = 20.5f * iconSize / 13;
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "status_bar_icon_height", iconHeight);
        }
        if (!MainModule.mPrefs.getBoolean("system_drawer_hidedate")) {
            int drawerDateSize = MainModule.mPrefs.getInt("system_drawer_date_fontsize", 12);
            if (drawerDateSize > 12) {
                MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "shade_header_notification_date_text_size", drawerDateSize);
            }
        }
        if (MainModule.mPrefs.getBoolean("system_taptounlock")) {
            MainModule.resHooks.setResReplacement("com.android.systemui", "string", "default_lockscreen_unlock_hint_text", R.string.system_taptounlock_title);
        }
        if (MainModule.mPrefs.getBoolean("system_statusbar_stock_icons")) {
            MainModule.resHooks.setResReplacement("com.android.systemui", "drawable", "stat_sys_vpn", R.drawable.nuwa_vpn_key_light);
            MainModule.resHooks.setResReplacement("com.android.systemui", "drawable", "stat_sys_vpn_darkmode", R.drawable.nuwa_vpn_key_dark);
            MainModule.resHooks.setResReplacement("com.android.systemui", "drawable", "stat_sys_vpn_tint", R.drawable.nuwa_vpn_key_tint);
        }
        int userActivityTimeout = MainModule.mPrefs.getInt("system_lstimeout", 3);
        if (userActivityTimeout > 3) {
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "integer", "config_lockScreenDisplayTimeout", userActivityTimeout * 1000);
        }
        Settings.System.putLong(mContext.getContentResolver(), Helpers.modulePkg + ".systemui_restart_time", java.lang.System.currentTimeMillis());
    }

    private enum StatusBarMetric { BATTERY, TEMPERATURE, NETWORK }
    private static final Map<TextView, StatusBarMetric> telemetryViews = new WeakHashMap<>();
    private static WeakReference<TextView> telemetryClock = new WeakReference<>(null);

    public static void MonitorDeviceInfoHook(PackageReadyParam lpparam, PrefMap<String, Object> prefs) {
        boolean showBattery = prefs.getBoolean("system_statusbar_batterytempandcurrent");
        boolean showTemperature = prefs.getBoolean("system_statusbar_showdevicetemperature");
        boolean showNetwork = prefs.getBoolean("system_netspeed_independent");
        boolean dualRows = prefs.getBoolean("system_statusbar_dualrows");
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView",
                lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            private boolean polling;

            @Override
            protected void after(MethodHookParam param) {
                if (!(param.getThisObject() instanceof View bar)) return;
                View clockView = findStatusBarView(bar, "clock");
                if (!(clockView instanceof TextView clock)) return;
                telemetryClock = new WeakReference<>(clock);
                boolean batteryRight = showBattery && prefs.getBoolean("system_statusbar_batterytempandcurrent_atright");
                boolean tempRight = showTemperature && prefs.getBoolean("system_statusbar_showdevicetemperature_atright");
                attachRightTelemetry(bar, showNetwork, batteryRight && !dualRows, tempRight && !dualRows);
                if (clock.getParent() instanceof LinearLayout left) {
                    int index = left.indexOfChild(clock) + 1;
                    if (showBattery && !batteryRight) addTelemetryText(left, index++, true);
                    if (showTemperature && !tempRight) addTelemetryText(left, index, false);
                }
                if (polling) return;
                polling = true;
                startTelemetryPolling(clock.getContext(), prefs, showBattery, showTemperature, showNetwork);
            }
        });
    }

    static View findStatusBarView(View bar, String name) {
        int id = bar.getResources().getIdentifier(name, "id", "com.android.systemui");
        return id == 0 ? null : bar.findViewById(id);
    }

    private static void attachRightTelemetry(View bar, boolean network, boolean battery, boolean temperature) {
        if (!network && !battery && !temperature) return;
        View contents = findStatusBarView(bar, "status_bar_contents");
        View stockIcons = findStatusBarView(bar, "system_icons");
        if (contents == null || stockIcons == null || !(contents.getParent() instanceof FrameLayout parent)) return;

        LinearLayout row = new LinearLayout(bar.getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, contents.getPaddingTop(), 0, contents.getPaddingBottom());
        parent.addView(row, new FrameLayout.LayoutParams(-2, -1, Gravity.RIGHT | Gravity.TOP));
        TextView speedLabel = network ? addNetworkSpeedText(row) : null;
        TextView batteryLabel = battery ? addTelemetryText(row, row.getChildCount(), true) : null;
        TextView temperatureLabel = temperature ? addTelemetryText(row, row.getChildCount(), false) : null;

        int gap = (int) Helpers.dp2px(2);
        int minNativeWidth = (int) Helpers.dp2px(78);
        int originalPadding = stockIcons.getPaddingStart();
        int[] origin = new int[2];
        int[] stockPosition = new int[2];
        int[] iconPosition = new int[2];
        View icons = findStatusBarView(stockIcons, "statusIcons");
        View batteryMeter = findStatusBarView(stockIcons, "battery");
        ViewTreeObserver.OnGlobalLayoutListener position = () -> {
            int width = row.getWidth();
            parent.getLocationInWindow(origin);
            stockIcons.getLocationInWindow(stockPosition);
            WindowInsets insets = bar.getRootWindowInsets();
            DisplayCutout cutout = insets == null ? null : insets.getDisplayCutout();
            Rect topCutout = cutout == null ? null : cutout.getBoundingRectTop();
            int start = parent.getWidth() / 2;
            if (topCutout != null && !topCutout.isEmpty()) {
                start = Math.max(start, topCutout.right - origin[0] + gap);
            }
            int nativeRight = stockPosition[0] + stockIcons.getWidth() - origin[0];
            int requestedWidth = Math.min(width, Math.max(0, nativeRight - start - minNativeWidth));
            // Give the native icon container a narrower measure spec so it can apply its slot priorities.
            int padding = requestedWidth == 0 ? originalPadding : Math.max(originalPadding,
                    start + requestedWidth + gap + origin[0] - stockPosition[0]);
            if (stockIcons.getPaddingStart() != padding) {
                stockIcons.setPaddingRelative(padding, stockIcons.getPaddingTop(),
                        stockIcons.getPaddingEnd(), stockIcons.getPaddingBottom());
            }
            if (width == 0) return;
            int right = firstVisibleStatusIcon(icons, batteryMeter, origin[0] + parent.getWidth(), iconPosition)
                    - origin[0] - gap;
            int available = right - start;
            boolean show = available > 0 && stockIcons.isShown();
            row.setAlpha(show ? 1f : 0f);
            int networkWidth = metricWidth(speedLabel);
            int batteryWidth = metricWidth(batteryLabel);
            int temperatureWidth = metricWidth(temperatureLabel);
            int shownWidth = width;
            if (networkWidth > 0) {
                var fit = StatusBarNetworkSpeed.fit(available, networkWidth, batteryWidth, temperatureWidth);
                setMetricVisible(batteryLabel, fit.showBattery(), 0);
                setMetricVisible(temperatureLabel, fit.showTemperature(), fit.showBattery() ? 0 : -batteryWidth);
                shownWidth = fit.width();
            } else {
                setMetricVisible(batteryLabel, true, 0);
                setMetricVisible(temperatureLabel, true, 0);
            }
            positionRightMeter(row, right, available, shownWidth);
        };
        row.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View view) {
                view.getViewTreeObserver().addOnGlobalLayoutListener(position);
            }

            @Override
            public void onViewDetachedFromWindow(View view) {
                stockIcons.setPaddingRelative(originalPadding, stockIcons.getPaddingTop(),
                        stockIcons.getPaddingEnd(), stockIcons.getPaddingBottom());
                if (view.getViewTreeObserver().isAlive()) {
                    view.getViewTreeObserver().removeOnGlobalLayoutListener(position);
                }
            }
        });
    }

    private static int metricWidth(TextView label) {
        return label == null || label.getVisibility() == View.GONE ? 0 : label.getWidth();
    }

    private static void setMetricVisible(TextView label, boolean visible, int offset) {
        if (label == null) return;
        label.setAlpha(visible ? 1f : 0f);
        label.setImportantForAccessibility(visible ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                : View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        label.setTranslationX(offset);
    }

    private static void positionRightMeter(View meter, int right, int available, int width) {
        if (width <= 0) return;
        meter.setPivotX(width);
        meter.setScaleX(Math.max(0f, Math.min(1f, available / (float) width)));
        meter.setTranslationX(right - meter.getLeft() - width);
    }

    private static int firstVisibleStatusIcon(View icons, View battery, int rightEdge, int[] position) {
        int first = rightEdge;
        if (battery != null && battery.isShown() && battery.getWidth() > 0) {
            battery.getLocationInWindow(position);
            first = Math.min(first, position[0]);
        }
        if (!(icons instanceof ViewGroup group)) return first;
        for (int i = 0; i < group.getChildCount(); i++) {
            View icon = group.getChildAt(i);
            if (!icon.isShown() || icon.getWidth() == 0 || icon.getAlpha() <= 0f) continue;
            Object state = ModuleHelper.getObjectFieldSilently(icon, "iconVisibleState");
            if (!(state instanceof Integer)) state = ModuleHelper.getObjectFieldSilently(icon, "mVisibleState");
            if (Integer.valueOf(2).equals(state)) continue;
            icon.getLocationInWindow(position);
            first = Math.min(first, position[0]);
        }
        return first;
    }

    private static TextView addNetworkSpeedText(LinearLayout row) {
        PrefMap<String, Object> prefs = MainModule.mPrefs;
        TextView label = new TextView(row.getContext());
        label.setTag("nuwa_network_speed");
        label.setIncludeFontPadding(false);
        label.setMaxLines(2);
        label.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        label.setVisibility(View.GONE);
        float textSize = prefs.getInt("system_netspeed_fontsize", 13) * 0.5f;
        label.setAutoSizeTextTypeUniformWithConfiguration(
                (int) Helpers.dp2px(4), (int) Helpers.dp2px(textSize), 1, TypedValue.COMPLEX_UNIT_PX);
        if (prefs.getBoolean("system_netspeed_boldfont")) label.setTypeface(Typeface.DEFAULT_BOLD);
        int start = (int) Helpers.dp2px(prefs.getInt("system_netspeed_leftmargin", 0) * 0.5f + 2f);
        int end = (int) Helpers.dp2px(prefs.getInt("system_netspeed_rightmargin", 0) * 0.5f + 2f);
        label.setPaddingRelative(start, 0, end, 0);
        label.setTranslationY(Helpers.dp2px((prefs.getInt("system_netspeed_verticaloffset", 8) - 8) * 0.5f));
        int align = prefs.getStringAsInt("system_detailednetspeed_align", 1);
        if (align > 1) {
            label.setTextAlignment(switch (align) {
                case 3 -> View.TEXT_ALIGNMENT_CENTER;
                case 4 -> View.TEXT_ALIGNMENT_TEXT_END;
                default -> View.TEXT_ALIGNMENT_TEXT_START;
            });
        }
        int fixedWidth = prefs.getInt("system_netspeed_fixedcontent_width", 10);
        int width = fixedWidth > 10 ? (int) Helpers.dp2px(fixedWidth) : -2;
        row.addView(label, new LinearLayout.LayoutParams(width, -1));
        telemetryViews.put(label, StatusBarMetric.NETWORK);
        return label;
    }

    private static void startTelemetryPolling(Context context, PrefMap<String, Object> prefs,
                                               boolean showBattery, boolean showTemperature, boolean showNetwork) {
        HandlerThread thread = new HandlerThread("Nuwa status bar metrics");
        thread.start();
        Handler background = new Handler(thread.getLooper());
        Handler main = new Handler(Looper.getMainLooper());
        PowerManager power = context.getSystemService(PowerManager.class);
        KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
        NetworkSpeedSample network = showNetwork ? new NetworkSpeedSample() : null;
        watchKeyguard(context, keyguard, locked -> {
            if (locked) {
                updateDeviceInfoIcons("", "", "");
                if (network != null) background.post(network::reset);
            }
        });
        main.post(new Runnable() {
            @Override
            public void run() {
                if (power != null && power.isInteractive() && !isKeyguardLocked(keyguard)
                        && telemetryViews.keySet().stream().anyMatch(View::isAttachedToWindow)) {
                    background.post(() -> {
                        try {
                            BatteryTelemetry battery = showBattery || showTemperature ? BatteryTelemetry.read(context) : null;
                            String batteryInfo = showBattery ? formatStatusBarBattery(battery, prefs) : "";
                            String deviceTemp = showTemperature
                                    ? formatStatusBarTemperature(battery.temperatureTenths(), prefs) : "";
                            String networkText = network == null ? "" : network.update(context, prefs);
                            main.post(() -> {
                                if (!isKeyguardLocked(keyguard)) updateDeviceInfoIcons(batteryInfo, deviceTemp, networkText);
                            });
                        } catch (RuntimeException e) {
                            XposedHelpers.log("Unable to update device telemetry", e);
                        }
                    });
                }
                main.postDelayed(this, showNetwork ? Math.min(2000, networkInterval(prefs)) : 2000);
            }
        });
    }

    private static long networkInterval(PrefMap<String, Object> prefs) {
        return Math.max(1, Math.min(10, prefs.getInt("system_netspeedinterval", 4))) * 1000L;
    }

    private static final class NetworkSpeedSample {
        private long time;
        private long rx;
        private long tx;
        private String text = "";

        void reset() {
            time = 0;
            text = "";
        }

        String update(Context context, PrefMap<String, Object> prefs) {
            long now = SystemClock.elapsedRealtime();
            long incoming = TrafficStats.getTotalRxBytes();
            long outgoing = TrafficStats.getTotalTxBytes();
            if (incoming < 0 || outgoing < 0) {
                reset();
                return text;
            }
            long interval = networkInterval(prefs);
            long elapsed = now - time;
            if (time != 0 && elapsed + 50 < interval) return text;
            long down = 0;
            long up = 0;
            if (time != 0 && elapsed <= interval * 3 && incoming >= rx && outgoing >= tx) {
                down = Math.round((incoming - rx) * 1000d / elapsed);
                up = Math.round((outgoing - tx) * 1000d / elapsed);
            }
            time = now;
            rx = incoming;
            tx = outgoing;
            text = formatNetworkSpeed(context, prefs, down, up);
            return text;
        }
    }

    private static String formatNetworkSpeed(Context context, PrefMap<String, Object> prefs, long down, long up) {
        return StatusBarNetworkSpeed.format(prefs.getStringAsInt("system_detailednetspeed_style", 1),
                prefs.getStringAsInt("system_detailednetspeed_icon", 2),
                prefs.getBoolean("system_detailednetspeed_low"),
                prefs.getInt("system_detailednetspeed_lowlevel", 1) * 1024L,
                down, up, rate -> humanReadableByteCount(context, rate));
    }

    private static boolean isKeyguardLocked(KeyguardManager keyguard) {
        return keyguard != null && keyguard.isKeyguardLocked();
    }

    private static void watchKeyguard(Context context, KeyguardManager keyguard, Consumer<Boolean> listener) {
        if (keyguard == null) return;
        try {
            keyguard.addKeyguardLockedStateListener(context.getMainExecutor(), listener::accept);
        } catch (SecurityException e) {
            XposedHelpers.log("Status bar lock-state listener unavailable", e);
        }
    }

    private static void updateDeviceInfoIcons(String batteryInfo, String deviceTemp, String networkSpeed) {
        TextView clock = telemetryClock.get();
        for (var entry : telemetryViews.entrySet()) {
            TextView view = entry.getKey();
            if (view == null || !view.isAttachedToWindow()) continue;
            String text = switch (entry.getValue()) {
                case BATTERY -> batteryInfo;
                case TEMPERATURE -> deviceTemp;
                case NETWORK -> networkSpeed;
            };
            if (!TextUtils.equals(text, view.getText())) view.setText(text);
            if (clock != null) {
                view.setTextColor(clock.getCurrentTextColor());
                if (entry.getValue() == StatusBarMetric.NETWORK
                        && MainModule.mPrefs.getBoolean("system_netspeed_use_clock_style")) {
                    boolean bold = MainModule.mPrefs.getBoolean("system_netspeed_boldfont");
                    Typeface clockFont = clock.getTypeface();
                    if (clockFont != null) view.setTypeface(bold
                            ? Typeface.create(clockFont, clockFont.getStyle() | Typeface.BOLD) : clockFont);
                }
            }
            view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private static String formatStatusBarBattery(BatteryTelemetry battery, PrefMap<String, Object> prefs) {
        String key = "system_statusbar_batterytempandcurrent_";
        if (prefs.getBoolean(key + "incharge") && !battery.charging()) return "";
        int content = prefs.getStringAsInt(key + "content", 1);
        int units = prefs.getStringAsInt(key + "hideunit", 0);
        boolean hideElectricalUnits = units == 1 || units == 3;
        String temperature = "";
        String current = "";
        String wattage = "";
        Integer tenths = battery.temperatureTenths();
        if (tenths != null) {
            temperature = !prefs.getBoolean(key + "temp_decimal") && tenths % 10 == 0
                    ? String.valueOf(tenths / 10) : String.valueOf(tenths / 10f);
            if (units != 1 && units != 2) temperature += "℃";
        }
        if (battery.currentMicroamps() != null) {
            float ratio = prefs.getBoolean(key + "fixcurrentratio") ? 1f : 1000f;
            int milliamps = Math.round(-battery.currentMicroamps() / ratio);
            if (prefs.getBoolean(key + "positive")) milliamps = Math.abs(milliamps);
            if (Math.abs(milliamps) >= 1000) {
                current = String.format(Locale.getDefault(), "%.2f", milliamps / 1000f);
                if (!hideElectricalUnits) current += "A";
            } else {
                current = String.valueOf(milliamps);
                if (!hideElectricalUnits) current += "mA";
            }
            if (battery.voltageMicrovolts() != null) {
                double watts = Math.abs(milliamps / 1000d * (battery.voltageMicrovolts() / 1_000_000d));
                wattage = String.format(Locale.getDefault(), "%.2f", watts);
                if (!hideElectricalUnits) wattage += "W";
            }
        }
        return switch (content) {
            case 1 -> joinTelemetry(prefs, key, temperature, current);
            case 2 -> wattage;
            case 4 -> joinTelemetry(prefs, key, temperature, wattage);
            case 5 -> joinTelemetry(prefs, key, current, wattage);
            default -> current;
        };
    }

    private static String formatStatusBarTemperature(Integer batteryTenths, PrefMap<String, Object> prefs) {
        String key = "system_statusbar_showdevicetemperature_";
        int content = prefs.getStringAsInt(key + "content", 1);
        String unit = prefs.getBoolean(key + "hideunit") ? "" : "℃";
        Integer cpuMillidegrees = content == 2 ? null : BatteryTelemetry.cpuTemperatureMillidegrees();
        String battery = batteryTenths == null ? "" : String.format(Locale.getDefault(), "%.1f", batteryTenths / 10f) + unit;
        String cpu = cpuMillidegrees == null ? "" : String.format(Locale.getDefault(), "%.1f", cpuMillidegrees / 1000f) + unit;
        return switch (content) {
            case 1 -> joinTelemetry(prefs, key, battery, cpu);
            case 2 -> battery;
            default -> cpu;
        };
    }

    private static String joinTelemetry(PrefMap<String, Object> prefs, String key, String first, String second) {
        if (first.isEmpty()) return second;
        if (second.isEmpty()) return first;
        String separator = prefs.getBoolean(key + "singlerow") ? " " : "\n";
        return prefs.getBoolean(key + "reverseorder") ? second + separator + first : first + separator + second;
    }

    private static TextView getIconTextView(View iconView) {
        return (TextView) XposedHelpers.getObjectField(iconView, "mNetworkSpeedNumberText");
    }

    private static TextView addTelemetryText(LinearLayout group, int index, boolean battery) {
        Context context = group.getContext();
        TextView iconTextView = new TextView(context);
        int styleId = context.getResources().getIdentifier("TextAppearance.StatusBar.Clock", "style", "com.android.systemui");
        if (styleId != 0) iconTextView.setTextAppearance(styleId);
        iconTextView.setGravity(Gravity.CENTER_VERTICAL);
        iconTextView.setIncludeFontPadding(false);
        iconTextView.setMaxLines(1);
        iconTextView.setVisibility(View.GONE);
        iconTextView.setTag(battery ? "nuwa_battery_info" : "nuwa_device_temp");
        iconTextView.setLayoutParams(new LinearLayout.LayoutParams(-2, -1));
        String subKey = battery ? "batterytempandcurrent" : "showdevicetemperature";
        float fontSize = MainModule.mPrefs.getInt("system_statusbar_" + subKey + "_fontsize", 16) * 0.5f;
        int opt = MainModule.mPrefs.getStringAsInt("system_statusbar_" + subKey + "_content", 1);
        if ((opt == 1 || opt == 4 || opt == 5) && !MainModule.mPrefs.getBoolean("system_statusbar_" + subKey + "_singlerow")) {
            iconTextView.setMaxLines(2);
            float lineSpacing = fontSize > 8.5f ? 0.85f : 0.9f;
            int defaultMupliplier = 65;
            float lineSpacingMultiplier = MainModule.mPrefs.getInt("system_statusbar_line_spacing_multiplier", defaultMupliplier);
            if (lineSpacingMultiplier > defaultMupliplier) {
                lineSpacing = lineSpacingMultiplier / 100f;
            }
            iconTextView.setLineSpacing(0, lineSpacing);
        }
        iconTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, fontSize);
        if (MainModule.mPrefs.getBoolean("system_statusbar_" + subKey + "_bold")) {
            iconTextView.setTypeface(Typeface.DEFAULT_BOLD);
        }
        int leftMargin = MainModule.mPrefs.getInt("system_statusbar_" + subKey + "_leftmargin", 8);
        leftMargin = (int)Helpers.dp2px(leftMargin * 0.5f);
        int rightMargin = MainModule.mPrefs.getInt("system_statusbar_" + subKey + "_rightmargin", 8);
        rightMargin = (int)Helpers.dp2px(rightMargin * 0.5f);
        int topMargin = 0;
        int verticalOffset = MainModule.mPrefs.getInt("system_statusbar_" + subKey + "_verticaloffset", 8);
        if (verticalOffset != 8) {
            topMargin = (int)Helpers.dp2px((verticalOffset - 8) * 0.5f);
        }
        iconTextView.setPaddingRelative(leftMargin, topMargin, rightMargin, 0);
        int fixedWidth = MainModule.mPrefs.getInt("system_statusbar_" + subKey + "_fixedcontent_width", 10);
        if (fixedWidth > 10) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) iconTextView.getLayoutParams();
            lp.width = (int)Helpers.dp2px(fixedWidth);
            iconTextView.setLayoutParams(lp);
        }

        int align = MainModule.mPrefs.getStringAsInt("system_statusbar_" + subKey + "_align", 1);
        if (align == 2) {
            iconTextView.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);
        }
        else if (align == 3) {
            iconTextView.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        }
        else if (align == 4) {
            iconTextView.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_END);
        }
        group.addView(iconTextView, index);
        telemetryViews.put(iconTextView, battery ? StatusBarMetric.BATTERY : StatusBarMetric.TEMPERATURE);
        return iconTextView;
    }

    private static final Object butianCustomTileLock = new Object();

    private static void logTiles(String message) {
        if (!name.monwf.customiuizer.BuildConfig.DEBUG) return;
        try {
            android.util.Log.e("ButianTiles", "ButianTiles " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianTiles " + message);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Active Control Center consumes MiuiQSHost.getTiles() (MiuiQSHostAdapter -> CurrentTilesInteractor).
     * The stock resource is only the catalog for the editor and may already be cached/persisted elsewhere,
     * so append enabled custom QSTiles to the returned live collection instead of rewriting user settings.
     * The MiuiQSFactory nfc-provider hook below is the single real QSTile construction path used here.
     */
    private static Object butianCustomTile(Object adapter, String key, boolean enable5G,
                                           boolean enableFloatingTime) {
        synchronized (butianCustomTileLock) {
            try {
                Map<String, Object> cache = null;
                try {
                    Object existingCache = XposedHelpers.getAdditionalInstanceField(adapter, "butianCustomTilesCache");
                    if (existingCache instanceof Map) cache = (Map<String, Object>) existingCache;
                } catch (Throwable ignored) {
                }
                if (cache == null) {
                    cache = new HashMap<>();
                    XposedHelpers.setAdditionalInstanceField(adapter, "butianCustomTilesCache", cache);
                }
                Object cached = cache.get(key);
                if (cached != null) return cached;
                Object factory = ModuleHelper.getObjectFieldSilently(adapter, "tileFactory");
                if (factory == null || factory == ModuleHelper.NOT_EXIST_SYMBOL) {
                    logTiles("skip key=" + key + " reason=adapter_tileFactory_unavailable");
                    return null;
                }
                Object tile = null;
                try {
                    tile = XposedHelpers.callMethod(factory, "createTile", key);
                } catch (Throwable t) {
                    logTiles("skip key=" + key + " reason=createTile_throw exception="
                            + t.getClass().getName() + ":" + t.getMessage());
                    return null;
                }
                if (tile == null) {
                    logTiles("skip key=" + key + " reason=factory_returned_null factory=" + factory.getClass().getName());
                    return null;
                }
                cache.put(key, tile);
                logTiles("created key=" + key + " tile=" + tile.getClass().getName()
                        + " factory=" + factory.getClass().getName());
                return tile;
            } catch (Throwable t) {
                logTiles("skip key=" + key + " reason=cache_error exception="
                        + t.getClass().getName() + ":" + t.getMessage());
                return null;
            }
        }
    }

    public static void AddCustomTileHook(PackageReadyParam lpparam) {
        final boolean enable5G = MainModule.mPrefs.getBoolean("system_fivegtile");
        final boolean enableFps = MainModule.mPrefs.getBoolean("system_cc_fpstile")
                && RefreshOverlay.read() != null;
        final boolean enableFloatingTime = MainModule.mPrefs.getBoolean("system_cc_floatingtimetile");
        final List<String> enabledKeys = CustomTiles.enabledKeys(enable5G, enableFps, enableFloatingTime);
        logTiles("init fiveG=" + enable5G + " floatingTime=" + enableFloatingTime
                + " fpsRequested=" + MainModule.mPrefs.getBoolean("system_cc_fpstile")
                + " fpsEnabled=" + enableFps + " keys=" + enabledKeys);
        ClassLoader loader = lpparam.getClassLoader();

        // Real Android 16 active list: plugin QSListController.distributeTiles() asks host.getTiles().
        boolean getTilesHooked = ModuleHelper.findAndHookMethodSilently(
                "com.android.systemui.qs.pipeline.domain.adapter.MiuiQSHostAdapter", loader,
                "getTiles", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        try {
                            Object raw = param.getResult();
                            if (!(raw instanceof Collection<?> original)) {
                                logTiles("skip stage=getTiles reason=result_not_collection result="
                                        + (raw == null ? "null" : raw.getClass().getName()));
                                return;
                            }
                            if (enabledKeys.isEmpty()) return;
                            ArrayList<Object> merged = new ArrayList<>(original);
                            int added = 0;
                            int already = 0;
                            for (String key : enabledKeys) {
                                boolean present = false;
                                for (Object current : merged) {
                                    Object spec = ModuleHelper.callMethodSilently(current, "getTileSpec");
                                    if (key.equals(spec)) {
                                        present = true;
                                        break;
                                    }
                                }
                                if (present) {
                                    already++;
                                    logTiles("skip stage=getTiles key=" + key + " reason=alreadyPresent");
                                    continue;
                                }
                                Object tile = butianCustomTile(param.getThisObject(), key, enable5G, enableFloatingTime);
                                if (tile == null) {
                                    logTiles("skip stage=getTiles key=" + key + " reason=tile_not_created");
                                    continue;
                                }
                                merged.add(tile);
                                added++;
                                logTiles("added stage=getTiles key=" + key + " tile=" + tile.getClass().getName()
                                        + " original=" + original.size() + " final=" + merged.size());
                            }
                            if (added > 0) param.setResult(merged);
                            logTiles("query stage=getTiles enabled=" + enabledKeys + " original=" + original.size()
                                    + " added=" + added + " already=" + already + " final="
                                    + (added > 0 ? merged.size() : original.size()));
                        } catch (Throwable t) {
                            logTiles("error stage=getTiles exception=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        boolean stockHooked = ModuleHelper.findAndHookMethodSilently(
                "com.android.systemui.qs.pipeline.domain.adapter.MiuiQSHostAdapter", loader,
                "getStockTiles", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        if (enabledKeys.isEmpty()) return;
                        try {
                            Object raw = param.getResult();
                            if (!(raw instanceof String stock)) {
                                logTiles("skip stage=getStockTiles reason=result_not_string result="
                                        + (raw == null ? "null" : raw.getClass().getName()));
                                return;
                            }
                            List<String> original = CustomTiles.split(stock);
                            List<String> merged = CustomTiles.mergeEnabled(original, enabledKeys);
                            int added = merged.size() - original.size();
                            if (!original.equals(merged)) {
                                param.setResult(String.join(",", merged));
                                logTiles("added stage=getStockTiles keys=" + enabledKeys + " count=" + added);
                            }
                            logTiles("query stage=getStockTiles enabled=" + enabledKeys + " original=" + original.size()
                                    + " added=" + Math.max(0, added) + " final=" + merged.size());
                        } catch (Throwable t) {
                            logTiles("error stage=getStockTiles exception=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        boolean specsHooked = ModuleHelper.findAndHookMethodSilently(
                "com.android.systemui.qs.pipeline.domain.adapter.MiuiQSHostAdapter", loader,
                "getSpecs", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        if (enabledKeys.isEmpty()) return;
                        try {
                            Object raw = param.getResult();
                            if (!(raw instanceof List<?> original)) return;
                            ArrayList<Object> merged = new ArrayList<>(original);
                            int added = 0;
                            for (String key : enabledKeys) {
                                if (!merged.contains(key)) {
                                    merged.add(key);
                                    added++;
                                }
                            }
                            if (added > 0) {
                                param.setResult(merged);
                                logTiles("added stage=getSpecs keys=" + enabledKeys + " count=" + added
                                        + " original=" + original.size() + " final=" + merged.size());
                            }
                        } catch (Throwable t) {
                            logTiles("error stage=getSpecs exception=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logTiles("hook MiuiQSHostAdapter.getTiles=" + getTilesHooked + " getStockTiles=" + stockHooked
                + " getSpecs=" + specsHooked);
        Class<?> ResourceIconClass = findClass("com.android.systemui.qs.tileimpl.QSTileImpl$ResourceIcon", lpparam.getClassLoader());
        boolean factoryHooked = ModuleHelper.findAndHookMethodSilently("com.android.systemui.qs.tileimpl.MiuiQSFactory", loader, "createTile", String.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String tileName = (String) param.getArgs()[0];
                if (tileName != null && enabledKeys.contains(tileName)) {
                    try {
                        Object provider = XposedHelpers.getObjectField(param.getThisObject(), "nfcTileProvider");
                        Object tile = XposedHelpers.callMethod(provider, "get");
                        if (tile == null) {
                            logTiles("skip stage=factory key=" + tileName + " reason=provider_returned_null");
                            return;
                        }
                        XposedHelpers.setAdditionalInstanceField(tile, "customName", tileName);
                        XposedHelpers.callMethod(tile, "handleInitialize");
                        XposedHelpers.callMethod(tile, "handleStale");
                        XposedHelpers.callMethod(tile, "setTileSpec", tileName);
                        param.returnAndSkip(tile);
                        logTiles("factory created key=" + tileName + " tile=" + tile.getClass().getName()
                                + " factory=" + param.getThisObject().getClass().getName());
                    } catch (Throwable t) {
                        logTiles("skip stage=factory key=" + tileName + " reason=create_throw exception="
                                + t.getClass().getName() + ":" + t.getMessage());
                    }
                }
            }
        });
        logTiles("hook MiuiQSFactory.createTile=" + factoryHooked + " resourceOverride=false activeAt="
                + "MiuiQSHostAdapter.getTiles");
        String NfcTileCls = "com.android.systemui.qs.tiles.MiuiNfcTile";
        ModuleHelper.findAndHookMethod(NfcTileCls, lpparam.getClassLoader(), "isAvailable", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String tileName = (String) XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "customName");
                if (tileName != null) {
                    if ("custom_5G".equals(tileName)) {
                        param.returnAndSkip(enable5G);
                    }
                    else if ("custom_FPS".equals(tileName)) {
                        param.returnAndSkip(enableFps);
                    }
                    else if ("custom_floatingtime".equals(tileName)) {
                        param.returnAndSkip(enableFloatingTime);
                    }
                    else {
                        param.returnAndSkip(false);
                    }
                }
            }
        });
        ModuleHelper.findAndHookMethod(NfcTileCls, lpparam.getClassLoader(), "getTileLabel", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String tileName = (String) XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "customName");
                if (tileName != null) {
                    Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                    Resources modRes = ModuleHelper.getModuleRes(mContext);
                    if ("custom_5G".equals(tileName)) {
                        param.returnAndSkip(modRes.getString(R.string.qs_toggle_5g));
                    }
                    else if ("custom_FPS".equals(tileName)) {
                        param.returnAndSkip(modRes.getString(R.string.qs_toggle_fps));
                    }
                    else if ("custom_floatingtime".equals(tileName)) {
                        param.returnAndSkip(modRes.getString(R.string.qs_toggle_floatingtime));
                    }
                }
            }
        });
        ModuleHelper.findAndHookMethod(NfcTileCls, lpparam.getClassLoader(), "handleSetListening", boolean.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String tileName = (String) XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "customName");
                if (tileName != null) {
                    if (Boolean.TRUE.equals(param.getArgs()[0])
                            && XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "tileListener") != null) {
                        param.returnAndSkip(null);
                        return;
                    }
                    if ("custom_5G".equals(tileName)) {
                        Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                        boolean mListening = (boolean) param.getArgs()[0];
                        if (mListening) {
                            ContentObserver contentObserver = new ContentObserver(new Handler(mContext.getMainLooper())) {
                                @Override
                                public void onChange(boolean z) {
                                    XposedHelpers.callMethod(param.getThisObject(), "refreshState");
                                }
                            };
                            mContext.getContentResolver().registerContentObserver(Settings.Global.getUriFor("fiveg_user_enable"), false, contentObserver);
                            mContext.getContentResolver().registerContentObserver(Settings.Global.getUriFor("dual_nr_enabled"), false, contentObserver);
                            XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "tileListener", contentObserver);
                        }
                        else {
                            ContentObserver contentObserver = (ContentObserver) XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "tileListener");
                            if (contentObserver != null) {
                                mContext.getContentResolver().unregisterContentObserver(contentObserver);
                                XposedHelpers.removeAdditionalInstanceField(param.getThisObject(), "tileListener");
                            }
                        }
                    }
                    else if ("custom_FPS".equals(tileName)) {
                        if (Boolean.TRUE.equals(param.getArgs()[0])) {
                            XposedHelpers.callMethod(param.getThisObject(), "refreshState");
                        }
                    }
                    else if ("custom_floatingtime".equals(tileName)) {
                        Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                        boolean mListening = (boolean) param.getArgs()[0];
                        if (mListening) {
                            ContentObserver contentObserver = new ContentObserver(new Handler(mContext.getMainLooper())) {
                                @Override
                                public void onChange(boolean z) {
                                    XposedHelpers.callMethod(param.getThisObject(), "refreshState");
                                }
                            };
                            mContext.getContentResolver().registerContentObserver(Settings.System.getUriFor("miui_time_floating_window"), false, contentObserver);
                            XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "tileListener", contentObserver);
                        }
                        else {
                            ContentObserver contentObserver = (ContentObserver) XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "tileListener");
                            if (contentObserver != null) {
                                mContext.getContentResolver().unregisterContentObserver(contentObserver);
                                XposedHelpers.removeAdditionalInstanceField(param.getThisObject(), "tileListener");
                            }
                        }
                    }

                    param.returnAndSkip(null);
                }
            }
        });
        ModuleHelper.findAndHookMethod(NfcTileCls, lpparam.getClassLoader(), "handleShowStateMessage", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String tileName = (String) XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "customName");
                if (tileName != null) {
                    param.returnAndSkip(null);
                }
            }
        });
        ModuleHelper.findAndHookMethod(NfcTileCls, lpparam.getClassLoader(), "getLongClickIntent", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String tileName = (String) XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "customName");
                if (tileName != null) {
                    if ("custom_5G".equals(tileName)) {
                        Intent intent = new Intent(Intent.ACTION_MAIN);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                        intent.setComponent(new ComponentName("com.android.phone", "com.android.phone.settings.MiuiFiveGNetworkSetting"));
                        param.returnAndSkip(intent);
                    }
                    else {
                        param.returnAndSkip(null);
                    }
                }
            }
        });
        ModuleHelper.hookAllMethods(NfcTileCls, lpparam.getClassLoader(), "handleClick", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String tileName = (String) XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "customName");
                if (tileName != null) {
                    if ("custom_5G".equals(tileName)) {
                        TelephonyManager manager = TelephonyManager.getDefault();
                        manager.setUserFiveGEnabled(!manager.isUserFiveGEnabled());
                    }
                    else if ("custom_FPS".equals(tileName)) {
                        if (enableFps) RefreshOverlay.toggle();
                        XposedHelpers.callMethod(param.getThisObject(), "refreshState");
                    }
                    else if ("custom_floatingtime".equals(tileName)) {
                        Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                        boolean isEnable = CustomTiles.timeVisible((String) XposedHelpers.callStaticMethod(Settings.System.class, "getStringForUser",
                                mContext.getContentResolver(), "miui_time_floating_window", -2));
                        XposedHelpers.callStaticMethod(Settings.System.class, "putIntForUser", mContext.getContentResolver(), "miui_time_floating_window", isEnable ? 0 : 1, -2);
                    }
                    param.returnAndSkip(null);
                }
            }
        });

        ArrayMap<String, Integer> tileOnResMap =  new ArrayMap<String, Integer>();
        ArrayMap<String, Integer> tileOffResMap =  new ArrayMap<String, Integer>();
        if (enable5G) {
            tileOnResMap.put("custom_5G", MainModule.resHooks.addFakeResource("ic_qs_m5g_on", R.drawable.ic_qs_5g_on, "drawable"));
            tileOffResMap.put("custom_5G", MainModule.resHooks.addFakeResource("ic_qs_m5g_off", R.drawable.ic_qs_5g_off, "drawable"));
        }
        if (enableFps) {
            tileOnResMap.put("custom_FPS", MainModule.resHooks.addFakeResource("ic_qs_mfps_on", R.drawable.ic_qs_fps_on, "drawable"));
            tileOffResMap.put("custom_FPS", MainModule.resHooks.addFakeResource("ic_qs_mfps_off", R.drawable.ic_qs_fps_off, "drawable"));
        }
        if (enableFloatingTime) {
            tileOnResMap.put("custom_floatingtime", MainModule.resHooks.addFakeResource("ic_qs_mfloatingtime_on", R.drawable.ic_qs_second_off, "drawable"));
            tileOffResMap.put("custom_floatingtime", MainModule.resHooks.addFakeResource("ic_qs_mfloatingtime_off", R.drawable.ic_qs_second_on, "drawable"));
        }
        ModuleHelper.hookAllMethods(NfcTileCls, lpparam.getClassLoader(), "handleUpdateState", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String tileName = (String) XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "customName");
                if (tileName != null) {
                    boolean isEnable = false;
                    boolean available = true;
                    if ("custom_5G".equals(tileName)) {
                        TelephonyManager manager = TelephonyManager.getDefault();
                        isEnable = manager.isUserFiveGEnabled();
                    }
                    else if ("custom_FPS".equals(tileName)) {
                        Boolean actual = enableFps ? RefreshOverlay.read() : null;
                        available = actual != null;
                        isEnable = Boolean.TRUE.equals(actual);
                    }
                    else if ("custom_floatingtime".equals(tileName)) {
                        Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                        isEnable = CustomTiles.timeVisible((String) XposedHelpers.callStaticMethod(Settings.System.class, "getStringForUser",
                                mContext.getContentResolver(), "miui_time_floating_window", -2));
                    }
                    if (tileName.startsWith("custom_")) {
                        Object booleanState = param.getArgs()[0];
                        XposedHelpers.setObjectField(booleanState, "value", isEnable);
                        int tileState = !available ? 0 : (isEnable ? 2 : 1);
                        XposedHelpers.setObjectField(booleanState, "state", tileState);
                        String tileLabel = (String) XposedHelpers.callMethod(param.getThisObject(), "getTileLabel");
                        XposedHelpers.setObjectField(booleanState, "label", tileLabel);
                        XposedHelpers.setObjectField(booleanState, "contentDescription", tileLabel);
                        XposedHelpers.setObjectField(booleanState, "expandedAccessibilityClassName", Switch.class.getName());
                        Object mIcon = XposedHelpers.callStaticMethod(ResourceIconClass, "get", isEnable ? tileOnResMap.get(tileName) : tileOffResMap.get(tileName));
                        XposedHelpers.setObjectField(booleanState, "icon", mIcon);
                    }
                    param.returnAndSkip(null);
                }
            }
        });
    }

    public static void DualRowsStatusbarHook(PackageReadyParam lpparam) {
        boolean nativeSpeedAtSecondRow = !MainModule.mPrefs.getBoolean("system_netspeed_independent")
                && MainModule.mPrefs.getBoolean("system_statusbar_netspeed_atsecondrow");
        Set<View> speedViews = Collections.newSetFromMap(new WeakHashMap<>());
        if (nativeSpeedAtSecondRow) {
            ModuleHelper.hookAllMethodsSilently("com.android.systemui.statusbar.phone.ui.StatusBarIconControllerImpl",
                    lpparam.getClassLoader(), "setNetworkSpeedIcon", new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            Object state = param.getArgs()[0];
                            if (state == null) return;
                            for (View view : new ArrayList<>(speedViews)) {
                                XposedHelpers.callMethod(view, "setBlocked", false);
                                XposedHelpers.callMethod(view, "setNetworkSpeed",
                                        XposedHelpers.getObjectField(state, "networkSpeedNumber"),
                                        XposedHelpers.getObjectField(state, "networkSpeedUnit"));
                                XposedHelpers.callMethod(view, "setVisibilityByController",
                                        XposedHelpers.getBooleanField(state, "visible"));
                            }
                        }
                    });
        }
        String statusBarClass = "com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView";
        ModuleHelper.findAndHookMethod(statusBarClass, lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (!(param.getThisObject() instanceof View bar)
                        || XposedHelpers.getAdditionalInstanceField(bar, "nuwaDualRows") != null
                        || !(findStatusBarView(bar, "phone_status_bar_left_container") instanceof LinearLayout left)
                        || !(findStatusBarView(bar, "system_icon_area") instanceof ViewGroup right)
                        || !(right.getParent() instanceof LinearLayout contents)
                        || !(right.getLayoutParams() instanceof LinearLayout.LayoutParams rightParams)) return;
                View clock = findStatusBarView(left, "clock");
                View drip = findStatusBarView(left, "notification_icon_area");
                View full = findStatusBarView(bar, "fullscreen_notification_icon_area");
                if (clock == null || drip == null || full == null || !(full.getParent() instanceof ViewGroup fullParent)
                        || drip.getParent() != left) return;

                Context context = bar.getContext();
                boolean span = MainModule.mPrefs.getBoolean("system_statusbar_dualrows_clock_span2rows");
                LinearLayout firstLeft = new LinearLayout(context);
                firstLeft.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                firstLeft.setTag("mStatusBarLeftContainer");
                LinearLayout secondLeft = new LinearLayout(context);
                secondLeft.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                boolean padding = MainModule.mPrefs.getBoolean("system_statusbar_dualrows_firstrow_horizmargin");
                if (padding) {
                    firstLeft.setPaddingRelative((int) Helpers.dp2px(MainModule.mPrefs
                            .getInt("system_statusbar_dualrows_firstrow_horizmargin_left", 0)), 0, 0, 0);
                }
                left.removeView(drip);
                int oldFullPosition = fullParent.indexOfChild(full);
                ViewGroup.LayoutParams oldFullParams = full.getLayoutParams();
                fullParent.removeView(full);
                if (XposedHelpers.findFieldIfExists(fullParent.getClass(), "mNotificationIcons") != null) {
                    FrameLayout placeholder = new FrameLayout(context);
                    placeholder.setVisibility(View.GONE);
                    fullParent.addView(placeholder, oldFullPosition, oldFullParams);
                    XposedHelpers.setObjectField(fullParent, "mNotificationIcons", placeholder);
                }
                secondLeft.addView(drip, new LinearLayout.LayoutParams(-2, -1));
                secondLeft.addView(full, new LinearLayout.LayoutParams(-2, -1));
                while (left.getChildCount() > 0) {
                    View child = left.getChildAt(0);
                    ViewGroup.LayoutParams params = child.getLayoutParams();
                    left.removeViewAt(0);
                    if (!span || child != clock) firstLeft.addView(child, params);
                }
                LinearLayout leftRows = span ? new LinearLayout(context) : left;
                leftRows.setOrientation(LinearLayout.VERTICAL);
                leftRows.setClipChildren(false);
                leftRows.addView(firstLeft, new LinearLayout.LayoutParams(-1, 0, 1));
                leftRows.addView(secondLeft, new LinearLayout.LayoutParams(-1, 0, 1));
                if (span) {
                    left.setOrientation(LinearLayout.HORIZONTAL);
                    left.setGravity(Gravity.CENTER_VERTICAL);
                    left.addView(clock, new LinearLayout.LayoutParams(-2, -1));
                    left.addView(leftRows, new LinearLayout.LayoutParams(0, -1, 1));
                }

                int index = contents.indexOfChild(right);
                contents.removeView(right);
                LinearLayout rightRows = new LinearLayout(context);
                rightRows.setOrientation(LinearLayout.VERTICAL);
                rightRows.setGravity(Gravity.END);
                rightRows.setClipChildren(false);
                contents.addView(rightRows, index, new LinearLayout.LayoutParams(rightParams));
                rightRows.addView(right, new LinearLayout.LayoutParams(-1, 0, 1));
                if (padding) {
                    right.setPaddingRelative(right.getPaddingStart(), right.getPaddingTop(),
                            (int) Helpers.dp2px(MainModule.mPrefs.getInt("system_statusbar_dualrows_firstrow_horizmargin_right", 0)),
                            right.getPaddingBottom());
                }
                LinearLayout secondRight = new LinearLayout(context);
                secondRight.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                rightRows.addView(secondRight, new LinearLayout.LayoutParams(-1, 0, 1));
                if (MainModule.mPrefs.getBoolean("system_statusbar_batterytempandcurrent")
                        && MainModule.mPrefs.getBoolean("system_statusbar_batterytempandcurrent_atright")) {
                    addTelemetryText(secondRight, secondRight.getChildCount(), true);
                }
                if (MainModule.mPrefs.getBoolean("system_statusbar_showdevicetemperature")
                        && MainModule.mPrefs.getBoolean("system_statusbar_showdevicetemperature_atright")) {
                    addTelemetryText(secondRight, secondRight.getChildCount(), false);
                }
                if (nativeSpeedAtSecondRow) {
                    int layout = bar.getResources().getIdentifier("network_speed", "layout", "com.android.systemui");
                    if (layout != 0) {
                        View speed = LayoutInflater.from(context).inflate(layout, secondRight, false);
                        secondRight.addView(speed, 0);
                        speed.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                            @Override
                            public void onViewAttachedToWindow(View view) {
                                speedViews.add(view);
                            }

                            @Override
                            public void onViewDetachedFromWindow(View view) {
                                speedViews.remove(view);
                            }
                        });
                    }
                }
                XposedHelpers.setObjectField(bar, "mSystemIconArea", rightRows);
                XposedHelpers.setAdditionalInstanceField(bar, "nuwaDualRows", rightRows);
                XposedHelpers.log("Nuwa dual-row status bar attached");
            }
        });
        ModuleHelper.hookAllMethodsSilently(statusBarClass, lpparam.getClassLoader(), "updateCutoutLocation", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (!(param.getThisObject() instanceof View bar)
                        || !(XposedHelpers.getAdditionalInstanceField(bar, "nuwaDualRows") instanceof View right)
                        || findStatusBarView(bar, "phone_status_bar_left_container") == null
                        || XposedHelpers.getIntField(bar, "mCurrentStatusBarType") != 0) return;
                int leftWidth = Math.max(1, Math.min(9, MainModule.mPrefs.getInt("system_statusbar_dualrows_left_ratio", 4)));
                findStatusBarView(bar, "phone_status_bar_left_container")
                        .setLayoutParams(new LinearLayout.LayoutParams(0, -1, leftWidth));
                right.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 10 - leftWidth));
            }
        });
    }

    private static void initDigitalSignalView(Context mContext, TextView digitalTextView) {
        Resources res = mContext.getResources();
        int styleId = res.getIdentifier("TextAppearance.StatusBar.Clock", "style", "com.android.systemui");
        digitalTextView.setTextAppearance(styleId);
        String subKey = "mobile_digital_signal";
        float fontSize = MainModule.mPrefs.getInt("system_statusbar_" + subKey + "_fontsize", 26) * 0.5f;
        if (MainModule.mPrefs.getBoolean("system_statusbar_" + subKey + "_in2rows")) {
            digitalTextView.setMaxLines(2);
            digitalTextView.setLineSpacing(0, fontSize > 8.5f ? 0.85f : 0.9f);
        }
        digitalTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, fontSize);
        if (MainModule.mPrefs.getBoolean("system_statusbar_" + subKey + "_bold")) {
            digitalTextView.setTypeface(Typeface.DEFAULT_BOLD);
        }
        int leftMargin = MainModule.mPrefs.getInt("system_statusbar_" + subKey + "_leftmargin", 8);
        leftMargin = (int)Helpers.dp2px(leftMargin * 0.5f);
        int rightMargin = MainModule.mPrefs.getInt("system_statusbar_" + subKey + "_rightmargin", 8);
        rightMargin = (int)Helpers.dp2px(rightMargin * 0.5f);
        int topMargin = 0;
        int verticalOffset = MainModule.mPrefs.getInt("system_statusbar_" + subKey + "_verticaloffset", 8);
        if (verticalOffset != 8) {
            topMargin = (int)Helpers.dp2px((verticalOffset - 8) * 0.5f);
        }
        digitalTextView.setPaddingRelative(leftMargin, topMargin, rightMargin, 0);
        int align = MainModule.mPrefs.getStringAsInt("system_statusbar_" + subKey + "_align", 1);
        if (align == 2) {
            digitalTextView.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);
        }
        else if (align == 3) {
            digitalTextView.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        }
        else if (align == 4) {
            digitalTextView.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_END);
        }
    }

    public static void StatusBarDigitalSignalHook(PackageReadyParam lpparam) {
        SparseIntArray signalLevelMap = new SparseIntArray();
        Class<?> MobileStatusTrackerClass = findClass("com.android.systemui.statusbar.mobile.MobileStatusTracker", lpparam.getClassLoader());
        Field mCallback = XposedHelpers.findField(MobileStatusTrackerClass, "mCallback");
        ModuleHelper.findAndHookMethod(mCallback.getType(), "onMobileStatusChanged", boolean.class, "com.android.systemui.statusbar.mobile.MobileStatusTracker$MobileStatus", new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                Object mobileStatus = param.getArgs()[1];
                Object mobileSignalController = XposedHelpers.getSurroundingThis(param.getThisObject());
                SubscriptionInfo subscriptionInfo = (SubscriptionInfo) XposedHelpers.getObjectField(mobileSignalController, "mSubscriptionInfo");
                int sid = subscriptionInfo.getSubscriptionId();
                Object signalStrength = XposedHelpers.getObjectField(mobileStatus, "signalStrength");
                if (signalStrength != null) {
                    int dbm = (int) XposedHelpers.callMethod(signalStrength, "getDbm");
                    signalLevelMap.put(sid, dbm);
                }
            }
        });
        MethodHook stateUpdateHook = new MethodHook() {
            boolean initAction = false;
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if ("updateState".equals(param.getMember().getName())) {
                    return;
                }
                Object mState = XposedHelpers.getObjectField(param.getThisObject(), "mState");
                initAction = mState == null;
            }
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                boolean updateStateMethod = "updateState".equals(param.getMember().getName());
                View mMobile = (View) XposedHelpers.getObjectField(param.getThisObject(), "mMobile");
                FrameLayout signalImageContainer = (FrameLayout) mMobile.getParent();
                if (initAction) {
                    TextView digitalView = new TextView(signalImageContainer.getContext());
                    initDigitalSignalView(signalImageContainer.getContext(), digitalView);
                    signalImageContainer.addView(digitalView);
                    digitalView.setTag("digitalSignalView");
                    mMobile.setVisibility(View.GONE);
                }
                if (updateStateMethod || initAction) {
                    Object mobileIconState = param.getArgs()[0];
                    boolean visible = XposedHelpers.getBooleanField(mobileIconState, "visible");
                    if (!visible) return;
                    boolean airplane = XposedHelpers.getBooleanField(mobileIconState, "airplane");
                    if (airplane) return;
                    boolean dualRows = MainModule.mPrefs.getBoolean("system_statusbar_mobile_digital_signal_in2rows");
                    int subId = (int) XposedHelpers.getObjectField(mobileIconState, "subId");
                    TextView digitalView = signalImageContainer.findViewWithTag("digitalSignalView");
                    boolean hideUnit = MainModule.mPrefs.getBoolean("system_statusbar_mobile_digital_signal_hideunit");
                    if (dualRows) {
                        int slotId = SubscriptionManager.getSlotIndex(subId);
                        if (slotId == 0) {
                            int subSubId = SubscriptionManager.getSubscriptionId(1);
                            digitalView.setText(signalLevelMap.get(subId) + (hideUnit ? "" : "dBm")
                                + "\n" + signalLevelMap.get(subSubId) + (hideUnit ? "" : "dBm")
                            );
                        }
                    }
                    else {
                        digitalView.setText(signalLevelMap.get(subId) + (hideUnit ? "" : "dBm"));
                    }
                }
                if (!updateStateMethod) {
                    initAction = false;
                }
            }
        };
        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.StatusBarMobileView", lpparam.getClassLoader(), "applyMobileState", stateUpdateHook);
        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.StatusBarMobileView", lpparam.getClassLoader(), "updateState", stateUpdateHook);
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.StatusBarMobileView", lpparam.getClassLoader(), "applyDarknessInternal", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                TextView mMobileTypeSingle = (TextView) XposedHelpers.getObjectField(param.getThisObject(), "mMobileTypeSingle");
                TextView digitalView = ((LinearLayout) param.getThisObject()).findViewWithTag("digitalSignalView");
                if (digitalView != null) {
                    digitalView.setTextColor(mMobileTypeSingle.getCurrentTextColor());
                }
            }
        });
        boolean dualRows = MainModule.mPrefs.getBoolean("system_statusbar_mobile_digital_signal_in2rows");
        if (dualRows) {
            ModuleHelper.hookAllMethods("com.android.systemui.statusbar.phone.StatusBarIconControllerImpl", lpparam.getClassLoader(), "setMobileIcons", new MethodHook() {
                private boolean isHooked = false;
                @Override
                protected void before(final MethodHookParam param) throws Throwable {
                    if (!isHooked) {
                        isHooked = true;
                    }
                    List<?> iconStates = (List<?>) param.getArgs()[1];
                    if (iconStates.size() == 2) {
                        Object iconState0 = iconStates.get(0);
                        Object iconState1 = iconStates.get(1);
                        Object mainIconState, subIconState;
                        int subId = (int) XposedHelpers.getObjectField(iconState0, "subId");
                        int slotId = SubscriptionManager.getSlotIndex(subId);
                        if (slotId == 0) {
                            mainIconState = iconState0;
                            subIconState = iconState1;
                        }
                        else {
                            mainIconState = iconState1;
                            subIconState = iconState0;
                        }
                        XposedHelpers.setObjectField(subIconState, "visible", false);
                        boolean subDataConnected = (boolean) XposedHelpers.getObjectField(subIconState, "dataConnected");
                        if (subDataConnected) {
                            String[] syncFields = { "showName", "activityIn", "activityOut", "dataConnected" };
                            for (String field : syncFields) {
                                XposedHelpers.setObjectField(mainIconState, field, XposedHelpers.getObjectField(subIconState, field));
                            }
                        }
                        param.getArgs()[1] = iconStates;
                    }
                }
            });
        }
    }

    static void onMobileIconDarkChanged(PackageReadyParam lpparam) {
        Class<?> DarkIconDispatcher = findClass("com.android.systemui.plugins.DarkIconDispatcher", lpparam.getClassLoader());
        Method isInAreas = null;
        Method getTint = null;
        try {
            isInAreas = DarkIconDispatcher.getMethod("isInAreas", Collection.class, View.class);
            getTint = DarkIconDispatcher.getMethod("getTint", Collection.class, View.class, int.class);
        }
        catch (Throwable e) {
            XposedHelpers.log("DarkIconDispatcher.isInArea not found");
        }
        if (isInAreas == null || getTint == null) return;
        final Method isInAreasFinal = isInAreas;
        final Method getTintFinal = getTint;
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.pipeline.shared.ui.view.ModernStatusBarView", lpparam.getClassLoader(), "onDarkChanged", ArrayList.class, float.class, int.class, int.class, int.class, boolean.class, new MethodHook() {
            int mobileTypeId = -1;
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                String slot = (String) XposedHelpers.getObjectField(param.getThisObject(), "slot");
                if ("mobile".equals(slot)) {
                    float mDarkIntensity = (float) param.getArgs()[1];
                    int mLightColor = (int) param.getArgs()[3];
                    int mDarkColor = (int) param.getArgs()[4];
                    int mTint = (int) param.getArgs()[2];
                    boolean mUseTint = (boolean) param.getArgs()[5];
                    ViewGroup mobileView = (ViewGroup) param.getThisObject();
                    if (mobileTypeId < 1) {
                        mobileTypeId = mobileView.getResources().getIdentifier("mobile_type_single", "id", "com.android.systemui");
                    }
                    TextView mMobileTypeSingle = mobileView.findViewById(mobileTypeId);
                    if (mUseTint) {
                        mMobileTypeSingle.setTextColor((int) getTintFinal.invoke(null, param.getArgs()[0], mMobileTypeSingle, mTint));
                    }
                    else {
                        boolean inArea = (boolean) isInAreasFinal.invoke(null, param.getArgs()[0], mMobileTypeSingle);
                        float f = mDarkIntensity;
                        if (!inArea) {
                            f = 0.0f;
                        }
                        mMobileTypeSingle.setTextColor(f > 0.0f ? mDarkColor : mLightColor);
                    }
                }
            }
        });
    }

    public static void StatusBarIconsPositionAdjustHook(PackageReadyParam lpparam, boolean moveLeft) {
        PrefMap<String, Object> mPrefs = MainModule.mPrefs;
        boolean dualRows = mPrefs.getBoolean("system_statusbar_dualrows");
        boolean swapWifiSignal = mPrefs.getBoolean("system_statusbaricons_swap_wifi_mobile");
        boolean moveSignalLeft = mPrefs.getBoolean("system_statusbaricons_wifi_mobile_atleft");
        boolean netspeedAtRow2 = dualRows && !mPrefs.getBoolean("system_netspeed_independent") && mPrefs.getBoolean("system_statusbar_netspeed_atsecondrow");

        HashSet<String> leftIcons = new HashSet<String>();
        if (!netspeedAtRow2 && !mPrefs.getBoolean("system_netspeed_independent")
                && mPrefs.getBoolean("system_statusbar_netspeed_atleft")) {
            leftIcons.add("network_speed");
        }
        if (mPrefs.getBoolean("system_statusbar_gps_atleft")) {
            leftIcons.add("location");
        }
        if (mPrefs.getBoolean("system_statusbar_alarm_atleft")) {
            leftIcons.add("alarm_clock");
        }
        if (mPrefs.getBoolean("system_statusbar_sound_atleft")) {
            leftIcons.add("volume");
        }
        if (mPrefs.getBoolean("system_statusbar_dnd_atleft")) {
            leftIcons.add("zen");
        }

        List<String> signalRelatedIcons;
        if (!swapWifiSignal) {
            signalRelatedIcons = List.of("no_sim", "hd", "mobile", "demo_mobile", "airplane", "hotspot", "wifi", "demo_wifi");
        }
        else {
            signalRelatedIcons = List.of("hotspot", "wifi", "demo_wifi", "no_sim", "hd", "mobile", "demo_mobile", "airplane");
        }
        if (moveSignalLeft) {
            leftIcons.addAll(signalRelatedIcons);
        }
        ArrayList<String> leftBlockList = new ArrayList<String>();
        ArrayList<String> keyguardRightBlockList = new ArrayList<String>();
        ModuleHelper.findAndHookConstructor("com.android.systemui.statusbar.phone.ui.StatusBarIconList", lpparam.getClassLoader(), String[].class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                ArrayList<String> allStatusIcons = new ArrayList<String>(Arrays.asList((String[]) param.getArgs()[0]));
                Class<?> MiuiIconManagerUtils = findClass("com.android.systemui.statusbar.phone.MiuiIconManagerUtils", lpparam.getClassLoader());
                ArrayList<String> rightBlockList = (ArrayList<String>) ModuleHelper.getStaticObjectFieldSilently(MiuiIconManagerUtils, "RIGHT_BLOCK_LIST");
                if (netspeedAtRow2) {
                    rightBlockList.add("network_speed");
                }
                if (mPrefs.getBoolean("system_statusbar_alarm_atright")) {
                    rightBlockList.remove("alarm_clock");
                }
                if (mPrefs.getBoolean("system_statusbar_btbattery_atright")) {
                    rightBlockList.remove("bluetooth_handsfree_battery");
                }
                if (mPrefs.getBoolean("system_statusbar_nfc_atright")) {
                    rightBlockList.remove("nfc");
                }
                if (mPrefs.getBoolean("system_statusbar_headset_atright")) {
                    rightBlockList.remove("headset");
                }
                if (moveLeft) {
                    keyguardRightBlockList.addAll(rightBlockList);
                    for (String slotName : allStatusIcons) {
                        if (leftIcons.contains(slotName)) {
                            rightBlockList.add(slotName);
                        }
                        else {
                            leftBlockList.add(slotName);
                        }
                    }
                }
                XposedHelpers.setStaticObjectField(MiuiIconManagerUtils, "RIGHT_BLOCK_LIST", rightBlockList);
                if (swapWifiSignal) {
                    ArrayList<String> realSignalIcons = new ArrayList<String>();
                    for (String slotName : signalRelatedIcons) {
                        if (allStatusIcons.contains(slotName)) {
                            realSignalIcons.add(slotName);
                        }
                    }
                    allStatusIcons.removeAll(signalRelatedIcons);
                    allStatusIcons.addAll(realSignalIcons);
                    param.getArgs()[0] = allStatusIcons.toArray(new String[0]);
                }
            }
        });

        if (moveLeft) {
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView", lpparam.getClassLoader(), "onAttachedToWindow", new MethodHook() {
                @Override
                protected void after(final MethodHookParam param) throws Throwable {
                    FrameLayout mStatusBar = (FrameLayout) param.getThisObject();
                    LinearLayout leftContainer;
                    Class<?> IconsContainer = findClass("com.android.systemui.statusbar.views.MiuiStatusIconContainer", lpparam.getClassLoader());
                    LinearLayout iconContainer = (LinearLayout) XposedHelpers.newInstance(IconsContainer, mStatusBar.getContext());
                    iconContainer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                    iconContainer.setTag("leftIconsContainer");
                    if (dualRows) {
                        leftContainer = mStatusBar.findViewWithTag("mStatusBarLeftContainer");
                        leftContainer.addView(iconContainer);
                    }
                    else {
                        View leftNotifyContainer = (View) XposedHelpers.getObjectField(mStatusBar, "mDripStatusBarNotificationIconArea");
                        leftContainer = (LinearLayout) leftNotifyContainer.getParent();
                        leftContainer.addView(iconContainer, leftContainer.indexOfChild(leftNotifyContainer));
                    }
                    Object miuiIconManagerFactory = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.android.systemui.statusbar.phone.MiuiIconManagerFactory");

                    Class<?> DarkIconManager = findClass("com.android.systemui.statusbar.phone.ui.DarkIconManager", lpparam.getClassLoader());
                    Object mDarkIconManager = XposedHelpers.newInstance(DarkIconManager,
                        iconContainer,
                        XposedHelpers.getObjectField(miuiIconManagerFactory, "mWifiUiAdapter"),
                        XposedHelpers.getObjectField(miuiIconManagerFactory, "mMobileUiAdapter"),
                        XposedHelpers.getObjectField(miuiIconManagerFactory, "mMobileContextProvider"),
                        XposedHelpers.getObjectField(miuiIconManagerFactory, "mDarkIconDispatcher")
                    );

                    Object iconController = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.android.systemui.statusbar.phone.ui.StatusBarIconController");
                    XposedHelpers.callMethod(iconController, "addIconGroup", mDarkIconManager);
                    XposedHelpers.callMethod(iconContainer, "setIgnoredSlots", leftBlockList);
                }
            });

            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiCollapsedStatusBarFragment", lpparam.getClassLoader(), "updateStatusBarVisibilities", boolean.class, new MethodHook() {
                private int lastShowLeftIcons = -1;
                @Override
                protected void after(final MethodHookParam param) throws Throwable {
                    boolean mLastIsFocusedNotifPromptViewShowing = XposedHelpers.getBooleanField(param.getThisObject(), "mLastIsFocusedNotifPromptViewShowing");
                    boolean mIsShowNotifPromptView = XposedHelpers.getBooleanField(param.getThisObject(), "mIsShowNotifPromptView");
                    Object mLastModifiedVisibility = XposedHelpers.getObjectField(param.getThisObject(), "mLastModifiedVisibility");
                    boolean showSystemInfo = XposedHelpers.getBooleanField(mLastModifiedVisibility, "showSystemInfo");
                    boolean showLeftIcons = showSystemInfo && (!mIsShowNotifPromptView || !mLastIsFocusedNotifPromptViewShowing);
                    int showFlag = showLeftIcons ? 1 : 0;
                    if (showFlag == lastShowLeftIcons) return;
                    lastShowLeftIcons = showFlag;
                    FrameLayout mStatusBar = (FrameLayout) XposedHelpers.getObjectField(param.getThisObject(), "mStatusBar");
                    View leftIconContainer = mStatusBar.findViewWithTag("leftIconsContainer");
                    if (leftIconContainer != null) {
                        leftIconContainer.setVisibility(showLeftIcons ? View.VISIBLE : View.INVISIBLE);
                    }
                }
            });

            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiKeyguardStatusBarView", lpparam.getClassLoader(), "miuiOnAttachedToWindow", new MethodHook() {
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    Object mTintedIconManager = XposedHelpers.getObjectField(param.getThisObject(), "mTintedIconManager");
                    ArrayList mBlockList = (ArrayList) XposedHelpers.getObjectField(mTintedIconManager, "mBlockList");
                    mBlockList.clear();
                    mBlockList.addAll(keyguardRightBlockList);
                    Object statusBarIconController = XposedHelpers.getObjectField(mTintedIconManager, "mController");
                    XposedHelpers.callMethod(statusBarIconController, "refreshIconGroup", mTintedIconManager);
                }
            });
        }
    }

    public static void StatusBarClockPositionHook(PackageReadyParam lpparam) {
        final int pos = MainModule.mPrefs.getStringAsInt("system_statusbar_clock_position", 1);
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                FrameLayout sbView = (FrameLayout) param.getThisObject();
                Context mContext = sbView.getContext();
                TextView mClockView = (TextView) XposedHelpers.getObjectField(param.getThisObject(), "mClock");
                LinearLayout leftIconsContainer = (LinearLayout) mClockView.getParent();
                leftIconsContainer.removeView(mClockView);
                View spaceView = (View) XposedHelpers.getObjectField(param.getThisObject(), "mCutoutSpace");
                LinearLayout mContentsContainer = (LinearLayout) spaceView.getParent();
                int spaceIndex = mContentsContainer.indexOfChild(spaceView);
                LinearLayout rightContainer = new LinearLayout(mContext);
                LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, -1, 1.0f);
                View mSystemIconArea = (View) XposedHelpers.getObjectField(param.getThisObject(), "mSystemIconArea");
                mContentsContainer.removeView(mSystemIconArea);
                mContentsContainer.addView(rightContainer, spaceIndex + 1, rightLp);
                rightContainer.addView(mSystemIconArea);

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT);
                if (pos == 2) {
                    lp.gravity = Gravity.CENTER;
                    mContentsContainer.addView(mClockView, spaceIndex, lp);
                }
                else {
                    rightContainer.addView(mClockView, lp);
                }
            }
        });
        MethodHook updateClockLayout = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                int mCurrentStatusBarType = (int) XposedHelpers.getObjectField(param.getThisObject(), "mCurrentStatusBarType");
                View mSystemIconArea = (View) XposedHelpers.getObjectField(param.getThisObject(), "mSystemIconArea");
                View mStatusBarLeftContainer = (View) XposedHelpers.getObjectField(param.getThisObject(), "mStatusBarLeftContainer");
                if (mCurrentStatusBarType == 0) {
                    LinearLayout.LayoutParams mSystemIconAreaLp = (LinearLayout.LayoutParams) mSystemIconArea.getLayoutParams();
                    mSystemIconAreaLp.width = 0;
                    mSystemIconAreaLp.weight = 1.0f;
                    if (pos == 2) {
                        LinearLayout rightContainer = (LinearLayout) mSystemIconArea.getParent();
                        View mDripStatusBarNotificationIconArea = (View) XposedHelpers.getObjectField(param.getThisObject(), "mDripStatusBarNotificationIconArea");
                        mDripStatusBarNotificationIconArea.setVisibility(View.VISIBLE);
                        LinearLayout.LayoutParams mStatusBarLeftContainerLp = (LinearLayout.LayoutParams) mStatusBarLeftContainer.getLayoutParams();
                        mStatusBarLeftContainerLp.width = 0;
                        mStatusBarLeftContainerLp.weight = 1.0f;
                        FrameLayout sbView = (FrameLayout) param.getThisObject();
                        int leftPadding = sbView.getPaddingStart();
                        int rightPadding = sbView.getPaddingEnd();
                        if (Math.abs(leftPadding - rightPadding) > 12) {
                            int topPadding = sbView.getPaddingTop();
                            int bottomPadding = sbView.getPaddingBottom();
                            mStatusBarLeftContainer.setPadding(leftPadding, 0, 0, 0);
                            rightContainer.setPadding(0, 0, rightPadding, 0);
                            sbView.setPadding(0, topPadding, 0, bottomPadding);
                            View focusedNotifView = sbView.findViewWithTag("focused_notif_view");
                            if (focusedNotifView == null) {
                                int focusedNotifViewResId = sbView.getResources().getIdentifier("focused_notif_view", "id", "com.android.systemui");
                                if (focusedNotifViewResId > 0) {
                                    focusedNotifView = sbView.findViewById(focusedNotifViewResId);
                                    focusedNotifView.setTag("focused_notif_view");
                                }
                            }
                            if (focusedNotifView != null) {
                                focusedNotifView.setPaddingRelative(leftPadding, focusedNotifView.getPaddingTop(), 0, 0);
                            }
                        }
                    }
                }
                else {
                    if (pos == 2) {
                        View mCutoutSpace = (View) XposedHelpers.getObjectField(param.getThisObject(), "mCutoutSpace");
                        mCutoutSpace.setVisibility(View.GONE);
                        mStatusBarLeftContainer.setPadding(0, 0, 0, 0);
                        LinearLayout rightContainer = (LinearLayout) mSystemIconArea.getParent();
                        rightContainer.setPadding(0, 0, 0, 0);
                    }
                }
            }
        };
        Object clockLayoutUnhooker = ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView", lpparam.getClassLoader(), "updateSafeInsets", updateClockLayout);
        if (clockLayoutUnhooker == null) {
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.PhoneStatusBarView", lpparam.getClassLoader(), "updateLayoutForCutout", updateClockLayout);
        }
        if (pos == 2) {
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView", lpparam.getClassLoader(), "updateNotificationIconAreaInnnerParent", new MethodHook() {
                private int originType = 0;
                @Override
                protected void before(final MethodHookParam param) throws Throwable {
                    int mCurrentStatusBarType = XposedHelpers.getIntField(param.getThisObject(), "mCurrentStatusBarType");
                    if (mCurrentStatusBarType == 0) {
                        XposedHelpers.setObjectField(param.getThisObject(), "mCurrentStatusBarType", 1);
                    }
                    originType = mCurrentStatusBarType;
                }
                @Override
                protected void after(final MethodHookParam param) throws Throwable {
                    XposedHelpers.setObjectField(param.getThisObject(), "mCurrentStatusBarType", originType);
                }
            });
        }
    }

    private static long measureTime = 0;
    private static long txBytesTotal = 0;
    private static long rxBytesTotal = 0;
    private static long txSpeed = 0;
    private static long rxSpeed = 0;

    private static Pair<Long, Long> getTrafficBytes() {
        long tx = -1L;
        long rx = -1L;

        try {
            for (Enumeration<NetworkInterface> list = NetworkInterface.getNetworkInterfaces(); list.hasMoreElements();) {
                NetworkInterface iface = list.nextElement();
                if (iface.isUp() && !iface.isVirtual() && !iface.isLoopback() && !iface.isPointToPoint() && !"".equals(iface.getName())) {
                    tx += TrafficStats.getTxBytes(iface.getName());
                    rx += TrafficStats.getRxBytes(iface.getName());
                }
            }
        } catch (Throwable t) {
            XposedHelpers.log(t);
            tx = TrafficStats.getTotalTxBytes();
            rx = TrafficStats.getTotalRxBytes();
        }

        return new Pair<Long, Long>(tx, rx);
    }

    @SuppressLint("DefaultLocale")
    private static String humanReadableByteCount(Context ctx, long bytes) {
        try {
            Resources modRes = ModuleHelper.getModuleRes(ctx);
            boolean hideSecUnit = MainModule.mPrefs.getBoolean("system_detailednetspeed_secunit");
            String unitSuffix = modRes.getString(R.string.Bs);
            if (hideSecUnit) {
                unitSuffix = "";
            }
            float f = (bytes) / 1024.0f;
            int expIndex = 0;
            if (f > 999.0f) {
                expIndex = 1;
                f /= 1024.0f;
            }
            char pre = modRes.getString(R.string.speedunits).charAt(expIndex);
            return (f < 100.0f ? String.format("%.1f", f) : String.format("%.0f", f)) + String.format("%s" + unitSuffix, pre);
        } catch (Throwable t) {
            XposedHelpers.log(t);
            return "";
        }
    }

    public static void DetailedNetSpeedHook(PackageReadyParam lpparam) {
        Class<?> NetworkSpeedController = findClassIfExists("com.android.systemui.statusbar.policy.NetworkSpeedController", lpparam.getClassLoader());
        if (NetworkSpeedController == null) {
            XposedHelpers.log("DetailedNetSpeedHook", "No NetworkSpeed view or controller");
            return;
        }

        Field mBgHandlerField = XposedHelpers.findField(NetworkSpeedController, "mBgHandler");
        ModuleHelper.findAndHookMethod(mBgHandlerField.getType(), "handleMessage", Message.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                Message message = (Message) param.getArgs()[0];
                if (message.what == 200001) {
                    Object thisObect = XposedHelpers.getSurroundingThis(param.getThisObject());
                    boolean isConnected = false;
                    Context mContext = (Context)XposedHelpers.getObjectField(thisObect, "mContext");
                    ConnectivityManager mConnectivityManager = (ConnectivityManager)mContext.getSystemService(Context.CONNECTIVITY_SERVICE);
                    Network nw = mConnectivityManager.getActiveNetwork();
                    if (nw != null) {
                        NetworkCapabilities capabilities = mConnectivityManager.getNetworkCapabilities(nw);
                        if (capabilities != null && (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))) {
                            isConnected = true;
                        }
                    }
                    if (isConnected) {
                        long nanoTime = nanoTime();
                        long newTime = nanoTime - measureTime;
                        measureTime = nanoTime;
                        if (newTime > 12000000000L || newTime == 0) newTime = Math.round(4 * Math.pow(10, 9));
                        Pair<Long, Long> bytes = getTrafficBytes();
                        long newTxBytes = bytes.first;
                        long newRxBytes = bytes.second;
                        long newTxBytesFixed = newTxBytes - txBytesTotal;
                        long newRxBytesFixed = newRxBytes - rxBytesTotal;
                        if (newTxBytesFixed < 0 || txBytesTotal == 0) newTxBytesFixed = 0;
                        if (newRxBytesFixed < 0 || rxBytesTotal == 0) newRxBytesFixed = 0;
                        txSpeed = Math.round(newTxBytesFixed / (newTime / Math.pow(10, 9)));
                        rxSpeed = Math.round(newRxBytesFixed / (newTime / Math.pow(10, 9)));
                        txBytesTotal = newTxBytes;
                        rxBytesTotal = newRxBytes;
                    } else {
                        txSpeed = 0;
                        rxSpeed = 0;
                    }
                }
            }
        });

        ModuleHelper.hookAllMethods(NetworkSpeedController, "updateText", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                boolean hideLow = MainModule.mPrefs.getBoolean("system_detailednetspeed_low");
                int lowLevel = MainModule.mPrefs.getInt("system_detailednetspeed_lowlevel", 1) * 1024;

                int speedStyle = MainModule.mPrefs.getStringAsInt("system_detailednetspeed_style", 1);

                String txarrow = "";
                String rxarrow = "";
                if (speedStyle == 2) {
                    int icons = MainModule.mPrefs.getStringAsInt("system_detailednetspeed_icon", 2);
                    if (icons == 2) {
                        txarrow = txSpeed < lowLevel ? "△" : "▲";
                        rxarrow = rxSpeed < lowLevel ? "▽" : "▼";
                    } else if (icons == 3) {
                        txarrow = txSpeed < lowLevel ? " ☖" : " ☗";
                        rxarrow = rxSpeed < lowLevel ? " ⛉" : " ⛊";
                    }
                }

                String[] strArr = new String[2];
                String rx = hideLow && rxSpeed < lowLevel ? "" : humanReadableByteCount(mContext, rxSpeed) + rxarrow;
                if (speedStyle == 2) {
                    String tx = hideLow && txSpeed < lowLevel ? "" : humanReadableByteCount(mContext, txSpeed) + txarrow;
                    strArr[0] = tx + "\n" + rx;
                }
                else {
                    strArr[0] = rx;
                }
                strArr[1] = "";
                param.getArgs()[0] = strArr;
            }
        });
    }

    private static void initNetSpeedStyle(LinearLayout speedView) {
        int speedStyle = MainModule.mPrefs.getStringAsInt("system_detailednetspeed_style", 1);
        TextView numberView = getIconTextView(speedView);
        TextView unitView = (TextView)XposedHelpers.getObjectField(speedView, "mNetworkSpeedUnitText");

        float fontSize = MainModule.mPrefs.getInt("system_netspeed_fontsize", 13) * 0.5f;
        if (fontSize > 6.5) {
            numberView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, fontSize);
            if (speedStyle == 1) {
                unitView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, fontSize);
            }
        }

        boolean boldFont = MainModule.mPrefs.getBoolean("system_netspeed_boldfont");
        if (boldFont) {
            numberView.setTypeface(Typeface.DEFAULT_BOLD);
            if (speedStyle == 1) {
                unitView.setTypeface(Typeface.DEFAULT_BOLD);
            }
        }

        int fixedWidth = MainModule.mPrefs.getInt("system_netspeed_fixedcontent_width", 10);
        boolean singleOrDual = speedStyle == 2 || speedStyle == 3;
        if (singleOrDual) {
            numberView.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            unitView.setVisibility(View.GONE);
        }
        if (fixedWidth > 10 || singleOrDual) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) numberView.getLayoutParams();
            if (fixedWidth > 10) {
                lp.width = (int) Helpers.dp2px(fixedWidth);
            }
            if (singleOrDual) {
                lp.topMargin = 0;
                lp.height = -1;
                lp.bottomMargin = 0;
            }
            numberView.setLayoutParams(lp);
            unitView.setLayoutParams(lp);
        }

        int leftMargin = MainModule.mPrefs.getInt("system_netspeed_leftmargin", 0);
        leftMargin = (int)Helpers.dp2px(leftMargin * 0.5f);
        int rightMargin = MainModule.mPrefs.getInt("system_netspeed_rightmargin", 0);
        rightMargin = (int)Helpers.dp2px(rightMargin * 0.5f);
        int topMargin = 0;
        int verticalOffset = MainModule.mPrefs.getInt("system_netspeed_verticaloffset", 8);
        if (verticalOffset != 8) {
            topMargin = (int)Helpers.dp2px((verticalOffset - 8) * 0.5f);
        }
        speedView.setTranslationY(topMargin);
        speedView.setPaddingRelative(leftMargin, 0, rightMargin, 0);

        int align = MainModule.mPrefs.getStringAsInt("system_detailednetspeed_align", 1);
        if (align > 1) {
            int alignVal = View.TEXT_ALIGNMENT_TEXT_START;
            if (align == 3) {
                alignVal = View.TEXT_ALIGNMENT_CENTER;
            }
            else if (align == 4) {
                alignVal = View.TEXT_ALIGNMENT_TEXT_END;
            }
            numberView.setTextAlignment(alignVal);
            unitView.setTextAlignment(alignVal);
        }

        if (speedStyle == 2) {
            numberView.setSingleLine(false);
            numberView.setMaxLines(2);
            float lineSpacing = fontSize > 8.5f ? 0.85f : 0.9f;
            int defaultMupliplier = 65;
            float lineSpacingMultiplier = MainModule.mPrefs.getInt("system_statusbar_line_spacing_multiplier", defaultMupliplier);
            if (lineSpacingMultiplier > defaultMupliplier) {
                lineSpacing = lineSpacingMultiplier / 100f;
            }
            numberView.setLineSpacing(0, lineSpacing);
        }
    }

    public static void NetSpeedStyleHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllConstructors("com.android.systemui.statusbar.views.NetworkSpeedView", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (param.getThisObject() == null) return;
                LinearLayout speedView = (LinearLayout) param.getThisObject();
                Object inited = ModuleHelper.getViewInfo(speedView, "view_inited");
                if (inited == null && !"slot_text_icon".equals(speedView.getTag())) {
                    ModuleHelper.setViewInfo(speedView, "view_inited", true);
                    speedView.postDelayed(() -> initNetSpeedStyle(speedView), 200);
                }
            }
        });

        boolean useClockStyle = MainModule.mPrefs.getBoolean("system_netspeed_use_clock_style");
        if (useClockStyle) {
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.views.NetworkSpeedView", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    LinearLayout speedView = (LinearLayout) param.getThisObject();
                    if (!"slot_text_icon".equals(speedView.getTag())) {
                        TextView numberView = getIconTextView(speedView);
                        TextView unitView = (TextView)XposedHelpers.getObjectField(speedView, "mNetworkSpeedUnitText");
                        int styleId = speedView.getResources().getIdentifier("TextAppearance.StatusBar.Clock", "style", "com.android.systemui");
                        numberView.setTextAppearance(styleId);
                        int speedStyle = MainModule.mPrefs.getStringAsInt("system_detailednetspeed_style", 1);
                        if (speedStyle == 1) {
                            unitView.setTextAppearance(styleId);
                        }
                    }
                }
            });
        }
    }

    public static void NetSpeedIntervalHook(PackageReadyParam lpparam) {
        Class<?> NetworkSpeedController = findClass("com.android.systemui.statusbar.policy.NetworkSpeedController", lpparam.getClassLoader());
        Field mBgHandlerField = XposedHelpers.findField(NetworkSpeedController, "mBgHandler");
        ModuleHelper.findAndHookMethod(mBgHandlerField.getType(), "handleMessage", Message.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Message message = (Message) param.getArgs()[0];
                if (message.what == 200001) {
                    Handler mBgHandler = (Handler) param.getThisObject();
                    mBgHandler.removeMessages(200001);
                    long newInterval = MainModule.mPrefs.getInt("system_netspeedinterval", 4) * 1000L;
                    mBgHandler.sendEmptyMessageDelayed(200001, newInterval);
                }
            }
        });
    }

    public static void MobileNetworkTypeHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.pipeline.mobile.domain.interactor.MiuiMobileIconInteractorImpl", lpparam.getClassLoader(), "getMobileTypeName", int.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                String net = (String)param.getResult();
                if (MainModule.mPrefs.getBoolean("system_4gtolte")) {
                    if ("4G".equals(net)) param.setResult("LTE");
                    else if ("4G+".equals(net)) param.setResult("LTE+");
                }
                else {
                    String mobileType = MainModule.mPrefs.getString("system_statusbar_mobile_showname", "");
                    param.setResult(mobileType);
                }
            }
        });
    }
    public static void DisableFakeClockAnimHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), "setMNCSwitching", boolean.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                boolean mNCSwitching = (boolean)param.getArgs()[0];
                if (!mNCSwitching) {
                    Object mFakeClock = XposedHelpers.getObjectField(param.getThisObject(), "fakeStatusBarClockController");
                    XposedHelpers.setObjectField(mFakeClock, "ncSwitching", true);
                }
            }
        });
    }

    public static void HideSignalExtraIconsByFlowHook(PackageReadyParam lpparam) {
        boolean hideRoaming = MainModule.mPrefs.getBoolean("system_statusbaricons_roaming");
        boolean hideIndicator = MainModule.mPrefs.getBoolean("system_networkindicator_mobile");
        boolean hideMobileType = MainModule.mPrefs.getBoolean("system_statusbar_mobiletype_show_never");
        Class<?> MiuiCellularIconVM = findClass("com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.MiuiCellularIconVM", lpparam.getClassLoader());
        ModuleHelper.hookAllConstructors(MiuiCellularIconVM, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Object activityFlow = ModuleHelper.createReadonlyFlowWithInitValue(Boolean.FALSE, lpparam.getClassLoader());
                if (hideRoaming) {
                    XposedHelpers.setObjectField(param.getThisObject(), "smallRoamVisible", activityFlow);
                    XposedHelpers.setObjectField(param.getThisObject(), "mobileRoamVisible", activityFlow);
                }
                if (hideIndicator) {
                    XposedHelpers.setObjectField(param.getThisObject(), "inOutVisible", activityFlow);
                }
                if (hideMobileType) {
                    XposedHelpers.setObjectField(param.getThisObject(), "mobileTypeVisible", activityFlow);
                }
            }
        });
    }

    public static void HideNetworkIndicatorOfWifi(PackageReadyParam lpparam) {
        Class<?> WifiRepositoryImpl = findClass("com.android.systemui.statusbar.pipeline.wifi.data.repository.prod.WifiRepositoryImpl", lpparam.getClassLoader());
        ModuleHelper.hookAllConstructors(WifiRepositoryImpl, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Object noActivity = XposedHelpers.getStaticObjectField(WifiRepositoryImpl, "ACTIVITY_DEFAULT");
                Object activityFlow = ModuleHelper.createReadonlyFlowWithInitValue(noActivity, lpparam.getClassLoader());
                XposedHelpers.setObjectField(param.getThisObject(), "wifiActivity", activityFlow);
            }
        });
    }
    public static void DisplayWifiStandardHook(PackageReadyParam lpparam) {
        int opt = MainModule.mPrefs.getStringAsInt("system_statusbaricons_wifistandard", 1);
        ModuleHelper.hookAllConstructors("com.android.systemui.statusbar.pipeline.wifi.ui.viewmodel.WifiViewModel", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                if (opt == 3) {
                    Object wifiStandardFlow = ModuleHelper.createReadonlyFlowWithInitValue(Integer.valueOf(0), lpparam.getClassLoader());
                    XposedHelpers.setObjectField(param.getThisObject(), "wifiStandard", wifiStandardFlow);
                }
                else if (opt == 2) {
                    Object originalFlow = XposedHelpers.getObjectField(param.getThisObject(), "wifiStandard");
                    Object currentValue = XposedHelpers.callMethod(originalFlow, "getValue");
                    Object wifiStandardFlow = ModuleHelper.createReadonlyFlowWithInitValue(currentValue, lpparam.getClassLoader());
                    XposedHelpers.setObjectField(param.getThisObject(), "wifiStandard", wifiStandardFlow);
                }
            }
        });
        if (opt == 2) {
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.pipeline.wifi.ui.viewmodel.WifiViewModel$wifiStandard$1", lpparam.getClassLoader(), "invokeSuspend", Object.class, new MethodHook() {
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    Object wifiViewModel = XposedHelpers.getSurroundingThis(param.getThisObject());
                    Object wifiStandardFlow = XposedHelpers.getObjectField(wifiViewModel, "wifiStandard");
                    Object stateFlow = ModuleHelper.getMutableFlowOfReadonlyFlow(wifiStandardFlow);
                    XposedHelpers.callMethod(stateFlow, "setValue", param.getResult());
                }
            });
        }
    }

    private static final String VOLUME_PANEL_CONTROLLER = "com.android.systemui.miui.volume.VolumePanelViewController";
    private static final String VOLUME_DIALOG_CONTROLLER = "com.android.systemui.miui.volume.VolumePanelDialogController";
    private static final String VOLUME_BLUR_UTILS = "miui.systemui.util.BlurUtils";
    private static final long VOLUME_BLUR_ANIM_MS = 180L;
    private static final Object volumeBlurPrefLock = new Object();
    private static boolean volumeBlurPrefObserverInstalled;
    private static WeakReference<Object> activeVolumeBlurController = new WeakReference<>(null);

    private static final class VolumeBlurBinding {
        final Window window;
        final Drawable originalBackground;
        final int originalBlurRadius;
        float currentRatio;
        ValueAnimator animator;

        VolumeBlurBinding(Window window, Drawable originalBackground, int originalBlurRadius, float currentRatio) {
            this.window = window;
            this.originalBackground = originalBackground;
            this.originalBlurRadius = originalBlurRadius;
            this.currentRatio = currentRatio;
        }
    }

    private static boolean volumeBlurConfigured() {
        return MainModule.mPrefs.getInt("system_volumeblur_collapsed", 0) > 0
                || MainModule.mPrefs.getInt("system_volumeblur_expanded", 0) > 0;
    }

    /** Installs the current volume panel blur implementation, or a fully-matched legacy fallback. */
    public static void VolumePanelBlurHook(ClassLoader classLoader) {
        if (!volumeBlurConfigured()) return;
        installPanelFeature(classLoader, "volume-blur", () -> {
            if (installVolumePanelBlur(classLoader)) {
                ensureVolumeBlurPrefObserver();
                return;
            }
            if (installLegacyVolumeBlur(classLoader)) {
                ensureVolumeBlurPrefObserver();
                return;
            }
            throw new IllegalStateException("volume blur interface unavailable");
        });
    }

    /** Legacy entry retained for callers that only want the old dialog implementation. */
    public static void BlurVolumeDialogBackgroundHook(ClassLoader classLoader) {
        if (!volumeBlurConfigured()) return;
        installPanelFeature(classLoader, "volume-blur-legacy", () -> {
            if (!installLegacyVolumeBlur(classLoader)) {
                throw new IllegalStateException("legacy volume blur interface unavailable");
            }
            ensureVolumeBlurPrefObserver();
        });
    }

    private static void ensureVolumeBlurPrefObserver() {
        synchronized (volumeBlurPrefLock) {
            if (volumeBlurPrefObserverInstalled) return;
            volumeBlurPrefObserverInstalled = true;
            final Handler main = new Handler(Looper.getMainLooper());
            ModuleHelper.observePreferenceChange(new ModuleHelper.PreferenceObserver() {
                @Override
                public void onChange(String key) {
                    if (!"pref_key_system_volumeblur_collapsed".equals(key)
                            && !"pref_key_system_volumeblur_expanded".equals(key)) return;
                    Object controller = activeVolumeBlurController.get();
                    if (controller != null) main.post(() -> applyVolumePanelBlur(controller));
                }
            });
        }
    }

    private static boolean installVolumePanelBlur(ClassLoader classLoader) {
        Class<?> viewControllerClass = findClassIfExists(VOLUME_PANEL_CONTROLLER, classLoader);
        Class<?> dialogControllerClass = findClassIfExists(VOLUME_DIALOG_CONTROLLER, classLoader);
        Class<?> blurUtilsClass = findClassIfExists(VOLUME_BLUR_UTILS, classLoader);
        if (viewControllerClass == null || dialogControllerClass == null || blurUtilsClass == null) return false;

        Field expandedField = XposedHelpers.findFieldIfExists(viewControllerClass, "mExpanded");
        Field controllerField = XposedHelpers.findFieldIfExists(viewControllerClass, "mVolumePanelDialogController");
        if (expandedField == null || expandedField.getType() != boolean.class
                || controllerField == null || !controllerField.getType().isAssignableFrom(dialogControllerClass)) return false;
        Field windowField = XposedHelpers.findFieldIfExists(dialogControllerClass, "mWindow");
        Field blurField = XposedHelpers.findFieldIfExists(dialogControllerClass, "mBlurUtils");
        Field callbackField = XposedHelpers.findFieldIfExists(dialogControllerClass, "mCallback");
        if (windowField == null || !Window.class.isAssignableFrom(windowField.getType())
                || blurField == null || !blurField.getType().isAssignableFrom(blurUtilsClass)
                || callbackField == null
                || XposedHelpers.findMethodExactIfExists(callbackField.getType(), "getVolumeRootView") == null) return false;
        if (XposedHelpers.findMethodExactIfExists(blurUtilsClass, "setBackgroundBlur",
                View.class, Float.class, Window.class) == null
                || XposedHelpers.findMethodExactIfExists(blurUtilsClass, "isBlurDisabled") == null) return false;
        Method lowEnd = XposedHelpers.findMethodExactIfExists(blurUtilsClass, "isLowEndDevice");
        if (lowEnd == null) return false;
        try {
            if (Boolean.TRUE.equals(lowEnd.invoke(null, new Object[0]))) return false;
            Window.class.getMethod("setBackgroundBlurRadius", int.class);
        } catch (Throwable t) {
            return false;
        }
        if (XposedHelpers.findMethodExactIfExists(viewControllerClass, "showH", int.class) == null
                || XposedHelpers.findMethodExactIfExists(viewControllerClass, "updateExpandedH",
                boolean.class, boolean.class, boolean.class) == null
                || XposedHelpers.findMethodExactIfExists(viewControllerClass, "dismissH", int.class) == null
                || XposedHelpers.findMethodExactIfExists(viewControllerClass, "destroy") == null) return false;

        MethodHook applyHook = new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                applyVolumePanelBlur(param.getThisObject());
            }
        };
        boolean showHooked = ModuleHelper.findAndHookMethodSilently(viewControllerClass, "showH", int.class, applyHook);
        boolean expandedHooked = ModuleHelper.findAndHookMethodSilently(viewControllerClass, "updateExpandedH",
                boolean.class, boolean.class, boolean.class, applyHook);
        boolean dismissHooked = ModuleHelper.findAndHookMethodSilently(viewControllerClass, "dismissH", int.class,
                new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        Object showing = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mShowing");
                        if (Boolean.FALSE.equals(showing)) restoreVolumePanelBlur(param.getThisObject());
                    }
                });
        boolean destroyHooked = ModuleHelper.findAndHookMethodSilently(viewControllerClass, "destroy",
                new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        restoreVolumePanelBlur(param.getThisObject());
                    }
                });
        return showHooked && expandedHooked && dismissHooked && destroyHooked;
    }

    private static void applyVolumePanelBlur(Object viewController) {
        if (viewController == null) return;
        try {
            if (!volumeBlurConfigured()) {
                restoreVolumePanelBlur(viewController);
                return;
            }
            Object controller = ModuleHelper.getObjectFieldSilently(viewController, "mVolumePanelDialogController");
            if (controller == null || controller == ModuleHelper.NOT_EXIST_SYMBOL) return;
            boolean expanded = Boolean.TRUE.equals(ModuleHelper.getObjectFieldSilently(viewController, "mExpanded"));
            Float target = VolumeBlur.ratio(expanded,
                    MainModule.mPrefs.getInt("system_volumeblur_collapsed", 0),
                    MainModule.mPrefs.getInt("system_volumeblur_expanded", 0));
            if (target == null) {
                restoreVolumePanelBlur(viewController);
                return;
            }
            Object windowObject = ModuleHelper.getObjectFieldSilently(controller, "mWindow");
            Object blurUtils = ModuleHelper.getObjectFieldSilently(controller, "mBlurUtils");
            if (!(windowObject instanceof Window window) || blurUtils == null
                    || blurUtils == ModuleHelper.NOT_EXIST_SYMBOL) {
                restoreVolumePanelBlur(viewController);
                return;
            }
            Object disabled = ModuleHelper.callMethodSilently(blurUtils, "isBlurDisabled");
            if (!(disabled instanceof Boolean) || (Boolean) disabled) {
                restoreVolumePanelBlur(viewController);
                return;
            }
            activeVolumeBlurController = new WeakReference<>(viewController);
            VolumeBlurBinding binding = (VolumeBlurBinding) XposedHelpers.getAdditionalInstanceField(
                    viewController, "nuwaVolumeBlurBinding");
            if (binding == null || binding.window != window) {
                if (binding != null) cancelVolumeBlurAnimator(binding);
                Drawable originalBackground = window.getDecorView() == null ? null
                        : window.getDecorView().getBackground();
                int originalRadius = readBackgroundBlurRadius(window);
                binding = new VolumeBlurBinding(window, originalBackground, originalRadius,
                        ratioFromRadius(originalRadius));
                XposedHelpers.setAdditionalInstanceField(viewController, "nuwaVolumeBlurBinding", binding);
            }
            cancelVolumeBlurAnimator(binding);
            final VolumeBlurBinding state = binding;
            final Object owner = controller;
            final Object utils = blurUtils;
            ValueAnimator animator = ValueAnimator.ofFloat(state.currentRatio, target);
            animator.setDuration(VOLUME_BLUR_ANIM_MS);
            animator.addUpdateListener(animation -> {
                Object value = animation.getAnimatedValue();
                if (!(value instanceof Float ratio)) return;
                state.currentRatio = ratio;
                applyVolumeBlurFrame(owner, utils, state.window, ratio);
            });
            state.animator = animator;
            animator.start();
        } catch (Throwable t) {
            XposedHelpers.log("Volume panel blur: " + t.getClass().getSimpleName());
        }
    }

    private static void applyVolumeBlurFrame(Object controller, Object blurUtils, Window window, float ratio) {
        try {
            View root = null;
            Object callback = ModuleHelper.getObjectFieldSilently(controller, "mCallback");
            if (callback != null && callback != ModuleHelper.NOT_EXIST_SYMBOL) {
                Object rootObject = ModuleHelper.callMethodSilently(callback, "getVolumeRootView");
                if (rootObject instanceof View view) root = view;
            }
            if (root == null) root = window.getDecorView();
            XposedHelpers.callMethod(blurUtils, "setBackgroundBlur", root, Float.valueOf(ratio), window);
        } catch (Throwable t) {
            XposedHelpers.log("Volume panel blur frame: " + t.getClass().getSimpleName());
        }
    }

    private static void restoreVolumePanelBlur(Object viewController) {
        if (viewController == null) return;
        try {
            Object stored = XposedHelpers.getAdditionalInstanceField(viewController, "nuwaVolumeBlurBinding");
            if (stored instanceof VolumeBlurBinding binding) {
                cancelVolumeBlurAnimator(binding);
                try {
                    binding.window.setBackgroundDrawable(binding.originalBackground);
                } catch (Throwable t) {
                    XposedHelpers.log("Volume panel blur background restore: " + t.getClass().getSimpleName());
                }
                try {
                    XposedHelpers.callMethod(binding.window, "setBackgroundBlurRadius", binding.originalBlurRadius);
                } catch (Throwable t) {
                    XposedHelpers.log("Volume panel blur radius restore: " + t.getClass().getSimpleName());
                }
                XposedHelpers.removeAdditionalInstanceField(viewController, "nuwaVolumeBlurBinding");
            }
            if (activeVolumeBlurController.get() == viewController) {
                activeVolumeBlurController = new WeakReference<>(null);
            }
        } catch (Throwable t) {
            XposedHelpers.log("Volume panel blur restore: " + t.getClass().getSimpleName());
        }
    }

    private static void cancelVolumeBlurAnimator(VolumeBlurBinding binding) {
        if (binding != null && binding.animator != null) {
            binding.animator.cancel();
            binding.animator = null;
        }
    }

    private static int readBackgroundBlurRadius(Window window) {
        try {
            Method getter = Window.class.getMethod("getBackgroundBlurRadius");
            Object value = getter.invoke(window);
            if (value instanceof Integer radius) return Math.max(0, radius);
        } catch (Throwable ignore) {}
        try {
            Field field = XposedHelpers.findFieldIfExists(window.getClass(), "mBackgroundBlurRadius");
            if (field != null) return Math.max(0, XposedHelpers.getIntField(window, field.getName()));
        } catch (Throwable ignore) {}
        return 0;
    }

    private static float ratioFromRadius(int radius) {
        if (radius <= 0) return 0f;
        if (radius == 1) return 0.001f;
        return Math.min(1f, Math.max(0f, (radius - 1f) / 99f));
    }

    private static boolean installLegacyVolumeBlur(ClassLoader classLoader) {
        Class<?> legacyClass = findClassIfExists("com.android.systemui.miui.volume.MiuiVolumeDialogImpl", classLoader);
        if (legacyClass == null) return false;
        Field windowField = XposedHelpers.findFieldIfExists(legacyClass, "mWindow");
        Field expandedField = XposedHelpers.findFieldIfExists(legacyClass, "mExpanded");
        if (windowField == null || !Window.class.isAssignableFrom(windowField.getType())
                || expandedField == null || expandedField.getType() != boolean.class) return false;
        if (XposedHelpers.findMethodExactIfExists(legacyClass, "updateDialogWindowH", boolean.class) == null
                || XposedHelpers.findMethodExactIfExists(legacyClass, "showH", int.class) == null
                || XposedHelpers.findMethodExactIfExists(legacyClass, "initDialog") == null
                || XposedHelpers.findMethodExactIfExists(legacyClass, "startBlurAnim",
                float.class, float.class, int.class) == null) return false;
        MethodHook updateHook = new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                applyLegacyVolumeBlur(param.getThisObject());
            }
        };
        boolean first = ModuleHelper.findAndHookMethodSilently(legacyClass, "updateDialogWindowH",
                boolean.class, updateHook);
        boolean second = ModuleHelper.findAndHookMethodSilently(legacyClass, "showH", int.class, updateHook);
        return first && second;
    }

    private static void applyLegacyVolumeBlur(Object dialog) {
        if (dialog == null || !volumeBlurConfigured()) return;
        try {
            boolean expanded = Boolean.TRUE.equals(ModuleHelper.getObjectFieldSilently(dialog, "mExpanded"));
            Float target = VolumeBlur.ratio(expanded,
                    MainModule.mPrefs.getInt("system_volumeblur_collapsed", 0),
                    MainModule.mPrefs.getInt("system_volumeblur_expanded", 0));
            if (target == null) return;
            XposedHelpers.callMethod(dialog, "startBlurAnim", 0f, target, 0);
        } catch (Throwable t) {
            XposedHelpers.log("Legacy volume blur: " + t.getClass().getSimpleName());
        }
    }

    public static void initControlCenter(ClassLoader pluginLoader) {
        if (MainModule.mPrefs.getStringAsInt("system_qshaptics", 1) > 1) {
            TileHaptics.install(pluginLoader);
        }
        if (MainModule.mPrefs.getBoolean("system_nosilentvibrate")) {
            ModuleHelper.hookAllMethods("com.android.systemui.miui.volume.MiuiVolumeDialogImpl", pluginLoader, "vibrateH", HookerClassHelper.DO_NOTHING);
        }
        if (MainModule.mPrefs.getInt("system_volumeblur_collapsed", 0) > 0 || MainModule.mPrefs.getInt("system_volumeblur_expanded", 0) > 0) {
            VolumePanelBlurHook(pluginLoader);
        }
        if (MainModule.mPrefs.getBoolean("system_volumetimer")) {
            VolumeTimerValuesRes(pluginLoader);
        }
        if (MainModule.mPrefs.getBoolean("system_volume_hide_ringermode")) {
            HideRingerModeLayoutHook(pluginLoader);
        }
        if (MainModule.mPrefs.getBoolean("system_cc_tile_roundedrect")) {
            CCTileCornerHook(pluginLoader);
        }
        if (MainModule.mPrefs.getBoolean("system_cc_volume_showpct")) {
            ShowVolumePctHook(pluginLoader);
        }
        if (MainModule.mPrefs.getBoolean("system_showpct")) {
            CCSliderBrightnessPctHook(pluginLoader);
        }
        boolean customCCGrid = MainModule.mPrefs.getInt("system_ccgridcolumns", 4) > 4;
        if (customCCGrid) {
            SystemCCGridHookLoader(pluginLoader);
        }
        if (MainModule.mPrefs.getBoolean("system_cc_hide_edit")
            || MainModule.mPrefs.getBoolean("system_cc_hide_profile_monitoring")
        ) {
            CCHideEditButtonHook(pluginLoader);
        }
        if (MainModule.mPrefs.getBoolean("system_cc_btandtorch_ascard")) {
            CCBluetoothAsCardHook(pluginLoader);
        }
        boolean tileColors = MainModule.mPrefs.getBoolean("system_cc_tile_enabled_color");
        boolean cardColors = MainModule.mPrefs.getBoolean("system_cc_card_enabled_color");
        if (tileColors) {
            CCTileColorHook(pluginLoader);
        }
        if (tileColors || cardColors) {
            CCCardColorHook(pluginLoader);
        }
        if (MainModule.mPrefs.getBoolean("system_cc_slider_color_enable")) {
            CCSliderColorHook();
        }
        if (MainModule.mPrefs.getBoolean("system_cc_collapse_after_clicked")) {
            CollpaseCCAfterStopSlideHook(pluginLoader);
        }
    }

    public static void CCCarrierAndStepsHook(PackageReadyParam lpparam) {
        Class<?> MiuiCarrierTextLayoutClass = findClassIfExists("com.android.systemui.controlcenter.shade.MiuiCarrierTextLayout", lpparam.getClassLoader());
        Class<?> modernCarrier = findClassIfExists("com.android.systemui.controlcenter.shade.ControlCenterCarrierText", lpparam.getClassLoader());
        if (MiuiCarrierTextLayoutClass != null && modernCarrier != null) {
            hookModernCarrierLayout(MiuiCarrierTextLayoutClass, modernCarrier);
            return;
        }
        boolean newCarrierText = MiuiCarrierTextLayoutClass != null;
        Class<?> CarrierTextClass = findClass("com.android.keyguard.CarrierText", lpparam.getClassLoader());
        Field mCallback = XposedHelpers.findField(CarrierTextClass, "mCarrierTextCallback");
        boolean showSteps = MainModule.mPrefs.getBoolean("system_cc_show_stepcount");
        boolean hideOperator = MainModule.mPrefs.getBoolean("system_qs_hideoperator");
        boolean hideDelimiter = MainModule.mPrefs.getBoolean("system_cc_hideoperator_delimiter");
        if (!newCarrierText || (hideOperator || showSteps)) {
            ModuleHelper.hookAllMethods(mCallback.getType(), "onCarrierTextChanged", new MethodHook() {
                int ccCarrierViewId = 0;
                int ccSubCarrierViewId = 0;
                @Override
                protected void before(MethodHookParam param) throws Throwable {
                    if (newCarrierText && param.getArgs().length == 2) return;
                    int textIndex = newCarrierText ? 2 : 0;
                    String text = (String) param.getArgs()[textIndex];
                    TextView mCarrierText;
                    if (newCarrierText) {
                        mCarrierText = (TextView) XposedHelpers.getSurroundingThis(param.getThisObject());
                    }
                    else {
                        mCarrierText = (TextView) XposedHelpers.getOuterThis(param.getThisObject());
                    }
                    int viewId = mCarrierText.getId();
                    if (viewId < 0) return;
                    if (ccCarrierViewId == 0) {
                        ccCarrierViewId = mCarrierText.getResources().getIdentifier("normal_control_center_carrier_view", "id", "com.android.systemui");
                    }
                    if (!newCarrierText) {
                        if (ccCarrierViewId > 0 && ccCarrierViewId == viewId) {
                            boolean hideOperator = MainModule.mPrefs.getBoolean("system_qs_hideoperator");
                            boolean hideDelimiter = MainModule.mPrefs.getBoolean("system_cc_hideoperator_delimiter");
                            String carrierString = text;
                            if (hideOperator) {
                                carrierString = "";
                            }
                            else if (hideDelimiter) {
                                carrierString = text.replace(" | ", " ");
                            }
                            if (showSteps) {
                                ModuleHelper.setViewInfo(mCarrierText, "stepsTpl", "%s " + carrierString);
                                param.getArgs()[textIndex] = StepCounterController.getStepsShowValue(mCarrierText);
                            }
                            else {
                                param.getArgs()[textIndex] = carrierString;
                            }
                        }
                    }
                    else {
                        if (ccSubCarrierViewId == 0) {
                            ccSubCarrierViewId = mCarrierText.getResources().getIdentifier("normal_control_center_carrier_second_view", "id", "com.android.systemui");
                        }
                        if ((ccCarrierViewId > 0 && ccCarrierViewId == viewId)
                            || (ccSubCarrierViewId > 0 && ccSubCarrierViewId == viewId)
                        ) {
                            boolean hideOperator = MainModule.mPrefs.getBoolean("system_qs_hideoperator");
                            String carrierString = text;
                            if (hideOperator) {
                                carrierString = "";
                            }
                            if (showSteps) {
                                int slotNum = (int) param.getArgs()[0];
                                boolean prefixWithSteps = true;
                                if (slotNum == 2 && ccCarrierViewId == viewId) {
                                    prefixWithSteps = false;
                                }
                                if (prefixWithSteps) {
                                    ModuleHelper.setViewInfo(mCarrierText, "stepsTpl", "%s " + carrierString);
                                    param.getArgs()[textIndex] = StepCounterController.getStepsShowValue(mCarrierText);
                                }
                            }
                            else if (hideOperator) {
                                param.getArgs()[textIndex] = carrierString;
                            }
                        }
                    }
                }
            });
        }
        if (showSteps) {
            ModuleHelper.findAndHookMethod("com.android.keyguard.CarrierText", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
                int ccCarrierViewId = 0;
                int ccSubCarrierViewId = 0;
                boolean inited = false;
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    TextView mCarrierText = (TextView) param.getThisObject();
                    int viewId = mCarrierText.getId();
                    if (viewId < 0) return;
                    if (!inited) {
                        inited = true;
                        StepCounterController.initContext(mCarrierText.getContext());
                    }
                    if (ccCarrierViewId == 0) {
                        ccCarrierViewId = mCarrierText.getResources().getIdentifier("normal_control_center_carrier_view", "id", "com.android.systemui");
                    }
                    if (ccSubCarrierViewId == 0 && newCarrierText) {
                        ccSubCarrierViewId = mCarrierText.getResources().getIdentifier("normal_control_center_carrier_second_view", "id", "com.android.systemui");
                    }
                    if ((ccCarrierViewId > 0 && ccCarrierViewId == viewId)
                        || (ccSubCarrierViewId > 0 && ccSubCarrierViewId == viewId)
                    ) {
                        StepCounterController.addStepView(mCarrierText);
                    }
                }
            });
        }
        if (newCarrierText) {
            if (hideOperator) {
                ModuleHelper.findAndHookMethod("com.android.keyguard.CarrierText", lpparam.getClassLoader(), "updateHDDrawable", int.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) throws Throwable {
                        param.getArgs()[0] = 0;
                    }
                });
            }
            else if (hideDelimiter) {
                ModuleHelper.findAndHookMethod("com.android.systemui.controlcenter.shade.MiuiCarrierTextLayout", lpparam.getClassLoader(), "onConfigChanged", Configuration.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) throws Throwable {
                        ImageView carrierSeparatorView = (ImageView) XposedHelpers.getObjectField(param.getThisObject(), "carrierSeparatorView");
                        if (carrierSeparatorView != null) {
                            carrierSeparatorView.setImageResource(0);
                            param.returnAndSkip(null);
                        }
                    }
                });
            }
        }
    }

    private static void hookModernCarrierLayout(Class<?> layout, Class<?> carrier) {
        Method getTextView = XposedHelpers.findMethodExactIfExists(carrier, "getCarrierTextView");
        Map<View, Float> hiddenViews = new WeakHashMap<>();
        Set<View> headers = Collections.newSetFromMap(new WeakHashMap<>());
        Handler main = new Handler(Looper.getMainLooper());
        ModuleHelper.observePreferenceChange(new ModuleHelper.PreferenceObserver() {
            @Override
            public void onChange(String key) {
                if ("pref_key_system_qs_hideoperator".equals(key) || "pref_key_system_cc_hideoperator_delimiter".equals(key)
                        || "pref_key_system_cc_show_stepcount".equals(key)) {
                    main.post(() -> {
                        for (View view : headers) {
                            if (view != null && view.isAttachedToWindow()) view.requestLayout();
                        }
                    });
                }
            }
        });
        var handle = ModuleHelper.findAndHookMethod(layout, "onMeasure", int.class, int.class, new MethodHook() {
            private boolean reportedStepBinding;
            private int controlCenterHeaderId;

            @Override
            protected void after(MethodHookParam param) throws ReflectiveOperationException {
                boolean hideOperator = MainModule.mPrefs.getBoolean("system_qs_hideoperator");
                boolean hideDelimiter = hideOperator || MainModule.mPrefs.getBoolean("system_cc_hideoperator_delimiter");
                View header = (View) param.getThisObject();
                if (controlCenterHeaderId == 0) {
                    controlCenterHeaderId = header.getResources().getIdentifier(
                            "normal_control_center_carrier_layout", "id", header.getContext().getPackageName());
                }
                boolean showSteps = MainModule.mPrefs.getBoolean("system_cc_show_stepcount")
                        && (controlCenterHeaderId == 0 || header.getId() == controlCenterHeaderId);
                headers.add(header);
                Object left = ModuleHelper.getObjectFieldSilently(header, "leftCarrierTextView");
                Object right = ModuleHelper.getObjectFieldSilently(header, "rightCarrierTextView");
                Object lead = carrier.isInstance(left) && (!(left instanceof View leftView)
                        || leftView.getVisibility() == View.VISIBLE || !carrier.isInstance(right)) ? left : right;
                Object text = getTextView != null && carrier.isInstance(lead) ? getTextView.invoke(lead) : null;
                if (showSteps && !reportedStepBinding) {
                    reportedStepBinding = true;
                    XposedHelpers.log(text instanceof TextView ? "Control center step text view bound"
                            : "Control center step text view unavailable");
                }
                boolean hasSteps = false;
                if (text instanceof TextView carrierText) {
                    if (showSteps) hasSteps = StepCounterController.bindModernCarrier(carrierText, hideOperator);
                    else StepCounterController.unbindModernCarrier(carrierText);
                }
                setCarrierViewHidden(hiddenViews, left, hideOperator && !(hasSteps && lead == left));
                setCarrierViewHidden(hiddenViews, right, hideOperator && !(hasSteps && lead == right));
                if (carrier.isInstance(lead)) {
                    setCarrierViewHidden(hiddenViews, ModuleHelper.getObjectFieldSilently(lead, "hdText"), hideOperator);
                    setCarrierViewHidden(hiddenViews, ModuleHelper.getObjectFieldSilently(lead, "plusText"), hideOperator);
                }
                setCarrierViewHidden(hiddenViews, ModuleHelper.getObjectFieldSilently(header, "carrierSeparatorView"), hideDelimiter);
                setCarrierViewHidden(hiddenViews, ModuleHelper.getObjectFieldSilently(header, "carrierSeparatorText"), hideDelimiter);
            }
        });
        if (MainModule.mPrefs.getBoolean("system_cc_show_stepcount")) {
            XposedHelpers.log(handle != null ? "Control center step display hook installed"
                    : "Control center step display hook unavailable");
        }
    }

    private static void setCarrierViewHidden(Map<View, Float> hiddenViews, Object item, boolean hidden) {
        if (!(item instanceof View view)) return;
        if (hidden) {
            hiddenViews.putIfAbsent(view, view.getAlpha());
            view.setAlpha(0f);
        } else {
            Float alpha = hiddenViews.remove(view);
            if (alpha != null) view.setAlpha(alpha);
        }
    }

    public static void ControlCenterPluginHook(PackageReadyParam lpparam) {
        hookControlCenterPlugin(lpparam, SystemUI::initControlCenter);
    }

    private static void hookControlCenterPlugin(PackageReadyParam lpparam, Consumer<ClassLoader> install) {
        ModuleHelper.hookAllMethods("com.android.systemui.shared.plugins.PluginInstance$PluginFactory",
                lpparam.getClassLoader(), "createPlugin", new MethodHook() {
                    private final Set<ClassLoader> installed = Collections.newSetFromMap(new WeakHashMap<>());
                    private boolean loggedFailure;

                    @Override
                    protected synchronized void before(MethodHookParam param) {
                        Object factory = param.getThisObject();
                        Object component = ModuleHelper.getObjectFieldSilently(factory, "mComponentName");
                        if (!(component instanceof ComponentName name)
                                || !"miui.systemui.plugin".equals(name.getPackageName())) return;
                        try {
                            Object supplier = XposedHelpers.getObjectField(factory, "mClassLoaderFactory");
                            Object result = XposedHelpers.callMethod(supplier, "get");
                            if (!(result instanceof ClassLoader loader) || !installed.add(loader)) return;
                            install.accept(loader);
                            XposedHelpers.log("Control center plugin loader connected");
                        } catch (RuntimeException | LinkageError error) {
                            if (!loggedFailure) {
                                loggedFailure = true;
                                XposedHelpers.log("Control center plugin initialization unavailable: "
                                        + error.getClass().getSimpleName());
                            }
                        }
                    }
                });
    }

    private static float iconScaleRatio = 1f;
    public static void SystemCCGridHookLoader(ClassLoader pluginLoader) {
        int configured = MainModule.mPrefs.getInt("system_ccgridcolumns", 4);
        if (configured != 5 && configured != 6) return;
        final int cols = configured;
        installPanelFeature(pluginLoader, "cc-grid", () -> installSystemCCGridHook(pluginLoader, cols));
    }

    private static boolean canInstallSystemCCGrid(ClassLoader pluginLoader) {
        try {
            Class<?> iconView = findClassIfExists("miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader);
            Class<?> itemView = findClassIfExists("miui.systemui.controlcenter.qs.tileview.QSTileItemView", pluginLoader);
            Class<?> panelController = findClassIfExists("miui.systemui.controlcenter.panel.main.MainPanelController", pluginLoader);
            Class<?> distributor = findClassIfExists("miui.systemui.controlcenter.panel.main.MainPanelContentDistributor", pluginLoader);
            Class<?> adapter = findClassIfExists("miui.systemui.controlcenter.panel.main.recyclerview.MainPanelAdapter", pluginLoader);
            Class<?> grid = findClassIfExists("androidx.recyclerview.widget.GridLayoutManager", pluginLoader);
            if (iconView == null || itemView == null || panelController == null
                    || distributor == null || adapter == null || grid == null) return false;
            return XposedHelpers.findMethodExactIfExists(iconView, "updateIconSize") != null
                    && XposedHelpers.findFieldIfExists(iconView, "card") != null
                    && XposedHelpers.findFieldIfExists(iconView, "icon") != null
                    && XposedHelpers.findMethodExactIfExists(itemView, "updateContainerHeight") != null
                    && XposedHelpers.findFieldIfExists(itemView, "containerHeight") != null
                    && XposedHelpers.findMethodExactIfExists(panelController, "setUseSeparatedPanels", Boolean.class) != null
                    && XposedHelpers.findMethodExactIfExists(panelController, "updatePanelSize") != null
                    && XposedHelpers.findMethodExactIfExists(distributor, "distributePanels", boolean.class) != null
                    && XposedHelpers.findFieldIfExists(distributor, "leftAdapter") != null
                    && XposedHelpers.findFieldIfExists(distributor, "rightAdapter") != null
                    && XposedHelpers.findFieldIfExists(distributor, "leftPanelContent") != null
                    && XposedHelpers.findFieldIfExists(distributor, "rightPanelContent") != null
                    && XposedHelpers.findFieldIfExists(distributor, "inited") != null
                    && XposedHelpers.findMethodExactIfExists(adapter, "updateSpanCount") != null
                    && XposedHelpers.findMethodExactIfExists(adapter, "setSpan", int.class) != null
                    && XposedHelpers.findFieldIfExists(adapter, "layoutManager") != null
                    && XposedHelpers.findFieldIfExists(adapter, "contentMap") != null
                    && XposedHelpers.findMethodExactIfExists(grid, "setSpanCount", int.class) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void setAdapterSpan(Object adapter, int totalSpan) {
        if (adapter == null) return;
        XposedHelpers.setIntField(adapter, "span", totalSpan);
        Object layoutManager = XposedHelpers.getObjectField(adapter, "layoutManager");
        if (layoutManager != null) XposedHelpers.callMethod(layoutManager, "setSpanCount", totalSpan);
    }

    private static void installSystemCCGridHook(ClassLoader pluginLoader, int cols) {
        if (!canInstallSystemCCGrid(pluginLoader)) {
            throw new IllegalStateException("control center grid components incomplete");
        }
        final int totalSpan = TileGrid.totalSpanCount(cols);
        final int tileSpan = TileGrid.singleTileSpan(cols);
        XposedHelpers.log("Nuwa CC grid spans columns=" + cols + " totalSpan=" + totalSpan
                + " tileSpan=" + tileSpan
                + " native1=" + TileGrid.preservedComponentSpan(cols, 1)
                + " native2=" + TileGrid.preservedComponentSpan(cols, 2)
                + " native4=" + TileGrid.preservedComponentSpan(cols, 4));
        iconScaleRatio = TileGrid.scale(cols);
        MethodHook updateIconSizeHook = new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                if (!XposedHelpers.getBooleanField(param.getThisObject(), "card")) {
                    ImageView iconFrame = (ImageView) XposedHelpers.getObjectField(param.getThisObject(), "icon");
                    int iconSize = Math.round(Helpers.dp2px(TileGrid.iconDp(cols)));
                    iconFrame.getLayoutParams().width = iconSize;
                    iconFrame.getLayoutParams().height = iconSize;
                    param.returnAndSkip(null);
                }
            }
        };
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader, "updateIconSize", updateIconSizeHook);
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.qs.tileview.QSTileItemView", pluginLoader, "updateContainerHeight", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                int iconSize = Math.round(Helpers.dp2px(TileGrid.rowDp(cols)));
                XposedHelpers.setObjectField(param.getThisObject(), "containerHeight", iconSize);
            }
        });


        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.MainPanelController", pluginLoader, "setUseSeparatedPanels", Boolean.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                if (param.getArgs()[0] == null) {
                    param.returnAndSkip(null);
                    return;
                }
                Boolean bool = (Boolean) param.getArgs()[0];
                Object oldVal = XposedHelpers.getObjectField(param.getThisObject(), "useSeparatedPanels");
                if (bool.equals(oldVal)) {
                    param.returnAndSkip(null);
                    return;
                }
                XposedHelpers.setObjectField(param.getThisObject(), "useSeparatedPanels", bool);
                LinearLayout horizontalMainPanel = (LinearLayout) XposedHelpers.getObjectField(param.getThisObject(), "mainPanelContainer");
                ViewGroup leftMainPanel = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "leftMainPanel");
                horizontalMainPanel.removeView(leftMainPanel);
                if (!bool) {
                    horizontalMainPanel.addView(leftMainPanel);
                    ViewGroup.LayoutParams layoutParams = leftMainPanel.getLayoutParams();
                    ((ViewGroup.MarginLayoutParams) layoutParams).setMarginEnd(0);
                    horizontalMainPanel.setOrientation(LinearLayout.VERTICAL);
                }
                else {
                    horizontalMainPanel.addView(leftMainPanel, 0);
                    int marginId = horizontalMainPanel.getResources().getIdentifier("control_center_horizontal_margin_center", "dimen", "miui.systemui.plugin");
                    int marginEnd = horizontalMainPanel.getResources().getDimensionPixelSize(marginId);
                    XposedHelpers.setObjectField(param.getThisObject(), "panelMargin", marginEnd);
                    ViewGroup.LayoutParams layoutParams = leftMainPanel.getLayoutParams();
                    ((ViewGroup.MarginLayoutParams) layoutParams).setMarginEnd(marginEnd);
                    horizontalMainPanel.setOrientation(LinearLayout.HORIZONTAL);
                }
                param.returnAndSkip(null);
            }
        });

        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.MainPanelContentDistributor", pluginLoader, "distributePanels", boolean.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                boolean horizontal = (boolean) param.getArgs()[0];
                if (!horizontal && XposedHelpers.getBooleanField(param.getThisObject(), "inited")) {
                    ArrayList<?> rightPanelContent = (ArrayList<?>) XposedHelpers.getObjectField(param.getThisObject(), "rightPanelContent");
                    ArrayList<Object> leftPanelContent = (ArrayList<Object>) XposedHelpers.getObjectField(param.getThisObject(), "leftPanelContent");
                    int size = rightPanelContent.size();
                    for (int i = size - 1;i >= 0;i--) {
                        Object controller = rightPanelContent.get(i);
                        String className = controller.getClass().getCanonicalName();
                        if (className.contains("EditButtonController")
                            || className.contains("SecurityFooterController")
                            || className.contains("QSListController")
                        ) {
                            rightPanelContent.remove(i);
                            leftPanelContent.add(controller);
                        }
                        else if (className.contains("FooterSpaceController")) {
                            rightPanelContent.remove(i);
                        }
                    }
                    leftPanelContent.sort(new Comparator<Object>() {
                        @Override
                        public int compare(Object lhs, Object rhs) {
                            int leftPriority = (int) XposedHelpers.callMethod(lhs, "getPriority");
                            int rightPriority = (int) XposedHelpers.callMethod(rhs, "getPriority");
                            return leftPriority - rightPriority;
                        }
                    });
                }
            }
        });

        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.MainPanelController", pluginLoader, "updatePanelSize", new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                Boolean useSeparatedPanels = (Boolean) XposedHelpers.getObjectField(param.getThisObject(), "useSeparatedPanels");
                if (!useSeparatedPanels) {
                    ViewGroup leftMainPanel = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "leftMainPanel");
                    ViewGroup rightMainPanel = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "rightMainPanel");
                    int panelWidth = XposedHelpers.getIntField(param.getThisObject(), "panelWidth");
                    ViewGroup.LayoutParams leftParams = leftMainPanel.getLayoutParams();
                    ViewGroup.LayoutParams rightParams = rightMainPanel.getLayoutParams();
                    if (leftParams != null) {
                        leftParams.width = panelWidth;
                        leftParams.height = -2;
                    }
                    if (rightParams != null) {
                        rightParams.width = panelWidth;
                        rightParams.height = -2;
                    }
                    param.returnAndSkip(null);
                }
            }
        });

        Class<?> MainPanelAdapter = findClass("miui.systemui.controlcenter.panel.main.recyclerview.MainPanelAdapter", pluginLoader);

        MethodHook spanSizeHook = new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                Object adapter = XposedHelpers.getSurroundingThis(param.getThisObject());
                boolean leftAdapter = XposedHelpers.getAdditionalInstanceField(adapter, "leftAdapter") != null;
                if (leftAdapter) {
                    Object companion = XposedHelpers.getStaticObjectField(MainPanelAdapter, "Companion");
                    Object contentMap = XposedHelpers.getObjectField(adapter, "contentMap");
                    Object panelItem = XposedHelpers.callMethod(companion, "getItem", contentMap, param.getArgs()[0]);
                    if (panelItem == null) {
                        param.returnAndSkip(totalSpan);
                    }
                    else {
                        int nativeSpan = (int) XposedHelpers.callMethod(panelItem, "getSpanSize");
                        int itemType = -1;
                        try {
                            Object type = XposedHelpers.callMethod(panelItem, "getType");
                            if (type instanceof Integer value) itemType = value;
                        } catch (Throwable ignored) {
                        }
                        param.returnAndSkip(TileGrid.effectiveSpan(cols, itemType, nativeSpan));
                    }
                }
            }
        };

        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.recyclerview.MainPanelAdapter",
                pluginLoader, "updateSpanCount", new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) throws Throwable {
                        setAdapterSpan(param.getThisObject(), totalSpan);
                        param.returnAndSkip(null);
                    }
                });
        ModuleHelper.hookAllConstructors("miui.systemui.controlcenter.panel.main.MainPanelContentDistributor", pluginLoader, new MethodHook() {
            boolean isHooked = false;
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Object leftAdapter = XposedHelpers.getObjectField(param.getThisObject(), "leftAdapter");
                Object rightAdapter = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "rightAdapter");
                for (Object adapter : new Object[] {leftAdapter, rightAdapter}) {
                    if (adapter == null || adapter == ModuleHelper.NOT_EXIST_SYMBOL) continue;
                    XposedHelpers.setAdditionalInstanceField(adapter, "leftAdapter", true);
                    setAdapterSpan(adapter, totalSpan);
                }
                Object leftLayoutManager = XposedHelpers.getObjectField(leftAdapter, "layoutManager");
                Object spanSizeLookup = XposedHelpers.callMethod(leftLayoutManager, "getSpanSizeLookup");
                if (!isHooked) {
                    isHooked = true;
                    ModuleHelper.findAndHookMethod(spanSizeLookup.getClass(), "getSpanSize", int.class, spanSizeHook);
                }
            }
        });

        MethodHook columnsReplaceHook = new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                param.returnAndSkip(totalSpan);
            }
        };
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.header.HeaderSpaceController", pluginLoader, "getSpanSize", columnsReplaceHook);
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.security.SecurityFooterController", pluginLoader, "getSpanSize", columnsReplaceHook);
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.qs.EditButtonController", pluginLoader, "getSpanSize", columnsReplaceHook);
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.qs.QSListController$EditModeDividerTextItem", pluginLoader, "getSpanSize", columnsReplaceHook);

        // handle secondary panel show
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.MainPanelAnimController", pluginLoader, "updateVisibility", int.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Class<?> CommonUtils = findClass("miui.systemui.util.CommonUtils", pluginLoader);
                Object INSTANCE = XposedHelpers.getStaticObjectField(CommonUtils, "INSTANCE");
                Object mContext = XposedHelpers.callMethod(param.getThisObject(), "getContext");
                boolean verticalMode = (boolean) XposedHelpers.callMethod(INSTANCE, "getInVerticalMode", mContext);
                if (verticalMode) {
                    ViewGroup leftMainPanel = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "leftMainPanel");
                    leftMainPanel.setVisibility((int) param.getArgs()[0]);
                }
            }
        });
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.MainPanelAnimController", pluginLoader, "forceToShow", Object.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                ViewGroup leftMainPanel = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "leftMainPanel");
                leftMainPanel.setAlpha(1.0f);
            }
        });
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.MainPanelAnimController", pluginLoader, "onAnimUpdate", boolean.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Class<?> CommonUtils = findClass("miui.systemui.util.CommonUtils", pluginLoader);
                Object INSTANCE = XposedHelpers.getStaticObjectField(CommonUtils, "INSTANCE");
                Object mContext = XposedHelpers.callMethod(param.getThisObject(), "getContext");
                boolean verticalMode = (boolean) XposedHelpers.callMethod(INSTANCE, "getInVerticalMode", mContext);
                if (verticalMode) {
                    ViewGroup leftMainPanel = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "leftMainPanel");
                    ViewGroup rightMainPanel = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "rightMainPanel");
                    float alpha = rightMainPanel.getAlpha();
                    leftMainPanel.setAlpha(alpha);
                }
            }
        });
        ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.panel.main.MainPanelAnimController", pluginLoader, "onConfigurationChanged", int.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                int i = (int) param.getArgs()[0];
                if ((i & 128) != 0) {
                    Class<?> CommonUtils = findClass("miui.systemui.util.CommonUtils", pluginLoader);
                    Object INSTANCE = XposedHelpers.getStaticObjectField(CommonUtils, "INSTANCE");
                    Object mContext = XposedHelpers.callMethod(param.getThisObject(), "getContext");
                    boolean verticalMode = (boolean) XposedHelpers.callMethod(INSTANCE, "getInVerticalMode", mContext);
                    ViewGroup leftMainPanel = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "leftMainPanel");
                    ViewGroup rightMainPanel = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "rightMainPanel");
                    if (verticalMode) {
                        leftMainPanel.setAlpha(rightMainPanel.getAlpha());
                        leftMainPanel.setVisibility(rightMainPanel.getVisibility());
                    }
                    else {
                        leftMainPanel.setAlpha(1.0f);
                        leftMainPanel.setVisibility(View.VISIBLE);
                    }
                }
            }
        });
    }

    public static void CCHideEditButtonHook(ClassLoader pluginLoader) {
        ModuleHelper.hookAllConstructors("miui.systemui.controlcenter.panel.main.MainPanelContentDistributor", pluginLoader, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                boolean hideEdit = MainModule.mPrefs.getBoolean("system_cc_hide_edit");
                boolean hideSecurity = MainModule.mPrefs.getBoolean("system_cc_hide_profile_monitoring");
                ArrayList<Object> childControllers = (ArrayList<Object>) XposedHelpers.getObjectField(param.getThisObject(), "childControllers");
                int size = childControllers.size();
                for (int i = size - 1;i >= 0;i--) {
                    Object controller = childControllers.get(i);
                    String className = controller.getClass().getCanonicalName();
                    if (
                        (hideEdit && className.contains("EditButtonController"))
                        || (hideSecurity && className.contains("SecurityFooterController"))
                    ) {
                        childControllers.remove(i);
                    }
                }
            }
        });
    }
    public static void CCBluetoothAsCardHook(ClassLoader pluginLoader) {
        installPanelFeature(pluginLoader, "cc-tile-cards", () -> {
            boolean hooked = ModuleHelper.findAndHookMethodSilently(
                    "miui.systemui.controlcenter.qs.QSController", pluginLoader,
                    "getCardStyleTileSpecs", new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            List<String> nativeSpecs = new ArrayList<>();
                            if (param.getResult() instanceof List<?> list) {
                                for (Object item : list) {
                                    if (item instanceof String spec) nativeSpecs.add(spec);
                                }
                            }
                            boolean enabled = MainModule.mPrefs.getBoolean("system_cc_btandtorch_ascard");
                            param.setResult(TileStyle.cards(nativeSpecs, enabled));
                        }
                    });
            if (!hooked) throw new IllegalStateException("QSController.getCardStyleTileSpecs unavailable");
        });
    }
    private static void tintTileBackground(Object drawable, int color) {
        if (drawable instanceof GradientDrawable gradient) {
            gradient.setColor(TileColor.argb(color));
        } else if (drawable instanceof Drawable other) {
            other.setTint(TileColor.argb(color));
        }
    }

    private static void setEnabledTileIconColor(Object iconView, int color) {
        for (String field : new String[] {
                "defaultIconColor", "paperModeTileIconColor", "miuiFlashlightTileIconColor",
                "powerSaferTileIconColor", "quietModeTileIconColor", "autoBrightnessTileIconColor",
                "miuiCellularTileIconColor", "muteTileIconColor"
        }) {
            XposedHelpers.setIntField(iconView, field, color);
        }
    }

    private static boolean isEnabledNormalTile(Object host, Object state) {
        if (host == null || state == null) return false;
        boolean card = XposedHelpers.getBooleanField(host, "card");
        boolean detail = XposedHelpers.getBooleanField(host, "isDetailTile");
        int tileState = XposedHelpers.getIntField(state, "state");
        boolean restricted = false;
        try {
            restricted = XposedHelpers.getBooleanField(state, "isRestricted");
        } catch (Throwable ignored) {
        }
        return TileColor.colorEnabledTileBackground(card, detail, tileState, restricted);
    }

    private static void logTileBackgroundOnce(Object host, String key, String message) {
        if (!(host instanceof View view)) return;
        if (Boolean.TRUE.equals(ModuleHelper.getViewInfo(view, key))) return;
        ModuleHelper.setViewInfo(view, key, true);
        XposedHelpers.log(message);
    }

    /**
     * Without background blur the plugin paints the tile circle through MiBlur background blend
     * colors on the inner ImageView (applyBlendColor/setIconProgress), not through enabledBg.
     * Replace that consumed config with a single solid SRC_OVER color for enabled normal tiles.
     */
    private static void tintEnabledTileBlend(Object host, Object state, int color, String path) {
        try {
            if (!isEnabledNormalTile(host, state)) return;
            Object icon = XposedHelpers.getObjectField(host, "icon");
            if (!(icon instanceof View iconView)) return;
            Class<?> compat = XposedHelpers.findClassIfExists(
                    "miui.systemui.util.MiBlurCompat", iconView.getClass().getClassLoader());
            if (compat == null) return;
            XposedHelpers.callStaticMethod(compat, "setMiBackgroundBlendColors", iconView,
                    TileColor.solidBlendConfig(color));
            logTileBackgroundOnce(host, "ccBlendTintLogged", "Nuwa CC bg blend applied path=" + path
                    + " state=2 icon=" + iconView.getClass().getSimpleName()
                    + " blendMode=" + TileColor.BLEND_SRC_OVER + " color=" + TileColor.hex(color));
        } catch (Throwable t) {
            logTileBackgroundOnce(host, "ccBlendTintFailLogged", "Nuwa CC bg blend failed path=" + path
                    + " error=" + t.getClass().getSimpleName());
        }
    }

    public static void CCTileColorHook(ClassLoader pluginLoader) {
        int customColor = TileColor.argb(MainModule.mPrefs.getInt("system_cc_tile_enabled_color_custom", 0xff277af7));
        MainModule.resHooks.setThemeValueReplacement("miui.systemui.plugin", "color", "qs_enabled_color", customColor);
        MainModule.resHooks.setThemeValueReplacement("miui.systemui.plugin", "color", "qs_warning_color", customColor);

        boolean explicitIcon = PrefLookup.containsKey(MainModule.mPrefs, "system_cc_tile_enabled_iconcolor_custom");
        int requestedIcon = MainModule.mPrefs.getInt("system_cc_tile_enabled_iconcolor_custom", 0xffffffff);
        int iconColor = TileColor.iconColor(customColor, requestedIcon, explicitIcon);
        boolean cardColorEnabled = MainModule.mPrefs.getBoolean("system_cc_card_enabled_color");
        int cardColor = TileColor.cardBackground(cardColorEnabled,
                MainModule.mPrefs.getInt("system_cc_card_enabled_color_custom", 0xff3482ff),
                TileColor.NATIVE_CARD_ENABLED);
        boolean explicitCardIcon = cardColorEnabled
                && PrefLookup.containsKey(MainModule.mPrefs, "system_cc_card_enabled_iconcolor_custom");
        int cardIconColor = TileColor.iconColor(cardColor,
                MainModule.mPrefs.getInt("system_cc_card_enabled_iconcolor_custom", 0xffffffff), explicitCardIcon);
        XposedHelpers.log("Nuwa CC colors tileBg=" + TileColor.hex(customColor) + " tileIcon=" + TileColor.hex(iconColor)
                + " tileIconExplicit=" + explicitIcon + " cardBg=" + TileColor.hex(cardColor)
                + " cardIcon=" + TileColor.hex(cardIconColor));

        installPanelFeature(pluginLoader, "cc-tile-colors", () -> {
            boolean bgHooked = ModuleHelper.findAndHookMethodSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader,
                    "getActiveBackgroundDrawable", "com.android.systemui.plugins.qs.QSTile$State",
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            Object host = param.getThisObject();
                            Object state = param.getArgs().length > 0 ? param.getArgs()[0] : null;
                            if (isEnabledNormalTile(host, state)) {
                                Object drawable = param.getResult();
                                tintTileBackground(drawable, customColor);
                                logTileBackgroundOnce(host, "ccActiveBgLogged", "Nuwa CC bg active drawable class="
                                        + (drawable == null ? "null" : drawable.getClass().getName())
                                        + " gradient=" + (drawable instanceof GradientDrawable)
                                        + " color=" + TileColor.hex(customColor));
                            }
                        }
                    });
            boolean drawableHooked = ModuleHelper.findAndHookMethodSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader,
                    "getBackgroundDrawable", "com.android.systemui.plugins.qs.QSTile$State",
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            Object host = param.getThisObject();
                            Object state = param.getArgs().length > 0 ? param.getArgs()[0] : null;
                            if (isEnabledNormalTile(host, state)) {
                                Object drawable = param.getResult();
                                tintTileBackground(drawable, customColor);
                                logTileBackgroundOnce(host, "ccBgDrawableLogged", "Nuwa CC bg drawable path class="
                                        + (drawable == null ? "null" : drawable.getClass().getName())
                                        + " gradient=" + (drawable instanceof GradientDrawable)
                                        + " color=" + TileColor.hex(customColor));
                            }
                        }
                    });
            boolean blendHooked = ModuleHelper.findAndHookMethodSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader,
                    "applyBlendColor", "com.android.systemui.plugins.qs.QSTile$State", boolean.class,
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            Object state = param.getArgs().length > 0 ? param.getArgs()[0] : null;
                            tintEnabledTileBlend(param.getThisObject(), state, customColor, "applyBlendColor");
                        }
                    });
            boolean progressHooked = ModuleHelper.findAndHookMethodSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader,
                    "setIconProgress", float.class, new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            Object host = param.getThisObject();
                            try {
                                Object state = XposedHelpers.getObjectField(host, "state");
                                tintEnabledTileBlend(host, state, customColor, "setIconProgress");
                            } catch (Throwable t) {
                                logTileBackgroundOnce(host, "ccBlendTintFailLogged",
                                        "Nuwa CC bg blend failed path=setIconProgress error="
                                                + t.getClass().getSimpleName());
                            }
                        }
                    });
            boolean updateHooked = ModuleHelper.findAndHookMethodSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader,
                    "updateIconInternal", "com.android.systemui.plugins.qs.QSTile$State",
                    boolean.class, boolean.class, boolean.class, boolean.class,
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            Object host = param.getThisObject();
                            Object state = param.getArgs().length > 0 ? param.getArgs()[0] : null;
                            if (!isEnabledNormalTile(host, state)) return;
                            Object enabledBg = ModuleHelper.getObjectFieldSilently(host, "enabledBg");
                            tintTileBackground(enabledBg, customColor);
                            tintEnabledTileBlend(host, state, customColor, "updateIconInternal");
                            logTileBackgroundOnce(host, "ccUpdateBgLogged", "Nuwa CC bg updateIconInternal field="
                                    + (enabledBg == null ? "null" : enabledBg.getClass().getName())
                                    + " blend=" + TileColor.hex(customColor));
                        }
                    });
            boolean iconHooked = ModuleHelper.findAndHookMethodSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader,
                    "updateResources", new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            boolean compactCard = XposedHelpers.getBooleanField(param.getThisObject(), "card");
                            setEnabledTileIconColor(param.getThisObject(), compactCard ? cardIconColor : iconColor);
                        }
                    });
            if (!bgHooked || !drawableHooked || !blendHooked || !progressHooked
                    || !updateHooked || !iconHooked) {
                throw new IllegalStateException("QSTileItemIconView color hooks unavailable");
            }
        });
    }

    private static void logCard(String message) {
        if (!name.monwf.customiuizer.BuildConfig.DEBUG) return;
        try {
            android.util.Log.e("ButianCard", "ButianCard " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianCard " + message);
        } catch (Throwable ignored) {
        }
    }

    /**
     * QSCardItemView paints its enabled background either through MiBlur blend colors on the card
     * view itself (default blur path, Background == null) or through enabledBg GradientDrawable.
     * Recolor only enabled, non-restricted cards when card_enabled_color is explicitly on.
     */
    private static boolean applyEnabledCardColor(Object host, String path, int color,
                                                  boolean blurPath, boolean logSkip) {
        try {
            Object state = ModuleHelper.getObjectFieldSilently(host, "state");
            int stateValue = -1;
            try {
                stateValue = XposedHelpers.getIntField(state, "state");
            } catch (Throwable ignored) {
            }
            boolean restricted = false;
            try {
                restricted = XposedHelpers.getBooleanField(state, "isRestricted");
            } catch (Throwable ignored) {
            }
            if (!TileColor.colorEnabledCardBackground(true, stateValue, restricted)) {
                if (logSkip) {
                    logCard("skip path=" + path + " state=" + stateValue + " restricted=" + restricted
                            + " view=" + host.getClass().getName());
                }
                return false;
            }
            if (blurPath) {
                Class<?> compat = findClassIfExists("miui.systemui.util.MiBlurCompat",
                        host.getClass().getClassLoader());
                if (compat == null) throw new IllegalStateException("MiBlurCompat unavailable");
                XposedHelpers.callStaticMethod(compat, "setMiBackgroundBlendColors", host,
                        TileColor.solidBlendConfig(color));
                logCard("applied path=" + path + " state=2 restricted=false blur=true view="
                        + host.getClass().getName() + " color=" + TileColor.hex(color) + " blendMode="
                        + TileColor.BLEND_SRC_OVER);
                return true;
            }
            Object enabledBg = ModuleHelper.getObjectFieldSilently(host, "enabledBg");
            if (!(enabledBg instanceof Drawable drawable)) {
                logCard("error path=" + path + " enabledBg unavailable view=" + host.getClass().getName());
                return false;
            }
            String observed;
            if (drawable instanceof GradientDrawable gradient) {
                gradient.setColor(color);
                android.content.res.ColorStateList colors = gradient.getColor();
                observed = colors == null ? "null" : TileColor.hex(colors.getDefaultColor());
            } else {
                drawable.setTint(color);
                observed = "tinted";
            }
            logCard("applied path=" + path + " state=2 restricted=false blur=false view="
                    + host.getClass().getName() + " drawable=" + drawable.getClass().getName()
                    + " color=" + observed);
            return true;
        } catch (Throwable t) {
            logCard("error path=" + path + " view=" + (host == null ? "null" : host.getClass().getName())
                    + " exception=" + t.getClass().getName() + ":" + t.getMessage());
            return false;
        }
    }

    private static void applyEnabledCardText(Object host, int primaryColor, int secondaryColor) {
        try {
            Object state = ModuleHelper.getObjectFieldSilently(host, "state");
            int stateValue = -1;
            try {
                stateValue = XposedHelpers.getIntField(state, "state");
            } catch (Throwable ignored) {
            }
            boolean restricted = false;
            try {
                restricted = XposedHelpers.getBooleanField(state, "isRestricted");
            } catch (Throwable ignored) {
            }
            if (!TileColor.colorEnabledCardBackground(true, stateValue, restricted)) return;
            Object binding = ModuleHelper.callMethodSilently(host, "getBinding");
            if (binding == null || binding == ModuleHelper.NOT_EXIST_SYMBOL) return;
            Object title = ModuleHelper.getObjectFieldSilently(binding, "title");
            Object status = ModuleHelper.getObjectFieldSilently(binding, "status");
            if (title instanceof TextView titleView) titleView.setTextColor(primaryColor);
            if (status instanceof TextView statusView) statusView.setTextColor(secondaryColor);
            logCard("text applied state=2 primary=" + TileColor.hex(primaryColor)
                    + " secondary=" + TileColor.hex(secondaryColor)
                    + " titleSet=" + (title instanceof TextView) + " statusSet=" + (status instanceof TextView));
        } catch (Throwable t) {
            logCard("text error=" + t.getClass().getName() + ":" + t.getMessage());
        }
    }

    public static void CCCardColorHook(ClassLoader pluginLoader) {
        boolean cardColorEnabled = MainModule.mPrefs.getBoolean("system_cc_card_enabled_color");
        int customColor = TileColor.argb(MainModule.mPrefs.getInt("system_cc_card_enabled_color_custom", 0xff3482ff));
        int cardColor = TileColor.cardBackground(cardColorEnabled, customColor, TileColor.NATIVE_CARD_ENABLED);
        boolean explicitIcon = cardColorEnabled
                && PrefLookup.containsKey(MainModule.mPrefs, "system_cc_card_enabled_iconcolor_custom");
        int iconColor = TileColor.iconColor(cardColor,
                MainModule.mPrefs.getInt("system_cc_card_enabled_iconcolor_custom", 0xffffffff), explicitIcon);
        logCard("init cardColorEnabled=" + cardColorEnabled + " customColor=" + TileColor.hex(customColor)
                + " effectiveCardBg=" + TileColor.hex(cardColor) + " iconColor=" + TileColor.hex(iconColor)
                + " iconExplicit=" + explicitIcon);

        boolean explicitPrimary = PrefLookup.containsKey(MainModule.mPrefs, "system_cc_card_enabled_primary_textcolor");
        final int primaryColor = explicitPrimary
                ? TileColor.argb(MainModule.mPrefs.getInt("system_cc_card_enabled_primary_textcolor", 0xffffffff))
                : TileColor.readableForeground(cardColor);
        boolean explicitSecondary = PrefLookup.containsKey(MainModule.mPrefs, "system_cc_card_enabled_secondary_textcolor");
        final int secondaryColor = explicitSecondary
                ? TileColor.argb(MainModule.mPrefs.getInt("system_cc_card_enabled_secondary_textcolor", 0x80ffffff))
                : TileColor.secondaryText(primaryColor);

        if (cardColorEnabled) {
            MainModule.resHooks.setThemeValueReplacement("miui.systemui.plugin", "color", "qs_card_enabled_color", customColor);
            MainModule.resHooks.setThemeValueReplacement("miui.systemui.plugin", "color", "qs_card_primary_text_enabled_color", primaryColor);
            MainModule.resHooks.setThemeValueReplacement("miui.systemui.plugin", "color", "qs_card_secondary_text_enabled_color", secondaryColor);
        }

        installPanelFeature(pluginLoader, "cc-card-colors", () -> {
            boolean iconHooked = ModuleHelper.findAndHookMethodSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSCardItemIconView", pluginLoader,
                    "updateResources", new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) throws Throwable {
                            XposedHelpers.setIntField(param.getThisObject(), "defaultIconColor", iconColor);
                            XposedHelpers.setIntField(param.getThisObject(), "miuiCellularTileIconColor", iconColor);
                        }
                    });
            logCard("hook QSCardItemIconView.updateResources=" + iconHooked);
            if (!iconHooked) throw new IllegalStateException("QSCardItemIconView.updateResources unavailable");
            if (cardColorEnabled) {
                boolean blurHooked = ModuleHelper.findAndHookMethodSilently(
                        "miui.systemui.controlcenter.qs.tileview.QSCardItemView", pluginLoader,
                        "updateBlurBlendBackground", boolean.class, new MethodHook() {
                            @Override
                            protected void after(MethodHookParam param) {
                                Object host = param.getThisObject();
                                applyEnabledCardColor(host, "updateBlurBlendBackground", customColor, true, false);
                            }
                        });
                boolean blendAnimHooked = ModuleHelper.findAndHookMethodSilently(
                        "miui.systemui.controlcenter.qs.tileview.QSCardItemView", pluginLoader,
                        "updateBackgroundBlendModeAndColors", float.class, new MethodHook() {
                            @Override
                            protected void after(MethodHookParam param) {
                                Object host = param.getThisObject();
                                applyEnabledCardColor(host, "updateBackgroundBlendModeAndColors", customColor, true, false);
                            }
                        });
                boolean bgHooked = ModuleHelper.findAndHookMethodSilently(
                        "miui.systemui.controlcenter.qs.tileview.QSCardItemView", pluginLoader,
                        "updateDrawableBackground", boolean.class, new MethodHook() {
                            @Override
                            protected void after(MethodHookParam param) {
                                Object host = param.getThisObject();
                                applyEnabledCardColor(host, "updateDrawableBackground", customColor, false, true);
                            }
                        });
                boolean updateHooked = ModuleHelper.findAndHookMethodSilently(
                        "miui.systemui.controlcenter.qs.tileview.QSCardItemView", pluginLoader,
                        "updateBackground", boolean.class, new MethodHook() {
                            @Override
                            protected void after(MethodHookParam param) {
                                Object host = param.getThisObject();
                                boolean blurPath = host instanceof View view && view.getBackground() == null;
                                applyEnabledCardColor(host, "updateBackground", customColor, blurPath, true);
                            }
                        });
                boolean textHooked = ModuleHelper.findAndHookMethodSilently(
                        "miui.systemui.controlcenter.qs.tileview.QSCardItemView", pluginLoader,
                        "updateState", "com.android.systemui.plugins.qs.QSTile$State",
                        boolean.class, boolean.class, new MethodHook() {
                            @Override
                            protected void after(MethodHookParam param) {
                                applyEnabledCardText(param.getThisObject(), primaryColor, secondaryColor);
                            }
                        });
                logCard("hooks QSCardItemView updateBlurBlendBackground=" + blurHooked
                        + " updateBackgroundBlendModeAndColors=" + blendAnimHooked
                        + " updateDrawableBackground=" + bgHooked + " updateBackground=" + updateHooked
                        + " updateStateText=" + textHooked);
                if (!blurHooked || !blendAnimHooked || !bgHooked || !updateHooked || !textHooked) {
                    throw new IllegalStateException("QSCardItemView background hooks unavailable");
                }
            }
        });
    }
    public static void CCSliderColorHook() {
        int customColor = MainModule.mPrefs.getInt("system_cc_slider_progress_color", 0xffffffff);
        MainModule.resHooks.setThemeValueReplacement("miui.systemui.plugin", "color", "toggle_slider_progress_color", customColor);

        int iconColor = MainModule.mPrefs.getInt("system_cc_slider_icon_color", 0xff959595);
        if (iconColor != 0xff959595) {
            MainModule.resHooks.setThemeValueReplacement("miui.systemui.plugin", "color", "toggle_slider_icon_color", iconColor);
        }
    }

    private static final String BRIGHTNESS_SLIDER_LISTENER =
            "miui.systemui.controlcenter.panel.main.brightness.BrightnessSliderController$seekBarListener$1";
    private static final String BRIGHTNESS_PANEL_LISTENER =
            "miui.systemui.controlcenter.panel.secondary.brightness.BrightnessPanelSliderDelegate$seekBarListener$1";
    private static final String BRIGHTNESS_PANEL_ALT_LISTENER =
            "miui.systemui.controlcenter.panel.main.brightness.BrightnessPanelSliderDelegate$seekBarListener$1";
    private static final String BRIGHTNESS_LEGACY_PANEL_LISTENER =
            "miui.systemui.controlcenter.panel.main.brightness.BrightnessPanelSliderController$seekBarListener$1";
    private static final String VOLUME_SLIDER_LISTENER =
            "miui.systemui.controlcenter.panel.main.volume.VolumeSliderController$seekBarListener$1";
    private static final String CC_PLUGIN_INSTANCE =
            "miui.systemui.controlcenter.dagger.ControlCenterPluginInstance";
    private static final String CC_QSHOST = "com.android.systemui.plugins.miui.qs.MiuiQSHost";
    private static final Object seekBarSessionLock = new Object();
    private static final WeakHashMap<SeekBar, CollapseDragState> collapseDragStates = new WeakHashMap<>();
    private static final WeakHashMap<SeekBar, SeekBarTouchState> seekBarTouchStates = new WeakHashMap<>();
    private static boolean seekBarTouchHookInstalled;

    private static final class CollapseDragState {
        boolean tracking;
        boolean cancelled;
        boolean consumed;
    }

    private static final class SeekBarTouchState {
        final float downX;
        final float downY;
        boolean moved;

        SeekBarTouchState(float downX, float downY) {
            this.downX = downX;
            this.downY = downY;
        }
    }

    private static boolean ensureSeekBarTouchHook(ClassLoader loader) {
        if (seekBarTouchHookInstalled) return true;
        synchronized (seekBarSessionLock) {
            if (seekBarTouchHookInstalled) return true;
            if (!ModuleHelper.findAndHookMethodSilently("android.widget.AbsSeekBar", loader,
                    "onTouchEvent", MotionEvent.class, new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (!(param.getThisObject() instanceof SeekBar seekBar)
                                    || param.getArgsCount() < 1
                                    || !(param.getArgs()[0] instanceof MotionEvent event)) return;
                            int action = event.getActionMasked();
                            synchronized (seekBarSessionLock) {
                                if (action == MotionEvent.ACTION_DOWN) {
                                    seekBarTouchStates.put(seekBar, new SeekBarTouchState(event.getX(), event.getY()));
                                } else if (action == MotionEvent.ACTION_MOVE) {
                                    SeekBarTouchState touch = seekBarTouchStates.get(seekBar);
                                    if (touch != null && !touch.moved) {
                                        float dx = event.getX() - touch.downX;
                                        float dy = event.getY() - touch.downY;
                                        int slop = android.view.ViewConfiguration.get(seekBar.getContext()).getScaledTouchSlop();
                                        if (dx * dx + dy * dy > (float) slop * slop) touch.moved = true;
                                    }
                                } else if (action == MotionEvent.ACTION_CANCEL) {
                                    CollapseDragState drag = collapseDragStates.get(seekBar);
                                    if (drag != null) drag.cancelled = true;
                                    seekBarTouchStates.remove(seekBar);
                                    finishBrightnessDragForSeekBar(seekBar);
                                }
                            }
                        }
                    })) return false;
            seekBarTouchHookInstalled = true;
            return true;
        }
    }

    private static boolean hookCollapseSliderListener(ClassLoader loader, String className) {
        Class<?> listenerClass = findClassIfExists(className, loader);
        if (listenerClass == null) return false;
        if (XposedHelpers.findMethodExactIfExists(listenerClass, "onStartTrackingTouch", SeekBar.class) == null
                || XposedHelpers.findMethodExactIfExists(listenerClass, "onProgressChanged",
                SeekBar.class, int.class, boolean.class) == null
                || XposedHelpers.findMethodExactIfExists(listenerClass, "onStopTrackingTouch", SeekBar.class) == null) {
            return false;
        }
        MethodHook startHook = new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                if (!MainModule.mPrefs.getBoolean("system_cc_collapse_after_clicked")
                        || param.getArgsCount() < 1 || !(param.getArgs()[0] instanceof SeekBar seekBar)) return;
                synchronized (seekBarSessionLock) {
                    CollapseDragState drag = new CollapseDragState();
                    drag.tracking = true;
                    collapseDragStates.put(seekBar, drag);
                }
            }
        };
        MethodHook progressHook = new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                if (!MainModule.mPrefs.getBoolean("system_cc_collapse_after_clicked")
                        || param.getArgsCount() < 3 || !(param.getArgs()[0] instanceof SeekBar seekBar)
                        || !Boolean.TRUE.equals(param.getArgs()[2])) return;
                synchronized (seekBarSessionLock) {
                    CollapseDragState drag = collapseDragStates.get(seekBar);
                    if (drag == null) {
                        drag = new CollapseDragState();
                        collapseDragStates.put(seekBar, drag);
                    }
                    drag.tracking = true;
                }
            }
        };
        MethodHook stopHook = new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (param.getArgsCount() < 1 || !(param.getArgs()[0] instanceof SeekBar seekBar)) return;
                finishBrightnessDragForSeekBar(seekBar);
                if (!MainModule.mPrefs.getBoolean("system_cc_collapse_after_clicked")) {
                    synchronized (seekBarSessionLock) {
                        collapseDragStates.remove(seekBar);
                        seekBarTouchStates.remove(seekBar);
                    }
                    return;
                }
                CollapseDragState drag;
                boolean dragged;
                synchronized (seekBarSessionLock) {
                    drag = collapseDragStates.remove(seekBar);
                    SeekBarTouchState touch = seekBarTouchStates.remove(seekBar);
                    dragged = !seekBarTouchHookInstalled || (touch != null && touch.moved);
                }
                if (drag == null || !CollapseRule.stop(drag.tracking && dragged,
                        drag.cancelled, drag.consumed)) return;
                Object host = resolveQSHost(loader);
                if (host == null) return;
                try {
                    XposedHelpers.callMethod(host, "collapsePanels");
                    drag.consumed = true;
                } catch (Throwable t) {
                    XposedHelpers.log("Control center collapse: " + t.getClass().getSimpleName());
                }
            }
        };
        boolean start = ModuleHelper.findAndHookMethodSilently(listenerClass, "onStartTrackingTouch",
                SeekBar.class, startHook);
        boolean progress = ModuleHelper.findAndHookMethodSilently(listenerClass, "onProgressChanged",
                SeekBar.class, int.class, boolean.class, progressHook);
        boolean stop = ModuleHelper.findAndHookMethodSilently(listenerClass, "onStopTrackingTouch",
                SeekBar.class, stopHook);
        return start && progress && stop;
    }

    private static Object resolveQSHost(ClassLoader loader) {
        Class<?> instanceClass = findClassIfExists(CC_PLUGIN_INSTANCE, loader);
        if (instanceClass == null) return null;
        Method provider = XposedHelpers.findMethodExactIfExists(instanceClass, "provideQSHost");
        if (provider == null) {
            Method legacy = null;
            for (Method candidate : instanceClass.getDeclaredMethods()) {
                if (!"provideQSHost".equals(candidate.getName())
                        || !Modifier.isStatic(candidate.getModifiers())
                        || candidate.getParameterCount() != 1) continue;
                Class<?> parameter = candidate.getParameterTypes()[0];
                if (parameter != instanceClass && parameter != Object.class) continue;
                if (legacy != null) return null;
                legacy = candidate;
            }
            if (legacy == null) return null;
            try {
                legacy.setAccessible(true);
                return validQSHost(legacy.invoke(null, new Object[] {null}), loader);
            } catch (Throwable t) {
                return null;
            }
        }
        if (provider.getParameterCount() != 0) return null;
        try {
            Object receiver = null;
            if (!Modifier.isStatic(provider.getModifiers())) {
                receiver = ModuleHelper.getDepInstance(loader, instanceClass.getName());
                if (!instanceClass.isInstance(receiver)) return null;
            }
            return validQSHost(provider.invoke(receiver), loader);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Object validQSHost(Object host, ClassLoader loader) {
        if (host == null) return null;
        Class<?> hostClass = findClassIfExists(CC_QSHOST, loader);
        return hostClass == null || hostClass.isInstance(host) ? host : null;
    }

    public static void CollpaseCCAfterStopSlideHook(ClassLoader pluginLoader) {
        installPanelFeature(pluginLoader, "collapse-slide", () -> {
            ensureSeekBarTouchHook(pluginLoader);
            boolean hooked = hookCollapseSliderListener(pluginLoader, BRIGHTNESS_SLIDER_LISTENER);
            boolean secondary = hookCollapseSliderListener(pluginLoader, BRIGHTNESS_PANEL_LISTENER);
            if (!secondary) secondary = hookCollapseSliderListener(pluginLoader, BRIGHTNESS_PANEL_ALT_LISTENER);
            if (!secondary) secondary = hookCollapseSliderListener(pluginLoader, BRIGHTNESS_LEGACY_PANEL_LISTENER);
            hooked |= secondary;
            hooked |= hookCollapseSliderListener(pluginLoader, VOLUME_SLIDER_LISTENER);
            if (!hooked) throw new IllegalStateException("no slider listeners matched");
        });
    }

    public static void VolumeTimerValuesRes(ClassLoader pluginLoader) {
        ModuleHelper.findAndHookMethod("com.android.systemui.miui.volume.MiuiVolumeTimerDrawableHelper", pluginLoader, "initTimerString", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                String[] mTimeSegmentTitle = new String[11];
                int timerOffId = mContext.getResources().getIdentifier("timer_off", "string", "miui.systemui.plugin");
                int minuteId = mContext.getResources().getIdentifier("timer_30_minutes", "string", "miui.systemui.plugin");
                int hourId = mContext.getResources().getIdentifier("timer_1_hour", "string", "miui.systemui.plugin");
                mTimeSegmentTitle[0] = mContext.getResources().getString(timerOffId);
                mTimeSegmentTitle[1] = mContext.getResources().getString(minuteId, 30);
                mTimeSegmentTitle[2] = mContext.getResources().getString(hourId, 1);
                mTimeSegmentTitle[3] = mContext.getResources().getString(hourId, 2);
                mTimeSegmentTitle[4] = mContext.getResources().getString(hourId, 3);
                mTimeSegmentTitle[5] = mContext.getResources().getString(hourId, 4);
                mTimeSegmentTitle[6] = mContext.getResources().getString(hourId, 5);
                mTimeSegmentTitle[7] = mContext.getResources().getString(hourId, 6);
                mTimeSegmentTitle[8] = mContext.getResources().getString(hourId, 8);
                mTimeSegmentTitle[9] = mContext.getResources().getString(hourId, 10);
                mTimeSegmentTitle[10] = mContext.getResources().getString(hourId, 12);
                XposedHelpers.setObjectField(param.getThisObject(), "mTimeSegmentTitle", mTimeSegmentTitle);
            }
        });
        ModuleHelper.findAndHookMethod("com.android.systemui.miui.volume.TimerItem", pluginLoader, "getTimePos", int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Object timer = XposedHelpers.getObjectField(param.getThisObject(), "mTimerTime");
                float halfTimerWidth = ((int) XposedHelpers.callMethod(timer, "getWidth")) / 2.0f;
                Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                Object mTimerSeekbarWidth = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mTimerSeekbarWidth");
                int seekbarWidthResId;
                if (ModuleHelper.NOT_EXIST_SYMBOL.equals(mTimerSeekbarWidth)) {
                    seekbarWidthResId = mContext.getResources().getIdentifier("miui_volume_timer_seelbar_width", "dimen", "miui.systemui.plugin");
                }
                else {
                    seekbarWidthResId = (int) mTimerSeekbarWidth;
                }
                int mTimerSeekbarMarginLeft = mContext.getResources().getIdentifier("miui_volume_timer_seekbar_margin_left", "dimen", "miui.systemui.plugin");
                float seekWidth = mContext.getResources().getDimension(seekbarWidthResId);
                int marginLeft = mContext.getResources().getDimensionPixelSize(mTimerSeekbarMarginLeft);
                int seg = (int) XposedHelpers.getObjectField(param.getThisObject(), "mDeterminedSegment");
                param.returnAndSkip(seekWidth / 10 * seg + marginLeft - halfTimerWidth);
            }
        });

        MethodHook segHook = new MethodHook() {
            int prevSeg = 0;
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                prevSeg = XposedHelpers.getIntField(param.getThisObject(), "mCurrentSegment");
                if (prevSeg < 3 || (prevSeg == 3 && XposedHelpers.getIntField(param.getThisObject(), "mDeterminedSegment") == 3)) {
                    XposedHelpers.setIntField(param.getThisObject(), "mCurrentSegment", 0);
                }
            }
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                XposedHelpers.setIntField(param.getThisObject(), "mCurrentSegment", prevSeg);
            }
        };

        ModuleHelper.findAndHookMethod("com.android.systemui.miui.volume.MiuiVolumeTimerDrawableHelper", pluginLoader, "updateDrawables", segHook);
    }

    public static void HideRingerModeLayoutHook(ClassLoader pluginLoader) {
        ModuleHelper.findAndHookMethod("com.android.systemui.miui.volume.MiuiVolumeDialogView", pluginLoader, "updateFooterVisibility", boolean.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                boolean show = (boolean) param.getArgs()[0];
                if (show) {
                    boolean isExpanded = (boolean) XposedHelpers.callMethod(param.getThisObject(), "isExpanded");
                    if (isExpanded) {
                        return;
                    }
                    View ringerModeLayout = (View) XposedHelpers.getObjectField(param.getThisObject(), "mRingerModeLayout");
                    ringerModeLayout.setVisibility(View.GONE);
                }
            }
        });
    }

    public static void CCTileCornerHook(ClassLoader pluginLoader) {
        installPanelFeature(pluginLoader, "cc-tile-corner", () -> {
            int cols = Math.max(4, Math.min(6, MainModule.mPrefs.getInt("system_ccgridcolumns", 4)));
            float radiusDp = TileStyle.radiusDp(cols);
            boolean radiusHooked = ModuleHelper.findAndHookMethodSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader,
                    "getCornerRadius", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.returnAndSkip(Helpers.dp2px(radiusDp));
            }
        });
            MethodHook radiusHook = new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Object drawable = param.getResult();
                GradientDrawable gradientDrawable = drawable instanceof GradientDrawable ? (GradientDrawable) drawable : null;
                if (gradientDrawable != null) {
                    gradientDrawable.setCornerRadius(Helpers.dp2px(radiusDp));
                }
            }
        };
            boolean disabledHooked = ModuleHelper.hookAllMethodsSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader,
                    "getDisabledBackgroundDrawable", radiusHook);
            boolean activeHooked = ModuleHelper.hookAllMethodsSilently(
                    "miui.systemui.controlcenter.qs.tileview.QSTileItemIconView", pluginLoader,
                    "getActiveBackgroundDrawable", radiusHook);
            if (!radiusHooked || !disabledHooked || !activeHooked) {
                throw new IllegalStateException("tile corner hooks unavailable");
            }
        });
    }

    private static boolean isSlidingStart = false;
    private static boolean isSliding = false;
    private static float tapStartX = 0;
    private static float tapStartY = 0;
    private static float tapStartPointers = 0;
    private static float tapStartBrightness = 0;
    private static float topMinimumBacklight = 0.0f;
    private static float topMaximumBacklight = 1.0f;
    private static float currentTouchX = 0;
    private static long currentTouchTime = 0;
    private static long currentDownTime = 0;
    private static float currentDownX = 0;
    private static float nextBrightNess = -999;

    public static void StatusBarGesturesHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), "setExpandedHeightInternal", float.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                float mExpandedFraction = XposedHelpers.getFloatField(param.getThisObject(), "mExpandedFraction");
                if (mExpandedFraction > 0.33f) {
                    currentTouchTime = 0;
                    currentTouchX = 0;
                    currentDownTime = 0;
                    currentDownX = 0;
                }
            }
        });

        MethodHook hook = new MethodHook() {
            Object mBrightnessController;
            private int sbHeight = -1;
            @Override
            @SuppressLint("SetTextI18n")
            protected void before(final MethodHookParam param) throws Throwable {
                String clsName = param.getThisObject().getClass().getSimpleName();
                boolean isInControlCenter = "ControlCenterWindowViewImpl".equals(clsName);
                if (isInControlCenter) {
                    if (param.getArgs().length == 2 && (boolean) param.getArgs()[1]) {
                        return ;
                    }
                    Object statusBarStateController = XposedHelpers.getObjectField(param.getThisObject(), "statusBarStateController");
                    int state = (int) XposedHelpers.callMethod(statusBarStateController, "getState");
                    if (state == 1 || state == 2) {
                        return;
                    }
                }
                Context mContext = ((View)param.getThisObject()).getContext();
                Resources res = mContext.getResources();
                if (sbHeight == -1) {
                    sbHeight = res.getDimensionPixelSize(res.getIdentifier("status_bar_height_default", "dimen", "android"));
                }
                MotionEvent event = (MotionEvent)param.getArgs()[0];
                Object mDisplayManager;
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        tapStartX = event.getX();
                        tapStartY = event.getY();
                        isSlidingStart = !isInControlCenter || tapStartY <= sbHeight;
                        tapStartPointers = 1;
                        if (mBrightnessController == null) {
                            if (isInControlCenter) {
                                Class<?> ControlCenterPluginInstance = findClass("miui.systemui.controlcenter.dagger.ControlCenterPluginInstance", param.getThisObject().getClass().getClassLoader());
                                mBrightnessController = XposedHelpers.callStaticMethod(ControlCenterPluginInstance, "provideBrightnessControllerBase");
                            }
                            else {
                                Object mControlCenterController = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.android.systemui.controlcenter.policy.ControlCenterControllerImpl");
                                Object lazyPluginDependenciesManager = ModuleHelper.getObjectFieldByPath(mControlCenterController, "controlCenter.pluginDependenciesManager");
                                Object mControlCenterPluginDependenciesManager = XposedHelpers.callMethod(lazyPluginDependenciesManager, "get");
                                mBrightnessController = XposedHelpers.getObjectField(mControlCenterPluginDependenciesManager, "brightnessController");
                            }
                        }
                        mDisplayManager = XposedHelpers.getObjectField(mBrightnessController, "mDisplayManager");
                        int mDisplayId = mContext.getDisplay().getDisplayId();
                        topMinimumBacklight = (float) XposedHelpers.getObjectField(mBrightnessController, "mMinimumBacklight");
                        topMaximumBacklight = (float) XposedHelpers.getObjectField(mBrightnessController, "mMaximumBacklight");
                        tapStartBrightness = (float) XposedHelpers.callMethod(mDisplayManager, "getBrightness", mDisplayId);
                        if (isSlidingStart) {
                            currentDownTime = currentTimeMillis();
                            currentDownX = tapStartX;
                        }
                        else {
                            currentDownTime = 0;
                            currentDownX = 0;
                        }
                        nextBrightNess = -999;
                        break;
                    case MotionEvent.ACTION_POINTER_DOWN:
                        tapStartPointers = event.getPointerCount();
                        break;
                    case MotionEvent.ACTION_UP:
                        long lastTouchTime = currentTouchTime;
                        float lastTouchX = currentTouchX;
                        currentTouchTime = currentTimeMillis();
                        currentTouchX = event.getX();
                        float mTouchX = currentTouchX;
                        long mTouchTime = currentTouchTime;
                        if (currentTouchTime - lastTouchTime < 250L && Math.abs(currentTouchX - lastTouchX) < 80F) {
                            currentTouchTime = 0L;
                            currentTouchX = 0F;
                            int screenWidth = res.getDisplayMetrics().widthPixels;
                            String actionKey = "system_statusbarcontrols_dt";
                            if (mTouchX * 5 < screenWidth) {
                                actionKey = "system_statusbarcontrols_dt_left";
                            }
                            else if (mTouchX > screenWidth * 0.8) {
                                actionKey = "system_statusbarcontrols_dt_right";
                            }
                            GlobalActions.handleAction(mContext, actionKey);
                        }
                        else if ((mTouchTime - currentDownTime > 600 && mTouchTime - currentDownTime < 4000)
                            && Math.abs(mTouchX - currentDownX) < 80F) {
                            if (MainModule.mPrefs.getBoolean("system_statusbarcontrols_longpress_vibrate")) {
                                boolean ignoreOff = MainModule.mPrefs.getBoolean("system_statusbarcontrols_longpress_vibrate_ignoreoff");
                                Helpers.performStrongVibration(mContext, ignoreOff);
                            }
                            GlobalActions.handleAction(mContext, "system_statusbarcontrols_longpress");
                        }
                        if (nextBrightNess > -10) {
                            mDisplayManager = XposedHelpers.getObjectField(mBrightnessController, "mDisplayManager");
                            int displayId = XposedHelpers.getIntField(mBrightnessController, "mDisplayId");
                            XposedHelpers.callMethod(mDisplayManager, "setBrightness", displayId, nextBrightNess);
                            nextBrightNess = -999;
                        }
                        currentDownTime = 0L;
                        currentDownX = 0;
                    case MotionEvent.ACTION_POINTER_UP:
                    case MotionEvent.ACTION_CANCEL:
                        isSlidingStart = false;
                        isSliding = false;
                        nextBrightNess = -999;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (!isSlidingStart) return;
                        if (event.getY() - tapStartY > sbHeight) {
                            currentDownTime = 0;
                            currentDownX = 0;
                            return;
                        }
                        DisplayMetrics metrics = res.getDisplayMetrics();
                        float delta = event.getX() - tapStartX;
                        if (delta == 0) return;
                        if (!isSliding && Math.abs(delta) > metrics.widthPixels / 10f) isSliding = true;
                        if (!isSliding) return;
                        int opt = MainModule.mPrefs.getStringAsInt(tapStartPointers == 2 ? "system_statusbarcontrols_dual" : "system_statusbarcontrols_single", 1);
                        if (opt == 2) {
                            int sens = MainModule.mPrefs.getStringAsInt("system_statusbarcontrols_sens_bright", 2);
                            float ratio = delta / metrics.widthPixels;
                            ratio = (sens == 1 ? 0.66f : (sens == 3 ? 1.66f : 1.0f)) * ratio * 0.618f;
                            float nextLevel = Math.min(topMaximumBacklight, Math.max(topMinimumBacklight, tapStartBrightness + (topMaximumBacklight - topMinimumBacklight) * ratio));
                            mDisplayManager = XposedHelpers.getObjectField(mBrightnessController, "mDisplayManager");
                            int displayId = XposedHelpers.getIntField(mBrightnessController, "mDisplayId");
                            XposedHelpers.callMethod(mDisplayManager, "setTemporaryBrightness", displayId, nextLevel);
                            nextBrightNess = nextLevel;
                        } else if (opt == 3) {
                            int sens = MainModule.mPrefs.getStringAsInt("system_statusbarcontrols_sens_vol", 2);
                            if (Math.abs(delta) < metrics.widthPixels / ((sens == 1 ? 0.66f : (sens == 3 ? 1.66f : 1.0f)) * 20 * metrics.density)) return;
                            tapStartX = event.getX();
                            AudioManager audioManager = (AudioManager)mContext.getSystemService(Context.AUDIO_SERVICE);
                            audioManager.adjustVolume(delta > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 1 << 12 /* FLAG_FROM_KEY */ | AudioManager.FLAG_SHOW_UI | AudioManager.FLAG_ALLOW_RINGER_MODES | AudioManager.FLAG_VIBRATE);
                        }
                        break;
                }
            }
        };
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.PhoneStatusBarView", lpparam.getClassLoader(), "onInterceptTouchEvent", MotionEvent.class, hook);
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.PhoneStatusBarView", lpparam.getClassLoader(), "onTouchEvent", MotionEvent.class, hook);
        hookControlCenterPlugin(lpparam, pluginLoader ->
                ModuleHelper.findAndHookMethod("miui.systemui.controlcenter.windowview.ControlCenterWindowViewImpl",
                        pluginLoader, "handleMotionEvent", MotionEvent.class, boolean.class, hook));
    }

    public static void HorizMarginHook(PackageReadyParam lpparam) {
        MethodHook horizHook = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                int leftMargin = MainModule.mPrefs.getInt("system_statusbar_horizmargin_left", 16);
                float marginLeft = Helpers.dp2px(leftMargin);
                leftMargin = (int) marginLeft;
                int rightMargin = MainModule.mPrefs.getInt("system_statusbar_horizmargin_right", 16);
                float marginRight = Helpers.dp2px(rightMargin);
                rightMargin = (int) marginRight;
                Insets rawInsets = (Insets) param.getResult();
                param.setResult(Insets.of(leftMargin, rawInsets.top, rightMargin, rawInsets.bottom));
            }
        };
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.StatusBarContentInsetsProvider", lpparam.getClassLoader(), "getStatusBarContentInsetsForCurrentRotation", horizHook);
    }

    public static void HideSignalExtraIconsByOperatorHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllConstructors("com.miui.interfaces.IOperatorCustomizedPolicy$OperatorConfig", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                if (MainModule.mPrefs.getBoolean("system_statusbaricons_volte")) {
                    XposedHelpers.setBooleanField(param.getThisObject(), "hideVolte", true);
                }
                if (MainModule.mPrefs.getBoolean("system_statusbar_mobiletype_single")) {
                    XposedHelpers.setBooleanField(param.getThisObject(), "showMobileDataTypeSingle", true);
                }
                if (MainModule.mPrefs.getBoolean("system_statusbaricons_vowifi")) {
                    XposedHelpers.setBooleanField(param.getThisObject(), "hideVowifi", true);
                }
            }
        });
    }

    public static void HideWifiIconsHook(PackageReadyParam lpparam) {
        Class<?> HiddenWifiIconClass = findClass("com.android.systemui.statusbar.pipeline.wifi.ui.model.WifiIcon$Hidden", lpparam.getClassLoader());
        ModuleHelper.hookAllConstructors("com.android.systemui.statusbar.pipeline.wifi.ui.viewmodel.WifiViewModel", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Object hiddenState = XposedHelpers.getStaticObjectField(HiddenWifiIconClass, "INSTANCE");
                Object wifiIconFlow = ModuleHelper.createReadonlyFlowWithInitValue(hiddenState, lpparam.getClassLoader());
                XposedHelpers.setObjectField(param.getThisObject(), "wifiIcon", wifiIconFlow);
            }
        });
    }

    public static void HideSignalIconsHook(PackageReadyParam lpparam) {
        MobileSignalVisibility.install(lpparam.getClassLoader(),
                MainModule.mPrefs.getBoolean("system_statusbaricons_signal"),
                MainModule.mPrefs.getBoolean("system_statusbaricons_signal_wificonnected"),
                MainModule.mPrefs.getBoolean("system_statusbaricons_sim_nodata"));
    }

    private static boolean checkSlot(String slotName) {
        return "headset".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_headset") ||
            "volume".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_sound") ||
            "zen".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_dnd") ||
            "alarm_clock".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_alarm") ||
            "managed_profile".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_profile") ||
            "vpn".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_vpn") ||
            "airplane".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_airplane") ||
            "nfc".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_nfc") ||
            "second_space".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_secondspace") ||
            "location".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_gps") ||
            "hotspot".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_hotspot") ||
            "no_sim".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_nosims") ||
            "bluetooth_handsfree_battery".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_btbattery") ||
            "ble_unlock_mode".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_ble_unlock") ||
            "bluetooth".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_bluetoothicn") ||
            "hd".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_volte");
    }

    public static void HideStatusBarIconsHook(PackageReadyParam lpparam) {
        MethodHook iconHook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String iconType = (String)param.getArgs()[0];
                if (checkSlot(iconType)) {
                    param.getArgs()[1] = false;
                }
            }
        };
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.ui.StatusBarIconControllerImpl", lpparam.getClassLoader(), "setIconVisibility", String.class, boolean.class, iconHook);
    }


    public static void HideStatusBarIconsFromSystemManagerHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.CommandQueue", lpparam.getClassLoader(), "setIcon", String.class, "com.android.internal.statusbar.StatusBarIcon", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String slotName = (String)param.getArgs()[0];
                if (
                    ("stealth".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_privacy"))
                        || "mute".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_mute")
                        || "speakerphone".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_speaker")
                        || "call_record".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_record")
                        || "wireless_headset".equals(slotName) && MainModule.mPrefs.getBoolean("system_statusbaricons_wireless_headset")
                ){
                    XposedHelpers.setObjectField(param.getArgs()[1], "visible", false);
                }
            }
        });
    }

    private static BatteryIndicator butianBatteryIndicator;
    private static java.lang.ref.WeakReference<FrameLayout> statusWindow = new java.lang.ref.WeakReference<>(null);
    private static java.lang.ref.WeakReference<ViewGroup> shadeWindow = new java.lang.ref.WeakReference<>(null);

    // On nuwa the notification shade is invisible while collapsed. Move the same
    // child to the visible status window. Never register a second indicator.
    private static void moveBatteryIndicator(boolean shade) {
        BatteryIndicator bar = butianBatteryIndicator;
        ViewGroup target = shade ? shadeWindow.get() : statusWindow.get();
        if (bar == null || target == null || bar.getParent() == target) return;
        target.post(() -> {
            if (bar != butianBatteryIndicator || !target.isAttachedToWindow()
                    || bar.getParent() == target || (shade ? shadeWindow.get() : statusWindow.get()) != target
                    || bar.onShade() != shade) return;
            try {
                if (bar.getParent() instanceof ViewGroup old) old.removeView(bar);
                target.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                bar.refreshLayout();
            } catch (RuntimeException ignored) {
                logBattery("window switch unavailable");
            }
        });
    }

    private static void logBattery(String message) {
        if (!name.monwf.customiuizer.BuildConfig.DEBUG) return;
        try {
            android.util.Log.e("ButianBattery", "ButianBattery " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianBattery " + message);
        } catch (Throwable ignored) {
        }
    }

    private static void refreshBatteryIndicatorState(Object central) {
        BatteryIndicator indicator = butianBatteryIndicator;
        if (indicator == null || central == null) return;
        boolean keyguardShowing = false;
        boolean panelExpanded = false;
        try {
            Object keyguard = ModuleHelper.getObjectFieldSilently(central, "mKeyguardStateController");
            if (keyguard != null && keyguard != ModuleHelper.NOT_EXIST_SYMBOL) {
                Object showing = ModuleHelper.getObjectFieldSilently(keyguard, "mShowing");
                if (showing instanceof Boolean) keyguardShowing = (Boolean) showing;
            }
            Object shade = ModuleHelper.getObjectFieldSilently(central, "mShadeSurface");
            if (shade != null && shade != ModuleHelper.NOT_EXIST_SYMBOL) {
                Object expanded = ModuleHelper.callMethodSilently(shade, "isPanelExpanded$1");
                if (expanded instanceof Boolean) panelExpanded = (Boolean) expanded;
            }
            indicator.onKeyguardStateChanged(keyguardShowing);
            indicator.onExpandingChanged(panelExpanded && !keyguardShowing);
            logBattery("state keyguard=" + keyguardShowing + " panelExpanded=" + panelExpanded
                    + " indicatorExpanded=" + (panelExpanded && !keyguardShowing));
        } catch (Throwable t) {
            logBattery("state refresh error=" + t.getClass().getName() + ":" + t.getMessage());
        }
    }

    public static void BatteryIndicatorHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        ModuleHelper.findAndHookMethodSilently("com.android.systemui.statusbar.window.StatusBarWindowView",
                loader, "onAttachedToWindow", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        if (param.getThisObject() instanceof FrameLayout root && root.getDisplay() != null
                                && root.getDisplay().getDisplayId() == 0) {
                            statusWindow = new java.lang.ref.WeakReference<>(root);
                            moveBatteryIndicator(false);
                        }
                    }
                });
        boolean attachHooked = ModuleHelper.findAndHookMethodSilently(StatusBarCls, loader, "start", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                try {
                    Object central = param.getThisObject();
                    Context mContext = (Context) XposedHelpers.getObjectField(central, "mContext");
                    Object controller = XposedHelpers.getObjectField(central, "mNotificationShadeWindowController");
                    Object root = ModuleHelper.getObjectFieldSilently(controller, "mWindowRootView");
                    if (!(root instanceof ViewGroup windowRoot)) {
                        logBattery("attach failed root=" + (root == null ? "null" : root.getClass().getName()));
                        return;
                    }
                    shadeWindow = new java.lang.ref.WeakReference<>(windowRoot);
                    View tagged = butianBatteryIndicator != null ? butianBatteryIndicator :
                            windowRoot.findViewWithTag("butian_battery_indicator");
                    BatteryIndicator indicator;
                    if (tagged instanceof BatteryIndicator existing) {
                        indicator = existing;
                        logBattery("attach reuse existing windowRoot=" + windowRoot.getClass().getName());
                    } else {
                        indicator = new BatteryIndicator(mContext);
                        indicator.setTag("butian_battery_indicator");
                        windowRoot.addView(indicator);
                        indicator.setAdjustViewBounds(false);
                        indicator.init(central);
                        logBattery("attach added windowRoot=" + windowRoot.getClass().getName()
                                + " childCount=" + windowRoot.getChildCount());
                    }
                    butianBatteryIndicator = indicator;
                    XposedHelpers.setAdditionalInstanceField(central, "mBatteryIndicator", indicator);
                    Object mBatteryController = XposedHelpers.getObjectField(central, "mBatteryController");
                    XposedHelpers.setAdditionalInstanceField(mBatteryController, "mBatteryIndicator", indicator);
                    refreshBatteryIndicatorState(central);
                    moveBatteryIndicator(indicator.onShade());
                    try {
                        XposedHelpers.callMethod(mBatteryController, "fireBatteryLevelChanged");
                        XposedHelpers.callMethod(mBatteryController, "firePowerSaveChanged");
                    } catch (Throwable t) {
                        logBattery("initial battery refresh error=" + t.getClass().getName() + ":" + t.getMessage());
                    }
                } catch (Throwable t) {
                    logBattery("attach error=" + t.getClass().getName() + ":" + t.getMessage());
                }
            }
        });
        logBattery("hook CentralSurfacesImpl.start=" + attachHooked);
        final Class<?> panelClass = findClassIfExists("com.android.systemui.shade.NotificationPanelViewController", loader);
        boolean panelHooked = panelClass != null && ModuleHelper.findAndHookMethodSilently(panelClass,
                "updatePanelExpanded$1", new MethodHook() {
                    @Override
                    protected void after(final MethodHookParam param) {
                        if (butianBatteryIndicator == null) return;
                        try {
                            Object panelExpanded = ModuleHelper.callMethodSilently(param.getThisObject(), "isPanelExpanded$1");
                            Object central = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mCentralSurfaces");
                            boolean showing = false;
                            if (central != null && central != ModuleHelper.NOT_EXIST_SYMBOL) {
                                Object keyguard = ModuleHelper.getObjectFieldSilently(central, "mKeyguardStateController");
                                if (keyguard != null && keyguard != ModuleHelper.NOT_EXIST_SYMBOL) {
                                    Object value = ModuleHelper.getObjectFieldSilently(keyguard, "mShowing");
                                    if (value instanceof Boolean) showing = (Boolean) value;
                                }
                            }
                            boolean expanded = panelExpanded instanceof Boolean && (Boolean) panelExpanded;
                            butianBatteryIndicator.onKeyguardStateChanged(showing);
                            butianBatteryIndicator.onExpandingChanged(expanded && !showing);
                            moveBatteryIndicator(butianBatteryIndicator.onShade());
                        } catch (Throwable t) {
                            logBattery("panel update error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logBattery("hook NotificationPanelViewController.updatePanelExpanded$1=" + panelHooked);
        Class<?> keyguardClass = findClassIfExists("com.android.systemui.statusbar.policy.KeyguardStateControllerImpl", loader);
        boolean keyguardHooked = keyguardClass != null && ModuleHelper.findAndHookMethodSilently(keyguardClass,
                "notifyKeyguardState", boolean.class, boolean.class, new MethodHook() {
                    @Override
                    protected void after(final MethodHookParam param) throws Throwable {
                        try {
                            if (butianBatteryIndicator == null) return;
                            boolean showing = XposedHelpers.getBooleanField(param.getThisObject(), "mShowing");
                            butianBatteryIndicator.onKeyguardStateChanged(showing);
                            if (showing) butianBatteryIndicator.onExpandingChanged(false);
                            moveBatteryIndicator(butianBatteryIndicator.onShade());
                            logBattery("keyguard notify showing=" + showing);
                        } catch (Throwable t) {
                            logBattery("keyguard notify error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logBattery("hook KeyguardStateControllerImpl.notifyKeyguardState=" + keyguardHooked);
        boolean darkHooked = ModuleHelper.findAndHookMethodSilently("com.android.systemui.DarkReceiverImpl", loader,
                "onDarkChanged", ArrayList.class, float.class, int.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        try {
                            if (butianBatteryIndicator != null) {
                                butianBatteryIndicator.onDarkModeChanged((float) param.getArgs()[1], (int) param.getArgs()[2]);
                            }
                        } catch (Throwable t) {
                            logBattery("dark update error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logBattery("hook DarkReceiverImpl.onDarkChanged=" + darkHooked);
        boolean levelHooked = ModuleHelper.findAndHookMethodSilently(
                "com.android.systemui.statusbar.policy.MiuiBatteryControllerImpl", loader,
                "fireBatteryLevelChanged", new MethodHook() {
                    @Override
                    protected void after(final MethodHookParam param) {
                        try {
                            BatteryIndicator indicator = butianBatteryIndicator;
                            if (indicator == null) return;
                            indicator.onBatteryLevelChanged(
                                    XposedHelpers.getIntField(param.getThisObject(), "mLevel"),
                                    XposedHelpers.getBooleanField(param.getThisObject(), "mCharging"),
                                    XposedHelpers.getBooleanField(param.getThisObject(), "mCharged"));
                        } catch (Throwable t) {
                            logBattery("battery level update error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logBattery("hook MiuiBatteryControllerImpl.fireBatteryLevelChanged=" + levelHooked);
        boolean saveHooked = ModuleHelper.findAndHookMethodSilently(
                "com.android.systemui.statusbar.policy.BatteryControllerImpl", loader,
                "firePowerSaveChanged", new MethodHook() {
                    @Override
                    protected void after(final MethodHookParam param) {
                        try {
                            BatteryIndicator indicator = butianBatteryIndicator;
                            if (indicator != null) {
                                indicator.onPowerSaveChanged(XposedHelpers.getBooleanField(param.getThisObject(), "mPowerSave"));
                            }
                        } catch (Throwable t) {
                            logBattery("power save update error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logBattery("hook BatteryControllerImpl.firePowerSaveChanged=" + saveHooked);
    }
    public static void TempHideOverlaySystemUIHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.wm.shell.pip.PipTaskOrganizer", lpparam.getClassLoader(), "onTaskAppeared", new MethodHook() {
            private boolean isActListened = false;
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                if (!isActListened) {
                    isActListened = true;
                    IntentFilter intentFilter = new IntentFilter();
                    intentFilter.addAction("miui.intent.TAKE_SCREENSHOT");
                    mContext.registerReceiver(new BroadcastReceiver() {
                        @Override
                        public void onReceive(Context context, Intent intent) {
                            String action = intent.getAction();
                            if (action == null) return;
                            if (action.equals("miui.intent.TAKE_SCREENSHOT")) {
                                boolean state = intent.getBooleanExtra("IsFinished", true);
                                boolean isPip = (boolean) XposedHelpers.callMethod(param.getThisObject(), "isInPip");
                                if (isPip) {
                                    Object mSurfaceControlTransactionFactory = XposedHelpers.getObjectField(param.getThisObject(), "mSurfaceControlTransactionFactory");
                                    SurfaceControl.Transaction transaction = (SurfaceControl.Transaction) XposedHelpers.callMethod(mSurfaceControlTransactionFactory, "getTransaction");
                                    SurfaceControl mLeash = (SurfaceControl) XposedHelpers.getObjectField(param.getThisObject(), "mLeash");
                                    transaction.setVisibility(mLeash, state);
                                    transaction.apply();
                                }
                            }
                        }
                    }, intentFilter, Context.RECEIVER_EXPORTED);
                }
            }
        });
    }

    private static Bitmap processAlbumArt(Context context, Bitmap bitmap) {
        if (context == null || bitmap == null) return bitmap;
        int rescale = MainModule.mPrefs.getStringAsInt("system_albumartonlock_scale", 1);
        boolean grayscale = MainModule.mPrefs.getBoolean("system_albumartonlock_gray");
        if (rescale == 1 && !grayscale) return bitmap;

        Paint paint = new Paint();
        Matrix transformation = new Matrix();
        int width = 0;
        int height = 0;

        if (grayscale) {
            width = bitmap.getWidth();
            height = bitmap.getHeight();

            ColorMatrix matrix = new ColorMatrix();
            matrix.setSaturation(0);
            paint.setColorFilter(new ColorMatrixColorFilter(matrix));
        }

        if (rescale != 1) {
            Display display = ((WindowManager)context.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
            Point point = new Point();
            display.getRealSize(point);
            width = point.x;
            height = point.y;

            float originalWidth = bitmap.getWidth();
            float originalHeight = bitmap.getHeight();
            float scale = rescale == 2 ? Math.min(width / originalWidth, height / originalHeight) : Math.max(width / originalWidth, height / originalHeight);
            float xTranslation = (width - originalWidth * scale) / 2.0f;
            float yTranslation = (height - originalHeight * scale) / 2.0f;

            transformation.postTranslate(xTranslation, yTranslation);
            transformation.preScale(scale, scale);

            paint.setFilterBitmap(true);
        }

        Bitmap processed = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(processed);
        canvas.drawBitmap(bitmap, transformation, paint);
        return processed;
    }

    public static void LockScreenAlbumArtHook(PackageReadyParam lpparam) {
        Class<?> MiuiThemeUtilsClass = findClassIfExists("com.miui.keyguard.utils.MiuiKeyguardUtils", lpparam.getClassLoader());

        ModuleHelper.hookAllConstructors("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                boolean isDefaultLockScreenTheme = (boolean) XposedHelpers.callStaticMethod(MiuiThemeUtilsClass, "isDefaultKeyguardNotTheme");
                if (isDefaultLockScreenTheme) {
                    Object notificationShadeDepthController = XposedHelpers.getObjectField(param.getThisObject(), "mDepthController");
                    ArrayList listeners = (ArrayList) XposedHelpers.getObjectField(notificationShadeDepthController, "listeners");
                    listeners.removeLast();
                    View view = (View) XposedHelpers.getObjectField(param.getThisObject(), "mThemeBackgroundView");
                    view.setAlpha(1.0f);

                    IntentFilter intentFilter = new IntentFilter();
                    intentFilter.addAction(GlobalActions.EVENT_PREFIX + "UPDATE_LS_ALBUM_ART");
                    view.getContext().registerReceiver(new BroadcastReceiver() {
                        @Override
                        public void onReceive(Context context, Intent intent) {
                            String action = intent.getAction();
                            if (action == null) return;
                            if (action.equals(GlobalActions.EVENT_PREFIX + "UPDATE_LS_ALBUM_ART")) {
                                try {
                                    XposedHelpers.callMethod(param.getThisObject(), "updateThemeBackgroundVisibility");
                                }
                                catch (Throwable e) {
                                }
                            }
                        }
                    }, intentFilter, RECEIVER_NOT_EXPORTED);
                }
            }
        });
        final boolean[] screenStates = {false}; // isAod
        MethodHook updateLockscreenHook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                boolean isDefaultLockScreenTheme = (boolean) XposedHelpers.callStaticMethod(MiuiThemeUtilsClass, "isDefaultKeyguardNotTheme");
                if (!isDefaultLockScreenTheme) {
                    return ;
                }
                View view = (View) XposedHelpers.getObjectField(param.getThisObject(), "mThemeBackgroundView");
                boolean isOnShade = (boolean) XposedHelpers.callMethod(param.getThisObject(), "isOnShade");
                if (isOnShade || screenStates[0]) {
                    view.setVisibility(View.GONE);
                }
                else {
                    Object mAlbumArt = XposedHelpers.getAdditionalStaticField(MiuiThemeUtilsClass, "mAlbumArt");
                    if (mAlbumArt != null) {
                        view.setBackground(new BitmapDrawable(view.getContext().getResources(), (Bitmap) mAlbumArt));
                    }
                    view.setVisibility(mAlbumArt != null ? View.VISIBLE : View.GONE);
                }
                param.returnAndSkip(null);
            }
        };
        ModuleHelper.findAndHookMethod("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), "updateThemeBackgroundVisibility", updateLockscreenHook);
        boolean newAnimHook = ModuleHelper.hookAllMethodsSilently("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), "linkageViewAnim$default",  new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                boolean screenOn = (boolean) param.getArgs()[1];
                screenStates[0] = !screenOn;
                XposedHelpers.callMethod(param.getArgs()[0], "updateThemeBackgroundVisibility");
            }
        });
        if (!newAnimHook) {
            ModuleHelper.findAndHookMethod("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), "linkageViewAnim", boolean.class, boolean.class, new MethodHook() {
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    boolean screenOn = (boolean) param.getArgs()[0];
                    screenStates[0] = !screenOn;
                    XposedHelpers.callMethod(param.getThisObject(), "updateThemeBackgroundVisibility");
                }
            });
        }
        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.NotificationMediaManager", lpparam.getClassLoader(), "updateMediaMetaData", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                boolean isDefaultLockScreenTheme = (boolean) XposedHelpers.callStaticMethod(MiuiThemeUtilsClass, "isDefaultKeyguardNotTheme");
                if (!isDefaultLockScreenTheme) {
                    XposedHelpers.setAdditionalStaticField(MiuiThemeUtilsClass, "mAlbumArtSource", null);
                    XposedHelpers.setAdditionalStaticField(MiuiThemeUtilsClass, "mAlbumArt", null);
                    return;
                }
                MediaMetadata mMediaMetadata = (MediaMetadata)XposedHelpers.getObjectField(param.getThisObject(), "mMediaMetadata");
                Bitmap art = null;
                if (mMediaMetadata != null) {
                    art = mMediaMetadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
                    if (art == null) art = mMediaMetadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                    if (art == null) art = mMediaMetadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                }
                Bitmap mAlbumArt = (Bitmap)XposedHelpers.getAdditionalStaticField(MiuiThemeUtilsClass, "mAlbumArtSource");
                try {
                    if (art == null && mAlbumArt == null) return;
                    if (art != null && art.sameAs(mAlbumArt)) return;
                } catch (Throwable ignore) {}
                XposedHelpers.setAdditionalStaticField(MiuiThemeUtilsClass, "mAlbumArtSource", art);

                int blur = MainModule.mPrefs.getInt("system_albumartonlock_blur", 0);
                Bitmap blurArt = processAlbumArt(mContext, art != null && blur > 0 ? Helpers.fastBlur(art, blur + 1) : art);
                XposedHelpers.setAdditionalStaticField(MiuiThemeUtilsClass, "mAlbumArt", blurArt);

                Intent updateAlbumWallpaper = new Intent(GlobalActions.EVENT_PREFIX + "UPDATE_LS_ALBUM_ART");
                updateAlbumWallpaper.setPackage("com.android.systemui");
                mContext.sendBroadcast(updateAlbumWallpaper);

                if (blurArt != null) {
                    Intent updateFakeWallpaper = new Intent("miui.intent.action.LOCK_WALLPAPER_CHANGED");
                    updateFakeWallpaper.setPackage("com.android.systemui");
                    WallpaperColors fromBitmap = WallpaperColors.fromBitmap(blurArt);
                    boolean isWallpaperColorLight = (fromBitmap.getColorHints() & 1) == 1;
                    updateFakeWallpaper.putExtra("is_wallpaper_color_light", isWallpaperColorLight);
                    mContext.sendBroadcast(updateFakeWallpaper);
                }
            }
        });
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.NotificationMediaManager", lpparam.getClassLoader(), "dispatchUpdateMediaMetaData", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                boolean isDefaultLockScreenTheme = (boolean) XposedHelpers.callStaticMethod(MiuiThemeUtilsClass, "isDefaultKeyguardNotTheme");
                if (isDefaultLockScreenTheme) {
                    Object mMediaController = XposedHelpers.getObjectField(param.getThisObject(), "mMediaController");
                    if (mMediaController == null) {
                        XposedHelpers.setAdditionalStaticField(MiuiThemeUtilsClass, "mAlbumArtSource", null);
                        XposedHelpers.setAdditionalStaticField(MiuiThemeUtilsClass, "mAlbumArt", null);
                    }
                    Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                    Intent updateAlbumWallpaper = new Intent(GlobalActions.EVENT_PREFIX + "UPDATE_LS_ALBUM_ART");
                    updateAlbumWallpaper.setPackage("com.android.systemui");
                    mContext.sendBroadcast(updateAlbumWallpaper);
                }
            }
        });
    }

    public static void SecureQSTilesHook(PackageReadyParam lpparam) {
        MethodHook clickHook = new MethodHook(XposedInterface.PRIORITY_HIGHEST) {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String tileName = (String) XposedHelpers.getObjectField(param.getThisObject(), "mTileSpec");
                String name = tileName;
                if (name.startsWith("intent(")) name = "intent";
                else if (name.startsWith("custom(")) name = "custom";
                final HashSet<String> secureTitles = new HashSet<String>();
                if (MainModule.mPrefs.getBoolean("system_secureqs_wifi")) secureTitles.add("wifi");
                if (MainModule.mPrefs.getBoolean("system_secureqs_bt")) secureTitles.add("bt");
                if (MainModule.mPrefs.getBoolean("system_secureqs_mobiledata")) secureTitles.add("cell");
                if (MainModule.mPrefs.getBoolean("system_secureqs_airplane")) secureTitles.add("airplane");
                if (MainModule.mPrefs.getBoolean("system_secureqs_location")) secureTitles.add("gps");
                if (MainModule.mPrefs.getBoolean("system_secureqs_hotspot")) secureTitles.add("hotspot");
                if (MainModule.mPrefs.getBoolean("system_secureqs_nfc")) secureTitles.add("nfc");
                if (MainModule.mPrefs.getBoolean("system_secureqs_sync")) secureTitles.add("sync");
                if (MainModule.mPrefs.getBoolean("system_secureqs_custom")) {
                    secureTitles.add("intent");
                    secureTitles.add("custom");
                }
                if (secureTitles.contains(name)) {
                    Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                    KeyguardManager kgMgr = (KeyguardManager)mContext.getSystemService(Context.KEYGUARD_SERVICE);
                    if (!kgMgr.isKeyguardLocked() || !kgMgr.isKeyguardSecure()) return;
                    Object activityStater = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.android.systemui.plugins.ActivityStarter");
                    XposedHelpers.callMethod(activityStater, "postQSRunnableDismissingKeyguard", true, new Runnable() {
                        public void run() {
                            boolean keepOpened = MainModule.mPrefs.getBoolean("system_secureqs_keepopened");
                            if (keepOpened) {
                                Handler handler = new Handler(mContext.getMainLooper());
                                handler.postDelayed(() -> {
                                    Intent openCCIntent = new Intent(GlobalActions.ACTION_PREFIX + "ExpandSettings");
                                    openCCIntent.setPackage("com.android.systemui");
                                    mContext.sendBroadcast(openCCIntent);
                                }, 800);
                            }
                        }
                    });
                    Object mStatusBar = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.android.systemui.statusbar.CommandQueue");
                    XposedHelpers.callMethod(mStatusBar, "animateCollapsePanels", 0, false);
                    param.returnAndSkip(null);
                }
            }
        };
        ModuleHelper.hookAllMethods("com.android.systemui.qs.tileimpl.QSTileImpl", lpparam.getClassLoader(), "click", clickHook);
        ModuleHelper.hookAllMethods("com.android.systemui.qs.tileimpl.QSTileImpl", lpparam.getClassLoader(), "longClick", clickHook);
        ModuleHelper.hookAllMethods("com.android.systemui.qs.tileimpl.QSTileImpl", lpparam.getClassLoader(), "secondaryClick", clickHook);
    }

    public static void ExtendedPowerMenuHook(PackageReadyParam lpparam) {
        int fastbootTitleId = MainModule.resHooks.addFakeResource( "epm_fastboot_title", R.string.system_epm_action_fastboot_title, "string");
        int recoveryTitleId = MainModule.resHooks.addFakeResource( "epm_recovery_title", R.string.system_epm_action_recovery_title, "string");

        final int[] actionId = {-1};
        Class<?> DialogClass = findClass("com.android.systemui.globalactions.GlobalActionsDialogLite", lpparam.getClassLoader());
        ModuleHelper.findAndHookConstructor("com.android.systemui.globalactions.GlobalActionsDialogLite$SinglePressAction", lpparam.getClassLoader(), DialogClass, int.class, int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (actionId[0] == 1) {
                    param.getArgs()[2] = fastbootTitleId;
                }
                else if (actionId[0] == 2) {
                    param.getArgs()[2] = recoveryTitleId;
                }
            }
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                actionId[0] = -1;
            }
        });
        Class<?> PowerAtionClass = findClass("com.android.systemui.globalactions.GlobalActionsDialogLite$PowerOptionsAction", lpparam.getClassLoader());
        ModuleHelper.findAndHookMethod("com.android.systemui.globalactions.GlobalActionsDialogLite", lpparam.getClassLoader(), "createActionItems", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                ArrayList mItems = (ArrayList) XposedHelpers.getObjectField(param.getThisObject(), "mItems");
                actionId[0] = 1;
                Object fastbootAction = XposedHelpers.newInstance(PowerAtionClass, param.getThisObject());
                actionId[0] = 2;
                Object recoveryAction = XposedHelpers.newInstance(PowerAtionClass, param.getThisObject());
                mItems.add(fastbootAction);
                mItems.add(recoveryAction);
            }
        });

        ModuleHelper.findAndHookMethod(PowerAtionClass, "onPress", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                int mMessageResId = XposedHelpers.getIntField(param.getThisObject(), "mMessageResId");
                if (mMessageResId == fastbootTitleId || mMessageResId == recoveryTitleId) {
                    Object actionsDialog = XposedHelpers.getSurroundingThis(param.getThisObject());
                    Context mContext = (Context)XposedHelpers.getObjectField(actionsDialog, "mContext");
                    Resources modRes = ModuleHelper.getModuleRes(mContext);
                    Class<?> SystemUIDialogClass = findClass("com.android.systemui.statusbar.phone.SystemUIDialog", lpparam.getClassLoader());
                    AlertDialog confirmDlg = (AlertDialog) XposedHelpers.newInstance(SystemUIDialogClass, mContext);
                    confirmDlg.setTitle(
                        modRes.getString(
                            mMessageResId == recoveryTitleId
                                ? R.string.system_epm_action_recovery_confirm_title
                                : R.string.system_epm_action_fastboot_confirm_title
                        )
                    );
                    confirmDlg.setButton(-1, Resources.getSystem().getString(android.R.string.ok), new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface dialog, int whichButton) {
                            PowerManager pm = (PowerManager)mContext.getSystemService(Context.POWER_SERVICE);
                            Object mService = XposedHelpers.getObjectField(pm, "mService");
                            if (mMessageResId == recoveryTitleId) {
                                XposedHelpers.callMethod(mService, "reboot", false, "recovery", false);
                            } else {
                                XposedHelpers.callMethod(mService, "reboot", false, "bootloader", false);
                            }
                        }
                    });
                    confirmDlg.setButton(-2, Resources.getSystem().getString(android.R.string.cancel), new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface dialog, int whichButton) {}
                    });
                    confirmDlg.show();
                    param.returnAndSkip(null);
                }
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.plugins.PluginEnablerImpl", lpparam.getClassLoader(), "isEnabled", ComponentName.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                ComponentName componentName = (ComponentName) param.getArgs()[0];
                if (componentName.getClassName().contains("GlobalActions")) {
                    param.returnAndSkip(false);
                }
            }
        });
    }

    public static void HideDismissViewHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), "getShowDismissView", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.returnAndSkip(false);
            }
        });
    }

    public static void HideNoficationAccessIconHook(PackageReadyParam lpparam) {
        MethodHook hideViewHook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                View mShortCut = (View) XposedHelpers.getObjectField(param.getThisObject(), "mShortCut");
                if (mShortCut != null) {
                    mShortCut.setVisibility(View.GONE);
                    param.returnAndSkip(null);
                }
            }
        };
        ModuleHelper.findAndHookMethod("com.android.systemui.qs.MiuiQSHeaderView", lpparam.getClassLoader(), "updateShortCutVisibility", hideViewHook);
        Class<?> NotificationHeaderViewClass = findClass("com.android.systemui.qs.MiuiNotificationHeaderView", lpparam.getClassLoader());
        Method updateResourcesMethod = ModuleHelper.findFirstMethodByName(NotificationHeaderViewClass, "updateShortCutVisibility");
        if (updateResourcesMethod != null) {
            ModuleHelper.hookMethod(updateResourcesMethod, hideViewHook);
        }
//        ModuleHelper.findAndHookMethod("com.android.systemui.qs.MiuiNotificationHeaderView", lpparam.getClassLoader(), "updateLayout", new MethodHook() {
//            @Override
//            protected void after(final MethodHookParam param) throws Throwable {
//                View mShortCut = (View) XposedHelpers.getObjectField(param.getThisObject(), "mShortCut");
//                if (mShortCut != null) {
//                    mShortCut.setVisibility(View.GONE);
//                }
//            }
//        });
    }
    public static void HideNoNotificationsHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.stack.NotificationStackScrollLayout", lpparam.getClassLoader(), "updateEmptyShadeView", boolean.class, boolean.class, boolean.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                View mEmptyShadeView = (View)XposedHelpers.getObjectField(param.getThisObject(), "mEmptyShadeView");
                mEmptyShadeView.setOnClickListener(null);
                XposedHelpers.callMethod(mEmptyShadeView, "setVisible", false, false);
                param.returnAndSkip(null);
            }
        });
    }

    public static void ReplaceShortcutAppHook(PackageReadyParam lpparam) {
        MethodHook openAppHook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Context mContext = ModuleHelper.findContext(lpparam);
                int user = 0;
                String pkgAppName = "";
                if (param.getMember().getName().equals("startCalendarApp")) {
                    user = MainModule.mPrefs.getInt("system_calendar_app_user", 0);
                    pkgAppName = MainModule.mPrefs.getString("system_calendar_app", "");
                }
                else if (param.getMember().getName().equals("startClockApp")) {
                    user = MainModule.mPrefs.getInt("system_clock_app_user", 0);
                    pkgAppName = MainModule.mPrefs.getString("system_clock_app", "");
                }
                else if (param.getMember().getName().equals("startSettingsApp")) {
                    user = MainModule.mPrefs.getInt("system_shortcut_app_user", 0);
                    pkgAppName = MainModule.mPrefs.getString("system_shortcut_app", "");
                }
                if (pkgAppName != null && !pkgAppName.equals("")) {
                    String[] pkgAppArray = pkgAppName.split("\\|");
                    if (pkgAppArray.length < 2) return;

                    ComponentName name = new ComponentName(pkgAppArray[0], pkgAppArray[1]);
                    Intent intent = new Intent(Intent.ACTION_MAIN);
                    intent.addCategory(Intent.CATEGORY_LAUNCHER);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                    intent.setComponent(name);
                    if (user != 0) {
                        try {
                            Object mStatusBar = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.android.systemui.statusbar.phone.CentralSurfaces");
                            XposedHelpers.callMethod(mStatusBar, "collapsePanels");
                            XposedHelpers.callMethod(mContext, "startActivityAsUser", intent, XposedHelpers.newInstance(UserHandle.class, user));
                        } catch (Throwable t) {
                            XposedHelpers.log(t);
                        }
                    } else {
                        Object activiyStarter = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.android.systemui.plugins.ActivityStarter");
                        XposedHelpers.callMethod(activiyStarter, "startActivity", intent, true);
                    }
                    param.returnAndSkip(null);
                }
            }
        };
        if (!MainModule.mPrefs.getString("system_shortcut_app", "").equals("")) {
            ModuleHelper.findAndHookMethod("com.miui.systemui.util.CommonUtil", lpparam.getClassLoader(), "startSettingsApp", openAppHook);
        }
        if (!MainModule.mPrefs.getString("system_calendar_app", "").equals("")) {
            ModuleHelper.findAndHookMethod("com.miui.systemui.util.CommonUtil", lpparam.getClassLoader(), "startCalendarApp", Context.class, openAppHook);
        }
        if (!MainModule.mPrefs.getString("system_clock_app", "").equals("")) {
            ModuleHelper.findAndHookMethod("com.miui.systemui.util.CommonUtil", lpparam.getClassLoader(), "startClockApp", openAppHook);
        }
    }
    public static void StatusBarStyleBatteryIconHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.views.MiuiBatteryMeterView", lpparam.getClassLoader(), "updateAll$1", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                LinearLayout batteryView = (LinearLayout) param.getThisObject();
                TextView mBatteryTextDigitView = (TextView) XposedHelpers.getObjectField(param.getThisObject(), "mBatteryTextDigitView");
                TextView mBatteryPercentView = (TextView) XposedHelpers.getObjectField(param.getThisObject(), "mBatteryPercentView");
                TextView mBatteryPercentMarkView = (TextView) XposedHelpers.getObjectField(param.getThisObject(), "mBatteryPercentMarkView");
                if (MainModule.mPrefs.getBoolean("system_statusbaricons_swap_batteryicon_percentage")) {
                    batteryView.removeView(mBatteryPercentView);
                    batteryView.removeView(mBatteryPercentMarkView);
                    batteryView.addView(mBatteryPercentMarkView, 0);
                    batteryView.addView(mBatteryPercentView, 0);
                }
                float fontSize = MainModule.mPrefs.getInt("system_statusbar_batterystyle_fontsize", 15) * 0.5f;
                if (fontSize > 7.5) {
                    mBatteryTextDigitView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, fontSize);
                    mBatteryPercentView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, fontSize);
                }
                fontSize = MainModule.mPrefs.getInt("system_statusbar_batterystyle_mark_fontsize", 15) * 0.5f;
                if (fontSize > 7.5) {
                    mBatteryPercentMarkView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, fontSize);
                }
                if (MainModule.mPrefs.getBoolean("system_statusbar_batterystyle_bold")) {
                    mBatteryTextDigitView.setTypeface(Typeface.DEFAULT_BOLD);
                    mBatteryPercentView.setTypeface(Typeface.DEFAULT_BOLD);
                }
                Resources res = batteryView.getResources();
                int leftMargin = MainModule.mPrefs.getInt("system_statusbar_batterystyle_leftmargin", 0);
                leftMargin = (int)TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    leftMargin * 0.5f,
                    res.getDisplayMetrics()
                );
                int rightMargin = MainModule.mPrefs.getInt("system_statusbar_batterystyle_rightmargin", 0);
                rightMargin = (int) TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    rightMargin * 0.5f,
                    res.getDisplayMetrics()
                );
                int topMargin = 0;
                int verticalOffset = MainModule.mPrefs.getInt("system_statusbar_batterystyle_verticaloffset", 8);
                if (verticalOffset != 8) {
                    float marginTop = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        (verticalOffset - 8) * 0.5f,
                        res.getDisplayMetrics()
                    );
                    topMargin = (int) marginTop;
                }
                int digitRightMargin = 0;
                int markRightMargin = 0;
                if (MainModule.mPrefs.getBoolean("system_statusbaricons_battery4")) {
                    digitRightMargin = rightMargin;
                }
                else {
                    markRightMargin = rightMargin;
                }
                if (leftMargin > 0 || topMargin != 8 || digitRightMargin > 0) {
                    mBatteryPercentView.setPaddingRelative(leftMargin, topMargin, digitRightMargin, 0);
                }

                verticalOffset = MainModule.mPrefs.getInt("system_statusbar_batterystyle_mark_verticaloffset", 17);
                if (verticalOffset < 17) {
                    float marginTop = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        (verticalOffset - 8) * 0.5f,
                        res.getDisplayMetrics()
                    );
                    topMargin = (int) marginTop;
                }
                if (verticalOffset < 17 || markRightMargin > 0) {
                    mBatteryPercentMarkView.setPaddingRelative(0, topMargin, markRightMargin, 0);
                }
            }
        });
    }
    public static void ForceClockUseSystemFontsHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.clock.MiuiBaseClock", lpparam.getClassLoader(), "updateViewsTextSize", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                TextView mTimeText = (TextView) XposedHelpers.getObjectField(param.getThisObject(), "mTimeText");
                mTimeText.setTypeface(Typeface.DEFAULT);
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.clock.MiuiLeftTopLargeClock", lpparam.getClassLoader(), "onLanguageChanged", String.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                TextView mTimeText = (TextView) XposedHelpers.getObjectField(param.getThisObject(), "mCurrentDateLarge");
                mTimeText.setTypeface(Typeface.DEFAULT);
            }
        });
    }
    private static final String MIUI_SCREENSHOT = "miui.intent.TAKE_SCREENSHOT";
    private static final String MIUI_INTERNAL_PERMISSION = "miui.permission.USE_INTERNAL_GENERAL_API";
    private static final long SCREENSHOT_VISIBILITY_TIMEOUT_MS = 2500L;

    public static void HideStatusBarWhenCaptureHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.fragment.CollapsedStatusBarFragment",
                lpparam.getClassLoader(), "onViewCreated", View.class, Bundle.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        registerScreenshotVisibility((View) param.getArgs()[0]);
                    }
                });
    }

    private static void registerScreenshotVisibility(View view) {
        ScreenshotVisibility receiver = new ScreenshotVisibility(view);
        try {
            view.getContext().registerReceiver(receiver, new IntentFilter(MIUI_SCREENSHOT),
                    MIUI_INTERNAL_PERMISSION, null, Context.RECEIVER_EXPORTED);
            view.addOnAttachStateChangeListener(receiver);
        } catch (RuntimeException error) {
            XposedHelpers.log("Unable to register the screenshot visibility receiver: " + error.getClass().getSimpleName());
        }
    }

    private static final class ScreenshotVisibility extends BroadcastReceiver
            implements View.OnAttachStateChangeListener {
        private final View view;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Runnable restore = this::restoreVisibility;
        private Integer previousVisibility;

        ScreenshotVisibility(View view) {
            this.view = view;
        }

        @Override
        public void onReceive(Context context, Intent intent) {
            if (!MIUI_SCREENSHOT.equals(intent.getAction())) return;
            if (intent.getBooleanExtra("IsFinished", true)) {
                restoreVisibility();
                return;
            }
            if (previousVisibility == null) previousVisibility = view.getVisibility();
            view.setVisibility(View.INVISIBLE);
            handler.removeCallbacks(restore);
            handler.postDelayed(restore, SCREENSHOT_VISIBILITY_TIMEOUT_MS);
        }

        private void restoreVisibility() {
            handler.removeCallbacks(restore);
            if (previousVisibility == null) return;
            if (view.getVisibility() == View.INVISIBLE) view.setVisibility(previousVisibility);
            previousVisibility = null;
        }

        @Override
        public void onViewAttachedToWindow(View view) {
        }

        @Override
        public void onViewDetachedFromWindow(View view) {
            restoreVisibility();
            view.removeOnAttachStateChangeListener(this);
            view.getContext().unregisterReceiver(this);
        }
    }

    public static void HideNavBarBeforeScreenshotHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        Class<?> navigation = findClassIfExists("com.android.systemui.navigationbar.views.NavigationBarView", loader);
        if (navigation == null) navigation = findClassIfExists("com.android.systemui.navigationbar.NavigationBarView", loader);
        if (navigation == null) return;
        ModuleHelper.findAndHookMethod(navigation, "onFinishInflate", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        if (param.getThisObject() instanceof View view) registerScreenshotVisibility(view);
                    }
                });
    }

    @SuppressLint("StaticFieldLeak")
    private static TextView mPct = null;
    private static void initPct(ViewGroup container, int source) {
        Context context = container.getContext();
        Resources res = context.getResources();
        if (mPct == null) {
            mPct = new TextView(container.getContext());
            mPct.setTextSize(TypedValue.COMPLEX_UNIT_SP, 40);
            mPct.setGravity(Gravity.CENTER);
            float density = res.getDisplayMetrics().density;
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(MainModule.mPrefs.getInt("system_showpct_top", 28) * density);
            lp.gravity = Gravity.CENTER_HORIZONTAL|Gravity.TOP;
            mPct.setPadding(Math.round(20 * density), Math.round(10 * density), Math.round(18 * density), Math.round(12 * density));
            mPct.setLayoutParams(lp);
            try {
                Resources modRes = ModuleHelper.getModuleRes(context);
                mPct.setTextColor(modRes.getColor(R.color.color_on_surface_variant, context.getTheme()));
                mPct.setBackground(ResourcesCompat.getDrawable(modRes, R.drawable.input_background, context.getTheme()));
            }
            catch (Throwable err) {
                XposedHelpers.log(err);
            }
            container.addView(mPct);
        }
        mPct.setTag(source);
        mPct.setVisibility(View.GONE);
    }

    private static void removePct(TextView mPctText) {
        if (mPctText != null) {
            mPctText.setVisibility(View.GONE);
            ViewGroup p = (ViewGroup) mPctText.getParent();
            p.removeView(mPctText);
            mPct = null;
        }
    }

    private static final Object brightnessReadoutLock = new Object();
    private static final WeakHashMap<SeekBar, Long> brightnessDragTokens = new WeakHashMap<>();
    private static long nextBrightnessReadoutToken = 1L;
    private static BrightnessReadout brightnessReadout;

    private static final class BrightnessReadout {
        final long token;
        final TextView view;

        BrightnessReadout(long token, TextView view) {
            this.token = token;
            this.view = view;
        }
    }

    private static BrightnessReadout startBrightnessReadout(SeekBar seekBar) {
        synchronized (brightnessReadoutLock) {
            View rootObject = seekBar.getRootView();
            if (!(rootObject instanceof FrameLayout root) || !root.isAttachedToWindow()) return null;
            removeBrightnessReadoutLocked(brightnessReadout);
            brightnessDragTokens.clear();
            Context context = root.getContext();
            Resources res = context.getResources();
            float density = res.getDisplayMetrics().density;
            TextView text = new TextView(context);
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 40);
            text.setGravity(Gravity.CENTER);
            int topDp = Math.max(0, Math.min(50, MainModule.mPrefs.getInt("system_showpct_top", 26)));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            int[] origin = new int[2];
            root.getLocationOnScreen(origin);
            android.view.WindowInsets insets = root.getRootWindowInsets();
            int reserved = insets == null ? 0 : insets.getInsetsIgnoringVisibility(
                    android.view.WindowInsets.Type.statusBars() | android.view.WindowInsets.Type.displayCutout()).top;
            int heightId = res.getIdentifier("status_bar_height", "dimen", "android");
            if (heightId != 0) reserved = Math.max(reserved, res.getDimensionPixelSize(heightId));
            lp.topMargin = SliderReadout.topMargin(topDp, density, reserved, origin[1] + root.getPaddingTop());
            text.setElevation(32 * density);
            lp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.TOP;
            text.setPadding(Math.round(20 * density), Math.round(10 * density),
                    Math.round(18 * density), Math.round(12 * density));
            text.setLayoutParams(lp);
            try {
                Resources modRes = ModuleHelper.getModuleRes(context);
                text.setTextColor(modRes.getColor(R.color.color_on_surface_variant, context.getTheme()));
                text.setBackground(ResourcesCompat.getDrawable(modRes, R.drawable.input_background, context.getTheme()));
            } catch (Throwable err) {
                XposedHelpers.log(err);
            }
            long token = nextBrightnessReadoutToken++;
            if (token <= 0) {
                nextBrightnessReadoutToken = 1L;
                token = nextBrightnessReadoutToken++;
            }
            BrightnessReadout readout = new BrightnessReadout(token, text);
            text.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View view) {}

                @Override
                public void onViewDetachedFromWindow(View view) {
                    synchronized (brightnessReadoutLock) {
                        if (brightnessReadout != null && brightnessReadout.view == view) {
                            brightnessReadout = null;
                        }
                    }
                    view.removeOnAttachStateChangeListener(this);
                }
            });
            Integer initial = SliderReadout.percent(seekBar.getProgress(), seekBar.getMax());
            text.setText(initial == null ? "" : initial + "%");
            root.addView(text);
            brightnessReadout = readout;
            brightnessDragTokens.put(seekBar, token);
            return readout;
        }
    }

    private static void removeBrightnessReadoutLocked(BrightnessReadout readout) {
        if (readout == null) return;
        if (brightnessReadout == readout) brightnessReadout = null;
        if (readout.view.getParent() instanceof ViewGroup parent) parent.removeView(readout.view);
    }

    private static void finishBrightnessDragForSeekBar(SeekBar seekBar) {
        if (seekBar == null) return;
        Long event;
        synchronized (brightnessReadoutLock) {
            event = brightnessDragTokens.remove(seekBar);
        }
        if (event != null) finishBrightnessReadout(event);
    }

    private static void finishBrightnessReadout(long event) {
        synchronized (brightnessReadoutLock) {
            BrightnessReadout current = brightnessReadout;
            if (current == null || !SliderReadout.owns(current.token, event)) return;
            removeBrightnessReadoutLocked(current);
        }
    }

    private static boolean hookBrightnessSliderListener(ClassLoader loader, String className) {
        Class<?> listenerClass = findClassIfExists(className, loader);
        if (listenerClass == null) return false;
        if (XposedHelpers.findMethodExactIfExists(listenerClass, "onStartTrackingTouch", SeekBar.class) == null
                || XposedHelpers.findMethodExactIfExists(listenerClass, "onStopTrackingTouch", SeekBar.class) == null) {
            return false;
        }
        MethodHook startHook = new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                if (!MainModule.mPrefs.getBoolean("system_showpct")
                        || param.getArgsCount() < 1 || !(param.getArgs()[0] instanceof SeekBar seekBar)) return;
                try {
                    startBrightnessReadout(seekBar);
                } catch (Throwable t) {
                    XposedHelpers.log("Brightness readout start: " + t.getClass().getSimpleName());
                }
            }
        };
        MethodHook stopHook = new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (param.getArgsCount() < 1 || !(param.getArgs()[0] instanceof SeekBar seekBar)) return;
                finishBrightnessDragForSeekBar(seekBar);
            }
        };
        // Some main-panel drags deliver progress without a fresh start callback.
        // Only a real user drag can acquire ownership. Never let an old slider displace another.
        ModuleHelper.findAndHookMethodSilently(listenerClass, "onProgressChanged", SeekBar.class,
                int.class, boolean.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        if (!(param.getArgs()[0] instanceof SeekBar seekBar) || !Boolean.TRUE.equals(param.getArgs()[2])
                                || !MainModule.mPrefs.getBoolean("system_showpct")) return;
                        synchronized (seekBarSessionLock) {
                            SeekBarTouchState touch = seekBarTouchStates.get(seekBar);
                            if (touch == null || !touch.moved) return;
                        }
                        try {
                            synchronized (brightnessReadoutLock) {
                                if (brightnessReadout == null) startBrightnessReadout(seekBar);
                                if (brightnessReadout == null || !Long.valueOf(brightnessReadout.token)
                                        .equals(brightnessDragTokens.get(seekBar))) return;
                                Integer pct = SliderReadout.percent((int) param.getArgs()[1], seekBar.getMax());
                                if (pct != null) brightnessReadout.view.setText(pct + "%");
                            }
                        } catch (Throwable t) {
                            XposedHelpers.log("Brightness slider update unavailable: " + t.getClass().getSimpleName());
                        }
                    }
                });
        boolean start = ModuleHelper.findAndHookMethodSilently(listenerClass, "onStartTrackingTouch",
                SeekBar.class, startHook);
        boolean stop = ModuleHelper.findAndHookMethodSilently(listenerClass, "onStopTrackingTouch",
                SeekBar.class, stopHook);
        return start && stop;
    }

    static void CCSliderBrightnessPctHook(ClassLoader pluginLoader) {
        installPanelFeature(pluginLoader, "brightness-pct-slider", () -> {
            ensureSeekBarTouchHook(pluginLoader);
            boolean primary = hookBrightnessSliderListener(pluginLoader, BRIGHTNESS_SLIDER_LISTENER);
            boolean secondary = hookBrightnessSliderListener(pluginLoader, BRIGHTNESS_PANEL_LISTENER);
            if (!secondary) secondary = hookBrightnessSliderListener(pluginLoader, BRIGHTNESS_PANEL_ALT_LISTENER);
            if (!secondary) secondary = hookBrightnessSliderListener(pluginLoader, BRIGHTNESS_LEGACY_PANEL_LISTENER);
            if (!primary && !secondary) throw new IllegalStateException("no brightness slider listeners matched");
        });
    }

    public static void BrightnessPctHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        installPanelFeature(loader, "brightness-pct-controller", () -> {
            if (!hookBrightnessController(loader)) {
                throw new IllegalStateException("MiuiBrightnessController.onChanged unavailable");
            }
        });
    }

    private static boolean hookBrightnessController(ClassLoader loader) {
        Class<?> controllerClass = findClassIfExists(
                "com.android.systemui.controlcenter.policy.MiuiBrightnessController", loader);
        if (controllerClass == null) return false;
        boolean changed = ModuleHelper.hookAllMethodsSilently(controllerClass, "onChanged", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                try {
                    if (!MainModule.mPrefs.getBoolean("system_showpct")) return;
                    Object[] args = param.getArgs();
                    if (args.length != 5 || !(args[1] instanceof Boolean) || !(args[2] instanceof Boolean)
                            || !(args[3] instanceof Integer gamma) || !(args[4] instanceof Boolean)) return;
                    if (param.getMember() instanceof Method method) {
                        Class<?>[] types = method.getParameterTypes();
                        if (types.length != 5 || (types[3] != int.class && types[3] != Integer.class)) return;
                    }
                    BrightnessReadout current;
                    synchronized (brightnessReadoutLock) {
                        current = brightnessReadout;
                        if (!(args[0] instanceof SeekBar owner) || current == null
                                || !Long.valueOf(current.token).equals(brightnessDragTokens.get(owner))) return;
                    }
                    // Never touch BrightnessUtils during hook installation: its static initializer
                    // calls ActivityThread.currentApplication().getResources() and the Application
                    // is still null while onPackageReady runs inside class-loader creation.
                    Integer percent = SliderReadout.activePercent(true, current != null, gamma,
                            () -> brightnessGammaMax(loader));
                    if (percent == null || current == null) return;
                    current.view.setText(percent + "%");
                    current.view.setVisibility(View.VISIBLE);
                } catch (Throwable t) {
                    XposedHelpers.log("Brightness readout update unavailable: " + t.getClass().getSimpleName());
                }
            }
        });
        if (!changed) return false;
        // Controller.onStop(int) lacks the slider identity and can arrive after another
        // slider has started. Stop, cancel and detach are handled by the owning view.
        return true;
    }

    /**
     * Reads the gamma range only from an onChanged callback while a readout is visible. At
     * that point the host has already initialized BrightnessUtils and Application resources.
     */
    private static int brightnessGammaMax(ClassLoader loader) {
        try {
            Class<?> utilsClass = findClassIfExists(
                    "com.android.systemui.controlcenter.policy.BrightnessUtils", loader);
            if (utilsClass == null) return -1;
            Object maxObject = XposedHelpers.getStaticObjectField(utilsClass, "GAMMA_SPACE_MAX");
            return maxObject instanceof Integer maxGamma && maxGamma > 0 ? maxGamma : -1;
        } catch (Throwable t) {
            XposedHelpers.log("Brightness readout range unavailable: " + t.getClass().getSimpleName());
            return -1;
        }
    }
    public static void ShowVolumePctHook(ClassLoader pluginLoader) {
        Class<?> panelController = findClassIfExists("com.android.systemui.miui.volume.VolumePanelViewController", pluginLoader);
        Class<?> columnClass = findClassIfExists("com.android.systemui.miui.volume.VolumeColumn", pluginLoader);
        if (panelController == null || columnClass == null) return;
        Method getState = XposedHelpers.findMethodExactIfExists(columnClass, "getSs");
        Method getStream = XposedHelpers.findMethodExactIfExists(columnClass, "getStream");
        Method progressToLevel = XposedHelpers.findMethodExactIfExists(
                "miui.systemui.util.VolumeUtils", pluginLoader, "progressToLevel", int.class, int.class);

        ModuleHelper.findAndHookMethod(panelController, "showVolumePanelH", int.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (!MainModule.mPrefs.getBoolean("system_cc_volume_showpct")) return;
                Object dialog = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mVolumeView");
                if (dialog instanceof View view && view.getParent() instanceof FrameLayout window) {
                    initPct(window, 3);
                }
            }
        });

        ModuleHelper.findAndHookMethod(panelController, "dismissH", int.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (mPct != null && Integer.valueOf(3).equals(mPct.getTag())) removePct(mPct);
            }
        });

        ModuleHelper.hookAllMethods("com.android.systemui.miui.volume.VolumePanelViewController$VolumeSeekBarChangeListener", pluginLoader, "onProgressChanged", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (!MainModule.mPrefs.getBoolean("system_cc_volume_showpct")
                        || mPct == null || !Integer.valueOf(3).equals(mPct.getTag())
                        || param.getArgsCount() != 3 || !(param.getArgs()[0] instanceof SeekBar seekBar)) return;
                Object column = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mColumn");
                if (!columnClass.isInstance(column)) return;
                Object stream = getStream == null ? ModuleHelper.getObjectFieldSilently(column, "stream") : getStream.invoke(column);
                if (!(stream instanceof Integer) || Integer.valueOf(AudioManager.STREAM_ACCESSIBILITY).equals(stream)) return;
                Object state = getState == null ? ModuleHelper.getObjectFieldSilently(column, "ss") : getState.invoke(column);
                if (state == null || state == ModuleHelper.NOT_EXIST_SYMBOL) return;

                int progress = seekBar.getProgress();
                if (!Boolean.TRUE.equals(param.getArgs()[2])) {
                    Object animator = ModuleHelper.getObjectFieldSilently(column, "anim");
                    if (!(animator instanceof ObjectAnimator animation) || !animation.isRunning()) return;
                    Object target = ModuleHelper.getObjectFieldSilently(column, "animTargetProgress");
                    if (target instanceof Integer value) progress = value;
                }
                int max = seekBar.getMax();
                int maxLevel = max / 1000;
                if (maxLevel <= 0) return;
                Object minimum = ModuleHelper.getObjectFieldSilently(state, "levelMin");
                int minLevel = minimum instanceof Integer level ? level : 0;
                progress = Math.max(0, Math.min(max, Math.max(progress, minLevel * 1000)));
                int level = progressToLevel != null ? (int) progressToLevel.invoke(null, max, progress)
                        : progress == 0 ? 0 : progress == max ? maxLevel : (progress * (maxLevel - 1) / max) + 1;
                mPct.setText(Math.max(0, Math.min(100, level * 100 / maxLevel)) + "%");
                mPct.setVisibility(View.VISIBLE);
            }
        });
    }

    public static void NotificationImportanceHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        String filterClass = "com.android.systemui.statusbar.notification.icon.domain.interactor."
                + "NotificationIconsInteractor$filteredNotifSet$1";
        NotificationIconImportance importance = new NotificationIconImportance();
        boolean modern = ModuleHelper.findAndHookMethodSilently(filterClass, loader, "invokeSuspend", Object.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                Set<String> minimumKeys = importance.minimumKeys;
                if (minimumKeys.isEmpty()) return;
                if (!(param.getResult() instanceof Set<?> notifications) || notifications.isEmpty()) return;
                Object filter = param.getThisObject();
                // These are the flags used by StatusBarNotificationIconsInteractor on this ROM.
                if (XposedHelpers.getBooleanField(filter, "$showLowPriority")
                        || XposedHelpers.getBooleanField(filter, "$showAmbient")
                        || !XposedHelpers.getBooleanField(filter, "$forceShowHeadsUp")) return;
                Set<Object> visible = new LinkedHashSet<>(notifications);
                if (visible.removeIf(model -> NotificationIconImportance.isMinimum(model, minimumKeys))) {
                    param.setResult(visible);
                }
            }
        });
        if (!modern && !ModuleHelper.findAndHookMethodSilently(filterClass + "$1", loader,
                "invoke", Object.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (Boolean.TRUE.equals(param.getResult())
                        && !XposedHelpers.getBooleanField(param.getThisObject(), "$showLowPriority")
                        && NotificationIconImportance.isMinimum(param.getArgs()[0], importance.minimumKeys)) {
                    param.setResult(false);
                }
            }
        })) {
            XposedHelpers.log("Notification importance: no supported status bar filter, using system behavior");
            return;
        }

        if (!ModuleHelper.findAndHookMethodSilently("com.android.systemui.statusbar.notification.collection.NotifCollection",
                loader, "dispatchEventsAndRebuildList", String.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                Object entries = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mReadOnlyNotificationSet");
                if (entries instanceof Collection<?> notifications) importance.captureRanking(notifications);
            }
        })) {
            XposedHelpers.log("Notification importance: no supported ranking source, using system behavior");
            return;
        }
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.MiuiNotificationListener", loader, "onSilentStatusBarIconsVisibilityChanged", boolean.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                param.getArgs()[0] = true;
            }
        });
        ModuleHelper.hookAllConstructors("com.android.systemui.statusbar.notification.icon.domain.interactor.StatusBarNotificationIconsInteractor", loader, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                Class<?> StateFlowKtClass = findClass("kotlinx.coroutines.flow.StateFlowKt", loader);
                Object stateFlow = XposedHelpers.callStaticMethod(StateFlowKtClass, "MutableStateFlow", Boolean.FALSE);
                XposedHelpers.setObjectField(param.getArgs()[2], "showSilentStatusIcons", stateFlow);
            }
        });
        XposedHelpers.log("Notification importance: status bar filter installed (" + (modern ? "list" : "predicate") + ")");
    }

    private static final class NotificationIconImportance {
        private volatile Set<String> minimumKeys = Set.of();

        void captureRanking(Collection<?> entries) {
            // The collection is main-thread-owned. Publish a detached snapshot for the icon flow.
            Set<String> keys = new HashSet<>();
            for (Object entry : entries) {
                if (ModuleHelper.getObjectFieldSilently(entry, "mRanking") instanceof Ranking ranking
                        && ranking.getImportance() <= NotificationManager.IMPORTANCE_MIN) {
                    keys.add(ranking.getKey());
                }
            }
            minimumKeys = keys;
        }

        static boolean isMinimum(Object model, Set<String> minimumKeys) {
            return model != null && !minimumKeys.isEmpty()
                    && minimumKeys.contains(ModuleHelper.getObjectFieldSilently(model, "key"));
        }
    }

    public static void RemovePackageNotificationsLimitHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.notification.collection.coordinator.CountLimitCoordinator", lpparam.getClassLoader(), "attach", HookerClassHelper.DO_NOTHING);
    }

    public static void DisableFoldNotificationsHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.notification.collection.coordinator.FoldCoordinator", lpparam.getClassLoader(), "attach", HookerClassHelper.DO_NOTHING);
        ModuleHelper.findAndHookMethod("com.miui.systemui.notification.MiuiBaseNotifUtil", lpparam.getClassLoader(), "shouldSuppressFold", HookerClassHelper.returnConstant(true));
    }

    public static void DisableStrongToastHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.miui.toast.MIUIStrongToastControl", lpparam.getClassLoader(), "showCustomStrongToast", new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                boolean blockToast = MainModule.mPrefs.getBoolean("system_notif_disable_strong_toast_always", true);
                if (!blockToast) {
                    boolean dnd = MainModule.mPrefs.getBoolean("system_notif_disable_strong_toast_dnd", false);
                    if (dnd) {
                        Object mStatusBar = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.android.systemui.statusbar.phone.CentralSurfaces");
                        Object zenModeController = ModuleHelper.getObjectFieldByPath(mStatusBar, "mIconPolicy.mZenController");
                        blockToast = (boolean)XposedHelpers.callMethod(zenModeController, "isZenModeOn");
                    }
                }
                if (blockToast) {
                    param.returnAndSkip(null);
                }
            }
        });
    }
    public static void TweakStrongToastHook(PackageReadyParam lpparam) {
        int toastWidth = MainModule.mPrefs.getInt("system_notif_strong_toast_width", 100);
        if (toastWidth < 100) {
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "strong_toast_width_window", Math.ceil(3.37 * toastWidth));
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "strong_toast_width", Math.ceil(3.2 * toastWidth));
            ModuleHelper.hookAllMethods("com.android.systemui.toast.MIUIStrongToast", lpparam.getClassLoader(), "showCustomStrongToast", new MethodHook() {
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    View mStrongToastBottomView = (View) XposedHelpers.getObjectField(param.getThisObject(), "mStrongToastBottomView");
                    mStrongToastBottomView.setVisibility(View.GONE);
                    RelativeLayout mRLLeft = (RelativeLayout) XposedHelpers.getObjectField(param.getThisObject(), "mRLLeft");
                    ViewGroup.MarginLayoutParams layoutParams = (ViewGroup.MarginLayoutParams) mRLLeft.getLayoutParams();
                    layoutParams.leftMargin = 0;
                    mRLLeft.setLayoutParams(layoutParams);
                }
            });
            ModuleHelper.findAndHookMethod("com.android.systemui.toast.MIUIStrongToast", lpparam.getClassLoader(), "getWindowParam", new MethodHook() {
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    WindowManager.LayoutParams lp = (WindowManager.LayoutParams) param.getResult();
                    lp.width = (int)Helpers.dp2px(3.2f * toastWidth);
                    param.setResult(lp);
                }
            });
        }
    }

    public static void HideSafeVolumeDlgHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.volume.VolumeUI", lpparam.getClassLoader(), "start", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Object volumeDialogComponent = XposedHelpers.getObjectField(param.getThisObject(), "mVolumeComponent");
                Object volumeDialogControllerImpl = XposedHelpers.getObjectField(volumeDialogComponent, "mController");
                XposedHelpers.setObjectField(volumeDialogControllerImpl, "mShowSafetyWarning", false);
                Object audioManager = XposedHelpers.getObjectField(volumeDialogControllerImpl, "mAudio");
                XposedHelpers.callMethod(audioManager, "disableSafeMediaVolume");
            }
        });
    }
    public static void DisableHeadsUpWhenMuteHook(PackageReadyParam lpparam) {
        final boolean[] mMuteVisible = {false};
        MethodHook disableHeadsUpHook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (mMuteVisible[0]) {
                    param.returnAndSkip(false);
                }
            }
        };
        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.notification.interruption.NotificationInterruptStateProviderImpl", lpparam.getClassLoader(), "canAlertAwakeCommon", disableHeadsUpHook);
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiPhoneStatusBarPolicy", lpparam.getClassLoader(), "updateVolumeZen", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                mMuteVisible[0] = XposedHelpers.getBooleanField(param.getThisObject(), "mMuteVisible");
            }
        });
    }

    public static void HideLockscreenZenModeHook(PackageReadyParam lpparam) {
        Class<?> NotificationHeaderViewClass = findClass("com.android.systemui.statusbar.notification.zen.ZenModeViewController", lpparam.getClassLoader());
        Method updateVisibilityMethod = ModuleHelper.findFirstMethodByName(NotificationHeaderViewClass, "updateVisibility");
        if (updateVisibilityMethod != null) {
            ModuleHelper.hookMethod(updateVisibilityMethod, new MethodHook() {
                boolean manuallyDismissed;

                @Override
                protected void before(MethodHookParam param) throws Throwable {
                    manuallyDismissed = XposedHelpers.getBooleanField(param.getThisObject(), "manuallyDismissed");
                    XposedHelpers.setObjectField(param.getThisObject(), "manuallyDismissed", true);

                }

                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    XposedHelpers.setObjectField(param.getThisObject(), "manuallyDismissed", manuallyDismissed);
                }
            });
        }
    }

    private static final ThreadLocal<Boolean> butianFreeformReplay = new ThreadLocal<>();

    private static void logFreeform(String message) {
        if (!name.monwf.customiuizer.BuildConfig.DEBUG) return;
        try {
            android.util.Log.e("ButianFreeform", "ButianFreeform " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianFreeform " + message);
        } catch (Throwable ignored) {
        }
    }

    public static void LongClickTileOpenInFreeFormHook(PackageReadyParam lpparam) {
        logFreeform("init stage=producer pref="
                + MainModule.mPrefs.getBoolean("system_cc_freeform_when_longclick")
                + " targetAllowlist=settings|phone.MobileNetworkSettings");
        ModuleHelper.hookAllMethods("com.android.systemui.qs.tileimpl.QSTileImpl", lpparam.getClassLoader(), "handleLongClick", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (Boolean.TRUE.equals(butianFreeformReplay.get())) {
                    logFreeform("replay stage=producer action=proceedNativeOriginal threadGuard=true");
                    return;
                }
                Object longClickIntent = XposedHelpers.callMethod(param.getThisObject(), "getLongClickIntent");
                if (longClickIntent != null) {
                    Intent intent = (Intent) longClickIntent;
                    Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                    if (mContext == null) return;
                    if (!MainModule.mPrefs.getBoolean("system_cc_freeform_when_longclick")) return;
                    ComponentName target = intent.getComponent();
                    if (target == null) {
                        List<ResolveInfo> resolved = mContext.getPackageManager().queryIntentActivities(
                                intent, PackageManager.MATCH_DEFAULT_ONLY);
                        if (resolved != null) {
                            for (ResolveInfo info : resolved) {
                                if (info.activityInfo == null) continue;
                                if ("com.android.settings".equals(info.activityInfo.packageName)
                                        || ("com.android.phone".equals(info.activityInfo.packageName)
                                        && info.activityInfo.name.contains(".settings.MobileNetworkSettings"))) {
                                    target = new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
                                    break;
                                }
                            }
                        }
                    }
                    if (target == null) {
                        logFreeform("skip stage=send reason=unsupported_target");
                        return;
                    }
                    String pkgName = target.getPackageName();
                    String flattened = target.flattenToString();
                    if (!FreeformRequestPolicy.supportedTarget(pkgName, flattened)) {
                        logFreeform("skip stage=send reason=outside_allowlist");
                        return;
                    }
                    // Unsupported targets must retain the original timing and intent.
                    try {
                        if (!Boolean.TRUE.equals(XposedHelpers.callStaticMethod(
                                android.util.MiuiMultiWindowUtils.class, "packageSupportFreeform", mContext, pkgName))) return;
                    } catch (Throwable ignored) {
                        return;
                    }
                    int userId = android.os.Process.myUserHandle().hashCode();
                    long ttl = FreeformRequestPolicy.ttlFor(true);
                    Intent bIntent = new Intent(ACTION_PREFIX + "SetFreeFormPackage");
                    bIntent.putExtra("package", pkgName);
                    bIntent.putExtra("component", flattened);
                    bIntent.putExtra("launchAction", intent.getAction());
                    bIntent.putExtra("userId", userId);
                    bIntent.putExtra("token", SystemClock.uptimeMillis());
                    bIntent.setPackage("android");
                    boolean sent = false;
                    try {
                        android.app.BroadcastOptions options = android.app.BroadcastOptions.makeBasic();
                        options.setShareIdentityEnabled(true);
                        mContext.sendBroadcast(bIntent, null, options.toBundle());
                        sent = true;
                        logFreeform("send stage=request target=" + FreeformRequestPolicy.targetKind(pkgName)
                                + " userId=" + userId + " ttlMs=" + ttl + " once=true senderAuth=sharedUid"
                                + " identityShared=true");
                    } catch (Throwable t) {
                        logFreeform("error stage=send exception=" + t.getClass().getName() + ":" + t.getMessage());
                    }
                    if (sent) {
                        try {
                            java.lang.reflect.Member member = param.getMember();
                            if (!(member instanceof Method originalMethod)) {
                                logFreeform("error stage=defer reason=member_not_method nativeImmediate=true");
                                return;
                            }
                            originalMethod.setAccessible(true);
                            final Object tile = param.getThisObject();
                            final Object[] replayArgs = param.getArgs().clone();
                            final long delayMs = FreeformRequestPolicy.DEFERRED_LONGCLICK_DELAY_MS;
                            final long replayScheduledAt = SystemClock.uptimeMillis();
                            Handler mainHandler = new Handler(Looper.getMainLooper());
                            Runnable replay = new Runnable() {
                                @Override
                                public void run() {
                                    long startedAt = SystemClock.uptimeMillis();
                                    logFreeform("replay stage=producer action=invokeNativeOriginal delayElapsedMs="
                                            + (startedAt - replayScheduledAt) + " once=true");
                                    butianFreeformReplay.set(Boolean.TRUE);
                                    try {
                                        originalMethod.invoke(tile, replayArgs);
                                        logFreeform("replay returned stage=producer target="
                                                + FreeformRequestPolicy.targetKind(pkgName) + " elapsedMs="
                                                + (SystemClock.uptimeMillis() - startedAt));
                                    } catch (Throwable t) {
                                        Throwable cause = t.getCause() != null ? t.getCause() : t;
                                        logFreeform("error stage=replay exception=" + cause.getClass().getName()
                                                + ":" + cause.getMessage());
                                    } finally {
                                        butianFreeformReplay.remove();
                                    }
                                }
                            };
                            if (mainHandler.postDelayed(replay, delayMs)) {
                                param.returnAndSkip(null);
                                logFreeform("defer stage=producer delayMs=" + delayMs
                                        + " target=" + FreeformRequestPolicy.targetKind(pkgName)
                                        + " nativeReturnSuppressed=true once=true");
                            } else {
                                logFreeform("error stage=defer reason=post_failed nativeImmediate=true");
                            }
                        } catch (Throwable t) {
                            logFreeform("error stage=defer exception=" + t.getClass().getName() + ":" + t.getMessage()
                                    + " nativeImmediate=true");
                        }
                    }
                }
            }
        });
    }

    public static void CollapseCCAfterClickHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        installPanelFeature(loader, "collapse-tile", () -> {
            boolean hooked = ModuleHelper.hookAllMethodsSilently("com.android.systemui.qs.tileimpl.QSTileImpl",
                    loader, "click", new MethodHook() {
                        @Override
                        protected void after(final MethodHookParam param) {
                            if (!MainModule.mPrefs.getBoolean("system_cc_collapse_after_clicked")) return;
                            try {
                                Object tileState = XposedHelpers.callMethod(param.getThisObject(), "getState");
                                int state = tileState == null ? 0 : XposedHelpers.getIntField(tileState, "state");
                                Object spec = XposedHelpers.callMethod(param.getThisObject(), "getTileSpec");
                                String tileSpec = spec instanceof String text ? text : null;
                                if (!CollapseRule.tile(state, tileSpec)) return;
                                Object host = XposedHelpers.getObjectField(param.getThisObject(), "mHost");
                                if (host != null) XposedHelpers.callMethod(host, "collapsePanels");
                            } catch (Throwable t) {
                                XposedHelpers.log("Control center tile collapse: " + t.getClass().getSimpleName());
                            }
                        }
                    });
            if (!hooked) throw new IllegalStateException("QSTileImpl.click unavailable");
        });
    }

    public static void SwitchCCAndNotificationHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView", lpparam.getClassLoader(), "handleEvent", MotionEvent.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                boolean useCC = (boolean) XposedHelpers.callMethod(XposedHelpers.getObjectField(param.getThisObject(), "mPanelController"), "isExpandable");
                if (useCC) {
                    FrameLayout bar = (FrameLayout) param.getThisObject();
                    Object mControlPanelWindowManager = XposedHelpers.getObjectField(param.getThisObject(), "mControlPanelWindowManager");
                    boolean dispatchToControlPanel = (boolean) XposedHelpers.callMethod(mControlPanelWindowManager, "dispatchToControlPanel", param.getArgs()[0], bar.getWidth());
                    XposedHelpers.callMethod(mControlPanelWindowManager, "setTransToControlPanel", dispatchToControlPanel);
                    param.returnAndSkip(dispatchToControlPanel);
                    return;
                }
                param.returnAndSkip(false);
            }
        });
        ModuleHelper.findAndHookMethod("com.android.systemui.controlcenter.phone.ControlPanelWindowManager", lpparam.getClassLoader(), "dispatchToControlPanel", MotionEvent.class, float.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                boolean added = XposedHelpers.getBooleanField(param.getThisObject(), "added");
                if (added) {
                    boolean useCC = XposedHelpers.getBooleanField(XposedHelpers.getObjectField(param.getThisObject(), "controlCenterController"), "useControlCenter");
                    if (useCC) {
                        MotionEvent motionEvent = (MotionEvent) param.getArgs()[0];
                        if (motionEvent.getActionMasked() == 0) {
                            XposedHelpers.setObjectField(param.getThisObject(), "mDownX", motionEvent.getRawX());
                        }
                        Object controlCenterWindowView = XposedHelpers.getObjectField(param.getThisObject(), "windowView");
                        if (controlCenterWindowView == null) {
                            param.returnAndSkip(false);
                        }
                        else {
                            float mDownX = XposedHelpers.getFloatField(param.getThisObject(), "downX");
                            float width = (float) param.getArgs()[1];
                            if (mDownX < width / 2.0f) {
                                param.returnAndSkip(XposedHelpers.callMethod(controlCenterWindowView, "handleMotionEvent", motionEvent, true));
                            }
                            else {
                                param.returnAndSkip(false);
                            }
                        }
                        return;
                    }
                }
                param.returnAndSkip(false);
            }
        });
    }
    public static void NoLightUpOnChargeHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.charge.MiuiChargeController", lpparam.getClassLoader(),
                "shouldShowChargeAnim", new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                if (MainModule.mPrefs.getStringAsInt("system_nolightuponcharges", 1) > 1) {
                    param.returnAndSkip(false);
                }
            }
        });
    }
    public static void HidePrivacyIndicatorHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.privacy.MiuiPrivacyControllerImpl", lpparam.getClassLoader(), "setStatus", int.class, String.class, Bundle.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                param.returnAndSkip(null);
            }
        });
    }
    public static void AutoDismissExpandedPopupsHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.policy.BaseHeadsUpManager$HeadsUpEntry", lpparam.getClassLoader(), "cancelAutoRemovalCallbacks", String.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                if (param.getArgs()[0] != null) {
                    String reason = (String) param.getArgs()[0];
                    if (reason.contains("setExpanded(true)")) {
                        param.returnAndSkip(null);
                    }
                }
            }
        });
    }
}
