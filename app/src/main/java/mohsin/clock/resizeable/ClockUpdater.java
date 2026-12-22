package mohsin.clock.resizeable;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.text.format.DateFormat;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.Locale;

final class ClockUpdater {

    static final String ACTION_TICK = "mohsin.clock.resizeable.TICK";
    static final float PADDING_DP = 4f;    // same as android:padding in widget_clock.xml

    private static final String[] CLOCK_PACKAGES = {
            "com.android.deskclock", "com.google.android.deskclock", "com.sec.android.app.clockpackage",
            "com.huawei.android.deskclock", "com.oneplus.deskclock", "com.coloros.alarmclock",
            "com.oplus.alarmclock", "com.vivo.alarmclock", "com.asus.deskclock", "com.motorola.blur.alarmclock"
    };

    private ClockUpdater() {}

    private static int[] ids(Context c, AppWidgetManager m, Class<?> cls) {
        return m.getAppWidgetIds(new ComponentName(c, cls));
    }

    /**
     * Arm the next alarm FIRST (so one failing redraw can never break the chain),
     * then redraw every widget.
     */
    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] a = ids(c, m, SingleLineClockWidget.class);
        int[] b = ids(c, m, DoubleLineClockWidget.class);
        if (a.length + b.length == 0) { cancel(c); return; }
        scheduleNext(c);
        for (int id : a) safeUpdate(c, m, id);
        for (int id : b) safeUpdate(c, m, id);
    }

    /** Only (re)arm or cancel the alarm, depending on whether any widget exists. */
    static void reschedule(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int n = ids(c, m, SingleLineClockWidget.class).length + ids(c, m, DoubleLineClockWidget.class).length;
        if (n > 0) scheduleNext(c); else cancel(c);
    }

    private static void safeUpdate(Context c, AppWidgetManager m, int id) {
        try { update(c, m, id); } catch (Throwable ignored) { }
    }

    static String[] rows(Context c, int lines) {
        Calendar cal = Calendar.getInstance();
        boolean h24 = DateFormat.is24HourFormat(c);
        int hour = h24 ? cal.get(Calendar.HOUR_OF_DAY) : cal.get(Calendar.HOUR);
        if (!h24 && hour == 0) hour = 12;
        String hh = String.format(Locale.US, "%02d", hour);
        String mm = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE));
        return lines == 1 ? new String[]{hh + ":" + mm} : new String[]{hh, mm};
    }

    static int defaultLines(AppWidgetManager m, int id) {
        AppWidgetProviderInfo info = m.getAppWidgetInfo(id);
        boolean dbl = info != null && info.provider != null
                && info.provider.getClassName().endsWith("DoubleLineClockWidget");
        return dbl ? 2 : 1;
    }

    /** Widget size in dp as reported by the launcher (portrait / landscape aware). */
    static float[] sizeDp(Context c, AppWidgetManager m, int id, int lines) {
        Bundle o = m.getAppWidgetOptions(id);
        boolean land = c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int wDp = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                                : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int hDp = o.getInt(land ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                                : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (wDp <= 0 || hDp <= 0) { wDp = 160; hDp = lines == 1 ? 70 : 160; }
        return new float[]{wDp, hDp};
    }

    static void update(Context c, AppWidgetManager m, int id) {
        int lines = Prefs.lines(c, id, defaultLines(m, id));
        float[] size = sizeDp(c, m, id, lines);
        float density = c.getResources().getDisplayMetrics().density;
        float pw = Math.max(8f, (size[0] - 2 * PADDING_DP) * density);
        float ph = Math.max(8f, (size[1] - 2 * PADDING_DP) * density);
        // keep the bitmap small enough for the RemoteViews size limit
        float k = (float) Math.min(1.0, Math.sqrt(2500000.0 / (pw * ph)));
        int bw = Math.max(1, Math.round(pw * k)), bh = Math.max(1, Math.round(ph * k));

        String[] rows = rows(c, lines);
        DigitRenderer.Style st = Prefs.style(c, Prefs.mode(c, id), Prefs.color(c, id), true).font(Prefs.font(c, id))
                .thick(Prefs.thickFactor(Prefs.thick(c, id)))
                .liquid(Prefs.liquid(c, id))
                .wave(Prefs.wave(c, id));
        String[] info = DigitRenderer.infoFits(size[0], size[1])
                ? InfoText.lines(c, Prefs.date(c, id), Prefs.weather(c, id)) : new String[0];
        DigitRenderer.initWave(c);
        Bitmap bmp = DigitRenderer.render(rows, bw, bh, st, info);

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_clock);
        v.setImageViewBitmap(R.id.clock_image, bmp);
        v.setContentDescription(R.id.clock_image, lines == 1 ? rows[0] : rows[0] + ":" + rows[1]);
        v.setOnClickPendingIntent(R.id.root, clickIntent(c, false));
        float frac = DigitRenderer.infoFraction(bw, bh, info.length);
        if (frac > 0f && Build.VERSION.SDK_INT >= 31) {
            v.setViewVisibility(R.id.date_click, View.VISIBLE);
            v.setViewLayoutHeight(R.id.date_click, frac * (size[1] - 2 * PADDING_DP), TypedValue.COMPLEX_UNIT_DIP);
            v.setOnClickPendingIntent(R.id.date_click, clickIntent(c, true));
        } else {
            v.setViewVisibility(R.id.date_click, View.GONE);
        }
        m.updateAppWidget(id, v);
    }

    private static int piFlags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return flags;
    }

    /** Tap opens ClickActivity, which opens the phone's clock app. */
    private static PendingIntent clickIntent(Context c, boolean calendar) {
        Intent i = new Intent(c, ClickActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(ClickActivity.EXTRA_CALENDAR, calendar);
        return PendingIntent.getActivity(c, calendar ? 2 : 0, i, piFlags());
    }

    private static PendingIntent tickIntent(Context c) {
        Intent i = new Intent(c, TickReceiver.class).setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(c, 1, i, piFlags());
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
