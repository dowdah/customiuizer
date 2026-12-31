package name.monwf.customiuizer;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewStub;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.recyclerview.widget.RecyclerView;

import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import name.monwf.customiuizer.mods.GlobalActions;
import name.monwf.customiuizer.subs.WebPage;
import name.monwf.customiuizer.utils.AppHelper;
import name.monwf.customiuizer.utils.FeatureCatalog;
import name.monwf.customiuizer.utils.Helpers;
import name.monwf.customiuizer.utils.PreferenceBackup;
import name.monwf.customiuizer.utils.PreferenceSync;
import name.monwf.customiuizer.utils.ScopeAudit;
import name.monwf.customiuizer.utils.ScopeHint;

public class PreferenceFragmentBase extends PreferenceFragmentCompat {

    private Context actContext = null;
    protected boolean toolbarMenu = false;
    protected int animDur = 350;
    protected String activeMenus = "";
    private PreferenceSync.ScopeState scopeState;
    private boolean scopeStale = true;
    private long scopeGeneration = -1;
    private SharedPreferences scopePreferences;
    private static final int SCOPE_HINT_TAG_KEY = R.id.scope_summary_binding;
    private static final int EXPERIMENTAL_BADGE_TAG_KEY = R.id.scope_summary_binding;
    private final Set<String> initiallyHiddenKeys = new HashSet<>();
    private boolean initialVisibilityCaptured = false;
    private boolean catalogStateInitialized = false;
    private boolean lastCatalogExperimental = false;
    private final SharedPreferences.OnSharedPreferenceChangeListener scopePreferenceListener =
            (preferences, key) -> onScopeInputsChanged();

    public static final int PICK_BACKFILE = 11;
    public static final int SAVE_BACKFILE = 12;
    protected boolean isCustomActionBar = false;
    protected int headLayoutId = 0;
    protected int tailLayoutId = 0;
    protected String pageUrl;
    protected HashMap<Integer, String> mapKeys = new HashMap<Integer, String>() {{
        put(R.id.search_btn, "search");
        put(R.id.restartlauncher, "launcher");
        put(R.id.restartsystemui, "systemui");
        put(R.id.restartsecuritycenter, "securitycenter");
        put(R.id.edit_confirm, "edit");
        put(R.id.softreboot, "reboot");
        put(R.id.backuprestore, "settings");
        put(R.id.resetsettings, "reset");
        put(R.id.about, "about");
        put(R.id.openinweb, "openinweb");
    }};

    protected ActionBar getActionBar() {
        AppCompatActivity act = (AppCompatActivity) getActivity();
        return act.getSupportActionBar();
    }

    private static final class ScopeSummaryBinding {
        final TextView view;
        final CharSequence baseText;
        final int visibility;
        final int maxLines;

        ScopeSummaryBinding(TextView view, CharSequence baseText, int visibility, int maxLines) {
            this.view = view;
            this.baseText = baseText;
            this.visibility = visibility;
            this.maxLines = maxLines;
        }
    }

    private static final class TitleBadgeBinding {
        final CharSequence baseText;

        TitleBadgeBinding(CharSequence baseText) {
            this.baseText = baseText;
        }
    }

    private final class ScopeHintAdapter extends PreferenceGroupAdapter {
        ScopeHintAdapter(PreferenceScreen preferenceScreen) {
            super(preferenceScreen);
        }

        @Override
        public void onBindViewHolder(PreferenceViewHolder holder, int position) {
            clearScopeSummary(holder.itemView);
            clearExperimentalBadge(holder.itemView);
            super.onBindViewHolder(holder, position);
            Preference item = getItem(position);
            decorateExperimentalBadge(holder.itemView, item);
            decorateScopeHint(holder.itemView, item);
        }

        @Override
        public void onViewRecycled(PreferenceViewHolder holder) {
            clearScopeSummary(holder.itemView);
            clearExperimentalBadge(holder.itemView);
            super.onViewRecycled(holder);
        }
    }

    @Override
    protected RecyclerView.Adapter<?> onCreateAdapter(PreferenceScreen preferenceScreen) {
        return new ScopeHintAdapter(preferenceScreen);
    }

    private static void clearScopeSummary(View itemView) {
        Object tag = itemView.getTag(SCOPE_HINT_TAG_KEY);
        if (!(tag instanceof ScopeSummaryBinding binding)) return;
        binding.view.setText(binding.baseText);
        binding.view.setMaxLines(binding.maxLines);
        binding.view.setVisibility(binding.visibility);
        itemView.setTag(SCOPE_HINT_TAG_KEY, null);
    }

    private void decorateScopeHint(View itemView, Preference preference) {
        if (preference == null) return;
        String key = preference.getKey();
        if (key == null || key.isEmpty() || ScopeHint.HOME_STATUS_KEY.equals(key)) return;
        PreferenceSync.ScopeState state = scopeState;
        Map<String, Object> effective = state == null ? Map.of() : state.effectivePreferences();
        String ime = state == null ? null : state.ime();
        Set<String> packages = ScopeAudit.packagesFor(key, effective, ime);
        String pendingIme = switch (ScopeAudit.inputHint(key, ime)) {
            case GBOARD -> getString(R.string.scope_gboard_pending);
            case SUPPORTED -> getString(R.string.scope_ime_pending);
            case NONE -> "";
        };
        String hint = ScopeHint.targetHint(packages, this::scopePackageLabel, pendingIme,
                getString(R.string.scope_required_prefix),
                getString(R.string.scope_list_separator),
                getString(R.string.scope_target_separator),
                getString(R.string.scope_restart_app),
                getString(R.string.scope_restart_system));
        if (TextUtils.isEmpty(hint)) return;
        TextView summary = itemView.findViewById(android.R.id.summary);
        if (summary == null) return;
        CharSequence base = summary.getVisibility() == View.VISIBLE ? summary.getText() : "";
        ScopeSummaryBinding binding = new ScopeSummaryBinding(
                summary, base, summary.getVisibility(), summary.getMaxLines());
        summary.setText(ScopeHint.appendHint(base, hint));
        summary.setMaxLines(Integer.MAX_VALUE);
        summary.setVisibility(View.VISIBLE);
        itemView.setTag(SCOPE_HINT_TAG_KEY, binding);
    }

    protected final String scopePackageLabel(String packageName) {
        if (packageName == null) return "";
        int labelRes = switch (packageName) {
            case ScopeAudit.SYSTEM -> R.string.scope_package_system;
            case ScopeAudit.SYSTEMUI -> R.string.scope_package_systemui;
            case ScopeAudit.SECURITY_CENTER -> R.string.scope_package_securitycenter;
            case ScopeAudit.PACKAGE_INSTALLER -> R.string.scope_package_packageinstaller;
            case ScopeAudit.HOME -> R.string.scope_package_home;
            case ScopeAudit.MI_WALLPAPER -> R.string.scope_package_miwallpaper;
            case ScopeAudit.SCREENSHOT -> R.string.scope_package_screenshot;
            case ScopeAudit.SETTINGS -> R.string.scope_package_settings;
            case ScopeAudit.IN_CALL_UI -> R.string.scope_package_incallui;
            case ScopeAudit.POWER_KEEPER -> R.string.scope_package_powerkeeper;
            default -> 0;
        };
        if (labelRes != 0) return getString(labelRes);
        CharSequence label = Helpers.getAppName(getValidContext(), packageName);
        return label == null || label.length() == 0 ? packageName : label.toString();
    }

    private static void clearExperimentalBadge(View itemView) {
        TextView title = itemView.findViewById(android.R.id.title);
        if (title == null) return;
        Object tag = title.getTag(EXPERIMENTAL_BADGE_TAG_KEY);
        if (!(tag instanceof TitleBadgeBinding binding)) return;
        title.setText(binding.baseText);
        title.setTag(EXPERIMENTAL_BADGE_TAG_KEY, null);
    }

    private void decorateExperimentalBadge(View itemView, Preference preference) {
        if (preference == null || preference instanceof PreferenceCategory) return;
        String key = preference.getKey();
        if (key == null || key.isEmpty()) return;
        boolean experimental = catalogStateInitialized
                ? lastCatalogExperimental
                : Helpers.isExperimentalFromContext(getValidContext());
        if (!FeatureCatalog.needsExperimentalBadge(key, experimental)) return;
        TextView title = itemView.findViewById(android.R.id.title);
        if (title == null) return;
        CharSequence base = title.getText();
        if (base == null) return;
        SpannableStringBuilder badged = new SpannableStringBuilder(base);
        badged.append(' ').append(getString(R.string.miuizer_experimental_tag));
        title.setTag(EXPERIMENTAL_BADGE_TAG_KEY, new TitleBadgeBinding(base));
        title.setText(badged);
    }

    protected final void ensureInitialVisibilityCaptured(PreferenceGroup root) {
        if (initialVisibilityCaptured || root == null) return;
        captureInitialVisibility(root);
        initialVisibilityCaptured = true;
    }

    private void captureInitialVisibility(PreferenceGroup group) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference child = group.getPreference(i);
            String key = child.getKey();
            if (key != null && !child.isVisible()) {
                initiallyHiddenKeys.add(key);
            }
            if (child instanceof PreferenceGroup childGroup) {
                captureInitialVisibility(childGroup);
            }
        }
    }

    protected final boolean isInitiallyHidden(String key) {
        return key != null && initiallyHiddenKeys.contains(key);
    }

    protected final boolean recordCatalogExperimentalState(boolean experimental) {
        boolean expChanged = !catalogStateInitialized || lastCatalogExperimental != experimental;
        lastCatalogExperimental = experimental;
        catalogStateInitialized = true;
        return expChanged;
    }

    protected final void notifyCatalogChanged(boolean expChanged, boolean visibilityChanged) {
        if (!expChanged && !visibilityChanged) return;
        RecyclerView listView = getListView();
        if (listView == null) return;
        RecyclerView.Adapter<?> adapter = listView.getAdapter();
        if (adapter == null) return;
        if (listView.isComputingLayout()) {
            listView.post(adapter::notifyDataSetChanged);
        } else {
            adapter.notifyDataSetChanged();
        }
    }

    protected final void applyCatalogVisibility() {
        applyCatalogVisibility(Helpers.isExperimentalFromContext(getValidContext()));
    }

    protected void applyCatalogVisibility(boolean experimental) {
        PreferenceScreen screen = getPreferenceScreen();
        if (screen == null) return;
        ensureInitialVisibilityCaptured(screen);
        boolean expChanged = recordCatalogExperimentalState(experimental);
        boolean[] changedOut = new boolean[]{false};
        Map<Integer, Boolean> subpageCache = new HashMap<>();
        applyGroupVisibility(screen, experimental, subpageCache, changedOut);
        notifyCatalogChanged(expChanged, changedOut[0]);
    }

    private boolean applyGroupVisibility(PreferenceGroup group, boolean experimental,
                                         Map<Integer, Boolean> subpageCache, boolean[] changedOut) {
        Context context = getValidContext();
        boolean sectionHasVisible = false;
        boolean groupHasVisible = false;
        for (int i = group.getPreferenceCount() - 1; i >= 0; i--) {
            Preference child = group.getPreference(i);
            if (child instanceof PreferenceCategory category) {
                if (category.getPreferenceCount() > 0) {
                    boolean childHasVisible = applyGroupVisibility(category, experimental, subpageCache, changedOut);
                    boolean hiddenInitially = isInitiallyHidden(category.getKey());
                    boolean targetVisible = !hiddenInitially && childHasVisible;
                    if (category.isVisible() != targetVisible) {
                        category.setVisible(targetVisible);
                        changedOut[0] = true;
                    }
                    if (targetVisible) {
                        groupHasVisible = true;
                    }
                    sectionHasVisible = false;
                } else {
                    boolean hiddenInitially = isInitiallyHidden(category.getKey());
                    boolean targetVisible = !hiddenInitially && sectionHasVisible;
                    if (category.isVisible() != targetVisible) {
                        category.setVisible(targetVisible);
                        changedOut[0] = true;
                    }
                    sectionHasVisible = false;
                }
            } else {
                String key = child.getKey();
                boolean hiddenInitially = isInitiallyHidden(key);
                boolean targetVisible;
                if (hiddenInitially) {
                    targetVisible = false;
                } else if (key != null && Helpers.SUBPAGE_XML_BY_KEY.containsKey(key)) {
                    Integer subXml = Helpers.SUBPAGE_XML_BY_KEY.get(key);
                    targetVisible = subXml != null && Helpers.hasVisibleItemInXml(context, subXml, null, experimental, subpageCache);
                } else if (key != null) {
                    targetVisible = FeatureCatalog.isVisible(key, experimental);
                } else {
                    targetVisible = true;
                }
                if (child.isVisible() != targetVisible) {
                    child.setVisible(targetVisible);
                    changedOut[0] = true;
                }
                if (targetVisible) {
                    sectionHasVisible = true;
                    groupHasVisible = true;
                }
            }
        }
        return groupHasVisible;
    }

    private void onScopeInputsChanged() {
        if (getView() == null) return;
        boolean exp = Helpers.isExperimentalFromContext(getValidContext());
        if (catalogStateInitialized && exp != lastCatalogExperimental) {
            applyCatalogVisibility(exp);
        }
        scopeStale = true;
        refreshScopeDependentViews();
        PreferenceSync sync = preferenceSync();
        if (sync != null) sync.refreshScope();
    }

    private void refreshScopeDependentViews() {
        RecyclerView listView = getListView();
        if (listView != null) {
            RecyclerView.Adapter<?> adapter = listView.getAdapter();
            if (adapter != null) adapter.notifyDataSetChanged();
        }
        onScopeStateChanged();
    }

    protected void onScopeStateChanged() {}

    protected final PreferenceSync.ScopeState currentScopeState() {
        return scopeState;
    }

    protected final boolean isScopeStale() {
        return scopeStale;
    }

    protected PreferenceSync preferenceSync() {
        Activity activity = getActivity();
        if (activity != null && activity.getApplication() instanceof MainApplication) {
            return ((MainApplication) activity.getApplication()).preferenceSync();
        }
        return null;
    }
    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        if (toolbarMenu) {
            inflater.inflate(R.menu.menu_mods, menu);
        }
        if (isCustomActionBar) {
            MenuItem item;
            for (int i = 0; i < menu.size(); i++) {
                item = menu.getItem(i);
                item.setVisible(item.getItemId() == R.id.edit_confirm);
            }
        }
        else {
            MenuItem item;
            for (int i = 0; i < menu.size(); i++) {
                item = menu.getItem(i);
                int menuId = item.getItemId();
                String menuKey = mapKeys.get(menuId);
                if (activeMenus.equals("all") && (menuId == R.id.edit_confirm || menuId == R.id.openinweb)) {
                    item.setVisible(false);
                }
                else if (activeMenus.equals("all")) {
                    item.setVisible(true);
                }
                else if (menuKey != null && activeMenus.contains(menuKey)) {
                    item.setVisible(true);
                }
                else {
                    item.setVisible(false);
                }
            }
        }
    }

    public void confirmEdit() {}

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        initialVisibilityCaptured = false;
        initiallyHiddenKeys.clear();
        catalogStateInitialized = false;
        getPreferenceManager().setSharedPreferencesName(AppHelper.prefsName);
        getPreferenceManager().setSharedPreferencesMode(Context.MODE_PRIVATE);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        Intent actionIntent;
        int itemId = item.getItemId();
        if (itemId == R.id.edit_confirm) {
            confirmEdit();
            return true;
        } else if (itemId == R.id.restartlauncher) {
            if (!AppHelper.moduleActive) {
                showXposedDialog((AppCompatActivity) getActivity());
                return true;
            }
            actionIntent = new Intent(GlobalActions.ACTION_PREFIX + "RestartLauncher");
            actionIntent.setPackage("com.android.systemui");
            getValidContext().sendBroadcast(actionIntent);
            return true;
        } else if (itemId == R.id.restartsystemui) {
            if (!AppHelper.moduleActive) {
                showXposedDialog((AppCompatActivity) getActivity());
                return true;
            }
            actionIntent = new Intent(GlobalActions.ACTION_PREFIX + "RestartSystemUI");
            actionIntent.setPackage("com.android.systemui");
            getValidContext().sendBroadcast(actionIntent);
            return true;
        } else if (itemId == R.id.restartsecuritycenter) {
            actionIntent = new Intent(GlobalActions.ACTION_PREFIX + "RestartSecurityCenter");
            actionIntent.setPackage("com.android.systemui");
            getValidContext().sendBroadcast(actionIntent);
            return true;
        } else if (itemId == R.id.backuprestore) {
            showBackupRestoreDialog();
            return true;
        } else if (itemId == R.id.openinweb) {
            Helpers.openURL(getValidContext(), pageUrl);
            return true;
        } else if (itemId == R.id.softreboot) {
            if (!AppHelper.moduleActive) {
                showXposedDialog((AppCompatActivity) getActivity());
                return true;
            }
            AlertDialog.Builder alert = new AlertDialog.Builder(getValidContext());
            alert.setTitle(R.string.soft_reboot);
            alert.setMessage(R.string.soft_reboot_ask);
            alert.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int whichButton) {
                    Intent intent = new Intent(GlobalActions.ACTION_PREFIX + "FastReboot");
                    intent.setPackage("com.android.systemui");
                    getValidContext().sendBroadcast(intent);
                }
            });
            alert.setNegativeButton(android.R.string.cancel, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int whichButton) {
                }
            });
            alert.show();
            return true;
        } else if (itemId == R.id.about) {
            openSubFragment(new AboutFragment(), null, AppHelper.SettingsType.Preference, AppHelper.ActionBarType.HomeUp, R.string.app_about, R.xml.prefs_about);
            return true;
        }
        return false;
    }

    public void showXposedDialog(AppCompatActivity act) {
        AlertDialog.Builder builder = new AlertDialog.Builder(act);
        builder.setTitle(R.string.warning);
        builder.setMessage(R.string.module_not_active);
        builder.setCancelable(true);
        builder.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int whichButton){}
        });
        AlertDialog dlg = builder.create();
        dlg.show();
    }

    public void showBackupRestoreDialog() {
        final AppCompatActivity act = (AppCompatActivity) getActivity();

        AlertDialog.Builder alert = new AlertDialog.Builder(act);
        alert.setTitle(R.string.backup_restore);
        alert.setMessage(R.string.backup_restore_choose);
        alert.setPositiveButton(R.string.do_restore, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int whichButton) {
                restoreSettings(act);
            }
        });
        alert.setNegativeButton(R.string.do_backup, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int whichButton) {
                backupSettings(act);
            }
        });
        alert.show();
    }

    private void initFragment() {
        setHasOptionsMenu(toolbarMenu);
        ActionBar actionBar = getActionBar();

        boolean showBack;
        if (this instanceof MainFragment) {
            AppCompatActivity act = (AppCompatActivity) getActivity();
            showBack = act.getIntent().getBooleanExtra("from.settings", false);
        } else showBack = true;

        actionBar.setDisplayHomeAsUpEnabled(showBack);
    }

    @SuppressLint("WorldReadableFiles")
    public void onCreate(Bundle savedInstanceState, int pref_defaults) {
        super.onCreate(savedInstanceState);
        try {
            PreferenceManager.setDefaultValues(getValidContext(), pref_defaults, false);
        } catch (Throwable throwable) {
            throwable.printStackTrace();
        }
    }

    protected void fixStubLayout(View view, int postion) {

    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (headLayoutId > 0) {
            ViewStub vs = view.findViewById(R.id.head_stub);
            vs.setLayoutResource(headLayoutId);
            View renderView = vs.inflate();
            fixStubLayout(renderView, 1);
        }
        if (tailLayoutId > 0) {
            ViewStub vs = view.findViewById(R.id.tail_stub);
            vs.setLayoutResource(tailLayoutId);
            View renderView = vs.inflate();
            fixStubLayout(renderView, 2);
        }
        initFragment();
        PreferenceSync sync = preferenceSync();
        if (sync != null) {
            sync.scopeState().observe(getViewLifecycleOwner(), state -> {
                long incoming = state.snapshot().generation();
                if (!ScopeHint.accept(scopeGeneration, incoming)) return;
                scopeGeneration = incoming;
                scopeState = state;
                scopeStale = false;
                refreshScopeDependentViews();
            });
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        applyCatalogVisibility();
        scopePreferences = AppHelper.appPrefs;
        if (scopePreferences != null) {
            scopePreferences.registerOnSharedPreferenceChangeListener(scopePreferenceListener);
        }
    }

    @Override
    public void onStop() {
        if (scopePreferences != null) {
            scopePreferences.unregisterOnSharedPreferenceChangeListener(scopePreferenceListener);
            scopePreferences = null;
        }
        super.onStop();
    }

    @Override
    public void onResume() {
        super.onResume();
        applyCatalogVisibility();
        scopeStale = true;
        refreshScopeDependentViews();
        PreferenceSync sync = preferenceSync();
        if (sync != null) sync.refreshScope();
    }

    public void openWebPage(String url) {
        Bundle args = new Bundle();
        args.putString("pageUrl", url);
        openSubFragment(new WebPage(), args, AppHelper.SettingsType.Edit, AppHelper.ActionBarType.HomeUp, "", R.layout.fragment_webpage);
    }

    public void openSubFragment(Fragment fragment, Bundle args, AppHelper.SettingsType settingsType, AppHelper.ActionBarType abType, int titleResId, int contentResId) {
        openSubFragment(fragment, args, settingsType, abType, getResources().getString(titleResId), contentResId);
    }

    public void openSubFragment(Fragment fragment, Bundle args, AppHelper.SettingsType settingsType, AppHelper.ActionBarType abType, String title, int contentResId) {
        if (args == null) args = new Bundle();
        args.putInt("settingsType", settingsType.ordinal());
        args.putInt("abType", abType.ordinal());
        args.putString("titleResId", title);
        args.putInt("contentResId", contentResId);
        float order = 100.0f;
        try {
            if (getView() != null) order = getView().getTranslationZ();
        } catch (Throwable t) {}
        args.putFloat("order", order);
        if (fragment.getArguments() == null) {
            fragment.setArguments(args);
        } else {
            fragment.getArguments().clear();
            fragment.getArguments().putAll(args);
        }
        getParentFragmentManager().beginTransaction().setReorderingAllowed(true)
            .setCustomAnimations(R.animator.fragment_open_enter, R.animator.fragment_open_exit, R.animator.fragment_close_enter, R.animator.fragment_close_exit)
            .replace(R.id.fragment_container, fragment).addToBackStack(null).commitAllowingStateLoss();
        getParentFragmentManager().executePendingTransactions();
    }

    /*
    @Override
    public Animator onCreateAnimator(int transit, boolean enter, final int nextAnim) {
        if (nextAnim == 0) return null;
        Configuration config = getResources().getConfiguration();
        float density = getResources().getDisplayMetrics().density;
        final float scrWidth = config.screenWidthDp * density;

        final View top = getView();
        if (top == null) return null;
        final View content = getListView();
        //ValueAnimator.setFrameDelay(17);
        ValueAnimator valAnimator = new ValueAnimator();
        valAnimator.setDuration(animDur);
        valAnimator.setFloatValues(0.0f, 1.0f);
        valAnimator.setInterpolator(new DecelerateInterpolator(2.5f));

        if (nextAnim == R.animator.fragment_open_enter || nextAnim == R.animator.fragment_open_exit)
            valAnimator.addListener(new Animator.AnimatorListener() {
                @Override
                public void onAnimationStart(Animator animation) {
//				Log.e("animation", "start on: " + PreferenceFragmentBase.this.getClass().getCanonicalName());
                    isAnimating = true;
                }

                @Override
                public void onAnimationEnd(Animator animation) {
//				Log.e("animation", "end on: " + PreferenceFragmentBase.this.getClass().getCanonicalName());
                    isAnimating = false;
                }

                @Override
                public void onAnimationCancel(Animator animation) {}

                @Override
                public void onAnimationRepeat(Animator animation) {}
            }); else isAnimating = false;

        valAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                if (content == null) return;
                float val = (float)animation.getAnimatedValue();
                if (nextAnim == R.animator.fragment_open_enter) {
                    top.setX(scrWidth * (1.0f - val));
                    content.setAlpha(0.6f + val * 0.4f);
                } else if (nextAnim == R.animator.fragment_open_exit) {
                    top.setX(-scrWidth / 4.0f * val);
                    top.setAlpha(1.0f - val * 0.4f);
                } else if (nextAnim == R.animator.fragment_close_enter) {
                    top.setX(-scrWidth / 4.0f * (1.0f - val));
                    top.setAlpha(0.6f + val * 0.4f);
                } else if (nextAnim == R.animator.fragment_close_exit) {
                    top.setX(scrWidth * val);
                    content.setAlpha(1.0f - val * 0.4f);
                }
            }
        });

        return valAnimator;
    }
     */

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        this.actContext = context;
    }

    @Override
    public void onDetach() {
        super.onDetach();
        this.actContext = null;
    }

    public Context getValidContext() {
        if (actContext != null) return actContext;
        return getActivity() == null ? getContext() : getActivity().getApplicationContext();
    }

    public void backupSettings(AppCompatActivity act) {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_TITLE, "pengeek_backup_" + new SimpleDateFormat("MMddHHmmss").format(new java.util.Date()));
        startActivityForResult(intent, SAVE_BACKFILE);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode,
                                 Intent resultData) {
        if (requestCode == MainFragment.PICK_BACKFILE
            && resultCode == Activity.RESULT_OK) {
            Uri uri;
            if (resultData != null) {
                uri = resultData.getData();
                doRestoreSettings(uri);
            }
        }
        else if (requestCode == MainFragment.SAVE_BACKFILE
            && resultCode == Activity.RESULT_OK) {
            try (OutputStream output = getValidContext().getContentResolver().openOutputStream(resultData.getData())) {
                PreferenceBackup.write(output, AppHelper.appPrefs.getAll());

                AlertDialog.Builder alert = new AlertDialog.Builder(getValidContext());
                alert.setTitle(R.string.do_backup);
                alert.setMessage(R.string.backup_ok);
                alert.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int whichButton) {}
                });
                alert.show();
            } catch (Throwable e) {
                e.printStackTrace();
                AlertDialog.Builder alert = new AlertDialog.Builder(getValidContext());
                alert.setTitle(R.string.warning);
                alert.setMessage(getString(R.string.storage_cannot_backup) + "\n" + e.getMessage());
                alert.setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int whichButton) {}
                });
                alert.show();
            }
        }
    }

    public void restoreSettings(final AppCompatActivity act) {
        if (!Helpers.checkStorageReadable(act)) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_BACKFILE);
    }

    public void doRestoreSettings(Uri uri) {
        final AppCompatActivity activity = (AppCompatActivity) getActivity();
        if (activity == null) return;
        try (InputStream input = activity.getContentResolver().openInputStream(uri)) {
            var plan = PreferenceBackup.read(activity, input, AppHelper.appPrefs.getAll());
            StringBuilder preview = new StringBuilder(activity.getString(
                    R.string.pref_import_summary, plan.changes().size(), plan.skipped()));
            plan.changes().forEach((key, value) -> preview.append("\n")
                    .append(key.substring("pref_key_".length())).append(" = ").append(value));
            var dialog = new AlertDialog.Builder(activity)
                    .setTitle(R.string.do_restore)
                    .setMessage(preview)
                    .setNegativeButton(android.R.string.cancel, null);
            if (!plan.changes().isEmpty()) {
                dialog.setPositiveButton(android.R.string.ok, (which, button) -> {
                    var editor = AppHelper.appPrefs.edit();
                    plan.changes().forEach((key, value) -> PreferenceSync.put(editor, key, value));
                    editor.apply();
                    ((MainApplication) activity.getApplication()).preferenceSync().requestSync();
                    activity.recreate();
                });
            }
            dialog.show();
        } catch (Exception error) {
            new AlertDialog.Builder(activity)
                    .setTitle(R.string.warning)
                    .setMessage(getString(R.string.storage_cannot_restore) + "\n" + error.getMessage())
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }
    }
}
