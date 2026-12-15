package name.monwf.customiuizer.subs;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import name.monwf.customiuizer.R;
import name.monwf.customiuizer.SubFragment;
import name.monwf.customiuizer.mods.eufixer.XmsfChinaPushHook;

public class EuFixer extends SubFragment {

    private Preference smartCardsStatusPref;
    private Preference xmsfStatusPref;

    @Override
    public void onActivityCreated(Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        smartCardsStatusPref = findPreference("pref_key_eufixer_ui_smartcards_status");
        if (smartCardsStatusPref != null) {
            smartCardsStatusPref.setOnPreferenceClickListener(pref -> {
                openWallet();
                return true;
            });
        }

        xmsfStatusPref = findPreference("pref_key_eufixer_ui_xmsf_status");

        bindClick("pref_key_eufixer_ui_restart_weather", this::restartWeatherApp);
        bindClick("pref_key_eufixer_ui_restart_assistant", this::restartAssistantApp);
        bindClick("pref_key_eufixer_ui_apply_sg_locale", this::applySingaporeLocale);
        bindClick("pref_key_eufixer_ui_restart_settings", this::restartSettingsApp);
        bindClick("pref_key_eufixer_ui_reset_xmsf", this::confirmAndResetXmsfPush);
        bindClick("pref_key_eufixer_ui_clean_mipush", this::scanAndCleanClientMipush);
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshSmartCardsStatus();
        refreshXmsfStatus();
    }

    private void bindClick(String key, Runnable action) {
        Preference pref = findPreference(key);
        if (pref != null) {
            pref.setOnPreferenceClickListener(p -> {
                action.run();
                return true;
            });
        }
    }

    private Activity activeActivity() {
        Activity act = getActivity();
        if (act == null || act.isFinishing() || !isAdded()) {
            return null;
        }
        return act;
    }

    private EuFixerSmartCards.Status refreshSmartCardsStatus() {
        Activity act = activeActivity();
        if (act == null || smartCardsStatusPref == null) {
            return null;
        }
        EuFixerSmartCards.Status status = EuFixerSmartCards.check(act.getPackageManager());
        smartCardsStatusPref.setSummary(status.message());
        smartCardsStatusPref.setEnabled(status.walletIntent() != null);
        return status;
    }

    private void refreshXmsfStatus() {
        Activity act = activeActivity();
        if (act == null || xmsfStatusPref == null) {
            return;
        }
        try {
            PackageInfo info = act.getPackageManager().getPackageInfo(XmsfChinaPushHook.TARGET_PACKAGE, 0);
            long versionCode = info.getLongVersionCode();
            String versionName = info.versionName != null ? info.versionName : "";
            if (XmsfChinaPushHook.isSupportedXmsfVersion(versionCode)) {
                xmsfStatusPref.setSummary(getString(R.string.eufixer_xmsf_status_supported, versionName, versionCode));
            } else {
                xmsfStatusPref.setSummary(getString(R.string.eufixer_xmsf_status_unsupported, versionName, versionCode));
            }
        } catch (PackageManager.NameNotFoundException e) {
            xmsfStatusPref.setSummary(R.string.eufixer_xmsf_status_missing);
        }
    }

    private void openWallet() {
        Activity act = activeActivity();
        if (act == null) {
            return;
        }
        EuFixerSmartCards.Status status = refreshSmartCardsStatus();
        if (status == null || status.walletIntent() == null) {
            return;
        }
        try {
            startActivity(status.walletIntent());
        } catch (ActivityNotFoundException | SecurityException e) {
            refreshSmartCardsStatus();
            Toast.makeText(act, R.string.eufixer_smart_cards_wallet_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    private void restartWeatherApp() {
        new Thread(() -> {
            Activity act = activeActivity();
            if (act == null) return;
            try {
                Process process = Runtime.getRuntime().exec(new String[]{
                    "su", "-c", "am force-stop com.miui.weather2 && am start -n com.miui.weather2/.ActivityWeatherMain"
                });
                process.waitFor();
            } catch (Exception e) {
                try {
                    Intent launchIntent = act.getPackageManager().getLaunchIntentForPackage("com.miui.weather2");
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        act.startActivity(launchIntent);
                    }
                } catch (Exception ignored) {
                }
            }
            Activity uiAct = activeActivity();
            if (uiAct != null) {
                uiAct.runOnUiThread(() -> Toast.makeText(uiAct, R.string.eufixer_toast_weather_restarted, Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void restartAssistantApp() {
        new Thread(() -> {
            try {
                Process process = Runtime.getRuntime().exec(new String[]{
                    "su", "-c", "am force-stop com.miui.personalassistant"
                });
                process.waitFor();
            } catch (Exception ignored) {
            }
            Activity act = activeActivity();
            if (act != null) {
                act.runOnUiThread(() -> Toast.makeText(act, R.string.eufixer_toast_assistant_restarted, Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void applySingaporeLocale() {
        new Thread(() -> {
            boolean applied = false;
            try {
                Class<?> lp = Class.forName("com.android.internal.app.LocalePicker");
                Method updateLocale = lp.getMethod("updateLocale", Locale.class);
                updateLocale.invoke(null, Locale.forLanguageTag("zh-Hans-SG"));
                applied = true;
            } catch (Throwable t) {
                try {
                    String[] cmd = new String[]{
                        "su", "-c",
                        "settings put system system_locales zh-Hans-SG; "
                            + "setprop persist.sys.locale zh-Hans-SG; "
                            + "am force-stop com.android.settings"
                    };
                    Process p = Runtime.getRuntime().exec(cmd);
                    applied = p.waitFor() == 0;
                } catch (Throwable ignored) {
                }
            }
            final boolean success = applied;
            Activity act = activeActivity();
            if (act != null) {
                act.runOnUiThread(() -> Toast.makeText(
                    act,
                    success ? R.string.eufixer_toast_sg_locale_applied : R.string.eufixer_toast_sg_locale_failed,
                    Toast.LENGTH_SHORT
                ).show());
            }
        }).start();
    }

    private void restartSettingsApp() {
        new Thread(() -> {
            try {
                Process process = Runtime.getRuntime().exec(new String[]{
                    "su", "-c", "am force-stop com.android.settings"
                });
                process.waitFor();
            } catch (Exception ignored) {
            }
            Activity act = activeActivity();
            if (act != null) {
                act.runOnUiThread(() -> Toast.makeText(act, R.string.eufixer_toast_settings_restarted, Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void confirmAndResetXmsfPush() {
        Activity act = activeActivity();
        if (act == null) return;
        new AlertDialog.Builder(act)
            .setTitle(R.string.eufixer_dialog_reset_xmsf_title)
            .setMessage(R.string.eufixer_dialog_reset_xmsf_message)
            .setPositiveButton(android.R.string.ok, (d, which) -> resetXmsfPush())
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    private void resetXmsfPush() {
        new Thread(() -> {
            String script = "am force-stop com.xiaomi.xmsf; "
                + "rm -f /data/user/0/com.xiaomi.xmsf/shared_prefs/mipush_account.xml "
                + "/data/user/0/com.xiaomi.xmsf/shared_prefs/pref_registered_pkg_names.xml "
                + "/data/user/0/com.xiaomi.xmsf/shared_prefs/mipush_apps_scrt.xml "
                + "/data/user/0/com.xiaomi.xmsf/files/host_fallbacks "
                + "/data/user/0/com.xiaomi.xmsf/files/mipush_region "
                + "/data/user/0/com.xiaomi.xmsf/files/mipush_region.lock "
                + "/data/user/0/com.xiaomi.xmsf/files/mipush_country_code "
                + "/data/user/0/com.xiaomi.xmsf/files/mipush_country_code.lock; "
                + "am start-service com.xiaomi.xmsf/com.xiaomi.push.service.XMPushService || true";
            boolean ok = runRootShell(script, null);
            Activity act = activeActivity();
            if (act != null) {
                act.runOnUiThread(() -> Toast.makeText(
                    act,
                    ok ? R.string.eufixer_toast_xmsf_reset_done : R.string.eufixer_toast_xmsf_reset_failed,
                    Toast.LENGTH_SHORT
                ).show());
            }
        }).start();
    }

    private void scanAndCleanClientMipush() {
        new Thread(() -> {
            String scanScript = "for f in /data/user/0/*/shared_prefs/mipush.xml; do "
                + "[ -f \"$f\" ] || continue; "
                + "d=${f%/shared_prefs/mipush.xml}; p=${d##*/}; "
                + "[ \"$p\" = \"com.xiaomi.xmsf\" ] && continue; "
                + "if grep -qE '<string name=\"appRegion\">(Singapore|Europe|Russia|India)</string>' \"$f\"; then "
                + "echo \"$p\"; "
                + "elif [ \"$p\" = \"com.chaoxing.mobile\" ] && ! grep -q '\"com.chaoxing.mobile\"' /data/user/0/com.xiaomi.xmsf/shared_prefs/pref_registered_pkg_names.xml 2>/dev/null; then "
                + "echo \"$p\"; "
                + "fi; done";
            List<String> lines = new ArrayList<>();
            boolean ok = runRootShell(scanScript, lines);
            List<String> targets = new ArrayList<>();
            for (String line : lines) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty() && trimmed.matches("[a-zA-Z0-9._]+")) {
                    targets.add(trimmed);
                }
            }
            Activity act = activeActivity();
            if (act == null) return;
            act.runOnUiThread(() -> {
                Activity uiAct = activeActivity();
                if (uiAct == null) return;
                if (!ok) {
                    Toast.makeText(uiAct, R.string.eufixer_toast_xmsf_reset_failed, Toast.LENGTH_SHORT).show();
                    return;
                }
                if (targets.isEmpty()) {
                    new AlertDialog.Builder(uiAct)
                        .setTitle(R.string.eufixer_btn_clean_client_mipush)
                        .setMessage(R.string.eufixer_dialog_clean_clients_empty)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
                    return;
                }
                new AlertDialog.Builder(uiAct)
                    .setTitle(R.string.eufixer_dialog_clean_clients_title)
                    .setMessage(TextUtils.join("\n", targets))
                    .setPositiveButton(android.R.string.ok, (d, which) -> cleanClientMipush(targets))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
            });
        }).start();
    }

    private void cleanClientMipush(List<String> packages) {
        new Thread(() -> {
            StringBuilder cmd = new StringBuilder();
            int count = 0;
            for (String pkg : packages) {
                if (!pkg.matches("[a-zA-Z0-9._]+")) {
                    continue;
                }
                cmd.append("am force-stop ").append(pkg).append("; ");
                cmd.append("rm -f /data/user/0/").append(pkg).append("/shared_prefs/mipush.xml ")
                    .append("/data/user/0/").append(pkg).append("/shared_prefs/mipush_extra.xml ")
                    .append("/data/user/0/").append(pkg).append("/shared_prefs/mipush_oc_normal.xml; ");
                count++;
            }
            boolean ok = count > 0 && runRootShell(cmd.toString(), null);
            final int cleanedCount = count;
            Activity act = activeActivity();
            if (act != null) {
                act.runOnUiThread(() -> {
                    if (ok) {
                        Toast.makeText(act, getString(R.string.eufixer_toast_clients_cleaned, cleanedCount), Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(act, R.string.eufixer_toast_xmsf_reset_failed, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }).start();
    }

    private boolean runRootShell(String script, List<String> stdoutLines) {
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"su", "-c", script});
            if (stdoutLines != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stdoutLines.add(line);
                    }
                }
            }
            return process.waitFor() == 0;
        } catch (Exception ignored) {
            return false;
        }
    }
}
