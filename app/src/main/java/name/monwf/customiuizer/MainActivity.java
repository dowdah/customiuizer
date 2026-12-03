package name.monwf.customiuizer;

import android.Manifest;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.widget.Toast;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;


import name.monwf.customiuizer.utils.AppHelper;
import name.monwf.customiuizer.utils.Helpers;

public class MainActivity extends AppCompatActivity {

    MainFragment mainFrag = null;

    @Override
    protected void attachBaseContext(Context base) {
        try {
            super.attachBaseContext(AppHelper.getLocaleContext(base));
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        var sync = ((MainApplication) getApplication()).preferenceSync();
        TextView syncStatus = findViewById(R.id.preference_sync_status);
        sync.status().observe(this, state -> syncStatus.setText(switch (state) {
            case DISCONNECTED -> R.string.pref_sync_disconnected;
            case PENDING -> R.string.pref_sync_pending;
            case RETRYING -> R.string.pref_sync_retry;
            case SYNCED -> R.string.pref_sync_complete;
        }));
        syncStatus.setOnClickListener(view -> sync.requestSync());

        Toolbar myToolbar = findViewById(R.id.mainActionBar);
        setSupportActionBar(myToolbar);
        if (savedInstanceState != null) {
            mainFrag = (MainFragment) getSupportFragmentManager().getFragment(savedInstanceState, "mainFrag");
        }
        else if (mainFrag == null) {
            mainFrag = new MainFragment();
            getSupportFragmentManager().beginTransaction().setReorderingAllowed(true).replace(R.id.fragment_container, mainFrag).commit();
        }

    }

    public void navToSubFragment(Fragment fragment, Bundle args, AppHelper.SettingsType settingsType, AppHelper.ActionBarType abType, int titleResId, int contentResId) {
        navToSubFragment(fragment, args, settingsType, abType, getResources().getString(titleResId), contentResId);
    }

    public void navToSubFragment(Fragment fragment, Bundle args, AppHelper.SettingsType settingsType, AppHelper.ActionBarType abType, String title, int contentResId) {
        Fragment currentFragment = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (currentFragment != null && currentFragment instanceof PreferenceFragmentBase) {
            ((PreferenceFragmentBase) currentFragment).openSubFragment(fragment, args, settingsType, abType, title, contentResId);
        }
    }

    @Override
    public void onSaveInstanceState(Bundle savedInstanceState) {
        getSupportFragmentManager().putFragment(savedInstanceState, "mainFrag", mainFrag);
        super.onSaveInstanceState(savedInstanceState);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
            if (fragment == null) {
                finish();
                return true;
            }
            if (fragment instanceof MainFragment) {
                finish();
            }
            else {
                ((SubFragment)fragment).finish();
            }
            return true;
        }
        else if (item.getItemId() == R.id.resetsettings) {
            showResetSettingsDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showResetSettingsDialog() {
        AlertDialog.Builder alert = new AlertDialog.Builder(this);
        alert.setTitle(R.string.reset_settings);
        alert.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int whichButton) {
                AppHelper.appPrefs.edit().clear().commit();
                AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                builder.setTitle(R.string.reset_settings_done);
                builder.setCancelable(true);
                builder.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int whichButton){
                        int pid = android.os.Process.myPid();
                        android.os.Process.killProcess(pid);
                    }
                });
                builder.show();
            }
        });
        alert.setNegativeButton(android.R.string.cancel, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int whichButton) {}
        });
        alert.show();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (grantResults.length == 0) {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults);
            return;
        }

        switch (requestCode) {
            case Helpers.REQUEST_PERMISSIONS_WIFI:
                if (grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                    if (shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION))
                        Toast.makeText(this, R.string.permission_scan, Toast.LENGTH_LONG).show();
                    else
                        Toast.makeText(this, R.string.permission_permanent, Toast.LENGTH_LONG).show();
                }
                break;
            case Helpers.REQUEST_PERMISSIONS_BLUETOOTH:
                if (grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                    if (shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT))
                        Toast.makeText(this, R.string.permission_scan, Toast.LENGTH_LONG).show();
                    else
                        Toast.makeText(this, R.string.permission_permanent, Toast.LENGTH_LONG).show();
                }
                break;
            case Helpers.REQUEST_PERMISSIONS_REPORT:
                Toast.makeText(this, ":(", Toast.LENGTH_SHORT).show();
                break;
            default:
                super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        }
    }
}