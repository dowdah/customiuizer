package name.monwf.customiuizer.mods.utils;

import java.util.Objects;

/** Binds a native option lookup to the notification starter call on the same thread. */
public final class NotificationLaunchScope<T> {
    private final ThreadLocal<Request<T>> current = new ThreadLocal<>();

    private record Request<T>(String packageName, T value) {}

    @FunctionalInterface
    public interface Launch {
        Object run() throws Throwable;
    }

    public Object duringLaunch(String packageName, T value, Launch launch) throws Throwable {
        Request<T> previous = current.get();
        current.set(new Request<>(packageName, value));
        try {
            return launch.run();
        } finally {
            if (previous == null) current.remove();
            else current.set(previous);
        }
    }

    public T take(String packageName) {
        Request<T> request = current.get();
        if (request == null || !Objects.equals(packageName, request.packageName())) return null;
        current.remove();
        return request.value();
    }
}
