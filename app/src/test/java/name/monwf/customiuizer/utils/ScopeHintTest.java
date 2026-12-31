package name.monwf.customiuizer.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.junit.Test;

public final class ScopeHintTest {
    private static final String SECURITY = "com.miui.securitycenter";
    private static final String INSTALLER = "com.miui.packageinstaller";
    private static final String SYSTEMUI = "com.android.systemui";
    private static final String HOME = "com.miui.home";

    @Test
    public void unresolvedInputRowsKeepAnExplanationEvenWhenDisabled() {
        String gboard = "pref_key_various_gboardpadding_port";
        String cursor = "pref_key_controls_nonavbar_fix_inputmethod";
        String sogou = "com.sohu.inputmethod.sogou";
        assertTrue(ScopeAudit.packagesFor(gboard, Map.of(), sogou).isEmpty());
        assertEquals(ScopeAudit.InputHint.GBOARD, ScopeAudit.inputHint(gboard, sogou));
        assertEquals(ScopeAudit.InputHint.GBOARD, ScopeAudit.inputHint("pref_key_various_gboardpadding_land", null));
        assertEquals(ScopeAudit.InputHint.SUPPORTED, ScopeAudit.inputHint(cursor, null));
        assertEquals(ScopeAudit.InputHint.SUPPORTED, ScopeAudit.inputHint(cursor, "unknown.ime"));
        assertEquals(ScopeAudit.InputHint.NONE, ScopeAudit.inputHint(cursor, sogou));
        assertEquals(ScopeAudit.InputHint.NONE, ScopeAudit.inputHint(gboard, "com.google.android.inputmethod.latin"));
        assertEquals(ScopeAudit.InputHint.NONE, ScopeAudit.inputHint("pref_key_unknown", null));
        assertEquals("目标：Gboard（待核对）；重启应用", ScopeHint.targetHint(Set.of(), null,
                "Gboard（待核对）", "目标：", "、", "；", "重启应用", "重启系统"));
        assertEquals("目标：系统界面、输入法（待核对）；重启应用", ScopeHint.targetHint(Set.of(SYSTEMUI),
                p -> "系统界面", "输入法（待核对）", "目标：", "、", "；", "重启应用", "重启系统"));
        assertEquals(Set.of(gboard), ScopeAudit.unresolved(Map.of(gboard, 12,
                "pref_key_various_gboardpadding_land", 0), sogou));
    }

    @Test
    public void staleAndRestart() {
        assertFalse(ScopeHint.accept(3, 2));
        assertEquals("UNKNOWN", ScopeHint.action(false, Set.of()));
        assertEquals("SYSTEM", ScopeHint.action(true, Set.of("system", "com.miui.home")));
        assertEquals("APP", ScopeHint.action(true, Set.of("com.miui.home")));
        assertEquals("NONE", ScopeHint.action(true, Set.of()));
    }

    @Test
    public void acceptsSameGenerationRefreshAndRejectsOlderSnapshots() {
        assertTrue(ScopeHint.accept(-1, 0));
        assertTrue(ScopeHint.accept(3, 3));
        assertTrue(ScopeHint.accept(3, 4));
        assertFalse(ScopeHint.accept(4, 3));
        assertFalse(ScopeHint.accept(0, -1));
    }

    @Test
    public void unknownIsNeverHealthyOrNone() {
        assertEquals("UNKNOWN", ScopeHint.action(false, null));
        assertEquals("UNKNOWN", ScopeHint.action(false, Set.of("system")));
        assertEquals("NONE", ScopeHint.action(true, null));
        assertEquals("SYSTEM", ScopeHint.action(true, Set.of("system")));
        assertEquals("APP", ScopeHint.action(true, Set.of(HOME, SYSTEMUI)));
    }

    @Test
    public void groupsMissingByPackageWithDistinctCountsAndStableOrder() {
        Map<String, Set<String>> missing = new LinkedHashMap<>();
        missing.put(SECURITY, new LinkedHashSet<>(Arrays.asList(
                "pref_key_various_appdetails",
                "pref_key_various_show_battery_temperature",
                "pref_key_various_disable_dock_suggest",
                "pref_key_various_hide_report_ondetails",
                "pref_key_various_appdetails")));
        missing.put(INSTALLER, Set.of("pref_key_various_installappinfo"));
        missing.put(HOME, Set.of());
        missing.put(null, Set.of("pref_key_ignored"));

        List<ScopeHint.PackageMissing> groups = ScopeHint.groupMissing(missing);
        assertEquals(2, groups.size());
        assertEquals(SECURITY, groups.get(0).packageName());
        assertEquals(4, groups.get(0).count());
        assertEquals(Set.of(
                "pref_key_various_appdetails",
                "pref_key_various_show_battery_temperature",
                "pref_key_various_disable_dock_suggest",
                "pref_key_various_hide_report_ondetails"), groups.get(0).keys());
        assertEquals(INSTALLER, groups.get(1).packageName());
        assertEquals(1, groups.get(1).count());
        assertThrows(UnsupportedOperationException.class,
                () -> groups.get(0).keys().add("pref_key_other"));
        assertTrue(ScopeHint.groupMissing(null).isEmpty());
        assertTrue(ScopeHint.groupMissing(Map.of()).isEmpty());
    }

    @Test
    public void groupsTheFiveSamplePreferencesIntoFourAndOne() {
        Map<String, Object> prefs = Map.of(
                "pref_key_various_appdetails", true,
                "pref_key_various_show_battery_temperature", true,
                "pref_key_various_disable_dock_suggest", true,
                "pref_key_various_hide_report_ondetails", true,
                "pref_key_various_installappinfo", true);
        Map<String, Set<String>> missing = ScopeAudit.check(prefs, Set.of(), null);
        List<ScopeHint.PackageMissing> groups = ScopeHint.groupMissing(missing);
        assertEquals(2, groups.size());
        assertEquals(SECURITY, groups.get(0).packageName());
        assertEquals(4, groups.get(0).count());
        assertEquals(INSTALLER, groups.get(1).packageName());
        assertEquals(1, groups.get(1).count());
    }

    @Test
    public void joinsDistinctLabelsAndTitles() {
        assertEquals("桌面、系统界面", ScopeHint.joinDistinct(
                Arrays.asList("桌面", null, "系统界面", "", "桌面"), "、"));
        assertEquals("", ScopeHint.joinDistinct(null, "、"));
        assertEquals("", ScopeHint.joinDistinct(List.of(), "、"));
    }

    @Test
    public void appendHintKeepsDynamicSummary() {
        assertEquals("5\n所需作用域：系统界面；重新启动目标应用",
                ScopeHint.appendHint("5", "所需作用域：系统界面；重新启动目标应用"));
        assertEquals("所需作用域：桌面；重新启动目标应用",
                ScopeHint.appendHint(null, "所需作用域：桌面；重新启动目标应用"));
        assertEquals("所需作用域：桌面；重新启动目标应用",
                ScopeHint.appendHint("", "所需作用域：桌面；重新启动目标应用"));
        assertEquals("只有摘要", ScopeHint.appendHint("只有摘要", ""));
        assertEquals("", ScopeHint.appendHint(null, null));
    }

    @Test
    public void targetHintListsAllTargetsAndRestartAction() {
        Function<String, String> labels = pkg -> switch (pkg) {
            case "system" -> "系统框架";
            case SYSTEMUI -> "系统界面";
            case HOME -> "桌面";
            default -> pkg;
        };
        LinkedHashSet<String> systemAndApp = new LinkedHashSet<>(List.of("system", HOME));
        assertEquals("所需作用域：系统框架、桌面；需重启系统",
                ScopeHint.targetHint(systemAndApp, labels,
                        "所需作用域：", "、", "；", "重新启动目标应用", "需重启系统"));

        LinkedHashSet<String> apps = new LinkedHashSet<>(List.of(SYSTEMUI, HOME));
        assertEquals("所需作用域：系统界面、桌面；重新启动目标应用",
                ScopeHint.targetHint(apps, labels,
                        "所需作用域：", "、", "；", "重新启动目标应用", "需重启系统"));

        assertEquals("", ScopeHint.targetHint(Set.of(), labels,
                "所需作用域：", "、", "；", "重新启动目标应用", "需重启系统"));
        assertEquals("", ScopeHint.targetHint(null, labels,
                "所需作用域：", "、", "；", "重新启动目标应用", "需重启系统"));
    }

    @Test
    public void scopeStateCarriesEffectivePreferencesImeAndUnresolvedWithSnapshot() {
        Map<String, Object> stored = new LinkedHashMap<>();
        stored.put("pref_key_miuizer_settingsiconpos", "2");
        stored.put("pref_key_various_gboardpadding_port", 12);
        Map<String, Object> defaultEffective = ScopeAudit.effectivePreferences(stored);
        assertFalse(defaultEffective.containsKey("pref_key_various_gboardpadding_port"));
        assertTrue(ScopeAudit.unresolved(defaultEffective, null).isEmpty());

        stored.put(FeatureCatalog.SHOW_UNVERIFIED_KEY, true);
        Map<String, Object> effective = ScopeAudit.effectivePreferences(stored);
        String ime = null;
        Set<String> unresolved = ScopeAudit.unresolved(effective, ime);
        ScopeAudit.Snapshot snapshot = new ScopeAudit.Snapshot(4, true,
                Map.of("com.android.settings", Set.of("pref_key_miuizer_settingsiconpos")));

        PreferenceSync.ScopeState state = new PreferenceSync.ScopeState(snapshot, effective, ime, unresolved);
        assertEquals(snapshot, state.snapshot());
        assertTrue(state.known());
        assertEquals(snapshot.missing(), state.missing());
        assertEquals(effective, state.effectivePreferences());
        assertEquals("2", state.effectivePreferences().get("pref_key_miuizer_settingsiconpos"));
        assertEquals(null, state.ime());
        assertEquals(Set.of("pref_key_various_gboardpadding_port"), state.unresolved());
        assertThrows(UnsupportedOperationException.class,
                () -> state.effectivePreferences().put("pref_key_other", true));
        assertThrows(UnsupportedOperationException.class,
                () -> state.unresolved().add("pref_key_other"));

        PreferenceSync.ScopeState unknown = new PreferenceSync.ScopeState(
                ScopeAudit.Snapshot.unknown(5), effective, "com.sohu.inputmethod.sogou", Set.of());
        assertFalse(unknown.known());
        assertTrue(unknown.missing().isEmpty());
        assertEquals("com.sohu.inputmethod.sogou", unknown.ime());
    }

    @Test
    public void targetHintFallsBackToPackageNameForUnlabelledApps() {
        Function<String, String> labels = pkg -> "com.example.player".equals(pkg) ? null : pkg;
        LinkedHashSet<String> packages = new LinkedHashSet<>(List.of("com.example.player"));
        assertEquals("所需作用域：com.example.player；重新启动目标应用",
                ScopeHint.targetHint(packages, labels,
                        "所需作用域：", "、", "；", "重新启动目标应用", "需重启系统"));
    }
}
