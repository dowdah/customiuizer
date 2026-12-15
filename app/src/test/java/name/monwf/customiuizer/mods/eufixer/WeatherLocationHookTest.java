package name.monwf.customiuizer.mods.eufixer;

import org.junit.Test;

import java.util.Locale;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WeatherLocationHookTest {

    @Test
    public void simplifiedChineseLocaleMatchesChinaAndSingaporeVariants() {
        assertTrue(WeatherLocationHook.isSimplifiedChineseLocale(Locale.SIMPLIFIED_CHINESE));
        assertTrue(WeatherLocationHook.isSimplifiedChineseLocale(Locale.forLanguageTag("zh-Hans-SG")));
        assertTrue(WeatherLocationHook.isSimplifiedChineseLocale(Locale.forLanguageTag("zh-Hans-CN")));
        assertTrue(WeatherLocationHook.isSimplifiedChineseLocale(Locale.forLanguageTag("zh-Hans")));
        assertTrue(WeatherLocationHook.isSimplifiedChineseLocale(new Locale("zh", "SG")));
        assertTrue(WeatherLocationHook.isSimplifiedChineseLocale(new Locale("zh", "MY")));
        assertTrue(WeatherLocationHook.isSimplifiedChineseLocale(new Locale("zh")));
    }

    @Test
    public void simplifiedChineseLocaleRejectsTraditionalAndNonChineseLocales() {
        assertFalse(WeatherLocationHook.isSimplifiedChineseLocale(null));
        assertFalse(WeatherLocationHook.isSimplifiedChineseLocale(Locale.TRADITIONAL_CHINESE));
        assertFalse(WeatherLocationHook.isSimplifiedChineseLocale(Locale.forLanguageTag("zh-Hant-TW")));
        assertFalse(WeatherLocationHook.isSimplifiedChineseLocale(Locale.forLanguageTag("zh-Hant-HK")));
        assertFalse(WeatherLocationHook.isSimplifiedChineseLocale(Locale.forLanguageTag("zh-Hant-SG")));
        assertFalse(WeatherLocationHook.isSimplifiedChineseLocale(new Locale("zh", "HK")));
        assertFalse(WeatherLocationHook.isSimplifiedChineseLocale(Locale.US));
        assertFalse(WeatherLocationHook.isSimplifiedChineseLocale(Locale.JAPAN));
    }

    @Test
    public void chineseLocaleMatchesAllChineseVariants() {
        assertTrue(WeatherLocationHook.isChineseLocale(Locale.SIMPLIFIED_CHINESE));
        assertTrue(WeatherLocationHook.isChineseLocale(Locale.TRADITIONAL_CHINESE));
        assertTrue(WeatherLocationHook.isChineseLocale(Locale.forLanguageTag("zh-Hans-SG")));
        assertTrue(WeatherLocationHook.isChineseLocale(Locale.forLanguageTag("zh-Hant-HK")));

        assertFalse(WeatherLocationHook.isChineseLocale(null));
        assertFalse(WeatherLocationHook.isChineseLocale(Locale.US));
        assertFalse(WeatherLocationHook.isChineseLocale(Locale.JAPAN));
        assertFalse(WeatherLocationHook.isChineseLocale(new Locale("bo", "CN")));
        assertFalse(WeatherLocationHook.isChineseLocale(new Locale("ug", "CN")));
    }
}
