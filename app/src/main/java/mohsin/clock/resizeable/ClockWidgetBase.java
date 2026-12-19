package mohsin.clock.resizeable;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.util.TypedValue;
import android.widget.RemoteViews;

/**
 * The time itself is drawn by TextClock, which ticks every minute on its own (no service,
 * no alarm, no battery cost). All this class does is pick ONE font size that fits the
 * widget's current size, so resizing scales the digits uniformly - they are never stretched.
 */
public abstract class ClockWidgetBase extends AppWidgetProvider {

    private static final float PADDING_DP = 10f;   // must match android:padding in the layouts

    private final int layoutRes;
    private final String sample;   // widest text that will be shown
    private final int lines;       // 1 = "02:15", 2 = "02" over "15"
    private final int[] clockIds;

    protected ClockWidgetBase(int layoutRes, String sample, int lines, int... clockIds) {
        this.layoutRes = layoutRes;
        this.sample = sample;
        this.lines = lines;
        this.clockIds = clockIds;
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) update(context, manager, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        update(context, manager, id);
    }

    private void update(Context context, AppWidgetManager manager, int id) {
        Bundle o = manager.getAppWidgetOptions(id);
        boolean landscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        float wDp = o.getInt(landscape ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                                       : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        float hDp = o.getInt(landscape ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                                       : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);

        RemoteViews views = new RemoteViews(context.getPackageName(), layoutRes);

        if (wDp > 0 && hDp > 0) {
            float boxW = Math.max(1f, wDp - 2 * PADDING_DP);
            float boxH = Math.max(1f, (hDp - 2 * PADDING_DP) / lines);
            float size = fit(sample, boxW, boxH);
            for (int clock : clockIds) {
                views.setTextViewTextSize(clock, TypedValue.COMPLEX_UNIT_DIP, size);
            }
        }

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        Intent open = new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        views.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0, open, flags));

        manager.updateAppWidget(id, views);
    }

    /** Largest text size (dp) for which the digits fit the box, keeping the font's natural shape. */
    private static float fit(String text, float boxW, float boxH) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        p.setTextSize(100f);
        float textW = p.measureText(text);
        Rect digit = new Rect();
        p.getTextBounds("0", 0, 1, digit);
        float digitH = digit.height();
        float s = Math.min(0.96f * boxW / textW, 0.88f * boxH / digitH) * 100f;
        return Math.max(6f, Math.min(s, 600f));
    }
}
