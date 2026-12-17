package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ChannelTargetTest {
    @Test
    public void validChannelOnly() {
        assertTrue(ChannelTarget.direct(false, "app.a", "news"));
        assertFalse(ChannelTarget.direct(true, "app.a", "news"));
        assertFalse(ChannelTarget.direct(false, "app.a", "miscellaneous"));
        assertFalse(ChannelTarget.direct(false, "app.a", null));
    }

    @Test
    public void rejectsMissingIdentityOrChannel() {
        assertFalse(ChannelTarget.direct(false, null, "news"));
        assertFalse(ChannelTarget.direct(false, "", "news"));
        assertFalse(ChannelTarget.direct(false, "  ", "news"));
        assertFalse(ChannelTarget.direct(false, "app.a", ""));
        assertFalse(ChannelTarget.direct(false, "app.a", "  "));
    }
}
