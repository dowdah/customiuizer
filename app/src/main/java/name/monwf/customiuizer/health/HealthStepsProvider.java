package name.monwf.customiuizer.health;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.health.connect.HealthPermissions;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import name.monwf.customiuizer.BuildConfig;
import name.monwf.customiuizer.R;

public final class HealthStepsProvider extends ContentProvider {
    public static final Uri URI = Uri.parse("content://" + BuildConfig.APPLICATION_ID + ".provider.healthsteps");
    public static final String TODAY = "today";
    public static final String STEPS = "steps";
    public static final String STATUS = "status";
    public static final String SOURCE = "source";
    public static final String WIDGET = "widget";
    private static final String SYSTEM_UI = "com.android.systemui";
    private static final String STATUS_BAR_PERMISSION = "android.permission.STATUS_BAR_SERVICE";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String argument, Bundle extras) {
        Context context = requireContext();
        if (Binder.getCallingUid() != Process.SYSTEM_UID || !SYSTEM_UI.equals(getCallingPackage())) {
            throw new SecurityException("Only SystemUI can read the step display");
        }
        context.enforceCallingPermission(STATUS_BAR_PERMISSION, null);
        Bundle result = new Bundle();
        if (!TODAY.equals(method)) return result;
        readHealthConnect(context, result);
        if (!result.containsKey(STEPS)) {
            try {
                String steps = XiaomiStepWidget.readToday(context).get(2, TimeUnit.SECONDS);
                if (steps != null) {
                    result.putString(STEPS, steps);
                    result.putString(SOURCE, WIDGET);
                }
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException | TimeoutException ignored) {
                // Leave the native carrier text in place until a later refresh.
            }
        }
        return result;
    }

    private void readHealthConnect(Context context, Bundle result) {
        if (!HealthSteps.hasPermission(context, HealthPermissions.READ_STEPS)
                || !HealthSteps.hasPermission(context, HealthPermissions.READ_HEALTH_DATA_IN_BACKGROUND)) {
            result.putString(STATUS, "read permission unavailable");
            return;
        }
        try {
            // Health Connect authorizes this app on a worker outside the incoming Binder call.
            Long steps = CompletableFuture.completedFuture(context)
                    .thenComposeAsync(HealthSteps::readToday)
                    .get(4, TimeUnit.SECONDS);
            if (steps != null && HealthSteps.hasPermission(context, HealthPermissions.READ_STEPS)
                    && HealthSteps.hasPermission(context, HealthPermissions.READ_HEALTH_DATA_IN_BACKGROUND)) {
                result.putString(STEPS, context.getString(R.string.health_steps_value, steps));
            } else {
                result.putString(STATUS, "no Xiaomi Health records");
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException ignored) {
            result.putString(STATUS, "query failed");
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }
}
