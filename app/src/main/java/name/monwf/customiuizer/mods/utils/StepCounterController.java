package name.monwf.customiuizer.mods.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.text.TextUtils;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

import name.monwf.customiuizer.health.HealthStepsProvider;

public class StepCounterController {
    private static ArrayList<TextView> stepViewList = new ArrayList<TextView>();
    private static final Map<TextView, ModernCarrier> modernCarriers = new WeakHashMap<>();
    private static Handler mHandler;
    private static Handler worker;
    private static Runnable updateStepsRunnable;
    private static String stepsWithGoal;
    private static boolean querying;
    private static String lastUnavailableReason;
    private static boolean readableReported;
    private static String lastHealthConnectStatus;

    private static final class ModernCarrier {
        CharSequence carrier;
        CharSequence rendered;
        boolean hideCarrier;

        void render(TextView view) {
            if (!TextUtils.equals(rendered, view.getText())) carrier = view.getText();
            rendered = stepsWithGoal == null ? carrier
                    : hideCarrier || TextUtils.isEmpty(carrier) ? stepsWithGoal : TextUtils.concat(stepsWithGoal, " ", carrier);
            if (!TextUtils.equals(rendered, view.getText())) view.setText(rendered);
        }
    }

    public static String  getStepsShowValue(TextView tv) {
        Object tplInfo = ModuleHelper.getViewInfo(tv, "stepsTpl");
        String steps = stepsWithGoal == null ? "" : stepsWithGoal;
        if (tplInfo == null) {
            return steps;
        }
        return ((String) tplInfo).replace("%s", steps).trim();
    }

    public static void updateSteps(Context mContext) {
        if (querying || (stepViewList.isEmpty() && modernCarriers.isEmpty())) return;
        querying = true;
        worker.post(() -> {
            String value = null;
            String unavailableReason = "provider returned no values";
            String healthConnectStatus = "bridge unavailable";
            boolean fromWidget = false;
            try {
                Bundle healthSteps = mContext.getContentResolver().call(
                        HealthStepsProvider.URI, HealthStepsProvider.TODAY, null, null);
                if (healthSteps != null) {
                    value = healthSteps.getString(HealthStepsProvider.STEPS);
                    fromWidget = HealthStepsProvider.WIDGET.equals(healthSteps.getString(HealthStepsProvider.SOURCE));
                    healthConnectStatus = value == null || fromWidget
                            ? healthSteps.getString(HealthStepsProvider.STATUS, "query failed") : "readable";
                }
            } catch (RuntimeException ignored) {
                // The independently authorized Xiaomi provider may still be available.
            }
            if (!TextUtils.equals(lastHealthConnectStatus, healthConnectStatus)) {
                lastHealthConnectStatus = healthConnectStatus;
                XposedHelpers.log("Control center Health Connect: " + healthConnectStatus);
            }
            boolean fromAuthorizedSource = value != null;
            if (!fromAuthorizedSource) {
                Uri uri = Uri.parse("content://com.mi.health.provider.main/activity/steps/brief");
                try (Cursor cursor = mContext.getContentResolver().query(uri, new String[]{"steps", "goal"}, null, null, null)) {
                    if (cursor != null) {
                        Bundle extras = cursor.getExtras();
                        int code = extras == null ? 0 : extras.getInt("code", 0);
                        if (code != 0) {
                            unavailableReason = "provider returned status " + code;
                        } else if (cursor.moveToFirst()) {
                            int steps = cursor.getColumnIndex("steps");
                            int goal = cursor.getColumnIndex("goal");
                            if (steps >= 0 && goal >= 0 && !cursor.isNull(steps) && !cursor.isNull(goal)) {
                                value = cursor.getString(steps) + "/" + cursor.getString(goal);
                            }
                        }
                    }
                } catch (RuntimeException error) {
                    unavailableReason = error.getClass().getSimpleName();
                }
            }
            if (value == null && !TextUtils.equals(lastUnavailableReason, unavailableReason)) {
                lastUnavailableReason = unavailableReason;
                XposedHelpers.log("Control center step data unavailable: " + unavailableReason);
            } else if (value != null && !readableReported) {
                readableReported = true;
                if (fromWidget) XposedHelpers.log("Control center steps from authorized Xiaomi Health widget");
                else XposedHelpers.log(fromAuthorizedSource ? "Control center steps from Health Connect Xiaomi Health records"
                        : "Control center step provider returned steps and goal");
            }
            String result = value;
            mHandler.post(() -> {
                querying = false;
                if (TextUtils.equals(result, stepsWithGoal)) return;
                stepsWithGoal = result;
                for (TextView view : stepViewList) view.setText(getStepsShowValue(view));
                modernCarriers.forEach((view, binding) -> binding.render(view));
            });
        });
    }

    public static void initContext(Context mContext) {
        if (mHandler != null) return;
        HandlerThread reader = new HandlerThread("Nuwa step counter");
        reader.start();
        worker = new Handler(reader.getLooper());
        mHandler = new Handler(Looper.getMainLooper());
        updateStepsRunnable = () -> updateSteps(mContext);
        BroadcastReceiver timeTickReceiver = new BroadcastReceiver() {
            public void onReceive(final Context context, Intent intent) {
                updateSteps(context);
            }
        };
        mContext.registerReceiver(timeTickReceiver, new IntentFilter("android.intent.action.TIME_TICK"));
    }

    public static boolean bindModernCarrier(TextView view, boolean hideCarrier) {
        if (mHandler == null) {
            Context app = view.getContext().getApplicationContext();
            initContext(app != null ? app : view.getContext());
        }
        ModernCarrier binding = modernCarriers.get(view);
        if (binding == null) {
            binding = new ModernCarrier();
            modernCarriers.put(view, binding);
            mHandler.post(updateStepsRunnable);
        }
        binding.hideCarrier = hideCarrier;
        binding.render(view);
        return stepsWithGoal != null;
    }

    public static void unbindModernCarrier(TextView view) {
        ModernCarrier binding = modernCarriers.remove(view);
        if (binding != null && TextUtils.equals(binding.rendered, view.getText())) {
            view.setText(binding.carrier);
        }
    }
    public static void removeStepViewByTag(String tag) {
        for (TextView tv:stepViewList) {
            if (tag.equals(tv.getTag())) {
                stepViewList.remove(tv);
                return;
            }
        }
    }
    public static void addStepView(TextView tv) {
        stepViewList.add(tv);
        if (mHandler.hasCallbacks(updateStepsRunnable)) {
            mHandler.removeCallbacks(updateStepsRunnable);
        }
        mHandler.postDelayed(updateStepsRunnable, 3000L);
    }
}
