package name.monwf.customiuizer.mods.utils;

/** Decides when a notification row may link directly to its current channel settings. */
public final class ChannelTarget {
    private static final String DEFAULT_CHANNEL = "miscellaneous";

    private ChannelTarget() {}

    public static boolean direct(boolean locked, String pkg, String channel) {
        return !locked && validPackage(pkg) && channel != null
                && !channel.isBlank() && !DEFAULT_CHANNEL.equals(channel);
    }

    /**
     * Whether the notification menu info item should open the current channel: the channel
     * settings switch must be on and the lock/package/channel rules for a direct target met.
     */
    public static boolean infoOpensChannel(boolean channelSettingsEnabled, boolean locked,
                                           String pkg, String channel) {
        return channelSettingsEnabled && direct(locked, pkg, channel);
    }

    public static boolean validPackage(String pkg) {
        return pkg != null && !pkg.isBlank();
    }
}
