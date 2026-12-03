package io.github.libxposed.service;

import android.content.SharedPreferences;
import android.os.RemoteException;

/** Opens a Binder snapshot without the per-group client cache in service 101.0.0. */
public final class FreshRemotePreferences {
    private FreshRemotePreferences() {}

    public static SharedPreferences open(XposedService service, String group) {
        try {
            return RemotePreferences.newInstance(service, group);
        } catch (RemoteException e) {
            throw new IllegalStateException("Unable to read LSPosed preferences", e);
        }
    }
}
