package name.monwf.customiuizer.health;

import android.app.Activity;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.appcompat.app.AlertDialog;

import name.monwf.customiuizer.R;

public final class XiaomiStepWidgetActivity extends Activity {
    private static final int BIND_WIDGET = 1;
    private static final String PENDING_ID = "pending_id";
    private int pendingId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private XiaomiStepWidget widget;
    private FrameLayout widgetContainer;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        widget = XiaomiStepWidget.get(this);
        if (state != null) pendingId = state.getInt(PENDING_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (pendingId == AppWidgetManager.INVALID_APPWIDGET_ID) showWidget();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(PENDING_ID, pendingId);
    }

    private void showWidget() {
        AppWidgetHostView preview = widget.preview();
        var builder = new AlertDialog.Builder(this)
                .setTitle(R.string.health_widget_title)
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> finish())
                .setOnCancelListener(dialog -> finish());
        if (preview == null) {
            if (widget.available() == null) {
                builder.setMessage(R.string.health_widget_unavailable);
            } else {
                builder.setMessage(R.string.health_widget_explanation)
                        .setPositiveButton(R.string.health_widget_connect, (dialog, which) -> requestBinding());
            }
        } else {
            widgetContainer = new FrameLayout(this);
            int height = Math.round(115 * getResources().getDisplayMetrics().density);
            if (preview.getParent() instanceof ViewGroup previous) previous.removeView(preview);
            widgetContainer.addView(preview, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height));
            builder.setView(widgetContainer)
                    .setNeutralButton(R.string.health_widget_disconnect, (dialog, which) -> {
                        widget.unbind();
                        finish();
                    });
        }
        builder.show();
    }

    private void requestBinding() {
        pendingId = widget.host.allocateAppWidgetId();
        var options = new Bundle();
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 72);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 240);
        options.putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110);
        Intent bind = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, XiaomiStepWidget.PROVIDER)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options);
        try {
            startActivityForResult(bind, BIND_WIDGET);
        } catch (ActivityNotFoundException error) {
            discardPending();
            finish();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != BIND_WIDGET || pendingId == AppWidgetManager.INVALID_APPWIDGET_ID) return;
        if (result == RESULT_OK && widget.bind(pendingId)) pendingId = AppWidgetManager.INVALID_APPWIDGET_ID;
        else discardPending();
        showWidget();
    }

    @Override
    protected void onDestroy() {
        if (widgetContainer != null) widgetContainer.removeAllViews();
        super.onDestroy();
    }

    private void discardPending() {
        widget.host.deleteAppWidgetId(pendingId);
        pendingId = AppWidgetManager.INVALID_APPWIDGET_ID;
    }
}
