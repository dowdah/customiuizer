package name.monwf.customiuizer.subs;

import android.os.Bundle;

import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import java.util.HashMap;
import java.util.Map;

import name.monwf.customiuizer.MainFragment;
import name.monwf.customiuizer.R;
import name.monwf.customiuizer.SubFragment;
import name.monwf.customiuizer.prefs.PreferenceEx;
import name.monwf.customiuizer.utils.AppHelper;
import name.monwf.customiuizer.utils.Helpers;

public class CategorySelector extends SubFragment {

	String cat = null;

	@Override
	public void onCreate(Bundle savedInstanceState) {
		Bundle args = getArguments();
		cat = args.getString("cat");
		if ("pref_key_system".equals(cat)) {
			toolbarMenu = true;
			activeMenus ="systemui";
		}
		else if ("pref_key_launcher".equals(cat)) {
			toolbarMenu = true;
			activeMenus ="launcher";
		}
		else {
			toolbarMenu = false;
		}
		super.onCreate(savedInstanceState);
	}

	@Override
	public void onActivityCreated(Bundle savedInstanceState) {
		super.onActivityCreated(savedInstanceState);

		PreferenceScreen screen = findPreference("pref_key_cat");
		int cnt = screen.getPreferenceCount();
		for (int i = 0; i < cnt; i++) {
			screen.getPreference(i).setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
				@Override
				public boolean onPreferenceClick(Preference preference) {
					if (!(preference instanceof PreferenceEx)) return false;
					Bundle bundle = new Bundle();
					bundle.putString("sub", preference.getKey());
					MainFragment mainFrag = ((MainFragment)getTargetFragment());
					switch (cat) {
						case "pref_key_system":
							openSubFragment(mainFrag.prefSystem, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.system_mods, R.xml.prefs_system);
							break;
						case "pref_key_launcher":
							openSubFragment(mainFrag.prefLauncher, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.launcher_title, R.xml.prefs_launcher);
							break;
						case "pref_key_controls":
							openSubFragment(mainFrag.prefControls, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.controls_mods, R.xml.prefs_controls);
							break;
					}
					return true;
				}
			});
		}
	}

	@Override
	protected void applyCatalogVisibility(boolean experimental) {
		PreferenceScreen screen = findPreference("pref_key_cat");
		if (screen == null) return;
		ensureInitialVisibilityCaptured(screen);
		boolean expChanged = recordCatalogExperimentalState(experimental);
		int targetXml = targetXmlForCategory();
		boolean changed = false;
		Map<Integer, Boolean> subpageCache = new HashMap<>();
		for (int i = 0; i < screen.getPreferenceCount(); i++) {
			Preference pref = screen.getPreference(i);
			if (!(pref instanceof PreferenceEx)) continue;
			String key = pref.getKey();
			boolean targetVisible = key != null
					&& !isInitiallyHidden(key)
					&& targetXml != 0
					&& Helpers.hasVisibleItemInXml(getValidContext(), targetXml, key, experimental, subpageCache);
			if (pref.isVisible() != targetVisible) {
				pref.setVisible(targetVisible);
				changed = true;
			}
		}
		notifyCatalogChanged(expChanged, changed);
	}

	private int targetXmlForCategory() {
		if (cat == null) return 0;
		switch (cat) {
			case "pref_key_system":
				return R.xml.prefs_system;
			case "pref_key_launcher":
				return R.xml.prefs_launcher;
			case "pref_key_controls":
				return R.xml.prefs_controls;
			default:
				return 0;
		}
	}

}