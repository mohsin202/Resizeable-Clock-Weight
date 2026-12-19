package mohsin.clock.resizeable;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.text.format.DateFormat;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.Locale;

final class ClockUpdater {

    static final String ACTION_TICK = "mohsin.clock.resizeable.TICK";
    private static final float PADDING_DP = 4f;    // same as android:padding in widget_clock.xml

    private ClockUpdater() {}

    /** Redraw every widget and arm the alarm for the next minute (or cancel it if none are left). */
    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int count = updateProvider(c, m, SingleLineClockWidget.class, 1)
                  + updateProvider(c, m, DoubleLineClockWidget.class, 2);
        if (count > 0) scheduleNext(c); else cancel(c);
    }

    /** Only (re)arm or cancel the alarm, depending on whether any widget exists. */
    static void reschedule(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int count = m.getAppWidgetIds(new ComponentName(c, SingleLineClockWidget.class)).length
                  + m.getAppWidgetIds(new ComponentName(c, DoubleLineClockWidget.class)).length;
        if (count > 0) scheduleNext(c); else cancel(c);
    }

    private static int updateProvider(Context c, AppWidgetManager m, Class<?> cls, int lines) {
        int[] ids = m.getAppWidgetIds(new ComponentName(c, cls));
        for (int id : ids) update(c, m, id, lines);
        return ids.length;
    }

    static void update(Context c, AppWidgetManager m, int id, int lines) {
        Bundle o = m.getAppWidgetOptions(id);
        boolean land = c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int wDp = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                                : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int hDp = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                                : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (wDp <= 0 || hDp <= 0) { wDp = 160; hDp = lines == 1 ? 70 : 160; }

        float density = c.getResources().getDisplayMetrics().density;
        float pw = Math.max(8f, (wDp - 2 * PADDING_DP) * density);
        float ph = Math.max(8f, (hDp - 2 * PADDING_DP) * density);
        // keep the bitmap small enough for the RemoteViews size limit
        float k = (float) Math.min(1.0, Math.sqrt(2500000.0 / (pw * ph)));
        int bw = Math.max(1, Math.round(pw * k)), bh = Math.max(1, Math.round(ph * k));

        Calendar cal = Calendar.getInstance();
        boolean h24 = DateFormat.is24HourFormat(c);
        int hour = h24 ? cal.get(Calendar.HOUR_OF_DAY) : cal.get(Calendar.HOUR);
        if (!h24 && hour == 0) hour = 12;
        String hh = String.format(Locale.US, "%02d", hour);
        String mm = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE));
        String[] rows = lines == 1 ? new String[]{hh + ":" + mm} : new String[]{hh, mm};

        Bitmap bmp = DigitRenderer.render(rows, bw, bh);

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_clock);
        v.setImageViewBitmap(R.id.clock_image, bmp);
        v.setContentDescription(R.id.clock_image, hh + ":" + mm);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        Intent open = new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, open, flags));

        m.updateAppWidget(id, v);
    }

    private static PendingIntent tickIntent(Context c) {
        Intent i = new Intent(c, TickReceiver.class).setAction(ACTION_TICK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, 1, i, flags);
    }

    private static void scheduleNext(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        long t = (System.currentTimeMillis() / 60000L + 1L) * 60000L + 100L;   // next full minute
        PendingIntent pi = tickIntent(c);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC, t, pi);
            } else if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC, t, pi);
            } else {
                am.setExact(AlarmManager.RTC, t, pi);
            }
        } catch (SecurityException e) {
            am.set(AlarmManager.RTC, t, pi);
        }
    }

    private static void cancel(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(tickIntent(c));
    }
}
