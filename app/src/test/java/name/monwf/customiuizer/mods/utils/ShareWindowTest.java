package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ShareWindowTest {
    @Test
    public void respectUserChoice() {
        assertTrue(ShareWindow.allow(true, true, true, false, true));
        assertTrue(ShareWindow.allow(true, false, false, false, true));
        assertFalse(ShareWindow.allow(true, true, false, false, true));
        assertFalse(ShareWindow.allow(true, false, false, true, true));
        assertFalse(ShareWindow.allow(true, true, true, false, false));
    }

    @Test
    public void disabledAndBlacklistedTargetsNeverTakeOver() {
        assertFalse(ShareWindow.allow(false, false, false, false, true));
        assertFalse(ShareWindow.allow(false, true, true, false, true));
        assertFalse(ShareWindow.allow(true, false, true, false, true));
        assertTrue(ShareWindow.allow(true, true, true, false, true));
    }

    @Test
    public void onlyExplicitCrossAppSendInForegroundProfile() {
        String send = "android.intent.action.SEND";
        assertTrue(ShareWindow.matches(send, "from", "to", "to", 0, 0, 0));
        assertFalse(ShareWindow.matches(send, "to", "to", "to", 0, 0, 0));
        assertFalse(ShareWindow.matches(send, "from", null, "to", 0, 0, 0));
        assertFalse(ShareWindow.matches(send, "from", "to", "other", 0, 0, 0));
        assertFalse(ShareWindow.matches(send, "from", "to", "to", 0, 999, 0));
        assertFalse(ShareWindow.matches(send, "from", "to", "to", 0, 0, 999));
        assertFalse(ShareWindow.matches(send, "com.android.systemui", "to", "to", 0, 0, 0));
        assertFalse(ShareWindow.matches(send, null, "to", "to", 0, 0, 0));
    }

    @Test
    public void ordinaryLaunchOfFormerSpecialTargetsRemainsNative() {
        for (String target : new String[]{"com.tencent.mm", "com.tencent.mobileqq", "com.miui.packageinstaller"}) {
            assertFalse(ShareWindow.matches("android.intent.action.VIEW", "from", target, target, 0, 0, 0));
            assertFalse(ShareWindow.matches(null, "from", target, target, 0, 0, 0));
        }
    }

    @Test
    public void sharesReturningResultsKeepTheirOriginalTask() {
        assertTrue(ShareWindow.maySeparate(-1, false));
        assertFalse(ShareWindow.maySeparate(0, false));
        assertFalse(ShareWindow.maySeparate(12, false));
        assertFalse(ShareWindow.maySeparate(-1, true));
    }

    @Test
    public void historyMustRespectResultAndForwardingJustLikeForcedSharing() {
        assertTrue(ShareWindow.eligible(-1, false, false, true));
        assertTrue(ShareWindow.eligible(-1, false, true, false));
        assertFalse(ShareWindow.eligible(-1, false, false, false));
        for (boolean forced : new boolean[]{true, false}) {
            assertFalse(ShareWindow.eligible(0, false, forced, true));
            assertFalse(ShareWindow.eligible(-1, true, forced, true));
        }
    }

    @Test
    public void onlyAcceptedFreeformSharesCanSeparateTasks() {
        assertTrue(ShareWindow.separateTask(true, 5));
        assertFalse(ShareWindow.separateTask(true, 0));
        assertFalse(ShareWindow.separateTask(true, 1));
        assertFalse(ShareWindow.separateTask(false, 5));
    }
}
