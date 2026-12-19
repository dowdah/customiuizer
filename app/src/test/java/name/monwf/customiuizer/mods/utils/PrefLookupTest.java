package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

public class PrefLookupTest {
    @Test
    public void findsPrefixedKeyFromUnprefixedCallerAndReportsOnlyKeyTypeLength() {
        Map<String, Object> prefs = new HashMap<>();
        prefs.put("pref_key_system_cc_clock_customformat", "HH:mm:ss");
        PrefLookup.StringLookup hit = PrefLookup.lookupString(prefs, "system_cc_clock_customformat", "");
        assertEquals("HH:mm:ss", hit.value);
        assertEquals("pref_key_system_cc_clock_customformat", hit.matchedKey);
        assertEquals("String", hit.valueType);
        assertEquals(8, hit.length);
        assertEquals("HH:mm:ss", PrefLookup.lookupString(prefs, "pref_key_system_cc_clock_customformat", "").value);

        Map<String, Object> parsedEmpty = new HashMap<>();
        parsedEmpty.put("pref_key_system_cc_clock_customformat", "");
        PrefLookup.StringLookup empty = PrefLookup.lookupString(parsedEmpty, "system_cc_clock_customformat", "");
        assertEquals("", empty.value);
        assertEquals("pref_key_system_cc_clock_customformat", empty.matchedKey);
        assertEquals("String", empty.valueType);
        assertEquals(0, empty.length);
    }

    @Test
    public void acceptsPlainRemoteKeyWhenPrefixIsAbsentOrOnlyHoldsEmptyValue() {
        Map<String, Object> plain = new HashMap<>();
        plain.put("system_cc_clock_customformat", "HH:mm:ss");
        PrefLookup.StringLookup hit = PrefLookup.lookupString(plain, "system_cc_clock_customformat", "");
        assertEquals("HH:mm:ss", hit.value);
        assertEquals("system_cc_clock_customformat", hit.matchedKey);

        Map<String, Object> mixed = new HashMap<>();
        mixed.put("pref_key_system_cc_clock_customformat", "");
        mixed.put("system_cc_clock_customformat", "HH:mm:ss");
        assertEquals("HH:mm:ss", PrefLookup.lookupString(mixed, "system_cc_clock_customformat", "").value);

        Map<String, Object> both = new HashMap<>();
        both.put("pref_key_system_cc_clock_customformat", "HH:mm:ss");
        both.put("system_cc_clock_customformat", "HH:mm");
        assertEquals("HH:mm:ss", PrefLookup.lookupString(both, "system_cc_clock_customformat", "").value);
    }

    @Test
    public void convertsNonStringRemoteValuesAndFallsBackOnlyWhenMissing() {
        Map<String, Object> prefs = new HashMap<>();
        prefs.put("pref_key_system_cc_clock_customformat", new StringBuilder("HH:mm:ss"));
        PrefLookup.StringLookup text = PrefLookup.lookupString(prefs, "system_cc_clock_customformat", "");
        assertEquals("HH:mm:ss", text.value);
        assertEquals("StringBuilder", text.valueType);
        assertEquals(8, text.length);
        assertEquals(true, PrefLookup.containsKey(prefs, "system_cc_clock_customformat"));
        assertEquals(false, PrefLookup.containsKey(prefs, "system_cc_missing"));

        Map<String, Object> numeric = new HashMap<>();
        numeric.put("pref_key_system_cc_clock_customformat", 123);
        assertEquals("123", PrefLookup.lookupString(numeric, "system_cc_clock_customformat", "").value);

        Map<String, Object> empty = new HashMap<>();
        PrefLookup.StringLookup missing = PrefLookup.lookupString(empty, "system_cc_clock_customformat", "fallback");
        assertEquals("fallback", missing.value);
        assertNull(missing.matchedKey);
        assertEquals("missing", missing.valueType);
        assertEquals("", PrefLookup.lookupString(null, "system_cc_clock_customformat", null).value);
    }
}
