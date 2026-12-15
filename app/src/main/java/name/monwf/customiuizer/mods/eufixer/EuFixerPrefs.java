package name.monwf.customiuizer.mods.eufixer;

import java.util.List;

/**
 * Shared preference keys for the EuFixer localization and compatibility hooks integrated into Nuwa.
 */
public final class EuFixerPrefs {
    public static final String KEY_POWER_SHORTCUT = "pref_key_eufixer_power_shortcut";
    public static final String KEY_WEATHER_FIX = "pref_key_eufixer_weather_fix";
    public static final String KEY_ASSISTANT_FIX = "pref_key_eufixer_assistant_fix";
    public static final String KEY_SINGAPORE_LOCALE_FIX = "pref_key_eufixer_singapore_locale_fix";
    public static final String KEY_XMSF_CHINA_FIX = "pref_key_eufixer_xmsf_china_fix";
    public static final String KEY_XMSF_BLOCK_GAID = "pref_key_eufixer_xmsf_block_gaid";
    public static final String KEY_CHATGPT_NOTIF_PREVIEW = "pref_key_eufixer_chatgpt_notif_preview";
    public static final String KEY_TELEGRAM_WAL_FIX = "pref_key_eufixer_telegram_wal_fix";

    public static final List<String> ALL_FEATURE_KEYS = List.of(
        KEY_POWER_SHORTCUT,
        KEY_WEATHER_FIX,
        KEY_ASSISTANT_FIX,
        KEY_SINGAPORE_LOCALE_FIX,
        KEY_XMSF_CHINA_FIX,
        KEY_XMSF_BLOCK_GAID,
        KEY_CHATGPT_NOTIF_PREVIEW,
        KEY_TELEGRAM_WAL_FIX
    );

    private EuFixerPrefs() {
    }
}
