package name.monwf.customiuizer.mods.utils;

/** Pure target policy for opening ACTION_SEND receivers in freeform. */
public final class ShareWindow {
    private ShareWindow() {}

    /** All inputs must belong to this launch, including the resolved target's user. */
    public static boolean matches(String action, String caller, String explicitTarget, String resolvedTarget,
                                  int callerUser, int targetUser, int currentUser) {
        return "android.intent.action.SEND".equals(action)
                && caller != null && !caller.isEmpty() && explicitTarget != null && !explicitTarget.isEmpty()
                && explicitTarget.equals(resolvedTarget) && !caller.equals(explicitTarget)
                && !"com.android.systemui".equals(caller)
                && !"com.miui.home".equals(explicitTarget) && !"com.android.camera".equals(explicitTarget)
                && !"com.android.systemui".equals(explicitTarget)
                && currentUser >= 0 && targetUser == currentUser && callerUser == currentUser;
    }

    public static boolean maySeparate(int requestCode, boolean forwardsResult) {
        return requestCode < 0 && !forwardsResult;
    }

    public static boolean eligible(int requestCode, boolean forwardsResult,
                                   boolean forced, boolean history) {
        return (forced || history) && maySeparate(requestCode, forwardsResult);
    }

    public static boolean separateTask(boolean send, int appliedMode) {
        return send && appliedMode == 5;
    }

    public static boolean allow(boolean enabled, boolean whitelist, boolean listed,
                                boolean sameApp, boolean eligible) {
        if (!enabled || !eligible || sameApp) return false;
        return whitelist ? listed : !listed;
    }
}
