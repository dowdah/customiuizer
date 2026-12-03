package name.monwf.customiuizer.health;

import android.app.Activity;
import android.content.Intent;
import android.health.connect.HealthConnectManager;
import android.health.connect.HealthPermissions;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;

import name.monwf.customiuizer.R;

public final class HealthStepsActivity extends Activity {
    private static final int REQUEST_STEPS = 1;
    private static final int REQUEST_BACKGROUND = 2;
    private AlertDialog dialog;
    private int refresh;

    @Override
    protected void onResume() {
        super.onResume();
        showPermissions();
    }

    private void showPermissions() {
        if (isFinishing()) return;
        if (dialog != null) dialog.dismiss();
        boolean canRead = HealthSteps.hasPermission(this, HealthPermissions.READ_STEPS);
        boolean canReadInBackground = HealthSteps.hasPermission(this, HealthPermissions.READ_HEALTH_DATA_IN_BACKGROUND);
        int status = canReadInBackground ? R.string.health_steps_background_granted : R.string.health_steps_background_needed;
        String description = getString(R.string.health_steps_explanation);
        String message = canRead ? description + "\n\n" + getString(status) : description;
        var builder = new AlertDialog.Builder(this)
                .setTitle(R.string.health_steps_title)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, (window, which) -> finish())
                .setOnCancelListener(window -> finish());
        if (getSystemService(HealthConnectManager.class) != null) {
            if (!canRead) {
                builder.setPositiveButton(R.string.health_steps_grant_read, (window, which) ->
                        requestPermissions(new String[]{HealthPermissions.READ_STEPS}, REQUEST_STEPS));
            } else if (!canReadInBackground) {
                builder.setPositiveButton(R.string.health_steps_grant_background, (window, which) ->
                        requestPermissions(new String[]{HealthPermissions.READ_HEALTH_DATA_IN_BACKGROUND}, REQUEST_BACKGROUND));
            }
            builder.setNeutralButton(R.string.health_steps_manage, (window, which) -> {
                Intent manage = new Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS)
                        .putExtra(Intent.EXTRA_PACKAGE_NAME, getPackageName());
                if (manage.resolveActivity(getPackageManager()) != null) startActivity(manage);
                else finish();
            });
        }
        dialog = builder.show();
        int request = ++refresh;
        if (canRead) HealthSteps.readToday(this).whenComplete((steps, error) -> runOnUiThread(() -> {
            if (request != refresh || !dialog.isShowing() || isFinishing()) return;
            String result = error != null ? getString(R.string.health_steps_error)
                    : steps == null ? getString(R.string.health_steps_empty)
                    : getString(R.string.health_steps_value, steps);
            dialog.setMessage(message + "\n\n" + result);
        }));
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQUEST_STEPS || requestCode == REQUEST_BACKGROUND) showPermissions();
    }
}
