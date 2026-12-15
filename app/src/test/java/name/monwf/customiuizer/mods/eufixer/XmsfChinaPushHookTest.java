package name.monwf.customiuizer.mods.eufixer;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class XmsfChinaPushHookTest {

    @Test
    public void versionCheckAcceptsOnlyVerifiedXmsfBuild() {
        assertTrue(XmsfChinaPushHook.isSupportedXmsfVersion(60002067L));
        assertFalse(XmsfChinaPushHook.isSupportedXmsfVersion(60002066L));
        assertFalse(XmsfChinaPushHook.isSupportedXmsfVersion(0L));
    }

    @Test
    public void rewritePushHostMapsGlobalClustersToChina() {
        assertEquals("app.chat.xiaomi.net", XmsfChinaPushHook.rewritePushHost("app.chat.global.xiaomi.net"));
        assertEquals("app.chat.xiaomi.net", XmsfChinaPushHook.rewritePushHost("sg.app.chat.global.xiaomi.net"));
        assertEquals("app.chat.xiaomi.net", XmsfChinaPushHook.rewritePushHost("fr.app.chat.global.xiaomi.net"));
        assertEquals("resolver.msg.xiaomi.net", XmsfChinaPushHook.rewritePushHost("resolver.msg.global.xiaomi.net"));
        assertEquals("resolver.msg.xiaomi.net", XmsfChinaPushHook.rewritePushHost("fr.resolver.msg.global.xiaomi.net"));
        assertEquals("111.13.40.28:5222", XmsfChinaPushHook.rewritePushHost("111.13.40.28:5222"));
        assertNull(XmsfChinaPushHook.rewritePushHost(null));
    }

    @Test
    public void normalizeChatHostInputHandlesEmptyAndGlobal() {
        assertEquals("app.chat.xiaomi.net", XmsfChinaPushHook.normalizeChatHostInput(null));
        assertEquals("app.chat.xiaomi.net", XmsfChinaPushHook.normalizeChatHostInput(""));
        assertEquals("app.chat.xiaomi.net", XmsfChinaPushHook.normalizeChatHostInput("app.chat.global.xiaomi.net"));
        assertEquals("app.chat.xiaomi.net", XmsfChinaPushHook.normalizeChatHostInput("app.chat.xiaomi.net"));
    }

    @Test
    public void rewritePushUrlMapsGlobalPscAndRegisterUrls() {
        assertEquals(
                "https://resolver.msg.xiaomi.net/psc/?t=a",
                XmsfChinaPushHook.rewritePushUrl("https://resolver.msg.global.xiaomi.net/psc/?t=a")
        );
        assertEquals(
                "https://register.xmpush.xiaomi.com/pass/v2/register/encrypt",
                XmsfChinaPushHook.rewritePushUrl("https://register.xmpush.global.xiaomi.com/pass/v2/register/encrypt")
        );
        assertEquals(
                "https://register.xmpush.xiaomi.com/pass/v2/register",
                XmsfChinaPushHook.rewritePushUrl("https://fr.register.xmpush.global.xiaomi.com/pass/v2/register")
        );
        assertEquals(
                "https://resolver.msg.xiaomi.net/gslb/?ver=5.0",
                XmsfChinaPushHook.rewritePushUrl("https://resolver.msg.xiaomi.net/gslb/?ver=5.0")
        );
    }

    @Test
    public void buildRegisterUrlGeneratesValidChinaEndpoints() {
        assertEquals(
                "https://register.xmpush.xiaomi.com/pass/v2/register/encrypt",
                XmsfChinaPushHook.buildRegisterUrl(true)
        );
        assertEquals(
                "https://register.xmpush.xiaomi.com/pass/v2/register",
                XmsfChinaPushHook.buildRegisterUrl(false)
        );
    }

    @Test
    public void sanitizePersistedValueEnforcesChinaAndCn() {
        assertEquals("China", XmsfChinaPushHook.sanitizePersistedValue("mipush_region", "Global"));
        assertEquals("CN", XmsfChinaPushHook.sanitizePersistedValue("mipush_country_code", "SG"));
        assertEquals("other", XmsfChinaPushHook.sanitizePersistedValue("other_file", "other"));
    }

    @Test
    public void detectsGlobalResolverSeedsAndRegionProperties() {
        assertTrue(XmsfChinaPushHook.isGlobalResolverSeed("47.241.174.254:443"));
        assertTrue(XmsfChinaPushHook.isGlobalResolverSeed("47.241.56.51:443"));
        assertFalse(XmsfChinaPushHook.isGlobalResolverSeed("111.13.40.28:5222"));
        assertTrue(XmsfChinaPushHook.isMiuiRegionProperty("ro.miui.region"));
        assertTrue(XmsfChinaPushHook.isMiuiRegionProperty("ro.product.locale.region"));
        assertFalse(XmsfChinaPushHook.isMiuiRegionProperty("ro.build.version.incremental"));
    }
}
