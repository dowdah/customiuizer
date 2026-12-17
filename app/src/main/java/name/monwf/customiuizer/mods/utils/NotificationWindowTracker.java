package name.monwf.customiuizer.mods.utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Tracks only freeform stacks that appear after a validated notification launch.
 * Ordinary windows of the same package, mismatched users/packages/displays and
 * unconfirmed launches are never adopted.
 */
public final class NotificationWindowTracker {
    public static final int PRIMARY_DISPLAY = 0;
    public static final long DEFAULT_LAUNCH_TIMEOUT_MS = 10_000L;

    public enum Orientation { PORTRAIT, LANDSCAPE }

    public record Identity(int userId, String packageName) {
        public boolean valid() {
            return userId >= 0 && packageName != null && !packageName.isBlank();
        }
    }

    public record Window(int stackId, int userId, String packageName, int displayId,
                         boolean freeform, boolean pinned, boolean mini) {
        boolean normalOnPrimaryDisplay() {
            return displayId == PRIMARY_DISPLAY && freeform && !pinned && !mini;
        }
    }

    /**
     * A tracked position. {@code systemRepositioned} means the bounds were produced by the
     * system re-laying out an open window across an orientation change; such bounds may only
     * seed a missing orientation entry and must never overwrite a position the user saved.
     */
    public record Position(Identity identity, int stackId, Orientation orientation, WindowBounds bounds,
                           boolean systemRepositioned) {
        public Position(Identity identity, int stackId, Orientation orientation, WindowBounds bounds) {
            this(identity, stackId, orientation, bounds, false);
        }
    }

    private record Pending(Identity identity, Set<Integer> existingStackIds, long startedAt) {}

    private static final class Tracked {
        final Identity identity;
        Orientation orientation;
        WindowBounds bounds;
        boolean systemRepositioned;

        Tracked(Identity identity, Orientation orientation, WindowBounds bounds) {
            this.identity = identity;
            this.orientation = orientation;
            this.bounds = bounds;
        }
    }

    private final Map<Long, Pending> pending = new HashMap<>();
    private final Map<Integer, Tracked> tracked = new HashMap<>();
    private long nextPendingId = 1;

    public boolean begin(Identity identity, Collection<Integer> existingStackIds, long now) {
        expire(now);
        if (identity == null || !identity.valid() || existingStackIds == null) return false;
        pending.put(nextPendingId++, new Pending(identity,
                new HashSet<>(existingStackIds), now));
        return true;
    }

    public Position onActive(Window window, WindowBounds bounds, Orientation orientation, long now) {
        expire(now);
        if (window == null || window.displayId() != PRIMARY_DISPLAY || window.stackId() < 0
                || window.userId() < 0 || window.packageName() == null
                || window.packageName().isBlank()) return null;
        Identity observed = new Identity(window.userId(), window.packageName());
        Tracked owned = tracked.get(window.stackId());
        if (owned != null) {
            if (!owned.identity.equals(observed)) return null;
            if (!window.normalOnPrimaryDisplay()) {
                tracked.remove(window.stackId());
                return null;
            }
            if (invalid(bounds, orientation)) return null;
            if (orientation != owned.orientation) {
                // Rotation makes MIUI re-lay out the still-open freeform window. Treat the
                // first bounds in the new direction as system-chosen, not a user drag.
                owned.orientation = orientation;
                owned.bounds = bounds;
                owned.systemRepositioned = true;
            } else if (!bounds.equals(owned.bounds)) {
                // Same direction with different bounds is a real user move/resize.
                owned.bounds = bounds;
                owned.systemRepositioned = false;
            }
            return new Position(owned.identity, window.stackId(), orientation, owned.bounds,
                    owned.systemRepositioned);
        }
        if (!window.normalOnPrimaryDisplay()) return null;
        if (invalid(bounds, orientation)) return null;

        List<Long> candidates = new ArrayList<>();
        for (Map.Entry<Long, Pending> entry : pending.entrySet()) {
            Pending attempt = entry.getValue();
            if (attempt.identity().equals(observed)
                    && !attempt.existingStackIds().contains(window.stackId())) {
                candidates.add(entry.getKey());
            }
        }
        if (candidates.size() != 1) return null;
        pending.remove(candidates.get(0));
        tracked.put(window.stackId(), new Tracked(observed, orientation, bounds));
        return new Position(observed, window.stackId(), orientation, bounds, false);
    }

    public boolean onEnded(Window window, long now) {
        expire(now);
        if (window == null || window.displayId() != PRIMARY_DISPLAY || window.stackId() < 0
                || window.userId() < 0 || window.packageName() == null
                || window.packageName().isBlank()) return false;
        Tracked owned = tracked.get(window.stackId());
        if (owned == null || !owned.identity.equals(new Identity(window.userId(), window.packageName()))) {
            return false;
        }
        tracked.remove(window.stackId());
        return true;
    }

    /** Called only after a complete active-window snapshot from the primary display. */
    public void retainActive(Collection<Integer> activeStackIds, long now) {
        expire(now);
        if (activeStackIds == null) return;
        Set<Integer> active = new HashSet<>(activeStackIds);
        tracked.keySet().removeIf(stackId -> !active.contains(stackId));
    }

    public boolean hasPending(long now) {
        expire(now);
        return !pending.isEmpty();
    }

    public boolean hasTracked() {
        return !tracked.isEmpty();
    }

    public boolean isEmpty(long now) {
        expire(now);
        return pending.isEmpty() && tracked.isEmpty();
    }

    public int pendingCount(long now) {
        expire(now);
        return pending.size();
    }

    public int trackedCount() {
        return tracked.size();
    }

    public void clear() {
        pending.clear();
        tracked.clear();
    }

    /**
     * Whether an observed position may be written to the persistent per-orientation slot.
     * Rotation-repositioned bounds seed only a slot that has no saved bounds yet.
     */
    public static boolean shouldPersist(Position position, WindowBounds saved) {
        if (position == null || invalid(position.bounds(), position.orientation())) return false;
        return !position.systemRepositioned() || saved == null;
    }

    private void expire(long now) {
        pending.values().removeIf(attempt ->
                now - attempt.startedAt() > DEFAULT_LAUNCH_TIMEOUT_MS);
    }

    private static boolean invalid(WindowBounds bounds, Orientation orientation) {
        return bounds == null || bounds.isEmpty() || orientation == null;
    }
}
