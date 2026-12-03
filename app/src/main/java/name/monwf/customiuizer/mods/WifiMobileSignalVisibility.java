package name.monwf.customiuizer.mods;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;

import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;

import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

final class WifiMobileSignalVisibility {
    private static final String MOBILE_VIEW =
            "com.android.systemui.statusbar.pipeline.mobile.ui.view.ModernStatusBarMobileView";

    private final boolean wifiOnly;
    private final Set<Network> wifiNetworks = new HashSet<>();
    private final Set<Binding> attached = new HashSet<>();
    private final WeakHashMap<View, WeakReference<Binding>> bindings = new WeakHashMap<>();
    private boolean monitoring;
    private boolean reportedBinding;

    private WifiMobileSignalVisibility(boolean wifiOnly) {
        this.wifiOnly = wifiOnly;
    }

    static boolean install(ClassLoader loader, boolean wifiOnly) {
        Class<?> mobileView = XposedHelpers.findClassIfExists(MOBILE_VIEW, loader);
        if (mobileView == null) return false;
        WifiMobileSignalVisibility visibility = new WifiMobileSignalVisibility(wifiOnly);
        return ModuleHelper.hookAllMethodsSilently(mobileView, "constructAndBind", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (param.getArgsCount() != 5 || !(param.getResult() instanceof View view)) return;
                Object nativeBinding = ModuleHelper.getObjectFieldSilently(view, "binding");
                if (nativeBinding == null || nativeBinding == ModuleHelper.NOT_EXIST_SYMBOL) return;
                visibility.bind(view, nativeBinding);
            }
        });
    }

    private void bind(View view, Object nativeBinding) {
        WeakReference<Binding> reference = bindings.get(view);
        Binding binding = reference == null ? null : reference.get();
        if (binding == null) {
            binding = new Binding(view, nativeBinding);
            bindings.put(view, new WeakReference<>(binding));
            view.addOnAttachStateChangeListener(binding);
            if (view.isAttachedToWindow()) binding.onViewAttachedToWindow(view);
        } else {
            binding.nativeBinding = nativeBinding;
            binding.refresh();
        }
        if (!reportedBinding) {
            reportedBinding = true;
            XposedHelpers.log("Nuwa mobile signal view bound");
        }
    }

    private void monitorWifi(Context context) {
        if (monitoring || !wifiOnly) return;
        ConnectivityManager manager = context.getSystemService(ConnectivityManager.class);
        if (manager == null) return;
        try {
            manager.registerNetworkCallback(
                    new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),
                    new ConnectivityManager.NetworkCallback() {
                        @Override
                        public void onAvailable(Network network) {
                            if (wifiNetworks.add(network) && wifiNetworks.size() == 1) refreshAttached();
                        }

                        @Override
                        public void onLost(Network network) {
                            if (wifiNetworks.remove(network) && wifiNetworks.isEmpty()) refreshAttached();
                        }
                    }, new Handler(Looper.getMainLooper()));
            monitoring = true;
        } catch (RuntimeException e) {
            monitoring = true;
            XposedHelpers.log("Wi-Fi signal visibility callback unavailable", e);
        }
    }

    private void refreshAttached() {
        XposedHelpers.log("Nuwa mobile signal effective Wi-Fi state: " + !wifiNetworks.isEmpty()
                + ", attached views: " + attached.size());
        for (Binding binding : Set.copyOf(attached)) binding.refresh();
    }

    private final class Binding implements View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
        private final View view;
        private Object nativeBinding;
        private ViewTreeObserver observer;
        private boolean suppressed;

        private Binding(View view, Object nativeBinding) {
            this.view = view;
            this.nativeBinding = nativeBinding;
        }

        @Override
        public void onViewAttachedToWindow(View attachedView) {
            attached.add(this);
            observer = view.getViewTreeObserver();
            observer.addOnPreDrawListener(this);
            monitorWifi(view.getContext());
            refresh();
        }

        @Override
        public void onViewDetachedFromWindow(View detachedView) {
            attached.remove(this);
            if (observer != null && observer.isAlive()) observer.removeOnPreDrawListener(this);
            observer = null;
        }

        @Override
        public boolean onPreDraw() {
            refresh();
            return true;
        }

        private void refresh() {
            boolean hide = !wifiOnly || !wifiNetworks.isEmpty();
            if (hide) {
                suppressed = true;
                if (view.getVisibility() != View.GONE) view.setVisibility(View.GONE);
            } else if (suppressed) {
                suppressed = false;
                Object visible = XposedHelpers.callMethod(nativeBinding, "getShouldIconBeVisible");
                view.setVisibility(Boolean.TRUE.equals(visible) ? View.VISIBLE : View.GONE);
            }
        }
    }
}
