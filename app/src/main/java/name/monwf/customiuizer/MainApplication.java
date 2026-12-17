package name.monwf.customiuizer;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

import name.monwf.customiuizer.utils.AppHelper;
import name.monwf.customiuizer.utils.Helpers;
import name.monwf.customiuizer.utils.PreferenceSync;


public class MainApplication extends Application {
	private PreferenceSync preferenceSync;

	public synchronized PreferenceSync preferenceSync() {
		if (preferenceSync == null) preferenceSync = new PreferenceSync(AppHelper.appPrefs, this);
		return preferenceSync;
	}

	@Override
	protected void attachBaseContext(Context base) {
		Helpers.withinAppContext = true;
		SharedPreferences sp = AppHelper.getSharedPrefs(base, false);
		AppHelper.appPrefs = sp;
		String locale = sp.getString("pref_key_miuizer_locale", "auto");
		if (!"auto".equals(locale) && !"1".equals(locale)) Locale.setDefault(Locale.forLanguageTag(locale));
		super.attachBaseContext(base);
	}
}
