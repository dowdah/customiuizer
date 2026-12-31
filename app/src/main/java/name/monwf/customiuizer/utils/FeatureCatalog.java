package name.monwf.customiuizer.utils;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java three-tier feature catalog used by both settings UI and LSPosed host gating.
 *
 * <p>Tiers:
 * <ul>
 *   <li>Verified: always visible, allowed on host, no experimental badge.</li>
 *   <li>Unverified legacy: hidden and paused on host unless {@link #SHOW_UNVERIFIED_KEY} is true.</li>
 *   <li>Permanently disabled: never visible and never allowed on host even in experimental mode.</li>
 * </ul>
 */
public final class FeatureCatalog {
    public static final String SHOW_UNVERIFIED_KEY = "pref_key_miuizer_show_unverified";

    private static final String PREF_PREFIX = "pref_key_";
    private static final String EUFIXER_UI_PREFIX = "pref_key_eufixer_ui_";
    private static final String RENAME_APPS_PREFIX = "pref_key_launcher_renameapps_list:";
    private static final String DEVICE_TEMP_CAT_KEY = "prefs_system_statusbar_showdevicetemperature_cat";

    private static final String[] VERIFIED_GESTURE_BASES = {
            "pref_key_launcher_swipedown",
            "pref_key_launcher_swipedown2",
            "pref_key_launcher_swipeup",
            "pref_key_launcher_doubletap",
    };

    private static final String[] GESTURE_SUBKEY_SUFFIXES = {
            "_action",
            "_toggle",
            "_app",
            "_app_user",
            "_activity",
            "_activity_user",
            "_shortcut",
            "_shortcut_intent",
            "_shortcut_name",
    };

    private static final Set<String> PERMANENTLY_DISABLED_KEYS = Set.of(
            "pref_key_system_cc_switch_qsandnotification",
            "pref_key_launcher_unlockgrids",
            "pref_key_system_hidestatusbar_whenscreenrecord"
    );

    private static final Set<String> APP_SETTING_KEYS = Set.of(
            "prefs",
            "prefs_cat",
            "pref_key_cat",
            "pref_key_warning",
            "pref_key_scope_status",
            "pref_key_system",
            "pref_key_launcher",
            "pref_key_controls",
            "pref_key_various",
            "pref_key_eufixer",
            "pref_key_miuizer",
            "pref_key_miuizer_settings",
            "pref_key_miuizer_settingsiconpos",
            "pref_key_miuizer_launchericon",
            "pref_key_miuizer_locale",
            SHOW_UNVERIFIED_KEY,
            "pref_key_support",
            "pref_key_website",
            "pref_key_payother",
            "pref_key_contact",
            "pref_key_releases",
            "pref_key_github",
            "pref_key_donate",
            "pref_key_health_steps_permissions",
            "pref_key_health_step_widget"
    );

    private static final Set<String> VERIFIED_KEYS = buildVerifiedKeys();

    private static final Map<String, Integer> LEGACY_INT_DEFAULTS = buildLegacyIntDefaults();

    private static final Map<String, String> LEGACY_STRING_DEFAULTS = buildLegacyStringDefaults();

    private static final Map<String, String> LEGACY_BOOL_LIST_PARENTS = buildLegacyBoolListParents();

    private static final Map<String, String> LEGACY_CHOICE_LIST_PARENTS = Map.of(
            "pref_key_system_vibration_apps", "pref_key_system_vibration",
            "pref_key_system_blocktoasts_apps", "pref_key_system_blocktoasts",
            "pref_key_system_colorizenotifs_apps", "pref_key_system_colorizenotifs"
    );

    private FeatureCatalog() {
    }

    public static String fullKey(String key) {
        if (key == null) return null;
        if (key.isEmpty()
                || key.startsWith(PREF_PREFIX)
                || "prefs".equals(key)
                || "prefs_cat".equals(key)
                || DEVICE_TEMP_CAT_KEY.equals(key)) {
            return key;
        }
        return PREF_PREFIX + key;
    }

    public static boolean isExperimentalEnabled(Map<String, ?> prefs) {
        return prefs != null && Boolean.TRUE.equals(prefs.get(SHOW_UNVERIFIED_KEY));
    }

    public static boolean isPermanentlyDisabled(String key) {
        String full = fullKey(key);
        return full != null && PERMANENTLY_DISABLED_KEYS.contains(full);
    }

    public static boolean isAppSetting(String key) {
        String full = fullKey(key);
        if (full == null) return false;
        return APP_SETTING_KEYS.contains(full) || full.startsWith(EUFIXER_UI_PREFIX);
    }

    public static boolean isVerified(String key) {
        String full = fullKey(key);
        if (full == null || PERMANENTLY_DISABLED_KEYS.contains(full)) return false;
        return VERIFIED_KEYS.contains(full) || full.startsWith(RENAME_APPS_PREFIX);
    }

    public static boolean isVisible(String key, boolean experimental) {
        if (key == null || isPermanentlyDisabled(key)) return false;
        return isAppSetting(key) || isVerified(key) || experimental;
    }

    public static boolean needsExperimentalBadge(String key, boolean experimental) {
        if (!experimental || key == null) return false;
        return !isPermanentlyDisabled(key) && !isAppSetting(key) && !isVerified(key);
    }

    public static boolean allowHostKey(String key, boolean experimental) {
        if (key == null || isPermanentlyDisabled(key)) return false;
        return isAppSetting(key) || isVerified(key) || experimental;
    }

    public static Map<String, Object> filterHostPrefs(Map<String, ?> rawPrefs) {
        Map<String, Object> filtered = new LinkedHashMap<>();
        if (rawPrefs == null || rawPrefs.isEmpty()) return filtered;
        boolean experimental = isExperimentalEnabled(rawPrefs);
        for (Map.Entry<String, ?> entry : rawPrefs.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (key != null && value != null && allowHostKey(key, experimental)) {
                filtered.put(key, value);
            }
        }
        return filtered;
    }

    public static Set<String> pausedLegacyKeys(Map<String, ?> storedPrefs) {
        if (storedPrefs == null || storedPrefs.isEmpty() || isExperimentalEnabled(storedPrefs)) {
            return Set.of();
        }
        Set<String> paused = new LinkedHashSet<>();
        for (Map.Entry<String, ?> entry : storedPrefs.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (key == null || value == null) continue;
            if (!isLegacyFeatureKey(key)) continue;
            if (isVerified(key) || isPermanentlyDisabled(key) || isAppSetting(key)) continue;
            if (isActiveNonDefault(key, value, storedPrefs)) {
                paused.add(key);
            }
        }
        return Collections.unmodifiableSet(paused);
    }

    public static int countPausedLegacyKeys(Map<String, ?> storedPrefs) {
        return pausedLegacyKeys(storedPrefs).size();
    }

    private static boolean isLegacyFeatureKey(String key) {
        return !SHOW_UNVERIFIED_KEY.equals(key)
                && !"pref_key_systemui_restart_time".equals(key)
                && !key.startsWith(EUFIXER_UI_PREFIX)
                && !key.startsWith("pref_key_system_cat_")
                && !key.startsWith("pref_key_launcher_cat_")
                && !key.startsWith("pref_key_controls_cat_")
                && (key.startsWith("pref_key_system_")
                || key.startsWith("pref_key_systemui_")
                || key.startsWith("pref_key_controls_")
                || key.startsWith("pref_key_launcher_")
                || key.startsWith("pref_key_various_")
                || key.startsWith("pref_key_eufixer_"));
    }

    private static boolean isActiveNonDefault(String key, Object value, Map<String, ?> prefs) {
        if (isInactiveDerivedChild(key, prefs)) return false;

        if (value instanceof Boolean enabled) {
            if (!enabled) return false;
            if ("pref_key_system_notif_disable_strong_toast_always".equals(key)) {
                return isTrue(prefs, "pref_key_system_notif_disable_strong_toast");
            }
            if ("pref_key_controls_volumemedia_vibrate".equals(key)) {
                return isVolumeMediaEnabled(prefs);
            }
            if ("pref_key_controls_volumemedia_vibrate_ignore".equals(key)) {
                return isVolumeMediaEnabled(prefs) && isTrueOrAbsent(prefs, "pref_key_controls_volumemedia_vibrate");
            }
            if (key.startsWith("pref_key_system_secureqs_") && !"pref_key_system_secureqs_cat".equals(key)) {
                return isTrue(prefs, "pref_key_system_secureqs");
            }
            return true;
        }
        if (value instanceof Set<?> set) {
            if (set.isEmpty()) return false;
            if ("pref_key_controls_mediaplayer_apps".equals(key)) {
                return isVolumeMediaEnabled(prefs);
            }
            String boolParent = LEGACY_BOOL_LIST_PARENTS.get(key);
            if (boolParent != null) {
                return isTrue(prefs, boolParent);
            }
            String choiceParent = LEGACY_CHOICE_LIST_PARENTS.get(key);
            if (choiceParent != null) {
                return asInt(prefs, choiceParent, 1) > 1;
            }
            return true;
        }
        if (value instanceof Number number) {
            int val = number.intValue();
            if (key.endsWith("_action")) return val > 1;
            Integer defaultValue = LEGACY_INT_DEFAULTS.get(key);
            if (defaultValue != null) return val != defaultValue;
            return val != 0;
        }
        if (value instanceof String text) {
            if (text.isEmpty()) return false;
            String defaultValue = LEGACY_STRING_DEFAULTS.get(key);
            if (defaultValue != null) return !text.equals(defaultValue);
            return !"0".equals(text) && !"1".equals(text);
        }
        return false;
    }

    private static boolean isInactiveDerivedChild(String key, Map<String, ?> prefs) {
        for (String suffix : GESTURE_SUBKEY_SUFFIXES) {
            if (!"_action".equals(suffix) && key.endsWith(suffix)) {
                String base = key.substring(0, key.length() - suffix.length());
                if (base.startsWith("pref_key_controls_") || base.startsWith("pref_key_launcher_")) {
                    if (prefs.containsKey(base + "_action") || suffix.equals("_toggle")
                            || suffix.equals("_app") || suffix.equals("_app_user")
                            || suffix.equals("_activity") || suffix.equals("_activity_user")
                            || suffix.equals("_shortcut") || suffix.equals("_shortcut_intent")
                            || suffix.equals("_shortcut_name")) {
                        return asInt(prefs, base + "_action", 1) <= 1;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isVolumeMediaEnabled(Map<String, ?> prefs) {
        return asInt(prefs, "pref_key_controls_volumemedia_up", 0) > 0
                || asInt(prefs, "pref_key_controls_volumemedia_down", 0) > 0;
    }

    private static boolean isTrue(Map<String, ?> prefs, String key) {
        return Boolean.TRUE.equals(prefs.get(key));
    }

    private static boolean isTrueOrAbsent(Map<String, ?> prefs, String key) {
        Object value = prefs.get(key);
        return value == null || Boolean.TRUE.equals(value);
    }

    private static int asInt(Map<String, ?> prefs, String key, int defaultValue) {
        Object value = prefs.get(key);
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String text) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static Set<String> buildVerifiedKeys() {
        Set<String> keys = new LinkedHashSet<>();

        // 1. EuFixer (all 8 feature keys from prefs_eufixer.xml).
        Collections.addAll(keys,
                "pref_key_eufixer_power_shortcut",
                "pref_key_eufixer_weather_fix",
                "pref_key_eufixer_assistant_fix",
                "pref_key_eufixer_singapore_locale_fix",
                "pref_key_eufixer_xmsf_china_fix",
                "pref_key_eufixer_xmsf_block_gaid",
                "pref_key_eufixer_chatgpt_notif_preview",
                "pref_key_eufixer_telegram_wal_fix"
        );

        // 2. Status bar & display.
        Collections.addAll(keys,
                "pref_key_system_detailednetspeed_cat",
                "pref_key_system_netspeed_independent",
                "pref_key_system_netspeedinterval",
                "pref_key_system_detailednetspeed_style",
                "pref_key_system_detailednetspeed_icon",
                "pref_key_system_detailednetspeed_secunit",
                "pref_key_system_detailednetspeed_lowlevel",
                "pref_key_system_detailednetspeed_low",
                "pref_key_system_netspeed_use_clock_style",
                "pref_key_system_netspeed_boldfont",
                "pref_key_system_netspeed_fontsize",
                "pref_key_system_netspeed_fixedcontent_width",
                "pref_key_system_netspeed_leftmargin",
                "pref_key_system_netspeed_rightmargin",
                "pref_key_system_netspeed_verticaloffset",
                "pref_key_system_detailednetspeed_align",

                "pref_key_system_statusbar_dualrows",
                "pref_key_system_statusbar_dualrows_clock_span2rows",
                "pref_key_system_statusbar_dualrows_left_ratio",
                "pref_key_system_statusbar_dualrows_firstrow_horizmargin",
                "pref_key_system_statusbar_dualrows_firstrow_horizmargin_left",
                "pref_key_system_statusbar_dualrows_firstrow_horizmargin_right",
                "pref_key_system_statusbar_line_spacing_multiplier",

                // Mobile signal: verified subset only (excludes show_never, show_wificonnected, networkindicator_mobile, 4gtolte).
                "pref_key_system_statusbar_mobile_signal_cat",
                "pref_key_system_statusbar_mobiletype_single",
                "pref_key_system_statusbar_mobiletype_single_atleft",
                "pref_key_system_statusbar_mobile_showname",
                "pref_key_system_statusbar_mobiletype_single_fontsize",
                "pref_key_system_statusbar_mobiletype_single_bold",
                "pref_key_system_statusbar_mobiletype_single_leftmargin",
                "pref_key_system_statusbar_mobiletype_single_rightmargin",
                "pref_key_system_statusbar_mobiletype_single_verticaloffset",
                "pref_key_system_statusbar_dualsimin2rows",
                "pref_key_system_statusbar_dualsimin2rows_style",
                "pref_key_system_statusbar_dualsimin2rows_scale",
                "pref_key_system_statusbar_dualsimin2rows_leftmargin",
                "pref_key_system_statusbar_dualsimin2rows_rightmargin",
                "pref_key_system_statusbar_dualsimin2rows_verticaloffset",

                // Status bar clock (excludes system_statusbar_clock_chip*; enable_weather_param verified in Stage 1).
                "pref_key_system_statusbar_enable_weather_param",
                "pref_key_system_statusbar_clocktweak_cat",
                "pref_key_system_statusbar_clocktweak",
                "pref_key_system_statusbar_clock_fontsize",
                "pref_key_system_statusbar_clock_line_spacing_multiplier",
                "pref_key_system_statusbar_clock_align",
                "pref_key_system_statusbar_clock_bold",
                "pref_key_system_statusbar_clock_leftmargin",
                "pref_key_system_statusbar_clock_rightmargin",
                "pref_key_system_statusbar_clock_verticaloffset",
                "pref_key_system_statusbar_clock_show_seconds",
                "pref_key_system_statusbar_clock_fixedcontent_width",
                "pref_key_system_statusbar_clock_24hour_format",
                "pref_key_system_statusbar_clock_show_ampm",
                "pref_key_system_statusbar_clock_leadingzero",
                "pref_key_system_statusbar_clock_customformat_enable",
                "pref_key_system_statusbar_clock_customformat",

                // Battery info (all keys in prefs_system_statusbar_batterytempandcurrent.xml).
                "pref_key_system_statusbar_batterytempandcurrent_cat",
                "pref_key_system_statusbar_batterytempandcurrent",
                "pref_key_system_statusbar_batterytempandcurrent_content",
                "pref_key_system_statusbar_batterytempandcurrent_hideunit",
                "pref_key_system_statusbar_batterytempandcurrent_atright",
                "pref_key_system_statusbar_batterytempandcurrent_temp_decimal",
                "pref_key_system_statusbar_batterytempandcurrent_positive",
                "pref_key_system_statusbar_batterytempandcurrent_fixcurrentratio",
                "pref_key_system_statusbar_batterytempandcurrent_singlerow",
                "pref_key_system_statusbar_batterytempandcurrent_reverseorder",
                "pref_key_system_statusbar_batterytempandcurrent_incharge",
                "pref_key_system_statusbar_batterytempandcurrent_fontsize",
                "pref_key_system_statusbar_batterytempandcurrent_bold",
                "pref_key_system_statusbar_batterytempandcurrent_align",
                "pref_key_system_statusbar_batterytempandcurrent_fixedcontent_width",
                "pref_key_system_statusbar_batterytempandcurrent_leftmargin",
                "pref_key_system_statusbar_batterytempandcurrent_rightmargin",
                "pref_key_system_statusbar_batterytempandcurrent_verticaloffset",

                // Device temperature (exact XML category key has no pref_key_ prefix).
                DEVICE_TEMP_CAT_KEY,
                "pref_key_system_statusbar_showdevicetemperature",
                "pref_key_system_statusbar_showdevicetemperature_content",
                "pref_key_system_statusbar_showdevicetemperature_hideunit",
                "pref_key_system_statusbar_showdevicetemperature_atright",
                "pref_key_system_statusbar_showdevicetemperature_singlerow",
                "pref_key_system_statusbar_showdevicetemperature_reverseorder",
                "pref_key_system_statusbar_showdevicetemperature_fontsize",
                "pref_key_system_statusbar_showdevicetemperature_bold",
                "pref_key_system_statusbar_showdevicetemperature_align",
                "pref_key_system_statusbar_showdevicetemperature_fixedcontent_width",
                "pref_key_system_statusbar_showdevicetemperature_leftmargin",
                "pref_key_system_statusbar_showdevicetemperature_rightmargin",
                "pref_key_system_statusbar_showdevicetemperature_verticaloffset",

                // Hide icons: verified subset only.
                "pref_key_system_statusbaricons_cat",
                "pref_key_system_statusbaricons_battery1",
                "pref_key_system_statusbaricons_battery2",
                "pref_key_system_statusbaricons_battery3",
                "pref_key_system_statusbaricons_battery4",
                "pref_key_system_statusbaricons_alarm",
                "pref_key_system_statusbaricons_alarmn",
                "pref_key_system_statusbaricons_bluetoothicn",
                "pref_key_system_statusbaricons_btbattery",
                "pref_key_system_statusbaricons_signal",
                "pref_key_system_statusbaricons_signal_wificonnected",
                "pref_key_system_statusbaricons_wifi",
                "pref_key_system_statusbaricons_volte",

                "pref_key_system_hidestatusbar_whenscreenshot",
                "pref_key_system_statusbar_disable_taptotop",
                "pref_key_system_statusbar_stock_icons",

                // Battery indicator (all keys in prefs_system_batteryindicator.xml).
                "pref_key_system_batteryindicator_cat",
                "pref_key_system_batteryindicator",
                "pref_key_system_batteryindicator_align",
                "pref_key_system_batteryindicator_limitvis",
                "pref_key_system_batteryindicator_rounded",
                "pref_key_system_batteryindicator_charging_animation",
                "pref_key_system_batteryindicator_centered",
                "pref_key_system_batteryindicator_height",
                "pref_key_system_batteryindicator_padding",
                "pref_key_system_batteryindicator_transp",
                "pref_key_system_batteryindicator_glow",
                "pref_key_system_batteryindicator_color",
                "pref_key_system_batteryindicator_colorval1",
                "pref_key_system_batteryindicator_colorval2",
                "pref_key_system_batteryindicator_colorval3",
                "pref_key_system_batteryindicator_colorval4",
                "pref_key_system_batteryindicator_lowlevel",
                "pref_key_system_batteryindicator_test"
        );

        // 3. Control Center & Audio.
        Collections.addAll(keys,
                "pref_key_system_showpct",
                "pref_key_system_showpct_top",
                "pref_key_system_cc_volume_showpct",
                "pref_key_system_volumeblur_collapsed",
                "pref_key_system_volumeblur_expanded",
                "pref_key_system_cc_collapse_after_clicked",
                "pref_key_system_ccgridcolumns",

                // Control Center theme style (excludes system_cc_slider_color_enable, progress_color, icon_color).
                "pref_key_system_cc_tile_style_cat",
                "pref_key_system_cc_tile_roundedrect",
                "pref_key_system_cc_btandtorch_ascard",
                "pref_key_system_cc_tile_enabled_color",
                "pref_key_system_cc_tile_enabled_color_usemonet",
                "pref_key_system_cc_tile_enabled_color_custom",
                "pref_key_system_cc_tile_enabled_iconcolor_custom",
                "pref_key_system_cc_card_enabled_color",
                "pref_key_system_cc_card_enabled_color_custom",
                "pref_key_system_cc_card_enabled_iconcolor_custom",
                "pref_key_system_cc_card_enabled_primary_textcolor",
                "pref_key_system_cc_card_enabled_secondary_textcolor",

                "pref_key_system_qshaptics",
                "pref_key_system_qshaptics_ignore",

                // Control Center clock (all keys in prefs_system_controlcenter_clock.xml).
                "pref_key_system_cc_clocktweak_cat",
                "pref_key_system_qs_force_systemfonts",
                "pref_key_system_qs_disable_fakeclock_anim",
                "pref_key_system_cc_clock_centeralign",
                "pref_key_system_cc_clocktweak",
                "pref_key_system_cc_clock_fontsize",
                "pref_key_system_cc_clock_verticaloffset",
                "pref_key_system_cc_clock_customformat",
                "pref_key_system_cc_hidedate",
                "pref_key_system_cc_dateformat",

                "pref_key_system_qs_hideoperator",
                "pref_key_system_cc_hideoperator_delimiter",
                "pref_key_system_cc_hide_edit",
                "pref_key_system_cc_show_stepcount",

                // Audio visualizer (all keys in prefs_system_visualizer.xml).
                "pref_key_system_visualizer_cat",
                "pref_key_system_visualizer",
                "pref_key_system_visualizer_custom",
                "pref_key_system_visualizer_drawer",
                "pref_key_system_visualizer_controller",
                "pref_key_system_visualizer_animdur",
                "pref_key_system_visualizer_transp",
                "pref_key_system_visualizer_glowlevel",
                "pref_key_system_visualizer_render",
                "pref_key_system_visualizer_style",
                "pref_key_system_visualizer_color",
                "pref_key_system_visualizer_dyntime",
                "pref_key_system_visualizer_colorval"
        );

        // 4. Notifications, Popups & Multi-Window.
        Collections.addAll(keys,
                "pref_key_system_notifimportance",
                "pref_key_system_notifrowmenu",
                "pref_key_system_notifchannelsettings",
                "pref_key_system_expandnotifs",
                "pref_key_system_expandnotifs_apps",
                "pref_key_system_expandheadups",
                "pref_key_system_expandheadups_apps",
                "pref_key_system_betterpopups_allowfloat",
                "pref_key_system_betterpopups_allowfloat_apps",
                "pref_key_system_betterpopups_allowfloat_apps_black",
                "pref_key_system_notify_openinfw",
                "pref_key_system_notify_openinfw_in_whitelist",
                "pref_key_system_notify_openinfw_apps",
                "pref_key_system_fw_remember_notification_window",
                "pref_key_system_fw_forcein_actionsend",
                "pref_key_system_fw_forcein_actionsend_in_whitelist",
                "pref_key_system_fw_forcein_actionsend_apps",
                "pref_key_system_fw_splitscreen"
        );

        // 5. Screen & Lockscreen (wifipassword verified in Stage 1; nopassword remains unverified).
        Collections.addAll(keys,
                "pref_key_system_wifipassword",
                "pref_key_system_autobrightness_cat",
                "pref_key_system_autobrightness",
                "pref_key_system_autobrightness_limitmin",
                "pref_key_system_autobrightness_min",
                "pref_key_system_autobrightness_limitmax",
                "pref_key_system_autobrightness_max",
                "pref_key_system_autobrightness_reset_when_screenoff",
                "pref_key_system_nolightuponcharges",
                "pref_key_system_charginginfo_cat",
                "pref_key_system_charginginfo",
                "pref_key_system_charginginfo_view",
                "pref_key_system_charginginfo_current",
                "pref_key_system_charginginfo_voltage",
                "pref_key_system_charginginfo_wattage",
                "pref_key_system_charginginfo_temp",
                "pref_key_system_lsalarm_cat",
                "pref_key_system_lsalarm",
                "pref_key_system_lsalarm_all",
                "pref_key_system_lsalarm_format"
        );

        // 6. Launcher & Recents.
        for (String base : VERIFIED_GESTURE_BASES) {
            keys.add(base);
            for (String suffix : GESTURE_SUBKEY_SUFFIXES) {
                keys.add(base + suffix);
            }
        }
        Collections.addAll(keys,
                "pref_key_launcher_privacyapps_list",
                "pref_key_launcher_privacyapps_gest",
                "pref_key_launcher_disable_log",
                "pref_key_launcher_disable_wallpaperscale",
                "pref_key_system_recents_disable_wallpaperscale",
                "pref_key_system_recents_hide_statusbar",
                "pref_key_system_recents_blur",
                "pref_key_launcher_folder_cols",
                "pref_key_launcher_folderwidth",
                "pref_key_launcher_closefolders",
                "pref_key_launcher_horizmargin",
                "pref_key_launcher_topmargin",
                "pref_key_launcher_horizwidgetmargin",
                "pref_key_system_resizablewidgets",
                "pref_key_launcher_infinitescroll",
                "pref_key_launcher_hideseekpoints",
                "pref_key_launcher_hideseekpoints_edit",
                "pref_key_launcher_indicatorheight",
                "pref_key_launcher_indicator_topmargin",
                "pref_key_launcher_iconscale",
                "pref_key_launcher_titlefontsize",
                "pref_key_launcher_titletopmargin",
                "pref_key_launcher_renameapps",
                "pref_key_launcher_renameapps_list"
        );

        // 7. Controls & Various.
        Collections.addAll(keys,
                "pref_key_controls_fsg_width",
                "pref_key_controls_fsg_coverage",
                "pref_key_controls_hidenavbar_whenscreenshot",
                "pref_key_various_appdetails",
                "pref_key_various_show_battery_temperature",
                "pref_key_various_disable_dock_suggest",
                "pref_key_various_installappinfo"
        );

        return Collections.unmodifiableSet(keys);
    }

    private static Map<String, Integer> buildLegacyIntDefaults() {
        Map<String, Integer> defaults = new LinkedHashMap<>();
        defaults.put("pref_key_launcher_dock_height", 60);
        defaults.put("pref_key_system_lstimeout", 3);
        defaults.put("pref_key_system_chargeanimtime", 20);
        defaults.put("pref_key_system_statusbarheight", 11);
        defaults.put("pref_key_system_statusbar_iconsize", 6);
        defaults.put("pref_key_system_statusbar_topmargin_val", 1);
        defaults.put("pref_key_system_statusbar_horizmargin_left", 16);
        defaults.put("pref_key_system_statusbar_horizmargin_right", 16);
        defaults.put("pref_key_system_drawer_date_fontsize", 12);
        defaults.put("pref_key_system_drawer_blur", 100);
        defaults.put("pref_key_system_applock_timeout", 1);
        defaults.put("pref_key_system_other_wallpaper_scale", 6);
        defaults.put("pref_key_system_statusbar_batterystyle_fontsize", 15);
        defaults.put("pref_key_system_statusbar_batterystyle_mark_fontsize", 15);
        defaults.put("pref_key_system_statusbar_batterystyle_verticaloffset", 8);
        defaults.put("pref_key_system_statusbar_batterystyle_mark_verticaloffset", 17);
        return Collections.unmodifiableMap(defaults);
    }

    private static Map<String, String> buildLegacyStringDefaults() {
        Map<String, String> defaults = new LinkedHashMap<>();
        defaults.put("pref_key_controls_volumemedia_up", "0");
        defaults.put("pref_key_controls_volumemedia_down", "0");
        defaults.put("pref_key_various_showcallui", "0");
        defaults.put("pref_key_system_maxsbicons", "0");
        defaults.put("pref_key_system_statusbarcontrols_sens_bright", "2");
        defaults.put("pref_key_system_statusbarcontrols_sens_vol", "2");
        defaults.put("pref_key_controls_fingerprintsuccess", "1");
        defaults.put("pref_key_launcher_wallpaper_colormode", "1");
        defaults.put("pref_key_system_blocktoasts", "1");
        defaults.put("pref_key_system_colorizenotifs", "1");
        defaults.put("pref_key_system_gallery_screenshots_path", "1");
        defaults.put("pref_key_system_statusbaricons_wifistandard", "1");
        defaults.put("pref_key_system_vibration", "1");
        defaults.put("pref_key_system_albumartonlock_scale", "1");
        defaults.put("pref_key_system_noscreenlock", "1");
        defaults.put("pref_key_system_noscreenlock_req", "1");
        defaults.put("pref_key_system_screenshot_path", "1");
        defaults.put("pref_key_system_statusbar_clock_position", "1");
        defaults.put("pref_key_system_statusbarcontrols_dual", "1");
        defaults.put("pref_key_system_statusbarcontrols_single", "1");
        defaults.put("pref_key_various_appsort", "1");
        defaults.put("pref_key_various_calluibright_type", "1");
        return Collections.unmodifiableMap(defaults);
    }

    private static Map<String, String> buildLegacyBoolListParents() {
        Map<String, String> parents = new LinkedHashMap<>();
        parents.put("pref_key_controls_volumecursor_apps", "pref_key_controls_volumecursor");
        parents.put("pref_key_controls_fsg_horiz_apps", "pref_key_controls_fsg_horiz");
        parents.put("pref_key_system_ignorecalls_apps", "pref_key_system_ignorecalls");
        parents.put("pref_key_system_statusbarcolor_apps", "pref_key_system_statusbarcolor");
        parents.put("pref_key_system_hidefromrecents_apps", "pref_key_system_hidefromrecents");
        parents.put("pref_key_system_nooverscroll_apps", "pref_key_system_nooverscroll");
        parents.put("pref_key_system_cleanshare_apps", "pref_key_system_cleanshare");
        parents.put("pref_key_system_cleanopenwith_apps", "pref_key_system_cleanopenwith");
        parents.put("pref_key_system_forceclose_apps", "pref_key_system_forceclose");
        parents.put("pref_key_system_applock_list", "pref_key_system_applock");
        parents.put("pref_key_system_applock_skip_activities", "pref_key_system_applock_skip");
        return Collections.unmodifiableMap(parents);
    }
}
