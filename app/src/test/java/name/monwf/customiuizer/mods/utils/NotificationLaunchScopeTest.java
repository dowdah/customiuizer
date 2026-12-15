package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.util.concurrent.FutureTask;

import org.junit.Test;

public class NotificationLaunchScopeTest {
    @Test
    public void optionBelongsToOneNotificationAndOneThread() throws Throwable {
        NotificationLaunchScope<String> scope = new NotificationLaunchScope<>();
        scope.duringLaunch("first", "first options", () -> {
            assertNull(scope.take("second"));
            var otherThread = new FutureTask<>(() -> scope.take("first"));
            new Thread(otherThread).start();
            assertNull(otherThread.get());
            assertEquals("first options", scope.take("first"));
            assertNull(scope.take("first"));
            return null;
        });
        scope.duringLaunch("second", "second options", () -> {
            assertEquals("second options", scope.take("second"));
            return null;
        });
    }

    @Test
    public void nestedLaunchAndFailureRestoreTheOuterScope() throws Throwable {
        NotificationLaunchScope<String> scope = new NotificationLaunchScope<>();
        scope.duringLaunch("same", "outer", () -> {
            assertThrows(IllegalStateException.class, () -> scope.duringLaunch("same", "inner", () -> {
                assertEquals("inner", scope.take("same"));
                throw new IllegalStateException();
            }));
            assertEquals("outer", scope.take("same"));
            return null;
        });
        assertNull(scope.take("same"));
    }
}
