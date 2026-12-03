package name.monwf.customiuizer.health;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Process;
import android.view.View;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.CompletableFuture;

final class XiaomiStepWidget {
    static final ComponentName PROVIDER = new ComponentName(
            "com.mi.health", "com.mi.health.exercise.widget.StepRingWidgetProvider_2_1");
    private static final int HOST_ID = 197;
    private static final String WIDGET_ID = "widget_id";
    private static XiaomiStepWidget instance;

    private final Context context;
    private final AppWidgetManager manager;
    private final SharedPreferences preferences;
    final AppWidgetHost host;
    private AppWidgetHostView view;
    private int viewId = AppWidgetManager.INVALID_APPWIDGET_ID;

    // Host work runs on the app main thread, using the app's user-approved widget binding.
    static XiaomiStepWidget get(Context context) {
        if (instance == null) instance = new XiaomiStepWidget(context.getApplicationContext());
        return instance;
    }

    private XiaomiStepWidget(Context context) {
        this.context = context;
        manager = AppWidgetManager.getInstance(context);
        preferences = context.getSharedPreferences("authorized_step_widget", Context.MODE_PRIVATE);
        host = new AppWidgetHost(context, HOST_ID);
    }

    AppWidgetProviderInfo available() {
        for (AppWidgetProviderInfo info : manager.getInstalledProvidersForPackage(PROVIDER.getPackageName(), Process.myUserHandle())) {
            if (PROVIDER.equals(info.provider) && info.configure == null) return info;
        }
        return null;
    }

    int widgetId() {
        return preferences.getInt(WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
    }

    AppWidgetProviderInfo attachedInfo(int id) {
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return null;
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(id);
        return info != null && PROVIDER.equals(info.provider) ? info : null;
    }

    boolean bind(int id) {
        if (attachedInfo(id) == null) return false;
        preferences.edit().putInt(WIDGET_ID, id).apply();
        return true;
    }

    void unbind() {
        int id = widgetId();
        preferences.edit().remove(WIDGET_ID).apply();
        host.stopListening();
        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) host.deleteAppWidgetId(id);
        view = null;
        viewId = AppWidgetManager.INVALID_APPWIDGET_ID;
    }

    AppWidgetHostView preview() {
        int id = widgetId();
        AppWidgetProviderInfo info = attachedInfo(id);
        if (info == null) return null;
        if (view == null || viewId != id) {
            view = host.createView(context, id, info);
            viewId = id;
            host.startListening();
        }
        return view;
    }

    private String today() throws PackageManager.NameNotFoundException {
        AppWidgetHostView preview = preview();
        if (preview == null) return null;
        Bundle options = manager.getAppWidgetOptions(widgetId());
        String updated = options.getString("miuiWidgetTimestamp");
        if (updated == null) return null;
        ZoneId zone = ZoneId.systemDefault();
        Instant timestamp = Instant.ofEpochMilli(Long.parseLong(updated));
        if (!timestamp.atZone(zone).toLocalDate().equals(LocalDate.now(zone))) return null;

        Context widgetContext = context.createPackageContext(PROVIDER.getPackageName(), 0);
        int id = widgetContext.getResources().getIdentifier("widgetStepValue", "id", PROVIDER.getPackageName());
        View candidate = preview.findViewById(id);
        if (!(candidate instanceof TextView count) || count.getVisibility() != View.VISIBLE) return null;
        String text = count.getText().toString().trim();
        return text.codePoints().anyMatch(Character::isDigit) ? text : null;
    }

    static CompletableFuture<String> readToday(Context context) {
        var result = new CompletableFuture<String>();
        context.getMainExecutor().execute(() -> {
            try {
                result.complete(get(context).today());
            } catch (RuntimeException | PackageManager.NameNotFoundException error) {
                result.complete(null);
            }
        });
        return result;
    }
}
