package name.monwf.customiuizer.utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Pure presentation rules for scope diagnostics. This class holds no Android state, so every
 * decision made here can be exercised by local JVM tests.
 */
public final class ScopeHint {
    public static final String UNKNOWN = "UNKNOWN";
    public static final String NONE = "NONE";
    public static final String APP = "APP";
    public static final String SYSTEM = "SYSTEM";
    public static final String HOME_STATUS_KEY = "pref_key_scope_status";

    private ScopeHint() {}

    /**
     * Classifies what kind of reload is needed for a set of scope packages. An unavailable
     * scope service is always {@link #UNKNOWN}; system framework takes precedence over app
     * packages because rebooting the system also reloads the apps.
     */
    public static String action(boolean known, Set<String> missing) {
        if (!known) return UNKNOWN;
        if (missing == null || missing.isEmpty()) return NONE;
        if (missing.contains(ScopeAudit.SYSTEM)) return SYSTEM;
        return APP;
    }

    /**
     * A snapshot is acceptable when it belongs to the current binding generation or a newer
     * one. Equal generations are valid refreshes (for example after returning from LSPosed);
     * only late results from an older binding are rejected.
     */
    public static boolean accept(long current, long incoming) {
        return incoming >= 0 && incoming >= current;
    }

    /** One missing package and the distinct preference keys that need it. */
    public record PackageMissing(String packageName, int count, Set<String> keys) {
        public PackageMissing {
            if (packageName == null) throw new IllegalArgumentException("packageName == null");
            keys = keys == null || keys.isEmpty()
                    ? Set.of()
                    : Collections.unmodifiableSet(new LinkedHashSet<>(keys));
            count = keys.size();
        }
    }

    /**
     * Groups a missing map by package with distinct counts. Larger groups come first so the
     * package needing the most attention leads the home summary; ties keep the registry order.
     * Entries without any key are not reported as missing.
     */
    public static List<PackageMissing> groupMissing(Map<String, Set<String>> missing) {
        if (missing == null || missing.isEmpty()) return List.of();
        Map<String, Set<String>> distinct = new LinkedHashMap<>();
        for (Map.Entry<String, Set<String>> entry : missing.entrySet()) {
            String pkg = entry.getKey();
            if (pkg == null || entry.getValue() == null) continue;
            Set<String> keys = new LinkedHashSet<>();
            for (String key : entry.getValue()) {
                if (key != null && !key.isEmpty()) keys.add(key);
            }
            if (!keys.isEmpty()) distinct.put(pkg, keys);
        }
        if (distinct.isEmpty()) return List.of();
        List<PackageMissing> groups = new ArrayList<>(distinct.size());
        for (Map.Entry<String, Set<String>> entry : distinct.entrySet()) {
            groups.add(new PackageMissing(entry.getKey(), entry.getValue().size(), entry.getValue()));
        }
        groups.sort(Comparator.comparingInt(PackageMissing::count).reversed());
        return List.copyOf(groups);
    }

    /** Joins non-empty values in encounter order while removing duplicates. */
    public static String joinDistinct(Collection<String> values, String delimiter) {
        if (values == null || values.isEmpty()) return "";
        Set<String> unique = new LinkedHashSet<>();
        for (String value : values) {
            if (value != null && !value.isEmpty()) unique.add(value);
        }
        return String.join(delimiter == null ? "" : delimiter, unique);
    }

    /**
     * Adds a hint below an existing summary without discarding it. An empty hint leaves the
     * summary untouched; a missing summary is replaced by the hint.
     */
    public static String appendHint(CharSequence base, CharSequence hint) {
        String hintText = hint == null ? "" : hint.toString();
        String baseText = base == null ? "" : base.toString();
        if (hintText.isEmpty()) return baseText;
        if (baseText.isEmpty()) return hintText;
        return baseText + "\n" + hintText;
    }

    /**
     * Builds the always-visible target description for a preference row. Targets come from the
     * registry lookup, never from the current missing snapshot, so disabled rows and already
     * granted scopes keep their explanation. Unlabelled apps fall back to their package name.
     */
    public static String targetHint(Set<String> packages, Function<String, String> packageLabel,
                                    String requiredPrefix, String labelSeparator,
                                    String targetSeparator, String restartApp, String restartSystem) {
        return targetHint(packages, packageLabel, "", requiredPrefix, labelSeparator, targetSeparator,
                restartApp, restartSystem);
    }

    public static String targetHint(Set<String> packages, Function<String, String> packageLabel,
                                    String pendingIme, String requiredPrefix, String labelSeparator,
                                    String targetSeparator, String restartApp, String restartSystem) {
        if (packages == null) return "";
        List<String> labels = new ArrayList<>(packages.size());
        for (String pkg : packages) {
            if (pkg == null || pkg.isEmpty()) continue;
            String label = packageLabel == null ? null : packageLabel.apply(pkg);
            labels.add(label == null || label.isEmpty() ? pkg : label);
        }
        if (pendingIme != null && !pendingIme.isEmpty()) labels.add(pendingIme);
        String joined = joinDistinct(labels, labelSeparator);
        if (joined.isEmpty()) return "";
        String restart = SYSTEM.equals(action(true, packages)) ? restartSystem : restartApp;
        return nullToEmpty(requiredPrefix) + joined + nullToEmpty(targetSeparator) + nullToEmpty(restart);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
