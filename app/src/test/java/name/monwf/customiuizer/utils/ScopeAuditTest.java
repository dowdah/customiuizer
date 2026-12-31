package name.monwf.customiuizer.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

public final class ScopeAuditTest {
    private static final String SYSTEMUI = "com.android.systemui";
    private static final String SECURITY = "com.miui.securitycenter";
    private static final String INSTALLER = "com.miui.packageinstaller";
    private static final String HOME = "com.miui.home";
    private static final String WALLPAPER = "com.miui.miwallpaper";
    private static final String SYSTEM = "system";

    @Test
    public void missingIsNotUnknown() {
        var p = Map.of("pref_key_various_appdetails", true, "pref_key_various_installappinfo", true);
        assertNull(ScopeAudit.check(p, null, null));
        assertEquals(2, ScopeAudit.check(p, Set.of(), null).size());
        assertEquals(Set.of("com.miui.packageinstaller"),
                ScopeAudit.check(p, Set.of("com.miui.securitycenter"), null).keySet());
    }

    @Test
    public void allFiveSamplesGroupByPackageAndIgnoreWhenOff() {
        Set<String> securityKeys = Set.of(
                "pref_key_various_appdetails",
                "pref_key_various_show_battery_temperature",
                "pref_key_various_disable_dock_suggest",
                "pref_key_various_hide_report_ondetails");
        Set<String> installerKeys = Set.of("pref_key_various_installappinfo");
        Map<String, Object> p = new HashMap<>();
        for (String key : securityKeys) p.put(key, true);
        for (String key : installerKeys) p.put(key, true);

        var targets = ScopeAudit.targets(p, null);
        assertEquals(Set.of("com.miui.securitycenter", "com.miui.packageinstaller"), targets.keySet());
        assertEquals(securityKeys, targets.get("com.miui.securitycenter"));
        assertEquals(installerKeys, targets.get("com.miui.packageinstaller"));

        var missing = ScopeAudit.check(p, Set.of(), null);
        assertEquals(securityKeys, missing.get("com.miui.securitycenter"));
        assertEquals(installerKeys, missing.get("com.miui.packageinstaller"));
        assertEquals(2, missing.size());
        assertEquals(Map.of(), ScopeAudit.check(p, Set.of("com.miui.securitycenter", "com.miui.packageinstaller"), null));

        p.replaceAll((key, value) -> false);
        assertTrue(ScopeAudit.targets(p, null).isEmpty());
        assertTrue(ScopeAudit.check(p, Set.of(), null).isEmpty());
        assertNull(ScopeAudit.check(p, null, null));
    }

    @Test
    public void defaultsAndChildOptionsDoNotRequestScope() {
        assertTrue(ScopeAudit.targets(Map.of(), null).isEmpty());
        Map<String, Object> defaults = Map.ofEntries(
                Map.entry("pref_key_controls_fsg_coverage", 60),
                Map.entry("pref_key_system_cc_collapse_after_clicked", false),
                Map.entry("pref_key_system_volumeblur_collapsed", 0),
                Map.entry("pref_key_system_drawer_blur", 100),
                Map.entry("pref_key_launcher_dock_height", 60),
                Map.entry("pref_key_controls_mediaplayer_apps", Set.of("com.example.player")),
                Map.entry("pref_key_controls_volumecursor_reverse", true),
                Map.entry("pref_key_controls_volumecursor_apps", Set.of("com.example.app")),
                Map.entry("pref_key_system_cc_tile_enabled_color_custom", 0xff00ff00));
        assertTrue(ScopeAudit.targets(defaults, "com.sohu.inputmethod.sogou").isEmpty());
        assertTrue(ScopeAudit.check(defaults, Set.of(), "com.sohu.inputmethod.sogou").isEmpty());
        assertTrue(ScopeAudit.unresolved(defaults, null).isEmpty());
    }

    @Test
    public void launcherDisableLogNeedsHomeOnlyWhenExplicitlyTrue() {
        assertTargets("pref_key_launcher_disable_log", true, HOME);
        assertTrue(ScopeAudit.targets(Map.of("pref_key_launcher_disable_log", false), null).isEmpty());
        assertTrue(ScopeAudit.targets(Map.of(), null).isEmpty());
        assertEquals(Set.of(HOME), ScopeAudit.packagesFor("pref_key_launcher_disable_log"));
    }

    @Test
    public void settingsIconPositionUsesMainModuleGateForEveryEnabledValue() {
        assertTrue(ScopeAudit.targets(Map.of("pref_key_miuizer_settingsiconpos", "0"), null).isEmpty());
        assertTrue(ScopeAudit.targets(Map.of("pref_key_miuizer_settingsiconpos", 0), null).isEmpty());
        for (Object value : List.of("1", "2", "3", 1, 2, 3)) {
            assertTargets("pref_key_miuizer_settingsiconpos", value, "com.android.settings");
        }
        assertFalse(ScopeAudit.targets(Map.of("pref_key_various_appdetails", true), null)
                .containsKey("com.android.settings"));
    }

    @Test
    public void storedPreferencesApplyDefaultSettingsIconPositionWithoutMutatingSource() {
        Map<String, Object> stored = new HashMap<>();
        stored.put("pref_key_various_installappinfo", true);
        Map<String, Object> effective = ScopeAudit.effectivePreferences(stored);
        assertFalse(stored.containsKey("pref_key_miuizer_settingsiconpos"));
        assertEquals("1", effective.get("pref_key_miuizer_settingsiconpos"));
        var missing = ScopeAudit.check(effective, Set.of(), null);
        assertEquals(Set.of("pref_key_miuizer_settingsiconpos"), missing.get("com.android.settings"));
        assertEquals(Set.of("pref_key_various_installappinfo"), missing.get("com.miui.packageinstaller"));

        var disabled = ScopeAudit.effectivePreferences(Map.of("pref_key_miuizer_settingsiconpos", "0"));
        assertEquals("0", disabled.get("pref_key_miuizer_settingsiconpos"));
        assertFalse(ScopeAudit.check(disabled, Set.of(), null).containsKey("com.android.settings"));

        var custom = ScopeAudit.effectivePreferences(Map.of("pref_key_miuizer_settingsiconpos", "2"));
        assertEquals("2", custom.get("pref_key_miuizer_settingsiconpos"));
        assertTrue(ScopeAudit.check(custom, Set.of("com.android.settings"), null).isEmpty());
    }

    @Test
    public void notificationControlCenterBatteryAndVisualizerNeedSystemUi() {
        assertTargets("pref_key_system_notifrowmenu", true, SYSTEMUI);
        assertTargets("pref_key_system_betterpopups_center", true, SYSTEMUI);
        assertTargets("pref_key_system_removedismiss", true, SYSTEMUI);
        assertTargets("pref_key_system_betterpopups_autoclose_expanded", true, SYSTEMUI);
        assertTargets("pref_key_system_expandnotifs", "2", SYSTEMUI);
        assertTargets("pref_key_system_notify_openinfw", true, SYSTEMUI);
        assertTargets("pref_key_system_fw_remember_notification_window", true, SYSTEMUI);
        assertTargets("pref_key_system_betterpopups_allowfloat", true, SYSTEMUI);
        assertTargets("pref_key_system_cc_collapse_after_clicked", true, SYSTEMUI);
        assertTargets("pref_key_system_ccgridcolumns", 5, SYSTEMUI);
        assertTargets("pref_key_system_volumeblur_collapsed", 35, SYSTEMUI);
        assertTargets("pref_key_system_cc_volume_showpct", true, SYSTEMUI);
        assertTargets("pref_key_system_showpct", true, SYSTEMUI);
        assertTargets("pref_key_system_cc_tile_enabled_color", true, SYSTEMUI);
        assertTargets("pref_key_system_cc_hide_edit", true, SYSTEMUI);
        assertTargets("pref_key_system_batteryindicator", true, SYSTEMUI);
        assertTargets("pref_key_system_visualizer", true, SYSTEMUI);
        assertTargets("pref_key_system_chargeanimtime", 10, SYSTEMUI);
        assertTargets("pref_key_system_albumartonlock", true, SYSTEMUI);
    }

    @Test
    public void hardKeysBrightnessAndSharingNeedFramework() {
        assertTargets("pref_key_controls_backlong_action", 2, SYSTEM);
        assertTargets("pref_key_controls_homelong_action", 2, SYSTEM);
        assertTargets("pref_key_controls_menulong_action", 2, SYSTEM);
        assertTargets("pref_key_controls_powerdt_action", 2, SYSTEM);
        assertTargets("pref_key_controls_volumedowndt_torch", true, SYSTEM);
        assertTargets("pref_key_controls_powerflash", true, SYSTEM);
        assertTargets("pref_key_controls_fingerprintfailure", true, SYSTEM);
        assertTargets("pref_key_controls_fingerprintsuccess", "2", SYSTEM);
        assertTargets("pref_key_controls_gesture_double_backtap_action", 2, SYSTEM);
        assertTargets("pref_key_controls_gesture_triple_backtap_action", 2, SYSTEM);
        assertTargets("pref_key_system_autobrightness", true, SYSTEM);
        assertTargets("pref_key_system_autobrightness_reset_when_screenoff", true, SYSTEM);
        assertTargets("pref_key_system_cleanshare", true, SYSTEM);
        assertTargets("pref_key_system_cleanopenwith", true, SYSTEM);
        assertTargets("pref_key_system_fw_forcein_actionsend", true, SYSTEM);
        assertTargets("pref_key_system_vibration", "2", SYSTEM);
        assertTargets("pref_key_system_blocktoasts", "2", SYSTEM);
        assertTargets("pref_key_system_nolightuponcharges", "2", SYSTEM, SYSTEMUI);
        assertTargets("pref_key_system_nolightuponcharges", "3", SYSTEMUI);
    }

    @Test
    public void launcherLayoutGesturesAndRecentsNeedHomeOrWallpaper() {
        assertTargets("pref_key_launcher_folder_cols", 4, HOME);
        assertTargets("pref_key_launcher_folderwidth", true, HOME);
        assertTargets("pref_key_launcher_dock_height", 70, HOME);
        assertTargets("pref_key_launcher_docktitles", true, HOME);
        assertTargets("pref_key_launcher_swipedown_action", 2, HOME);
        assertTargets("pref_key_launcher_swipeup2_action", 2, HOME);
        assertTargets("pref_key_launcher_iconscale", 50, HOME);
        assertTargets("pref_key_launcher_wallpaper_colormode", "2", HOME);
        assertTargets("pref_key_controls_fsg_coverage", 61, HOME);
        assertTargets("pref_key_controls_fsg_width", 110, HOME);
        assertTargets("pref_key_controls_fsg_horiz", true, HOME);
        assertTargets("pref_key_system_recents_blur", 50, HOME);
        assertTargets("pref_key_system_recents_hide_statusbar", true, HOME);
        assertTargets("pref_key_system_recents_disable_wallpaperscale", true, HOME);
        assertTargets("pref_key_launcher_disable_wallpaperscale", true, HOME, WALLPAPER);
        assertTargets("pref_key_system_removecleaner", true, HOME);
        assertTargets("pref_key_system_hidefromrecents", true, HOME);
        assertTargets("pref_key_launcher_hideseekpoints", true, HOME);
        assertTargets("pref_key_launcher_privacyapps_gest", true, HOME);
        assertTargets("pref_key_launcher_spread_action", 2, HOME);
    }

    @Test
    public void multiWindowTargetsFollowEveryHook() {
        assertTargets("pref_key_system_fw_splitscreen", true, SYSTEM, HOME);
        assertTargets("pref_key_system_cc_freeform_when_longclick", true, SYSTEM, SYSTEMUI);
        assertTargets("pref_key_system_fw_noblacklist", true, SYSTEM, SYSTEMUI);

        var p = Map.of("pref_key_system_fw_splitscreen", true);
        var missing = ScopeAudit.check(p, Set.of(), null);
        assertEquals(Set.of(SYSTEM, HOME), missing.keySet());
        assertEquals(Set.of("pref_key_system_fw_splitscreen"), missing.get(SYSTEM));
        assertEquals(Set.of("pref_key_system_fw_splitscreen"), missing.get(HOME));
        assertEquals(Set.of(SYSTEM), ScopeAudit.check(p, Set.of(HOME), null).keySet());
        assertTrue(ScopeAudit.check(p, Set.of(SYSTEM, HOME), null).isEmpty());
    }

    @Test
    public void otherTargetsMatchTheirActualProcesses() {
        assertTargets("pref_key_various_appsort", "2", SECURITY);
        assertTargets("pref_key_various_enable_expand_sidebar", true, SECURITY);
        assertTargets("pref_key_various_restrictapp", true, SECURITY, "com.miui.powerkeeper");
        assertTargets("pref_key_various_persist_batteryoptimization", true, "com.miui.powerkeeper");
        assertTargets("pref_key_various_miuiinstaller", true, INSTALLER);
        assertTargets("pref_key_system_wifipassword", true, "com.android.settings");
        assertTargets("pref_key_miuizer_settingsiconpos", "2", "com.android.settings");
        assertTargets("pref_key_system_notifimportance", true, SYSTEMUI, "com.android.settings");
        assertTargets("pref_key_system_disableanynotif", true, SYSTEMUI, SYSTEM, "com.android.settings");
        assertTargets("pref_key_system_hidestatusbar_whenscreenshot", true, SYSTEMUI, "com.miui.screenshot");
        assertTargets("pref_key_system_screenshot", true, "com.miui.screenshot");
        assertTargets("pref_key_system_screenshot_overlay", true, SYSTEM, SYSTEMUI);
        assertTargets("pref_key_various_calluibright", true, "com.android.incallui");
        assertTargets("pref_key_various_showcallui", "2", SYSTEMUI, "com.android.incallui");
    }

    @Test
    public void mediaAddsOnlySelectedPlayersWhenActionEnabled() {
        var p = Map.of(
                "pref_key_controls_volumemedia_up", "2",
                "pref_key_controls_mediaplayer_apps", Set.of("com.example.a", "com.example.b"));
        var targets = ScopeAudit.targets(p, null);
        assertEquals(Set.of(SYSTEM, "com.example.a", "com.example.b"), targets.keySet());
        assertEquals(Set.of("pref_key_controls_volumemedia_up"), targets.get(SYSTEM));
        assertEquals(Set.of("pref_key_controls_volumemedia_up"), targets.get("com.example.a"));
        assertEquals(Set.of("com.example.a", "com.example.b"),
                ScopeAudit.check(p, Set.of(SYSTEM), null).keySet());

        var both = Map.of(
                "pref_key_controls_volumemedia_up", "2",
                "pref_key_controls_volumemedia_down", "3",
                "pref_key_controls_mediaplayer_apps", Set.of("com.example.a"));
        assertEquals(Set.of("pref_key_controls_volumemedia_up", "pref_key_controls_volumemedia_down"),
                ScopeAudit.targets(both, null).get("com.example.a"));

        var disabled = ScopeAudit.targets(Map.of(
                "pref_key_controls_volumemedia_up", "0",
                "pref_key_controls_volumemedia_down", "0",
                "pref_key_controls_mediaplayer_apps", Set.of("com.example.a")), null);
        assertTrue(disabled.isEmpty());
    }

    @Test
    public void cursorTargetsUseSupportedInputMethodAndSystemUiForegroundTracking() {
        String ime = "com.sohu.inputmethod.sogou.xiaomi";
        var p = Map.of("pref_key_controls_volumecursor", true);
        var withIme = ScopeAudit.targets(p, ime);
        assertEquals(Set.of(SYSTEMUI, ime), withIme.keySet());
        assertEquals(Set.of("pref_key_controls_volumecursor"), withIme.get(ime));
        assertTrue(ScopeAudit.unresolved(p, ime).isEmpty());

        var withoutIme = ScopeAudit.targets(p, null);
        assertEquals(Set.of(SYSTEMUI), withoutIme.keySet());
        assertEquals(Set.of("pref_key_controls_volumecursor"), ScopeAudit.unresolved(p, null));

        var otherIme = ScopeAudit.targets(p, "com.example.keyboard");
        assertEquals(Set.of(SYSTEMUI), otherIme.keySet());
        assertTrue(ScopeAudit.unresolved(p, "com.example.keyboard").isEmpty());
    }

    @Test
    public void inputMethodRepairNeedsParentAndSupportedKeyboard() {
        String ime = "com.baidu.input_mi";
        var onlyChild = Map.of("pref_key_controls_nonavbar_fix_inputmethod", true);
        assertTrue(ScopeAudit.targets(onlyChild, ime).isEmpty());

        var both = Map.of(
                "pref_key_controls_nonavbar", true,
                "pref_key_controls_nonavbar_fix_inputmethod", true);
        var targets = ScopeAudit.targets(both, ime);
        assertEquals(Set.of(SYSTEMUI, HOME, ime), targets.keySet());
        assertEquals(Set.of("pref_key_controls_nonavbar"), targets.get(SYSTEMUI));
        assertEquals(Set.of("pref_key_controls_nonavbar"), targets.get(HOME));
        assertEquals(Set.of("pref_key_controls_nonavbar_fix_inputmethod"), targets.get(ime));
        assertEquals(Set.of("pref_key_controls_nonavbar_fix_inputmethod"), ScopeAudit.unresolved(both, null));
    }

    @Test
    public void gboardPaddingOnlyAppliesToGboard() {
        Set<String> gboardKeys = Set.of(
                "pref_key_various_gboardpadding_port", "pref_key_various_gboardpadding_land");
        var p = Map.of(
                "pref_key_various_gboardpadding_port", 12,
                "pref_key_various_gboardpadding_land", 8);
        String gboard = "com.google.android.inputmethod.latin";
        assertEquals(Map.of(gboard, gboardKeys), ScopeAudit.targets(p, gboard));
        assertTrue(ScopeAudit.unresolved(p, gboard).isEmpty());

        String otherIme = "com.sohu.inputmethod.sogou";
        assertTrue(ScopeAudit.targets(p, otherIme).isEmpty());
        assertEquals(gboardKeys, ScopeAudit.unresolved(p, otherIme));
        assertEquals(gboardKeys, ScopeAudit.unresolved(p, null));

        var off = Map.of(
                "pref_key_various_gboardpadding_port", 0,
                "pref_key_various_gboardpadding_land", 0);
        assertTrue(ScopeAudit.unresolved(off, otherIme).isEmpty());
        assertTrue(ScopeAudit.unresolved(off, null).isEmpty());
    }

    @Test
    public void perAppOptionsListOnlySelectedApps() {
        var p = Map.of(
                "pref_key_system_statusbarcolor", true,
                "pref_key_system_statusbarcolor_apps", Set.of("com.example.one", "com.example.two"));
        assertEquals(Set.of("com.example.one", "com.example.two"), ScopeAudit.targets(p, null).keySet());
        assertEquals(Set.of("pref_key_system_statusbarcolor"), ScopeAudit.targets(p, null).get("com.example.one"));
        assertTrue(ScopeAudit.targets(Map.of(
                "pref_key_system_statusbarcolor", false,
                "pref_key_system_statusbarcolor_apps", Set.of("com.example.one")), null).isEmpty());
        assertTrue(ScopeAudit.targets(Map.of("pref_key_system_statusbarcolor", true), null).isEmpty());

        var overscroll = Map.of(
                "pref_key_system_nooverscroll", true,
                "pref_key_system_nooverscroll_apps", Set.of("com.example.three"));
        assertEquals(Map.of("com.example.three", Set.of("pref_key_system_nooverscroll")),
                ScopeAudit.targets(overscroll, null));
    }

    @Test
    public void readOnlyLookupReturnsTargetsForDisabledAndDynamicKeys() {
        assertEquals(Set.of("com.miui.securitycenter"), ScopeAudit.packagesFor("pref_key_various_appdetails"));
        assertEquals(Set.of(HOME, WALLPAPER), ScopeAudit.packagesFor("pref_key_launcher_disable_wallpaperscale"));
        assertEquals(Set.of(SYSTEM, HOME), ScopeAudit.packagesFor("pref_key_system_fw_splitscreen"));
        assertEquals(Set.of(SYSTEMUI), ScopeAudit.packagesFor("pref_key_system_cc_collapse_after_clicked"));
        assertTrue(ScopeAudit.packagesFor("various_appdetails").isEmpty());
        assertTrue(ScopeAudit.packagesFor("pref_key_not_registered").isEmpty());
        assertThrows(UnsupportedOperationException.class,
                () -> ScopeAudit.packagesFor("pref_key_various_appdetails").add("com.example"));

        assertEquals(Set.of(SYSTEMUI), ScopeAudit.packagesFor("pref_key_controls_volumecursor"));
        assertEquals(Set.of(SYSTEMUI, "com.google.android.inputmethod.latin"),
                ScopeAudit.packagesFor("pref_key_controls_volumecursor", Map.of(), "com.google.android.inputmethod.latin"));
        assertEquals(Set.of(SYSTEM, "com.example.player"),
                ScopeAudit.packagesFor("pref_key_controls_volumemedia_up",
                        Map.of("pref_key_controls_mediaplayer_apps", Set.of("com.example.player")), null));

        assertEquals(Set.of(SYSTEMUI), ScopeAudit.packagesFor("pref_key_system_showpct_top"));
        assertEquals(Set.of(SYSTEMUI), ScopeAudit.packagesFor("pref_key_system_cc_tile_enabled_color_custom"));
        assertEquals(Set.of(SYSTEM), ScopeAudit.packagesFor("pref_key_controls_backlong"));
        assertEquals(Set.of(HOME), ScopeAudit.packagesFor("pref_key_launcher_swipedown"));
        assertEquals(Set.of(HOME), ScopeAudit.packagesFor("pref_key_launcher_hideseekpoints_edit"));
        assertEquals(Set.of("com.example.one"),
                ScopeAudit.packagesFor("pref_key_system_statusbarcolor_apps",
                        Map.of("pref_key_system_statusbarcolor_apps", Set.of("com.example.one")), null));
    }

    @Test
    public void snapshotsAreImmutableAndUnknownCarriesNoMissing() {
        var source = new LinkedHashMap<String, Set<String>>();
        source.put(HOME, new LinkedHashSet<>(Set.of("pref_key_system_fw_splitscreen")));
        var snapshot = new ScopeAudit.Snapshot(4, true, source);
        source.get(HOME).add("tampered");
        source.put("com.example", Set.of("tampered"));
        assertEquals(Set.of("pref_key_system_fw_splitscreen"), snapshot.missing().get(HOME));
        assertFalse(snapshot.missing().containsKey("com.example"));
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.missing().get(HOME).add("tampered"));

        var unknown = new ScopeAudit.Snapshot(5, false, source);
        assertTrue(unknown.missing().isEmpty());
        assertEquals(5, unknown.generation());
    }

    @Test
    public void lateSnapshotAfterDisconnectIsDiscarded() {
        var tracker = new ScopeAudit.Tracker();
        var p = Map.of("pref_key_system_visualizer", true);
        long first = tracker.bind();
        var known = tracker.publish(first, Set.of(), p, null);
        assertTrue(known.known());
        assertEquals(Set.of(SYSTEMUI), known.missing().keySet());

        tracker.disconnect();
        var disconnected = tracker.snapshot();
        assertFalse(disconnected.known());
        assertTrue(disconnected.missing().isEmpty());
        assertEquals(2, disconnected.generation());

        var stale = tracker.publish(first, Set.of(SYSTEMUI), p, null);
        assertEquals(disconnected, stale);
        assertEquals(disconnected, tracker.snapshot());
        assertFalse(tracker.snapshot().known());
        assertEquals(2, tracker.snapshot().generation());

        long second = tracker.bind();
        assertEquals(3, second);
        assertFalse(tracker.snapshot().known());
        var rebound = tracker.publish(second, Set.of(SYSTEMUI), p, null);
        assertTrue(rebound.known());
        assertTrue(rebound.missing().isEmpty());
        assertEquals(rebound, tracker.snapshot());
        assertEquals(rebound, tracker.publish(first, Set.of(), p, null));
        assertEquals(rebound, tracker.snapshot());
    }

    @Test
    public void deathInvalidatesInFlightReadBeforeWorkerCanDrain() throws Exception {
        var tracker = new ScopeAudit.Tracker();
        Object service = new Object();
        long binding = tracker.bind(service);
        var result = new java.util.concurrent.CompletableFuture<Set<String>>();
        var reader = result.thenApply(scope -> tracker.publish(binding, scope,
                Map.of("pref_key_system_visualizer", true), null));
        assertTrue(tracker.disconnect(service));
        assertFalse(tracker.disconnect(service));
        result.complete(Set.of());
        var completed = reader.get(1, java.util.concurrent.TimeUnit.SECONDS);
        assertFalse(completed.known());
        assertTrue(completed.missing().isEmpty());
        assertEquals(binding + 1, completed.generation());
    }

    @Test
    public void lateDeathOfPreviousServiceDoesNotInvalidateReboundScope() {
        var tracker = new ScopeAudit.Tracker();
        Object old = new String("equal");
        Object replacement = new String("equal");
        long first = tracker.bind(old);
        long second = tracker.bind(replacement);
        var known = tracker.publish(second, Set.of(SYSTEMUI), Map.of("pref_key_system_visualizer", true), null);
        assertFalse(tracker.disconnect(old));
        assertEquals(known, tracker.unknown(first));
        assertTrue(tracker.snapshot().known());
        assertTrue(tracker.disconnect(replacement));
        assertFalse(tracker.snapshot().known());
    }

    @Test
    public void trackerTreatsUnavailableOrFailedScopeReadAsUnknown() {
        var tracker = new ScopeAudit.Tracker();
        var p = Map.of("pref_key_system_visualizer", true);
        long generation = tracker.bind();
        assertFalse(tracker.snapshot().known());
        assertTrue(tracker.snapshot().missing().isEmpty());

        var unavailable = tracker.publish(generation, null, p, null);
        assertFalse(unavailable.known());
        assertTrue(unavailable.missing().isEmpty());
        assertEquals(unavailable, tracker.snapshot());

        var known = tracker.publish(generation, Set.of(), p, null);
        assertTrue(known.known());
        assertEquals(Set.of(SYSTEMUI), known.missing().keySet());
        tracker.unknown(generation);
        assertFalse(tracker.snapshot().known());
        assertTrue(tracker.snapshot().missing().isEmpty());
        assertEquals(generation, tracker.snapshot().generation());
    }

    @Test
    public void nullScopeListIsUnknownButEmptyListIsKnownEmpty() {
        assertNull(PreferenceSync.copyScope(null));
        assertEquals(Set.of(), PreferenceSync.copyScope(List.of()));
        assertEquals(Set.of(SYSTEM), PreferenceSync.copyScope(List.of(SYSTEM)));
    }

    private static void assertTargets(String key, Object value, String... packages) {
        var expected = new HashMap<String, Set<String>>();
        for (String pkg : packages) expected.put(pkg, Set.of(key));
        assertEquals(expected, ScopeAudit.targets(Map.of(key, value), null));
    }

    @Test
    public void independentTileAndWindowSwitchesKeepTheirOwnTargets() {
        for (String key : Set.of("system_fivegtile", "system_cc_fpstile", "system_cc_floatingtimetile")) {
            assertTargets("pref_key_" + key, true, SYSTEMUI);
            assertEquals(Map.of(), ScopeAudit.targets(Map.of("pref_key_" + key, false), null));
        }
        assertTargets("pref_key_system_qshaptics", "2", SYSTEMUI);
        assertTargets("pref_key_system_fw_remember_global_window", true, SYSTEM);
        assertTargets("pref_key_system_autobrightness_reset_when_screenoff", true, SYSTEM);
        assertEquals(Map.of(), ScopeAudit.targets(Map.of("pref_key_system_batteryindicator_charging_animation",
                true, "pref_key_system_batteryindicator", false), null));
        assertEquals(Set.of(SYSTEMUI), ScopeAudit.packagesFor("pref_key_system_batteryindicator_charging_animation"));
        assertEquals(Map.of(SYSTEMUI, Set.of("pref_key_system_batteryindicator")), ScopeAudit.targets(Map.of(
                "pref_key_system_batteryindicator_charging_animation", true, "pref_key_system_batteryindicator", true), null));
    }

    @Test
    public void effectivePreferencesFilterUnverifiedAndPermanentlyDisabledKeys() {
        Map<String, Object> stored = new HashMap<>();
        stored.put("pref_key_various_hide_report_ondetails", true);
        stored.put("pref_key_various_appdetails", true);
        stored.put("pref_key_system_cc_switch_qsandnotification", true);
        stored.put("pref_key_launcher_unlockgrids", true);
        stored.put("pref_key_system_hidestatusbar_whenscreenrecord", true);

        Map<String, Object> defaultEffective = ScopeAudit.effectivePreferences(stored);
        assertFalse(defaultEffective.containsKey("pref_key_various_hide_report_ondetails"));
        assertTrue(defaultEffective.containsKey("pref_key_various_appdetails"));
        assertFalse(defaultEffective.containsKey("pref_key_system_cc_switch_qsandnotification"));
        assertFalse(defaultEffective.containsKey("pref_key_launcher_unlockgrids"));
        assertFalse(defaultEffective.containsKey("pref_key_system_hidestatusbar_whenscreenrecord"));
        assertEquals("1", defaultEffective.get("pref_key_miuizer_settingsiconpos"));
        assertEquals(Set.of("pref_key_various_appdetails"),
                ScopeAudit.check(defaultEffective, Set.of(), null).get(SECURITY));
        assertTrue(stored.containsKey("pref_key_various_hide_report_ondetails"));

        stored.put(FeatureCatalog.SHOW_UNVERIFIED_KEY, true);
        Map<String, Object> experimentalEffective = ScopeAudit.effectivePreferences(stored);
        assertTrue(experimentalEffective.containsKey("pref_key_various_hide_report_ondetails"));
        assertFalse(experimentalEffective.containsKey("pref_key_system_cc_switch_qsandnotification"));
        assertFalse(experimentalEffective.containsKey("pref_key_launcher_unlockgrids"));
        assertFalse(experimentalEffective.containsKey("pref_key_system_hidestatusbar_whenscreenrecord"));
        assertEquals(Set.of("pref_key_various_appdetails", "pref_key_various_hide_report_ondetails"),
                ScopeAudit.check(experimentalEffective, Set.of(), null).get(SECURITY));
    }
}
