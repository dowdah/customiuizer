package name.monwf.customiuizer.utils;

import android.content.Context;
import android.content.res.XmlResourceParser;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import name.monwf.customiuizer.R;

public final class PreferenceBackup {
    private static final String FORMAT = "pengeek-settings-v1";
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";
    private static final int MAX_BYTES = 512 * 1024;
    private static final String LEGACY_VIBRATION = "pref_key_controls_fsg_swipeandstop_enablevibrate";
    private static final String NUWA_VIBRATION = "pref_key_controls_fsg_swipeandstop_disablevibrate";

    private static final int[] FEATURE_FILES = {
        R.xml.prefs_controls, R.xml.prefs_controls_cat, R.xml.prefs_launcher,
        R.xml.prefs_launcher_cat, R.xml.prefs_system, R.xml.prefs_system_alarmonlock,
        R.xml.prefs_system_albumartonlock, R.xml.prefs_system_autobrightness, R.xml.prefs_system_batteryindicator,
        R.xml.prefs_system_cat, R.xml.prefs_system_charginginfo, R.xml.prefs_system_controlcenter_clock,
        R.xml.prefs_system_controlcenter_themestyle, R.xml.prefs_system_detailednetspeed, R.xml.prefs_system_hideicons,
        R.xml.prefs_system_lockscreenshortcuts, R.xml.prefs_system_noscreenlock, R.xml.prefs_system_screenshot,
        R.xml.prefs_system_secureqs, R.xml.prefs_system_statusbar_batterystyle, R.xml.prefs_system_statusbar_batterytempandcurrent,
        R.xml.prefs_system_statusbar_clock, R.xml.prefs_system_statusbar_mobilesignal, R.xml.prefs_system_statusbar_righticons,
        R.xml.prefs_system_statusbar_showdevicetemperature, R.xml.prefs_system_statusbarcontrols, R.xml.prefs_system_visualizer,
        R.xml.prefs_various, R.xml.prefs_various_calluibright, R.xml.prefs_various_hiddenfeatures,
        R.xml.prefs_eufixer,
    };

    private PreferenceBackup() {
    }

    static boolean isExportableKey(String key) {
        return key != null
                && PreferenceSync.isFeatureKey(key)
                && !PreferenceSync.LIMITED_BACK_TAP_SCOPE.equals(key)
                && !FeatureCatalog.SHOW_UNVERIFIED_KEY.equals(key);
    }

    public static void write(OutputStream output, Map<String, ?> source) throws IOException, JSONException {
        JSONObject preferences = new JSONObject();
        for (var entry : new TreeMap<>(source).entrySet()) {
            if (!isExportableKey(entry.getKey())) continue;
            Object value = entry.getValue();
            String type;
            if (value instanceof Boolean) type = "boolean";
            else if (value instanceof String) type = "string";
            else if (value instanceof Integer) type = "int";
            else if (value instanceof Long) type = "long";
            else if (value instanceof Float) type = "float";
            else if (value instanceof Set<?> set) {
                type = "strings";
                value = new JSONArray(set);
            } else continue;
            preferences.put(entry.getKey(), new JSONObject().put("type", type).put("value", value));
        }
        JSONObject file = new JSONObject().put("format", FORMAT).put("preferences", preferences);
        output.write(file.toString(2).getBytes(StandardCharsets.UTF_8));
    }

    public record ImportPlan(Map<String, Object> changes, int skipped) {}

    public static ImportPlan read(Context context, InputStream input, Map<String, ?> current) throws Exception {
        byte[] bytes = input.readNBytes(MAX_BYTES + 1);
        if (bytes.length > MAX_BYTES) throw new IOException("Backup exceeds the size limit");
        JSONObject file = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        if (!FORMAT.equals(file.optString("format"))) throw new JSONException("Unrecognized settings format");
        JSONObject preferences = file.getJSONObject("preferences");
        Map<String, String> schema = knownTypes(context);
        Map<String, Object> changes = new LinkedHashMap<>();
        int skipped = 0;
        if (preferences.has(LEGACY_VIBRATION)) {
            JSONObject legacy = preferences.optJSONObject(LEGACY_VIBRATION);
            boolean canonicalPresent = preferences.has(NUWA_VIBRATION);
            Object legacyValue = legacy != null && "boolean".equals(legacy.optString("type"))
                    ? legacy.opt("value") : null;
            Boolean migrated = migrateVibration(canonicalPresent, legacyValue);
            if (migrated != null) {
                preferences.put(NUWA_VIBRATION, new JSONObject().put("type", "boolean").put("value", migrated));
            } else if (!canonicalPresent) {
                skipped++;
            }
            preferences.remove(LEGACY_VIBRATION);
        }
        for (String key : new TreeMap<>(schema).keySet()) {
            if (!preferences.has(key)) continue;
            JSONObject item = preferences.getJSONObject(key);
            String type = item.getString("type");
            if (!schema.get(key).equals(type)) {
                skipped++;
                continue;
            }
            Object value = switch (type) {
                case "boolean" -> item.getBoolean("value");
                case "int" -> Math.toIntExact(item.getLong("value"));
                case "string" -> item.getString("value");
                case "strings" -> strings(item.getJSONArray("value"));
                default -> throw new JSONException("Unsupported preference type");
            };
            if (!value.equals(current.get(key))) changes.put(key, value);
        }
        for (var keys = preferences.keys(); keys.hasNext();) {
            if (!schema.containsKey(keys.next())) skipped++;
        }
        return new ImportPlan(changes, skipped);
    }

    static Boolean migrateVibration(boolean canonicalPresent, Object legacyValue) {
        return !canonicalPresent && legacyValue instanceof Boolean enabled ? !enabled : null;
    }

    private static Set<String> strings(JSONArray array) throws JSONException {
        Set<String> result = new LinkedHashSet<>();
        for (int index = 0; index < array.length(); index++) {
            Object value = array.get(index);
            if (!(value instanceof String text)) throw new JSONException("Expected a string list");
            result.add(text);
        }
        return result;
    }

    private static Map<String, String> knownTypes(Context context) throws Exception {
        Map<String, String> schema = new HashMap<>();
        for (int resource : FEATURE_FILES) {
            try (XmlResourceParser xml = context.getResources().getXml(resource)) {
                while (xml.next() != XmlPullParser.END_DOCUMENT) {
                    if (xml.getEventType() != XmlPullParser.START_TAG) continue;
                    String key = xml.getAttributeValue(ANDROID, "key");
                    if (!isExportableKey(key)) continue;
                    String tag = xml.getName();
                    if (tag.endsWith("CheckBoxPreferenceEx") || tag.endsWith("SwitchPreferenceCompat")) {
                        schema.put(key, "boolean");
                    } else if (tag.endsWith("SeekBarPreference") || tag.endsWith("ColorPreferenceEx")) {
                        schema.put(key, "int");
                    } else if (tag.endsWith("ListPreferenceEx") || tag.endsWith("DropDownPreferenceEx")
                            || tag.endsWith("EditTextPreferenceEx")) {
                        schema.put(key, "string");
                    } else if (tag.endsWith("MultiSelectListPreference")
                            || tag.endsWith("MultiSelectListPreferenceEx")
                            || (tag.endsWith("PreferenceEx") && key.endsWith("_apps"))) {
                        schema.put(key, "strings");
                    }
                }
            }
        }
        for (String key : Set.of("pref_key_controls_gesture_double_backtap", "pref_key_controls_gesture_triple_backtap")) {
            for (String suffix : Set.of("_action", "_toggle", "_app_user", "_activity_user")) {
                schema.put(key + suffix, "int");
            }
            for (String suffix : Set.of("_app", "_activity", "_shortcut", "_shortcut_intent", "_shortcut_name")) {
                schema.put(key + suffix, "string");
            }
        }
        return schema;
    }
}
