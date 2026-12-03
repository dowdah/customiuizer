package name.monwf.customiuizer.health;

import android.content.Context;
import android.content.pm.PackageManager;
import android.health.connect.AggregateRecordsRequest;
import android.health.connect.AggregateRecordsResponse;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.HealthPermissions;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.DataOrigin;
import android.health.connect.datatypes.StepsRecord;
import android.os.OutcomeReceiver;

import java.time.ZonedDateTime;
import java.util.concurrent.CompletableFuture;

final class HealthSteps {
    private static final String XIAOMI_HEALTH = "com.mi.health";

    static boolean hasPermission(Context context, String permission) {
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    static CompletableFuture<Long> readToday(Context context) {
        CompletableFuture<Long> result = new CompletableFuture<>();
        HealthConnectManager manager = context.getSystemService(HealthConnectManager.class);
        if (manager == null || !hasPermission(context, HealthPermissions.READ_STEPS)) {
            result.complete(null);
            return result;
        }
        ZonedDateTime now = ZonedDateTime.now();
        var range = new TimeInstantRangeFilter.Builder()
                .setStartTime(now.toLocalDate().atStartOfDay(now.getZone()).toInstant())
                .setEndTime(now.toInstant())
                .build();
        var request = new AggregateRecordsRequest.Builder<Long>(range)
                .addAggregationType(StepsRecord.STEPS_COUNT_TOTAL)
                .addDataOriginsFilter(new DataOrigin.Builder().setPackageName(XIAOMI_HEALTH).build())
                .build();

        try {
            manager.aggregate(request, Runnable::run, new OutcomeReceiver<AggregateRecordsResponse<Long>, HealthConnectException>() {
                @Override
                public void onResult(AggregateRecordsResponse<Long> response) {
                    result.complete(response.get(StepsRecord.STEPS_COUNT_TOTAL));
                }

                @Override
                public void onError(HealthConnectException error) {
                    result.completeExceptionally(error);
                }
            });
        } catch (RuntimeException error) {
            result.completeExceptionally(error);
        }
        return result;
    }

    private HealthSteps() {}
}
