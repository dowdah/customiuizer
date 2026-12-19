package name.monwf.customiuizer.mods;

import static java.lang.System.currentTimeMillis;
import static name.monwf.customiuizer.mods.GlobalActions.ACTION_PREFIX;
import static name.monwf.customiuizer.mods.utils.XposedHelpers.findClass;
import static name.monwf.customiuizer.mods.utils.XposedHelpers.findClassIfExists;
import static name.monwf.customiuizer.mods.utils.XposedHelpers.findMethodExactIfExists;

import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.service.notification.StatusBarNotification;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.net.NetworkInfo;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.BadParcelableException;
import android.os.Binder;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Message;
import android.os.PowerManager;
import android.os.UserHandle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.telephony.PhoneStateListener;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.util.ArrayMap;
import android.util.Pair;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AbsListView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.ColorUtils;

import org.json.JSONObject;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import io.github.libxposed.api.XposedInterface;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import io.github.libxposed.api.XposedModuleInterface;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam;
import miui.process.ForegroundInfo;
import miui.process.ProcessManager;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.R;
import name.monwf.customiuizer.mods.utils.HookerClassHelper;
import name.monwf.customiuizer.mods.utils.AutoRange;
import name.monwf.customiuizer.mods.utils.ShareWindow;
import name.monwf.customiuizer.mods.utils.SplitRoute;
import name.monwf.customiuizer.mods.utils.AlarmIconTiming;
import name.monwf.customiuizer.mods.utils.ChannelTarget;
import name.monwf.customiuizer.mods.utils.ControlCenterClock;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.FreeformRequestPolicy;
import name.monwf.customiuizer.mods.utils.PanelClock;
import name.monwf.customiuizer.mods.utils.PrefLookup;
import name.monwf.customiuizer.mods.utils.ResourceConstants;
import name.monwf.customiuizer.mods.utils.ResourceHooks;
import name.monwf.customiuizer.mods.utils.TileAction;
import name.monwf.customiuizer.mods.utils.WeatherDataController;
import name.monwf.customiuizer.mods.utils.XposedHelpers;
import name.monwf.customiuizer.utils.AudioVisualizer;
import name.monwf.customiuizer.utils.ChargingWakePolicy;
import name.monwf.customiuizer.utils.Helpers;
import name.monwf.customiuizer.utils.Helpers.MimeType;

public class System {
    public static void ScreenAnimHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.display.DisplayPowerController", lpparam.getClassLoader(), "initialize", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                try {
                    XposedHelpers.setObjectField(param.getThisObject(), "mColorFadeEnabled", true);
                    XposedHelpers.setObjectField(param.getThisObject(), "mColorFadeFadesConfig", true);
                } catch (Throwable ignore) {}
            }

            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                ObjectAnimator mColorFadeOffAnimator = (ObjectAnimator)XposedHelpers.getObjectField(param.getThisObject(), "mColorFadeOffAnimator");
                if (mColorFadeOffAnimator != null) {
                    int val = MainModule.mPrefs.getInt("system_screenanim_duration", 0);
                    if (val == 0) val = 250;
                    mColorFadeOffAnimator.setDuration(val);
                }
                ModuleHelper.observePreferenceChange( new ModuleHelper.PreferenceObserver() {
                    @Override
                    public void onChange(String key) {
                        if (key.contains("system_screenanim_duration")) {
                            if (mColorFadeOffAnimator == null) return;
                            int val = MainModule.mPrefs.getInt("system_screenanim_duration", 0);
                            if (val == 0) val = 250;
                            mColorFadeOffAnimator.setDuration(val);
                        }
                    }
                });
            }
        });
    }

    public static void NoAccessDeviceLogsRequest(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.server.logcat.LogcatManagerService", lpparam.getClassLoader(), "onLogAccessRequested", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                XposedHelpers.callMethod(param.getThisObject(), "declineRequest", param.getArgs()[0]);
                param.returnAndSkip(null);
            }
        });
    }
    public static void NoLightUpOnChargeHook(SystemServerStartingParam lpparam) {
        var mode = new AtomicReference<>(
                MainModule.mPrefs.getString(ChargingWakePolicy.MODE, ChargingWakePolicy.DEFAULT));
        ModuleHelper.observePreferenceChange(key -> {
            if (ChargingWakePolicy.MODE.equals(key)) {
                mode.set(MainModule.mPrefs.getString(ChargingWakePolicy.MODE, ChargingWakePolicy.DEFAULT));
            }
        });
        ModuleHelper.findAndHookMethod("com.android.server.power.PowerManagerService", lpparam.getClassLoader(),
                "wakePowerGroupLocked", "com.android.server.power.PowerGroup", long.class, int.class,
                String.class, int.class, String.class, int.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                String reason = (String) param.getArgs()[3];
                if (ChargingWakePolicy.blocksWake(mode.get(), reason)) {
                    XposedHelpers.log("Charging wake blocked: " + reason);
                    param.returnAndSkip(null);
                }
            }
        });
    }

    public static void ScramblePINHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.keyguard.KeyguardPINView", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                View[][] mViews = (View[][])XposedHelpers.getObjectField(param.getThisObject(), "mViews");
                ArrayList<View> mRandomViews = new ArrayList<View>();
                for (int row = 1; row <= 3; row++)
                    for (int col = 0; col <= 2; col++)
                        if (mViews[row][col] != null)
                            mRandomViews.add(mViews[row][col]);
                mRandomViews.add(mViews[4][1]);
                Collections.shuffle(mRandomViews);

                View pinview = (View)param.getThisObject();
                ViewGroup row1 = pinview.findViewById(pinview.getResources().getIdentifier("row1", "id", "com.android.systemui"));
                ViewGroup row2 = pinview.findViewById(pinview.getResources().getIdentifier("row2", "id", "com.android.systemui"));
                ViewGroup row3 = pinview.findViewById(pinview.getResources().getIdentifier("row3", "id", "com.android.systemui"));
                ViewGroup row4 = pinview.findViewById(pinview.getResources().getIdentifier("row4", "id", "com.android.systemui"));

                row1.removeAllViews();
                row2.removeAllViews();
                row3.removeAllViews();
                row4.removeViewAt(1);

                mViews[1] = new View[]{ mRandomViews.get(0), mRandomViews.get(1), mRandomViews.get(2)};
                row1.addView(mRandomViews.get(0));
                row1.addView(mRandomViews.get(1));
                row1.addView(mRandomViews.get(2));

                mViews[2] = new View[]{ mRandomViews.get(3), mRandomViews.get(4), mRandomViews.get(5)};
                row2.addView(mRandomViews.get(3));
                row2.addView(mRandomViews.get(4));
                row2.addView(mRandomViews.get(5));

                mViews[3] = new View[]{ mRandomViews.get(6), mRandomViews.get(7), mRandomViews.get(8)};
                row3.addView(mRandomViews.get(6));
                row3.addView(mRandomViews.get(7));
                row3.addView(mRandomViews.get(8));

                mViews[4] = new View[]{ null, mRandomViews.get(9), mViews[4][2]};
                row4.addView(mRandomViews.get(9), 1);

                XposedHelpers.setObjectField(param.getThisObject(), "mViews", mViews);
            }
        });
    }

    public static void NoPasswordHook(PackageReadyParam lpparam) {
        String isAllowed = "isBiometricAllowedForUser";
        ModuleHelper.findAndHookMethod("com.android.internal.widget.LockPatternUtils$StrongAuthTracker", lpparam.getClassLoader(), isAllowed, boolean.class, int.class, HookerClassHelper.returnConstant(true));
        ModuleHelper.findAndHookMethod("com.android.internal.widget.LockPatternUtils", lpparam.getClassLoader(), isAllowed, int.class, HookerClassHelper.returnConstant(true));
    }

    public static void EnhancedSecurityHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.policy.PhoneWindowManager", lpparam.getClassLoader(), "interceptPowerKeyDown", KeyEvent.class, boolean.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Context mPWMContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                KeyguardManager kgMgr = (KeyguardManager)mPWMContext.getSystemService(Context.KEYGUARD_SERVICE);
                if (kgMgr.isKeyguardLocked() && kgMgr.isKeyguardSecure()) {
                    Handler mHandler = (Handler)XposedHelpers.getObjectField(param.getThisObject(), "mHandler");
                    if (mHandler != null) {
                        Runnable mEndCallLongPress = (Runnable)XposedHelpers.getObjectField(param.getThisObject(), "mEndCallLongPress");
                        if (mEndCallLongPress != null) mHandler.removeCallbacks(mEndCallLongPress);
                    }
                }
            }
        });

        MethodHook preventPowerHook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Context mPWMContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                KeyguardManager kgMgr = (KeyguardManager)mPWMContext.getSystemService(Context.KEYGUARD_SERVICE);
                if (kgMgr.isKeyguardLocked() && kgMgr.isKeyguardSecure()) param.returnAndSkip(null);
            }
        };

        ModuleHelper.findAndHookMethod("com.android.server.policy.PhoneWindowManager", lpparam.getClassLoader(), "powerLongPress", long.class, preventPowerHook);
        ModuleHelper.findAndHookMethod("com.android.server.policy.PhoneWindowManager", lpparam.getClassLoader(), "showGlobalActions", preventPowerHook);
        ModuleHelper.findAndHookMethod("com.android.server.policy.PhoneWindowManager", lpparam.getClassLoader(), "showGlobalActionsInternal", preventPowerHook);
    }

    private static boolean isAuthOnce() {
        int req = MainModule.mPrefs.getStringAsInt("system_noscreenlock_req", 1);
        if (req <= 1) return true;
        if (req == 2 && !isUnlockedWithFingerprint && !isUnlockedWithStrong) return false;
        if (req == 3 && !isUnlockedWithStrong) return false;
        return true;
    }

    private static boolean isTrusted(Context mContext, ClassLoader classLoader) {
        return isTrustedWiFi(mContext) || isTrustedBt(classLoader);
    }

    private static boolean isTrustedWiFi(Context mContext) {
        WifiManager wifiManager = (WifiManager)mContext.getSystemService(Context.WIFI_SERVICE);
        if (wifiManager == null) return false;
        if (!wifiManager.isWifiEnabled()) return false;
        Set<String> trustedNetworks = MainModule.mPrefs.getStringSet("system_noscreenlock_wifi");
        return Helpers.containsStringPair(trustedNetworks, wifiManager.getConnectionInfo().getBSSID());
    }

    @SuppressLint("MissingPermission")
    private static boolean isTrustedBt(ClassLoader classLoader) {
        try {
            BluetoothAdapter mBluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
            if (!mBluetoothAdapter.isEnabled()) return false;
            Set<String> trustedDevices = MainModule.mPrefs.getStringSet("system_noscreenlock_bt");
            Object mController = ModuleHelper.getDepInstance(classLoader, "com.android.systemui.statusbar.policy.BluetoothController");
            Collection<?> cachedDevices = (Collection<?>)XposedHelpers.callMethod(mController, "getDevices");
            if (cachedDevices != null)
                for (Object device: cachedDevices) {
                    BluetoothDevice mDevice = (BluetoothDevice)XposedHelpers.getObjectField(device, "mDevice");
                    if (mDevice == null) continue;
                    if (mDevice.getBondState() == BluetoothDevice.BOND_BONDED &&
                            (boolean)XposedHelpers.callMethod(device, "isConnected") &&
                        Helpers.containsStringPair(trustedDevices, mDevice.getAddress())) return true;
                }
        } catch (Throwable t) {
            XposedHelpers.log(t);
        }
        return false;
    }

    private static boolean isUnlocked(Context mContext, ClassLoader classLoader) {
        if (!isAuthOnce()) return false;
        int opt = MainModule.mPrefs.getStringAsInt("system_noscreenlock", 1);
        if (forcedOption == 1) opt = 2;
        if (opt == 2) return true;
        boolean isTrusted = false;
        if (opt == 3) {
            isTrusted = isTrusted(mContext, classLoader);
        }
        return isTrusted;
    }

    private static boolean isUnlockedInnerCall = false;
    private static boolean isUnlockedWithFingerprint = false;
    private static boolean isUnlockedWithStrong = false;
    private static int forcedOption = -1;
    public static void NoScreenLockHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.keyguard.KeyguardViewMediator", lpparam.getClassLoader(), "handleKeyguardDone", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (isUnlockedInnerCall) {
                    isUnlockedInnerCall = false;
                    return;
                }
                isUnlockedWithStrong = true;
            }
        });

        ModuleHelper.findAndHookMethod("com.android.keyguard.KeyguardUpdateMonitor", lpparam.getClassLoader(), "onFingerprintAuthenticated", int.class, boolean.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                isUnlockedWithFingerprint = true;
            }
        });

        ModuleHelper.findAndHookMethod("com.android.keyguard.KeyguardSecurityContainerController", lpparam.getClassLoader(), "onInit", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                View mView = (View)XposedHelpers.getObjectField(param.getThisObject(), "mView");
                Context mContext = mView.getContext();
                mContext.registerReceiver(new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent) {
                        try {
                            Object mCallback = XposedHelpers.getObjectField(param.getThisObject(), "mKeyguardSecurityCallback");
                            XposedHelpers.callMethod(mCallback, "reportUnlockAttempt", 0, 0, true);
                        } catch (Throwable t) {
                            XposedHelpers.log(t);
                        }
                    }
                }, new IntentFilter(ACTION_PREFIX + "UnlockStrongAuth"), Context.RECEIVER_NOT_EXPORTED);
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.keyguard.KeyguardViewMediator", lpparam.getClassLoader(), "doKeyguardLocked", Bundle.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (forcedOption == 0) return;
                Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                if (!isUnlocked(mContext, lpparam.getClassLoader())) return;
                isUnlockedInnerCall = true;
                Intent unlockIntent = new Intent(ACTION_PREFIX + "UnlockStrongAuth");
                unlockIntent.setPackage("com.android.systemui");
                mContext.sendBroadcast(unlockIntent);
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.keyguard.KeyguardViewMediator", lpparam.getClassLoader(), "setupLocked", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                IntentFilter filter = new IntentFilter();
                filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
                filter.addAction(ACTION_PREFIX + "UnlockSetForced");
                filter.addAction(ACTION_PREFIX + "BTConnectionChanged");
                mContext.registerReceiver(new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent) {
                        String action = intent.getAction();

                        if (action.equals(ACTION_PREFIX + "UnlockSetForced"))
                            forcedOption = intent.getIntExtra("system_noscreenlock_force", -1);

                        boolean isShowing = XposedHelpers.getBooleanField(param.getThisObject(), "mShowing");
                        if (!isShowing) return;
                        if (!isAuthOnce()) return;

                        boolean isTrusted = false;
                        if (forcedOption == 1) isTrusted = true;
                        else if (forcedOption != 0 && MainModule.mPrefs.getStringAsInt("system_noscreenlock", 1) == 3) {
                            if (action.equals(WifiManager.NETWORK_STATE_CHANGED_ACTION)) {
                                NetworkInfo netInfo = intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO);
                                if (netInfo.getState() != NetworkInfo.State.CONNECTED && netInfo.getState() != NetworkInfo.State.DISCONNECTED)
                                    return;
                                if (netInfo.isConnected()) isTrusted = isTrustedWiFi(mContext);
                            } else if (action.equals(ACTION_PREFIX + "BTConnectionChanged")) {
                                isTrusted = isTrustedBt(lpparam.getClassLoader());
                            }
                        }

                        if (isTrusted) {
                            XposedHelpers.callMethod(param.getThisObject(), "resetStateLocked", false);
                            isUnlockedInnerCall = true;
                            Intent unlockIntent = new Intent(ACTION_PREFIX + "UnlockStrongAuth");
                            unlockIntent.setPackage("com.android.systemui");
                            mContext.sendBroadcast(unlockIntent);
                        } else try {
                            XposedHelpers.callMethod(param.getThisObject(), "resetStateLocked", true);
                        } catch (Throwable t) {
                            XposedHelpers.log(t);
                        }
                    }
                }, filter, Context.RECEIVER_EXPORTED);
            }
        });

        ModuleHelper.findAndHookMethod("com.android.keyguard.KeyguardSecurityModel", lpparam.getClassLoader(), "getSecurityMode", int.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (forcedOption == 0) return;
                Object mKeyguardUpdateMonitor = XposedHelpers.getObjectField(param.getThisObject(), "mKeyguardUpdateMonitor");
                Context mContext = (Context) XposedHelpers.getObjectField(mKeyguardUpdateMonitor, "mContext");
                if (!isUnlocked(mContext, lpparam.getClassLoader())) return;

                Class<?> securityModeEnum = findClass("com.android.keyguard.KeyguardSecurityModel$SecurityMode", lpparam.getClassLoader());
                Object securityModeNone = XposedHelpers.getStaticObjectField(securityModeEnum, "None");
                Object securityModePassword = XposedHelpers.getStaticObjectField(securityModeEnum, "Password");
                Object securityModePattern = XposedHelpers.getStaticObjectField(securityModeEnum, "Pattern");
                Object securityModePin = XposedHelpers.getStaticObjectField(securityModeEnum, "PIN");

                Object secModeResult = param.getResult();
                if (securityModePassword.equals(secModeResult) ||
                        securityModePattern.equals(secModeResult) ||
                        securityModePin.equals(secModeResult))
                    param.setResult(securityModeNone);
            }
        });

        ModuleHelper.hookAllConstructors("com.android.systemui.statusbar.policy.BluetoothControllerImpl", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) {
                Context mContext = (Context)param.getArgs()[0];
                mContext.registerReceiver(new BroadcastReceiver() {
                    public void onReceive(final Context context, Intent intent) {
                        ArrayList<BluetoothDevice> deviceList = new ArrayList<BluetoothDevice>();
                        Intent updateIntent = new Intent(GlobalActions.EVENT_PREFIX + "CACHEDDEVICESUPDATE");
                        Collection<?> cachedDevices = (Collection<?>)XposedHelpers.callMethod(param.getThisObject(), "getDevices");
                        if (cachedDevices != null)
                            for (Object device: cachedDevices) {
                                BluetoothDevice mDevice = (BluetoothDevice)XposedHelpers.getObjectField(device, "mDevice");
                                if (mDevice != null) deviceList.add(mDevice);
                            }
                        updateIntent.putParcelableArrayListExtra("device_list", deviceList);
                        updateIntent.setPackage(Helpers.modulePkg);
                        mContext.sendBroadcast(updateIntent);
                    }
                }, new IntentFilter(ACTION_PREFIX + "FetchCachedDevices"), Context.RECEIVER_EXPORTED);
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.policy.BluetoothControllerImpl", lpparam.getClassLoader(), "updateConnected", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) {
                Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                if (mContext != null) {
                    mContext.sendBroadcast(new Intent(ACTION_PREFIX + "BTConnectionChanged"));
                }
            }
        });
    }

    public static void DoubleTapToSleepHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.shade.NotificationsQuickSettingsContainer", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                View view = (View)param.getThisObject();
                ModuleHelper.setViewInfo(view, "currentTouchTime", 0L);
                ModuleHelper.setViewInfo(view, "currentTouchX", 0F);
                ModuleHelper.setViewInfo(view, "currentTouchY", 0F);

                view.setOnTouchListener(new View.OnTouchListener() {
                    @Override
                    @SuppressLint("ClickableViewAccessibility")
                    public boolean onTouch(View v, MotionEvent event) {
                        if (event.getAction() != MotionEvent.ACTION_DOWN) return false;

                        long lastTouchTime = (long)ModuleHelper.getViewInfo(view, "currentTouchTime");
                        float lastTouchX = (float)ModuleHelper.getViewInfo(view, "currentTouchX");
                        float lastTouchY = (float)ModuleHelper.getViewInfo(view, "currentTouchY");

                        long currentTouchTime = java.lang.System.currentTimeMillis();
                        float currentTouchX = event.getX();
                        float currentTouchY = event.getY();

                        if (currentTouchTime - lastTouchTime < 250L && Math.abs(currentTouchX - lastTouchX) < 100F && Math.abs(currentTouchY - lastTouchY) < 100F) {
                            KeyguardManager keyguardMgr = (KeyguardManager)v.getContext().getSystemService(Context.KEYGUARD_SERVICE);
                            if (keyguardMgr.isKeyguardLocked()) GlobalActions.commonSendAction(v.getContext(), "GoToSleep");
                            currentTouchTime = 0L;
                            currentTouchX = 0F;
                            currentTouchY = 0F;
                        }

                        ModuleHelper.setViewInfo(view, "currentTouchTime", currentTouchTime);
                        ModuleHelper.setViewInfo(view, "currentTouchX", currentTouchX);
                        ModuleHelper.setViewInfo(view, "currentTouchY", currentTouchY);

                        return false;
                    }
                });
            }
        });
    }

    public static void ViewWifiPasswordHook(PackageReadyParam lpparam) {
        int titleId = MainModule.resHooks.addFakeResource("system_wifipassword_btn_title", R.string.system_wifipassword_btn_title, "string");
        int dlgTitleId = MainModule.resHooks.addFakeResource("system_wifi_password_dlgtitle", R.string.system_wifi_password_dlgtitle, "string");
        ModuleHelper.hookAllMethods("com.android.settings.wifi.SavedAccessPointPreference", lpparam.getClassLoader(), "onBindViewHolder", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                View view = (View) XposedHelpers.getObjectField(param.getThisObject(), "mView");
                int btnId = view.getResources().getIdentifier("btn_delete", "id", "com.android.settings");
                Button button = view.findViewById(btnId);
                button.setText(titleId);
            }
        });
        final String[] wifiSharedKey = new String[1];
        final String[] passwordTitle = new String[1];
        ModuleHelper.findAndHookMethod("miuix.appcompat.app.AlertDialog$Builder", lpparam.getClassLoader(), "setTitle", int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (wifiSharedKey[0] != null) {
                    param.getArgs()[0] = dlgTitleId;
                }
            }
        });

        ModuleHelper.findAndHookMethod("miuix.appcompat.app.AlertDialog$Builder", lpparam.getClassLoader(), "setMessage", CharSequence.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (wifiSharedKey[0] != null) {
                    CharSequence str = (CharSequence) param.getArgs()[0];
                    str = str + "\n" + passwordTitle[0] + ": " + wifiSharedKey[0];
                    param.getArgs()[0] = str;
                }
            }
        });
        ModuleHelper.hookAllMethods("miuix.appcompat.app.AlertDialog", lpparam.getClassLoader(), "onCreate", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (wifiSharedKey[0] != null) {
                    TextView messageView = (TextView) XposedHelpers.callMethod(param.getThisObject(), "getMessageView");
                    messageView.setTextIsSelectable(true);
                }
            }
        });
        ModuleHelper.hookAllMethods("com.android.settings.wifi.MiuiSavedAccessPointsWifiSettings", lpparam.getClassLoader(), "showDeleteDialog", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Object wifiEntry = param.getArgs()[0];
                boolean canShare = (boolean) XposedHelpers.callMethod(wifiEntry, "canShare");
                if (canShare) {
                    if (passwordTitle[0] == null) {
                        Resources modRes = ModuleHelper.getModuleRes((Context) XposedHelpers.callMethod(param.getThisObject(), "getContext"));
                        passwordTitle[0] = modRes.getString(R.string.system_wifi_password_label);
                    }
                    Object mWifiManager = XposedHelpers.getObjectField(param.getThisObject(), "mWifiManager");
                    Object wifiConfiguration = XposedHelpers.callMethod(wifiEntry, "getWifiConfiguration");
                    Class <?> WifiDppUtilsClass = findClass("com.android.settings.wifi.dpp.WifiDppUtils", lpparam.getClassLoader());
                    String sharedKey = (String) XposedHelpers.callStaticMethod(WifiDppUtilsClass, "getPresharedKey", mWifiManager, wifiConfiguration);
                    sharedKey = (String) XposedHelpers.callStaticMethod(WifiDppUtilsClass, "removeFirstAndLastDoubleQuotes", sharedKey);
                    wifiSharedKey[0] = sharedKey;
                }
            }

            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Object wifiEntry = param.getArgs()[0];
                boolean canShare = (boolean) XposedHelpers.callMethod(wifiEntry, "canShare");
                if (canShare) {
                    wifiSharedKey[0] = null;
                }
            }
        });
    }

    private static final Set<String> sLoggedClockPrefs = new HashSet<>();

    /** Reads clock prefs from the loaded remote map without assuming one key spelling/type. */
    private static String getClockPrefString(String key, String defValue) {
        PrefLookup.StringLookup hit = PrefLookup.lookupString(MainModule.mPrefs, key, defValue);
        String signature = key + "->" + hit.matchedKey + ":" + hit.valueType + ":" + hit.length;
        boolean shouldLog;
        synchronized (sLoggedClockPrefs) {
            shouldLog = sLoggedClockPrefs.add(signature);
        }
        if (shouldLog) {
            XposedHelpers.log("Nuwa clock pref read key=" + key + " matched=" + hit.matchedKey
                    + " type=" + hit.valueType + " len=" + hit.length);
        }
        return hit.value;
    }

    private static void initClockStyle(TextView mClock, String clockName) {
        Resources res = mClock.getResources();
        String subKey = "statusbar";
        boolean statusBarClock = clockName.equals("clock");
        if (!statusBarClock) {
            subKey = "cc";
        }
        boolean enableCustomFormat = !statusBarClock || MainModule.mPrefs.getBoolean("system_" + subKey + "_clock_customformat_enable");
        String customFormat = getClockPrefString("system_" + subKey + "_clock_customformat", "");
        boolean dualRows = enableCustomFormat && customFormat.contains("\n");
        if (statusBarClock) {
            float dimStep = 0.5f;
            int fontSize = MainModule.mPrefs.getInt("system_statusbar_clock_fontsize", 13);
            if (dualRows) {
                float lineSpacing = 0.5 * fontSize > 8.5f ? 0.85f : 0.9f;
                if ("statusbar".equals(subKey)) {
                    int defaultMupliplier = 65;
                    float lineSpacingMultiplier = MainModule.mPrefs.getInt("system_statusbar_clock_line_spacing_multiplier", defaultMupliplier);
                    if (lineSpacingMultiplier > defaultMupliplier) {
                        lineSpacing = lineSpacingMultiplier / 100f;
                    }
                }
                mClock.setLineSpacing(0, lineSpacing);
            }
            int align = MainModule.mPrefs.getStringAsInt("system_statusbar_clock_align", 1);
            if (align == 2) {
                mClock.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_START);
            }
            else if (align == 3) {
                mClock.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            }
            else if (align == 4) {
                mClock.setTextAlignment(View.TEXT_ALIGNMENT_TEXT_END);
            }
            if (MainModule.mPrefs.getBoolean("system_statusbar_clock_bold")) {
                mClock.setTypeface(Typeface.DEFAULT_BOLD);
            }
            int leftMargin = MainModule.mPrefs.getInt("system_statusbar_clock_leftmargin", 0);
            leftMargin = (int) Helpers.dp2px(leftMargin * dimStep);
            int rightMargin = MainModule.mPrefs.getInt("system_statusbar_clock_rightmargin", 0);
            rightMargin = (int) Helpers.dp2px(rightMargin * dimStep);
            int defaultVerticalOffset = 8;
            int verticalOffset = MainModule.mPrefs.getInt("system_statusbar_clock_verticaloffset", defaultVerticalOffset);
            if (verticalOffset != defaultVerticalOffset) {
                float marginTop = Helpers.dp2px((verticalOffset - defaultVerticalOffset) * dimStep);
                mClock.setTranslationY(marginTop);
            }

            if (MainModule.mPrefs.getBoolean("system_statusbar_clock_chip")) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) mClock.getLayoutParams();
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                lp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
                if (leftMargin > 0) {
                    lp.leftMargin = leftMargin;
                }
                if (rightMargin > 0) {
                    lp.rightMargin = rightMargin;
                }
                mClock.setLayoutParams(lp);

                boolean useMonet = MainModule.mPrefs.getBoolean("system_statusbar_clock_chip_usemonet");
                boolean customTextColor = MainModule.mPrefs.getBoolean("system_statusbar_clock_chip_customtextcolor");

                int startColor = MainModule.mPrefs.getInt("system_statusbar_clock_chip_startcolor", 0x8F7C4DFF);
                int endColor = MainModule.mPrefs.getInt("system_statusbar_clock_chip_endcolor", 0x2FA7FFEB);
                if (useMonet) {
                    mClock.setTextColor(mClock.getResources().getColor(android.R.color.system_accent1_0, null));
                    startColor = mClock.getResources().getColor(android.R.color.system_accent1_600, null);
                    endColor = startColor;
                }
                else if (customTextColor) {
                    int textcolor = MainModule.mPrefs.getInt("system_statusbar_clock_chip_textcolor", 0xFFFFFFFF);
                    mClock.setTextColor(textcolor);
                }
                GradientDrawable chipDrawable = new GradientDrawable();
                boolean verticalOrientation = MainModule.mPrefs.getBoolean("system_statusbar_clock_chip_orientation_vertical");
                chipDrawable.setOrientation(verticalOrientation ? GradientDrawable.Orientation.TOP_BOTTOM : GradientDrawable.Orientation.LEFT_RIGHT);
                chipDrawable.setColors(new int[]{startColor, endColor});
                chipDrawable.setShape(GradientDrawable.RECTANGLE);
                int horizPadding = MainModule.mPrefs.getInt("system_statusbar_clock_chip_horizpadding", 0);
                int vertPadding = MainModule.mPrefs.getInt("system_statusbar_clock_chip_verticalpadding", 0);
                if (horizPadding > 0) {
                    horizPadding = (int)TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        horizPadding,
                        res.getDisplayMetrics()
                    );
                }
                if (vertPadding > 0 || horizPadding > 0) {
                    chipDrawable.setPadding(horizPadding, vertPadding, horizPadding, vertPadding);
                }
                int radiusPx = MainModule.mPrefs.getInt("system_statusbar_clock_chip_radius", 0);
                if (radiusPx > 0) {
                    radiusPx = (int)TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        radiusPx,
                        res.getDisplayMetrics()
                    );
                    chipDrawable.setCornerRadius(radiusPx);
                }
                mClock.setBackground(chipDrawable);
            }
            else {
                if (leftMargin > 0 || rightMargin > 0) {
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) mClock.getLayoutParams();
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    lp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
                    if (leftMargin > 0) {
                        lp.leftMargin = leftMargin;
                    }
                    if (rightMargin > 0) {
                        lp.rightMargin = rightMargin;
                    }
                    mClock.setLayoutParams(lp);
                }
            }
            int fixedWidth = MainModule.mPrefs.getInt("system_statusbar_clock_fixedcontent_width", 10);
            if (fixedWidth > 10) {
                ViewGroup.LayoutParams lp = mClock.getLayoutParams();
                lp.width = (int)(mClock.getResources().getDisplayMetrics().density * fixedWidth);
                mClock.setLayoutParams(lp);
            }
        }
        if (dualRows) {
            mClock.setSingleLine(false);
            mClock.setMaxLines(2);
        }
    }

    private static boolean getShowSeconds() {
        boolean sbShowSeconds = MainModule.mPrefs.getBoolean("system_statusbar_clock_show_seconds");
        String customFormat = getClockPrefString("system_statusbar_clock_customformat", "");
        boolean enableCustomFormat = MainModule.mPrefs.getBoolean("system_statusbar_clock_customformat_enable");
        return (enableCustomFormat && customFormat.contains("ss")) || (!enableCustomFormat && sbShowSeconds);
    }

    private static boolean getCCShowSeconds() {
        String customFormat = getClockPrefString("system_cc_clock_customformat", "");
        return customFormat.contains("ss");
    }

    private static void initSecondTimer(Object clockController) {
        boolean ccShowSeconds = getCCShowSeconds();
        boolean finalSbShowSeconds = getShowSeconds();
        Context mContext = (Context) XposedHelpers.getObjectField(clockController, "mContext");
        Timer scheduleTimer = (Timer) XposedHelpers.getAdditionalInstanceField(clockController, "scheduleTimer");
        if (scheduleTimer != null) {
            scheduleTimer.cancel();
        }
        if (ccShowSeconds || finalSbShowSeconds) {
            final Handler mClockHandler = new Handler(mContext.getMainLooper());
            long delay = 1000 - java.lang.System.currentTimeMillis() % 1000;
            Timer timer = new Timer();
            timer.schedule(new TimerTask() {
                @Override
                public void run() {
                    mClockHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            Object mCalendar = XposedHelpers.getObjectField(clockController, "mCalendar");
                            XposedHelpers.callMethod(mCalendar, "setTimeInMillis", java.lang.System.currentTimeMillis());
                            ArrayList<Object> mClockListeners = (ArrayList<Object>) XposedHelpers.getObjectField(clockController, "mClockListeners");
                            Iterator<Object> it = mClockListeners.iterator();
                            while (it.hasNext()) {
                                View clock = (View) it.next();
                                Object showSeconds = ModuleHelper.getViewInfo(clock, "showSeconds");
                                if (showSeconds != null) {
                                    XposedHelpers.callMethod(clock, "updateTime");
                                }
                            }
                        }
                    });
                }
            }, delay, 1000);
            XposedHelpers.setAdditionalInstanceField(clockController, "scheduleTimer", timer);
        }
    }
    private static void initWeatherInfoHook(PackageReadyParam lpparam) {
        Class<?> ClockControllerClass = findClass("com.android.systemui.statusbar.policy.MiuiStatusBarClockController", lpparam.getClassLoader());
        Method udateTimeMethod = ModuleHelper.findFirstMethodByName(ClockControllerClass, "updateTime");
        ModuleHelper.hookAllConstructors(ClockControllerClass, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                Runnable mWeatherRunnable = new Runnable() {
                    @Override
                    public void run() {
                        try {
                            udateTimeMethod.invoke(param.getThisObject());
                        }
                        catch (Throwable t) {
                            XposedHelpers.log(t);
                        }
                    }
                };
                WeatherDataController.initContext(mContext, mWeatherRunnable);
            }
        });
    }
    public static void StatusBarClockTweakHook(PackageReadyParam lpparam) {
        boolean enableWeatherParam = MainModule.mPrefs.getBoolean("system_statusbar_enable_weather_param");
        if (enableWeatherParam) {
            initWeatherInfoHook(lpparam);
        }
        boolean hideStatusbarClock = MainModule.mPrefs.getBoolean("system_statusbaricons_clock");
        boolean statusbarClockTweak = !hideStatusbarClock && MainModule.mPrefs.getBoolean("system_statusbar_clocktweak");
        boolean ccClockTweak = MainModule.mPrefs.getBoolean("system_cc_clocktweak");
        MethodHook ScheduleHook = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                initSecondTimer(param.getThisObject());
                Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                IntentFilter timeSetIntent = new IntentFilter();
                timeSetIntent.addAction("android.intent.action.TIME_SET");
                BroadcastReceiver mUpdateTimeReceiver = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent) {
                        initSecondTimer(param.getThisObject());
                    }
                };
                mContext.registerReceiver(mUpdateTimeReceiver, timeSetIntent);
            }
        };
        if (ccClockTweak || statusbarClockTweak) {
            ModuleHelper.hookAllConstructors("com.android.systemui.statusbar.policy.MiuiStatusBarClockController", lpparam.getClassLoader(), ScheduleHook);
        }
        boolean hideDateView = MainModule.mPrefs.getBoolean("system_cc_hidedate");
        boolean hideDrawerDate = MainModule.mPrefs.getBoolean("system_drawer_hidedate");
        ModuleHelper.hookAllConstructors("com.android.systemui.statusbar.views.MiuiClock", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) {
                final TextView clock = (TextView)param.getThisObject();
                if (param.getArgs().length != 3) return;
                int clockId = clock.getResources().getIdentifier("clock", "id", "com.android.systemui");
                int bigClockId = clock.getResources().getIdentifier("big_time", "id", "com.android.systemui");
                int dateClockId = clock.getResources().getIdentifier("date_time", "id", "com.android.systemui");
                int horizDateClockId = clock.getResources().getIdentifier("horizontal_date_time", "id", "com.android.systemui");
                int thisClockId = clock.getId();
                if (clockId == thisClockId) {
                    ModuleHelper.setViewInfo(clock, "clockName", "clock");
                    if (statusbarClockTweak && getShowSeconds()) {
                        ModuleHelper.setViewInfo(clock, "showSeconds", true);
                    }
                }
                else if (bigClockId == thisClockId) {
                    ModuleHelper.setViewInfo(clock, "clockName", "ccClock");
                    if (ccClockTweak) {
                        if (getCCShowSeconds()) {
                            ModuleHelper.setViewInfo(clock, "showSeconds", true);
                        }
                        initClockStyle(clock, "ccClock");
                    }
                }
                else if (thisClockId == horizDateClockId) {
                    ModuleHelper.setViewInfo(clock, "clockName", "drawerDate");
                }
                else if (dateClockId == thisClockId) {
                    boolean ccDate = clock.getClass().getCanonicalName().contains("ControlCenterDateView");
                    if (ccDate) {
                        ModuleHelper.setViewInfo(clock, "clockName", "ccDate");
                    }
                    if (!ccDate) {
                        ModuleHelper.setViewInfo(clock, "clockName", "drawerDate");
                    }
                }
            }
        });
        MethodHook updateTimeHook = new MethodHook(XposedInterface.PRIORITY_HIGHEST) {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                TextView clock = (TextView)param.getThisObject();
                String clockName = (String) ModuleHelper.getViewInfo(clock, "clockName");
                Context mContext = clock.getContext();
                if (("ccDate".equals(clockName) && hideDateView)
                    || ("drawerDate".equals(clockName) && hideDrawerDate)
                    || ("clock".equals(clockName) && hideStatusbarClock)
                ) {
                    clock.setText("");
                    param.returnAndSkip(null);
                    return;
                }

                Object mMiuiStatusBarClockController = XposedHelpers.getObjectField(clock, "mMiuiStatusBarClockController");
                Object mCalendar = XposedHelpers.getObjectField(mMiuiStatusBarClockController, "mCalendar");
                String timeFmt = null;
                if ("ccClock".equals(clockName) || "ccDate".equals(clockName)) {
                    String ccTimeFormat = getClockPrefString("system_cc_clock_customformat", "");
                    String ccDateFormat = hideDateView ? "" : getClockPrefString("system_cc_dateformat", "");
                    timeFmt = PanelClock.pattern(clockName, ccClockTweak, ccTimeFormat, ccDateFormat);
                }
                else if ("drawerDate".equals(clockName)) {
                    String drawerDateFormat = getClockPrefString("system_drawer_dateformat", "");
                    if (drawerDateFormat.length() > 0) {
                        timeFmt = drawerDateFormat;
                    }
                }
                else if ("clock".equals(clockName) && statusbarClockTweak) {
                    String customFormat = getClockPrefString("system_statusbar_clock_customformat", "");
                    boolean enableCustomFormat = MainModule.mPrefs.getBoolean("system_statusbar_clock_customformat_enable");
                    enableCustomFormat = enableCustomFormat && (customFormat.length() > 0);
                    if (enableCustomFormat) {
                        timeFmt = customFormat;
                    }
                    else {
                        boolean showSeconds = MainModule.mPrefs.getBoolean("system_statusbar_clock_show_seconds");
                        boolean is24 = MainModule.mPrefs.getBoolean("system_statusbar_clock_24hour_format");
                        boolean showAmpm = MainModule.mPrefs.getBoolean("system_statusbar_clock_show_ampm");
                        boolean hourIn2d = MainModule.mPrefs.getBoolean("system_statusbar_clock_leadingzero");
                        String fmt;
                        if (showAmpm) {
                            fmt = "fmt_time_12hour_minute_pm";
                        }
                        else {
                            fmt = "fmt_time_12hour_minute";
                        }
                        int fmtResId = mContext.getResources().getIdentifier(fmt, "string", "com.android.systemui");
                        timeFmt = mContext.getString(fmtResId);
                        if (showSeconds) {
                            timeFmt = timeFmt.replaceFirst(":mm", ":mm:ss");
                        }
                        String hourStr = "h";
                        if (is24) {
                            hourStr = "H";
                        }
                        if (hourIn2d) {
                            hourStr = hourStr + hourStr;
                        }
                        timeFmt = timeFmt.replaceFirst("h+:", hourStr + ":");
                    }
                }
                if (timeFmt != null) {
                    if (enableWeatherParam) {
                        String weatherInfo = WeatherDataController.weatherInfo;
                        timeFmt = timeFmt.replace("tq", weatherInfo);
                    }
                    String formatted;
                    try {
                        StringBuilder formatSb = new StringBuilder(timeFmt);
                        StringBuilder textSb = new StringBuilder();
                        XposedHelpers.callMethod(mCalendar, "format", mContext, textSb, formatSb);
                        formatted = textSb.toString();
                    } catch (Throwable t) {
                        XposedHelpers.log("Clock format fallback: " + t.getClass().getSimpleName());
                        return;
                    }
                    clock.setText(formatted);
                    param.returnAndSkip(null);
                }
            }
        };
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.views.MiuiClock", lpparam.getClassLoader(), "updateTime", updateTimeHook);
        if (hideDateView || hideDrawerDate || hideStatusbarClock) {
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.views.MiuiClock", lpparam.getClassLoader(), "onAttachedToWindow", new MethodHook() {
                @Override
                protected void before(final MethodHookParam param) throws Throwable {
                    TextView clock = (TextView)param.getThisObject();
                    String clockName = (String) ModuleHelper.getViewInfo(clock, "clockName");
                    if (("ccDate".equals(clockName) && hideDateView)
                        || ("drawerDate".equals(clockName) && hideDrawerDate)
                        || ("clock".equals(clockName) && hideStatusbarClock)
                    ) {
                        XposedHelpers.setObjectField(param.getThisObject(), "mAttached", true);
                    }
                }
            });
        }
        if (statusbarClockTweak) {
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView", lpparam.getClassLoader(), "onAttachedToWindow", new MethodHook() {
                @Override
                protected void after(final MethodHookParam param) throws Throwable {
                    if (param.getThisObject() instanceof View bar
                            && SystemUI.findStatusBarView(bar, "clock") instanceof TextView clock) {
                        initClockStyle(clock, "clock");
                    }
                }
            });
            boolean customTextColor = MainModule.mPrefs.getBoolean("system_statusbar_clock_chip_customtextcolor");
            boolean useMonet = MainModule.mPrefs.getBoolean("system_statusbar_clock_chip_usemonet");
            if (MainModule.mPrefs.getBoolean("system_statusbar_clock_chip") && (customTextColor || useMonet)) {
                ModuleHelper.hookAllMethods("com.android.systemui.statusbar.views.MiuiClock", lpparam.getClassLoader(), "onDarkChanged", new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) throws Throwable {
                        TextView clock = (TextView)param.getThisObject();
                        String clockName = (String) ModuleHelper.getViewInfo(clock, "clockName");
                        if ("clock".equals(clockName)) {
                            param.returnAndSkip(null);
                        }
                    }
                });
            }
        }
        int fontSize = MainModule.mPrefs.getInt("system_statusbar_clock_fontsize", 13);
        if (fontSize > 13) {
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.PhoneStatusBarViewController", lpparam.getClassLoader(), "onViewAttached", new MethodHook() {
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    Object configurationController = XposedHelpers.getObjectField(param.getThisObject(), "configurationController");
                    Object configurationListener = XposedHelpers.getObjectField(param.getThisObject(), "configurationListener");
                    XposedHelpers.callMethod(configurationController, "removeCallback", configurationListener);
                    TextView mClock = (TextView) ModuleHelper.getObjectFieldByPath(param.getThisObject(), "mView.mClock");
                    mClock.setTextSize(TypedValue.COMPLEX_UNIT_DIP, fontSize * 0.5f);
                }
            });
        }
    }

    private static void positionControlCenterClock(TextView clock, ViewGroup header, View dateView) {
        if (clock.getParent() != header || header.getWidth() <= 0 || header.getHeight() <= 0
                || clock.getWidth() <= 0) return;
        boolean centered = MainModule.mPrefs.getBoolean("system_cc_clock_centeralign");
        float density = header.getResources().getDisplayMetrics().density;
        int verticalOffset = MainModule.mPrefs.getInt("system_cc_clock_verticaloffset", ControlCenterClock.DEFAULT_VERTICAL_OFFSET);
        int left;
        int top;
        String anchor;
        boolean dateMeasured = dateView.getVisibility() == View.VISIBLE && dateView.getHeight() > 0;
        int dateBottom = dateMeasured ? Math.round(dateView.getY() + dateView.getHeight())
                : header.getHeight() - header.getPaddingBottom();
        if (centered) {
            left = ControlCenterClock.x(true, header.getWidth(), clock.getWidth(), 0);
            top = ControlCenterClock.centeredTop(dateBottom, clock.getHeight(), verticalOffset, density);
            anchor = "centered";
        } else {
            int dateTop = dateMeasured ? Math.round(dateView.getY())
                    : header.getHeight() - header.getPaddingBottom();
            top = ControlCenterClock.top(dateTop, clock.getHeight(), verticalOffset, density);
            int startX = dateMeasured ? Math.round(dateView.getX()) : header.getPaddingLeft();
            left = ControlCenterClock.x(false, header.getWidth(), clock.getWidth(), startX);
            anchor = "date";
        }
        clock.setX(left);
        clock.setY(top);
        String geometry = "x=" + left + ",y=" + top + ",w=" + clock.getWidth() + ",h=" + clock.getHeight()
                + ",header=" + header.getWidth() + "x" + header.getHeight() + ",anchor=" + anchor;
        if (!geometry.equals(ModuleHelper.getViewInfo(header, "ccClockGeometry"))) {
            ModuleHelper.setViewInfo(header, "ccClockGeometry", geometry);
            XposedHelpers.log("Nuwa CC clock geometry " + geometry);
        }
    }

    private static void updateControlCenterClockText(TextView clock, Object clockController, String customFormat) {
        Context context = clock.getContext();
        long now = java.lang.System.currentTimeMillis();
        if (customFormat != null && !customFormat.isEmpty()) {
            String effective = customFormat;
            if (MainModule.mPrefs.getBoolean("system_statusbar_enable_weather_param") && effective.contains("tq")) {
                effective = effective.replace("tq", WeatherDataController.weatherInfo);
            }
            String formatted = null;
            boolean weatherPattern = customFormat.contains("tq");
            if (!weatherPattern) {
                formatted = ControlCenterClock.formatCustom(effective, now, TimeZone.getDefault(), Locale.getDefault());
            }
            if (formatted == null || formatted.isEmpty()) {
                try {
                    if (clockController != null) {
                        Object calendar = XposedHelpers.getObjectField(clockController, "mCalendar");
                        XposedHelpers.callMethod(calendar, "setTimeInMillis", now);
                        StringBuilder text = new StringBuilder();
                        StringBuilder fmt = new StringBuilder(effective);
                        XposedHelpers.callMethod(calendar, "format", context, text, fmt);
                        if (text.length() > 0) formatted = text.toString();
                    }
                } catch (Throwable t) {
                    if (!Boolean.TRUE.equals(ModuleHelper.getViewInfo(clock, "ccCalendarFallbackLogged"))) {
                        ModuleHelper.setViewInfo(clock, "ccCalendarFallbackLogged", true);
                        XposedHelpers.log("Nuwa CC clock calendar fallback " + t.getClass().getSimpleName());
                    }
                }
            }
            if ((formatted == null || formatted.isEmpty()) && weatherPattern) {
                formatted = ControlCenterClock.formatCustom(effective, now, TimeZone.getDefault(), Locale.getDefault());
            }
            if (formatted != null && !formatted.isEmpty()) {
                if (!formatted.contentEquals(clock.getText())) clock.setText(formatted);
                return;
            }
        }
        String fallback = null;
        try {
            if (clockController != null) {
                Object calendar = XposedHelpers.getObjectField(clockController, "mCalendar");
                XposedHelpers.callMethod(calendar, "setTimeInMillis", now);
                Class<?> dateUtils = XposedHelpers.findClassIfExists(
                        "miuix.pickerwidget.date.DateUtils", context.getClassLoader());
                if (dateUtils != null) {
                    boolean is24 = XposedHelpers.getBooleanField(clockController, "mIs24");
                    int flag = is24 ? 32 : 16;
                    Object value = XposedHelpers.callStaticMethod(dateUtils, "formatDateTime", context, now, flag | 76);
                    if (value instanceof String text && !text.isEmpty()) fallback = text;
                }
            }
        } catch (Throwable t) {
            // Fall through to the framework time formatter.
        }
        if (fallback == null || fallback.isEmpty()) {
            fallback = DateFormat.getTimeFormat(context).format(new Date(now));
        }
        if (!fallback.contentEquals(clock.getText())) clock.setText(fallback);
    }

    private static void attachControlCenterHeaderClock(Object controller) {
        try {
            if (!ControlCenterClock.needsHeaderClock(MainModule.mPrefs.getBoolean("system_cc_clocktweak"))) return;
            Object headerObject = XposedHelpers.getObjectField(controller, "mView");
            if (!(headerObject instanceof ViewGroup header)) return;
            if (Boolean.TRUE.equals(ModuleHelper.getViewInfo(header, "ccClockAttached"))) return;
            Object dateObject = XposedHelpers.getObjectField(controller, "dateView");
            if (!(dateObject instanceof View dateView)) return;
            Context context = header.getContext();
            Object clockController = null;
            try {
                clockController = XposedHelpers.getObjectField(dateView, "mMiuiStatusBarClockController");
            } catch (Throwable ignored) {
            }
            final Object controllerRef = clockController;
            final String customFormat = getClockPrefString("system_cc_clock_customformat", "");
            final TextView clock = new TextView(context);
            clock.setId(View.generateViewId());
            clock.setIncludeFontPadding(false);
            clock.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            boolean dualRows = customFormat.contains("\n");
            clock.setSingleLine(!dualRows);
            if (dualRows) {
                clock.setMaxLines(2);
                clock.setLineSpacing(0, 0.85f);
            }
            Resources res = context.getResources();
            float density = res.getDisplayMetrics().density;
            int storedFontSize = MainModule.mPrefs.getInt("system_cc_clock_fontsize", ControlCenterClock.DEFAULT_FONT_SIZE);
            int nativeSizeId = res.getIdentifier("shade_header_notification_clock_text_size", "dimen", "com.android.systemui");
            float nativePx = nativeSizeId != 0 ? res.getDimensionPixelSize(nativeSizeId) : 48f * density;
            float textPx = ControlCenterClock.fontSizePx(storedFontSize, nativePx, density);
            clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, textPx);
            if (MainModule.mPrefs.getBoolean("system_qs_force_systemfonts")) {
                clock.setTypeface(Typeface.DEFAULT);
            } else {
                clock.setTypeface(Typeface.create("mipro-normal", Typeface.NORMAL));
            }
            int colorId = res.getIdentifier("qs_control_header_clock_color", "color", "com.android.systemui");
            try {
                clock.setTextColor(colorId != 0 ? res.getColor(colorId, context.getTheme()) : Color.WHITE);
            } catch (Throwable t) {
                clock.setTextColor(Color.WHITE);
            }
            final Handler clockHandler = new Handler(context.getMainLooper());
            final Runnable tick = new Runnable() {
                @Override
                public void run() {
                    updateControlCenterClockText(clock, controllerRef, customFormat);
                    long delay = 1000 - java.lang.System.currentTimeMillis() % 1000;
                    clockHandler.postDelayed(this, Math.max(0, delay));
                }
            };
            clock.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                    clockHandler.removeCallbacks(tick);
                    clockHandler.post(tick);
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    clockHandler.removeCallbacks(tick);
                }
            });
            updateControlCenterClockText(clock, controllerRef, customFormat);
            header.addView(clock, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            View.OnLayoutChangeListener positionListener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                    positionControlCenterClock(clock, header, dateView);
            header.addOnLayoutChangeListener(positionListener);
            clock.addOnLayoutChangeListener(positionListener);
            dateView.addOnLayoutChangeListener(positionListener);
            header.post(() -> positionControlCenterClock(clock, header, dateView));
            ModuleHelper.setViewInfo(header, "ccClockAttached", true);
            XposedHelpers.log("Nuwa control center header clock attached; view=TextView format=" + customFormat
                    + " sizePx=" + Math.round(textPx) + " center="
                    + MainModule.mPrefs.getBoolean("system_cc_clock_centeralign") + " offset="
                    + MainModule.mPrefs.getInt("system_cc_clock_verticaloffset", ControlCenterClock.DEFAULT_VERTICAL_OFFSET)
                    + " initial=" + clock.getText());
        } catch (Throwable t) {
            XposedHelpers.log("CC clock view attach failed: " + t.getClass().getSimpleName());
            XposedHelpers.log(t);
        }
    }

    public static void CCClockTweakHook(PackageReadyParam lpparam) {
        int ccClockSize = MainModule.mPrefs.getInt("system_cc_clock_fontsize", 9);
        if (ccClockSize > 9) {
            MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "shade_header_notification_clock_text_size", ccClockSize);
        }
        MethodHook ccClockHook = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                TextView clock = (TextView)XposedHelpers.getObjectField(param.getThisObject(), "mBigTime");
                boolean ccClockTweak = MainModule.mPrefs.getBoolean("system_cc_clocktweak");
                boolean useSystemFonts = MainModule.mPrefs.getBoolean("system_qs_force_systemfonts");
                if (ccClockTweak) {
                    int defaultVerticalOffset = 10;
                    int verticalOffset = MainModule.mPrefs.getInt("system_cc_clock_verticaloffset", defaultVerticalOffset);
                    clock.setTranslationY(Helpers.dp2px(verticalOffset - defaultVerticalOffset));
                }
                if (useSystemFonts) {
                    clock.setTypeface(Typeface.DEFAULT);
                }
            }
        };
        Class<?> NotificationHeaderViewClass = findClass("com.android.systemui.qs.MiuiNotificationHeaderView", lpparam.getClassLoader());
        Method updateResourcesMethod = ModuleHelper.findFirstMethodByName(NotificationHeaderViewClass, "updateResources");
        if (updateResourcesMethod != null) {
            ModuleHelper.hookMethod(updateResourcesMethod, ccClockHook);
        }
        final ClassLoader loader = lpparam.getClassLoader();
        if (MainModule.mPrefs.getBoolean("system_cc_clocktweak")) {
            ModuleHelper.hookAllConstructors(
                    "com.android.systemui.controlcenter.shade.ControlCenterHeaderController", loader,
                    new MethodHook() {
                        @Override
                        protected void after(final MethodHookParam param) {
                            attachControlCenterHeaderClock(param.getThisObject());
                        }
                    });
        }
    }
    public static void CCClockCenterAlignHook(PackageReadyParam lpparam) {
        boolean centerClock = MainModule.mPrefs.getBoolean("system_cc_clock_centeralign");
        boolean centerDate = !MainModule.mPrefs.getBoolean("system_drawer_hidedate") && MainModule.mPrefs.getBoolean("system_drawer_date_centeralign");
        MethodHook ccClockHook = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                TextView clock = (TextView)XposedHelpers.getObjectField(param.getThisObject(), "mBigTime");
                int mPolicyVisibility = XposedHelpers.getIntField(clock, "mPolicyVisibility");
                LinearLayout clockContainer = (LinearLayout) XposedHelpers.getObjectField(param.getThisObject(), "mNotificationHeaderClockContainer");
                if (mPolicyVisibility == 0 || mPolicyVisibility == 4) {
                    clockContainer.setGravity(Gravity.CENTER_HORIZONTAL);
                }
                else {
                    clockContainer.setGravity(Gravity.START);
                }
            }
        };
        if (centerClock) {
            ModuleHelper.findAndHookMethod("com.android.systemui.qs.MiuiNotificationHeaderView", lpparam.getClassLoader(), "updateLayout", ccClockHook);
        }
        MethodHook clockMarginHook = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (centerClock) {
                    TextView clock = (TextView)XposedHelpers.getObjectField(param.getThisObject(), "mBigTime");
                    LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) clock.getLayoutParams();
                    lp.leftMargin = 0;
                    clock.setLayoutParams(lp);

                    Object mWeatherCity = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mWeatherCity");
                    if (!ModuleHelper.NOT_EXIST_SYMBOL.equals(mWeatherCity)) {
                        ViewGroup weatherContainer = (ViewGroup) ((View) mWeatherCity).getParent();
                        weatherContainer.setVisibility(View.GONE);
                    }
                }
                if (centerDate) {
                    TextView dateView = (TextView)XposedHelpers.getObjectField(param.getThisObject(), "mDateView");
                    LinearLayout dateContainer = (LinearLayout) dateView.getParent();
                    dateContainer.setGravity(Gravity.CENTER_HORIZONTAL);
                }
            }
        };
        ModuleHelper.findAndHookMethod("com.android.systemui.qs.MiuiNotificationHeaderView", lpparam.getClassLoader(), "onFinishInflate", clockMarginHook);
    }

    public static void DrawerBlurRatioHook(PackageReadyParam lpparam) {
        final int[] mCustomBlurModifier = {0};
        ModuleHelper.hookAllConstructors("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                mCustomBlurModifier[0] = MainModule.mPrefs.getInt("system_drawer_blur", 100);
                ModuleHelper.observePreferenceChange(new ModuleHelper.PreferenceObserver() {
                    public void onChange(String key) {
                        if (key.contains("system_drawer_blur")) {
                            mCustomBlurModifier[0] = MainModule.mPrefs.getInt("system_drawer_blur", 100);
                        }
                    }
                });
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.NotificationShadeDepthController$updateBlurCallback$1", lpparam.getClassLoader(), "doFrame", long.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Object parentCtrl = XposedHelpers.getSurroundingThis(param.getThisObject());
                Object mBlurUtils = XposedHelpers.getObjectField(parentCtrl, "blurUtilsExt");
                XposedHelpers.setAdditionalInstanceField(mBlurUtils, "mCustomBlurModifier", mCustomBlurModifier[0]);
            }
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Object parentCtrl = XposedHelpers.getSurroundingThis(param.getThisObject());
                Object mBlurUtils = XposedHelpers.getObjectField(parentCtrl, "blurUtilsExt");
                XposedHelpers.removeAdditionalInstanceField(mBlurUtils, "mCustomBlurModifier");
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.policy.BlurUtilsExt", lpparam.getClassLoader(), "applyBlur", View.class, float.class, boolean.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Object multiplier = XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "mCustomBlurModifier");
                if (multiplier != null) {
                    float ratio = (float) param.getArgs()[1];
                    float newRatio = ratio * (int)multiplier / 100f;
                    param.getArgs()[1] = newRatio;
                }
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.controlcenter.phone.ControlPanelWindowManager", lpparam.getClassLoader(), "setBlurRatio", float.class, boolean.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.getArgs()[0] = (float)param.getArgs()[0] * mCustomBlurModifier[0] / 100f;
            }
        });
    }

    public static void ChargeAnimationHook(PackageReadyParam lpparam) {
        int timeout = MainModule.mPrefs.getInt("system_chargeanimtime", 20) * 1000;
        ModuleHelper.findAndHookMethod("com.miui.charge.container.MiuiChargeAnimationView", lpparam.getClassLoader(), "getAnimationDuration", HookerClassHelper.returnConstant(timeout));
    }
    private static volatile float brightnessMaximum = 1.0f;
    private static volatile float brightnessMinimum = 0f;
    private static volatile int GAMMA_SPACE_MAX = -1;

    private static float autoBrightnessBound(Object controller, String fieldName, float fallback) {
        Object value = ModuleHelper.getObjectFieldSilently(controller, fieldName);
        if (value instanceof Float f && Float.isFinite(f)) return f;
        if (value instanceof Integer i) return i.floatValue();
        return fallback;
    }

    private static Float convertedLinearLimit(int percent, float envMin, float envMax,
                                              Class<?> brightnessUtils, int gammaMax) {
        if (!Float.isFinite(envMin) || !Float.isFinite(envMax) || envMin < 0f || envMax > 1f || envMin > envMax) {
            return null;
        }
        try {
            int gamma = Math.max(0, Math.min(gammaMax, Math.round(percent / 100f * gammaMax)));
            Object converted = XposedHelpers.callStaticMethod(brightnessUtils, "convertGammaToLinearFloat",
                    gamma, envMin, envMax);
            if (!(converted instanceof Float linear) || !Float.isFinite(linear)) return null;
            return linear;
        } catch (Throwable t) {
            return null;
        }
    }

    private static float applyAutoBrightnessRange(float val, Object controller, Class<?> brightnessUtils) {
        if (!Float.isFinite(val) || val < 0f) return val;
        if (GAMMA_SPACE_MAX <= 0) {
            try {
                GAMMA_SPACE_MAX = XposedHelpers.getStaticIntField(brightnessUtils, "GAMMA_SPACE_MAX");
            } catch (Throwable t) {
                return val;
            }
        }
        boolean limitMin = MainModule.mPrefs.getBoolean("system_autobrightness_limitmin");
        boolean limitMax = MainModule.mPrefs.getBoolean("system_autobrightness_limitmax");
        if (!limitMin && !limitMax) return val;
        float envMin = autoBrightnessBound(controller, "mScreenBrightnessRangeMinimum", brightnessMinimum);
        float envMax = autoBrightnessBound(controller, "mScreenBrightnessRangeMaximum", brightnessMaximum);
        Float min = limitMin ? convertedLinearLimit(
                MainModule.mPrefs.getInt("system_autobrightness_min", 25), envMin, envMax,
                brightnessUtils, GAMMA_SPACE_MAX) : null;
        Float max = limitMax ? convertedLinearLimit(
                MainModule.mPrefs.getInt("system_autobrightness_max", 75), envMin, envMax,
                brightnessUtils, GAMMA_SPACE_MAX) : null;
        if ((limitMin && min == null) || (limitMax && max == null)) return val;
        return AutoRange.limit(val, min, max);
    }

    public static void AutoBrightnessRangeHook(SystemServerStartingParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        final Class<?> brightnessUtils = findClassIfExists(
                "com.miui.server.input.knock.checker.KnockGestureHorizontalBrightness$BrightnessUtils", loader);
        if (brightnessUtils == null) return;
        MethodHook automaticHook = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (param.getResult() instanceof Float val) {
                    param.setResult(applyAutoBrightnessRange(val, param.getThisObject(), brightnessUtils));
                }
            }
        };
        ModuleHelper.findAndHookMethodSilently("com.android.server.display.AutomaticBrightnessController",
                loader, "clampScreenBrightness", float.class, automaticHook);
        ModuleHelper.findAndHookMethodSilently("com.android.server.display.DisplayPowerController",
                loader, "clampScreenBrightness", float.class, new MethodHook() {
                    @Override
                    protected void after(final MethodHookParam param) throws Throwable {
                        if (!(param.getResult() instanceof Float val)) return;
                        Object strategy = ModuleHelper.getObjectFieldSilently(
                                param.getThisObject(), "mAutomaticBrightnessStrategy");
                        boolean auto = false;
                        if (strategy != null && strategy != ModuleHelper.NOT_EXIST_SYMBOL) {
                            Object use = ModuleHelper.callMethodSilently(strategy, "shouldUseAutoBrightness");
                            if (use instanceof Boolean b) auto = b;
                            else auto = Boolean.TRUE.equals(ModuleHelper.getObjectFieldSilently(strategy, "mUseAutoBrightness"));
                        }
                        if (!auto) return;
                        param.setResult(applyAutoBrightnessRange(val, param.getThisObject(), brightnessUtils));
                    }
                });
        ModuleHelper.findAndHookMethodSilently("com.android.server.MiuiUiModeManagerServiceStubImpl",
                loader, "updateAlpha", Context.class, float.class, float.class, float.class, new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) throws Throwable {
                        if (param.getArgsCount() >= 4 && param.getArgs()[3] instanceof Float min
                                && param.getArgs()[2] instanceof Float max) {
                            brightnessMinimum = min;
                            brightnessMaximum = max;
                        }
                    }
                });
    }

    public static void AutoBrightnessAfterScreenOffHook(SystemServerStartingParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        ModuleHelper.findAndHookMethodSilently("com.android.server.display.DisplayPowerController",
                loader, "setScreenState", int.class, int.class, boolean.class, new MethodHook() {
                    @Override
                    protected void before(final MethodHookParam param) throws Throwable {
                        boolean candidate = false;
                        Object controller = param.getThisObject();
                        try {
                            int next = (Integer) param.getArgs()[0];
                            boolean reportOnly = (Boolean) param.getArgs()[2];
                            Object strategy = ModuleHelper.getObjectFieldSilently(
                                    controller, "mAutomaticBrightnessStrategy");
                            boolean auto = false;
                            if (strategy != null && strategy != ModuleHelper.NOT_EXIST_SYMBOL) {
                                Object use = ModuleHelper.callMethodSilently(strategy, "shouldUseAutoBrightness");
                                if (use instanceof Boolean b) auto = b;
                                else auto = Boolean.TRUE.equals(ModuleHelper.getObjectFieldSilently(strategy, "mUseAutoBrightness"));
                            }
                            int previous = -1;
                            Object powerState = ModuleHelper.getObjectFieldSilently(controller, "mPowerState");
                            if (powerState != null && powerState != ModuleHelper.NOT_EXIST_SYMBOL) {
                                Object state = ModuleHelper.callMethodSilently(powerState, "getScreenState");
                                if (state instanceof Integer i) previous = i;
                                else {
                                    Object fallback = ModuleHelper.getObjectFieldSilently(powerState, "mScreenState");
                                    if (fallback instanceof Integer i) previous = i;
                                }
                            }
                            candidate = previous >= 0 && AutoRange.reset(auto, reportOnly, previous, next);
                        } catch (Throwable t) {
                            XposedHelpers.log("Auto brightness off reset probe: " + t.getClass().getSimpleName());
                        }
                        XposedHelpers.setAdditionalInstanceField(controller, "nuwaAutoResetCandidate", candidate);
                    }

                    @Override
                    protected void after(final MethodHookParam param) throws Throwable {
                        Object controller = param.getThisObject();
                        Object candidate = XposedHelpers.removeAdditionalInstanceField(controller, "nuwaAutoResetCandidate");
                        if (!Boolean.TRUE.equals(candidate)) return;
                        try {
                            Object powerState = ModuleHelper.getObjectFieldSilently(controller, "mPowerState");
                            Object state = powerState == null || powerState == ModuleHelper.NOT_EXIST_SYMBOL
                                    ? null : ModuleHelper.callMethodSilently(powerState, "getScreenState");
                            if (!(state instanceof Integer current) || current != 1) return;
                            Object automatic = ModuleHelper.getObjectFieldSilently(controller, "mAutomaticBrightnessController");
                            if (automatic == null || automatic == ModuleHelper.NOT_EXIST_SYMBOL) return;
                            XposedHelpers.callMethod(automatic, "resetShortTermModel");
                        } catch (Throwable t) {
                            XposedHelpers.log("Auto brightness off reset: " + t.getClass().getSimpleName());
                        }
                    }
                });
    }

    public static void NoVersionCheckHook(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.server.pm.PackageManagerServiceUtils", lpparam.getClassLoader(), "checkDowngrade", HookerClassHelper.DO_NOTHING);
    }

    public static void ColorizeNotificationCardHook(PackageReadyParam lpparam) {
        Class<?> ColorScheme = findClass("com.android.systemui.monet.ColorScheme", lpparam.getClassLoader());
        Object contentStyle = null;
        Class<?> MonetStyle = findClassIfExists("com.android.systemui.monet.Style", lpparam.getClassLoader());
        Object[] styles = MonetStyle.getEnumConstants();
        for (Object o:styles) {
//                if (o.toString().contains("VIBRANT")) {
//                if (o.toString().contains("TONAL_SPOT")) {
            if (o.toString().contains("CONTENT")) {
                contentStyle = o;
                break;
            }
        }
        Object finalContentStyle = contentStyle;

        ModuleHelper.findAndHookConstructor("android.app.Notification$Builder", lpparam.getClassLoader(), Context.class, Notification.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (param.getArgs()[1] != null) {
                    Notification mN = (Notification) param.getArgs()[1];
                    if (XposedHelpers.getAdditionalInstanceField(mN, "mPrimaryTextColor") != null) {
                        Object builder = param.getThisObject();
                        Object mParams = XposedHelpers.getObjectField(builder, "mParams");
                        XposedHelpers.callMethod(builder, "getColors", mParams);
                        Object mColors = XposedHelpers.getObjectField(builder, "mColors");
                        XposedHelpers.setObjectField(mColors, "mProtectionColor", XposedHelpers.getAdditionalInstanceField(mN, "mProtectionColor"));
                        XposedHelpers.setObjectField(mColors, "mPrimaryTextColor", XposedHelpers.getAdditionalInstanceField(mN, "mPrimaryTextColor"));
                        XposedHelpers.setObjectField(mColors, "mSecondaryTextColor", XposedHelpers.getAdditionalInstanceField(mN, "mSecondaryTextColor"));
                    }
                }
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.row.MiuiExpandableNotificationRow", lpparam.getClassLoader(), "updateBlurBg", int.class, int.class, boolean.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                param.getArgs()[2] = false;
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.row.ExpandableNotificationRow", lpparam.getClassLoader(), "onNotificationUpdated", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Object mEntry = XposedHelpers.getObjectField(param.getThisObject(), "mEntry");
                if (mEntry != null) {
                    Object mSbn = XposedHelpers.getObjectField(mEntry, "mSbn");
                    Notification notify = (Notification) XposedHelpers.callMethod(mSbn, "getNotification");
                    Object overflowColor = XposedHelpers.getAdditionalInstanceField(notify, "mSecondaryTextColor");
                    if (overflowColor != null) {
                        XposedHelpers.setObjectField(param.getThisObject(), "mNotificationColor", overflowColor);
                    }
                    Object mNotifyBackgroundColor = XposedHelpers.getAdditionalInstanceField(notify, "mNotifyBackgroundColor");
                    if (mNotifyBackgroundColor != null) {
                        int bgColor = (int) mNotifyBackgroundColor;
                        int mCurrentBackgroundTint = XposedHelpers.getIntField(param.getThisObject(), "mCurrentBackgroundTint");
                        if (mCurrentBackgroundTint != bgColor) {
                            bgColor = Color.argb(158, Color.red(bgColor), Color.green(bgColor), Color.blue(bgColor));
                            XposedHelpers.callMethod(param.getThisObject(), "setBackgroundTintColor", bgColor);
                        }
                    }
                }
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.row.NotificationBackgroundView", lpparam.getClassLoader(), "setTint", int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if ((int)param.getArgs()[0] == 0) {
                    param.returnAndSkip(null);
                }
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.row.wrapper.NotificationViewWrapper", lpparam.getClassLoader(), "getCustomBackgroundColor", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.returnAndSkip(XposedHelpers.getObjectField(param.getThisObject(), "mBackgroundColor"));
            }
        });

        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.row.NotificationContentView", lpparam.getClassLoader(), "updateAllSingleLineViews", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Object mEntry = XposedHelpers.getObjectField(param.getThisObject(), "mNotificationEntry");
                Object singleLineView = XposedHelpers.getObjectField(param.getThisObject(), "mSingleLineView");
                if (mEntry != null && singleLineView != null) {
                    Object mSbn = XposedHelpers.getObjectField(mEntry, "mSbn");
                    Notification mN = (Notification) XposedHelpers.callMethod(mSbn, "getNotification");
                    if (XposedHelpers.getAdditionalInstanceField(mN, "mSecondaryTextColor") != null) {
                        LinearLayout hybridNotificationView = (LinearLayout) singleLineView;
                        TextView mTitleView = (TextView) XposedHelpers.getObjectField(hybridNotificationView, "mTitleView");
                        TextView mTextView = (TextView) XposedHelpers.getObjectField(hybridNotificationView, "mTextView");
                        mTitleView.setTextColor((int)XposedHelpers.getAdditionalInstanceField(mN, "mPrimaryTextColor"));
                        mTextView.setTextColor((int)XposedHelpers.getAdditionalInstanceField(mN, "mSecondaryTextColor"));
                    }
                }
                }
        });

        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.notification.row.NotificationContentInflaterInjector", lpparam.getClassLoader(), "handle3thThemeColor", new MethodHook() {
            private Object sAppIconManager = null;
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Notification.Builder builder = (Notification.Builder) param.getArgs()[1];
                Notification mN = (Notification) XposedHelpers.getObjectField(builder, "mN");
                if ((boolean)XposedHelpers.callMethod(mN, "isColorized")) return;
                if ((boolean)XposedHelpers.callMethod(mN, "isMediaNotification")) return;
                ApplicationInfo applicationInfo = mN.extras.getParcelable("android.appInfo");
                if (applicationInfo == null) {
                    return;
                }
                Context mContext = (Context) param.getArgs()[0];
                String pkgName = applicationInfo.packageName;
                int opt = MainModule.mPrefs.getStringAsInt("system_colorizenotifs", 1);
                boolean isSelected = MainModule.mPrefs.getStringSet("system_colorizenotifs_apps").contains(pkgName);
                if (opt == 2 && !isSelected || opt == 3 && isSelected) {
                    XposedHelpers.callMethod(builder, "makeNotificationGroupHeader");
                    if (sAppIconManager == null) {
                        sAppIconManager = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.miui.systemui.graphics.AppIconsManager");
                    }
                    int userId = ModuleHelper.getUserId();
                    Bitmap notifyIcon = (Bitmap) XposedHelpers.callMethod(sAppIconManager, "getAppIconBitmap", userId, pkgName);
                    WallpaperColors wc = WallpaperColors.fromBitmap(notifyIcon);
                    int primaryColor = wc.getPrimaryColor().toArgb();
                    float lux = Color.luminance(primaryColor);
                    if (lux > 0.9) {
                        Color secColor = wc.getSecondaryColor();
                        if (secColor != null) {
                            primaryColor = secColor.toArgb();
                        }
                    }
                    Object cs;
                    boolean dark = mContext.getResources().getConfiguration().isNightModeActive();
                    cs = XposedHelpers.newInstance(ColorScheme, primaryColor, dark, finalContentStyle, 0.0f);
                    Object paletteAccent1 = XposedHelpers.getObjectField(cs, "mAccent1");
                    List<Integer> accent1 = (List<Integer>) XposedHelpers.getObjectField(paletteAccent1, "allShades");
                    Object paletteN1 = XposedHelpers.getObjectField(cs, "mNeutral1");
                    List<Integer> n1 = (List<Integer>) XposedHelpers.getObjectField(paletteN1, "allShades");
                    Object paletteN2 = XposedHelpers.getObjectField(cs, "mNeutral2");
                    List<Integer> n2 = (List<Integer>) XposedHelpers.getObjectField(paletteN2, "allShades");

                    int bgColor = accent1.get(dark ? 5 : 6);
                    Object mParams = XposedHelpers.getObjectField(builder, "mParams");
                    XposedHelpers.callMethod(mParams, "reset");
                    XposedHelpers.callMethod(builder, "getColors", mParams);
                    Object mColors = XposedHelpers.getObjectField(builder, "mColors");
                    int mProtectionColor = ColorUtils.blendARGB(n1.get(1), bgColor, 0.7f);
                    int mPrimaryTextColor = n1.get(dark ? 1 : 10);
                    int mSecondaryTextColor = n2.get(dark ? 3 : 8);
                    XposedHelpers.setObjectField(mColors, "mProtectionColor", mProtectionColor);
                    XposedHelpers.setAdditionalInstanceField(mN, "mProtectionColor", mProtectionColor);
                    XposedHelpers.setObjectField(mColors, "mPrimaryTextColor", mPrimaryTextColor);
                    XposedHelpers.setAdditionalInstanceField(mN, "mPrimaryTextColor", mPrimaryTextColor);
                    XposedHelpers.setObjectField(mColors, "mSecondaryTextColor", mSecondaryTextColor);
                    XposedHelpers.setAdditionalInstanceField(mN, "mSecondaryTextColor", mSecondaryTextColor);
                    XposedHelpers.setAdditionalInstanceField(mN, "mNotifyBackgroundColor", bgColor);
                    param.returnAndSkip(null);
                }
            }
        });

        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.notification.row.NotificationContentInflaterInjector", lpparam.getClassLoader(), "createRemoteViews", new MethodHook() {
            private int titleResId = 0;
            private int subTextResId = 0;
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Class<?> NotificationHelper = findClass("com.miui.systemui.notification.NotificationSettingsHelper", lpparam.getClassLoader());
                boolean miuiStyle = false;
                Notification.Builder builder = (Notification.Builder) param.getArgs()[1];
                Notification notification = builder.getNotification();
                if ((boolean)XposedHelpers.callMethod(notification, "isMediaNotification")) return;
                boolean isFoldEntrance = notification.extras.getBoolean("miui_unimportant", false);
                boolean showMiuiStyle = (boolean) XposedHelpers.callStaticMethod(NotificationHelper, "showMiuiStyle");
                if (showMiuiStyle || isFoldEntrance) {
                    Notification.Style style = builder.getStyle();
                    miuiStyle = style == null || (style instanceof Notification.BigPictureStyle) || (style instanceof Notification.BigTextStyle) || (style instanceof Notification.InboxStyle);
                }
                if (miuiStyle) {
                    Object inflationProgress = param.getResult();
                    Context mContext = (Context) param.getArgs()[param.getArgs().length - 1];
                    if (titleResId == 0) {
                        titleResId = mContext.getResources().getIdentifier("title", "id", "com.android.systemui");
                        subTextResId = mContext.getResources().getIdentifier("text", "id", "com.android.systemui");
                    }
                    List<String> contents = List.of("newPublicView", "newContentView", "newExpandedView");
                    for (String contentType:contents) {
                        RemoteViews baseContent = (RemoteViews) XposedHelpers.getObjectField(inflationProgress, contentType);
                        if (baseContent != null && XposedHelpers.getAdditionalInstanceField(notification, "mPrimaryTextColor") != null) {
                            baseContent.setTextColor(titleResId, (int)XposedHelpers.getAdditionalInstanceField(notification, "mPrimaryTextColor"));
                            baseContent.setTextColor(subTextResId, (int)XposedHelpers.getAdditionalInstanceField(notification, "mSecondaryTextColor"));
                        }
                    }
                }
            }
        });
    }

    public static void QSHapticHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.systemui.qs.tileimpl.QSTileImpl", lpparam.getClassLoader(), "click", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                try {
                    Object mState = XposedHelpers.callMethod(param.getThisObject(), "getState");
                    int state = mState == null ? 0 : XposedHelpers.getIntField(mState, "state");
                    Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                    if (mContext == null) return;
                    boolean ignoreSystem = MainModule.mPrefs.getBoolean("system_qshaptics_ignore");
                    int mode = MainModule.mPrefs.getStringAsInt("system_qshaptics", 1);
                    boolean systemOn = Settings.System.getInt(mContext.getContentResolver(),
                            "haptic_feedback_enabled", 1) != 0;
                    int action = TileAction.haptic(mode, state, systemOn, ignoreSystem);
                    if (action == 2 || action == 3) {
                        final Context delayedContext = mContext;
                        final int delayedAction = action;
                        final int delayedMode = mode;
                        final boolean delayedIgnore = ignoreSystem;
                        try {
                            android.util.Log.e("ButianHaptic", "ButianHaptic schedule mode=" + delayedMode
                                    + " state=" + state + " systemOn=" + systemOn
                                    + " ignore=" + delayedIgnore + " action=" + delayedAction + " delayMs=180");
                        } catch (Throwable ignoredLog) {
                        }
                        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    android.util.Log.e("ButianHaptic", "ButianHaptic delayed run mode="
                                            + delayedMode + " ignore=" + delayedIgnore + " action=" + delayedAction);
                                } catch (Throwable ignoredLog) {
                                }
                                try {
                                    // MIUI's legacy constants are swapped relative to their sensory result:
                                    // isStrong=true -> LONG_PRESS -> CLICK(0,.625); false -> VIRTUAL_KEY -> HEAVY_CLICK(5,1).
                                    if (delayedAction == 2) {
                                        Helpers.performStrongVibration(delayedContext, delayedIgnore);
                                    } else {
                                        Helpers.performLightVibration(delayedContext, delayedIgnore);
                                    }
                                    try {
                                        android.util.Log.e("ButianHaptic", "ButianHaptic delayed returned mode="
                                                + delayedMode + " action=" + delayedAction);
                                    } catch (Throwable ignoredLog) {
                                    }
                                } catch (Throwable t) {
                                    XposedHelpers.log("Quick tile haptic delayed: " + t.getClass().getSimpleName());
                                }
                            }
                        }, 180L);
                    }
                } catch (Throwable t) {
                    XposedHelpers.log("Quick tile haptic: " + t.getClass().getSimpleName());
                }
            }
        });
    }

    public static void ShowNotificationsAfterUnlockHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.notification.interruption.KeyguardNotificationVisibilityProviderImpl", lpparam.getClassLoader(), "shouldHideNotification", new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                Object notification = XposedHelpers.getObjectField(param.getArgs()[0], "mSbn");
                XposedHelpers.setObjectField(notification, "mHasShownAfterUnlock", false);
            }
        });
    }

    public static void NotificationRowMenuHook(PackageReadyParam lpparam) {
        int appInfoIconResId = MainModule.resHooks.addFakeResource("ic_appinfo", R.drawable.ic_appinfo12, "drawable");
        int forceCloseIconResId = MainModule.resHooks.addFakeResource("ic_forceclose", R.drawable.ic_forceclose12, "drawable");
        int openInFwIconResId = MainModule.resHooks.addFakeResource("ic_openinfw", R.drawable.ic_openinfw, "drawable");
        int appInfoDescId = MainModule.resHooks.addFakeResource("miui_notification_menu_appinfo_title", R.string.system_notifrowmenu_appinfo, "string");
        int forceCloseDescId = MainModule.resHooks.addFakeResource("miui_notification_menu_forceclose_title", R.string.system_notifrowmenu_forceclose, "string");
        int openInFwDescId = MainModule.resHooks.addFakeResource("miui_notification_menu_openinfw_title", R.string.system_notifrowmenu_openinfw, "string");
        MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "notification_menu_icon_padding", 0);
        MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "miui_notification_modal_menu_margin_left_right", 3);
        MainModule.resHooks.setThemeValueReplacement("com.android.systemui", "dimen", "miui_notification_modal_menu_icon_bg_size", 50);

        Class<?> MiuiNotificationMenuItem = findClassIfExists("com.android.systemui.statusbar.notification.row.MiuiNotificationMenuRow$MiuiNotificationMenuItem", lpparam.getClassLoader());
        if (MiuiNotificationMenuItem == null) return;
        final java.util.WeakHashMap<Object, RowMenuInjection> injections = new java.util.WeakHashMap<>();
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.row.MiuiNotificationMenuRow", lpparam.getClassLoader(), "createMenuViews", boolean.class, new MethodHook() {
            @Override
            @SuppressWarnings("unchecked")
            protected void after(final MethodHookParam param) throws Throwable {
                Object menu = param.getThisObject();
                RowMenuInjection previous = injections.remove(menu);
                try {
                    Context mContext = (Context) XposedHelpers.getObjectField(menu, "mContext");
                    ArrayList<Object> mMenuItems = (ArrayList<Object>) XposedHelpers.getObjectField(menu, "mMenuItems");
                    LinearLayout mMenuContainer = (LinearLayout) XposedHelpers.getObjectField(menu, "mMenuContainer");
                    if (mContext == null || mMenuItems == null || mMenuContainer == null) {
                        if (previous != null && mMenuItems != null && mMenuContainer != null) {
                            previous.removeFrom(mMenuItems, mMenuContainer);
                        }
                        return;
                    }
                    if (previous != null) previous.removeFrom(mMenuItems, mMenuContainer);

                    Object row = XposedHelpers.getObjectField(menu, "mParent");
                    if (row == null) return;
                    StatusBarNotification notification = NotificationCompatibility.notificationFromRow(row);
                    if (notification == null) return;
                    String pkgName = notification.getPackageName();
                    if (!ChannelTarget.validPackage(pkgName)) return;

                    Object infoBtn = null;
                    Object forceCloseBtn = null;
                    Object openFwBtn = null;
                    Constructor<?> MenuItem = MiuiNotificationMenuItem.getConstructors()[0];
                    try {
                        infoBtn = MenuItem.newInstance(mContext, appInfoDescId, null, appInfoIconResId);
                        forceCloseBtn = MenuItem.newInstance(mContext, forceCloseDescId, null, forceCloseIconResId);
                        openFwBtn = MenuItem.newInstance(mContext, openInFwDescId, null, openInFwIconResId);
                    } catch (Throwable t1) {
                        XposedHelpers.log(t1);
                    }
                    if (infoBtn == null || forceCloseBtn == null || openFwBtn == null) return;
                    View mInfoBtn = (View) XposedHelpers.callMethod(infoBtn, "getMenuView");
                    View mForceCloseBtn = null;
                    if (!"android".equals(pkgName)) {
                        mForceCloseBtn = (View) XposedHelpers.callMethod(forceCloseBtn, "getMenuView");
                    }
                    View mOpenFwBtn = (View) XposedHelpers.callMethod(openFwBtn, "getMenuView");
                    if (mInfoBtn == null || mOpenFwBtn == null) return;
                    final View finalMForceCloseBtn = mForceCloseBtn;
                    View.OnClickListener itemClick = view -> handleNotificationRowMenuClick(menu, view,
                            mInfoBtn, finalMForceCloseBtn, mOpenFwBtn, lpparam.getClassLoader());
                    mInfoBtn.setOnClickListener(itemClick);
                    mOpenFwBtn.setOnClickListener(itemClick);
                    if (finalMForceCloseBtn != null) finalMForceCloseBtn.setOnClickListener(itemClick);
                    int menuMargin = XposedHelpers.getIntField(menu, "mMenuMargin");
                    mMenuItems.add(infoBtn);
                    mMenuItems.add(forceCloseBtn);
                    mMenuItems.add(openFwBtn);
                    RowMenuInjection injection = new RowMenuInjection(infoBtn, forceCloseBtn, openFwBtn,
                            mInfoBtn, finalMForceCloseBtn, mOpenFwBtn);
                    injections.put(menu, injection);
                    LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
                    layoutParams.leftMargin = menuMargin * 2;
                    layoutParams.rightMargin = menuMargin * 2;
                    mMenuContainer.addView(mInfoBtn);
                    if (finalMForceCloseBtn != null) mMenuContainer.addView(finalMForceCloseBtn);
                    mMenuContainer.addView(mOpenFwBtn);
                    int titleId = mContext.getResources().getIdentifier("modal_menu_title", "id", "com.android.systemui");
                    int panelWidth = mContext.getResources().getDisplayMetrics().widthPixels;
                    int menuWidth = (panelWidth / mMenuItems.size()) - (menuMargin * 2);
                    mMenuItems.forEach(new Consumer() {
                        @Override
                        public void accept(Object obj) {
                            View menuView = (View) XposedHelpers.callMethod(obj, "getMenuView");
                            if (menuView == null) return;
                            menuView.setLayoutParams(layoutParams);
                            if (menuView.findViewById(titleId) instanceof TextView title) {
                                title.setMaxWidth(menuWidth);
                            }
                        }
                    });
                } catch (Throwable e) {
                    XposedHelpers.log("Nuwa notification row menu: " + e.getClass().getSimpleName());
                }
            }
        });
    }

    private static final class RowMenuInjection {
        private final Object infoItem;
        private final Object forceCloseItem;
        private final Object openFwItem;
        private final View infoView;
        private final View forceCloseView;
        private final View openFwView;

        private RowMenuInjection(Object infoItem, Object forceCloseItem, Object openFwItem,
                                 View infoView, View forceCloseView, View openFwView) {
            this.infoItem = infoItem;
            this.forceCloseItem = forceCloseItem;
            this.openFwItem = openFwItem;
            this.infoView = infoView;
            this.forceCloseView = forceCloseView;
            this.openFwView = openFwView;
        }

        private void removeFrom(ArrayList<Object> items, LinearLayout container) {
            if (infoItem != null) items.remove(infoItem);
            if (forceCloseItem != null) items.remove(forceCloseItem);
            if (openFwItem != null) items.remove(openFwItem);
            if (infoView != null) container.removeView(infoView);
            if (forceCloseView != null) container.removeView(forceCloseView);
            if (openFwView != null) container.removeView(openFwView);
        }
    }

    private static void handleNotificationRowMenuClick(Object menu, View clicked, View infoBtn,
                                                       View forceCloseBtn, View openFwBtn,
                                                       ClassLoader loader) {
        if (clicked == null || (clicked != infoBtn && clicked != forceCloseBtn && clicked != openFwBtn)) return;
        try {
            Object row = NotificationCompatibility.rowFromMenu(menu);
            StatusBarNotification notification = NotificationCompatibility.notificationFromRow(row);
            Context context = clicked.getContext();
            if (notification == null || context == null) return;
            if (NotificationCompatibility.isOnKeyguard(row) || NotificationCompatibility.isLocked(context)) return;
            String pkgName = notification.getPackageName();
            int user = NotificationCompatibility.userId(notification);
            if (!ChannelTarget.validPackage(pkgName) || user < 0) return;

            boolean handled;
            if (clicked == infoBtn) {
                handled = NotificationCompatibility.openInfoTarget(context, menu, clicked, pkgName, user);
            } else if (clicked == forceCloseBtn) {
                handled = forceStopNotificationApp(context, pkgName, user);
            } else {
                handled = openNotificationInFreeform(context, row, notification);
            }
            if (handled) dismissNotificationModal(loader);
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification row action: " + e.getClass().getSimpleName());
        }
    }

    private static boolean forceStopNotificationApp(Context context, String pkgName, int user) {
        if ("android".equals(pkgName)) return false;
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return false;
        try {
            if (user != 0) XposedHelpers.callMethod(am, "forceStopPackageAsUser", pkgName, user);
            else XposedHelpers.callMethod(am, "forceStopPackage", pkgName);
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification force stop unavailable: " + e.getClass().getSimpleName());
            return false;
        }
        try {
            CharSequence appName = context.getPackageManager().getApplicationLabel(
                    context.getPackageManager().getApplicationInfo(pkgName, 0));
            Toast.makeText(context, ModuleHelper.getModuleRes(context).getString(R.string.force_closed, appName),
                    Toast.LENGTH_SHORT).show();
        } catch (Throwable ignore) {}
        return true;
    }

    private static boolean openNotificationInFreeform(Context context, Object row,
                                                      StatusBarNotification notification) {
        if (NotificationCompatibility.isOnKeyguard(row)) return false;
        PendingIntent notifyIntent = notification.getNotification().contentIntent;
        if (notifyIntent == null || !notifyIntent.isActivity()) return false;
        String miniWindowPkg = notifyIntent.getCreatorPackage();
        if (!ChannelTarget.validPackage(miniWindowPkg)) return false;
        Bundle options;
        try {
            options = ModuleHelper.getFreeformOptions(context, miniWindowPkg, notifyIntent, true);
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification freeform options: " + e.getClass().getSimpleName());
            return false;
        }
        if (options == null) return false;
        try {
            notifyIntent.send(context, 0, ModuleHelper.getFreeformIntent(miniWindowPkg), null, null, null, options);
            return true;
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification freeform launch: " + e.getClass().getSimpleName());
            return false;
        }
    }

    private static void dismissNotificationModal(ClassLoader loader) {
        try {
            Object modal = ModuleHelper.getDepInstance(loader,
                    "com.android.systemui.statusbar.notification.modal.ModalController");
            if (modal != null) ModuleHelper.callMethodSilently(modal, "animExitModal", "OTHER");
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification modal exit unavailable: " + e.getClass().getSimpleName());
        }
        try {
            Object commandQueue = ModuleHelper.getDepInstance(loader,
                    "com.android.systemui.statusbar.CommandQueue");
            if (commandQueue != null) {
                ModuleHelper.callMethodSilently(commandQueue, "animateCollapsePanels", 0, false);
            }
        } catch (Throwable e) {
            XposedHelpers.log("Nuwa notification panel collapse unavailable: " + e.getClass().getSimpleName());
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean checkVibration(String pkgName, Object thisObject) {
        try {
            int opt = (int)XposedHelpers.getAdditionalInstanceField(thisObject, "mVibrationMode");
            Set<String> selectedApps = (Set<String>)XposedHelpers.getAdditionalInstanceField(thisObject, "mVibrationApps");
            boolean isSelected = selectedApps != null && selectedApps.contains(pkgName);
            return opt == 2 && !isSelected || opt == 3 && isSelected;
        } catch (Throwable t) {
            XposedHelpers.log(t);
            return false;
        }
    }

    public static void SelectiveVibrationHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.vibrator.VibratorManagerService", lpparam.getClassLoader(), "systemReady", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "mVibrationMode", Integer.parseInt(MainModule.mPrefs.getString("system_vibration", "1")));
                ModuleHelper.observePreferenceChange(new ModuleHelper.PreferenceObserver() {
                    public void onChange(String key) {
                        if (key.endsWith("system_vibration")) {
                            XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "mVibrationMode", MainModule.mPrefs.getStringAsInt("system_vibration", 1));
                        }
                    }
                });

                XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "mVibrationApps", MainModule.mPrefs.getStringSet("system_vibration_apps"));
                ModuleHelper.observePreferenceChange(new ModuleHelper.PreferenceObserver() {
                    public void onChange(String key) {
                        if (key.contains("system_vibration_apps")) {
                            XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "mVibrationApps", MainModule.mPrefs.getStringSet("system_vibration_apps"));
                        }
                    }
                });
            }
        });

        ModuleHelper.hookAllMethods("com.android.server.vibrator.VibratorManagerService", lpparam.getClassLoader(), "vibrate", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String pkgName = (String)param.getArgs()[1];
                if (pkgName == null) return;
                if (checkVibration(pkgName, param.getThisObject())) param.returnAndSkip(null);
            }
        });
    }

    public static void NoDuckingHook(SystemServerStartingParam lpparam) {
        //ModuleHelper.hookAllMethods("com.android.server.audio.PlaybackActivityMonitor", lpparam.getClassLoader(), "duckPlayers", HookerClassHelper.returnConstant(true));
        //ModuleHelper.hookAllMethods("com.android.server.audio.PlaybackActivityMonitor$DuckingManager", lpparam.getClassLoader(), "addDuck", HookerClassHelper.DO_NOTHING);
        ModuleHelper.hookAllMethods("com.android.server.audio.FocusRequester", lpparam.getClassLoader(), "handleFocusLoss", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if ((int)param.getArgs()[0] == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) param.returnAndSkip(null);
            }
        });
    }

    public static void OrientationLockHook(SystemServerStartingParam lpparam) {
        String windowClass = "com.android.server.wm.DisplayRotation";
        String rotMethod = "rotationForOrientation";
        ModuleHelper.hookAllMethods(windowClass, lpparam.getClassLoader(), rotMethod, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                //Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                //XposedHelpers.log("rotationForOrientationLw: " + param.getArgs()[0] + ", " + param.getArgs()[1] + " = " + param.getResult());
                if ((int)param.getArgs()[0] == -1) {
                    int opt = MainModule.mPrefs.getInt("qs_autorotate_state", 0);
                    int prevOrient = (int)param.getArgs()[1];
                    if (opt == 1) {
                        if (prevOrient != 0 && prevOrient != 2) prevOrient = 0;
                        if ((int)param.getResult() == 1 || (int)param.getResult() == 3) param.setResult(prevOrient);
                    } else if (opt == 2) {
                        if (prevOrient != 1 && prevOrient != 3) prevOrient = 1;
                        if ((int)param.getResult() == 0 || (int)param.getResult() == 2) param.setResult(prevOrient);
                    }
                }
            }
        });
    }

    public static void StatusBarHeightHook(PackageReadyParam lpparam) {
        int opt = MainModule.mPrefs.getInt("system_statusbarheight", 11);
        int heightDpi = opt == 11 ? 27 : opt;
        String pkgName = lpparam.getPackageName();
        ModuleHelper.replacePkgAndFrameworkValue(pkgName, "dimen", "status_bar_height_default", heightDpi);
        ModuleHelper.replacePkgAndFrameworkValue(pkgName, "dimen", "status_bar_height", heightDpi);
        ModuleHelper.replacePkgAndFrameworkValue(pkgName, "dimen", "status_bar_height_portrait", heightDpi);
        ModuleHelper.replacePkgAndFrameworkValue(pkgName, "dimen", "status_bar_height_landscape", heightDpi);
    }

//    public static void StatusBarHeightHook(SystemServerStartingParam lpparam) {
//        int opt = MainModule.mPrefs.getInt("system_statusbarheight", 11);
//        int heightDpi = opt == 11 ? 27 : opt;
//
//        MethodHook hook = new MethodHook() {
//            @Override
//            protected void before(final MethodHookParam param) throws Throwable {
//                int barHeight = (int)Helpers.dp2px(heightDpi);
//                param.returnAndSkip(barHeight);
//            }
//        };
//        ModuleHelper.hookAllMethods("com.android.internal.policy.SystemBarUtils", lpparam.getClassLoader(), "getStatusBarHeight", hook);
//        ModuleHelper.hookAllMethods("com.android.internal.policy.SystemBarUtils", lpparam.getClassLoader(), "getStatusBarHeightForRotation", hook);
//    }

    public static void HideMemoryCleanHook(PackageReadyParam lpparam, boolean isInLauncher) {
        String raClass = isInLauncher ? "com.miui.home.recents.views.RecentsContainer" : "com.android.systemui.recents.RecentsActivity";
        if (isInLauncher && findClassIfExists(raClass, lpparam.getClassLoader()) == null) return;
        ModuleHelper.findAndHookMethod(raClass, lpparam.getClassLoader(), "setupVisible", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
            ViewGroup mMemoryAndClearContainer = (ViewGroup)XposedHelpers.getObjectField(param.getThisObject(), "mMemoryAndClearContainer");
            if (mMemoryAndClearContainer != null) mMemoryAndClearContainer.setVisibility(View.GONE);
            }
        });
    }

    private static final int NOCOLOR = 0x01010101;
    private static int actionBarColor = NOCOLOR;

    private static int getActionBarColor(Window window, int oldColor) {
        if (actionBarColor != NOCOLOR) return actionBarColor;

        TypedValue outValue = new TypedValue();
        window.getContext().getTheme().resolveAttribute(android.R.attr.actionBarStyle, outValue, true);
        TypedArray abStyle = window.getContext().getTheme().obtainStyledAttributes(outValue.resourceId, new int[] { android.R.attr.background });
        Drawable bg = abStyle.getDrawable(0);
        abStyle.recycle();

        if (bg instanceof ColorDrawable)
            return ((ColorDrawable)bg).getColor();
        else
            return oldColor;
    }

    @SuppressWarnings("unchecked")
    private static void hookToolbar(Object thisObject, Drawable bg) {
        if (!(bg instanceof ColorDrawable)) return;
        actionBarColor = ((ColorDrawable)bg).getColor();
        Object mDecorToolbar = XposedHelpers.getObjectField(thisObject, "mDecorToolbar");
        ViewGroup mToolbar = (ViewGroup)XposedHelpers.getObjectField(mDecorToolbar, "mToolbar");
        Context mDecorContext = mToolbar.getRootView().getContext();
        if (mDecorContext != null) {
            WeakReference<Context> mActivityContext = (WeakReference<Context>)XposedHelpers.getObjectField(mDecorContext, "mActivityContext");
            Context mContext = mActivityContext.get();
            if (mContext != null)
                ((Activity)mContext).getWindow().setStatusBarColor(actionBarColor);
        }
    }

    private static void hookWindowDecor(Object thisObject, Drawable bg) {
        if (!(bg instanceof ColorDrawable)) return;
        actionBarColor = ((ColorDrawable)bg).getColor();
        Activity mActivity = (Activity)XposedHelpers.getObjectField(thisObject, "mActivity");
        if (mActivity != null)
            mActivity.getWindow().setStatusBarColor(actionBarColor);
    }

    public static void StatusBarBackgroundHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.internal.policy.PhoneWindow", lpparam.getClassLoader(), "generateLayout", "com.android.internal.policy.DecorView", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Window wnd = (Window)param.getThisObject();
                int mStatusBarColor = XposedHelpers.getIntField(param.getThisObject(), "mStatusBarColor");
                if (mStatusBarColor == -16777216) return;
                int newColor = getActionBarColor(wnd, mStatusBarColor);
                if (newColor != mStatusBarColor)
                    XposedHelpers.callMethod(param.getThisObject(), "setStatusBarColor", newColor);
            }
        });

        ModuleHelper.findAndHookMethod("com.android.internal.policy.PhoneWindow", lpparam.getClassLoader(), "setStatusBarColor", int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (actionBarColor != NOCOLOR) param.getArgs()[0] = actionBarColor;
                else if (Color.alpha((int)param.getArgs()[0]) < 255) param.getArgs()[0] = Color.TRANSPARENT;
            }
        });

        ModuleHelper.findAndHookMethod("com.android.internal.app.ToolbarActionBar", lpparam.getClassLoader(), "setBackgroundDrawable", Drawable.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                hookToolbar(param.getThisObject(), (Drawable)param.getArgs()[0]);
            }
        });

        ModuleHelper.findAndHookMethod("com.android.internal.app.WindowDecorActionBar", lpparam.getClassLoader(), "setBackgroundDrawable", Drawable.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                hookWindowDecor(param.getThisObject(), (Drawable)param.getArgs()[0]);
            }
        });
    }

    public static void StatusBarBackgroundCompatHook(PackageReadyParam lpparam) {
        boolean androidx = false;

        // androidx
        Method sbdMethod = null;
        Class<?> tabCls = findClassIfExists("androidx.appcompat.app.ToolbarActionBar", lpparam.getClassLoader());
        if (tabCls != null) sbdMethod = findMethodExactIfExists(tabCls, "setBackgroundDrawable", Drawable.class);
        if (sbdMethod != null) androidx = true;
        if (sbdMethod != null)
            ModuleHelper.hookMethod(sbdMethod, new MethodHook() {
                @Override
                protected void before(final MethodHookParam param) throws Throwable {
                    hookToolbar(param.getThisObject(), (Drawable)param.getArgs()[0]);
                }
            });

        sbdMethod = null;
        Class<?> wdabCls = findClassIfExists("androidx.appcompat.app.WindowDecorActionBar", lpparam.getClassLoader());
        if (wdabCls != null) sbdMethod = findMethodExactIfExists(wdabCls, "setBackgroundDrawable", Drawable.class);
        if (sbdMethod != null) androidx = true;
        if (sbdMethod != null)
            ModuleHelper.hookMethod(sbdMethod, new MethodHook() {
                @Override
                protected void before(final MethodHookParam param) throws Throwable {
                    hookWindowDecor(param.getThisObject(), (Drawable)param.getArgs()[0]);
                }
            });

        // old appcompat lib
        if (!androidx) {
            sbdMethod = null;
            Class<?> tabv7Cls = findClassIfExists("android.support.v7.internal.app.ToolbarActionBar", lpparam.getClassLoader());
            if (tabv7Cls != null) sbdMethod = findMethodExactIfExists(tabv7Cls, "setBackgroundDrawable", Drawable.class);
            if (sbdMethod != null)
                ModuleHelper.hookMethod(sbdMethod, new MethodHook() {
                    @Override
                    protected void before(final MethodHookParam param) throws Throwable {
                        hookToolbar(param.getThisObject(), (Drawable)param.getArgs()[0]);
                    }
                });

            sbdMethod = null;
            Class<?> wdabv7Cls = findClassIfExists("android.support.v7.internal.app.WindowDecorActionBar", lpparam.getClassLoader());
            if (wdabv7Cls != null) sbdMethod = findMethodExactIfExists(wdabv7Cls, "setBackgroundDrawable", Drawable.class);
            if (sbdMethod != null)
                ModuleHelper.hookMethod(sbdMethod, new MethodHook() {
                    @Override
                    protected void before(final MethodHookParam param) throws Throwable {
                        hookWindowDecor(param.getThisObject(), (Drawable)param.getArgs()[0]);
                    }
                });
        }
    }

    private static boolean checkToast(String pkgName) {
        try {
            int opt = MainModule.mPrefs.getStringAsInt("system_blocktoasts", 1);
            Set<String> selectedApps = MainModule.mPrefs.getStringSet("system_blocktoasts_apps");
            boolean isSelected = selectedApps != null && selectedApps.contains(pkgName);
            return opt == 2 && !isSelected || opt == 3 && isSelected;
        } catch (Throwable t) {
            XposedHelpers.log(t);
            return false;
        }
    }

    public static void SelectiveToastsHook(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.server.notification.NotificationManagerService", lpparam.getClassLoader(), "tryShowToast", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String pkgName = (String) XposedHelpers.getObjectField(param.getArgs()[0], "pkg");
                if (pkgName == null) return;
                if (checkToast(pkgName)) param.returnAndSkip(false);
            }
        });
    }

    private static boolean hideMimeType(int mimeFlags, String mimeType) {
        int dataType = MimeType.OTHERS;
        if (mimeType != null)
            if (mimeType.startsWith("image/")) dataType = MimeType.IMAGE;
            else if (mimeType.startsWith("audio/")) dataType = MimeType.AUDIO;
            else if (mimeType.startsWith("video/")) dataType = MimeType.VIDEO;
            else if (mimeType.startsWith("text/") ||
                    mimeType.startsWith("application/pdf") ||
                    mimeType.startsWith("application/msword") ||
                    mimeType.startsWith("application/vnd.ms-") ||
                    mimeType.startsWith("application/vnd.openxmlformats-")) dataType = MimeType.DOCUMENT;
            else if (mimeType.startsWith("application/vnd.android.package-archive") ||
                    mimeType.startsWith("application/zip") ||
                    mimeType.startsWith("application/x-zip") ||
                    mimeType.startsWith("application/octet-stream") ||
                    mimeType.startsWith("application/rar") ||
                    mimeType.startsWith("application/x-rar") ||
                    mimeType.startsWith("application/x-tar") ||
                    mimeType.startsWith("application/x-bzip") ||
                    mimeType.startsWith("application/gzip") ||
                    mimeType.startsWith("application/x-lz") ||
                    mimeType.startsWith("application/x-compress") ||
                    mimeType.startsWith("application/x-7z") ||
                    mimeType.startsWith("application/java-archive")) dataType = MimeType.ARCHIVE;
            else if (mimeType.startsWith("link/")) dataType = MimeType.LINK;
        return (mimeFlags & dataType) == dataType;
    }

    private static String getContentType(Context context, Intent intent) {
        String scheme = intent.getScheme();
        boolean linkSchemes = "http".equals(scheme) || "https".equals(scheme) || "vnd.youtube".equals(scheme);
        String mimeType = intent.getType();
        if (mimeType == null && linkSchemes) mimeType = "link/*";
        if (mimeType == null && intent.getData() != null) try {
            mimeType = context.getContentResolver().getType(intent.getData());
        } catch (Throwable ignore) {}
        return mimeType;
    }

    private static Pair<Boolean, Boolean> isRemoveApp(boolean dynamic, Context context, String pkgName, Set<String> selectedApps, String mimeType) {
        String key = "system_cleanopenwith_apps";
        int mimeFlags0;
        int mimeFlags999;
        if (dynamic) {
            mimeFlags0 = MainModule.mPrefs.getInt(key + "_" + pkgName + "|0", MimeType.ALL);
            mimeFlags999 = MainModule.mPrefs.getInt(key + "_" + pkgName + "|999", MimeType.ALL);
        } else {
            mimeFlags0 = MainModule.mPrefs.getInt(key + "_" + pkgName + "|0", MimeType.ALL);
            mimeFlags999 = MainModule.mPrefs.getInt(key + "_" + pkgName + "|999", MimeType.ALL);
        }
        boolean removeOriginal = (selectedApps.contains(pkgName) || selectedApps.contains(pkgName + "|0")) && hideMimeType(mimeFlags0, mimeType);
        boolean removeDual = selectedApps.contains(pkgName + "|999") && hideMimeType(mimeFlags999, mimeType);
        return new Pair<Boolean, Boolean>(removeOriginal, removeDual);
    }

    private static void CleanOpenWithMenuServiceHook(MethodHookParam param, Class<?> ProcessUtils) {
        Intent intent = (Intent)param.getArgs()[0];
        if (intent.hasExtra("CustoMIUIzer") && intent.getBooleanExtra("CustoMIUIzer", false)) return;
        String scheme = intent.getScheme();
        boolean validSchemes = "http".equals(scheme) || "https".equals(scheme) || "vnd.youtube".equals(scheme);
        if (intent.getType() == null && !validSchemes) return;
        try {
            Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
            String mimeType = getContentType(mContext, intent);
            Set<String> selectedApps = MainModule.mPrefs.getStringSet("system_cleanopenwith_apps");
            List<ResolveInfo> resolved = (List<ResolveInfo>)param.getResult();
            ResolveInfo resolveInfo;
            PackageManager pm = mContext.getPackageManager();
            Object topPackage = XposedHelpers.callStaticMethod(ProcessUtils, "getTopAppPackageName");
            Iterator<ResolveInfo> itr = resolved.iterator();
            while (itr.hasNext()) {
                resolveInfo = itr.next();
                if (resolveInfo.activityInfo.packageName.equals(topPackage)) continue;
                Pair<Boolean, Boolean> isRemove = isRemoveApp(false, mContext, resolveInfo.activityInfo.packageName, selectedApps, mimeType);
                boolean hasDual = false;
                try {
                    hasDual = XposedHelpers.callMethod(pm, "getPackageInfoAsUser", resolveInfo.activityInfo.packageName, 0, 999) != null;
                } catch (Throwable ignore) {}
                if ((isRemove.first && !hasDual) || (isRemove.first && hasDual && isRemove.second)) {
                    itr.remove();
                }
            }

            param.setResult(resolved);
        } catch (Throwable t) {
            if (!(t instanceof BadParcelableException)) XposedHelpers.log(t);
        }
    }

    private static void CleanShareMenuServiceHook(MethodHookParam param) {
        Intent intent = (Intent)param.getArgs()[0];
        if (intent.hasExtra("CustoMIUIzer") && intent.getBooleanExtra("CustoMIUIzer", false)) return;
        if (intent.getDataString() != null && intent.getDataString().contains(":")) return;
        try {
            Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
            Set<String> selectedApps = MainModule.mPrefs.getStringSet("system_cleanshare_apps");
            List<ResolveInfo> resolved = (List<ResolveInfo>)param.getResult();
            ResolveInfo resolveInfo;
            PackageManager pm = mContext.getPackageManager();
            Iterator<ResolveInfo> itr = resolved.iterator();
            while (itr.hasNext()) {
                resolveInfo = itr.next();
                boolean removeOriginal = selectedApps.contains(resolveInfo.activityInfo.packageName) || selectedApps.contains(resolveInfo.activityInfo.packageName + "|0");
                boolean removeDual = selectedApps.contains(resolveInfo.activityInfo.packageName + "|999");
                boolean hasDual = false;
                try {
                    hasDual = XposedHelpers.callMethod(pm, "getPackageInfoAsUser", resolveInfo.activityInfo.packageName, 0, 999) != null;
                } catch (Throwable ignore) {}
                if ((removeOriginal && !hasDual) || (removeOriginal && hasDual && removeDual)) {
                    itr.remove();
                }
            }
            param.setResult(resolved);
        } catch (Throwable t) {
            if (!(t instanceof BadParcelableException)) XposedHelpers.log(t);
        }
    }

    public static void CleanShareSheetHook(SystemServerStartingParam lpparam) {
        MethodHook hook = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (param.getArgs()[0] == null) return;
                if (param.getArgs().length < 6) return;
                Intent intent = (Intent)param.getArgs()[0];
                String action = intent.getAction();
                boolean cleanOpenWithEnabled = MainModule.mPrefs.getBoolean("system_cleanopenwith");
                boolean cleanShareEnabled = MainModule.mPrefs.getBoolean("system_cleanshare");
                if (cleanOpenWithEnabled && Intent.ACTION_VIEW.equals(action)) {
                    Class<?> ProcessUtils = findClass("com.android.server.am.ProcessUtils", lpparam.getClassLoader());
                    CleanOpenWithMenuServiceHook(param, ProcessUtils);
                }
                else if (cleanShareEnabled && (Intent.ACTION_SEND.equals(action) || Intent.ACTION_SENDTO.equals(action) || Intent.ACTION_SEND_MULTIPLE.equals(action))) {
                    CleanShareMenuServiceHook(param);
                }
            }
        };

        ModuleHelper.hookAllMethods("com.android.server.pm.ComputerEngine", lpparam.getClassLoader(), "queryIntentActivitiesInternal", hook);
    }

    public static void AppLockHook(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllMethods("com.miui.server.SecurityManagerService", lpparam.getClassLoader(), "removeAccessControlPassLocked", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (!"*".equals(param.getArgs()[1])) return;
                int mode = (int)XposedHelpers.callMethod(param.getThisObject(), "getAccessControlLockMode", param.getArgs()[0]);
                if (mode != 1) param.returnAndSkip(null);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static void saveLastCheck(Object thisObject, String pkgName, int userId) {
        boolean enabled = false;
        if (pkgName != null && !"com.miui.home".equals(pkgName)) enabled = (boolean)XposedHelpers.callMethod(thisObject, "getApplicationAccessControlEnabledAsUser", pkgName, userId);
        Object userState = XposedHelpers.callMethod(thisObject, "getUserStateLocked", userId);
        XposedHelpers.setAdditionalInstanceField(userState, "mAccessControlLastCheckSaved",
                enabled ? new ArrayMap<String, Long>((ArrayMap<String, Long>)XposedHelpers.getObjectField(userState, "mAccessControlLastCheck")) : null
        );
    }

    @SuppressWarnings({"unchecked"})
    private static void checkLastCheck(Object thisObject, int userId) {
        Object userState = XposedHelpers.callMethod(thisObject, "getUserStateLocked", userId);
        ArrayMap<String, Long> mAccessControlLastCheckSaved = (ArrayMap<String, Long>)XposedHelpers.getAdditionalInstanceField(userState, "mAccessControlLastCheckSaved");
        if (mAccessControlLastCheckSaved == null) return;
        ArrayMap<String, Long> mAccessControlLastCheck = (ArrayMap<String, Long>)XposedHelpers.getObjectField(userState, "mAccessControlLastCheck");
        if (mAccessControlLastCheck.size() == 0) return;
        long timeout = MainModule.mPrefs.getInt("system_applock_timeout", 1) * 60L * 1000L;
        for (Map.Entry<String, Long> pair: mAccessControlLastCheck.entrySet()) {
            String pkg = pair.getKey();
            Long time = pair.getValue();
            if (mAccessControlLastCheckSaved.containsKey(pkg)) {
                Long oldTime = mAccessControlLastCheckSaved.get(pkg);
                if (!time.equals(oldTime)) {
                    mAccessControlLastCheck.put(pkg, time + (timeout - 60000L));
                    XposedHelpers.setObjectField(userState, "mAccessControlLastCheck", mAccessControlLastCheck);
                }
            } else {
                mAccessControlLastCheck.put(pkg, time + (timeout - 60000L));
                XposedHelpers.setObjectField(userState, "mAccessControlLastCheck", mAccessControlLastCheck);
            }
        }
    }

    public static void AppLockTimeoutHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.miui.server.SecurityManagerService", lpparam.getClassLoader(), "addAccessControlPassForUser", String.class, int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                saveLastCheck(param.getThisObject(), (String)param.getArgs()[0], (int)param.getArgs()[1]);
            }

            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                checkLastCheck(param.getThisObject(), (int)param.getArgs()[1]);
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.server.SecurityManagerService", lpparam.getClassLoader(), "checkAccessControlPassLocked", String.class, Intent.class, int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                saveLastCheck(param.getThisObject(), (String)param.getArgs()[0], (int)param.getArgs()[2]);
            }

            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                checkLastCheck(param.getThisObject(), (int)param.getArgs()[2]);
            }
        });

        ModuleHelper.findAndHookMethod("com.miui.server.SecurityManagerService", lpparam.getClassLoader(), "activityResume", Intent.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Intent intent = (Intent)param.getArgs()[0];
                if (intent.getComponent() != null)
                    saveLastCheck(param.getThisObject(), intent.getComponent().getPackageName(), 0);
            }

            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Intent intent = (Intent)param.getArgs()[0];
                if (intent.getComponent() != null)
                    checkLastCheck(param.getThisObject(), 0);
            }
        });
    }

    private static AudioVisualizer audioViz = null;
    private static ViewGroup audioVizHost = null;
    private static boolean isKeyguardShowing = false;
    private static boolean isNotificationPanelExpanded = false;
    private static MediaController mMediaController = null;
    private static void updateAudioVisualizerState(Context context) {
        if (audioViz == null || context == null) return;
        AudioManager am = (AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
        boolean musicActive = am != null && am.isMusicActive();
        PlaybackState state = mMediaController == null ? null : mMediaController.getPlaybackState();
        boolean controllerPlaying = state != null && state.getState() == PlaybackState.STATE_PLAYING;
        audioViz.updatePlaybackState(musicActive, controllerPlaying, isKeyguardShowing, isNotificationPanelExpanded);
    }

    private static void disposeAudioVisualizer() {
        AudioVisualizer old = audioViz;
        audioViz = null;
        if (old != null) old.dispose();
        ViewGroup host = audioVizHost;
        audioVizHost = null;
        if (host != null && host.getParent() instanceof ViewGroup parent) {
            parent.removeView(host);
        }
    }
    private static AudioVisualizer activeAudioViz;
    private static ViewGroup activeAudioVizHost;
    private static MediaController activeMediaController;
    private static boolean activeVizKeyguardShowing;
    private static boolean activeVizPanelExpanded;
    private static boolean activeVizScreenOn;
    private static boolean activeVizDozing;
    private static boolean activeVizScreenHooksInstalled;

    private static void logVisualizer(String message) {
        try {
            android.util.Log.e("ButianVisualizer", "ButianVisualizer " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianVisualizer " + message);
        } catch (Throwable ignored) {
        }
    }

    private static void disposeActiveAudioVisualizer() {
        AudioVisualizer old = activeAudioViz;
        activeAudioViz = null;
        activeMediaController = null;
        if (old != null) {
            try {
                old.dispose();
            } catch (Throwable t) {
                logVisualizer("dispose error=" + t.getClass().getName() + ":" + t.getMessage());
            }
        }
        ViewGroup host = activeAudioVizHost;
        activeAudioVizHost = null;
        if (host != null && host.getParent() instanceof ViewGroup parent) {
            try {
                parent.removeView(host);
            } catch (Throwable t) {
                logVisualizer("remove host error=" + t.getClass().getName() + ":" + t.getMessage());
            }
        }
    }

    private static void updateActiveAudioVisualizerState(Context context) {
        AudioVisualizer visualizer = activeAudioViz;
        if (visualizer == null || context == null) return;
        try {
            visualizer.updateScreenOn(activeVizScreenOn && !activeVizDozing);
            AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            boolean musicActive = am != null && am.isMusicActive();
            PlaybackState state = activeMediaController == null ? null : activeMediaController.getPlaybackState();
            boolean controllerPlaying = state != null && state.getState() == PlaybackState.STATE_PLAYING;
            visualizer.updatePlaybackState(musicActive, controllerPlaying,
                    activeVizKeyguardShowing, activeVizPanelExpanded);
        } catch (Throwable t) {
            logVisualizer("state update error=" + t.getClass().getName() + ":" + t.getMessage());
        }
    }

    private static void attachActiveAudioVisualizer(FrameLayout panel) {
        if (panel == null) return;
        if (activeAudioVizHost != null && activeAudioVizHost.getParent() == panel) {
            updateActiveAudioVisualizerState(panel.getContext());
            return;
        }
        disposeActiveAudioVisualizer();
        try {
            Context context = panel.getContext();
            FrameLayout host = new FrameLayout(context);
            host.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            AudioVisualizer visualizer = new AudioVisualizer(context);
            activeAudioViz = visualizer;
            activeAudioVizHost = host;
            visualizer.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.BOTTOM));
            visualizer.setClickable(false);
            host.addView(visualizer);
            host.setClickable(false);
            int themeBackgroundId = context.getResources().getIdentifier(
                    "keyguard_background_layer", "id", "com.android.systemui");
            View themeBackground = themeBackgroundId == 0 ? null : panel.findViewById(themeBackgroundId);
            int order = 0;
            if (themeBackground != null) order = Math.max(order, panel.indexOfChild(themeBackground));
            panel.addView(host, Math.min(order + 1, panel.getChildCount()));
            logVisualizer("host attached panel=" + panel.getClass().getName()
                    + " childIndex=" + panel.indexOfChild(host) + " childCount=" + panel.getChildCount());
            updateActiveAudioVisualizerState(context);
        } catch (Throwable t) {
            disposeActiveAudioVisualizer();
            logVisualizer("host attach error=" + t.getClass().getName() + ":" + t.getMessage());
        }
    }

    private static void refreshActiveAudioVisualizerFromManager(Object manager, Context context) {
        AudioVisualizer visualizer = activeAudioViz;
        if (visualizer == null || manager == null || manager == ModuleHelper.NOT_EXIST_SYMBOL) return;
        try {
            Object controller = ModuleHelper.getObjectFieldSilently(manager, "mMediaController");
            if (controller instanceof MediaController) activeMediaController = (MediaController) controller;
            Object rawMetadata = ModuleHelper.getObjectFieldSilently(manager, "mMediaMetadata");
            MediaMetadata metadata = rawMetadata instanceof MediaMetadata ? (MediaMetadata) rawMetadata : null;
            Bitmap art = null;
            if (metadata != null) {
                art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if (art == null) art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (art == null) art = metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            }
            if (art == null && context != null) {
                WallpaperManager wallpaperMgr = WallpaperManager.getInstance(context);
                @SuppressLint("MissingPermission") Drawable wallpaperDrawable = wallpaperMgr.getDrawable();
                if (wallpaperDrawable instanceof BitmapDrawable) {
                    art = ((BitmapDrawable) wallpaperDrawable).getBitmap();
                }
            }
            updateActiveAudioVisualizerState(context);
            visualizer.updateMusicArt(art);
        } catch (Throwable t) {
            logVisualizer("media refresh error=" + t.getClass().getName() + ":" + t.getMessage());
        }
    }

    public static void AudioVisualizerHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        boolean startHooked = ModuleHelper.findAndHookMethodSilently("com.android.systemui.statusbar.phone.CentralSurfacesImpl",
                loader, "start", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) throws Throwable {
                        try {
                            Object central = param.getThisObject();
                            Context context = (Context) XposedHelpers.getObjectField(central, "mContext");
                            PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
                            activeVizScreenOn = powerManager == null || powerManager.isInteractive();
                            Object dozing = ModuleHelper.getObjectFieldSilently(central, "mDozing");
                            activeVizDozing = dozing instanceof Boolean && (Boolean) dozing;
                            Object keyguard = ModuleHelper.getObjectFieldSilently(central, "mKeyguardStateController");
                            if (keyguard != null && keyguard != ModuleHelper.NOT_EXIST_SYMBOL) {
                                Object showing = ModuleHelper.getObjectFieldSilently(keyguard, "mShowing");
                                if (showing instanceof Boolean) activeVizKeyguardShowing = (Boolean) showing;
                            }
                            Object shade = ModuleHelper.getObjectFieldSilently(central, "mShadeSurface");
                            if (shade != null && shade != ModuleHelper.NOT_EXIST_SYMBOL) {
                                Object expanded = ModuleHelper.callMethodSilently(shade, "isPanelExpanded$1");
                                if (expanded instanceof Boolean) activeVizPanelExpanded = (Boolean) expanded;
                                Object panel = ModuleHelper.getObjectFieldSilently(shade, "mView");
                                if (panel instanceof FrameLayout panelView) {
                                    panelView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                                        @Override
                                        public void onViewAttachedToWindow(View v) {
                                            if (v instanceof FrameLayout attached) attachActiveAudioVisualizer(attached);
                                        }

                                        @Override
                                        public void onViewDetachedFromWindow(View v) {
                                            if (activeAudioVizHost != null && activeAudioVizHost.getParent() == v) {
                                                disposeActiveAudioVisualizer();
                                                logVisualizer("host detached panel=" + v.getClass().getName());
                                            }
                                        }
                                    });
                                    attachActiveAudioVisualizer(panelView);
                                    Object mediaManager = ModuleHelper.getObjectFieldSilently(central, "mMediaManager");
                                    refreshActiveAudioVisualizerFromManager(mediaManager, context);
                                } else {
                                    logVisualizer("attach failed panel=" + (panel == null ? "null" : panel.getClass().getName()));
                                }
                            } else {
                                logVisualizer("attach failed mShadeSurface unavailable");
                            }
                            logVisualizer("start screenOn=" + activeVizScreenOn + " dozing=" + activeVizDozing
                                    + " keyguard=" + activeVizKeyguardShowing + " expanded=" + activeVizPanelExpanded
                                    + " audioViz=" + (activeAudioViz != null));
                        } catch (Throwable t) {
                            logVisualizer("start attach error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                        if (!activeVizScreenHooksInstalled) {
                            try {
                                Object observer = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mScreenObserver");
                                if (observer != null && observer != ModuleHelper.NOT_EXIST_SYMBOL) {
                                    Class<?> observerClass = observer.getClass();
                                    boolean offHooked = ModuleHelper.findAndHookMethodSilently(observerClass, "onScreenTurnedOff",
                                            new MethodHook() {
                                                @Override
                                                protected void after(MethodHookParam hook) {
                                                    activeVizScreenOn = false;
                                                    Context context = activeAudioViz == null ? null : activeAudioViz.getContext();
                                                    updateActiveAudioVisualizerState(context);
                                                }
                                            });
                                    boolean onHooked = ModuleHelper.findAndHookMethodSilently(observerClass, "onScreenTurnedOn",
                                            new MethodHook() {
                                                @Override
                                                protected void after(MethodHookParam hook) {
                                                    activeVizScreenOn = true;
                                                    Context context = activeAudioViz == null ? null : activeAudioViz.getContext();
                                                    updateActiveAudioVisualizerState(context);
                                                }
                                            });
                                    activeVizScreenHooksInstalled = offHooked || onHooked;
                                    logVisualizer("screen observer class=" + observerClass.getName()
                                            + " offHooked=" + offHooked + " onHooked=" + onHooked);
                                } else {
                                    logVisualizer("screen observer unavailable");
                                }
                            } catch (Throwable t) {
                                logVisualizer("screen observer hook error=" + t.getClass().getName() + ":" + t.getMessage());
                            }
                        }
                    }
                });
        logVisualizer("hook CentralSurfacesImpl.start=" + startHooked);
        boolean dozeHooked = ModuleHelper.findAndHookMethodSilently("com.android.systemui.statusbar.phone.CentralSurfacesImpl",
                loader, "updateDozingState", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        try {
                            activeVizDozing = XposedHelpers.getBooleanField(param.getThisObject(), "mDozing");
                            if (activeAudioViz != null) {
                                updateActiveAudioVisualizerState((Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext"));
                            }
                        } catch (Throwable t) {
                            logVisualizer("doze update error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logVisualizer("hook CentralSurfacesImpl.updateDozingState=" + dozeHooked);
        boolean keyguardHooked = ModuleHelper.findAndHookMethodSilently(
                "com.android.systemui.statusbar.policy.KeyguardStateControllerImpl", loader,
                "notifyKeyguardState", boolean.class, boolean.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        try {
                            boolean showing = (Boolean) param.getArgs()[0];
                            if (activeVizKeyguardShowing != showing) {
                                activeVizKeyguardShowing = showing;
                                activeVizPanelExpanded = false;
                                updateActiveAudioVisualizerState((Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext"));
                            }
                        } catch (Throwable t) {
                            logVisualizer("keyguard update error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logVisualizer("hook KeyguardStateControllerImpl.notifyKeyguardState=" + keyguardHooked);
        Class<?> panelControllerClass = findClassIfExists("com.android.systemui.shade.NotificationPanelViewController", loader);
        boolean panelHooked = panelControllerClass != null && ModuleHelper.findAndHookMethodSilently(panelControllerClass,
                "updatePanelExpanded$1", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        try {
                            Object value = ModuleHelper.callMethodSilently(param.getThisObject(), "isPanelExpanded$1");
                            boolean expanded = value instanceof Boolean && (Boolean) value;
                            if (activeVizPanelExpanded != expanded) {
                                activeVizPanelExpanded = expanded;
                                Object panel = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mView");
                                Context context = panel instanceof View ? ((View) panel).getContext() : null;
                                updateActiveAudioVisualizerState(context);
                            }
                        } catch (Throwable t) {
                            logVisualizer("panel update error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logVisualizer("hook NotificationPanelViewController.updatePanelExpanded$1=" + panelHooked);
        boolean mediaHooked = ModuleHelper.findAndHookMethodSilently("com.android.systemui.media.NotificationMediaManager",
                loader, "dispatchUpdateMediaMetaData", new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        try {
                            final Object manager = param.getThisObject();
                            final Context context = (Context) XposedHelpers.getObjectField(manager, "mContext");
                            new Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                                @Override
                                public void run() {
                                    if (activeAudioViz != null) refreshActiveAudioVisualizerFromManager(manager, context);
                                }
                            }, 80L);
                        } catch (Throwable t) {
                            logVisualizer("media schedule error=" + t.getClass().getName() + ":" + t.getMessage());
                        }
                    }
                });
        logVisualizer("hook NotificationMediaManager.dispatchUpdateMediaMetaData=" + mediaHooked);
    }

    private static void AudioVisualizerLegacyHook(PackageReadyParam lpparam) {
        final boolean[] screenAndDoze = {false, false};
        ModuleHelper.findAndHookMethod("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), "onViewAttachedToWindow", View.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                FrameLayout mNotificationPanel = (FrameLayout) XposedHelpers.getObjectField(param.getThisObject(), "panelView");
                if (mNotificationPanel == null) {
                    XposedHelpers.log("AudioVisualizerHook", "Cannot find mNotificationPanel");
                    return;
                }
                if (audioVizHost != null && audioVizHost.getParent() == mNotificationPanel) return;
                disposeAudioVisualizer();

                Context mContext = mNotificationPanel.getContext();
                ViewGroup visFrame = new FrameLayout(mContext);
                visFrame.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                audioViz = new AudioVisualizer(mContext);
                audioVizHost = visFrame;
                audioViz.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.BOTTOM));
                audioViz.setClickable(false);
                visFrame.addView(audioViz);
                visFrame.setClickable(false);
                View themebkg = mNotificationPanel.findViewById(mContext.getResources().getIdentifier("keyguard_background_layer", "id", lpparam.getPackageName()));

                int order = 0;
                if (themebkg != null) order = Math.max(order, mNotificationPanel.indexOfChild(themebkg));
                mNotificationPanel.addView(visFrame, order + 1);
            }
        });
        ModuleHelper.findAndHookMethodSilently("com.android.systemui.shade.MiuiNotificationPanelViewController",
                lpparam.getClassLoader(), "onViewDetachedFromWindow", View.class, new MethodHook() {
                    @Override
                    protected void after(final MethodHookParam param) throws Throwable {
                        Object panel = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "panelView");
                        if (audioVizHost != null && audioVizHost.getParent() == panel) {
                            disposeAudioVisualizer();
                        }
                    }
                });

        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.CentralSurfacesImpl", lpparam.getClassLoader(), "start", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Object mScreenObserver = XposedHelpers.getObjectField(param.getThisObject(), "mScreenObserver");
                Class<?> ScreenObserverCls = mScreenObserver.getClass();
                ModuleHelper.findAndHookMethod(ScreenObserverCls, "onScreenTurnedOff", new MethodHook() {
                    @Override
                    protected void after(final MethodHookParam param) throws Throwable {
                        screenAndDoze[0] = false;
                        if (audioViz != null) audioViz.updateScreenOn(false);
                    }
                });

                ModuleHelper.findAndHookMethod(ScreenObserverCls, "onScreenTurnedOn", new MethodHook() {
                    @Override
                    protected void after(final MethodHookParam param) throws Throwable {
                        screenAndDoze[0] = true;
                        if (audioViz != null) audioViz.updateScreenOn(!screenAndDoze[1]);
                    }
                });
            }
        });
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.CentralSurfacesImpl", lpparam.getClassLoader(), "updateDozingState", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                boolean mDozing = XposedHelpers.getBooleanField(param.getThisObject(), "mDozing");
                screenAndDoze[1] = mDozing;
                if (audioViz != null) audioViz.updateScreenOn(!mDozing && screenAndDoze[0]);
            }
        });
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.policy.KeyguardStateControllerImpl", lpparam.getClassLoader(), "notifyKeyguardState", boolean.class, boolean.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                boolean isKeyguardShowingNew = (boolean) param.getArgs()[0];
                if (isKeyguardShowing != isKeyguardShowingNew) {
                    isKeyguardShowing = isKeyguardShowingNew;
                    isNotificationPanelExpanded = false;
                    updateAudioVisualizerState((Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext"));
                }
            }
        });

        Class<?> NotificationPanelClass = findClass("com.android.systemui.shade.NotificationPanelViewController", lpparam.getClassLoader());
        if (NotificationPanelClass == null) return;
        Method isPanelExpandedMethod = ModuleHelper.findFirstMethodByName(NotificationPanelClass, "isPanelExpanded");
        ModuleHelper.findAndHookMethod("com.android.systemui.shade.MiuiNotificationPanelViewController", lpparam.getClassLoader(), "updatePanelExpanded", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                boolean isNotificationPanelExpandedNew = (boolean) isPanelExpandedMethod.invoke(param.getThisObject());
                if (isNotificationPanelExpanded != isNotificationPanelExpandedNew) {
                    isNotificationPanelExpanded = isNotificationPanelExpandedNew;
                    FrameLayout mNotificationPanel = (FrameLayout) XposedHelpers.getObjectField(param.getThisObject(), "panelView");
                    updateAudioVisualizerState(mNotificationPanel.getContext());
                }
            }
        });

        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.NotificationMediaManager", lpparam.getClassLoader(), "updateMediaMetaData", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (audioViz == null) return;
                Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                if (!screenAndDoze[0] || screenAndDoze[1]) {
                    audioViz.updateScreenOn(false);
                    return;
                } else audioViz.isScreenOn = true;

                MediaMetadata mMediaMetadata = (MediaMetadata)XposedHelpers.getObjectField(param.getThisObject(), "mMediaMetadata");
                Bitmap art = null;
                if (mMediaMetadata != null) {
                    art = mMediaMetadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
                    if (art == null) art = mMediaMetadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                    if (art == null) art = mMediaMetadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                }
                if (art == null) {
                    WallpaperManager wallpaperMgr = WallpaperManager.getInstance(mContext);
                    @SuppressLint("MissingPermission") Drawable wallpaperDrawable = wallpaperMgr.getDrawable();
                    if (wallpaperDrawable instanceof BitmapDrawable) {
                        art = ((BitmapDrawable)wallpaperDrawable).getBitmap();
                    }
                }

                mMediaController = (MediaController)XposedHelpers.getObjectField(param.getThisObject(), "mMediaController");
                updateAudioVisualizerState(mContext);
                audioViz.updateMusicArt(art);
            }
        });
    }

    private static String audioFocusPkg = null;

    private static void removeListener(Object thisObject) {
        ArrayList<Object> mRecords = (ArrayList<Object>)XposedHelpers.getObjectField(thisObject, "mRecords");
        if (mRecords == null) return;
        for (Object record: mRecords) {
            String callingPackage = (String)XposedHelpers.getObjectField(record, "callingPackage");
            int events = XposedHelpers.getIntField(record, "events");
            if ((events & PhoneStateListener.LISTEN_CALL_STATE) == PhoneStateListener.LISTEN_CALL_STATE &&
                    callingPackage != null && MainModule.mPrefs.getStringSet("system_ignorecalls_apps").contains(callingPackage)) {
                events &= ~PhoneStateListener.LISTEN_CALL_STATE;
                XposedHelpers.setIntField(record, "events", events);
            }
        }
    }

    public static void NoCallInterruptionHook(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.server.audio.AudioService", lpparam.getClassLoader(), "requestAudioFocus", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if ("AudioFocus_For_Phone_Ring_And_Calls".equals(param.getArgs()[4]) && audioFocusPkg != null && MainModule.mPrefs.getStringSet("system_ignorecalls_apps").contains(audioFocusPkg))
                    param.returnAndSkip(1);
            }

            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                int res = (int)param.getResult();
                if (res != AudioManager.AUDIOFOCUS_REQUEST_FAILED && !"AudioFocus_For_Phone_Ring_And_Calls".equals(param.getArgs()[4]))
                    audioFocusPkg = (String)param.getArgs()[5];
            }
        });

        ModuleHelper.findAndHookMethod("com.android.server.TelephonyRegistry", lpparam.getClassLoader(), "notifyCallState", int.class, String.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                removeListener(param.getThisObject());
            }
        });

        ModuleHelper.findAndHookMethod("com.android.server.TelephonyRegistry", lpparam.getClassLoader(), "notifyCallStateForPhoneId", int.class, int.class, int.class, String.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                removeListener(param.getThisObject());
            }
        });
    }

    public static void HideIconsBattery1Hook(PackageReadyParam lpparam) {
        String batteryClass = "com.android.systemui.statusbar.views.MiuiBatteryMeterView";
        ClassLoader loader = lpparam.getClassLoader();
        MethodHook hideIcons = new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                Object meter = param.getThisObject();
                Object regular = ModuleHelper.getObjectFieldSilently(meter, "mBatteryIconView");
                Object hollow = ModuleHelper.getObjectFieldSilently(meter, "mHollowBatteryIconView");
                if (regular instanceof View icon) icon.setVisibility(View.GONE);
                if (hollow instanceof View icon) icon.setVisibility(View.GONE);
            }
        };
        // Current SystemUI updates both artwork variants when charging or style changes.
        if (ModuleHelper.findAndHookMethodSilently(batteryClass, loader, "updateAll", hideIcons)) {
            ModuleHelper.findAndHookMethod(batteryClass, loader, "updateChargeAndText", hideIcons);
        } else {
            ModuleHelper.findAndHookMethod(batteryClass, loader, "updateAll$1", hideIcons);
        }
    }

    public static void HideIconsBattery2Hook(PackageReadyParam lpparam) {
        boolean hideNormalPercentage = MainModule.mPrefs.getBoolean("system_statusbaricons_battery2");
        int batteryId = ResourceHooks.getFakeResId("batterview_in_statusbar");
        if (hideNormalPercentage) {
            MethodHook tagStatusBarBattery = new MethodHook() {
                @Override
                protected void after(MethodHookParam param) {
                    if (!(param.getThisObject() instanceof View bar)) return;
                    View battery = SystemUI.findStatusBarView(bar, "battery");
                    if (battery != null) battery.setTag(batteryId, true);
                }
            };
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView",
                    lpparam.getClassLoader(), "onFinishInflate", tagStatusBarBattery);
            ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.KeyguardStatusBarView",
                    lpparam.getClassLoader(), "onFinishInflate", tagStatusBarBattery);
            hideEmbeddedBatteryPercentage(lpparam.getClassLoader(), batteryId);
        }
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.views.MiuiBatteryMeterView", lpparam.getClassLoader(), "updateChargeAndText", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                if (MainModule.mPrefs.getBoolean("system_statusbaricons_battery4")) {
                    TextView mBatteryPercentMarkView = (TextView)XposedHelpers.getObjectField(param.getThisObject(), "mBatteryPercentMarkView");
                    mBatteryPercentMarkView.setVisibility(View.GONE);
                }
                if (MainModule.mPrefs.getBoolean("system_statusbaricons_battery3")) {
                    ImageView mBatteryChargingView = (ImageView)XposedHelpers.getObjectField(param.getThisObject(), "mBatteryChargingView");
                    mBatteryChargingView.setVisibility(View.GONE);
                    try {
                        ImageView mBatteryChargingInView = (ImageView)XposedHelpers.getObjectField(param.getThisObject(), "mBatteryChargingInView");
                        mBatteryChargingInView.setVisibility(View.GONE);
                    } catch (Throwable ignore) {}
                }
                if (hideNormalPercentage) {
                    View mBatteryView = (View) param.getThisObject();
                    if (mBatteryView.getTag(batteryId) != null) {
                        View percentView = (View)XposedHelpers.getObjectField(param.getThisObject(), "mBatteryPercentMarkView");
                        percentView.setVisibility(View.GONE);
                        percentView = (View)XposedHelpers.getObjectField(param.getThisObject(), "mBatteryPercentView");
                        percentView.setVisibility(View.GONE);
                    }
                }
            }
        });
    }

    private static void hideEmbeddedBatteryPercentage(ClassLoader loader, int batteryId) {
        Method draw = findMethodExactIfExists("com.android.systemui.statusbar.views.MiuiHollowBatteryMeterIconView",
                loader, "onDraw", Canvas.class);
        if (draw == null) return;
        XposedHelpers.moduleInst.hook(draw).intercept(chain -> {
            View icon = (View) chain.getThisObject();
            boolean statusBar = false;
            for (var parent = icon.getParent(); parent instanceof View view; parent = view.getParent()) {
                if (Boolean.TRUE.equals(view.getTag(batteryId))) {
                    statusBar = true;
                    break;
                }
            }
            if (!statusBar) return chain.proceed();

            BatteryTextPaint text = BatteryTextPaint.hide(ModuleHelper.getObjectFieldSilently(icon, "textPaint"));
            BatteryTextPaint hollow = BatteryTextPaint.hide(ModuleHelper.getObjectFieldSilently(icon, "hollowTextPaint"));
            try {
                return chain.proceed();
            } finally {
                if (hollow != null) hollow.restore();
                if (text != null) text.restore();
            }
        });
    }

    private record BatteryTextPaint(Paint paint, int alpha, BlendMode blend) {
        static BatteryTextPaint hide(Object candidate) {
            if (!(candidate instanceof Paint paint)) return null;
            BatteryTextPaint original = new BatteryTextPaint(paint, paint.getAlpha(), paint.getBlendMode());
            paint.setBlendMode(BlendMode.SRC_OVER);
            paint.setAlpha(0);
            return original;
        }

        void restore() {
            paint.setBlendMode(blend);
            paint.setAlpha(alpha);
        }
    }

    public static void HideIconsSelectiveAlarmHook(PackageReadyParam lpparam) {
        String controllerClass = "com.android.systemui.statusbar.phone.ui.StatusBarIconControllerImpl";
        ClassLoader loader = lpparam.getClassLoader();
        ModuleHelper.findAndHookMethod(controllerClass, loader, "setIconVisibility", String.class, boolean.class,
                new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                if (!"alarm_clock".equals(param.getArgs()[0]) || !(boolean) param.getArgs()[1]) return;
                int hours = MainModule.mPrefs.getInt("system_statusbaricons_alarmn", 0);
                if (MainModule.mPrefs.getBoolean("system_statusbaricons_alarm")) {
                    param.getArgs()[1] = false;
                } else if (hours > 0) {
                    Context context = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                    param.getArgs()[1] = AlarmIconTiming.withinWindow(java.lang.System.currentTimeMillis(), hours,
                            ModuleHelper.getNextMIUIAlarmTime(context), Helpers.getNextStockAlarmTime(context));
                }
            }
        });
        ModuleHelper.hookAllConstructors(controllerClass, loader, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                Object controller = param.getThisObject();
                Context context = (Context) XposedHelpers.getObjectField(controller, "mContext");
                IntentFilter filter = new IntentFilter();
                filter.addAction(Intent.ACTION_TIME_TICK);
                filter.addAction(Intent.ACTION_TIME_CHANGED);
                filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
                filter.addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED);
                context.registerReceiver(new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent) {
                        if (MainModule.mPrefs.getInt("system_statusbaricons_alarmn", 0) > 0) {
                            ModuleHelper.callMethodSilently(controller, "setIconVisibility", "alarm_clock", true);
                        }
                    }
                }, filter, Context.RECEIVER_NOT_EXPORTED);
            }
        });
    }

    public static void ForceCloseHook(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllConstructors("com.android.server.policy.BaseMiuiPhoneWindowManager", lpparam.getClassLoader(), new MethodHook() {
            @Override
            @SuppressWarnings("unchecked")
            protected void after(final MethodHookParam param) throws Throwable {
                HashSet<String> mSystemKeyPackages = (HashSet<String>)XposedHelpers.getObjectField(param.getThisObject(), "mSystemKeyPackages");
                mSystemKeyPackages.remove("com.miui.securitycenter");
                mSystemKeyPackages.remove("com.miui.securityadd");
                mSystemKeyPackages.remove("com.android.phone");
                mSystemKeyPackages.remove("com.android.mms");
                mSystemKeyPackages.remove("com.android.contacts");
                mSystemKeyPackages.remove("com.miui.home");
                mSystemKeyPackages.remove("com.jeejen.family.miui");
                mSystemKeyPackages.remove("com.miui.backup");
                mSystemKeyPackages.remove("com.xiaomi.mihomemanager");
                mSystemKeyPackages.addAll(MainModule.mPrefs.getStringSet("system_forceclose_apps"));
            }
        });
    }

    public static void DisableAnyNotificationBlockHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("android.app.NotificationChannel", lpparam.getClassLoader(), "isBlockable", HookerClassHelper.returnConstant(true));
        ModuleHelper.findAndHookMethod("android.app.NotificationChannel", lpparam.getClassLoader(), "setBlockable", boolean.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.getArgs()[0] = true;
            }
        });
    }
    public static void DisableAnyNotificationBlockHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("android.app.NotificationChannel", lpparam.getClassLoader(), "isBlockable", HookerClassHelper.returnConstant(true));
        ModuleHelper.findAndHookMethod("android.app.NotificationChannel", lpparam.getClassLoader(), "setBlockable", boolean.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.getArgs()[0] = true;
            }
        });
    }

    public static void DisableAnyNotificationHook(PackageReadyParam lpparam) {
        if (lpparam.getPackageName().contains("systemui")) {
            Class<?> NotifyManagerCls = findClass("com.miui.systemui.notification.NotificationSettingsManager", lpparam.getClassLoader());
            XposedHelpers.setStaticBooleanField(NotifyManagerCls, "USE_WHITE_LISTS", false);
        }
        ModuleHelper.hookAllMethods("miui.util.NotificationFilterHelper", lpparam.getClassLoader(), "isNotificationForcedEnabled", HookerClassHelper.returnConstant(false));
        ModuleHelper.findAndHookMethod("miui.util.NotificationFilterHelper", lpparam.getClassLoader(), "isNotificationForcedFor", Context.class, String.class, HookerClassHelper.returnConstant(false));
        ModuleHelper.findAndHookMethod("miui.util.NotificationFilterHelper", lpparam.getClassLoader(), "canSystemNotificationBeBlocked", String.class, HookerClassHelper.returnConstant(true));
        ModuleHelper.findAndHookMethod("miui.util.NotificationFilterHelper", lpparam.getClassLoader(), "containNonBlockableChannel", String.class, HookerClassHelper.returnConstant(false));
        ModuleHelper.findAndHookMethod("miui.util.NotificationFilterHelper", lpparam.getClassLoader(), "getNotificationForcedEnabledList", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.returnAndSkip(new HashSet<String>());
            }
        });
    }

    public static void NotificationImportanceHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.settings.notification.BaseNotificationSettings", lpparam.getClassLoader(), "setPrefVisible", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Object pref = param.getArgs()[0];
                if (pref != null) {
                    String prefKey = (String) XposedHelpers.callMethod(pref, "getKey");
                    if ("importance".equals(prefKey)) {
                        param.getArgs()[1] = true;
                    }
                }
            }
        });
        ClassLoader loader = lpparam.getClassLoader();
        MethodHook setupImportance = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Object settings = param.getThisObject();
                Object pref = XposedHelpers.callMethod(settings, "findPreference", "importance");
                Class<?> listenerType = findClassIfExists("androidx.preference.Preference$OnPreferenceChangeListener", loader);
                if (pref == null || listenerType == null) return;

                XposedHelpers.setObjectField(settings, "mImportance", pref);
                int backup = XposedHelpers.getIntField(settings, "mBackupImportance");
                int index = (int) XposedHelpers.callMethod(pref, "findSpinnerIndexOfValue", String.valueOf(backup));
                if (index >= 0) XposedHelpers.callMethod(pref, "setValueIndex", index);

                Object listener = Proxy.newProxyInstance(loader, new Class<?>[]{listenerType}, (proxy, method, args) -> {
                    if (!"onPreferenceChange".equals(method.getName())) return null;
                    if (!(args[1] instanceof String value)) return false;
                    int selected = Integer.parseInt(value);
                    if (selected < NotificationManager.IMPORTANCE_MIN || selected > NotificationManager.IMPORTANCE_HIGH) {
                        return false;
                    }
                    NotificationChannel channel = (NotificationChannel) XposedHelpers.getObjectField(settings, "mChannel");
                    if (channel == null || Boolean.TRUE.equals(XposedHelpers.callMethod(settings, "isChannelBlocked", channel))
                            || !Boolean.TRUE.equals(XposedHelpers.callMethod(settings, "isChannelConfigurable", channel))) {
                        return false;
                    }
                    XposedHelpers.setObjectField(settings, "mBackupImportance", selected);
                    channel.setImportance(selected);
                    XposedHelpers.callMethod(channel, "lockFields", 4);
                    Object backend = XposedHelpers.getObjectField(settings, "mBackend");
                    String pkg = (String) XposedHelpers.getObjectField(settings, "mPkg");
                    int uid = XposedHelpers.getIntField(settings, "mUid");
                    XposedHelpers.callMethod(backend, "updateChannel", pkg, uid, channel);
                    XposedHelpers.callMethod(settings, "updateDependents", false);
                    return true;
                });
                XposedHelpers.callMethod(pref, "setOnPreferenceChangeListener", listener);
            }
        };
        ModuleHelper.findAndHookMethodSilently("com.android.settings.notification.app.ChannelNotificationSettings",
                loader, "setupChannelDefaultPrefs", setupImportance);
        ModuleHelper.findAndHookMethodSilently("com.android.settings.notification.ChannelNotificationSettings",
                loader, "setupChannelDefaultPrefs", setupImportance);
    }

    public static void HideProximityWarningHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.policy.MiuiScreenOnProximityLock", lpparam.getClassLoader(), "showHint", HookerClassHelper.DO_NOTHING);
        ModuleHelper.findAndHookMethod("com.android.server.policy.MiuiScreenOnProximityLock", lpparam.getClassLoader(), "prepareHintWindow", HookerClassHelper.DO_NOTHING);
    }

    public static void HideLockScreenClockHook(PackageReadyParam lpparam) {
        final boolean[] mToAod = {false};
        MethodHook hideClockHook = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                int visibility = (int)param.getArgs()[0];
                if (visibility == View.VISIBLE && !mToAod[0]) {
                    param.returnAndSkip(null);
                }
            }
        };
        ModuleHelper.findAndHookMethod("com.android.keyguard.clock.KeyguardClockContainer", lpparam.getClassLoader(), "setVisibility", int.class, hideClockHook);
        ModuleHelper.findAndHookMethod("com.android.keyguard.clock.KeyguardClockContainer", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                XposedHelpers.callMethod(param.getThisObject(), "setVisibility", View.GONE);
            }
        });
//        XposedHelpers.findAndHookMethod("com.android.keyguard.clock.KeyguardClockContainer", lpparam.getClassLoader(), "doAnimationToAod", boolean.class, boolean.class, new MethodHook() {
//            @Override
//            protected void before(MethodHookParam param) throws Throwable {
//                mToAod[0] = (boolean)param.getArgs()[0];
//                if (mToAod[0]) {
//                    XposedHelpers.callMethod(param.getThisObject(), "setVisibility", View.VISIBLE);
//                }
//            }
//            @Override
//            protected void after(MethodHookParam param) throws Throwable {
//                boolean mToAod = (boolean)param.getArgs()[0];
//                if (!mToAod) {
//                    XposedHelpers.callMethod(param.getThisObject(), "setVisibility", View.GONE);
//                }
//            }
//        });
    }

    public static void FirstVolumePressHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.audio.AudioService$VolumeController", lpparam.getClassLoader(), "suppressAdjustment", int.class, int.class, boolean.class, new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                int streamType = (int)param.getArgs()[0];
                if (streamType != AudioManager.STREAM_MUSIC) return;
                boolean isMuteAdjust = (boolean)param.getArgs()[2];
                if (isMuteAdjust) return;
                Object mController = XposedHelpers.getObjectField(param.getThisObject(), "mController");
                if (mController == null) return;
                param.setResult(false);
            }
        });
    }

    public static void DisableSystemIntegrityHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("android.util.apk.ApkSignatureVerifier", lpparam.getClassLoader(), "getMinimumSignatureSchemeVersionForTargetSdk", int.class, HookerClassHelper.returnConstant(1));
    }

    public static void NoSignatureVerifyServiceHook(SystemServerStartingParam lpparam) {
        Class <?> SignDetails = findClassIfExists("android.content.pm.SigningDetails", lpparam.getClassLoader());
        Object signUnknown = XposedHelpers.getStaticObjectField(SignDetails, "UNKNOWN");
        ModuleHelper.hookAllMethods(SignDetails, "checkCapability", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                if (param.getThisObject() == signUnknown || param.getArgs()[0] == signUnknown) {
                    param.returnAndSkip(false);
                    return;
                }
                int flags = (int) param.getArgs()[1];
                if (flags != 4) param.returnAndSkip(true);
            }
        });

        ModuleHelper.hookAllConstructors("android.util.jar.StrictJarVerifier", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                XposedHelpers.setObjectField(param.getThisObject(), "signatureSchemeRollbackProtectionsEnforced", false);
            }
        });
        ModuleHelper.hookAllMethods("android.util.jar.StrictJarVerifier", lpparam.getClassLoader(), "verifyMessageDigest", HookerClassHelper.returnConstant(true));
        ModuleHelper.hookAllMethods("android.util.jar.StrictJarVerifier", lpparam.getClassLoader(), "verify", HookerClassHelper.returnConstant(true));
        ModuleHelper.hookAllMethods("com.android.server.pm.PackageManagerServiceUtils", lpparam.getClassLoader(), "verifySignatures", HookerClassHelper.returnConstant(false));
        ModuleHelper.hookAllMethods("com.android.server.pm.InstallPackageHelper", lpparam.getClassLoader(), "doesSignatureMatchForPermissions", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                String packageName = (String) XposedHelpers.callMethod(param.getArgs()[1], "getPackageName");
                String sourcePackageName = (String) param.getArgs()[0];
                if (sourcePackageName.equals(packageName)) {
                    param.returnAndSkip(true);
                }
            }
        });
        ModuleHelper.hookAllMethods("com.android.server.pm.InstallPackageHelper", lpparam.getClassLoader(), "cannotInstallWithBadPermissionGroups", HookerClassHelper.returnConstant(false));
        ModuleHelper.hookAllMethods("com.android.server.pm.permission.PermissionManagerServiceImpl", lpparam.getClassLoader(), "shouldGrantPermissionBySignature", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                boolean isSystem = (boolean) XposedHelpers.callMethod(param.getArgs()[0], "isSystem");
                if (isSystem) {
                    param.returnAndSkip(true);
                }
            }
        });
        ModuleHelper.findAndHookMethod("android.content.pm.ApplicationInfo", lpparam.getClassLoader(), "isSignedWithPlatformKey", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                boolean isSystemSign = (boolean) param.getResult();
                if (!isSystemSign) {
                    int flags = XposedHelpers.getIntField(param.getThisObject(), "flags");
                    param.setResult((flags & 1) != 0 || (flags & 128) != 0);
                }
            }
        });
    }

    public static void ScreenDimTimeHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.power.PowerManagerService", lpparam.getClassLoader(), "readConfigurationLocked", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                float opt = MainModule.mPrefs.getInt("system_dimtime", 0) / 100f;
                XposedHelpers.setIntField(param.getThisObject(), "mMaximumScreenDimDurationConfig", 600000);
                XposedHelpers.setFloatField(param.getThisObject(), "mMaximumScreenDimRatioConfig", opt);
            }
        });
    }

    public static void NoOverscrollAppHook(PackageReadyParam lpparam) {
        MethodHook hookParam = new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.getArgs()[0] = false;
            }
        };

        Class<?> sblCls = findClassIfExists("miuix.springback.view.SpringBackLayout", lpparam.getClassLoader());
        if (sblCls != null) {
            ModuleHelper.hookAllConstructors(sblCls, new MethodHook() {
                @Override
                protected void after(final MethodHookParam param) throws Throwable {
                    try {
                        XposedHelpers.callMethod(param.getThisObject(), "setSpringBackEnable", false);
                    } catch (Throwable t) {
                        try { XposedHelpers.setBooleanField(param.getThisObject(), "mSpringBackEnable", false); } catch (Throwable ignore) {}
                    }
                }
            });
            ModuleHelper.findAndHookMethodSilently(sblCls, "setSpringBackEnable", boolean.class, hookParam);
        }

        Class<?> rrvCls = findClassIfExists("androidx.recyclerview.widget.RemixRecyclerView", lpparam.getClassLoader());
        if (rrvCls != null) {
            ModuleHelper.hookAllConstructors(rrvCls, new MethodHook() {
                @Override
                protected void after(final MethodHookParam param) throws Throwable {
                    ((View)param.getThisObject()).setOverScrollMode(View.OVER_SCROLL_NEVER);
                    try {
                        XposedHelpers.callMethod(param.getThisObject(), "setSpringEnabled", false);
                    } catch (Throwable t) {
                        try { XposedHelpers.setBooleanField(param.getThisObject(), "mSpringEnabled", false); } catch (Throwable ignore) {}
                    }
                }
            });
            ModuleHelper.findAndHookMethodSilently(rrvCls, "setSpringEnabled", boolean.class, hookParam);
        }

        ModuleHelper.findAndHookMethod("android.widget.AbsListView", lpparam.getClassLoader(), "initAbsListView", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                ((AbsListView)param.getThisObject()).setOverScrollMode(View.OVER_SCROLL_NEVER);
            }
        });
    }

    public static void RemoveSecureHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.wm.WindowState", lpparam.getClassLoader(), "isSecureLocked", HookerClassHelper.returnConstant(false));
        ModuleHelper.findAndHookMethod("com.android.server.wm.WindowState", lpparam.getClassLoader(), "setSecureLocked", boolean.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                param.getArgs()[0] = false;
            }
        });
        ModuleHelper.hookAllConstructors("com.android.server.wm.WindowSurfaceController", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                int flags = (int) param.getArgs()[2];
                int secureFlag = 128;
                flags &= ~secureFlag;
                param.getArgs()[2] = flags;
            }
        });
        ModuleHelper.hookAllMethods("com.android.server.wm.WindowManagerServiceImpl", lpparam.getClassLoader(), "notAllowCaptureDisplay", new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                param.returnAndSkip(false);
            }
        });
    }

    public static void RemoveActStartConfirmHook(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllMethods("com.miui.server.SecurityManagerService$LocalService", lpparam.getClassLoader(), "checkAllowStartActivity", HookerClassHelper.returnConstant(true));
    }

    public static void AllowAllKeyguardHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.ExpandedNotification", lpparam.getClassLoader(), "canShowOnKeyguard", new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                boolean mIsFocusNotification = XposedHelpers.getBooleanField(param.getThisObject(), "mIsFocusNotification");
                if (mIsFocusNotification) {
                    param.returnAndSkip(true);
                }
                else {
                    boolean mCanShowOnKeyguard = XposedHelpers.getBooleanField(param.getThisObject(), "mCanShowOnKeyguard");
                    param.returnAndSkip(mCanShowOnKeyguard);
                }
            }
        });
        ModuleHelper.findAndHookMethod("com.miui.systemui.notification.NotificationSettingsManager", lpparam.getClassLoader(), "canShowOnKeyguard", Context.class, String.class, String.class, HookerClassHelper.returnConstant(true));
    }

    public static void AllowAllFloatHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.ExpandedNotification", lpparam.getClassLoader(), "isEnableFloat", HookerClassHelper.returnConstant(true));
        ModuleHelper.findAndHookMethod("com.miui.systemui.notification.NotificationSettingsManager", lpparam.getClassLoader(), "canFloat", Context.class, String.class, String.class, HookerClassHelper.returnConstant(true));
    }

    private static void hookUpdateTime(TextView alarmTime) {
        try {
            Context mContext = alarmTime.getContext();
            long timestamp = ModuleHelper.getNextMIUIAlarmTime(mContext);
            if (timestamp == 0 && MainModule.mPrefs.getBoolean("system_lsalarm_all"))
                timestamp = Helpers.getNextStockAlarmTime(mContext);
            if (timestamp == 0) {
                alarmTime.setText("");
                return;
            }

            StringBuilder alarmStr = new StringBuilder();
            alarmStr.append(ModuleHelper.getModuleRes(mContext).getString(R.string.system_statusbaricons_alarm_title)).append(": ");
            int format = MainModule.mPrefs.getStringAsInt("system_lsalarm_format", 1);
            if (format == 1 || format == 3) {
                SimpleDateFormat dateFormat = new SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(), DateFormat.is24HourFormat(mContext) ? "EHmm" : "EHmma"), Locale.getDefault());
                dateFormat.setTimeZone(TimeZone.getDefault());
                Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                calendar.setTimeInMillis(timestamp);
                alarmStr.append(dateFormat.format(calendar.getTime()));
            }
            if (format == 2 || format == 3) {
                StringBuilder timeStr = new StringBuilder(DateUtils.getRelativeTimeSpanString(timestamp, currentTimeMillis(), 0, DateUtils.FORMAT_ABBREV_RELATIVE));
                timeStr.setCharAt(0, Character.toLowerCase(timeStr.charAt(0)));
                alarmStr.append(format == 3 ? " (" + timeStr + ")" : timeStr);
            }
            alarmTime.setText(alarmStr);
        } catch (Throwable t) {
            XposedHelpers.log(t);
        }
    }

    public static void LockScreenAlarmHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.KeyguardIndicationController", lpparam.getClassLoader(), "setIndicationArea", ViewGroup.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                TextView mTopIndicationView = (TextView) XposedHelpers.getObjectField(param.getThisObject(), "mTopIndicationView");
                mTopIndicationView.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                mTopIndicationView.setVisibility(View.VISIBLE);
                Class<?> MiuiGxzwUtils = findClassIfExists("com.miui.systemui.util.BaseKeyguardUtils", lpparam.getClassLoader());
                boolean hasUdfs = true;
                if (MiuiGxzwUtils != null) {
                    boolean isGxzwLowPosition = (boolean) XposedHelpers.callStaticMethod(MiuiGxzwUtils, "isGxzwLowPosition");
                    hasUdfs = isGxzwLowPosition;
                }
                LinearLayout.LayoutParams layoutParams = (LinearLayout.LayoutParams) mTopIndicationView.getLayoutParams();
                layoutParams.bottomMargin = (int) Helpers.dp2px(hasUdfs ? 80 : 20);
                mTopIndicationView.setLayoutParams(layoutParams);
                ColorStateList mInitialTextColorState = (ColorStateList) XposedHelpers.getObjectField(param.getThisObject(), "mInitialTextColorState");
                mTopIndicationView.setTextColor(mInitialTextColorState);
            }
        });
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.KeyguardIndicationController", lpparam.getClassLoader(), "updateDeviceEntryIndication", boolean.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                TextView mTopIndicationView = (TextView) XposedHelpers.getObjectField(param.getThisObject(), "mTopIndicationView");
                hookUpdateTime(mTopIndicationView);
                ColorStateList mInitialTextColorState = (ColorStateList) XposedHelpers.getObjectField(param.getThisObject(), "mInitialTextColorState");
                mTopIndicationView.setTextColor(mInitialTextColorState);
            }
        });
        ModuleHelper.findAndHookMethod("com.android.keyguard.injector.KeyguardBottomAreaInjector", lpparam.getClassLoader(), "handleBottomButtonClickedAnimation", boolean.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                TextView mTopIndicationView = (TextView) ModuleHelper.getObjectFieldByPath(param.getThisObject(), "mKeyguardIndicationInjector.mKeyguardIndicationController.mTopIndicationView");
                boolean showTips = (boolean) param.getArgs()[0];
                if (showTips) {
                    mTopIndicationView.setVisibility(View.GONE);
                }
                else {
                    mTopIndicationView.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    public static void ScreenshotConfigHook(PackageReadyParam lpparam) {
        int folder = MainModule.mPrefs.getStringAsInt("system_screenshot_path", 1);
        if (folder > 1) {
            MethodData methodData = XposedHelpers.bridge.findMethod(FindMethod.create()
                .searchPackages("com.miui.screenshot.util")
                .matcher(MethodMatcher.create().usingStrings("isNeedUseNewDirPath"))
            ).firstOrThrow(() -> new RuntimeException("Method not found"));

            MethodHook changeSaveDirHook = new MethodHook() {
                @Override
                protected void before(final MethodHookParam param) throws Throwable {
                    int folder = MainModule.mPrefs.getStringAsInt("system_screenshot_path", 1);
                    if (folder == 2) {
                        param.returnAndSkip(true);
                    }
                }
            };
            try {
                Method method = methodData.getMethodInstance(lpparam.getClassLoader());
                ModuleHelper.hookMethod(method, changeSaveDirHook);
            }
            catch (Throwable ign) {
            }
        }
        if (MainModule.mPrefs.getBoolean("system_hidestatusbar_whenscreenshot")) {
            ModuleHelper.findAndHookMethod(Settings.System.class, "getInt", ContentResolver.class, String.class, int.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) throws Throwable {
                    String prefKey = (String) param.getArgs()[1];
                    if ("touch_assistant_enabled".equals(prefKey)
                    ) {
                        param.returnAndSkip(1);
                    }
                }
            });
        }
    }

    public static void ToastTimeHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.notification.NotificationManagerService", lpparam.getClassLoader(), "showNextToastLocked", new MethodHook() {
            @Override
            @SuppressWarnings("unchecked")
            protected void after(final MethodHookParam param) throws Throwable {
                Context mContext = (Context)XposedHelpers.callMethod(param.getThisObject(), "getContext");
                Handler mHandler = (Handler)XposedHelpers.getObjectField(param.getThisObject(), "mHandler");
                ArrayList<Object> mToastQueue = (ArrayList<Object>)XposedHelpers.getObjectField(param.getThisObject(), "mToastQueue");
                if (mContext == null || mHandler == null || mToastQueue == null || mToastQueue.size() == 0) return;
                int mod = (MainModule.mPrefs.getInt("system_toasttime", 0) - 4) * 1000;
                for (Object record: mToastQueue)
                    if (record != null && mHandler.hasMessages(2, record)) {
                        mHandler.removeCallbacksAndMessages(record);
                        int duration = XposedHelpers.getIntField(record, "duration");
                        int delay = Math.max(1000, (duration == 1 ? 3500 : 2000) + mod);
                        mHandler.sendMessageDelayed(Message.obtain(mHandler, 2, record), delay);
                    }
            }
        });

        String windowClass = "com.android.server.wm.DisplayPolicy";
        ModuleHelper.hookAllMethods(windowClass, lpparam.getClassLoader(), "adjustWindowParamsLw", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Object lp = param.getArgs().length == 1 ? param.getArgs()[0] : param.getArgs()[1];
                XposedHelpers.setAdditionalInstanceField(param.getThisObject(), "mPrevHideTimeout", XposedHelpers.getLongField(lp, "hideTimeoutMilliseconds"));
            }

            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Object lp = param.getArgs().length == 1 ? param.getArgs()[0] : param.getArgs()[1];
                long mPrevHideTimeout = (long)XposedHelpers.getAdditionalInstanceField(param.getThisObject(), "mPrevHideTimeout");
                long mHideTimeout = XposedHelpers.getLongField(lp, "hideTimeoutMilliseconds");
                if (mPrevHideTimeout == -1 || mHideTimeout == -1) return;

                long dur = 0;
                if (mPrevHideTimeout == 1000 || mPrevHideTimeout == 4000 || mPrevHideTimeout == 5000 || mPrevHideTimeout == 7000 || mPrevHideTimeout != mHideTimeout)
                    dur = Math.max(1000, 3500 + (MainModule.mPrefs.getInt("system_toasttime", 0) - 4) * 1000);
                if (dur != 0) XposedHelpers.setLongField(lp, "hideTimeoutMilliseconds", dur);
            }
        });
    }

    public static void ClearAllTasksHook(SystemServerStartingParam lpparam) {
        String wpuClass = "com.android.server.wm.WindowProcessUtils";
        ModuleHelper.hookAllMethods(wpuClass, lpparam.getClassLoader(), "getPerceptibleRecentAppList", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                param.setResult(null);
            }
        });
    }

    public static void TapToUnlockHook(PackageReadyParam lpparam) {
        Class<?> NotificationPanelController = findClassIfExists("com.android.systemui.shade.NotificationPanelViewController", lpparam.getClassLoader());
        if (NotificationPanelController == null) {
            XposedHelpers.log("NotificationPanelController not found");
            return;
        }

        Field mTouchHandlerField = XposedHelpers.findField(NotificationPanelController, "mTouchHandler");
        ModuleHelper.findAndHookMethod(mTouchHandlerField.getType(), "handleMiuiTouch", MotionEvent.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                MotionEvent event = (MotionEvent)param.getArgs()[0];
                if (event.getPointerCount() > 1) return;
                int action = event.getActionMasked();
                if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_UP) return;
                Object thisObect = XposedHelpers.getSurroundingThis(param.getThisObject());
                boolean isOnKeyguard = (boolean) XposedHelpers.callMethod(thisObect, "isOnKeyguard");
                Object mQsController = XposedHelpers.getObjectField(thisObect, "mQsController");
                boolean mExpanded = XposedHelpers.getBooleanField(mQsController, "mExpanded");
                if (isOnKeyguard && !mExpanded) {
                    if (action == MotionEvent.ACTION_UP) {
                        Object mKeyguardPanelViewInjector = XposedHelpers.getObjectField(thisObect, "mKeyguardPanelViewInjector");
                        Object mKeyguardMoveHelper = XposedHelpers.getObjectField(mKeyguardPanelViewInjector, "mKeyguardMoveHelper");
                        int mCurrentScreen = XposedHelpers.getIntField(mKeyguardMoveHelper, "mCurrentScreen");
                        if (mCurrentScreen == 0) return;
                        Object keyguardBottomAreaInjector = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.android.keyguard.injector.KeyguardBottomAreaInjector");
                        if (!XposedHelpers.getBooleanField(keyguardBottomAreaInjector, "mTouchAtKeyguardBottomArea")) return;
                        Context mContext = (Context) XposedHelpers.getObjectField(keyguardBottomAreaInjector, "mContext");
                        float mTouchDownX = XposedHelpers.getFloatField(keyguardBottomAreaInjector, "mTouchDownX");
                        float mTouchDownY = XposedHelpers.getFloatField(keyguardBottomAreaInjector, "mTouchDownY");
                        int slop = ViewConfiguration.get(mContext).getScaledTouchSlop();
                        if (Math.abs(event.getX() - mTouchDownX) > slop || Math.abs(event.getY() - mTouchDownY) > slop)
                            return;
                        Object statusBarKeyguardViewManager = XposedHelpers.getObjectField(thisObect, "statusBarKeyguardViewManager");
                        XposedHelpers.callMethod(statusBarKeyguardViewManager, "showBouncer", true);
                        param.setResult(true);
                    }
                }
            }
        });
    }

    public static void TempHideOverlayAppHook(XposedModuleInterface.SystemServerStartingParam lpparam) {
        final int flagIndex = 2;
        ModuleHelper.hookAllConstructors("com.android.server.wm.WindowSurfaceController", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                int windowType = (int) param.getArgs()[4];
                if (windowType != WindowManager.LayoutParams.TYPE_PHONE
                    && windowType != WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY
                    && windowType != WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
                    && windowType != WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) return;
                int flags = (int) param.getArgs()[flagIndex];
                int skipFlag = 64;
                flags |= skipFlag;
                param.getArgs()[flagIndex] = flags;
            }
        });
    }

    public static void GalleryScreenshotPathHook(PackageReadyParam lpparam) {
        Class<?> MIUIStorageConstants = findClass("com.miui.gallery.storage.constants.MIUIStorageConstants", lpparam.getClassLoader());
        int folder = MainModule.mPrefs.getStringAsInt("system_gallery_screenshots_path", 1);
        String ssPath = "";
        if (folder == 2) {
            ssPath = Environment.DIRECTORY_PICTURES + File.separator + "Screenshots";
        }
        else if (folder == 3) {
            ssPath = Environment.DIRECTORY_DCIM + File.separator + "Screenshots";
        }
        if (folder > 1) {
            XposedHelpers.setStaticObjectField(MIUIStorageConstants, "DIRECTORY_SCREENSHOT_PATH", ssPath);
        }

        ModuleHelper.findAndHookMethod("com.miui.gallery.model.dto.Album", lpparam.getClassLoader(), "isMustVisibleAlbum", String.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                if (param.getArgs()[0] != null) {
                    String localPath = (String) param.getArgs()[0];
                    if (localPath.endsWith(File.separator + "Screenshots")) {
                        param.returnAndSkip(true);
                    }
                }
            }
        });
    }

    public static void ScrambleAppLockPINHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllConstructors("com.miui.applicationlock.widget.MiuiNumericInputView", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                LinearLayout keys = (LinearLayout)param.getThisObject();
                ArrayList<View> mRandomViews = new ArrayList<View>();
                View bottom0 = null; View bottom2 = null;
                for (int row = 0; row <= 3; row++) {
                    ViewGroup cols = (ViewGroup)keys.getChildAt(row);
                    for (int col = 0; col <= 2; col++) {
                        if (row == 3)
                            if (col == 0) {
                                bottom0 = cols.getChildAt(col);
                                continue;
                            } else if (col == 2) {
                                bottom2 = cols.getChildAt(col);
                                continue;
                            }
                        mRandomViews.add(cols.getChildAt(col));
                    }
                    cols.removeAllViews();
                }

                Collections.shuffle(mRandomViews);

                int cnt = 0;
                for (int row = 0; row <= 3; row++)
                    for (int col = 0; col <= 2; col++) {
                        ViewGroup cols = (ViewGroup)keys.getChildAt(row);
                        if (row == 3)
                            if (col == 0) {
                                cols.addView(bottom0);
                                continue;
                            } else if (col == 2) {
                                cols.addView(bottom2);
                                continue;
                            }
                        cols.addView(mRandomViews.get(cnt));
                        cnt++;
                    }
            }
        });
    }

    public static void ChargingInfoHook(PackageReadyParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        boolean keyguardIndicationHooked = ModuleHelper.hookAllMethodsSilently(
                "com.android.systemui.keyguard.KeyguardIndicationRotateTextViewController",
                loader, "updateIndication", new MethodHook() {
            @Override
            protected void before(MethodHookParam param) {
                if (param.getArgsCount() != 3 || !Integer.valueOf(3).equals(param.getArgs()[0])) return;
                Object indication = param.getArgs()[1];
                if (indication == null) return;
                Object listener = ModuleHelper.getObjectFieldSilently(indication, "mOnClickListener");
                if (!(listener instanceof View.OnClickListener)) return;
                Object message = ModuleHelper.getObjectFieldSilently(indication, "mMessage");
                if (!(message instanceof CharSequence hint)) return;
                Object view = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mView");
                if (!(view instanceof TextView indicator)) return;
                CharSequence formatted = formatChargingHint(indicator.getContext(), hint);
                if (!TextUtils.equals(hint, formatted)) {
                    if (MainModule.mPrefs.getStringAsInt("system_charginginfo_view", 1) == 1) {
                        indicator.setSingleLine(false);
                    }
                    XposedHelpers.setObjectField(indication, "mMessage", formatted);
                }
            }
        });
        if (keyguardIndicationHooked) return;
        ModuleHelper.findAndHookMethod("com.miui.charge.ChargeUtils", loader, "getChargingHintText",
                int.class, boolean.class, Context.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (param.getResult() instanceof String hint && param.getArgs()[2] instanceof Context context) {
                    param.setResult(formatChargingHint(context, hint).toString());
                }
            }
        });
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.KeyguardIndicationController",
                loader, "setIndicationArea", ViewGroup.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (MainModule.mPrefs.getStringAsInt("system_charginginfo_view", 1) != 1) return;
                Object view = ModuleHelper.getObjectFieldSilently(param.getThisObject(), "mLockScreenIndicationView");
                if (view instanceof TextView indicator) indicator.setSingleLine(false);
            }
        });
    }

    private static CharSequence formatChargingHint(Context context, CharSequence hint) {
        if (TextUtils.isEmpty(hint)) return hint;
        BatteryTelemetry battery = BatteryTelemetry.read(context);
        if (!battery.plugged()) return hint;
        Integer current = battery.currentMicroamps();
        Integer voltage = battery.voltageMicrovolts();
        Integer temperature = battery.temperatureTenths();
        ArrayList<String> values = new ArrayList<>();
        Locale locale = Locale.getDefault();
        if (current != null && MainModule.mPrefs.getBoolean("system_charginginfo_current")) {
            values.add(String.format(locale, "%.2f\u202fA", Math.abs(current / 1_000_000d)));
        }
        if (voltage != null && MainModule.mPrefs.getBoolean("system_charginginfo_voltage")) {
            values.add(String.format(locale, "%.1f\u202fV", voltage / 1_000_000d));
        }
        if (current != null && voltage != null && MainModule.mPrefs.getBoolean("system_charginginfo_wattage")) {
            double watts = Math.abs(current / 1_000_000d) * (voltage / 1_000_000d);
            values.add(String.format(locale, "%.1f\u202fW", watts));
        }
        if (temperature != null && MainModule.mPrefs.getBoolean("system_charginginfo_temp")) {
            values.add(Math.round(temperature / 10f) + "℃");
        }
        if (values.isEmpty()) return hint;
        String details = TextUtils.join(" · ", values);
        return switch (MainModule.mPrefs.getStringAsInt("system_charginginfo_view", 1)) {
            case 1 -> TextUtils.concat(hint, "\n", details);
            case 2 -> TextUtils.concat(hint, " · ", details);
            case 3 -> TextUtils.concat(details, " · ", hint);
            default -> hint;
        };
    }

    public static void NoSOSHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.keyguard.EmergencyButtonController", lpparam.getClassLoader(), "updateEmergencyCallButton", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Button mSOS = (Button) XposedHelpers.getObjectField(param.getThisObject(), "mView");
                if (mSOS.getVisibility() == View.VISIBLE) {
                    mSOS.setVisibility(View.INVISIBLE);
                }
                param.returnAndSkip(null);
            }
        });
    }

    public static void ForceDarkAllAppsHook(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.server.ForceDarkAppListProvider", lpparam.getClassLoader(), "fillDarkModeAppSettingsInfo", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                XposedHelpers.callMethod(param.getArgs()[0], "setShowInSettings", true);
            }
        });
        if (!miui.os.Build.IS_INTERNATIONAL_BUILD) {
            ModuleHelper.findAndHookMethod("com.android.server.ForceDarkAppListManager", lpparam.getClassLoader(), "getDarkModeAppList", long.class, int.class, new MethodHook() {
                @Override
                protected void before(MethodHookParam param) throws Throwable {
                    XposedHelpers.setStaticBooleanField(miui.os.Build.class, "IS_INTERNATIONAL_BUILD", true);
                }
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    XposedHelpers.setStaticBooleanField(miui.os.Build.class, "IS_INTERNATIONAL_BUILD", false);
                }
            });
        }
        ModuleHelper.findAndHookMethod("com.android.server.ForceDarkAppListManager", lpparam.getClassLoader(), "shouldShowInSettings", ApplicationInfo.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                if (param.getArgs()[0] == null) {
                    param.returnAndSkip(false);
                    return;
                }
                ApplicationInfo applicationInfo = (ApplicationInfo) param.getArgs()[0];
                int flags = applicationInfo.flags;
                boolean systemApp = (flags & 1) != 0 || (flags & 128) != 0 || applicationInfo.uid < 10000;
                param.returnAndSkip(!systemApp);
            }
        });
    }

    public static void MaxNotificationIconsHook(PackageReadyParam lpparam) {
        int opt = MainModule.mPrefs.getStringAsInt("system_maxsbicons", 0);
        final int maxIcons = opt == -1 ? 999 : opt;
        ModuleHelper.findAndHookConstructor("com.android.systemui.statusbar.policy.NotificationIconObserver", lpparam.getClassLoader(), Context.class, Handler.class, "com.android.systemui.settings.UserTracker", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Object stateFlowImpl = XposedHelpers.getObjectField(param.getThisObject(), "mMax");
                XposedHelpers.callMethod(stateFlowImpl, "setValue", maxIcons);
            }
        });
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.policy.NotificationIconObserver$notificationIconObserver$1", lpparam.getClassLoader(), "onChange", boolean.class, new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                Object notificationIconObserver = XposedHelpers.getSurroundingThis(param.getThisObject());
                Object stateFlowImpl = XposedHelpers.getObjectField(notificationIconObserver, "mMax");
                XposedHelpers.callMethod(stateFlowImpl, "setValue", maxIcons);
                param.returnAndSkip(null);
            }
        });
    }

    private static void DisableFloatingWindowBlacklistHook(ClassLoader cl) {
        MethodHook clearHook = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                List<String> blackList = (List<String>)param.getResult();
                if (blackList != null) blackList.clear();
                blackList.add("com.android.camera");
                param.setResult(blackList);
            }
        };
        ModuleHelper.hookAllMethodsSilently("android.util.MiuiMultiWindowAdapter", cl, "getListFromCloudData", clearHook);
        ModuleHelper.hookAllMethodsSilently("android.util.MiuiMultiWindowAdapter", cl, "getStartFromFreeformBlackListFromCloud", clearHook);
        ModuleHelper.hookAllMethods("android.util.MiuiMultiWindowAdapter", cl, "getFreeformBlackList", clearHook);
        ModuleHelper.hookAllMethods("android.util.MiuiMultiWindowAdapter", cl, "getFreeformBlackListFromCloud", clearHook);
        ModuleHelper.hookAllMethods("android.util.MiuiMultiWindowAdapter", cl, "setFreeformBlackList", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                List<String> blackList = new ArrayList<String>();
                blackList.add("com.android.camera");
                param.getArgs()[0] = blackList;
            }
        });
        ModuleHelper.findAndHookMethod("android.util.MiuiMultiWindowUtils", cl, "isForceResizeable", HookerClassHelper.returnConstant(true));
        ModuleHelper.hookAllMethodsSilently("android.util.MiuiMultiWindowUtils", cl, "isPkgMainActivityResizeable", HookerClassHelper.returnConstant(true));
    }

    public static void DisableSideBarSuggestionHook(PackageReadyParam lpparam) {
        DisableFloatingWindowBlacklistHook(lpparam.getClassLoader());
    }

    public static void NoFloatingWindowBlacklistHook(SystemServerStartingParam lpparam) {
        MainModule.resHooks.setThemeValueReplacement("android", "string-array", "freeform_black_list", ResourceConstants.module_resize_black_list);
        DisableFloatingWindowBlacklistHook(lpparam.getClassLoader());
        ModuleHelper.findAndHookMethod("com.android.server.wm.MiuiFreeformServiceImpl", lpparam.getClassLoader(), "supportsFreeform", HookerClassHelper.returnConstant(true));
    }

    private static String freeformCallingPackage = "SkipCheck";

    private static final Object freeformRequestLock = new Object();
    private static FreeformRequest pendingFreeformRequest;

    private static void logFreeform(String message) {
        try {
            android.util.Log.e("ButianFreeform", "ButianFreeform " + message);
        } catch (Throwable ignored) {
        }
        try {
            XposedHelpers.log("ButianFreeform " + message);
        } catch (Throwable ignored) {
        }
    }

    private static final class FreeformRequest {
        final String packageName;
        final String componentName;
        final String launchAction;
        final int userId;
        final long expiresAt;

        FreeformRequest(String packageName, String componentName, String launchAction, int userId, long expiresAt) {
            this.packageName = packageName;
            this.componentName = componentName;
            this.launchAction = launchAction;
            this.userId = userId;
            this.expiresAt = expiresAt;
        }

        boolean matches(Intent intent, int launchUser) {
            if (intent == null || packageName == null) return false;
            if (userId >= 0 && launchUser >= 0 && userId != launchUser) return false;
            ComponentName launchedComponent = intent.getComponent();
            return FreeformRequestPolicy.launchedTargetMatches(packageName, componentName, launchAction,
                    launchedComponent == null ? null : launchedComponent.getPackageName(),
                    launchedComponent == null ? null : launchedComponent.flattenToString(),
                    intent.getPackage(), intent.getAction());
        }
    }

    private static boolean consumeFreeformRequest(Intent intent, String callingPackage, int launchUser) {
        synchronized (freeformRequestLock) {
            FreeformRequest request = pendingFreeformRequest;
            if (request == null) {
                logFreeform("consume miss mode=none reason=pending_empty callerKind="
                        + FreeformRequestPolicy.callerKind(callingPackage) + " launchUser=" + launchUser
                        + " targetShape=" + freeformIntentShape(intent));
                return false;
            }
            if (android.os.SystemClock.uptimeMillis() > request.expiresAt) {
                pendingFreeformRequest = null;
                logFreeform("consume expired dropped=true");
                return false;
            }
            if (request.componentName != null) {
                if (!"com.android.systemui".equals(callingPackage)) {
                    logFreeform("consume skip mode=component reason=caller_mismatch pendingRetained=true");
                    return false;
                }
                if (!FreeformRequestPolicy.validComponentUserId(request.userId)
                        || launchUser < 0 || request.userId != launchUser) {
                    pendingFreeformRequest = null;
                    logFreeform("consume blocked mode=component reason=user_mismatch dropped=true");
                    return false;
                }
                pendingFreeformRequest = null;
                boolean matched = request.matches(intent, launchUser);
                if (matched) {
                    logFreeform("consume stage=decision mode=component targetMatch=true allowed=true"
                            + " matchBy=" + (intent.getComponent() != null ? "component" : "implicitPackageAction")
                            + " once=true cleared=true launchUser=" + launchUser);
                } else {
                    String shape = freeformIntentShape(intent);
                    logFreeform("consume miss mode=component reason="
                            + ("unknown".equals(shape) ? "target_unknown" : "target_mismatch")
                            + " targetShape=" + shape
                            + " targetMatch=false allowed=false once=true cleared=true launchUser=" + launchUser);
                }
                return matched;
            }
            if (!request.matches(intent, launchUser)) {
                logFreeform("consume miss mode=legacyPackage reason=target_mismatch pendingRetained=true targetKnown="
                        + (intent != null && intent.getComponent() != null));
                return false;
            }
            pendingFreeformRequest = null;
            logFreeform("consume stage=decision mode=legacyPackage targetMatch=true allowed=true once=true cleared=true");
            return true;
        }
    }

    private static void discardMatchingFreeformRequest(Intent intent, String callingPackage, int launchUser) {
        synchronized (freeformRequestLock) {
            FreeformRequest request = pendingFreeformRequest;
            if (request == null || request.componentName == null) {
                logFreeform("consume skip mode=nativeAlreadyFreeform reason=pending_empty_or_legacy callerKind="
                        + FreeformRequestPolicy.callerKind(callingPackage) + " targetShape="
                        + freeformIntentShape(intent));
                return;
            }
            if (!"com.android.systemui".equals(callingPackage)) {
                logFreeform("consume skip mode=nativeAlreadyFreeform reason=caller_mismatch pendingRetained=true");
                return;
            }
            if (!FreeformRequestPolicy.validComponentUserId(request.userId) || launchUser < 0
                    || request.userId != launchUser) {
                logFreeform("consume blocked mode=nativeAlreadyFreeform reason=user_mismatch");
                return;
            }
            if (!request.matches(intent, launchUser)) {
                logFreeform("consume miss mode=nativeAlreadyFreeform reason=target_mismatch targetShape="
                        + freeformIntentShape(intent));
                return;
            }
            pendingFreeformRequest = null;
            logFreeform("consume stage=decision mode=component nativeAlreadyFreeform=true matchBy="
                    + (intent.getComponent() != null ? "component" : "implicitPackageAction")
                    + " once=true cleared=true");
        }
    }

    private static String freeformIntentShape(Intent intent) {
        if (intent == null) return "unknown";
        if (intent.getComponent() != null) return "component";
        if (intent.getPackage() != null || intent.getAction() != null) return "implicitPackageAction";
        return "unknown";
    }

    private static boolean hasPendingFreeformRequest() {
        synchronized (freeformRequestLock) {
            FreeformRequest request = pendingFreeformRequest;
            if (request != null && android.os.SystemClock.uptimeMillis() > request.expiresAt) {
                pendingFreeformRequest = null;
                logFreeform("consume expired dropped=true source=pendingProbe");
                return false;
            }
            return request != null;
        }
    }

    private static String freeformArgTypes(Object[] args) {
        StringBuilder out = new StringBuilder();
        if (args == null) return "null";
        for (int i = 0; i < args.length; i++) {
            if (i > 0) out.append(',');
            Object arg = args[i];
            out.append(i).append(':');
            if (arg == null) {
                out.append("null");
            } else if (arg instanceof Boolean) {
                out.append("Boolean=").append(arg);
            } else {
                String simple = arg.getClass().getSimpleName();
                out.append(simple.isEmpty() ? arg.getClass().getName() : simple);
            }
        }
        return out.toString();
    }

    private static int freeformLaunchUser(Object activityInfo) {
        try {
            Object appInfo = XposedHelpers.getObjectField(activityInfo, "applicationInfo");
            int uid = XposedHelpers.getIntField(appInfo, "uid");
            Object userId = XposedHelpers.callStaticMethod(UserHandle.class, "getUserId", uid);
            return userId instanceof Integer ? (Integer) userId : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private static Object buildFreeformSafeOptions(Object service, Object[] hookArgs, String packageName,
                                                   ClassLoader loader) {
        if (packageName == null || hookArgs == null || hookArgs.length <= 9) return null;
        try {
            Object supervisor = hookArgs[9];
            Object atms = ModuleHelper.getObjectFieldSilently(supervisor, "mService");
            Object rawContext = ModuleHelper.getObjectFieldSilently(atms, "mContext");
            if (!(rawContext instanceof Context context)) {
                logFreeform("error stage=buildFreeformOptions reason=context_unavailable");
                return null;
            }
            Class<?> utilClass = findClass("android.util.MiuiMultiWindowUtils", loader);
            String contextPkg = "";
            try {
                contextPkg = String.valueOf(context.getPackageName());
            } catch (Throwable ignored) {
            }
            StringBuilder diag = new StringBuilder("diag stage=buildOptions contextClass=")
                    .append(context.getClass().getName())
                    .append(" contextPkgLen=").append(contextPkg.length())
                    .append(" targetPkgLen=").append(packageName.length())
                    .append(" targetPkgHash=").append(Integer.toHexString(packageName.hashCode()))
                    .append(" flagsNoCheck=true ignoredFourthFlag=false");
            String[] boolMethods = {"isUserAMonkey", "supportFreeform"};
            for (String name : boolMethods) {
                try {
                    Object v = XposedHelpers.callStaticMethod(utilClass, name);
                    diag.append(' ').append(name).append('=').append(v);
                } catch (Throwable t) {
                    diag.append(' ').append(name).append("=error:").append(t.getClass().getSimpleName());
                }
            }
            try {
                Object v = XposedHelpers.callStaticMethod(utilClass, "checkAuthority", context);
                diag.append(" checkAuthority=").append(v);
            } catch (Throwable t) {
                diag.append(" checkAuthority=error:").append(t.getClass().getSimpleName());
            }
            try {
                Object v = XposedHelpers.callStaticMethod(utilClass, "isDesktopMode", context);
                diag.append(" desktopMode=").append(v);
            } catch (Throwable t) {
                diag.append(" desktopMode=error:").append(t.getClass().getSimpleName());
            }
            try {
                Object v = XposedHelpers.callStaticMethod(utilClass, "packageSupportFreeform", context, packageName);
                diag.append(" packageSupportFreeform=").append(v);
            } catch (Throwable t) {
                diag.append(" packageSupportFreeform=error:").append(t.getClass().getSimpleName());
            }
            logFreeform(diag.toString());
            ActivityOptions options = android.util.MiuiMultiWindowUtils.getActivityOptions(
                    context, packageName, true, false);
            if (options == null) {
                logFreeform("fallback stage=buildFreeformOptions reason=utility_options_null action=directActivityOptions");
                options = buildDirectFreeformOptions(utilClass, context, packageName);
                if (options == null) {
                    logFreeform("error stage=buildFreeformOptions reason=direct_options_null");
                    return null;
                }
            } else {
                logFreeform("primary stage=buildFreeformOptions optionClass=" + options.getClass().getName());
            }
            try {
                XposedHelpers.callMethod(options, "setFreeformAnimation", false);
            } catch (Throwable ignored) {
            }
            int launchMode = -1;
            try {
                launchMode = XposedHelpers.getIntField(options, "mLaunchWindowingMode");
            } catch (Throwable ignored) {
            }
            if (launchMode != 5) {
                logFreeform("error stage=buildFreeformOptions reason=windowMode_not_freeform mode=" + launchMode);
                return null;
            }
            Bundle bundle = options.toBundle();
            long token = Binder.clearCallingIdentity();
            Object safeOptions;
            try {
                Class<?> safeClass = findClass("com.android.server.wm.SafeActivityOptions", loader);
                safeOptions = XposedHelpers.callStaticMethod(safeClass, "fromBundle", bundle,
                        Binder.getCallingPid(), Binder.getCallingUid());
            } finally {
                Binder.restoreCallingIdentity(token);
            }
            if (safeOptions == null) {
                logFreeform("error stage=buildFreeformOptions reason=safeOptions_null optionClass="
                        + options.getClass().getName());
                return null;
            }
            logFreeform("built stage=freeformOptions mode=" + launchMode + " optionClass="
                    + options.getClass().getName() + " safeClass=" + safeOptions.getClass().getName());
            return safeOptions;
        } catch (Throwable t) {
            logFreeform("error stage=buildFreeformOptions exception=" + t.getClass().getName() + ":" + t.getMessage());
            return null;
        }
    }

    private static ActivityOptions buildDirectFreeformOptions(Class<?> utilClass, Context context,
                                                              String packageName) {
        try {
            ActivityOptions options = ActivityOptions.makeBasic();
            XposedHelpers.callMethod(options, "setLaunchWindowingMode", 5);
            boolean normal = false;
            try {
                Object v = XposedHelpers.callStaticMethod(utilClass, "isNormalFreeForm", context, packageName, null);
                normal = Boolean.TRUE.equals(v);
            } catch (Throwable t) {
                logFreeform("warn stage=directFreeform isNormalFreeForm error=" + t.getClass().getSimpleName());
            }
            android.graphics.Rect bounds = null;
            try {
                Object v = XposedHelpers.callStaticMethod(utilClass, "getCustomFreeformRect",
                        context, -1, -1, false, packageName, normal);
                if (v instanceof android.graphics.Rect) bounds = (android.graphics.Rect) v;
            } catch (Throwable t) {
                logFreeform("warn stage=directFreeform getCustomFreeformRect error=" + t.getClass().getSimpleName());
            }
            android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
            int displayWidth = dm.widthPixels;
            int displayHeight = dm.heightPixels;
            long displayArea = (long) displayWidth * (long) displayHeight;
            int receivedWidth = bounds == null ? -1 : bounds.width();
            int receivedHeight = bounds == null ? -1 : bounds.height();
            long receivedArea = receivedWidth > 0 && receivedHeight > 0
                    ? (long) receivedWidth * (long) receivedHeight : 0L;
            double receivedPct = displayArea > 0 ? receivedArea * 100.0 / displayArea : 0.0;
            boolean acceptedMiuiRect = bounds != null && displayArea > 0
                    && receivedWidth > 0 && receivedHeight > 0
                    && receivedWidth < displayWidth && receivedHeight < displayHeight
                    && bounds.left >= 0 && bounds.top >= 0
                    && bounds.right <= displayWidth && bounds.bottom <= displayHeight
                    && receivedArea * 100L < displayArea * 95L;
            logFreeform("boundsCheck stage=directFreeform display=" + displayWidth + "x" + displayHeight
                    + " received=" + receivedWidth + "x" + receivedHeight + " receivedAreaPct=" + receivedPct
                    + " acceptedMiuiRect=" + acceptedMiuiRect + " maxAreaPct=95.0");
            String boundsSource = "miuiCustomRect";
            if (!acceptedMiuiRect) {
                if (displayWidth <= 0 || displayHeight <= 0) {
                    logFreeform("error stage=directFreeform reason=invalid_display display="
                            + displayWidth + "x" + displayHeight);
                    return null;
                }
                int width = Math.max(1, Math.round(Math.min(displayWidth, displayHeight) * 0.72f));
                int height = Math.max(1, Math.round(Math.max(displayWidth, displayHeight) * 0.58f));
                int left = Math.max(0, (displayWidth - width) / 2);
                int top = Math.max(0, (displayHeight - height) / 3);
                bounds = new android.graphics.Rect(left, top, left + width, top + height);
                boundsSource = "computedCenteredRect";
            }
            XposedHelpers.callMethod(options, "setLaunchBounds", bounds);
            try {
                XposedHelpers.callMethod(options, "setMiuiConfigFlag", 2);
            } catch (Throwable t) {
                logFreeform("warn stage=directFreeform setMiuiConfigFlag error=" + t.getClass().getSimpleName());
            }
            float scale = 1.0f;
            try {
                Object v = XposedHelpers.callStaticMethod(utilClass, "getOriFreeformScale",
                        context, false, normal, false, packageName);
                if (v instanceof Float && ((Float) v) > 0f) scale = (Float) v;
            } catch (Throwable t) {
                logFreeform("warn stage=directFreeform getOriFreeformScale error=" + t.getClass().getSimpleName());
            }
            try {
                Object injector = XposedHelpers.callMethod(options, "getActivityOptionsInjector");
                XposedHelpers.callMethod(injector, "setFreeformScale", scale);
                XposedHelpers.callMethod(injector, "setNormalFreeForm", normal);
            } catch (Throwable t) {
                logFreeform("warn stage=directFreeform injector error=" + t.getClass().getSimpleName());
            }
            int mode = XposedHelpers.getIntField(options, "mLaunchWindowingMode");
            long selectedArea = (long) bounds.width() * (long) bounds.height();
            double selectedPct = displayArea > 0 ? selectedArea * 100.0 / displayArea : 0.0;
            logFreeform("builtDirect stage=directFreeform mode=" + mode + " normalFreeform=" + normal
                    + " boundsSource=" + boundsSource + " bounds=" + bounds.width() + "x" + bounds.height()
                    + " display=" + displayWidth + "x" + displayHeight + " selectedAreaPct=" + selectedPct
                    + " rect=[" + bounds.left + "," + bounds.top + "," + bounds.right + "," + bounds.bottom + "]"
                    + " scale=" + scale + " optionClass=" + options.getClass().getName());
            return mode == 5 ? options : null;
        } catch (Throwable t) {
            logFreeform("error stage=directFreeform exception=" + t.getClass().getName() + ":" + t.getMessage());
            return null;
        }
    }

    private static boolean shouldOpenInFreeForm(Intent intent, String callingPackage, int launchUser) {
        return shouldOpenInFreeForm(intent, callingPackage, launchUser, true);
    }

    private static boolean shouldOpenInFreeForm(Intent intent, String callingPackage, int launchUser,
                                                boolean allowSharePolicy) {
        if (intent == null) {
            logFreeform("decide stage=shouldOpen result=false reason=target_unknown targetShape=unknown callerKind="
                    + FreeformRequestPolicy.callerKind(callingPackage) + " launchUser=" + launchUser);
            return false;
        }
        final List<String> fwBlackList = new ArrayList<String>();
        fwBlackList.add("com.miui.home");
        fwBlackList.add("com.android.camera");
        fwBlackList.add("com.android.systemui");
        ComponentName launchedComponent = intent.getComponent();
        String pkgName = launchedComponent != null ? launchedComponent.getPackageName() : intent.getPackage();
        if (pkgName == null) {
            logFreeform("decide stage=shouldOpen result=false reason=target_unknown targetShape="
                    + freeformIntentShape(intent) + " callerKind="
                    + FreeformRequestPolicy.callerKind(callingPackage) + " launchUser=" + launchUser);
            return false;
        }
        if (fwBlackList.contains(pkgName)) return false;
        boolean pendingNow;
        synchronized (freeformRequestLock) {
            pendingNow = pendingFreeformRequest != null;
        }
        logFreeform("decide stage=shouldOpen callerKind=" + FreeformRequestPolicy.callerKind(callingPackage)
                + " launchUser=" + launchUser + " targetKind=" + FreeformRequestPolicy.targetKind(pkgName)
                + " targetShape=" + freeformIntentShape(intent) + " pending=" + pendingNow);
        boolean requested = consumeFreeformRequest(intent, callingPackage, launchUser);
        if (requested || !allowSharePolicy) return requested;
        final boolean openFwWhenShare = MainModule.mPrefs.getBoolean("system_fw_forcein_actionsend");
        String compClassName = launchedComponent != null ? launchedComponent.getClassName() : "";
        boolean shareAllowed = false;
        if (openFwWhenShare) {
            boolean whitelist = MainModule.mPrefs.getBoolean("system_fw_forcein_actionsend_in_whitelist");
            boolean listed = MainModule.mPrefs.getStringSet("system_fw_forcein_actionsend_apps").contains(pkgName);
            boolean listedAllowed = whitelist ? listed : !listed;
            if (listedAllowed && "com.miui.packageinstaller".equals(pkgName)
                    && compClassName.contains("InstallPrepareAlertActivity")) {
                shareAllowed = true;
            } else if (listedAllowed && "com.tencent.mm".equals(pkgName) && (
                    compClassName.contains(".plugin.base.stub.WXEntryActivity")
                    || compClassName.contains(".plugin.base.stub.WXPayEntryActivity")
                    || compClassName.contains(".plugin.base.stub.WXCustomSchemeEntryActivity")
            )) {
                shareAllowed = true;
            } else if (listedAllowed && "com.tencent.mobileqq".equals(pkgName) && (
                    compClassName.contains(".activity.JumpActivity")
                    || compClassName.contains(".activity.LoginActivity")
                    || compClassName.contains(".agent.AgentActivity")
            )) {
                shareAllowed = true;
            } else if (Intent.ACTION_SEND.equals(intent.getAction()) && intent.getComponent() != null) {
                boolean sameApp = pkgName.equals(callingPackage);
                shareAllowed = ShareWindow.allow(true, whitelist, listed, sameApp,
                        !sameApp && launchUser >= 0 && !fwBlackList.contains(pkgName));
            }
        }
        // The one-shot tile request and share target policy are independent decisions.
        return requested || shareAllowed;
    }

    public static void OpenAppInFreeFormHook(SystemServerStartingParam lpparam) {
        ClassLoader loader = lpparam.getClassLoader();
        boolean receiverHooked = ModuleHelper.findAndHookMethodSilently(
                "com.android.server.wm.ActivityTaskManagerService", loader, "onSystemReady", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                try {
                    Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                    IntentFilter intentFilter = new IntentFilter();
                    intentFilter.addAction(ACTION_PREFIX + "SetFreeFormPackage");
                    BroadcastReceiver mReceiver = new BroadcastReceiver() {
                        @Override
                        public void onReceive(Context context, Intent intent) {
                            try {
                                String action = intent == null ? null : intent.getAction();
                                if (action == null || !action.equals(ACTION_PREFIX + "SetFreeFormPackage")) return;
                                // The producer opts into framework identity sharing. Unshared broadcasts
                                // report -1, and shell/third-party apps report their own non-system UID.
                                int senderUid = getSentFromUid();
                                int expectedUid = android.os.Process.myUid();
                                boolean trustedSender = FreeformRequestPolicy.trustedSender(senderUid, expectedUid);
                                logFreeform("auth stage=receive senderUid=" + senderUid + " expectedUid="
                                        + expectedUid + " trusted=" + trustedSender);
                                if (!trustedSender) {
                                    logFreeform("skip stage=receive reason=untrusted_sender senderUid=" + senderUid
                                            + " expectedUid=" + expectedUid + " pendingRetained=false");
                                    return;
                                }
                                String pkgName = intent.getStringExtra("package");
                                if (pkgName == null || pkgName.isEmpty()) {
                                    logFreeform("skip stage=receive reason=missing_package");
                                    return;
                                }
                                String component = intent.getStringExtra("component");
                                String launchAction = intent.getStringExtra("launchAction");
                                int userId = intent.getIntExtra("userId", -1);
                                long ttl;
                                if (component == null) {
                                    // Legacy notification pendingIntent fallback: package-only and short TTL.
                                    // It is accepted only from the authenticated shared-UID producer above.
                                    ttl = FreeformRequestPolicy.ttlFor(false);
                                    logFreeform("queued stage=receive mode=legacyPackage ttlMs=" + ttl
                                            + " senderAuth=identitySharedUid senderUid=" + senderUid + " once=true");
                                } else {
                                    if (!FreeformRequestPolicy.supportedTarget(pkgName, component)) {
                                        logFreeform("skip stage=receive reason=payload_not_allowlisted");
                                        return;
                                    }
                                    if (!FreeformRequestPolicy.validComponentUserId(userId)) {
                                        logFreeform("skip stage=receive reason=invalid_user");
                                        return;
                                    }
                                    ttl = FreeformRequestPolicy.ttlFor(true);
                                    logFreeform("queued stage=receive mode=component target="
                                            + FreeformRequestPolicy.targetKind(pkgName) + " userId=" + userId
                                            + " ttlMs=" + ttl + " senderAuth=identitySharedUid senderUid=" + senderUid
                                            + " once=true");
                                }
                                FreeformRequest request = new FreeformRequest(pkgName, component,
                                        component == null ? null : launchAction, userId,
                                        android.os.SystemClock.uptimeMillis() + ttl);
                                synchronized (freeformRequestLock) {
                                    pendingFreeformRequest = request;
                                }
                            } catch (Throwable t) {
                                logFreeform("error stage=receive exception=" + t.getClass().getName() + ":" + t.getMessage());
                            }
                        }
                    };
                    mContext.registerReceiver(mReceiver, intentFilter, Context.RECEIVER_EXPORTED);
                    logFreeform("receiver stage=register ok=true action=SetFreeFormPackage senderUidCheck=true"
                            + " identitySharing=required");
                } catch (Throwable t) {
                    logFreeform("error stage=register exception=" + t.getClass().getName() + ":" + t.getMessage());
                }
            }
        });
        logFreeform("hook ATMS.onSystemReady=" + receiverHooked);

        boolean securityHooked = ModuleHelper.findAndHookMethodSilently(
                "com.miui.server.SecurityManagerService$LocalService", loader, "checkGameBoosterPayPassAsUser",
                String.class, Intent.class, int.class, String.class, new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                Intent hookedIntent = param.getArgs().length > 1 && param.getArgs()[1] instanceof Intent
                        ? (Intent) param.getArgs()[1] : null;
                int hookedUser = param.getArgs().length > 2 && param.getArgs()[2] instanceof Integer
                        ? (Integer) param.getArgs()[2] : -1;
                String hookedKind = "unknown";
                if (hookedIntent != null) {
                    ComponentName c = hookedIntent.getComponent();
                    String p = c != null ? c.getPackageName() : hookedIntent.getPackage();
                    if (p != null) hookedKind = FreeformRequestPolicy.targetKind(p);
                }
                boolean nativeResult = param.getResult() instanceof Boolean && (Boolean) param.getResult();
                logFreeform("enter stage=securityCheck callerKind="
                        + FreeformRequestPolicy.callerKind(freeformCallingPackage) + " launchUser=" + hookedUser
                        + " targetKind=" + hookedKind + " targetShape=" + freeformIntentShape(hookedIntent)
                        + " nativeResult=" + nativeResult);
                if (freeformCallingPackage == null || "SkipCheck".equals(freeformCallingPackage)) {
                    logFreeform("skip stage=securityCheck reason=caller_empty_or_skip");
                    return;
                }
                if (!"com.miui.packageinstaller".equals(freeformCallingPackage) && freeformCallingPackage.equals(param.getArgs()[0])) {
                    logFreeform("skip stage=securityCheck reason=caller_equals_targetPackage");
                    return;
                }
                boolean openInFw = (boolean) param.getResult();
                if (!openInFw) {
                    openInFw = shouldOpenInFreeForm(hookedIntent, freeformCallingPackage, hookedUser);
                } else {
                    discardMatchingFreeformRequest(hookedIntent, freeformCallingPackage, hookedUser);
                }
//                XposedHelpers.log("actInfo: " + openInFw + " - " + param.getArgs()[0] +  " - " + freeformCallingPackage + " | " + param.getArgs()[1]);
                param.setResult(openInFw);
            }
        });
        logFreeform("hook SecurityManagerService$LocalService.checkGameBoosterPayPassAsUser=" + securityHooked
                + " signature=String,Intent,int,String");

        boolean freeformHooked = ModuleHelper.hookAllMethodsSilently(
                "com.android.server.wm.MiuiFreeformServiceImpl", loader, "checkStartActivityByFreeForm", new MethodHook() {
            @Override
            protected void before(MethodHookParam param) throws Throwable {
                Object[] hookArgs = param.getArgs();
                // Actual descriptor: (IApplicationThread, ActivityInfo, Intent, String, boolean, int,
                // String, SafeActivityOptions, ActivityRecord, ActivityTaskSupervisor, int, int).
                Intent hookedIntent = hookArgs.length > 2 && hookArgs[2] instanceof Intent
                        ? (Intent) hookArgs[2] : null;
                String hookedKind = "unknown";
                if (hookedIntent != null) {
                    ComponentName c = hookedIntent.getComponent();
                    String p = c != null ? c.getPackageName() : hookedIntent.getPackage();
                    if (p != null) hookedKind = FreeformRequestPolicy.targetKind(p);
                }
                boolean callerPresent = hookArgs.length > 6 && hookArgs[6] instanceof String;
                String rawCaller = callerPresent ? (String) hookArgs[6] : null;
                String callerKind = FreeformRequestPolicy.callerKind(rawCaller);
                boolean pendingNow = hasPendingFreeformRequest();
                if (pendingNow || !"unsupported".equals(hookedKind)) {
                    logFreeform("enter stage=freeformCheck callerKind=" + callerKind
                            + " targetKind=" + hookedKind + " targetShape=" + freeformIntentShape(hookedIntent)
                            + " pending=" + pendingNow + " callerPresent=" + callerPresent
                            + " argsLen=" + hookArgs.length + " argTypes=[" + freeformArgTypes(hookArgs) + "]");
                }
                if ("systemui".equals(callerKind)) {
                    // Real method returns the original options immediately when the calling process is
                    // com.android.systemui, before it ever calls SecurityManagerInternal. Decide here
                    // and return real freeform SafeActivityOptions instead of trying to steer that bypass.
                    int launchUser = freeformLaunchUser(hookArgs.length > 1 ? hookArgs[1] : null);
                    boolean requested = false;
                    if (pendingNow) {
                        requested = shouldOpenInFreeForm(hookedIntent, rawCaller, launchUser, false);
                    } else {
                        logFreeform("decide stage=freeformCheck requested=false pending=false targetShape="
                                + freeformIntentShape(hookedIntent));
                    }
                    if (requested) {
                        ComponentName c = hookedIntent == null ? null : hookedIntent.getComponent();
                        String targetPkg = c != null ? c.getPackageName()
                                : (hookedIntent == null ? null : hookedIntent.getPackage());
                        logFreeform("override stage=freeformCheck requested=true launchUser=" + launchUser
                                + " targetKind=" + FreeformRequestPolicy.targetKind(targetPkg)
                                + " buildFreeform=true nativeEarlyReturnSuppressed=true");
                        Object safeOptions = buildFreeformSafeOptions(param.getThisObject(), hookArgs,
                                targetPkg, loader);
                        if (safeOptions != null) {
                            param.returnAndSkip(safeOptions);
                            logFreeform("override returned stage=freeformCheck resultType="
                                    + safeOptions.getClass().getName() + " requested=true once=true");
                            return;
                        }
                        logFreeform("error stage=freeformCheck reason=build_options_failed fallback=nativeOriginal");
                    } else {
                        logFreeform("native stage=freeformCheck action=keepSystemUiEarlyReturn requested=false"
                                + " pendingAfter=" + hasPendingFreeformRequest());
                    }
                    freeformCallingPackage = "SkipCheck";
                    return;
                }
                if (param.getArgs()[1] != null) {
                    Object safeOptions = param.getArgs()[7];
                    if (safeOptions != null) {
                        ActivityOptions ao = (ActivityOptions) XposedHelpers.getObjectField(safeOptions, "mOriginalOptions");
                        if (ao != null && XposedHelpers.getIntField(ao, "mLaunchWindowingMode") == 5) {
                            freeformCallingPackage = "SkipCheck";
                            logFreeform("skip stage=freeformCheck reason=originalOptionsAlreadyFreeform");
                            return;
                        }
                    }
                    freeformCallingPackage = rawCaller;
                }
            }
        });
        logFreeform("hook MiuiFreeformServiceImpl.checkStartActivityByFreeForm=" + freeformHooked
                + " intentArgIndex=2 callerArgIndex=6 safeOptionsArgIndex=7 dispatcherArgIndex=9"
                + " systemUiEarlyReturnOverride=true");
    }

    public static void MultiWindowPlusHook(SystemServerStartingParam lpparam) {
        // Keep the system split/resize restriction lists intact. Per-task eligibility is
        // decided by the launcher menu hook below, with native capability as the authority.
        android.util.Log.e("ButianMultiWindow", "ButianMultiWindow nativeOnly=true addsCapability="
                + SplitRoute.ADDS_CAPABILITY + " systemListsUntouched=true");
    }

    public static void MultiWindowPlusHook(PackageReadyParam lpparam) {
        if (!lpparam.getPackageName().equals("com.miui.home")) return;
        ClassLoader loader = lpparam.getClassLoader();
        String menuClass = "com.miui.home.recents.views.RecentMenuView";
        boolean supportHooked = ModuleHelper.findAndHookMethodSilently(menuClass, loader, "isSupportMultiWindow", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) {
                boolean nativeSupported = Boolean.TRUE.equals(param.getResult());
                param.setResult(SplitRoute.offer(
                        MainModule.mPrefs.getBoolean("system_fw_splitscreen", false),
                        nativeSupported, menuBoundToCurrentTask(param.getThisObject())));
            }
        });
        boolean clickHooked = ModuleHelper.findAndHookMethodSilently(menuClass, loader, "clickMultiWindowButton",
                View.class, String.class, new MethodHook() {
                    @Override
                    protected void before(final MethodHookParam param) {
                        if (!SplitRoute.offer(MainModule.mPrefs.getBoolean("system_fw_splitscreen", false),
                                true, menuBoundToCurrentTask(param.getThisObject()))) {
                            param.returnAndSkip(null);
                        }
                    }
                });
        try {
            android.util.Log.e("ButianMultiWindow", "ButianMultiWindow gateOnly=true addsCapability="
                    + SplitRoute.ADDS_CAPABILITY + " supportHook=" + supportHooked + " clickHook=" + clickHooked
                    + " nativeAuthority=true");
        } catch (Throwable ignored) {
        }
    }

    private static boolean menuBoundToCurrentTask(Object menu) {
        if (menu == null) return false;
        Object task = ModuleHelper.getObjectFieldSilently(menu, "mTask");
        Object taskView = ModuleHelper.getObjectFieldSilently(menu, "mTaskView");
        if (task == null || task == ModuleHelper.NOT_EXIST_SYMBOL
                || taskView == null || taskView == ModuleHelper.NOT_EXIST_SYMBOL) return false;
        Object boundTask = ModuleHelper.callMethodSilently(taskView, "getTask");
        return boundTask == task;
    }

    public static void MinimalNotificationViewHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.phone.StatusBar", lpparam.getClassLoader(), "updateNotification", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
            if (param.getArgs().length != 3) return;
            Object expandableRow = XposedHelpers.getObjectField(param.getArgs()[0], "row");
            Object mNotificationData = XposedHelpers.getObjectField(param.getThisObject(), "mNotificationData");
            boolean newLowPriority = (boolean)XposedHelpers.callMethod(mNotificationData, "isAmbient", XposedHelpers.callMethod(param.getArgs()[1], "getKey")) && !(boolean)XposedHelpers.callMethod(XposedHelpers.callMethod(param.getArgs()[1], "getNotification"), "isGroupSummary");
            boolean hasEntry = XposedHelpers.callMethod(mNotificationData, "get", XposedHelpers.getObjectField(param.getArgs()[0], "key")) != null;
            boolean isLowPriority = (boolean)XposedHelpers.callMethod(expandableRow, "isLowPriority");
            XposedHelpers.callMethod(expandableRow, "setIsLowPriority", newLowPriority);
            boolean hasLowPriorityChanged = hasEntry && isLowPriority != newLowPriority;
            XposedHelpers.callMethod(expandableRow, "setLowPriorityStateUpdated", hasLowPriorityChanged);
            XposedHelpers.callMethod(expandableRow, "updateNotification", param.getArgs()[0]);
            }
        });
    }

    public static void NotificationChannelSettingsHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethodSilently("com.android.systemui.statusbar.notification.row.MiuiNotificationMenuRow",
                lpparam.getClassLoader(), "createMenuViews", boolean.class, new MethodHook() {
                    @Override
                    protected void after(MethodHookParam param) {
                        if (!MainModule.mPrefs.getBoolean("system_notifchannelsettings")) return;
                        NotificationCompatibility.bindChannelSettings(param.getThisObject());
                    }
                });
    }

    public static void SkipAppLockHook(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllMethods("com.miui.server.AccessController", lpparam.getClassLoader(), "skipActivity", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Intent intent = (Intent)param.getArgs()[0];
                if (intent == null || intent.getComponent() == null) return;
                String pkgName = intent.getComponent().getPackageName();
                String actName = intent.getComponent().getClassName();
                String key = "system_applock_skip_activities";
                String itemStr = MainModule.mPrefs.getString(key, "");
                if (itemStr == null || itemStr.isEmpty()) return;
                String[] itemArr = itemStr.trim().split("\\|");
                for (String uuid: itemArr) {
                    String pkgAct = MainModule.mPrefs.getString(key + "_" + uuid + "_activity", "");
                    if (pkgAct.equals(pkgName + "|" + actName)) param.setResult(true);
                }
            }
        });
    }

    public static void HideLockScreenStatusBarHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.phone.MiuiKeyguardStatusBarView", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                View mKeyguardStatusBar = (View) param.getThisObject();
                mKeyguardStatusBar.setVisibility(View.GONE);
                mKeyguardStatusBar.setTranslationY(-499f);
            }
        });
    }

    public static void MuteVisibleNotificationsHook(PackageReadyParam lpparam) {
        ModuleHelper.hookAllMethods("com.android.systemui.statusbar.notification.policy.MiuiAlertManager", lpparam.getClassLoader(), "buzzBeepBlink", new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
                PowerManager powerMgr = (PowerManager)mContext.getSystemService(Context.POWER_SERVICE);
                if (powerMgr.isInteractive()) {
                    param.returnAndSkip(null);
                }
            }
        });
    }

    public static void BetterPopupsPositionHook(PackageReadyParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.systemui.statusbar.notification.policy.HeadsUpManagerInjector", lpparam.getClassLoader(), "miuiHeadsUpInset", android.content.Context.class, new MethodHook() {
            private int mHeadsUpPaddingTop = 0;
            private int mHeadsUpHeight = 0;
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                Context context = (Context) param.getArgs()[0];
                Resources resources = context.getResources();
                if (mHeadsUpPaddingTop == 0) {
                    int dimId = resources.getIdentifier("heads_up_status_bar_padding", "dimen", "com.android.systemui");
                    mHeadsUpPaddingTop = resources.getDimensionPixelSize(dimId);
                    mHeadsUpHeight = resources.getDimensionPixelSize(resources.getIdentifier("notification_max_heads_up_height", "dimen", "com.android.systemui"));
                }
                if (resources.getConfiguration().orientation != 2) {
                    if (MainModule.mPrefs.getBoolean("system_betterpopups_top")) {
                        param.setResult((int)Helpers.dp2px(6));
                    }
                    else if (MainModule.mPrefs.getBoolean("system_betterpopups_center")) {
                        int mHeadsUpInset = (int) param.getResult();
                        int mStatusBarHeight = mHeadsUpInset - mHeadsUpPaddingTop;
                        int topMargin = (context.getResources().getDisplayMetrics().heightPixels + mStatusBarHeight - mHeadsUpHeight) / 2;
                        param.setResult(topMargin);
                    }
                }
            }
        });
    }

    public static void WallpaperScaleLevelHook(SystemServerStartingParam lpparam) {
        ModuleHelper.hookAllConstructors("com.android.server.wm.WallpaperController", lpparam.getClassLoader(), new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                float scale = MainModule.mPrefs.getInt("system_other_wallpaper_scale", 6) / 10.0f;
                XposedHelpers.setObjectField(param.getThisObject(), "mMaxWallpaperScale", scale);
                ModuleHelper.observePreferenceChange(new ModuleHelper.PreferenceObserver() {
                    public void onChange(String key) {
                        if (key.contains("system_other_wallpaper_scale")) {
                            int val = MainModule.mPrefs.getInt("system_other_wallpaper_scale", 6);
                            XposedHelpers.setObjectField(param.getThisObject(), "mMaxWallpaperScale", val / 10.0f);
                        }
                    }
                });
            }
        });
    }

    public static void Disable72hStrongAuthHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.locksettings.LockSettingsStrongAuth", lpparam.getClassLoader(), "rescheduleStrongAuthTimeoutAlarm", long.class, int.class, HookerClassHelper.DO_NOTHING);
    }
    public static void AllowUntrustedTouchHook(SystemServerStartingParam lpparam) {
        ModuleHelper.findAndHookMethod("com.android.server.wm.WindowState", lpparam.getClassLoader(), "getTouchOcclusionMode", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) throws Throwable {
                int mode = (int) param.getResult();
                if (mode == 1) param.setResult(2);
                else {
                    WindowManager.LayoutParams mAttrs = (WindowManager.LayoutParams) XposedHelpers.getObjectField(param.getThisObject(), "mAttrs");
                    if (mAttrs.type == 2005) {
                        param.setResult(2);
                    }
                }
            }
        });
    }
}
