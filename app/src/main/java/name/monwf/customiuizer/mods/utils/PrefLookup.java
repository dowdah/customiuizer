package name.monwf.customiuizer.mods.utils;

import java.util.Map;

/** Defensive string lookup for the module's loaded preference map. */
public final class PrefLookup {
    private static final String PREFIX = "pref_key_";

    private PrefLookup() {}

    public static final class StringLookup {
        public final String value;
        public final String matchedKey;
        public final String valueType;
        public final int length;

        public StringLookup(String value, String matchedKey, String valueType, int length) {
            this.value = value;
            this.matchedKey = matchedKey;
            this.valueType = valueType;
            this.length = length;
        }
    }

    public static String getString(Map<String, ?> prefs, String key, String defValue) {
        return lookupString(prefs, key, defValue).value;
    }

    public static boolean containsKey(Map<String, ?> prefs, String key) {
        if (prefs == null || key == null) return false;
        String plain = key.startsWith(PREFIX) ? key.substring(PREFIX.length()) : key;
        return prefs.containsKey(PREFIX + plain) || prefs.containsKey(plain);
    }

    public static StringLookup lookupString(Map<String, ?> prefs, String key, String defValue) {
        if (prefs == null || key == null) return fallback(defValue);
        String plain = key.startsWith(PREFIX) ? key.substring(PREFIX.length()) : key;
        String prefixed = PREFIX + plain;
        String prefValue = prefs.containsKey(prefixed) ? asString(prefs.get(prefixed)) : null;
        String plainValue = prefs.containsKey(plain) ? asString(prefs.get(plain)) : null;
        if (prefValue != null && !prefValue.isEmpty()) {
            return result(prefValue, prefixed, prefs.get(prefixed));
        }
        if (plainValue != null && !plainValue.isEmpty()) {
            return result(plainValue, plain, prefs.get(plain));
        }
        if (prefValue != null) return result(prefValue, prefixed, prefs.get(prefixed));
        if (plainValue != null) return result(plainValue, plain, prefs.get(plain));
        return fallback(defValue);
    }

    private static String asString(Object raw) {
        if (raw == null) return null;
        if (raw instanceof String) return (String) raw;
        if (raw instanceof CharSequence) return raw.toString();
        if (raw instanceof Number || raw instanceof Boolean || raw instanceof Character) {
            return String.valueOf(raw);
        }
        return String.valueOf(raw);
    }

    private static StringLookup result(String value, String matchedKey, Object raw) {
        String type = raw == null ? "null" : raw.getClass().getSimpleName();
        return new StringLookup(value, matchedKey, type, value.length());
    }

    private static StringLookup fallback(String defValue) {
        String value = defValue == null ? "" : defValue;
        return new StringLookup(value, null, "missing", value.length());
    }
}
