package name.monwf.customiuizer;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.xmlpull.v1.XmlPullParser;

import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.core.view.MenuItemCompat;
import androidx.preference.CheckBoxPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.recyclerview.widget.RecyclerView;

import name.monwf.customiuizer.prefs.PreferenceEx;
import name.monwf.customiuizer.subs.CategorySelector;
import name.monwf.customiuizer.subs.Controls;
import name.monwf.customiuizer.subs.EuFixer;
import name.monwf.customiuizer.subs.Launcher;
import name.monwf.customiuizer.subs.System;
import name.monwf.customiuizer.subs.Various;
import name.monwf.customiuizer.utils.AppHelper;
import name.monwf.customiuizer.utils.FeatureCatalog;
import name.monwf.customiuizer.utils.Helpers;
import name.monwf.customiuizer.utils.ModData;
import name.monwf.customiuizer.utils.ModSearchAdapter;
import name.monwf.customiuizer.utils.PreferenceSync;
import name.monwf.customiuizer.utils.ScopeHint;

public class MainFragment extends PreferenceFragmentBase {

	private final CategorySelector catSelector = new CategorySelector();
	public System prefSystem = new System();
	public Launcher prefLauncher = new Launcher();
	public Controls prefControls = new Controls();
	public Various prefVarious = new Various();
	public EuFixer prefEuFixer = new EuFixer();
	private Menu mActionMenu;
	private RecyclerView listView = null;
	private ListView resultView = null;
	boolean isSearchFocused = false;
	int inSearchView = 0;
	String lastFilter;
	private int titleRetry;
	private int scopeRenderToken;
	private Map<String, String> xmlTitleCache;
	private String xmlTitleLocale;
	private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
	private static final int[] TITLE_XMLS = {
			R.xml.prefs_main, R.xml.prefs_controls, R.xml.prefs_controls_cat,
			R.xml.prefs_eufixer, R.xml.prefs_launcher, R.xml.prefs_launcher_cat,
			R.xml.prefs_system, R.xml.prefs_system_alarmonlock, R.xml.prefs_system_albumartonlock,
			R.xml.prefs_system_autobrightness, R.xml.prefs_system_batteryindicator,
			R.xml.prefs_system_cat, R.xml.prefs_system_charginginfo,
			R.xml.prefs_system_controlcenter_clock, R.xml.prefs_system_controlcenter_themestyle,
			R.xml.prefs_system_detailednetspeed, R.xml.prefs_system_hideicons,
			R.xml.prefs_system_lockscreenshortcuts, R.xml.prefs_system_noscreenlock,
			R.xml.prefs_system_screenshot, R.xml.prefs_system_secureqs,
			R.xml.prefs_system_statusbar_batterystyle,
			R.xml.prefs_system_statusbar_batterytempandcurrent,
			R.xml.prefs_system_statusbar_clock, R.xml.prefs_system_statusbar_mobilesignal,
			R.xml.prefs_system_statusbar_righticons,
			R.xml.prefs_system_statusbar_showdevicetemperature,
			R.xml.prefs_system_statusbarcontrols, R.xml.prefs_system_visualizer,
			R.xml.prefs_various, R.xml.prefs_various_calluibright,
			R.xml.prefs_various_hiddenfeatures
	};

	private record FeatureTitle(String text, boolean pending) {}

	private final Runnable showUpdateNotification = new Runnable() {
		@Override
		public void run() {
			if (getView() != null) try {
				ImageView alert = getView().findViewById(R.id.update_alert);
				if (alert != null) alert.setVisibility(View.VISIBLE);
			} catch (Throwable e) {}
		}
	};

	private final Runnable hideUpdateNotification = new Runnable() {
		@Override
		public void run() {
			if (getView() != null) try {
				ImageView alert = getView().findViewById(R.id.update_alert);
				if (alert != null) alert.setVisibility(View.GONE);
			} catch (Throwable e) {}
		}
	};

	private boolean isFragmentReady(AppCompatActivity act) {
		return act != null && !act.isFinishing() && MainFragment.this.isAdded();
	}

	@Override
	@SuppressLint("MissingSuperCall")
	public void onCreate(Bundle savedInstanceState) {
		toolbarMenu = true;
		activeMenus = "all";
		super.onCreate(savedInstanceState, R.xml.prefs_main);
		tailLayoutId = R.layout.prefs_main12;
		final AppCompatActivity act = (AppCompatActivity) getActivity();

		// Preventing launch delay
		new Thread(() -> {
			Helpers.getAllMods(act, savedInstanceState != null);
		}).start();

		checkModuleIsActive();
	}

	private void checkModuleIsActive() {
		Handler handler = new Handler(Looper.getMainLooper());
		handler.postDelayed(new Runnable() {
			@Override
			public void run() {
				final AppCompatActivity act = (AppCompatActivity) getActivity();
				if (isFragmentReady(act) && !AppHelper.moduleActive) {
					act.runOnUiThread(new Runnable() {
						public void run() {
							showXposedDialog(act);
						}
					});
				}
			}
		}, 800);
	}

	@Override
	public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
		super.onCreatePreferences(savedInstanceState, rootKey);
		setPreferencesFromResource(R.xml.prefs_main, rootKey);
	}

	@Override
	public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
		super.onCreateOptionsMenu(menu, inflater);
		mActionMenu = menu;
		MenuItem searchMenuItem = mActionMenu.findItem(R.id.search_btn);

		SearchView searchView = (SearchView) MenuItemCompat.getActionView(searchMenuItem);
		MenuItemCompat.setOnActionExpandListener(searchMenuItem, new MenuItemCompat.OnActionExpandListener() {
			@Override
			public boolean onMenuItemActionCollapse(MenuItem searchItem) {
				MenuItem item;
				for (int i = 0; i < mActionMenu.size(); i++) {
					item = mActionMenu.getItem(i);
					item.setVisible(item.getItemId() != R.id.edit_confirm && item.getItemId() != R.id.openinweb);
				}
				return true;
			}

			@Override
			public boolean onMenuItemActionExpand(MenuItem searchItem) {
				MenuItem item = null;
				for (int i = 0; i < mActionMenu.size(); i++) {
					item = mActionMenu.getItem(i);
					item.setVisible(item.getItemId() == R.id.search_btn);
				}
				return true;
			}
		});
		searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
			@Override
			public boolean onQueryTextSubmit(String query) {
				return false;
			}

			@Override
			public boolean onQueryTextChange(String newText) {
				if (newText.length() > 0) {
					inSearchView = 1;
				}
				findMod(newText);
				return false;
			}
		});
		searchView.setOnQueryTextFocusChangeListener(new View.OnFocusChangeListener() {
			@Override
			public void onFocusChange(View v, boolean hasFocus) {
				isSearchFocused = hasFocus;
			}
		});
		if (inSearchView == 2) {
			MenuItemCompat.expandActionView(searchMenuItem);
			searchView.setQuery(lastFilter, false);
			searchView.clearFocus();
		}
	}

	@Override
	protected void fixStubLayout(View view, int postion) {
		if (postion == 2) {
			ViewGroup.LayoutParams lp = view.getLayoutParams();
			lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
			view.setLayoutParams(lp);
		}
	}

	@Override
	public void onActivityCreated(Bundle savedInstanceState) {
		super.onActivityCreated(savedInstanceState);

		ActionBar actionBar = getActionBar();
		actionBar.setTitle(R.string.app_name);

		if (getView() == null) return;

		resultView = getView().findViewById(R.id.custom);
		resultView.setDivider(null);
		resultView.setDividerHeight(0);
		resultView.setAdapter(new ModSearchAdapter(getActivity()));
		resultView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
			@Override
			public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
				inSearchView = 2;
				ModData mod = (ModData)parent.getAdapter().getItem(position);
				openModCat(mod.cat.name(), mod.sub, mod.key);
			}
		});
		resultView.setOnTouchListener(new View.OnTouchListener() {
			@Override
			@SuppressLint("ClickableViewAccessibility")
			public boolean onTouch(View v, MotionEvent event) {
				if (isSearchFocused) {
					isSearchFocused = false;
					Handler handler = new Handler(v.getContext().getMainLooper());
					handler.postDelayed(() -> {
						Helpers.hideKeyboard((AppCompatActivity) getActivity(), getView());
					}, getResources().getInteger(android.R.integer.config_shortAnimTime));
					resultView.requestFocus();
				}
				return false;
			}
		});

		listView = getListView();
		final Activity act = getActivity();

//		PreferenceEx warning = findPreference("pref_key_warning");
//		if (warning != null) {
//			getPreferenceScreen().removePreference(warning);
//		}

		findPreference("pref_key_miuizer_launchericon").setOnPreferenceChangeListener(new CheckBoxPreference.OnPreferenceChangeListener() {
			@Override
			public boolean onPreferenceChange(Preference preference, Object newValue) {
				PackageManager pm = act.getPackageManager();
				if ((Boolean)newValue)
					pm.setComponentEnabledSetting(new ComponentName(act, GateWayLauncher.class), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
				else
					pm.setComponentEnabledSetting(new ComponentName(act, GateWayLauncher.class), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
				return true;
			}
		});

		Preference showUnverified = findPreference(FeatureCatalog.SHOW_UNVERIFIED_KEY);
		if (showUnverified != null) {
			updateShowUnverifiedSummary(Helpers.isExperimentalFromContext(getValidContext()));
			showUnverified.setOnPreferenceChangeListener((preference, newValue) -> {
				boolean enabled = Boolean.TRUE.equals(newValue);
				updateShowUnverifiedSummary(enabled);
				applyCatalogVisibility(enabled);
				Helpers.getAllMods(requireContext(), true, enabled);
				View view = getView();
				if (view != null) {
					view.post(() -> {
						PreferenceSync sync = preferenceSync();
						if (sync != null) sync.refreshScope();
					});
				}
				return true;
			});
		}

		findPreference("pref_key_github").setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
			@Override
			public boolean onPreferenceClick(Preference pref) {
				Configuration config = act.getResources().getConfiguration();
				String lang = config.getLocales().get(0).getLanguage();
				if ("zh".equals(lang)) {
					Helpers.openURL(act, "https://github.com/MonwF/customiuizer/blob/main/README_zh.md");
				}
				else if ("ja".equals(lang)) {
					Helpers.openURL(act, "https://github.com/MonwF/customiuizer/blob/main/README_jp.md");
				}
				else if ("pt".equals(lang)) {
					Helpers.openURL(act, "https://github.com/MonwF/customiuizer/blob/main/README_pt-BR.md");
				}
				else {
					Helpers.openURL(act, "https://github.com/MonwF/customiuizer");
				}
				return true;
			}
		});

		Configuration config = act.getResources().getConfiguration();
		if (config.getLocales().get(0).getCountry().equals("CN")) {
			PreferenceEx releasesEntry = findPreference("pref_key_releases");
			releasesEntry.setVisible(true);
			String releasesUrl = "https://rz3kv5wa4g.jiandaoyun.com/dash/650e43a383027ec3225083e9";
			releasesEntry.setLongPressListener(new View.OnLongClickListener() {
				@Override
				public boolean onLongClick(View v) {
					Helpers.copyToClipboard(getValidContext(), releasesUrl);
					Toast.makeText(getValidContext(), "链接已复制", Toast.LENGTH_SHORT).show();
					return true;
				}
			});
			releasesEntry.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
				@Override
				public boolean onPreferenceClick(Preference pref) {
					openWebPage(releasesUrl);
					return true;
				}
			});

//			PreferenceEx contactEntry = findPreference("pref_key_contact");
//			contactEntry.setVisible(true);
//			contactEntry.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
//				@Override
//				public boolean onPreferenceClick(Preference pref) {
//					Intent schemeIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("coolmarket://u/217384"))
//						.setPackage("com.coolapk.market");
//					startActivity(schemeIntent);
//					return true;
//				}
//			});
		}
		PreferenceEx donateEntry = findPreference("pref_key_donate");
		donateEntry.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
			@Override
			public boolean onPreferenceClick(Preference pref) {
				if (!config.getLocales().get(0).getCountry().equals("CN")) {
					Helpers.openURL(act, "https://www.paypal.com/paypalme/tpsxj");
				}
				else {
					openSubFragment(new SubFragment(), null, AppHelper.SettingsType.Edit, AppHelper.ActionBarType.HomeUp, pref.getTitle().toString(), R.layout.fragment_donate);
				}
				return true;
			}
		});
	}

	@Override
	public void onResume() {
		super.onResume();
		updateShowUnverifiedSummary(Helpers.isExperimentalFromContext(getValidContext()));
	}

	private void updateShowUnverifiedSummary(boolean experimental) {
		Preference showUnverified = findPreference(FeatureCatalog.SHOW_UNVERIFIED_KEY);
		if (showUnverified == null) return;
		if (experimental) {
			showUnverified.setSummary(R.string.miuizer_show_unverified_on_summ);
			return;
		}
		Map<String, ?> stored = AppHelper.appPrefs != null ? AppHelper.appPrefs.getAll() : Map.of();
		int pausedCount = FeatureCatalog.countPausedLegacyKeys(stored);
		if (pausedCount > 0) {
			showUnverified.setSummary(getString(R.string.miuizer_show_unverified_summ)
					+ "\n" + getString(R.string.miuizer_paused_legacy_summary, pausedCount));
		} else {
			showUnverified.setSummary(R.string.miuizer_show_unverified_summ);
		}
	}

	@Override
	protected void onScopeStateChanged() {
		scopeRenderToken++;
		titleRetry = 0;
		renderHomeScopeStatus();
	}

	private void renderHomeScopeStatus() {
		Preference status = findPreference(ScopeHint.HOME_STATUS_KEY);
		if (status == null) return;
		status.setSummary(buildHomeScopeSummary());
	}

	private String buildHomeScopeSummary() {
		PreferenceSync.ScopeState state = currentScopeState();
		if (isScopeStale() || state == null) return getString(R.string.scope_checking);
		if (!state.known()) return getString(R.string.scope_unavailable);
		Map<String, Set<String>> missing = state.missing();
		Set<String> unresolved = state.unresolved();
		if (missing.isEmpty() && unresolved.isEmpty()) {
			return getString(R.string.scope_checked_ok);
		}
		String separator = getString(R.string.scope_list_separator);
		Map<String, String> titles = featureTitles();
		boolean titlesPending = false;
		StringBuilder out = new StringBuilder();
		if (!missing.isEmpty()) {
			List<ScopeHint.PackageMissing> groups = ScopeHint.groupMissing(missing);
			List<String> counts = new ArrayList<>(groups.size());
			for (ScopeHint.PackageMissing group : groups) {
				counts.add(getString(R.string.scope_package_count,
						scopePackageLabel(group.packageName()), group.count()));
			}
			if (!counts.isEmpty()) {
				out.append(getString(R.string.scope_missing_header,
						ScopeHint.joinDistinct(counts, separator)));
				for (ScopeHint.PackageMissing group : groups) {
					List<String> names = new ArrayList<>(group.keys().size());
					for (String key : group.keys()) {
						FeatureTitle title = featureTitle(key, titles);
						if (title.pending()) titlesPending = true;
						names.add(title.text());
					}
					out.append('\n').append(getString(R.string.scope_missing_group,
							scopePackageLabel(group.packageName()),
							ScopeHint.joinDistinct(names, separator)));
				}
			}
		}
		if (!unresolved.isEmpty()) {
			List<String> names = new ArrayList<>(unresolved.size());
			for (String key : unresolved) {
				FeatureTitle title = featureTitle(key, titles);
				if (title.pending()) titlesPending = true;
				names.add(title.text());
			}
			if (out.length() > 0) out.append('\n');
			out.append(getString(R.string.scope_pending,
					ScopeHint.joinDistinct(names, separator)));
		}
		if (out.length() == 0) out.append(getString(R.string.scope_checked_ok));
		if (titlesPending) scheduleTitleRetry();
		return out.toString();
	}

	private Map<String, String> featureTitles() {
		Map<String, String> titles = new HashMap<>();
		try {
			for (ModData mod : new ArrayList<>(Helpers.allModsList)) {
				if (mod != null && mod.key != null && mod.title != null) {
					titles.put(mod.key, mod.title);
				}
			}
		} catch (RuntimeException ignored) {
		}
		return titles;
	}

	private FeatureTitle featureTitle(String key, Map<String, String> titles) {
		String title = titles.get(key);
		if (title != null) return new FeatureTitle(title, false);
		CharSequence current = titleOf(key);
		if (current != null) return new FeatureTitle(current.toString(), false);
		title = xmlTitles().get(key);
		if (title != null) return new FeatureTitle(title, false);
		if (key.endsWith("_action")) {
			String rowKey = key.substring(0, key.length() - "_action".length());
			title = titles.get(rowKey);
			if (title != null) return new FeatureTitle(title, false);
			current = titleOf(rowKey);
			if (current != null) return new FeatureTitle(current.toString(), false);
			title = xmlTitles().get(rowKey);
			if (title != null) return new FeatureTitle(title, false);
		}
		String fallback = key.startsWith("pref_key_") ? key.substring("pref_key_".length()) : key;
		return new FeatureTitle(fallback, true);
	}

	private Map<String, String> xmlTitles() {
		Resources res = getResources();
		String locale = res.getConfiguration().getLocales().toLanguageTags();
		if (xmlTitleCache != null && locale.equals(xmlTitleLocale)) return xmlTitleCache;
		Map<String, String> titles = new LinkedHashMap<>();
		for (int xmlRes : TITLE_XMLS) {
			try (XmlResourceParser xml = res.getXml(xmlRes)) {
				int event;
				while ((event = xml.next()) != XmlPullParser.END_DOCUMENT) {
					if (event != XmlPullParser.START_TAG) continue;
					String key = xml.getAttributeValue(ANDROID_NS, "key");
					String titleAttr = xml.getAttributeValue(ANDROID_NS, "title");
					if (key == null || titleAttr == null) continue;
					String title = resolveXmlTitle(res, titleAttr);
					if (title != null && !title.isEmpty()) titles.putIfAbsent(key, title);
				}
			} catch (Exception | LinkageError ignored) {
			}
		}
		xmlTitleCache = titles;
		xmlTitleLocale = locale;
		return titles;
	}

	private static String resolveXmlTitle(Resources res, String raw) {
		if (raw == null || raw.isEmpty()) return null;
		if (raw.charAt(0) != '@') return raw;
		try {
			int titleResId = Integer.parseInt(raw.substring(1));
			return titleResId <= 0 ? null : res.getString(titleResId);
		} catch (RuntimeException ignored) {
			return null;
		}
	}

	private CharSequence titleOf(String key) {
		Preference pref = findPreference(key);
		if (pref == null) return null;
		CharSequence title = pref.getTitle();
		return title == null || title.length() == 0 ? null : title;
	}

	private void scheduleTitleRetry() {
		View view = getView();
		if (view == null || titleRetry >= 20) return;
		int token = scopeRenderToken;
		titleRetry++;
		view.postDelayed(() -> {
			if (token == scopeRenderToken && getView() == view) renderHomeScopeStatus();
		}, 100);
	}

	void findMod(String filter) {
		if (inSearchView == 2) return;
		lastFilter = filter;
		resultView.setVisibility(filter.equals("") ? View.GONE : View.VISIBLE);
		listView.setEnabled(filter.equals(""));
		ListAdapter adapter = resultView.getAdapter();
		if (adapter == null) return;
		((ModSearchAdapter)resultView.getAdapter()).getFilter().filter(filter);
	}

	private boolean openModCat(String cat, String sub, String mod) {
		Bundle bundle = new Bundle();
		bundle.putString("cat", cat);
		if (sub != null) {
			bundle.putString("sub", sub);
		}
		bundle.putString("mod", mod);
		catSelector.setTargetFragment(this, 0);
		switch (cat) {
			case "pref_key_system":
				if (sub == null)
					openSubFragment(catSelector, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.system_mods, R.xml.prefs_system_cat);
				else
					openSubFragment(prefSystem, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.system_mods, R.xml.prefs_system);
				return false;
			case "pref_key_launcher":
				if (sub == null)
					openSubFragment(catSelector, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.launcher_title, R.xml.prefs_launcher_cat);
				else
					openSubFragment(prefLauncher, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.launcher_title, R.xml.prefs_launcher);
				return true;
			case "pref_key_controls":
				if (sub == null)
					openSubFragment(catSelector, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.controls_mods, R.xml.prefs_controls_cat);
				else
					openSubFragment(prefControls, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.controls_mods, R.xml.prefs_controls);
				return false;
			case "pref_key_various":
				openSubFragment(prefVarious, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.various_mods, R.xml.prefs_various);
				return false;
			case "pref_key_eufixer":
				openSubFragment(prefEuFixer, bundle, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.eufixer_mods, R.xml.prefs_eufixer);
				return false;
			default:
				return false;
		}
	}

	@Override
	public boolean onPreferenceTreeClick(Preference preference) {
		if (preference != null) {
			PreferenceCategory modsCat = findPreference("prefs_cat");
			if (modsCat.findPreference(preference.getKey()) != null && openModCat(preference.getKey(), null, null)) {
				return true;
			}
		}
		return super.onPreferenceTreeClick(preference);
	}
}
