package name.monwf.customiuizer.mods;

import static name.monwf.customiuizer.mods.utils.XposedHelpers.findClassIfExists;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.inputmethodservice.InputMethodService;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.PowerManager;
import android.os.PowerManager.WakeLock;
import android.os.SystemClock;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.R;
import name.monwf.customiuizer.mods.utils.BackArea;
import name.monwf.customiuizer.mods.utils.HookerClassHelper;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.ShortcutRule;
import name.monwf.customiuizer.mods.utils.VolumeKey;
import name.monwf.customiuizer.mods.utils.XposedHelpers;
import name.monwf.customiuizer.utils.Helpers;

public class Controls {

	private static boolean isPowerPressed = false;
	private static boolean isPowerLongPressed = false;
	private static boolean isVolumePressed = false;
	private static boolean isVolumeLongPressed = false;
	private static boolean isWaitingForPowerLongPressed = false;
	private static boolean isWaitingForVolumeLongPressed = false;
	private static boolean wasRaise2WakeEnabled = false;
	private static Handler mHandler;
	private static boolean isVolumeUpPressed = false;
	private static boolean isVolumeDownPressed = false;
	private static boolean volumeMediaChord = false;
	private static int volumeMediaKey = 0;
	private static Runnable volumeMediaRunnable;
	private static Runnable powerFlashRunnable;

	private static void cancelVolumeMediaTimer() {
		if (mHandler != null && volumeMediaRunnable != null) mHandler.removeCallbacks(volumeMediaRunnable);
		volumeMediaRunnable = null;
		isWaitingForVolumeLongPressed = false;
	}

	private static void cancelPowerFlashTimer() {
		if (mHandler != null && powerFlashRunnable != null) mHandler.removeCallbacks(powerFlashRunnable);
		powerFlashRunnable = null;
		isWaitingForPowerLongPressed = false;
	}

	private static boolean isTorchEnabled(Context mContext) {
		return Settings.Global.getInt(mContext.getContentResolver(), "torch_state", 0) != 0;
	}

	private static void setTorch(Context context, boolean state) {
		if (state) {
			int wakeup = Settings.System.getInt(context.getContentResolver(), "pick_up_gesture_wakeup_mode", 0);
			wasRaise2WakeEnabled = wakeup == 1;
			if (wasRaise2WakeEnabled) Settings.System.putInt(context.getContentResolver(), "pick_up_gesture_wakeup_mode", 0);
		}
		Intent intent = new Intent("miui.intent.action.TOGGLE_TORCH");
		intent.putExtra("miui.intent.extra.IS_ENABLE", state);
		context.sendBroadcast(intent);
	}

	private static final BroadcastReceiver mScreenOnReceiver = new BroadcastReceiver() {
		public void onReceive(final Context context, Intent intent) {
			if (isTorchEnabled(context)) setTorch(context, false);
			if (Helpers.mWakeLock != null && Helpers.mWakeLock.isHeld()) Helpers.mWakeLock.release();
			if (wasRaise2WakeEnabled) {
				wasRaise2WakeEnabled = false;
				Settings.System.putInt(context.getContentResolver(), "pick_up_gesture_wakeup_mode", 1);
			}
		}
	};

	public static void PowerKeyHook(SystemServerStartingParam lpparam) {
		ModuleHelper.hookAllMethods("com.android.server.policy.PhoneWindowManager", lpparam.getClassLoader(), "init", new MethodHook() {
			@Override
			protected void after(MethodHookParam param) throws Throwable {
				Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
				mContext.registerReceiver(mScreenOnReceiver, new IntentFilter(Intent.ACTION_SCREEN_ON));
			}
		});

		ModuleHelper.findAndHookMethod("com.android.server.policy.MiuiPhoneWindowManager", lpparam.getClassLoader(), "interceptKeyBeforeQueueing", KeyEvent.class, int.class, new MethodHook() {
			@Override
			protected void before(final MethodHookParam param) throws Throwable {
				// Power and volkeys are pressed at the same time
				KeyEvent keyEvent = (KeyEvent)param.getArgs()[0];

				int keycode = keyEvent.getKeyCode();
				int action = keyEvent.getAction();
				int flags = keyEvent.getFlags();

				// Ignore repeated KeyEvents simulated on Power Key Up
				if ((flags & KeyEvent.FLAG_VIRTUAL_HARD_KEY) == KeyEvent.FLAG_VIRTUAL_HARD_KEY) return;
				if ((flags & KeyEvent.FLAG_FROM_SYSTEM) != KeyEvent.FLAG_FROM_SYSTEM || keycode != KeyEvent.KEYCODE_POWER) return;
				if (keyEvent.isCanceled() || (action == KeyEvent.ACTION_UP && isVolumePressed)) {
					cancelPowerFlashTimer();
					isPowerPressed = false;
					isPowerLongPressed = false;
					return;
				}
				if (isVolumePressed) {
					cancelVolumeMediaTimer();
					volumeMediaChord = true;
					cancelPowerFlashTimer();
					return;
				}

				// Power long press
				final Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
				final PowerManager mPowerManager = (PowerManager)XposedHelpers.getObjectField(param.getThisObject(), "mPowerManager");
				if (mPowerManager.isInteractive() || inCall(mContext)) {
					cancelPowerFlashTimer();
					isPowerPressed = false;
					isPowerLongPressed = false;
					return;
				}
				//XposedHelpers.log("PowerKeyHook", "interceptKeyBeforeQueueing: " + param.getArgs()[1] + ", isTracking: " + keyEvent.isTracking() + " | Source: " + keyEvent.getSource() + " | KeyCode: " + keyEvent.getKeyCode() + " | Action: " + keyEvent.getAction() + " | RepeatCount: " + keyEvent.getRepeatCount()+ " | Flags: " + keyEvent.getFlags());
				if (action == KeyEvent.ACTION_DOWN) {
					if (isPowerPressed || keyEvent.getRepeatCount() != 0) {
						if (isPowerPressed) param.returnAndSkip(0);
						return;
					}
					if (!MainModule.mPrefs.getBoolean("controls_powerflash")) return;
					isPowerPressed = true;
					isPowerLongPressed = false;

					mHandler = (Handler)XposedHelpers.getObjectField(param.getThisObject(), "mHandler");

					int longPressDelay = ShortcutRule.torchDelay(ViewConfiguration.getLongPressTimeout(),
							MainModule.mPrefs.getBoolean("controls_powerflash_delay"));
					// Post only one delayed runnable that waits for long press timeout
					if (mHandler == null) {
						isPowerPressed = false;
						return;
					}
					if (!isWaitingForPowerLongPressed) {
						powerFlashRunnable = new Runnable() {
							@Override
							@SuppressLint("Wakelock")
							public void run() {
								powerFlashRunnable = null;
								if (isPowerPressed && !mPowerManager.isInteractive() && !inCall(mContext) && !isVolumePressed && !volumeMediaChord) {
									isPowerLongPressed = true;

									if (Helpers.mWakeLock == null) {
										Helpers.mWakeLock = mPowerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "miuizer:flashlight");
									}

									if (!isTorchEnabled(mContext)) {
										setTorch(mContext, true);
										if (!Helpers.mWakeLock.isHeld()) Helpers.mWakeLock.acquire(600000);
									} else {
										setTorch(mContext, false);
										if (Helpers.mWakeLock.isHeld()) Helpers.mWakeLock.release();
									}
								}
								isWaitingForPowerLongPressed = false;
							}
						};
						isWaitingForPowerLongPressed = true;
						mHandler.postDelayed(powerFlashRunnable, longPressDelay);
					}

					param.returnAndSkip(0);
				}

				if (action == KeyEvent.ACTION_UP) {
					cancelPowerFlashTimer();
					if (isPowerPressed && isPowerLongPressed) param.returnAndSkip(0);
					if (isPowerPressed && !isPowerLongPressed) try {
						if (isTorchEnabled(mContext)) setTorch(mContext, false);
						if (Helpers.mWakeLock != null && Helpers.mWakeLock.isHeld()) Helpers.mWakeLock.release();
						XposedHelpers.callMethod(mPowerManager, "wakeUp", SystemClock.uptimeMillis());
						param.returnAndSkip(0);
					} catch (Throwable t) {
						XposedHelpers.log(t);
					} else if (wasRaise2WakeEnabled && !isTorchEnabled(mContext)) {
						wasRaise2WakeEnabled = false;
						Settings.System.putInt(mContext.getContentResolver(), "pick_up_gesture_wakeup_mode", 1);
					}
					isPowerPressed = false;
					isWaitingForPowerLongPressed = false;
				}
			}
		});
	}

	public static void VolumeMediaButtonsHook(SystemServerStartingParam lpparam) {
		ModuleHelper.findAndHookMethod("com.android.server.policy.MiuiPhoneWindowManager", lpparam.getClassLoader(), "interceptKeyBeforeQueueing", KeyEvent.class, int.class, new MethodHook() {
			@Override
			@SuppressLint("MissingPermission")
			protected void before(final MethodHookParam param) throws Throwable {
				final KeyEvent keyEvent = (KeyEvent)param.getArgs()[0];
				int keycode = keyEvent.getKeyCode();
				int action = keyEvent.getAction();
				int flags = keyEvent.getFlags();
				// Ignore repeated KeyEvents simulated on volume Key Up
				if ((flags & KeyEvent.FLAG_VIRTUAL_HARD_KEY) == KeyEvent.FLAG_VIRTUAL_HARD_KEY) return;
				if ((flags & KeyEvent.FLAG_FROM_SYSTEM) != KeyEvent.FLAG_FROM_SYSTEM) return;
				if (keycode == KeyEvent.KEYCODE_POWER && isVolumePressed) {
					cancelVolumeMediaTimer();
					volumeMediaChord = true;
					return;
				}
				if (keycode != KeyEvent.KEYCODE_VOLUME_UP && keycode != KeyEvent.KEYCODE_VOLUME_DOWN) return;
				if (action == KeyEvent.ACTION_UP && keycode != volumeMediaKey) return;
				if (action == KeyEvent.ACTION_DOWN && isVolumePressed && keycode != volumeMediaKey) {
					cancelVolumeMediaTimer();
					volumeMediaChord = true;
					return;
				}
				final int configuredAction = keycode == KeyEvent.KEYCODE_VOLUME_UP
						? MainModule.mPrefs.getStringAsInt("controls_volumemedia_up", 0)
						: MainModule.mPrefs.getStringAsInt("controls_volumemedia_down", 0);
				// An unconfigured direction always belongs to the system; 0 never takes over.
				if (action == KeyEvent.ACTION_DOWN && !VolumeKey.media(false, true, false, configuredAction)) return;
				final Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
				final PowerManager mPowerManager = (PowerManager)XposedHelpers.getObjectField(param.getThisObject(), "mPowerManager");
				final boolean isUp = keycode == KeyEvent.KEYCODE_VOLUME_UP;
				if (keyEvent.isCanceled() || mPowerManager.isInteractive() || inCall(mContext)) {
					if (keycode == volumeMediaKey) {
						cancelVolumeMediaTimer();
						isVolumeUpPressed = isVolumeDownPressed = isVolumePressed = isVolumeLongPressed = false;
						volumeMediaKey = 0;
						volumeMediaChord = false;
					}
					return;
				}
				if (action == KeyEvent.ACTION_DOWN && !isVolumePressed) {
					if (keyEvent.getRepeatCount() != 0) return;
					try {
						if (!GlobalActions.isMediaActionsAllowed(mContext)) return;
					} catch (Throwable unavailable) { return; }
				}
				if (action == KeyEvent.ACTION_DOWN) {
					if (isPowerPressed || (isUp ? isVolumeDownPressed : isVolumeUpPressed)) {
						cancelVolumeMediaTimer();
						cancelPowerFlashTimer();
						volumeMediaChord = true;
						return;
					}
					if (isUp ? isVolumeUpPressed : isVolumeDownPressed) {
						param.returnAndSkip(0);
						return;
					}
					if (isUp) isVolumeUpPressed = true; else isVolumeDownPressed = true;
					isVolumePressed = true;
					isVolumeLongPressed = false;
					volumeMediaChord = false;
					volumeMediaKey = keycode;
					mHandler = (Handler)XposedHelpers.getObjectField(param.getThisObject(), "mHandler");
					cancelVolumeMediaTimer();
					if (mHandler != null) {
						volumeMediaRunnable = new Runnable() {
							public void run() {
								volumeMediaRunnable = null;
								isWaitingForVolumeLongPressed = false;
								if (volumeMediaChord || isPowerPressed || inCall(mContext) || volumeMediaKey != keycode || !isVolumePressed) return;
								try {
									boolean allowed = GlobalActions.isMediaActionsAllowed(mContext);
									if (VolumeKey.media(mPowerManager.isInteractive(), allowed, volumeMediaChord, configuredAction)) {
										isVolumeLongPressed = true;
										GlobalActions.sendDownUpKeyEvent(mContext, configuredAction, true);
									}
								} catch (Throwable t) {
									XposedHelpers.log(t);
								}
							}
						};
						isWaitingForVolumeLongPressed = true;
						mHandler.postDelayed(volumeMediaRunnable, ViewConfiguration.getLongPressTimeout());
						}
					param.returnAndSkip(0);
				} else if (action == KeyEvent.ACTION_UP) {
					if (!(isUp ? isVolumeUpPressed : isVolumeDownPressed)) return;
					cancelVolumeMediaTimer();
					if (isUp) isVolumeUpPressed = false; else isVolumeDownPressed = false;
					isVolumePressed = isVolumeUpPressed || isVolumeDownPressed;
					boolean chord = volumeMediaChord || isPowerPressed;
					boolean longPressed = isVolumeLongPressed && volumeMediaKey == keycode;
					if (volumeMediaKey == keycode) isVolumeLongPressed = false;
					if (chord) {
						volumeMediaChord = false;
						if (!isVolumePressed) volumeMediaKey = 0;
						param.returnAndSkip(0);
						return;
					}
					try {
						if (!longPressed) {
							AudioManager am = (AudioManager)mContext.getSystemService(Context.AUDIO_SERVICE);
							TelecomManager tm = (TelecomManager)mContext.getSystemService(Context.TELECOM_SERVICE);
							WakeLock mBroadcastWakeLock = (WakeLock)XposedHelpers.getObjectField(param.getThisObject(), "mBroadcastWakeLock");
							int k = isUp ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
							mBroadcastWakeLock.acquire(5000);
							try {
								if (am.isMusicActive()) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, k, 0);
								else if (tm.isInCall()) am.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, k, 0);
								else if (Settings.System.getInt(mContext.getContentResolver(), "volumekey_wake_screen", 0) == 1)
									XposedHelpers.callMethod(mPowerManager, "wakeUp", SystemClock.uptimeMillis());
							} finally {
								if (mBroadcastWakeLock.isHeld()) mBroadcastWakeLock.release();
							}
						}
					} catch (Throwable t) {
						XposedHelpers.log(t);
					} finally {
						if (!isVolumePressed) volumeMediaKey = 0;
					}
					param.returnAndSkip(0);
				}
			}
		});
	}

	public static void VolumeMediaPlayerHook(PackageReadyParam lpparam) {
		Class<?> MediaPlayerCls = XposedHelpers.findClass("android.media.MediaPlayer", lpparam.getClassLoader());
		ModuleHelper.findAndHookMethod(MediaPlayerCls, "pause", new MethodHook() {
			@Override
			protected void before(final MethodHookParam param) throws Throwable {
				Context mContext = ModuleHelper.findContext(lpparam);
				int mStreamType = (int)XposedHelpers.findMethodExact(MediaPlayerCls, "getAudioStreamType").invoke(param.getThisObject());
				if (mContext != null && (mStreamType == AudioManager.STREAM_MUSIC || mStreamType == 0x80000000)) {
					Intent intent = new Intent(GlobalActions.ACTION_PREFIX + "SaveLastMusicPausedTime");
					intent.setPackage("com.android.systemui");
					mContext.sendBroadcast(intent);
				}
			}
		});
	}

	public static void VolumeCursorHook(PackageReadyParam lpparam) {
		ModuleHelper.findAndHookMethod("android.inputmethodservice.InputMethodService", lpparam.getClassLoader(), "onKeyDown", int.class, KeyEvent.class, new MethodHook() {
			@Override
			protected void before(final MethodHookParam param) throws Throwable {
				InputMethodService ims = (InputMethodService)param.getThisObject();
				int code = (int)param.getArgs()[0];
				if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return;
				String pkgName = Settings.Global.getString(ims.getContentResolver(), Helpers.modulePkg + ".foreground.package");
				boolean excluded = MainModule.mPrefs.getStringSet("controls_volumecursor_apps").contains(pkgName);
				boolean reverse = MainModule.mPrefs.getBoolean("controls_volumecursor_reverse");
				int direction = VolumeKey.cursor(code == KeyEvent.KEYCODE_VOLUME_UP, reverse, ims.isInputViewShown(), excluded);
				if (direction == 0) return;
				ims.sendDownUpKeyEvents(direction < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
				Object paired = XposedHelpers.getAdditionalInstanceField(ims, "nuwaVolumeCursorPaired");
				HashSet<Integer> keys = paired instanceof HashSet ? (HashSet<Integer>)paired : new HashSet<>();
				keys.add(code);
				XposedHelpers.setAdditionalInstanceField(ims, "nuwaVolumeCursorPaired", keys);
				param.returnAndSkip(true);
			}
		});
		ModuleHelper.findAndHookMethod("android.inputmethodservice.InputMethodService", lpparam.getClassLoader(), "onKeyUp", int.class, KeyEvent.class, new MethodHook() {
			@Override
			protected void before(final MethodHookParam param) throws Throwable {
				InputMethodService ims = (InputMethodService)param.getThisObject();
				int code = (int)param.getArgs()[0];
				if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return;
				Object paired = XposedHelpers.getAdditionalInstanceField(ims, "nuwaVolumeCursorPaired");
				if (!(paired instanceof HashSet<?> keys)) return;
				if (!keys.remove(code)) return;
				if (keys.isEmpty()) XposedHelpers.removeAdditionalInstanceField(ims, "nuwaVolumeCursorPaired");
				param.returnAndSkip(true);
			}
		});
	}

	private static boolean handleNavBarAction(Context context, String key) {
		int action = MainModule.mPrefs.getInt(key + "_action", 1);
		if (action >= 85 && action <= 88) {
			if (GlobalActions.isMediaActionsAllowed(context)) {
				GlobalActions.sendDownUpKeyEvent(context, action, false);
			}
			return true;
		} else if (action == 1) {
			try {
				Toast.makeText(ModuleHelper.getModuleContext(context), R.string.controls_navbar_noaction, Toast.LENGTH_SHORT).show();
			} catch (Throwable ignore) {}
			return false;
		} else {
			return GlobalActions.handleAction(context, key);
		}
	}

	private static void reposNavBarButtons(FrameLayout navbar) {
		Context mContext = navbar.getContext();
		int displayRotation = navbar.getContext().getDisplay().getRotation();
		float density = mContext.getResources().getDisplayMetrics().density;
		int margin = Math.round(MainModule.mPrefs.getInt("controls_navbarmargin", 0) * density);
		if (displayRotation == Surface.ROTATION_0) {
			ImageView hleft = navbar.findViewWithTag("custom_left_horiz");
			if (hleft != null) {
				LinearLayout leftbtn = (LinearLayout) hleft.getParent();
				FrameLayout.LayoutParams lpl = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.MATCH_PARENT);
				lpl.leftMargin += margin;
				lpl.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
				leftbtn.setLayoutParams(lpl);
			}

			ImageView hright = navbar.findViewWithTag("custom_right_horiz");
			if (hright != null) {
				LinearLayout rightbtn = (LinearLayout) hright.getParent();
				FrameLayout.LayoutParams lpr = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.MATCH_PARENT);
				lpr.rightMargin += margin;
				lpr.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
				rightbtn.setLayoutParams(lpr);
			}
		}
		else  {
			ImageView vleft = navbar.findViewWithTag("custom_left_vert");
			ImageView vright = navbar.findViewWithTag("custom_right_vert");

			LinearLayout leftbtn = null;
			if (vleft != null) {
				leftbtn = (LinearLayout) vleft.getParent();
			}
			FrameLayout.LayoutParams lpl = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);

			LinearLayout rightbtn = null;
			if (vright != null) {
				rightbtn = (LinearLayout) vright.getParent();
			}
			FrameLayout.LayoutParams lpr = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
			if (displayRotation == Surface.ROTATION_270) {
				lpl.topMargin += margin;
				lpl.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;

				lpr.bottomMargin += margin;
				lpr.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
			}
			else if (displayRotation == Surface.ROTATION_90) {
				lpr.topMargin += margin;
				lpr.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;

				lpl.bottomMargin += margin;
				lpl.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
			}
			if (leftbtn != null) leftbtn.setLayoutParams(lpl);
			if (rightbtn != null) rightbtn.setLayoutParams(lpr);
		}
	}

	private static void addCustomNavBarKeys(boolean isVertical, Context mContext, FrameLayout navButtons, Class<?> kbrCls) {
		Drawable dot1;
		Drawable dot2;
		try {
			Context modCtx = ModuleHelper.getModuleContext(mContext);
			Resources modRes = ModuleHelper.getModuleRes(mContext);
			dot1 = modRes.getDrawable(R.drawable.ic_sysbar_dot_bottomleft, modCtx.getTheme());
			dot2 = modRes.getDrawable(R.drawable.ic_sysbar_dot_topright, modCtx.getTheme());
		} catch (Throwable t) {
			XposedHelpers.log(t);
			return;
		}

		LinearLayout leftbtn = new LinearLayout(mContext);
		ImageView left = new ImageView(mContext);

		LinearLayout.LayoutParams lplc;
		if (isVertical)
			lplc = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
		else
			lplc = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT);
		left.setLayoutParams(lplc);
		left.setImageDrawable(dot1);
		left.setAlpha(0.9f);
		left.setTag("custom_left" + (isVertical ? "_vert" : "_horiz"));
		if (kbrCls != null) try {
			Drawable lripple = (Drawable)kbrCls.getConstructor(Context.class, View.class).newInstance(mContext, leftbtn);
			leftbtn.setBackground(lripple);
		} catch (Throwable ignore) {}
		leftbtn.setClickable(true);
		leftbtn.setHapticFeedbackEnabled(true);
		leftbtn.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				handleNavBarAction(v.getContext(), "controls_navbarleft");
			}
		});
		leftbtn.setOnLongClickListener(new View.OnLongClickListener() {
			@Override
			public boolean onLongClick(View v) {
				return handleNavBarAction(v.getContext(), "controls_navbarleftlong");
			}
		});
		leftbtn.addView(left);

		LinearLayout rightbtn = new LinearLayout(mContext);
		ImageView right = new ImageView(mContext);
		LinearLayout.LayoutParams lprc;
		if (isVertical)
			lprc = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
		else
			lprc = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT);
		right.setLayoutParams(lprc);
		right.setImageDrawable(dot2);
		right.setAlpha(0.9f);
		right.setTag("custom_right" + (isVertical ? "_vert" : "_horiz"));
		if (kbrCls != null) try {
			Drawable rripple = (Drawable)kbrCls.getConstructor(Context.class, View.class).newInstance(mContext, rightbtn);
			rightbtn.setBackground(rripple);
		} catch (Throwable ignore) {}
		rightbtn.setClickable(true);
		rightbtn.setHapticFeedbackEnabled(true);
		rightbtn.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				handleNavBarAction(v.getContext(), "controls_navbarright");
			}
		});
		rightbtn.setOnLongClickListener(new View.OnLongClickListener() {
			@Override
			public boolean onLongClick(View v) {
				return handleNavBarAction(v.getContext(), "controls_navbarrightlong");
			}
		});
		rightbtn.addView(right);

		boolean hasLeftAction = MainModule.mPrefs.getInt("controls_navbarleft_action", 1) > 1 || MainModule.mPrefs.getInt("controls_navbarleftlong_action", 1) > 1;
		boolean hasRightAction = MainModule.mPrefs.getInt("controls_navbarright_action", 1) > 1 || MainModule.mPrefs.getInt("controls_navbarrightlong_action", 1) > 1;

//		float part = 0.55f;
		if (isVertical) {
			if (hasRightAction) {
				navButtons.addView(rightbtn, 0);
//				lp2.weight = Math.round(lp2.weight * part);
			}
			if (hasLeftAction) {
				navButtons.addView(leftbtn, navButtons.getChildCount());
//				lp1.weight = Math.round(lp1.weight * part);
			}
		} else {
			if (hasLeftAction) {
				navButtons.addView(leftbtn, 0);
//				lp1.weight = Math.round(lp1.weight * part);
			}
			if (hasRightAction) {
				navButtons.addView(rightbtn, navButtons.getChildCount());
//				lp2.weight = Math.round(lp2.weight * part);
			}
		}
	}

	public static void NavBarButtonsHook(PackageReadyParam lpparam) {
		ModuleHelper.findAndHookMethod("com.android.systemui.navigationbar.NavigationBarView", lpparam.getClassLoader(), "onFinishInflate", new MethodHook() {
			@Override
			protected void after(final MethodHookParam param) throws Throwable {
				FrameLayout navBar = (FrameLayout) param.getThisObject();
				Context mContext = navBar.getContext();
				ViewGroup mHorizontal = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "mHorizontal");
				ViewGroup mVertical = (ViewGroup) XposedHelpers.getObjectField(param.getThisObject(), "mVertical");
				int navButtonsId = navBar.getResources().getIdentifier("nav_buttons", "id", lpparam.getPackageName());
				FrameLayout navButtons0 = mHorizontal.findViewById(navButtonsId);
				FrameLayout navButtons90 = mVertical.findViewById(navButtonsId);

				Class<?> kbrCls = findClassIfExists("com.android.systemui.statusbar.phone.MiuiKeyButtonRipple", lpparam.getClassLoader());
				addCustomNavBarKeys(false, mContext, navButtons0, kbrCls);
				addCustomNavBarKeys(true, mContext, navButtons90, kbrCls);
				reposNavBarButtons(navBar);
			}
		});

		ModuleHelper.findAndHookMethod("com.android.systemui.navigationbar.NavigationBarTransitions", lpparam.getClassLoader(), "applyDarkIntensity", float.class, new MethodHook() {
			@Override
			protected void after(final MethodHookParam param) throws Throwable {
				FrameLayout navbar = (FrameLayout)XposedHelpers.getObjectField(param.getThisObject(), "mView");
				boolean isDark = (float)param.getArgs()[0] > 0.5f;
				ImageView hleft = navbar.findViewWithTag("custom_left_horiz");
				ImageView vleft = navbar.findViewWithTag("custom_left_vert");
				ImageView hright = navbar.findViewWithTag("custom_right_horiz");
				ImageView vright = navbar.findViewWithTag("custom_right_vert");

				Context modCtx = ModuleHelper.getModuleContext(navbar.getContext());
				Resources modRes = ModuleHelper.getModuleRes(navbar.getContext());
				if (isDark) {
					Drawable darkImg1 = modRes.getDrawable(R.drawable.ic_sysbar_dot_bottomleft_dark, modCtx.getTheme());
					Drawable darkImg2 = modRes.getDrawable(R.drawable.ic_sysbar_dot_topright_dark, modCtx.getTheme());
					if (hleft != null) hleft.setImageDrawable(darkImg1);
					if (vleft != null) vleft.setImageDrawable(darkImg1);
					if (hright != null) hright.setImageDrawable(darkImg2);
					if (vright != null) vright.setImageDrawable(darkImg2);
				} else {
					Drawable lightImg1 = modRes.getDrawable(R.drawable.ic_sysbar_dot_bottomleft, modCtx.getTheme());
					Drawable lightImg2 = modRes.getDrawable(R.drawable.ic_sysbar_dot_topright, modCtx.getTheme());
					if (hleft != null) hleft.setImageDrawable(lightImg1);
					if (vleft != null) vleft.setImageDrawable(lightImg1);
					if (hright != null) hright.setImageDrawable(lightImg2);
					if (vright != null) vright.setImageDrawable(lightImg2);
				}
			}
		});
		ModuleHelper.findAndHookMethod("com.android.systemui.navigationbar.NavigationBarView", lpparam.getClassLoader(), "onConfigurationChanged", Configuration.class,
		new MethodHook() {
			@Override
			protected void after(final MethodHookParam param) throws Throwable {
				FrameLayout navbar = (FrameLayout) param.getThisObject();
				reposNavBarButtons(navbar);
			}
		});
	}

	public static void NavBarActionsHook(SystemServerStartingParam lpparam) {
		final HashMap<String, String> mKeyMap = new HashMap();
		mKeyMap.put("long_press_back_key", "controls_backlong_action");
		mKeyMap.put("long_press_home_key", "controls_homelong_action");
		mKeyMap.put("long_press_menu_key", "controls_menulong_action");
		ModuleHelper.findAndHookMethod("com.android.server.policy.MiuiSingleKeyRule", lpparam.getClassLoader(), "getFunction", String.class, new MethodHook() {
			@Override
			protected void before(MethodHookParam param) throws Throwable {
				String action = (String)param.getArgs()[0];
				if (mKeyMap.containsKey(action)) {
					int opt = MainModule.mPrefs.getInt(mKeyMap.get(action), 1);
					if (opt > 1) {
						param.returnAndSkip(mKeyMap.get(action));
					}
				}
			}
		});
		ModuleHelper.findAndHookMethod("com.miui.server.input.util.ShortCutActionsUtils", lpparam.getClassLoader(), "triggerFunction", String.class, String.class, Bundle.class, boolean.class, new MethodHook() {
			@Override
			protected void before(MethodHookParam param) throws Throwable {
				String function = (String)param.getArgs()[0];
				if (mKeyMap.containsValue(function)) {
					int opt = MainModule.mPrefs.getInt(function, 1);
					if (opt > 1) {
						Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
						GlobalActions.handleAction(mContext, function.replace("_action", ""), true);
						param.returnAndSkip(true);
					}
				}
			}
		});
	}

	public static void FingerprintHapticSuccessHook(SystemServerStartingParam lpparam) {
		ModuleHelper.hookAllMethods("com.android.server.biometrics.sensors.AuthenticationClient", lpparam.getClassLoader(), "onAuthenticated", new MethodHook() {
			@Override
			protected void after(final MethodHookParam param) throws Throwable {
				boolean mAuthSuccess = XposedHelpers.getBooleanField(param.getThisObject(), "mAuthSuccess");
				if (!mAuthSuccess) return;
				Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");

				boolean ignoreSystem = MainModule.mPrefs.getBoolean("controls_fingerprintsuccess_ignore");
				int opt = Integer.parseInt(MainModule.mPrefs.getString("controls_fingerprintsuccess", "1"));
				if (opt == 2)
					Helpers.performLightVibration(mContext, ignoreSystem);
				else if (opt == 3)
					Helpers.performStrongVibration(mContext, ignoreSystem);
			}
		});
	}

	public static void FingerprintHapticFailureHook(SystemServerStartingParam lpparam) {
		ModuleHelper.findAndHookMethod("com.android.server.biometrics.sensors.AcquisitionClient", lpparam.getClassLoader(), "vibrateError", new MethodHook() {
			@Override
			protected void before(final MethodHookParam param) throws Throwable {
				param.returnAndSkip(null);
			}
		});
	}

	public static void FingerprintScreenOnHook(SystemServerStartingParam lpparam) {
		String authClient = "com.android.server.biometrics.sensors.AuthenticationClient";
		ModuleHelper.hookAllMethods(authClient, lpparam.getClassLoader(), "onAuthenticated", new MethodHook() {
			@Override
			protected void after(final MethodHookParam param) throws Throwable {
				boolean mAuthSuccess = XposedHelpers.getBooleanField(param.getThisObject(), "mAuthSuccess");
				if (mAuthSuccess) return;
				Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
				PowerManager mPowerManager = (PowerManager)mContext.getSystemService(Context.POWER_SERVICE);
				if (mPowerManager.isInteractive()) return;
				if (!GlobalActions.commonSendAction(mContext, "WakeUp")) XposedHelpers.log("FingerprintScreenOnHook", "Failed to wake up device");
			}
		});
	}

    public static void BackGestureAreaHeightHook(PackageReadyParam lpparam) {
        Class<?> gestureStubView = findClassIfExists("com.miui.home.recents.GestureStubView", lpparam.getClassLoader());
        if (gestureStubView == null) return;
        boolean expansionHook = ModuleHelper.findAndHookMethodSilently(
                "com.miui.launcher.utils.NotesGestureCompat", lpparam.getClassLoader(),
                "supportsGestureHeightExpansion", new MethodHook() {
                    @Override
                    protected void before(MethodHookParam param) {
                        if (BackArea.overridesNativeExpansion(
                                MainModule.mPrefs.getInt("controls_fsg_coverage", 60))) {
                            param.returnAndSkip(false);
                        }
                    }
                });
        Method updateGestureTouchHeight = XposedHelpers.findMethodExactIfExists(gestureStubView, "updateGestureTouchHeight");
        if (updateGestureTouchHeight != null) {
            XposedHelpers.moduleInst.hook(updateGestureTouchHeight).intercept(chain -> {
                int pct = MainModule.mPrefs.getInt("controls_fsg_coverage", 60);
                if (pct == 60) return chain.proceed();
                Object stub = chain.getThisObject();
                int rotation = XposedHelpers.getIntField(stub, "mRotation");
                int screenWidth = XposedHelpers.getIntField(stub, "mScreenWidth");
                int screenHeight = XposedHelpers.getIntField(stub, "mScreenHeight");
                XposedHelpers.setIntField(stub, "mGestureTouchHeight",
                        BackArea.height(screenWidth, screenHeight, rotation, pct));
                return null;
            });
            XposedHelpers.log("Nuwa back gesture height connected"
                    + (expansionHook ? "" : " (native expansion hook unavailable)"));
            return;
        }
        ModuleHelper.findAndHookMethod(gestureStubView, "getGestureStubWindowParam", new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                int pct = MainModule.mPrefs.getInt("controls_fsg_coverage", 60);
                if (pct == 60) return;
                if (!(param.getResult() instanceof WindowManager.LayoutParams lp)) return;
                try {
                    int rotation = XposedHelpers.getIntField(param.getThisObject(), "mRotation");
                    int screenWidth = XposedHelpers.getIntField(param.getThisObject(), "mScreenWidth");
                    int screenHeight = XposedHelpers.getIntField(param.getThisObject(), "mScreenHeight");
                    lp.height = BackArea.height(screenWidth, screenHeight, rotation, pct);
                } catch (Throwable ignored) {
                    if (lp.height > 0) lp.height = (int) Math.round(lp.height * (pct / 60.0));
                }
                param.setResult(lp);
            }
        });
        XposedHelpers.log("Nuwa back gesture height fallback connected"
                + (expansionHook ? "" : " (native expansion hook unavailable)"));
    }

    public static void BackGestureAreaWidthHook(PackageReadyParam lpparam) {
        Class<?> gestureStubView = findClassIfExists("com.miui.home.recents.GestureStubView", lpparam.getClassLoader());
        if (gestureStubView == null) return;
        MethodHook rescaleOnInit = new MethodHook() {
            @Override
            protected void after(final MethodHookParam param) throws Throwable {
                int pct = widthPercent();
                if (pct <= 100) return;
                int nativeDefault = XposedHelpers.getIntField(param.getThisObject(), "mGestureStubDefaultSize");
                int nativeSize = XposedHelpers.getIntField(param.getThisObject(), "mGestureStubSize");
                if (nativeDefault > 0) {
                    XposedHelpers.setIntField(param.getThisObject(), "mGestureStubDefaultSize",
                            BackArea.width(nativeDefault, pct));
                }
                if (nativeSize > 0) {
                    XposedHelpers.setIntField(param.getThisObject(), "mGestureStubSize",
                            BackArea.width(nativeSize, pct));
                }
            }
        };
        boolean installed;
        Method noArg = XposedHelpers.findMethodExactIfExists(gestureStubView, "initScreenSizeAndDensity");
        if (noArg != null) {
            installed = ModuleHelper.findAndHookMethodSilently(gestureStubView, "initScreenSizeAndDensity", rescaleOnInit);
        } else {
            Method withArg = XposedHelpers.findMethodExactIfExists(gestureStubView, "initScreenSizeAndDensity", int.class);
            installed = withArg != null && ModuleHelper.findAndHookMethodSilently(
                    gestureStubView, "initScreenSizeAndDensity", int.class, rescaleOnInit);
        }
        if (!installed) return;
        ModuleHelper.findAndHookMethodSilently(gestureStubView, "setSize", int.class, new MethodHook() {
            @Override
            protected void before(final MethodHookParam param) throws Throwable {
                int pct = widthPercent();
                if (pct <= 100 || param.getArgsCount() < 1 || !(param.getArgs()[0] instanceof Integer incoming)) return;
                int currentDefault = XposedHelpers.getIntField(param.getThisObject(), "mGestureStubDefaultSize");
                if (incoming == currentDefault) return;
                param.getArgs()[0] = BackArea.width(incoming, pct);
            }
        });
    }

    private static int widthPercent() {
        return Math.max(100, Math.min(400, MainModule.mPrefs.getInt("controls_fsg_width", 100)));
    }

	public static void HideNavBarHook(PackageReadyParam lpparam) {
//		ModuleHelper.hookAllConstructors("com.android.systemui.recents.OverviewProxyService", lpparam.getClassLoader(), new MethodHook() {
//			@Override
//			protected void after(MethodHookParam param) throws Throwable {
//				ArrayList mCallbacks = (ArrayList) ModuleHelper.getObjectFieldByPath(param.getThisObject(), "mCommandQueue.mCallbacks");
//				Object callback = mCallbacks.get(mCallbacks.size() - 1);
//				ModuleHelper.findAndHookMethod(callback.getClass(), "setWindowState", int.class, int.class, int.class, new MethodHook() {
//					@Override
//					protected void before(final MethodHookParam param) throws Throwable {
//						Object GestureObserver = ModuleHelper.getDepInstance(lpparam.getClassLoader(), "com.miui.systemui.controller.GestureObserver");
//						XposedHelpers.setObjectField(GestureObserver, "mGestureLineEnable", true);
//					}
//				});
//			}
//		});
		ModuleHelper.hookAllMethods("com.android.systemui.navigationbar.NavigationBarControllerImpl", lpparam.getClassLoader(), "createNavigationBar", new MethodHook() {
			@Override
			protected void before(final MethodHookParam param) throws Throwable {
				if (param.getArgs().length >= 3) {
					param.returnAndSkip(null);
				}
			}
		});
	}

	// On OS3.0.312 the four-argument overload forwards to the five-argument dispatcher.
	// Install at exactly one level to avoid processing a rejected action twice.
	private static void hookShortcutDispatcher(String actions, ClassLoader loader, MethodHook hook) {
		if (!ModuleHelper.findAndHookMethodSilently(actions, loader, "triggerFunction", String.class,
				String.class, Bundle.class, boolean.class, String.class, hook)) {
			ModuleHelper.findAndHookMethodSilently(actions, loader, "triggerFunction", String.class,
					String.class, Bundle.class, boolean.class, hook);
		}
	}

	private static boolean shortcutBusy(Context context) {
		return isPowerPressed || isVolumePressed || isVolumeDownPressed || isVolumeUpPressed || inCall(context);
	}

	private static boolean inCall(Context context) {
		if (context == null) return true;
		try {
			TelecomManager tm = context.getSystemService(TelecomManager.class);
			return tm == null || tm.isInCall();
		} catch (RuntimeException unavailable) {
			return true;
		}
	}

	public static void BackTapHook(SystemServerStartingParam param) {
		String actions = "com.miui.server.input.util.ShortCutActionsUtils";
		hookShortcutDispatcher(actions, param.getClassLoader(), new MethodHook() {
					@Override
					protected void before(MethodHookParam callback) {
						String gesture = (String) callback.getArgs()[1];
						String key = ShortcutRule.actionKey(gesture);
						if (key == null || !key.startsWith("controls_gesture_")) return;
						if (MainModule.mPrefs.getInt(key + "_action", 1) <= 1) return;
						Context context = (Context) XposedHelpers.getObjectField(callback.getThisObject(), "mContext");
						if (!shortcutBusy(context) && GlobalActions.handleAction(context, key)) callback.returnAndSkip(true);
					}
				});
	}

	public static void PowerDoubleTapActionHook(SystemServerStartingParam lpparam) {
		boolean dtFromVolumeDown = MainModule.mPrefs.getBoolean("controls_volumedowndt_torch");
		final ArrayList<String> doubleTapResons = new ArrayList<String>();
		doubleTapResons.add("double_click_power");
		doubleTapResons.add("power_double_tap");
		doubleTapResons.add("double_click_power_key");
		hookShortcutDispatcher("com.miui.server.input.util.ShortCutActionsUtils", lpparam.getClassLoader(), new MethodHook() {
			@Override
			protected void before(final MethodHookParam param) throws Throwable {
				Context mContext = (Context) XposedHelpers.getObjectField(param.getThisObject(), "mContext");
				if (shortcutBusy(mContext)) return;
				boolean dtFromVolumeDownNow = MainModule.mPrefs.getBoolean("controls_volumedowndt_torch");
				if (dtFromVolumeDownNow && "double_click_volume_down".equals(param.getArgs()[1])) {
					param.getArgs()[0] = "turn_on_torch";
				}
				else if (MainModule.mPrefs.getInt("controls_powerdt_action", 1) > 1 && doubleTapResons.contains(param.getArgs()[1])) {
					String key = ShortcutRule.actionKey("power_double_tap");
					if (GlobalActions.handleAction(mContext, key, true)) param.returnAndSkip(true);
				}
			}
		});

		if (dtFromVolumeDown) {
			ModuleHelper.findAndHookMethod("com.android.server.policy.MiuiShortcutTriggerHelper", lpparam.getClassLoader(), "getDoubleVolumeDownKeyFunction", String.class, HookerClassHelper.returnConstant("launch_camera"));
			ModuleHelper.findAndHookMethod("com.android.server.input.shortcut.singlekeyrule.VolumeDownKeyRule", lpparam.getClassLoader(), "isEnableLaunchCamera", HookerClassHelper.returnConstant(true));
		}
	}

	public static void AssistGestureActionHook(PackageReadyParam lpparam) {
		ModuleHelper.findAndHookMethod("com.android.systemui.assist.AssistManager", lpparam.getClassLoader(), "startAssist", Bundle.class, new MethodHook() {
			@Override
			protected void before(final MethodHookParam param) throws Throwable {
				Bundle bundle = (Bundle)param.getArgs()[0];
				if (bundle == null || bundle.getInt("triggered_by", 0) != 83 || bundle.getInt("invocation_type", 0) != 1) return;
				Context mContext = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
				String pos = bundle.getInt("inDirection", 0) == 1 ? "right" : "left";
				if (GlobalActions.handleAction(mContext, "controls_fsg_assist_" + pos, false, bundle)) {
					Helpers.performLightVibration(mContext);
					param.returnAndSkip(null);
				}
			}
		});

		ModuleHelper.findAndHookMethod("com.android.systemui.assist.ui.DefaultUiController", lpparam.getClassLoader(), "logInvocationProgressMetrics", float.class, boolean.class, HookerClassHelper.DO_NOTHING);
	}

//	public static void AIButtonHook(PackageReadyParam lpparam) {
//		ModuleHelper.findAndHookMethod("com.android.server.policy.BaseMiuiPhoneWindowManager", lpparam.getClassLoader(), "startAiKeyService", String.class, new MethodHook() {
//			@Override
//			protected void before(final MethodHookParam param) throws Throwable {
//				XposedHelpers.log("AIButtonHook", "startAiKeyService: " + param.getArgs()[0]);
//			}
//		});
//	}

//	public static void SwapVolumeKeysHook(PackageReadyParam lpparam) {
//		ModuleHelper.findAndHookMethod("com.android.server.audio.AudioService", lpparam.getClassLoader(), "adjustSuggestedStreamVolume", int.class, int.class, int.class, String.class, String.class, int.class, new MethodHook() {
//			@Override
//			protected void before(final MethodHookParam param) throws Throwable {
//				//XposedHelpers.log("adjustStreamVolume: " + String.valueOf(param.getArgs()[0]) + ", " + String.valueOf(param.getArgs()[1]) + ", " + String.valueOf(param.getArgs()[2]) + ", " + String.valueOf(param.getArgs()[3]) + ", " + String.valueOf(param.getArgs()[4]) + ", " + String.valueOf(param.getArgs()[5]));
//				if ((Integer)param.getArgs()[0] != 0) try {
//					Context context = (Context)XposedHelpers.getObjectField(param.getThisObject(), "mContext");
//					int rotation = ((WindowManager)context.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRotation();
//					if (rotation == Surface.ROTATION_90) param.getArgs()[0] = -1 * (Integer)param.getArgs()[0];
//				} catch (Throwable t) {
//					XposedHelpers.log(t);
//				}
//			}
//		});
//	}

}
