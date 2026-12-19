package name.monwf.customiuizer.mods.utils;

/**
 * Pure validation for the one-shot Control Center long-press request. Only the supported
 * system Settings targets may enter the component-addressed queue.
 */
public final class FreeformRequestPolicy {
    public static final String SETTINGS_PACKAGE = "com.android.settings";
    public static final String PHONE_PACKAGE = "com.android.phone";
    public static final long COMPONENT_TTL_MS = 8000L;
    public static final long LEGACY_PACKAGE_TTL_MS = 3000L;

    private FreeformRequestPolicy() {}

    public static boolean supportedTarget(String packageName, String flattenedComponent) {
        if (packageName == null || packageName.isEmpty()
                || flattenedComponent == null || flattenedComponent.isEmpty()) return false;
        int slash = flattenedComponent.indexOf('/');
        if (slash <= 0 || slash == flattenedComponent.length() - 1) return false;
        if (!packageName.equals(flattenedComponent.substring(0, slash))) return false;
        String className = flattenedComponent.substring(slash + 1);
        if (SETTINGS_PACKAGE.equals(packageName)) return true;
        return PHONE_PACKAGE.equals(packageName)
                && className.contains(".settings.MobileNetworkSettings");
    }

    public static String targetKind(String packageName) {
        if (SETTINGS_PACKAGE.equals(packageName)) return "settings";
        if (PHONE_PACKAGE.equals(packageName)) return "phone";
        return "unsupported";
    }

    public static boolean validComponentUserId(int userId) {
        return userId >= 0;
    }

    public static long ttlFor(boolean hasComponent) {
        return hasComponent ? COMPONENT_TTL_MS : LEGACY_PACKAGE_TTL_MS;
    }

    /** Caller identity must be shared by the framework and match the receiving system UID. */
    public static boolean trustedSender(int sentFromUid, int receiverUid) {
        return receiverUid >= 0 && sentFromUid == receiverUid;
    }
}
