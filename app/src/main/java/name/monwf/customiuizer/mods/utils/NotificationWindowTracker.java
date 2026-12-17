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

    public record Position(Identity identity, int stackId, Orientation orientation, WindowBounds bounds) {}

    private record Pending(Identity identity, Set<Integer> existingStackIds, long startedAt) {}

    private final Map<Long, Pending> pending = new HashMap<>();
    private final Map<Integer, Identity> tracked = new HashMap<>();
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
        Identity owned = tracked.get(window.stackId());
        if (owned != null) {
            if (!owned.equals(observed)) return null;
            if (!window.normalOnPrimaryDisplay()) {
                tracked.remove(window.stackId());
                return null;
            }
            return position(owned, window.stackId(), bounds, orientation);
        }
        if (!window.normalOnPrimaryDisplay()) return null;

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
        tracked.put(window.stackId(), observed);
        return position(observed, window.stackId(), bounds, orientation);
    }

    public boolean onEnded(Window window, long now) {
        expire(now);
        if (window == null || window.displayId() != PRIMARY_DISPLAY || window.stackId() < 0
                || window.userId() < 0 || window.packageName() == null
                || window.packageName().isBlank()) return false;
        Identity owned = tracked.get(window.stackId());
        if (owned == null || !owned.equals(new Identity(window.userId(), window.packageName()))) {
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

    private void expire(long now) {
        pending.values().removeIf(attempt ->
                now - attempt.startedAt() > DEFAULT_LAUNCH_TIMEOUT_MS);
    }

    private static Position position(Identity identity, int stackId, WindowBounds bounds,
                                     Orientation orientation) {
        if (bounds == null || bounds.isEmpty() || orientation == null) return null;
        return new Position(identity, stackId, orientation, bounds);
    }
}
