package name.monwf.customiuizer.mods.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.Test;

public class NotificationWindowTrackerTest {
    private static final NotificationWindowTracker.Identity APP =
            new NotificationWindowTracker.Identity(0, "app.a");
    private static final WindowBounds BOUNDS = new WindowBounds(40, 120, 640, 720);

    private static NotificationWindowTracker.Window window(int stackId, int userId, String pkg, int displayId) {
        return new NotificationWindowTracker.Window(stackId, userId, pkg, displayId, true, false, false);
    }

    @Test
    public void tracksOnlyTheNewWindowFromThisNotificationLaunch() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        assertTrue(tracker.begin(APP, List.of(7), 1000L));
        assertNull("pre-existing freeform window of the same app is not ours",
                tracker.onActive(window(7, 0, "app.a", 0), BOUNDS,
                        NotificationWindowTracker.Orientation.PORTRAIT, 1200L));
        NotificationWindowTracker.Position position = tracker.onActive(window(8, 0, "app.a", 0), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1300L);
        assertEquals(new NotificationWindowTracker.Position(APP, 8,
                NotificationWindowTracker.Orientation.PORTRAIT, BOUNDS), position);
        assertNull("another ordinary window is not covered by the consumed launch",
                tracker.onActive(window(9, 0, "app.a", 0), BOUNDS,
                        NotificationWindowTracker.Orientation.PORTRAIT, 1400L));
        assertEquals(1, tracker.trackedCount());
    }

    @Test
    public void dropsUnconfirmedLaunchesAfterTheTimeout() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        assertTrue(tracker.begin(APP, Set.of(), 1000L));
        assertNull(tracker.onActive(window(1, 0, "app.a", 0), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT,
                1000L + NotificationWindowTracker.DEFAULT_LAUNCH_TIMEOUT_MS + 1));
        assertFalse(tracker.hasPending(20000L));
        assertFalse(tracker.hasTracked());
    }

    @Test
    public void rejectsProxyWindowsWithDifferentUserPackageOrDisplay() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        NotificationWindowTracker.Identity workApp =
                new NotificationWindowTracker.Identity(10, "app.a");
        assertTrue(tracker.begin(workApp, Set.of(), 1000L));
        assertNull(tracker.onActive(window(3, 0, "app.a", 0), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1100L));
        assertNull(tracker.onActive(window(4, 10, "app.b", 0), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1200L));
        assertNull(tracker.onActive(window(5, 10, "app.a", 1), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1300L));
        assertNull(tracker.onActive(new NotificationWindowTracker.Window(
                        5, 10, "app.a", 0, true, true, false), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1400L));
        NotificationWindowTracker.Position adopted = tracker.onActive(window(5, 10, "app.a", 0), BOUNDS,
                NotificationWindowTracker.Orientation.LANDSCAPE, 1500L);
        assertEquals(new NotificationWindowTracker.Position(workApp, 5,
                NotificationWindowTracker.Orientation.LANDSCAPE, BOUNDS), adopted);

        assertNull("a mismatched identity cannot update the tracked instance",
                tracker.onActive(window(5, 0, "app.a", 0), BOUNDS,
                        NotificationWindowTracker.Orientation.PORTRAIT, 1600L));
        assertNull(tracker.onActive(window(5, 10, "app.b", 0), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1700L));
        assertEquals(workApp, tracker.onActive(window(5, 10, "app.a", 0),
                new WindowBounds(50, 130, 650, 730),
                NotificationWindowTracker.Orientation.PORTRAIT, 1800L).identity());
    }

    @Test
    public void needsReliableOrientationAndBoundsBeforeReturningAPosition() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        assertTrue(tracker.begin(APP, Set.of(), 1000L));
        assertNull(tracker.onActive(window(2, 0, "app.a", 0), BOUNDS, null, 1100L));
        assertNull(tracker.onActive(window(2, 0, "app.a", 0), new WindowBounds(5, 5, 5, 5),
                NotificationWindowTracker.Orientation.PORTRAIT, 1200L));
        assertEquals(new NotificationWindowTracker.Position(APP, 2,
                        NotificationWindowTracker.Orientation.PORTRAIT, BOUNDS),
                tracker.onActive(window(2, 0, "app.a", 0), BOUNDS,
                        NotificationWindowTracker.Orientation.PORTRAIT, 1300L));
    }

    @Test
    public void miniAndPinnedWindowsAreNotTrackedAsResizableNotifications() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        assertTrue(tracker.begin(APP, Set.of(), 1000L));
        assertNull(tracker.onActive(new NotificationWindowTracker.Window(
                        1, 0, "app.a", 0, true, false, true), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1100L));
        assertNull(tracker.onActive(new NotificationWindowTracker.Window(
                        2, 0, "app.a", 0, false, false, false), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1200L));
        assertEquals(0, tracker.trackedCount());
        assertTrue(tracker.hasPending(1200L));
    }

    @Test
    public void refusesToGuessWhenTwoLaunchesCouldOwnTheSameNewWindow() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        assertTrue(tracker.begin(APP, Set.of(), 1000L));
        assertTrue(tracker.begin(APP, Set.of(), 1000L));
        assertNull(tracker.onActive(window(1, 0, "app.a", 0), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1100L));
        assertFalse(tracker.hasTracked());
        assertFalse(tracker.hasPending(NotificationWindowTracker.DEFAULT_LAUNCH_TIMEOUT_MS + 1001L));
    }

    @Test
    public void endsOnlyTheMatchingInstanceAndRejectsProxyCleanup() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        assertTrue(tracker.begin(APP, Set.of(), 1000L));
        assertEquals(0, tracker.trackedCount());
        assertTrue(tracker.onActive(window(4, 0, "app.a", 0), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1100L) != null);
        assertEquals(1, tracker.trackedCount());
        assertFalse(tracker.onEnded(window(4, 0, "app.a", 1), 1200L));
        assertFalse(tracker.onEnded(window(4, 1, "app.a", 0), 1200L));
        assertFalse(tracker.onEnded(window(4, 0, "app.b", 0), 1200L));
        assertTrue(tracker.hasTracked());
        assertTrue(tracker.onEnded(window(4, 0, "app.a", 0), 1200L));
        assertFalse(tracker.hasTracked());
        assertNull("the ended stack cannot be reused by a later ordinary window",
                tracker.onActive(window(4, 0, "app.a", 0), BOUNDS,
                        NotificationWindowTracker.Orientation.PORTRAIT, 1300L));
    }

    @Test
    public void pollingCleanupRemovesOnlyWindowsMissingFromACompleteSnapshot() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        assertTrue(tracker.begin(APP, Set.of(), 1000L));
        tracker.onActive(window(1, 0, "app.a", 0), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1100L);
        assertTrue(tracker.begin(APP, Set.of(1), 1200L));
        tracker.onActive(window(2, 0, "app.a", 0), BOUNDS,
                NotificationWindowTracker.Orientation.LANDSCAPE, 1300L);
        assertEquals(2, tracker.trackedCount());
        tracker.retainActive(null, 1400L);
        assertEquals(2, tracker.trackedCount());
        tracker.retainActive(Set.of(1), 1500L);
        assertEquals(1, tracker.trackedCount());
        tracker.retainActive(Set.of(), 1600L);
        assertFalse(tracker.hasTracked());
    }

    @Test
    public void invalidTargetsCannotStartTracking() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        assertFalse(tracker.begin(null, Set.of(), 1000L));
        assertFalse(tracker.begin(new NotificationWindowTracker.Identity(0, ""), Set.of(), 1000L));
        assertFalse(tracker.begin(new NotificationWindowTracker.Identity(-1, "app.a"), Set.of(), 1000L));
        assertFalse(tracker.begin(APP, null, 1000L));
        assertFalse(tracker.hasPending(1000L));
    }

    @Test
    public void userDragsPersistButRotationRepositionDoesNotOverwriteSavedOrientation() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        WindowBounds portraitDefault = new WindowBounds(216, 348, 1224, 1961);
        WindowBounds portraitMoved = new WindowBounds(216, 868, 1224, 2481);
        WindowBounds landscapeSystem = new WindowBounds(1259, 144, 2699, 2304);
        WindowBounds landscapeMoved = new WindowBounds(731, 144, 2171, 2304);
        WindowBounds portraitSystem = new WindowBounds(169, 144, 1609, 2448);
        WindowBounds portraitMovedAgain = new WindowBounds(260, 900, 1280, 2520);

        java.util.Map<NotificationWindowTracker.Orientation, WindowBounds> saved = new java.util.HashMap<>();
        java.util.function.BiFunction<NotificationWindowTracker.Position, WindowBounds, Boolean> persist =
                (position, current) -> {
                    if (position == null || !NotificationWindowTracker.shouldPersist(position, current)) {
                        return false;
                    }
                    saved.put(position.orientation(), position.bounds());
                    return true;
                };

        assertTrue(tracker.begin(APP, Set.of(), 1000L));
        NotificationWindowTracker.Position first = tracker.onActive(
                window(5, 0, "app.a", 0), portraitDefault,
                NotificationWindowTracker.Orientation.PORTRAIT, 1100L);
        assertFalse(first.systemRepositioned());
        assertTrue(persist.apply(first, saved.get(first.orientation())));
        assertEquals(portraitDefault, saved.get(NotificationWindowTracker.Orientation.PORTRAIT));

        NotificationWindowTracker.Position portraitDrag = tracker.onActive(
                window(5, 0, "app.a", 0), portraitMoved,
                NotificationWindowTracker.Orientation.PORTRAIT, 1800L);
        assertFalse(portraitDrag.systemRepositioned());
        assertTrue(persist.apply(portraitDrag, saved.get(portraitDrag.orientation())));
        assertEquals(portraitMoved, saved.get(NotificationWindowTracker.Orientation.PORTRAIT));

        NotificationWindowTracker.Position rotatedToLandscape = tracker.onActive(
                window(5, 0, "app.a", 0), landscapeSystem,
                NotificationWindowTracker.Orientation.LANDSCAPE, 2500L);
        assertTrue(rotatedToLandscape.systemRepositioned());
        assertTrue("missing landscape entry records the first default",
                persist.apply(rotatedToLandscape, saved.get(rotatedToLandscape.orientation())));
        assertEquals(landscapeSystem, saved.get(NotificationWindowTracker.Orientation.LANDSCAPE));

        NotificationWindowTracker.Position repeatedPoll = tracker.onActive(
                window(5, 0, "app.a", 0), landscapeSystem,
                NotificationWindowTracker.Orientation.LANDSCAPE, 3200L);
        assertTrue(repeatedPoll.systemRepositioned());
        assertFalse(persist.apply(repeatedPoll, saved.get(repeatedPoll.orientation())));

        NotificationWindowTracker.Position landscapeDrag = tracker.onActive(
                window(5, 0, "app.a", 0), landscapeMoved,
                NotificationWindowTracker.Orientation.LANDSCAPE, 3900L);
        assertFalse(landscapeDrag.systemRepositioned());
        assertTrue(persist.apply(landscapeDrag, saved.get(landscapeDrag.orientation())));
        assertEquals(landscapeMoved, saved.get(NotificationWindowTracker.Orientation.LANDSCAPE));

        NotificationWindowTracker.Position rotatedBack = tracker.onActive(
                window(5, 0, "app.a", 0), portraitSystem,
                NotificationWindowTracker.Orientation.PORTRAIT, 4600L);
        assertTrue(rotatedBack.systemRepositioned());
        assertFalse("system re-layout on rotation back keeps the saved portrait position",
                persist.apply(rotatedBack, saved.get(rotatedBack.orientation())));
        assertEquals(portraitMoved, saved.get(NotificationWindowTracker.Orientation.PORTRAIT));

        NotificationWindowTracker.Position repeatedPortraitPoll = tracker.onActive(
                window(5, 0, "app.a", 0), portraitSystem,
                NotificationWindowTracker.Orientation.PORTRAIT, 5300L);
        assertTrue(repeatedPortraitPoll.systemRepositioned());
        assertFalse("later polls of the same rotation bounds still do not overwrite",
                persist.apply(repeatedPortraitPoll, saved.get(repeatedPortraitPoll.orientation())));
        assertEquals(portraitMoved, saved.get(NotificationWindowTracker.Orientation.PORTRAIT));

        NotificationWindowTracker.Position portraitDragAfterRotation = tracker.onActive(
                window(5, 0, "app.a", 0), portraitMovedAgain,
                NotificationWindowTracker.Orientation.PORTRAIT, 6000L);
        assertFalse(portraitDragAfterRotation.systemRepositioned());
        assertTrue("a real drag after rotation persists again",
                persist.apply(portraitDragAfterRotation, saved.get(portraitDragAfterRotation.orientation())));
        assertEquals(portraitMovedAgain, saved.get(NotificationWindowTracker.Orientation.PORTRAIT));
        assertEquals(landscapeMoved, saved.get(NotificationWindowTracker.Orientation.LANDSCAPE));
    }

    @Test
    public void rotationBoundsSeedMissingHistoryButNeverOverwriteExistingHistory() {
        NotificationWindowTracker tracker = new NotificationWindowTracker();
        WindowBounds systemBounds = new WindowBounds(169, 144, 1609, 2448);
        assertTrue(tracker.begin(APP, Set.of(), 1000L));
        NotificationWindowTracker.Position initial = tracker.onActive(
                window(1, 0, "app.a", 0), BOUNDS,
                NotificationWindowTracker.Orientation.PORTRAIT, 1050L);
        assertFalse(initial.systemRepositioned());
        assertTrue(NotificationWindowTracker.shouldPersist(initial, null));
        NotificationWindowTracker.Position position = tracker.onActive(
                window(1, 0, "app.a", 0), systemBounds,
                NotificationWindowTracker.Orientation.LANDSCAPE, 1100L);
        assertTrue(position.systemRepositioned());
        assertTrue(NotificationWindowTracker.shouldPersist(position, null));
        assertFalse(NotificationWindowTracker.shouldPersist(position, BOUNDS));
        assertFalse(NotificationWindowTracker.shouldPersist(position, systemBounds));

        NotificationWindowTracker.Position userPosition = new NotificationWindowTracker.Position(
                APP, 1, NotificationWindowTracker.Orientation.LANDSCAPE, systemBounds, false);
        assertTrue(NotificationWindowTracker.shouldPersist(userPosition, null));
        assertTrue(NotificationWindowTracker.shouldPersist(userPosition, BOUNDS));
        assertFalse(NotificationWindowTracker.shouldPersist(null, BOUNDS));
    }
}
