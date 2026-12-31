package name.monwf.customiuizer.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import name.monwf.customiuizer.mods.eufixer.EuFixerPrefs;

import org.junit.Test;

public final class FeatureCatalogTest {
    private static final List<String> PERMANENTLY_DISABLED = List.of(
            "pref_key_system_cc_switch_qsandnotification",
            "pref_key_launcher_unlockgrids",
            "pref_key_system_hidestatusbar_whenscreenrecord"
    );

    private static final List<String> GESTURE_SUFFIXES = List.of(
            "_action", "_toggle", "_app", "_app_user", "_activity",
            "_activity_user", "_shortcut", "_shortcut_intent", "_shortcut_name"
    );

    @Test
    public void fullKeyNormalizesBareFeatureKeysWithoutCorruptingSpecialKeys() {
        assertNull(FeatureCatalog.fullKey(null));
        assertEquals("", FeatureCatalog.fullKey(""));
        assertEquals("prefs", FeatureCatalog.fullKey("prefs"));
        assertEquals("prefs_cat", FeatureCatalog.fullKey("prefs_cat"));
        assertEquals("prefs_system_statusbar_showdevicetemperature_cat",
                FeatureCatalog.fullKey("prefs_system_statusbar_showdevicetemperature_cat"));
        assertEquals("pref_key_system_statusbar_dualrows",
                FeatureCatalog.fullKey("pref_key_system_statusbar_dualrows"));
        assertEquals("pref_key_system_statusbar_dualrows",
                FeatureCatalog.fullKey("system_statusbar_dualrows"));
        assertEquals("pref_key_launcher_renameapps_list:com.example|Main|0",
                FeatureCatalog.fullKey("pref_key_launcher_renameapps_list:com.example|Main|0"));
        assertEquals("pref_key_launcher_renameapps_list:com.example|Main|0",
                FeatureCatalog.fullKey("launcher_renameapps_list:com.example|Main|0"));
    }

    @Test
    public void isExperimentalEnabledRequiresStrictBooleanTrue() {
        assertFalse(FeatureCatalog.isExperimentalEnabled(null));
        assertFalse(FeatureCatalog.isExperimentalEnabled(Map.of()));
        assertFalse(FeatureCatalog.isExperimentalEnabled(Map.of(FeatureCatalog.SHOW_UNVERIFIED_KEY, false)));
        assertFalse(FeatureCatalog.isExperimentalEnabled(Map.of(FeatureCatalog.SHOW_UNVERIFIED_KEY, "true")));
        assertTrue(FeatureCatalog.isExperimentalEnabled(Map.of(FeatureCatalog.SHOW_UNVERIFIED_KEY, true)));
    }

    @Test
    public void permanentlyDisabledKeysRemainBlockedEvenInExperimentalMode() {
        for (String key : PERMANENTLY_DISABLED) {
            assertTrue(key, FeatureCatalog.isPermanentlyDisabled(key));
            assertFalse(key, FeatureCatalog.isVerified(key));
            assertFalse(key, FeatureCatalog.isAppSetting(key));
            assertFalse(key, FeatureCatalog.isVisible(key, false));
            assertFalse(key, FeatureCatalog.isVisible(key, true));
            assertFalse(key, FeatureCatalog.allowHostKey(key, false));
            assertFalse(key, FeatureCatalog.allowHostKey(key, true));
            assertFalse(key, FeatureCatalog.needsExperimentalBadge(key, false));
            assertFalse(key, FeatureCatalog.needsExperimentalBadge(key, true));
        }
        assertTrue(FeatureCatalog.isPermanentlyDisabled("launcher_unlockgrids"));
        assertFalse(FeatureCatalog.isVisible("launcher_unlockgrids", true));
    }

    @Test
    public void appSettingsAreAlwaysVisibleAllowedAndNeverBadged() {
        List<String> appKeys = List.of(
                "prefs", "prefs_cat", "pref_key_cat", "pref_key_warning", "pref_key_scope_status",
                "pref_key_system", "pref_key_launcher", "pref_key_controls", "pref_key_various", "pref_key_eufixer",
                "pref_key_miuizer", "pref_key_miuizer_settings", "pref_key_miuizer_settingsiconpos",
                "pref_key_miuizer_launchericon", "pref_key_miuizer_locale", FeatureCatalog.SHOW_UNVERIFIED_KEY,
                "pref_key_support", "pref_key_website", "pref_key_payother", "pref_key_contact",
                "pref_key_releases", "pref_key_github", "pref_key_donate",
                "pref_key_eufixer_ui_smartcards_status", "pref_key_eufixer_ui_restart_weather",
                "pref_key_health_steps_permissions", "pref_key_health_step_widget"
        );
        for (String key : appKeys) {
            assertTrue(key, FeatureCatalog.isAppSetting(key));
            assertTrue(key, FeatureCatalog.isVisible(key, false));
            assertTrue(key, FeatureCatalog.isVisible(key, true));
            assertTrue(key, FeatureCatalog.allowHostKey(key, false));
            assertTrue(key, FeatureCatalog.allowHostKey(key, true));
            assertFalse(key, FeatureCatalog.needsExperimentalBadge(key, false));
            assertFalse(key, FeatureCatalog.needsExperimentalBadge(key, true));
        }
    }

    @Test
    public void verifiedWhitelistCoversAllCategoriesAndDerivedKeys() {
        for (String key : EuFixerPrefs.ALL_FEATURE_KEYS) {
            assertVerifiedOnly(key);
        }

        List<String> sampleVerified = List.of(
                "pref_key_system_detailednetspeed_cat",
                "pref_key_system_netspeed_independent",
                "pref_key_system_detailednetspeed_align",
                "pref_key_system_statusbar_dualrows",
                "pref_key_system_statusbar_line_spacing_multiplier",
                "pref_key_system_statusbar_mobile_signal_cat",
                "pref_key_system_statusbar_mobiletype_single",
                "pref_key_system_statusbar_dualsimin2rows_verticaloffset",
                "pref_key_system_statusbar_enable_weather_param",
                "pref_key_system_statusbar_clocktweak_cat",
                "pref_key_system_statusbar_clock_customformat",
                "pref_key_system_statusbar_batterytempandcurrent_cat",
                "pref_key_system_statusbar_batterytempandcurrent",
                "prefs_system_statusbar_showdevicetemperature_cat",
                "pref_key_system_statusbar_showdevicetemperature",
                "pref_key_system_statusbaricons_cat",
                "pref_key_system_statusbaricons_battery1",
                "pref_key_system_statusbaricons_alarmn",
                "pref_key_system_statusbaricons_signal_wificonnected",
                "pref_key_system_statusbaricons_wifi",
                "pref_key_system_statusbaricons_volte",
                "pref_key_system_hidestatusbar_whenscreenshot",
                "pref_key_system_statusbar_disable_taptotop",
                "pref_key_system_statusbar_stock_icons",
                "pref_key_system_batteryindicator_cat",
                "pref_key_system_batteryindicator_charging_animation",
                "pref_key_system_batteryindicator_test",
                "pref_key_system_showpct",
                "pref_key_system_showpct_top",
                "pref_key_system_cc_volume_showpct",
                "pref_key_system_volumeblur_collapsed",
                "pref_key_system_volumeblur_expanded",
                "pref_key_system_cc_collapse_after_clicked",
                "pref_key_system_ccgridcolumns",
                "pref_key_system_cc_tile_style_cat",
                "pref_key_system_cc_card_enabled_secondary_textcolor",
                "pref_key_system_qshaptics",
                "pref_key_system_qshaptics_ignore",
                "pref_key_system_cc_clocktweak_cat",
                "pref_key_system_cc_clock_customformat",
                "pref_key_system_cc_hidedate",
                "pref_key_system_cc_dateformat",
                "pref_key_system_qs_hideoperator",
                "pref_key_system_cc_hideoperator_delimiter",
                "pref_key_system_cc_hide_edit",
                "pref_key_system_cc_show_stepcount",
                "pref_key_system_visualizer_cat",
                "pref_key_system_visualizer_colorval",
                "pref_key_system_notifimportance",
                "pref_key_system_notifrowmenu",
                "pref_key_system_notifchannelsettings",
                "pref_key_system_expandnotifs_apps",
                "pref_key_system_expandheadups_apps",
                "pref_key_system_betterpopups_allowfloat_apps",
                "pref_key_system_betterpopups_allowfloat_apps_black",
                "pref_key_system_notify_openinfw_in_whitelist",
                "pref_key_system_fw_remember_notification_window",
                "pref_key_system_fw_forcein_actionsend_apps",
                "pref_key_system_fw_splitscreen",
                "pref_key_system_autobrightness_cat",
                "pref_key_system_autobrightness_max",
                "pref_key_system_autobrightness_reset_when_screenoff",
                "pref_key_system_nolightuponcharges",
                "pref_key_system_charginginfo_cat",
                "pref_key_system_charginginfo_temp",
                "pref_key_system_lsalarm_cat",
                "pref_key_system_lsalarm_format",
                "pref_key_system_wifipassword",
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
                "pref_key_launcher_renameapps_list",
                "pref_key_launcher_renameapps_list:com.example|MainActivity|0",
                "pref_key_controls_fsg_width",
                "pref_key_controls_fsg_coverage",
                "pref_key_controls_hidenavbar_whenscreenshot",
                "pref_key_various_appdetails",
                "pref_key_various_show_battery_temperature",
                "pref_key_various_disable_dock_suggest",
                "pref_key_various_installappinfo"
        );
        for (String key : sampleVerified) {
            assertVerifiedOnly(key);
        }

        for (String base : List.of(
                "pref_key_launcher_swipedown",
                "pref_key_launcher_swipedown2",
                "pref_key_launcher_swipeup",
                "pref_key_launcher_doubletap")) {
            assertVerifiedOnly(base);
            for (String suffix : GESTURE_SUFFIXES) {
                assertVerifiedOnly(base + suffix);
            }
        }

        assertTrue(FeatureCatalog.isVerified("system_wifipassword"));
        assertTrue(FeatureCatalog.isVerified("launcher_renameapps_list:com.example|Main|0"));
    }

    @Test
    public void unverifiedAndCategoryKeysRequireExperimentalModeAndReceiveBadge() {
        List<String> excluded = List.of(
                "pref_key_system_statusbar_mobiletype_show_never",
                "pref_key_system_statusbar_mobiletype_show_wificonnected",
                "pref_key_system_networkindicator_mobile",
                "pref_key_system_4gtolte",
                "pref_key_system_statusbar_clock_chip",
                "pref_key_system_statusbar_clock_chip_startcolor",
                "pref_key_system_statusbaricons_nfc",
                "pref_key_system_statusbaricons_clock",
                "pref_key_system_cc_slider_color_enable",
                "pref_key_system_cc_slider_progress_color",
                "pref_key_system_cc_slider_icon_color",
                "pref_key_system_cc_freeform_when_longclick",
                "pref_key_system_fivegtile",
                "pref_key_system_cc_fpstile",
                "pref_key_system_cc_floatingtimetile",
                "pref_key_system_fw_remember_global_window",
                "pref_key_system_fw_noblacklist",
                "pref_key_system_nopassword",
                "pref_key_launcher_swipeup2",
                "pref_key_launcher_swipeup2_action",
                "pref_key_launcher_swiperight",
                "pref_key_launcher_swipeleft",
                "pref_key_launcher_shake",
                "pref_key_launcher_pinch",
                "pref_key_launcher_spread",
                "pref_key_launcher_unlockhotseat",
                "pref_key_launcher_dock_height",
                "pref_key_launcher_dock_bottommargin",
                "pref_key_launcher_docktitles",
                "pref_key_controls_gesture_double_backtap_action",
                "pref_key_controls_powerdt_action",
                "pref_key_controls_volumemedia_up",
                "pref_key_controls_mediaplayer_apps",
                "pref_key_controls_nonavbar",
                "pref_key_controls_fingerprintscreen",
                "pref_key_various_hide_report_ondetails",
                "pref_key_system_cat_applock",
                "pref_key_launcher_cat_gestures",
                "pref_key_controls_cat_power"
        );
        for (String key : excluded) {
            assertFalse(key, FeatureCatalog.isVerified(key));
            assertFalse(key, FeatureCatalog.isAppSetting(key));
            assertFalse(key, FeatureCatalog.isVisible(key, false));
            assertTrue(key, FeatureCatalog.isVisible(key, true));
            assertFalse(key, FeatureCatalog.allowHostKey(key, false));
            assertTrue(key, FeatureCatalog.allowHostKey(key, true));
            assertFalse(key, FeatureCatalog.needsExperimentalBadge(key, false));
            assertTrue(key, FeatureCatalog.needsExperimentalBadge(key, true));
        }

        assertFalse(FeatureCatalog.isVisible(null, true));
        assertFalse(FeatureCatalog.allowHostKey(null, true));
        assertFalse(FeatureCatalog.needsExperimentalBadge(null, true));
    }

    @Test
    public void filterHostPrefsRespectsExperimentalModeAndPreservesValues() {
        assertTrue(FeatureCatalog.filterHostPrefs(null).isEmpty());
        assertTrue(FeatureCatalog.filterHostPrefs(Map.of()).isEmpty());

        Map<String, Object> raw = new HashMap<>();
        raw.put("pref_key_miuizer_settingsiconpos", "2");
        raw.put("pref_key_various_appdetails", true);
        raw.put("pref_key_various_hide_report_ondetails", true);
        raw.put("pref_key_system_cc_switch_qsandnotification", true);
        raw.put("pref_key_launcher_unlockgrids", true);
        raw.put("pref_key_system_hidestatusbar_whenscreenrecord", true);
        raw.put(null, true);
        raw.put("pref_key_system_statusbar_dualrows", null);

        Map<String, Object> normal = FeatureCatalog.filterHostPrefs(raw);
        assertEquals(Map.of(
                "pref_key_miuizer_settingsiconpos", "2",
                "pref_key_various_appdetails", true
        ), normal);

        raw.put(FeatureCatalog.SHOW_UNVERIFIED_KEY, true);
        Map<String, Object> experimental = FeatureCatalog.filterHostPrefs(raw);
        assertEquals(Map.of(
                "pref_key_miuizer_settingsiconpos", "2",
                "pref_key_various_appdetails", true,
                "pref_key_various_hide_report_ondetails", true,
                FeatureCatalog.SHOW_UNVERIFIED_KEY, true
        ), experimental);
    }

    @Test
    public void pausedLegacyKeysMatchBeforePrefsSchemaWithZeroFalsePositives() {
        Map<String, Object> beforePrefs = new LinkedHashMap<>();
        // App & UI settings
        beforePrefs.put("pref_key_miuizer_launchericon", true);
        beforePrefs.put("pref_key_miuizer_locale", "auto");
        beforePrefs.put("pref_key_miuizer_settingsiconpos", "1");
        // Verified active features (including Stage 1 PASS keys tq & wifipassword)
        beforePrefs.put("pref_key_controls_hidenavbar_whenscreenshot", true);
        for (String key : EuFixerPrefs.ALL_FEATURE_KEYS) beforePrefs.put(key, true);
        beforePrefs.put("pref_key_launcher_disable_log", true);
        beforePrefs.put("pref_key_system_cc_show_stepcount", true);
        beforePrefs.put("pref_key_system_cc_volume_showpct", true);
        beforePrefs.put("pref_key_system_charginginfo", true);
        beforePrefs.put("pref_key_system_detailednetspeed_icon", "1");
        beforePrefs.put("pref_key_system_detailednetspeed_lowlevel", 1);
        beforePrefs.put("pref_key_system_detailednetspeed_style", "2");
        beforePrefs.put("pref_key_system_hidestatusbar_whenscreenshot", true);
        beforePrefs.put("pref_key_system_lsalarm", true);
        beforePrefs.put("pref_key_system_netspeed_independent", true);
        beforePrefs.put("pref_key_system_notifimportance", true);
        beforePrefs.put("pref_key_system_statusbar_batterytempandcurrent", true);
        beforePrefs.put("pref_key_system_statusbar_batterytempandcurrent_content", "5");
        beforePrefs.put("pref_key_system_statusbar_clock_24hour_format", true);
        beforePrefs.put("pref_key_system_statusbar_clock_show_seconds", true);
        beforePrefs.put("pref_key_system_statusbar_clocktweak", true);
        beforePrefs.put("pref_key_system_statusbar_enable_weather_param", true);
        beforePrefs.put("pref_key_system_statusbar_showdevicetemperature", true);
        beforePrefs.put("pref_key_system_statusbaricons_alarmn", 12);
        beforePrefs.put("pref_key_system_statusbaricons_bluetoothicn", true);
        beforePrefs.put("pref_key_system_statusbaricons_btbattery", true);
        beforePrefs.put("pref_key_system_statusbaricons_signal", true);
        beforePrefs.put("pref_key_system_statusbaricons_signal_wificonnected", true);
        beforePrefs.put("pref_key_system_wifipassword", true);
        beforePrefs.put("pref_key_various_appdetails", true);
        beforePrefs.put("pref_key_various_disable_dock_suggest", true);
        beforePrefs.put("pref_key_various_installappinfo", true);
        beforePrefs.put("pref_key_various_show_battery_temperature", true);
        // Unverified keys stored at XML defaults or with inactive parents
        beforePrefs.put("pref_key_controls_fingerprintsuccess", "1");
        beforePrefs.put("pref_key_controls_volumemedia_down", "0");
        beforePrefs.put("pref_key_controls_volumemedia_up", "0");
        beforePrefs.put("pref_key_controls_volumemedia_vibrate", true);
        beforePrefs.put("pref_key_controls_volumemedia_vibrate_ignore", false);
        beforePrefs.put("pref_key_launcher_wallpaper_colormode", "1");
        beforePrefs.put("pref_key_system_blocktoasts", "1");
        beforePrefs.put("pref_key_system_colorizenotifs", "1");
        beforePrefs.put("pref_key_system_drawer_dateformat", "");
        beforePrefs.put("pref_key_system_gallery_screenshots_path", "1");
        beforePrefs.put("pref_key_system_maxsbicons", "0");
        beforePrefs.put("pref_key_system_notif_disable_strong_toast_always", true);
        beforePrefs.put("pref_key_system_statusbaricons_wifistandard", "1");
        beforePrefs.put("pref_key_system_vibration", "1");
        beforePrefs.put("pref_key_various_appsort", "1");
        beforePrefs.put("pref_key_various_showcallui", "0");
        // Single real paused legacy setting in before-prefs.xml
        beforePrefs.put("pref_key_various_hide_report_ondetails", true);

        assertEquals(Set.of("pref_key_various_hide_report_ondetails"),
                FeatureCatalog.pausedLegacyKeys(beforePrefs));
        assertEquals(1, FeatureCatalog.countPausedLegacyKeys(beforePrefs));

        beforePrefs.put(FeatureCatalog.SHOW_UNVERIFIED_KEY, true);
        assertTrue(FeatureCatalog.pausedLegacyKeys(beforePrefs).isEmpty());
        assertEquals(0, FeatureCatalog.countPausedLegacyKeys(beforePrefs));
    }

    @Test
    public void pausedLegacyKeysRespectParentStateDefaultsAndPermanentDisablement() {
        assertTrue(FeatureCatalog.pausedLegacyKeys(null).isEmpty());
        assertTrue(FeatureCatalog.pausedLegacyKeys(Map.of()).isEmpty());

        Map<String, Object> neutral = new LinkedHashMap<>();
        neutral.put("pref_key_launcher_dock_height", 60);
        neutral.put("pref_key_system_drawer_blur", 100);
        neutral.put("pref_key_system_lstimeout", 3);
        neutral.put("pref_key_system_chargeanimtime", 20);
        neutral.put("pref_key_system_statusbarheight", 11);
        neutral.put("pref_key_system_other_wallpaper_scale", 6);
        neutral.put("pref_key_system_applock_timeout", 1);
        neutral.put("pref_key_system_statusbar_horizmargin_left", 16);
        neutral.put("pref_key_system_statusbarcontrols_sens_bright", "2");
        neutral.put("pref_key_controls_gesture_double_backtap_action", 1);
        neutral.put("pref_key_controls_gesture_double_backtap_app", "com.example.app");
        neutral.put("pref_key_controls_mediaplayer_apps", Set.of("com.example.music"));
        neutral.put("pref_key_system_secureqs_wifi", true);
        neutral.put("pref_key_system_colorizenotifs_apps", Set.of("com.example.chat"));
        neutral.put("pref_key_system_applock_list", Set.of());
        neutral.put("pref_key_system_cc_switch_qsandnotification", true);
        neutral.put("pref_key_launcher_unlockgrids", true);
        neutral.put("pref_key_system_hidestatusbar_whenscreenrecord", true);
        neutral.put("pref_key_eufixer_ui_smartcards_status", "ready");
        neutral.put("pref_key_systemui_restart_time", 123456L);
        neutral.put("pref_key_system_cat_applock", true);
        assertTrue(FeatureCatalog.pausedLegacyKeys(neutral).isEmpty());

        Map<String, Object> active = new LinkedHashMap<>();
        active.put("pref_key_controls_gesture_double_backtap_action", 6);
        active.put("pref_key_launcher_dock_height", 72);
        active.put("pref_key_system_drawer_blur", 50);
        active.put("pref_key_system_statusbarcontrols_sens_bright", "3");
        active.put("pref_key_system_secureqs", true);
        active.put("pref_key_system_secureqs_wifi", true);
        active.put("pref_key_system_notif_disable_strong_toast", true);
        active.put("pref_key_system_notif_disable_strong_toast_always", true);
        active.put("pref_key_controls_volumemedia_up", "2");
        active.put("pref_key_controls_volumemedia_vibrate", true);
        active.put("pref_key_controls_mediaplayer_apps", Set.of("com.example.music"));
        active.put("pref_key_system_nopassword", true);

        Set<String> paused = FeatureCatalog.pausedLegacyKeys(active);
        assertEquals(Set.of(
                "pref_key_controls_gesture_double_backtap_action",
                "pref_key_launcher_dock_height",
                "pref_key_system_drawer_blur",
                "pref_key_system_statusbarcontrols_sens_bright",
                "pref_key_system_secureqs",
                "pref_key_system_secureqs_wifi",
                "pref_key_system_notif_disable_strong_toast",
                "pref_key_system_notif_disable_strong_toast_always",
                "pref_key_controls_volumemedia_up",
                "pref_key_controls_volumemedia_vibrate",
                "pref_key_controls_mediaplayer_apps",
                "pref_key_system_nopassword"
        ), paused);
        assertEquals(12, FeatureCatalog.countPausedLegacyKeys(active));
    }

    private static void assertVerifiedOnly(String key) {
        assertTrue(key, FeatureCatalog.isVerified(key));
        assertFalse(key, FeatureCatalog.isPermanentlyDisabled(key));
        assertFalse(key, FeatureCatalog.isAppSetting(key));
        assertTrue(key, FeatureCatalog.isVisible(key, false));
        assertTrue(key, FeatureCatalog.isVisible(key, true));
        assertTrue(key, FeatureCatalog.allowHostKey(key, false));
        assertTrue(key, FeatureCatalog.allowHostKey(key, true));
        assertFalse(key, FeatureCatalog.needsExperimentalBadge(key, false));
        assertFalse(key, FeatureCatalog.needsExperimentalBadge(key, true));
    }
}
