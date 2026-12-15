package name.monwf.customiuizer.mods;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Color;
import android.content.res.Resources;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.telephony.SubscriptionManager;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.HashSet;
import java.util.Set;

import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.XposedHelpers;
import name.monwf.customiuizer.utils.Helpers;

public final class NativeMobileSignal {
    private static final String BINDER = "com.android.systemui.statusbar.pipeline.mobile.ui.binder.MiuiMobileIconBinder";
    private static final String HOME_MODEL = "com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.HomeMobileIconViewModel";
    private final Set<SignalView> attached = new HashSet<>();
    private boolean reported;

    private NativeMobileSignal() {}

    public static void install(ClassLoader loader) {
        Class<?> homeModel = XposedHelpers.findClassIfExists(HOME_MODEL, loader);
        if (homeModel == null) return;
        NativeMobileSignal binding = new NativeMobileSignal();
        ModuleHelper.hookAllMethodsSilently(BINDER, loader, "bind", new MethodHook() {
            @Override
            protected void after(MethodHookParam param) {
                if (param.getArgsCount() < 2 || !(param.getArgs()[0] instanceof ViewGroup view)
                        || !homeModel.isInstance(param.getArgs()[1])) return;
                if (MainModule.mPrefs.getBoolean("system_statusbar_mobiletype_single")) placeNetworkType(view);
                if (!MainModule.mPrefs.getBoolean("system_statusbar_dualsimin2rows")
                        || MainModule.mPrefs.getBoolean("system_statusbaricons_sim_nodata")
                        || XposedHelpers.getAdditionalInstanceField(view, "nuwaSignalView") != null
                        || !(SystemUI.findStatusBarView(view, "mobile_signal") instanceof ImageView image)
                        || !(image.getParent() instanceof ViewGroup signalContainer)) return;
                Object sub = ModuleHelper.callMethodSilently(param.getArgs()[1], "getSubscriptionId");
                if (!(sub instanceof Integer subscriptionId)) return;
                SignalView signal = binding.new SignalView(view, image, signalContainer, subscriptionId);
                XposedHelpers.setAdditionalInstanceField(view, "nuwaSignalView", signal);
                view.addOnAttachStateChangeListener(signal);
                if (view.isAttachedToWindow()) signal.onViewAttachedToWindow(view);
            }
        });
    }

    private static void placeNetworkType(ViewGroup view) {
        View type = SystemUI.findStatusBarView(view, "mobile_type_single");
        View signal = SystemUI.findStatusBarView(view, "mobile_signal_container");
        if (!(type instanceof TextView text) || signal == null || !(text.getParent() instanceof ViewGroup container)
                || signal.getParent() != container) return;
        boolean left = MainModule.mPrefs.getBoolean("system_statusbar_mobiletype_single_atleft");
        if (left != (container.indexOfChild(text) < container.indexOfChild(signal))) {
            ViewGroup.LayoutParams params = text.getLayoutParams();
            container.removeView(text);
            container.addView(text, container.indexOfChild(signal) + (left ? 0 : 1), params);
        }
        if (text.getLayoutParams() instanceof ViewGroup.MarginLayoutParams margins) {
            margins.setMarginStart((int) Helpers.dp2px(MainModule.mPrefs
                    .getInt("system_statusbar_mobiletype_single_leftmargin", 7) * 0.5f));
            margins.setMarginEnd((int) Helpers.dp2px(MainModule.mPrefs
                    .getInt("system_statusbar_mobiletype_single_rightmargin", 0) * 0.5f));
            text.setLayoutParams(margins);
        }
        text.setTranslationY(Helpers.dp2px((MainModule.mPrefs
                .getInt("system_statusbar_mobiletype_single_verticaloffset", 8) - 8) * 0.5f));
        text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MainModule.mPrefs
                .getInt("system_statusbar_mobiletype_single_fontsize", 27) * 0.5f);
        if (MainModule.mPrefs.getBoolean("system_statusbar_mobiletype_single_bold")) {
            text.setTypeface(text.getTypeface(), android.graphics.Typeface.BOLD);
        }
        XposedHelpers.log("Nuwa mobile network type placed " + (left ? "left" : "right"));
    }

    private final class SignalView implements View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
        private final ViewGroup slot;
        private final ImageView image;
        private final ViewGroup container;
        private final int subscriptionId;
        private final SignalPair pair = new SignalPair();
        private ViewTreeObserver observer;
        private boolean suppressed;
        private boolean paired;
        private int originalWidth;
        private float originalAlpha;

        SignalView(ViewGroup slot, ImageView image, ViewGroup container, int subscriptionId) {
            this.slot = slot;
            this.image = image;
            this.container = container;
            this.subscriptionId = subscriptionId;
        }

        @Override
        public void onViewAttachedToWindow(View view) {
            attached.add(this);
            observer = view.getViewTreeObserver();
            observer.addOnPreDrawListener(this);
        }

        @Override
        public void onViewDetachedFromWindow(View view) {
            attached.remove(this);
            if (observer != null && observer.isAlive()) observer.removeOnPreDrawListener(this);
            observer = null;
            setPaired(null);
            suppress(false);
        }

        @Override
        public boolean onPreDraw() {
            SignalView other = null;
            int count = 0;
            for (SignalView candidate : attached) {
                if (candidate.slot.getParent() == slot.getParent() && candidate.visible()) {
                    count++;
                    if (candidate != this && candidate.subscriptionId != subscriptionId) other = candidate;
                }
            }
            if (count != 2 || other == null || !visible()) {
                setPaired(null);
                suppress(false);
                return true;
            }
            int dataSubscription = SubscriptionManager.getActiveDataSubscriptionId();
            boolean primary = dataSubscription == subscriptionId
                    || dataSubscription != other.subscriptionId
                    && ((ViewGroup) slot.getParent()).indexOfChild(slot)
                    < ((ViewGroup) slot.getParent()).indexOfChild(other.slot);
            setPaired(primary ? other : null);
            suppress(!primary);
            return true;
        }

        private boolean visible() {
            return slot.getParent() instanceof ViewGroup && slot.isShown()
                    && image.getVisibility() == View.VISIBLE && image.getDrawable() != null
                    && image.getDrawable().getConstantState() != null;
        }

        private void suppress(boolean hide) {
            if (hide == suppressed || slot.getLayoutParams() == null) return;
            ViewGroup.LayoutParams params = slot.getLayoutParams();
            if (hide) {
                originalWidth = params.width;
                params.width = 0;
            } else {
                params.width = originalWidth;
            }
            suppressed = hide;
            slot.setLayoutParams(params);
        }

        private void setPaired(SignalView secondary) {
            if (secondary == null) {
                if (paired) {
                    container.getOverlay().remove(pair);
                    image.setAlpha(originalAlpha);
                    paired = false;
                }
                return;
            }
            if (!paired) {
                originalAlpha = image.getAlpha();
                image.setAlpha(0f);
                container.getOverlay().add(pair);
                paired = true;
                if (!reported) {
                    reported = true;
                    XposedHelpers.log("Nuwa dual-SIM renderer attached");
                }
            }
            int scale = MainModule.mPrefs.getInt("system_statusbar_dualsimin2rows_scale", 10);
            int height = Math.min(image.getHeight(), Math.round(Helpers.dp2px(scale * 2f)));
            int left = image.getLeft() + (int) Helpers.dp2px(MainModule.mPrefs
                    .getInt("system_statusbar_dualsimin2rows_leftmargin", 0) * 0.5f);
            int right = image.getRight() - (int) Helpers.dp2px(MainModule.mPrefs
                    .getInt("system_statusbar_dualsimin2rows_rightmargin", 0) * 0.5f);
            int top = image.getTop() + (image.getHeight() - height) / 2 + (int) Helpers.dp2px((MainModule.mPrefs
                    .getInt("system_statusbar_dualsimin2rows_verticaloffset", 8) - 8) * 0.5f);
            if (right <= left) {
                left = image.getLeft();
                right = image.getRight();
            }
            pair.update(image, secondary.image, left, top, right, top + height);
        }
    }

    private static final class SignalPair extends Drawable {
        private Drawable firstSource;
        private Drawable secondSource;
        private Drawable first;
        private Drawable second;
        private Drawable styledFirst;
        private Drawable styledSecond;
        private String styledKey = "";

        void update(ImageView firstImage, ImageView secondImage, int left, int top, int right, int bottom) {
            Drawable first = firstImage.getDrawable();
            Drawable second = secondImage.getDrawable();
            boolean changed = firstSource != first || secondSource != second;
            if (firstSource != first) {
                firstSource = first;
                this.first = first.getConstantState().newDrawable().mutate();
            }
            if (secondSource != second) {
                secondSource = second;
                this.second = second.getConstantState().newDrawable().mutate();
            }
            updateTint(this.first, firstSource);
            updateTint(this.second, secondSource);
            updateStyle(firstImage, secondImage);
            setBounds(left, top, right, bottom);
            if (changed) invalidateSelf();
        }

        private void updateStyle(ImageView primary, ImageView secondary) {
            String style = MainModule.mPrefs.getString("system_statusbar_dualsimin2rows_style", "");
            if (!"thick".equals(style) && !"theme".equals(style)) {
                if (!styledKey.isEmpty()) resetStyle();
                return;
            }
            int firstLevel = nativeSignalLevel(primary);
            int secondLevel = nativeSignalLevel(secondary);
            if (firstLevel < 0 || secondLevel < 0) {
                if (!styledKey.isEmpty()) resetStyle();
                return;
            }
            int color = primary.getImageTintList() == null
                    ? Color.WHITE : primary.getImageTintList().getDefaultColor();
            String key = style + ":" + firstLevel + ":" + secondLevel + ":" + color;
            if (key.equals(styledKey)) return;
            styledKey = key;
            try {
                Resources resources = ModuleHelper.getModuleRes(primary.getContext());
                String suffix = "thick".equals(style) ? "_tint_thick"
                        : Color.luminance(color) < 0.4f ? "_dark_theme" : "_theme";
                styledFirst = loadRow(resources, 1, firstLevel, suffix);
                styledSecond = loadRow(resources, 2, secondLevel, suffix);
                if ("thick".equals(style) && styledFirst != null && styledSecond != null) {
                    styledFirst.setTint(color);
                    styledSecond.setTint(color);
                }
            } catch (Throwable e) {
                styledFirst = null;
                styledSecond = null;
            }
            invalidateSelf();
        }

        private void resetStyle() {
            styledKey = "";
            styledFirst = null;
            styledSecond = null;
            invalidateSelf();
        }

        private static Drawable loadRow(Resources resources, int row, int level, String suffix) {
            int id = resources.getIdentifier("statusbar_signal_" + row + "_" + level + suffix, "drawable", Helpers.modulePkg);
            return id == 0 ? null : resources.getDrawable(id, null).mutate();
        }

        private static int nativeSignalLevel(ImageView view) {
            if (!(view.getTag() instanceof Integer resource) || resource == 0) return -1;
            try {
                String entry = view.getResources().getResourceEntryName(resource);
                String prefix = "stat_sys_signal_";
                if (!entry.startsWith(prefix) || entry.length() <= prefix.length()) return -1;
                char level = entry.charAt(prefix.length());
                if (level >= '0' && level <= '5') return level - '0';
                return entry.startsWith("stat_sys_signal_null") ? 0 : -1;
            } catch (Resources.NotFoundException e) {
                return -1;
            }
        }

        private void updateTint(Drawable icon, Drawable source) {
            if (icon.getColorFilter() != source.getColorFilter()) {
                icon.setColorFilter(source.getColorFilter());
                invalidateSelf();
            }
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (styledFirst != null && styledSecond != null) {
                drawRow(canvas, styledFirst, bounds.left, bounds.top, bounds.right, bounds.bottom);
                drawRow(canvas, styledSecond, bounds.left, bounds.top, bounds.right, bounds.bottom);
                return;
            }
            int half = bounds.centerY();
            drawRow(canvas, first, bounds.left, bounds.top, bounds.right, half);
            drawRow(canvas, second, bounds.left, half, bounds.right, bounds.bottom);
        }

        private static void drawRow(Canvas canvas, Drawable icon, int left, int top, int right, int bottom) {
            if (icon == null || right <= left || bottom <= top) return;
            icon.setBounds(left, top, right, bottom);
            icon.draw(canvas);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @SuppressWarnings("deprecation")
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
