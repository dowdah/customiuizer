package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FreeformRequestPolicyTest {
    @Test
    public void onlySupportedSystemSettingsComponentsAreAccepted() {
        assertTrue(FreeformRequestPolicy.supportedTarget("com.android.settings",
                "com.android.settings/com.android.settings.SubSettings"));
        assertTrue(FreeformRequestPolicy.supportedTarget("com.android.settings",
                "com.android.settings/.wifi.WifiSettings"));
        assertTrue(FreeformRequestPolicy.supportedTarget("com.android.phone",
                "com.android.phone/com.android.phone.settings.MobileNetworkSettings"));
        assertFalse(FreeformRequestPolicy.supportedTarget("com.android.phone",
                "com.android.phone/com.android.phone.settings.OtherSettings"));
        assertFalse(FreeformRequestPolicy.supportedTarget("com.example.app",
                "com.example.app/com.example.app.Main"));
        assertFalse(FreeformRequestPolicy.supportedTarget("com.android.settings",
                "com.example.app/com.android.settings.SubSettings"));
        assertFalse(FreeformRequestPolicy.supportedTarget("com.android.settings", null));
        assertFalse(FreeformRequestPolicy.supportedTarget(null, "com.android.settings/.Main"));
    }

    @Test
    public void ttlAndUserValidationFailClosed() {
        assertEquals(8000L, FreeformRequestPolicy.ttlFor(true));
        assertEquals(3000L, FreeformRequestPolicy.ttlFor(false));
        assertTrue(FreeformRequestPolicy.validComponentUserId(0));
        assertTrue(FreeformRequestPolicy.validComponentUserId(10));
        assertFalse(FreeformRequestPolicy.validComponentUserId(-1));
        assertEquals("settings", FreeformRequestPolicy.targetKind("com.android.settings"));
        assertEquals("phone", FreeformRequestPolicy.targetKind("com.android.phone"));
        assertEquals("unsupported", FreeformRequestPolicy.targetKind("com.example.app"));
    }

    @Test
    public void senderMustBeSharedSystemIdentityNotShellOrHiddenIdentity() {
        assertTrue(FreeformRequestPolicy.trustedSender(1000, 1000));
        assertFalse(FreeformRequestPolicy.trustedSender(2000, 1000));
        assertFalse(FreeformRequestPolicy.trustedSender(10123, 1000));
        assertFalse(FreeformRequestPolicy.trustedSender(-1, 1000));
        assertFalse(FreeformRequestPolicy.trustedSender(-1, -1));
        assertEquals("systemui", FreeformRequestPolicy.callerKind("com.android.systemui"));
        assertEquals("skip", FreeformRequestPolicy.callerKind("SkipCheck"));
        assertEquals("other", FreeformRequestPolicy.callerKind("com.example.app"));
        assertEquals("null", FreeformRequestPolicy.callerKind(null));
        assertEquals(80L, FreeformRequestPolicy.DEFERRED_LONGCLICK_DELAY_MS);
    }

    @Test
    public void explicitOrExactImplicitPackageActionMustMatchPendingTarget() {
        String pkg = "com.android.settings";
        String component = "com.android.settings/com.android.settings.SubSettings";
        String action = "android.settings.SOUND_SETTINGS";
        assertTrue(FreeformRequestPolicy.launchedTargetMatches(pkg, component, action, pkg, component, null, null));
        assertFalse(FreeformRequestPolicy.launchedTargetMatches(pkg, component, action, pkg,
                "com.android.settings/com.android.settings.Other", null, null));
        assertTrue(FreeformRequestPolicy.launchedTargetMatches(pkg, component, action, null, null, pkg, action));
        assertFalse(FreeformRequestPolicy.launchedTargetMatches(pkg, component, action, null, null,
                "com.example.app", action));
        assertFalse(FreeformRequestPolicy.launchedTargetMatches(pkg, component, action, null, null, pkg,
                "android.settings.OTHER"));
        assertFalse(FreeformRequestPolicy.launchedTargetMatches(pkg, component, null, null, null, pkg, action));
        assertFalse(FreeformRequestPolicy.launchedTargetMatches(pkg, null, action, null, null, pkg, action));
    }
}
