package name.monwf.customiuizer.utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Read-only model of which LSPosed scopes the currently enabled preferences require.
 *
 * <p>The registry mirrors the hook gates in {@code MainModule} and in helpers that MainModule
 * installs unconditionally (the notification compatibility layer, the MIUI Control Center plugin
 * hooks and the SystemUI resource forks). Dynamic targets are limited to packages that can be
 * resolved from the selected app list, the current input method, or the foreground tracker.
 * Keys that are not registered here are deliberately not reported as satisfied.</p>
 */
public final class ScopeAudit {
    public static final String SYSTEM = "system";
    public static final String SYSTEMUI = "com.android.systemui";
    public static final String SECURITY_CENTER = "com.miui.securitycenter";
    public static final String PACKAGE_INSTALLER = "com.miui.packageinstaller";
    public static final String HOME = "com.miui.home";
    public static final String MI_WALLPAPER = "com.miui.miwallpaper";
    public static final String SCREENSHOT = "com.miui.screenshot";
    public static final String SETTINGS = "com.android.settings";
    public static final String IN_CALL_UI = "com.android.incallui";
    public static final String POWER_KEEPER = "com.miui.powerkeeper";

    private static final String PREFIX = "pref_key_";
    private static final String MEDIA_PLAYERS = "pref_key_controls_mediaplayer_apps";
    private static final String SETTINGS_ICON_POSITION = "pref_key_miuizer_settingsiconpos";

    private static final Set<String> SUPPORTED_IME_PACKAGES = Set.of(
            "com.baidu.input",
            "com.baidu.input_mi",
            "com.iflytek.inputmethod",
            "com.iflytek.inputmethod.miui",
            "com.sohu.inputmethod.sogou",
            "com.sohu.inputmethod.sogou.xiaomi");
    private static final List<String> SUPPORTED_IME_PREFIXES = List.of(
            "com.google.android.inputmethod",
            "com.touchtype.swiftkey",
            "com.tencent.wetype");
    private static final String GBOARD_PREFIX = "com.google.android.inputmethod";

    private static final List<Rule> RULES;
    private static final Map<String, List<Rule>> PRIMARY_RULES;
    private static final Map<String, List<Rule>> DEPENDENT_RULES;
    private static final Map<String, String> CHILD_PARENTS = childParents();

    private ScopeAudit() {}

    /**
     * Immutable result of one scope read. {@code known == false} means the service did not
     * provide a usable answer and therefore {@code missing} is intentionally empty.
     */
    public record Snapshot(long generation, boolean known, Map<String, Set<String>> missing) {
        public Snapshot {
            if (generation < 0) throw new IllegalArgumentException("generation < 0");
            missing = known ? freeze(missing) : Map.of();
        }

        public static Snapshot unknown(long generation) {
            return new Snapshot(generation, false, Map.of());
        }
    }

    /**
     * Binding callbacks invalidate reads immediately, even while the worker waits on Binder.
     * Compare the actual service objects by identity, never by package or equality.
     */
    public static final class Tracker {
        private long generation;
        private Object service;
        private Snapshot current = Snapshot.unknown(0);

        public synchronized long bind() {
            return bind(null);
        }

        public synchronized long bind(Object bound) {
            service = bound;
            generation++;
            current = Snapshot.unknown(generation);
            return generation;
        }

        public synchronized void disconnect() {
            service = null;
            generation++;
            current = Snapshot.unknown(generation);
        }

        public synchronized boolean disconnect(Object dead) {
            if (dead == null || dead != service) return false;
            disconnect();
            return true;
        }

        public synchronized long generation() {
            return generation;
        }

        public synchronized Snapshot snapshot() {
            return current;
        }

        public synchronized Snapshot publish(long expectedGeneration, Set<String> granted,
                                             Map<String, ?> prefs, String ime) {
            if (expectedGeneration != generation) return current;
            current = granted == null
                    ? Snapshot.unknown(generation)
                    : new Snapshot(generation, true, check(prefs, granted, ime));
            return current;
        }

        public synchronized Snapshot unknown(long expectedGeneration) {
            if (expectedGeneration == generation) current = Snapshot.unknown(generation);
            return current;
        }
    }

    /**
     * Returns immutable {@code package -> full preference keys} for the enabled features.
     */
    public static Map<String, Set<String>> targets(Map<String, ?> prefs, String ime) {
        Map<String, ?> values = prefs == null ? Map.of() : prefs;
        String normalizedIme = normalizeIme(ime);
        Map<String, Set<String>> required = new LinkedHashMap<>();
        for (Rule rule : RULES) {
            if (!rule.active.test(values)) continue;
            for (String pkg : rule.resolvedPackages(values, normalizedIme)) {
                required.computeIfAbsent(pkg, ignored -> new LinkedHashSet<>()).add(rule.key);
            }
        }
        return freeze(required);
    }

    /**
     * Returns immutable {@code missing package -> full preference keys}, or {@code null} when the
     * service scope is unavailable. An empty granted set is a known empty scope, not unknown.
     */
    public static Map<String, Set<String>> check(Map<String, ?> prefs, Set<String> granted, String ime) {
        if (granted == null) return null;
        Map<String, Set<String>> required = targets(prefs, ime);
        Map<String, Set<String>> missing = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> entry : required.entrySet()) {
            if (!granted.contains(entry.getKey())) missing.put(entry.getKey(), entry.getValue());
        }
        return freeze(missing);
    }

    /**
     * Enabled keys whose dynamic target cannot be determined from the supplied input method
     * (unknown IME for cursor hooks, or anything other than Gboard for Gboard padding).
     * Known fixed targets of those keys are still present in {@link #targets}.
     */
    public static Set<String> unresolved(Map<String, ?> prefs, String ime) {
        Map<String, ?> values = prefs == null ? Map.of() : prefs;
        String normalizedIme = normalizeIme(ime);
        Set<String> keys = new LinkedHashSet<>();
        for (Rule rule : RULES) {
            if (rule.unresolved(normalizedIme) && rule.active.test(values)) {
                keys.add(rule.key);
            }
        }
        return freezeSet(keys);
    }

    /**
     * Expands a complete stored preference snapshot with the MainModule code default that can
     * enable a hook without a stored entry ({@code miuizer_settingsiconpos} defaults to "1").
     * Sparse diagnostic maps passed directly to {@link #targets} and {@link #check} intentionally
     * keep absent keys inactive, so only callers reading the real preference store use this.
     */
    public static Map<String, Object> effectivePreferences(Map<String, ?> stored) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (stored != null) {
            for (Map.Entry<String, ?> entry : stored.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    values.put(entry.getKey(), entry.getValue());
                }
            }
        }
        values.putIfAbsent(SETTINGS_ICON_POSITION, "1");
        return Collections.unmodifiableMap(values);
    }

    /**
     * Read-only, full-key lookup for disabled rows. Returns the fixed packages known without
     * evaluating preference values. Short keys and unknown keys return an empty set.
     */
    public static Set<String> packagesFor(String fullKey) {
        return packages(fullKey, Map.of(), null, false);
    }

    /**
     * Read-only, full-key lookup including targets that depend on the current input method or on
     * a selected-app set. Does not add the key itself to the returned set.
     */
    public static Set<String> packagesFor(String fullKey, Map<String, ?> prefs, String ime) {
        return packages(fullKey, prefs == null ? Map.of() : prefs, normalizeIme(ime), true);
    }

    public enum InputHint { NONE, GBOARD, SUPPORTED }

    /** Explain an unresolved row without treating a placeholder as a granted or missing package. */
    public static InputHint inputHint(String fullKey, String ime) {
        if (fullKey == null || !fullKey.startsWith(PREFIX)) return InputHint.NONE;
        String current = normalizeIme(ime);
        for (Rule rule : lookupRules(fullKey)) {
            if (rule.dynamic == Dynamic.GBOARD_IME && !isGboard(current)) return InputHint.GBOARD;
            if (rule.dynamic == Dynamic.SUPPORTED_IME && !isSupportedIme(current)) return InputHint.SUPPORTED;
        }
        return InputHint.NONE;
    }

    private static Set<String> packages(String fullKey, Map<String, ?> prefs, String ime,
                                        boolean resolveDynamic) {
        if (fullKey == null || !fullKey.startsWith(PREFIX)) return Set.of();
        List<Rule> lookup = lookupRules(fullKey);
        Set<String> out = new LinkedHashSet<>();
        for (Rule rule : lookup) {
            out.addAll(rule.packages);
            if (resolveDynamic) out.addAll(rule.dynamicPackages(prefs, ime));
        }
        return freezeSet(out);
    }

    private static List<Rule> lookupRules(String fullKey) {
        List<Rule> primary = PRIMARY_RULES.get(fullKey);
        if (primary != null) return primary;
        List<Rule> dependent = DEPENDENT_RULES.get(fullKey);
        if (dependent != null) return dependent;
        String parent = CHILD_PARENTS.get(fullKey);
        if (parent == null) {
            parent = longestRegisteredPrefix(fullKey);
        }
        if (parent != null && !parent.equals(fullKey)) return lookupRules(parent);
        return List.of();
    }

    private static String longestRegisteredPrefix(String fullKey) {
        String best = null;
        for (String registered : PRIMARY_RULES.keySet()) {
            if (fullKey.startsWith(registered + "_")
                    && (best == null || registered.length() > best.length())) {
                best = registered;
            }
        }
        return best;
    }

    private static String k(String shortName) {
        return shortName.startsWith(PREFIX) ? shortName : PREFIX + shortName;
    }

    private static Rule rule(String shortName, Predicate<Map<String, ?>> active, String... packages) {
        return new Rule(k(shortName), active, Dynamic.NONE, null, List.of(packages), List.of());
    }

    private static Rule rule(String shortName, Predicate<Map<String, ?>> active, Dynamic dynamic,
                             String dynamicKey, List<String> dependencies, String... packages) {
        return new Rule(k(shortName), active, dynamic, dynamicKey, List.of(packages), dependencies);
    }

    private static Rule flag(String shortName, String... packages) {
        String key = k(shortName);
        return new Rule(key, p -> bool(p, key), Dynamic.NONE, null, List.of(packages), List.of());
    }

    private static Rule intGreater(String shortName, int defaultValue, int threshold,
                                   String... packages) {
        String key = k(shortName);
        return new Rule(key, p -> integer(p, key, defaultValue) > threshold,
                Dynamic.NONE, null, List.of(packages), List.of());
    }

    private static Rule intNotEqual(String shortName, int defaultValue, String... packages) {
        String key = k(shortName);
        return new Rule(key, p -> integer(p, key, defaultValue) != defaultValue,
                Dynamic.NONE, null, List.of(packages), List.of());
    }

    private static Rule intLess(String shortName, int defaultValue, String... packages) {
        String key = k(shortName);
        return new Rule(key, p -> integer(p, key, defaultValue) < defaultValue,
                Dynamic.NONE, null, List.of(packages), List.of());
    }

    private static Rule choiceGreater(String shortName, int defaultValue, int threshold,
                                      String... packages) {
        String key = k(shortName);
        return new Rule(key, p -> choice(p, key, defaultValue) > threshold,
                Dynamic.NONE, null, List.of(packages), List.of());
    }

    private static Rule choiceNotEqual(String shortName, int defaultValue, String... packages) {
        String key = k(shortName);
        return new Rule(key, p -> choice(p, key, defaultValue) != defaultValue,
                Dynamic.NONE, null, List.of(packages), List.of());
    }

    private static Rule choiceEquals(String shortName, int defaultValue, int expected,
                                     String... packages) {
        String key = k(shortName);
        return new Rule(key, p -> choice(p, key, defaultValue) == expected,
                Dynamic.NONE, null, List.of(packages), List.of());
    }

    private static Rule nonEmptyString(String shortName, String... packages) {
        String key = k(shortName);
        return new Rule(key, p -> !string(p, key, "").isEmpty(),
                Dynamic.NONE, null, List.of(packages), List.of());
    }

    private static boolean bool(Map<String, ?> prefs, String fullKey) {
        Object value = prefs.get(fullKey);
        if (value instanceof Boolean b) return b;
        return value instanceof String s && Boolean.parseBoolean(s);
    }

    private static int integer(Map<String, ?> prefs, String fullKey, int defaultValue) {
        Object value = prefs.get(fullKey);
        if (value instanceof Number n) return n.intValue();
        if (value instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static int choice(Map<String, ?> prefs, String fullKey, int defaultValue) {
        return integer(prefs, fullKey, defaultValue);
    }

    private static String string(Map<String, ?> prefs, String fullKey, String defaultValue) {
        Object value = prefs.get(fullKey);
        return value instanceof String s ? s : defaultValue;
    }

    private static Set<String> stringSet(Map<String, ?> prefs, String fullKey) {
        Object value = prefs.get(fullKey);
        if (!(value instanceof Set<?> raw)) return Set.of();
        Set<String> result = new LinkedHashSet<>();
        for (Object item : raw) {
            if (item instanceof String s && !s.isEmpty()) result.add(s);
        }
        return result;
    }

    private static String normalizeIme(String ime) {
        if (ime == null) return null;
        String value = ime.trim();
        int slash = value.indexOf('/');
        if (slash >= 0) value = value.substring(0, slash);
        return value.isEmpty() ? null : value;
    }

    private static boolean isSupportedIme(String ime) {
        if (ime == null) return false;
        if (SUPPORTED_IME_PACKAGES.contains(ime)) return true;
        for (String prefix : SUPPORTED_IME_PREFIXES) {
            if (ime.startsWith(prefix)) return true;
        }
        return false;
    }

    private static boolean isGboard(String ime) {
        return ime != null && ime.startsWith(GBOARD_PREFIX);
    }

    private static Map<String, Set<String>> freeze(Map<String, Set<String>> source) {
        if (source == null || source.isEmpty()) return Map.of();
        Map<String, Set<String>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> entry : source.entrySet()) {
            copy.put(entry.getKey(), freezeSet(entry.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    private static Set<String> freezeSet(Set<String> source) {
        if (source == null || source.isEmpty()) return Set.of();
        return Collections.unmodifiableSet(new LinkedHashSet<>(source));
    }

    private enum Dynamic { NONE, SUPPORTED_IME, GBOARD_IME, PACKAGE_SET }

    private static final class Rule {
        final String key;
        final Predicate<Map<String, ?>> active;
        final Dynamic dynamic;
        final String dynamicKey;
        final Set<String> packages;
        final Set<String> dependencies;

        Rule(String key, Predicate<Map<String, ?>> active, Dynamic dynamic, String dynamicKey,
             Collection<String> packages, Collection<String> dependencies) {
            this.key = key;
            this.active = active;
            this.dynamic = dynamic;
            this.dynamicKey = dynamicKey;
            this.packages = freezeSet(new LinkedHashSet<>(packages));
            this.dependencies = freezeSet(new LinkedHashSet<>(dependencies));
        }

        boolean unresolved(String ime) {
            return switch (dynamic) {
                case SUPPORTED_IME -> ime == null;
                case GBOARD_IME -> !isGboard(ime);
                default -> false;
            };
        }

        Set<String> resolvedPackages(Map<String, ?> prefs, String ime) {
            Set<String> result = new LinkedHashSet<>(packages);
            result.addAll(dynamicPackages(prefs, ime));
            return result;
        }

        Set<String> dynamicPackages(Map<String, ?> prefs, String ime) {
            Set<String> result = new LinkedHashSet<>();
            switch (dynamic) {
                case SUPPORTED_IME -> {
                    if (isSupportedIme(ime)) result.add(ime);
                }
                case GBOARD_IME -> {
                    if (isGboard(ime)) result.add(ime);
                }
                case PACKAGE_SET -> result.addAll(stringSet(prefs, dynamicKey));
                default -> {}
            }
            return result;
        }
    }

    private static Map<String, List<Rule>> freezeIndex(Map<String, List<Rule>> source) {
        Map<String, List<Rule>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<Rule>> entry : source.entrySet()) {
            copy.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    private static Map<String, String> childParents() {
        Map<String, String> parents = new LinkedHashMap<>();
        // Preference rows that edit an action stored under a *_action key.
        String[] controlsRows = {
                "controls_backlong", "controls_homelong", "controls_menulong", "controls_powerdt",
                "controls_fsg_assist_left", "controls_fsg_assist_right",
                "controls_fsg_swipeandstop",
                "controls_gesture_double_backtap", "controls_gesture_triple_backtap"
        };
        for (String row : controlsRows) parents.put(k(row), k(row + "_action"));
        String[] launcherRows = {
                "launcher_swipedown", "launcher_swipeup", "launcher_swipedown2", "launcher_swipeup2",
                "launcher_swipeleft", "launcher_swiperight", "launcher_shake", "launcher_doubletap",
                "launcher_pinch", "launcher_spread"
        };
        for (String row : launcherRows) parents.put(k(row), k(row + "_action"));
        // Control Center colour children do not share their parent's exact key prefix.
        parents.put(k("system_cc_card_enabled_color_custom"), k("system_cc_card_enabled_color"));
        parents.put(k("system_cc_card_enabled_iconcolor_custom"), k("system_cc_card_enabled_color"));
        parents.put(k("system_cc_card_enabled_primary_textcolor"), k("system_cc_card_enabled_color"));
        parents.put(k("system_cc_card_enabled_secondary_textcolor"), k("system_cc_card_enabled_color"));
        parents.put(k("system_cc_slider_icon_color"), k("system_cc_slider_color_enable"));
        parents.put(k("system_cc_slider_progress_color"), k("system_cc_slider_color_enable"));
        parents.put(k("system_cc_tile_enabled_color_custom"), k("system_cc_tile_enabled_color"));
        parents.put(k("system_cc_tile_enabled_color_usemonet"), k("system_cc_tile_enabled_color"));
        parents.put(k("system_cc_tile_enabled_iconcolor_custom"), k("system_cc_tile_enabled_color"));
        parents.put(k("controls_volumemedia_vibrate"), k("controls_volumemedia_up"));
        parents.put(k("controls_volumemedia_vibrate_ignore"), k("controls_volumemedia_up"));
        return Collections.unmodifiableMap(parents);
    }

    static {
        List<Rule> rules = new ArrayList<>();

        // MainModule.onSystemServerStarting: framework hooks.
        rules.add(intGreater("controls_gesture_double_backtap_action", 1, 1, SYSTEM));
        rules.add(intGreater("controls_gesture_triple_backtap_action", 1, 1, SYSTEM));
        rules.add(rule("system_screenshot_overlay",
                p -> bool(p, k("system_screenshot_overlay")), SYSTEM, SYSTEMUI));
        rules.add(flag("system_fw_forcein_actionsend", SYSTEM));
        rules.add(flag("system_fw_remember_global_window", SYSTEM));
        rules.add(intGreater("controls_backlong_action", 1, 1, SYSTEM));
        rules.add(intGreater("controls_homelong_action", 1, 1, SYSTEM));
        rules.add(intGreater("controls_menulong_action", 1, 1, SYSTEM));
        rules.add(intGreater("controls_powerdt_action", 1, 1, SYSTEM));
        rules.add(flag("controls_volumedowndt_torch", SYSTEM));
        rules.add(intGreater("system_screenanim_duration", 0, 0, SYSTEM));
        rules.add(intGreater("system_applock_timeout", 1, 1, SYSTEM));
        rules.add(intGreater("system_dimtime", 0, 0, SYSTEM));
        rules.add(intGreater("system_toasttime", 0, 0, SYSTEM));
        rules.add(flag("system_removesecure", SYSTEM));
        rules.add(flag("system_remove_startactconfirm", SYSTEM));
        rules.add(flag("system_securelock", SYSTEM));
        rules.add(flag("system_downgrade", SYSTEM));
        rules.add(flag("system_orientationlock", SYSTEM));
        rules.add(flag("system_noducking", SYSTEM));
        rules.add(flag("system_cleanshare", SYSTEM));
        rules.add(flag("system_cleanopenwith", SYSTEM));
        rules.add(flag("system_autobrightness", SYSTEM));
        rules.add(flag("system_autobrightness_reset_when_screenoff", SYSTEM));
        rules.add(flag("system_lockscreen_disable_strongauth_72h", SYSTEM));
        rules.add(flag("system_applock", SYSTEM));
        rules.add(flag("system_applock_skip", SYSTEM));
        rules.add(flag("system_ignorecalls", SYSTEM));
        rules.add(flag("system_forceclose", SYSTEM));
        rules.add(flag("system_hideproxywarn", SYSTEM));
        rules.add(flag("system_firstpress", SYSTEM));
        rules.add(flag("system_apksign", SYSTEM));
        rules.add(flag("system_disableintegrity", SYSTEM));
        rules.add(flag("system_clearalltasks", SYSTEM));
        rules.add(flag("system_force_darken_allapps", SYSTEM));
        rules.add(flag("controls_powerflash", SYSTEM));
        rules.add(flag("controls_fingerprintfailure", SYSTEM));
        rules.add(flag("controls_fingerprintscreen", SYSTEM));
        rules.add(rule("various_disableapp", p -> bool(p, k("various_disableapp")),
                SYSTEM, SECURITY_CENTER));
        rules.add(rule("system_disableanynotif", p -> bool(p, k("system_disableanynotif")),
                SYSTEMUI, SYSTEM, SETTINGS));
        rules.add(choiceGreater("system_vibration", 1, 1, SYSTEM));
        rules.add(choiceGreater("system_blocktoasts", 1, 1, SYSTEM));
        rules.add(choiceGreater("controls_fingerprintsuccess", 1, 1, SYSTEM));
        rules.add(rule("controls_volumemedia_up",
                p -> choice(p, k("controls_volumemedia_up"), 0) > 0, Dynamic.PACKAGE_SET,
                MEDIA_PLAYERS, List.of(MEDIA_PLAYERS), SYSTEM));
        rules.add(rule("controls_volumemedia_down",
                p -> choice(p, k("controls_volumemedia_down"), 0) > 0, Dynamic.PACKAGE_SET,
                MEDIA_PLAYERS, List.of(MEDIA_PLAYERS), SYSTEM));
        rules.add(rule("system_fw_splitscreen", p -> bool(p, k("system_fw_splitscreen")),
                SYSTEM, HOME));
        rules.add(rule("system_fw_noblacklist", p -> bool(p, k("system_fw_noblacklist")),
                SYSTEM, SYSTEMUI));
        rules.add(flag("various_disable_access_devicelogs", SYSTEM));
        rules.add(intGreater("system_other_wallpaper_scale", 6, 6, SYSTEM));
        rules.add(flag("various_allow_untrusted_touch", SYSTEM));
        rules.add(choiceEquals("system_nolightuponcharges", 1, 2, SYSTEM, SYSTEMUI));
        rules.add(choiceEquals("system_nolightuponcharges", 1, 3, SYSTEMUI));

        // Existing input-method branch and foreground tracking.
        rules.add(rule("controls_volumecursor", p -> bool(p, k("controls_volumecursor")),
                Dynamic.SUPPORTED_IME, null, List.of(), SYSTEMUI));
        rules.add(rule("controls_nonavbar_fix_inputmethod",
                p -> bool(p, k("controls_nonavbar_fix_inputmethod"))
                        && bool(p, k("controls_nonavbar")),
                Dynamic.SUPPORTED_IME, null, List.of()));
        rules.add(rule("various_gboardpadding_port",
                p -> integer(p, k("various_gboardpadding_port"), 0) > 0,
                Dynamic.GBOARD_IME, null, List.of()));
        rules.add(rule("various_gboardpadding_land",
                p -> integer(p, k("various_gboardpadding_land"), 0) > 0,
                Dynamic.GBOARD_IME, null, List.of()));

        // MainModule SystemUI branch: notifications, panels, clock, battery and visualizer.
        rules.add(flag("system_qs_hideoperator", SYSTEMUI));
        rules.add(flag("system_cc_hideoperator_delimiter", SYSTEMUI));
        rules.add(flag("system_cc_show_stepcount", SYSTEMUI));
        rules.add(rule("various_showcallui", p -> choice(p, k("various_showcallui"), 0) > 0,
                SYSTEMUI, IN_CALL_UI));
        rules.add(flag("various_calluibright", IN_CALL_UI));
        rules.add(flag("various_answerinheadup", IN_CALL_UI));
        rules.add(flag("system_fivegtile", SYSTEMUI));
        rules.add(flag("system_cc_fpstile", SYSTEMUI));
        rules.add(flag("system_cc_floatingtimetile", SYSTEMUI));
        rules.add(rule("system_hidestatusbar_whenscreenshot",
                p -> bool(p, k("system_hidestatusbar_whenscreenshot")), SYSTEMUI, SCREENSHOT));
        rules.add(flag("system_screenshot", SCREENSHOT));
        rules.add(intLess("system_drawer_blur", 100, SYSTEMUI));
        rules.add(intLess("system_chargeanimtime", 20, SYSTEMUI));
        rules.add(intGreater("controls_fsg_assist_left_action", 1, 1, SYSTEMUI, HOME));
        rules.add(intGreater("controls_fsg_assist_right_action", 1, 1, SYSTEMUI, HOME));
        rules.add(intGreater("controls_navbarleft_action", 1, 1, SYSTEMUI));
        rules.add(intGreater("controls_navbarleftlong_action", 1, 1, SYSTEMUI));
        rules.add(intGreater("controls_navbarright_action", 1, 1, SYSTEMUI));
        rules.add(intGreater("controls_navbarrightlong_action", 1, 1, SYSTEMUI));
        rules.add(flag("system_scramblepin", SYSTEMUI));
        rules.add(flag("system_dttosleep", SYSTEMUI));
        rules.add(flag("system_statusbar_clocktweak", SYSTEMUI));
        rules.add(flag("system_cc_clocktweak", SYSTEMUI));
        rules.add(flag("system_cc_hidedate", SYSTEMUI));
        rules.add(flag("system_drawer_hidedate", SYSTEMUI));
        rules.add(flag("system_statusbaricons_clock", SYSTEMUI));
        rules.add(nonEmptyString("system_cc_dateformat", SYSTEMUI));
        rules.add(nonEmptyString("system_drawer_dateformat", SYSTEMUI));
        rules.add(flag("system_qs_force_systemfonts", SYSTEMUI));
        rules.add(flag("system_qs_disable_fakeclock_anim", SYSTEMUI));
        rules.add(flag("system_cc_clock_centeralign", SYSTEMUI));
        rules.add(rule("system_drawer_date_centeralign",
                p -> bool(p, k("system_drawer_date_centeralign"))
                        && !bool(p, k("system_drawer_hidedate")), SYSTEMUI));
        rules.add(flag("system_noscreenlock_act", SYSTEMUI));
        rules.add(flag("system_albumartonlock", SYSTEMUI));

        // NotificationCompatibility.install(...), called for every SystemUI process.
        rules.add(choiceGreater("system_expandnotifs", 1, 1, SYSTEMUI));
        rules.add(choiceGreater("system_expandheadups", 1, 1, SYSTEMUI));
        rules.add(flag("system_fw_remember_notification_window", SYSTEMUI));
        rules.add(flag("system_notify_openinfw", SYSTEMUI));
        rules.add(flag("system_betterpopups_allowfloat", SYSTEMUI));
        rules.add(flag("system_betterpopups_center", SYSTEMUI));
        rules.add(flag("system_betterpopups_top", SYSTEMUI));
        rules.add(flag("system_notifafterunlock", SYSTEMUI));
        rules.add(flag("system_notifrowmenu", SYSTEMUI));
        rules.add(flag("system_removedismiss", SYSTEMUI));
        rules.add(flag("system_drawer_removeshortcut", SYSTEMUI));
        rules.add(flag("system_drawer_remove_emptynotify", SYSTEMUI));
        rules.add(flag("system_allownotifonkeyguard", SYSTEMUI));
        rules.add(flag("system_allownotiffloat", SYSTEMUI));
        rules.add(flag("system_morenotif", SYSTEMUI));
        rules.add(flag("system_notif_disable_fold", SYSTEMUI));
        rules.add(flag("system_notif_disable_strong_toast", SYSTEMUI));
        rules.add(flag("system_mutevisiblenotif", SYSTEMUI));
        rules.add(flag("system_betterpopups_autoclose_expanded", SYSTEMUI));
        rules.add(flag("system_betterpopups_disablewhenmute", SYSTEMUI));
        rules.add(flag("system_minimalnotifview", SYSTEMUI));
        rules.add(flag("system_notifchannelsettings", SYSTEMUI));
        rules.add(choiceNotEqual("system_maxsbicons", 0, SYSTEMUI));
        rules.add(choiceGreater("system_colorizenotifs", 1, 1, SYSTEMUI));
        rules.add(rule("system_notifimportance", p -> bool(p, k("system_notifimportance")),
                SYSTEMUI, SETTINGS));

        // MainModule calls ControlCenterPluginHook unconditionally; initControlCenter gates hooks.
        rules.add(flag("system_nosilentvibrate", SYSTEMUI));
        rules.add(intGreater("system_volumeblur_collapsed", 0, 0, SYSTEMUI));
        rules.add(intGreater("system_volumeblur_expanded", 0, 0, SYSTEMUI));
        rules.add(flag("system_volumetimer", SYSTEMUI));
        rules.add(flag("system_volume_hide_ringermode", SYSTEMUI));
        rules.add(flag("system_cc_tile_roundedrect", SYSTEMUI));
        rules.add(flag("system_cc_volume_showpct", SYSTEMUI));
        rules.add(flag("system_showpct", SYSTEMUI));
        rules.add(intGreater("system_ccgridcolumns", 4, 4, SYSTEMUI));
        rules.add(flag("system_cc_hide_edit", SYSTEMUI));
        rules.add(flag("system_cc_hide_profile_monitoring", SYSTEMUI));
        rules.add(flag("system_cc_btandtorch_ascard", SYSTEMUI));
        rules.add(flag("system_cc_tile_enabled_color", SYSTEMUI));
        rules.add(flag("system_cc_card_enabled_color", SYSTEMUI));
        rules.add(flag("system_cc_slider_color_enable", SYSTEMUI));
        rules.add(flag("system_cc_collapse_after_clicked", SYSTEMUI));

        // SystemUI.setupStatusBar(...) resource replacements.
        rules.add(flag("system_statusbar_topmargin", SYSTEMUI));
        rules.add(flag("system_statusbar_horizmargin", SYSTEMUI));
        rules.add(flag("system_cc_enable_style_switch", SYSTEMUI));
        rules.add(intGreater("system_statusbar_iconsize", 6, 6, SYSTEMUI));
        rules.add(rule("system_drawer_date_fontsize",
                p -> !bool(p, k("system_drawer_hidedate"))
                        && integer(p, k("system_drawer_date_fontsize"), 12) > 12, SYSTEMUI));
        rules.add(flag("system_taptounlock", SYSTEMUI));
        rules.add(flag("system_statusbar_stock_icons", SYSTEMUI));
        rules.add(intGreater("system_lstimeout", 3, 3, SYSTEMUI));

        // Battery, power menu and remaining SystemUI preferences in the same dispatch block.
        rules.add(flag("system_batteryindicator", SYSTEMUI));
        // The parent installs the single hook. A saved animation preference is only a row hint.
        rules.add(rule("system_batteryindicator_charging_animation", p -> false, SYSTEMUI));
        rules.add(flag("system_visualizer", SYSTEMUI));
        rules.add(flag("system_charginginfo", SYSTEMUI));
        rules.add(flag("system_epm", SYSTEMUI));
        rules.add(flag("system_secureqs", SYSTEMUI));
        rules.add(flag("system_lsalarm", SYSTEMUI));
        rules.add(flag("system_statusbarcontrols", SYSTEMUI));
        rules.add(flag("system_statusbar_disable_taptotop", SYSTEMUI));
        rules.add(flag("system_nosos", SYSTEMUI));
        rules.add(flag("system_hidelsstatusbar", SYSTEMUI));
        rules.add(flag("system_hidelsclock", SYSTEMUI));
        rules.add(flag("system_ls_force_systemfonts", SYSTEMUI));
        rules.add(flag("system_statusbar_batterystyle", SYSTEMUI));
        rules.add(flag("system_statusbaricons_battery1", SYSTEMUI));
        rules.add(flag("system_statusbaricons_battery2", SYSTEMUI));
        rules.add(flag("system_statusbaricons_battery3", SYSTEMUI));
        rules.add(flag("system_statusbaricons_battery4", SYSTEMUI));
        rules.add(flag("system_nosafevolume", SYSTEMUI));
        rules.add(flag("system_lockscreen_hidezenmode", SYSTEMUI));
        rules.add(flag("system_nopassword", SYSTEMUI));
        rules.add(choiceGreater("system_qshaptics", 1, 1, SYSTEMUI));
        rules.add(rule("system_cc_freeform_when_longclick",
                p -> bool(p, k("system_cc_freeform_when_longclick")), SYSTEM, SYSTEMUI));
        rules.add(rule("controls_nonavbar", p -> bool(p, k("controls_nonavbar")),
                SYSTEMUI, HOME));
        rules.add(rule("controls_hidenavbar_whenscreenshot",
                p -> !bool(p, k("controls_nonavbar"))
                        && bool(p, k("controls_hidenavbar_whenscreenshot")), SYSTEMUI));

        // Settings, security center, power keeper and installer.
        rules.add(rule("miuizer_settingsiconpos",
                p -> p.get(k("miuizer_settingsiconpos")) != null
                        && choice(p, k("miuizer_settingsiconpos"), 0) > 0, SETTINGS));
        rules.add(flag("system_wifipassword", SETTINGS));
        rules.add(flag("various_appdetails", SECURITY_CENTER));
        rules.add(flag("various_hide_report_ondetails", SECURITY_CENTER));
        rules.add(flag("various_show_battery_temperature", SECURITY_CENTER));
        rules.add(flag("various_disable_dock_suggest", SECURITY_CENTER));
        rules.add(rule("various_restrictapp", p -> bool(p, k("various_restrictapp")),
                SECURITY_CENTER, POWER_KEEPER));
        rules.add(flag("system_applock_scramblepin", SECURITY_CENTER));
        rules.add(choiceGreater("various_appsort", 1, 1, SECURITY_CENTER));
        rules.add(flag("various_skip_interceptperm", SECURITY_CENTER));
        rules.add(flag("various_replace_defaultopen_with_openbydefault", SECURITY_CENTER));
        rules.add(flag("various_skip_securityscan", SECURITY_CENTER));
        rules.add(flag("various_disable_freeform_suggest_blacklist", SECURITY_CENTER));
        rules.add(flag("various_disable_reset_recents_privacy_blur", SECURITY_CENTER));
        rules.add(flag("various_enable_expand_sidebar", SECURITY_CENTER));
        rules.add(flag("system_hidelowbatwarn", SECURITY_CENTER));
        rules.add(flag("various_persist_batteryoptimization", POWER_KEEPER));
        rules.add(flag("various_miuiinstaller", PACKAGE_INSTALLER));
        rules.add(flag("various_installappinfo", PACKAGE_INSTALLER));
        rules.add(flag("various_installer_purify", PACKAGE_INSTALLER));

        // Launcher branch and per-app / media hooks.
        rules.add(intGreater("launcher_horizmargin", 0, 0, HOME));
        rules.add(intGreater("launcher_indicatorheight", 9, 9, HOME));
        rules.add(intGreater("launcher_indicator_topmargin", 0, 0, HOME));
        rules.add(flag("launcher_docktitles", HOME));
        rules.add(flag("launcher_disable_log", HOME));
        rules.add(intGreater("launcher_topmargin", 0, 0, HOME));
        rules.add(intGreater("launcher_dock_bottommargin", 0, 0, HOME));
        rules.add(intGreater("launcher_dock_height", 60, 60, HOME));
        rules.add(rule("system_statusbarcolor", p -> bool(p, k("system_statusbarcolor")),
                Dynamic.PACKAGE_SET, k("system_statusbarcolor_apps"),
                List.of(k("system_statusbarcolor_apps"))));
        rules.add(rule("system_nooverscroll", p -> bool(p, k("system_nooverscroll")),
                Dynamic.PACKAGE_SET, k("system_nooverscroll_apps"),
                List.of(k("system_nooverscroll_apps"))));
        rules.add(intNotEqual("launcher_swipedown_action", 1, HOME));
        rules.add(intNotEqual("launcher_swipeup_action", 1, HOME));
        rules.add(intNotEqual("launcher_swipedown2_action", 1, HOME));
        rules.add(intNotEqual("launcher_swipeup2_action", 1, HOME));
        rules.add(intNotEqual("launcher_swipeleft_action", 1, HOME));
        rules.add(intNotEqual("launcher_swiperight_action", 1, HOME));
        rules.add(intNotEqual("launcher_shake_action", 1, HOME));
        rules.add(intNotEqual("launcher_doubletap_action", 1, HOME));
        rules.add(intNotEqual("launcher_pinch_action", 1, HOME));
        rules.add(intGreater("launcher_folder_cols", 3, 3, HOME));
        rules.add(flag("launcher_folderwidth", HOME));
        rules.add(intGreater("launcher_iconscale", 45, 45, HOME));
        rules.add(intGreater("launcher_titlefontsize", 5, 5, HOME));
        rules.add(intGreater("launcher_titletopmargin", 0, 0, HOME));
        rules.add(flag("launcher_noclockhide", HOME));
        rules.add(flag("launcher_renameapps", HOME));
        rules.add(flag("launcher_infinitescroll", HOME));
        rules.add(flag("launcher_fixlaunch", HOME));
        rules.add(flag("launcher_nowidgetonly", HOME));
        rules.add(flag("launcher_sensorportrait", HOME));
        rules.add(flag("launcher_unlockhotseat", HOME));
        rules.add(choiceGreater("launcher_closefolders", 1, 1, HOME));
        rules.add(intLess("system_recents_blur", 100, HOME));
        rules.add(intNotEqual("controls_fsg_coverage", 60, HOME));
        rules.add(intGreater("controls_fsg_width", 100, 100, HOME));
        rules.add(flag("controls_fsg_horiz", HOME));
        rules.add(flag("system_removecleaner", HOME));
        rules.add(flag("system_recents_disable_wallpaperscale", HOME));
        rules.add(rule("launcher_disable_wallpaperscale",
                p -> bool(p, k("launcher_disable_wallpaperscale")), HOME, MI_WALLPAPER));
        rules.add(flag("system_recents_hide_statusbar", HOME));
        rules.add(flag("launcher_hideseekpoints", HOME));
        rules.add(flag("launcher_privacyapps_gest", HOME));
        rules.add(intNotEqual("launcher_spread_action", 1, HOME));
        rules.add(flag("system_hidefromrecents", HOME));
        rules.add(flag("launcher_nounlockanim", HOME));
        rules.add(flag("launcher_nozoomanim", HOME));
        rules.add(flag("launcher_closedrawer", HOME));
        rules.add(intGreater("launcher_horizwidgetmargin", 0, 0, HOME));
        rules.add(intGreater("controls_fsg_swipeandstop_action", 1, 1, HOME));
        rules.add(flag("system_resizablewidgets", HOME));
        rules.add(choiceGreater("launcher_wallpaper_colormode", 1, 1, HOME));

        RULES = List.copyOf(rules);
        Map<String, List<Rule>> primary = new LinkedHashMap<>();
        Map<String, List<Rule>> dependent = new LinkedHashMap<>();
        for (Rule entry : RULES) {
            primary.computeIfAbsent(entry.key, ignored -> new ArrayList<>()).add(entry);
            for (String dependency : entry.dependencies) {
                dependent.computeIfAbsent(dependency, ignored -> new ArrayList<>()).add(entry);
            }
        }
        PRIMARY_RULES = freezeIndex(primary);
        DEPENDENT_RULES = freezeIndex(dependent);
    }
}
