package name.monwf.customiuizer.subs;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.StringRes;

import name.monwf.customiuizer.R;

final class EuFixerSmartCards {
    private static final String SUPPORTED_BUILD = "OS3.0.312.0.WMBCNXM";
    private static final String EU_EXTENSION = "eu.xiaomi.ext";
    private static final String NFC = "com.android.nfc";
    private static final String SMART_CARD = "com.miui.tsmclient";
    private static final String WEB_COMPONENT = "com.miui.nextpay";
    private static final String WALLET = "com.mipay.wallet";

    record Status(@StringRes int message, Intent walletIntent) {
        Status(@StringRes int message) {
            this(message, null);
        }
    }

    private EuFixerSmartCards() {
    }

    static Status check(PackageManager packages) {
        if (!"nuwa".equals(Build.DEVICE)
                || !SUPPORTED_BUILD.equals(Build.VERSION.INCREMENTAL)
                || !isSystemApp(enabledPackage(packages, EU_EXTENSION))) {
            return new Status(R.string.eufixer_smart_cards_unsupported);
        }

        PackageInfo smartCard = enabledPackage(packages, SMART_CARD);
        PackageInfo webComponent = enabledPackage(packages, WEB_COMPONENT);
        if (smartCard == null || webComponent == null) {
            return new Status(R.string.eufixer_smart_cards_components_missing);
        }

        PackageInfo nfc = enabledPackage(packages, NFC);
        if (!isSystemApp(smartCard) || !isSystemApp(nfc)
                || !"android.uid.nfc".equals(smartCard.sharedUserId)
                || smartCard.applicationInfo.uid != nfc.applicationInfo.uid) {
            return new Status(R.string.eufixer_smart_cards_system_identity_missing);
        }

        if (!isSystemApp(webComponent)
                || packages.checkSignatures(SMART_CARD, WEB_COMPONENT) != PackageManager.SIGNATURE_MATCH) {
            return new Status(R.string.eufixer_smart_cards_web_component_unverified);
        }

        if (enabledPackage(packages, WALLET) == null) {
            return new Status(R.string.eufixer_smart_cards_wallet_missing);
        }
        if (packages.checkSignatures(SMART_CARD, WALLET) != PackageManager.SIGNATURE_MATCH) {
            return new Status(R.string.eufixer_smart_cards_wallet_unverified);
        }

        Intent walletIntent = packages.getLaunchIntentForPackage(WALLET);
        if (walletIntent == null || packages.resolveActivity(walletIntent, 0) == null) {
            return new Status(R.string.eufixer_smart_cards_wallet_unavailable);
        }
        return new Status(R.string.eufixer_smart_cards_ready, walletIntent);
    }

    private static PackageInfo enabledPackage(PackageManager packages, String name) {
        try {
            PackageInfo info = packages.getPackageInfo(name, 0);
            return info.applicationInfo != null && info.applicationInfo.enabled ? info : null;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private static boolean isSystemApp(PackageInfo info) {
        return info != null
                && (info.applicationInfo.flags
                & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
    }
}
