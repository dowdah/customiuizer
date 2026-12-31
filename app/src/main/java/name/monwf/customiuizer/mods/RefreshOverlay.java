package name.monwf.customiuizer.mods;

import android.os.Build;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

/** Same overlay control as this ROM's ShowRefreshRatePreferenceController. Never changes display mode. */
final class RefreshOverlay {
    private static final int SHOW_REFRESH_RATE = 1034;
    private static final int QUERY = 2;
    private RefreshOverlay() {}

    private static Boolean request(int value) {
        // Do not assume a private transaction number on a different firmware.
        if (Build.VERSION.SDK_INT != 36 || !"nuwa".equals(Build.DEVICE)
                || !"OS3.0.312.0.WMBCNXM".equals(Build.VERSION.INCREMENTAL)) return null;
        Parcel data = Parcel.obtain();
        Parcel reply = value == QUERY ? Parcel.obtain() : null;
        try {
            Class<?> services = Class.forName("android.os.ServiceManager");
            IBinder sf = (IBinder) XposedHelpers.callStaticMethod(services, "getService", "SurfaceFlinger");
            if (sf == null || !sf.isBinderAlive()) return null;
            data.writeInterfaceToken("android.ui.ISurfaceComposer");
            data.writeInt(value);
            if (!sf.transact(SHOW_REFRESH_RATE, data, reply, 0)) return null;
            if (reply == null) return true;
            if (reply.dataAvail() != Integer.BYTES) return null;
            int result = reply.readInt();
            if (result != 0 && result != 1) return null;
            return result == 1;
        } catch (RemoteException | ClassNotFoundException | RuntimeException | LinkageError ignored) {
            return null;
        } finally {
            if (reply != null) reply.recycle();
            data.recycle();
        }
    }

    static Boolean read() { return request(QUERY); }

    static void toggle() {
        Boolean current = read();
        if (current != null) request(current ? 0 : 1);
    }
}
