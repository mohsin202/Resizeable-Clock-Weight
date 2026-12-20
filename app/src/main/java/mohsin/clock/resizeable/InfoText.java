package mohsin.clock.resizeable;

import android.app.AlarmManager;
import android.content.Context;
import android.text.format.DateFormat;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** The small lines under the time: "Sunday, 20 December • 05:00 AM" and "Haze 9°", in the phone's language. */
final class InfoText {
    private InfoText() {}

    static String[] lines(Context c, boolean date, boolean weather) {
        List<String> l = new ArrayList<>();
        if (date) {
            Locale loc = Locale.getDefault();
            String pat = DateFormat.getBestDateTimePattern(loc, "EEEEdMMMM");
            String s = new SimpleDateFormat(pat, loc).format(new Date());
            String alarm = nextAlarm(c);
            if (alarm != null) s += " • " + alarm;
            l.add(s);
        }
        if (weather) {
            String w = WeatherFetcher.text(c);
            if (w != null) l.add(w);
        }
        return l.toArray(new String[0]);
    }

    /** The next alarm as the phone's own clock app reports it, or null when none is set. */
    @SuppressWarnings("deprecation")
    private static String nextAlarm(Context c) {
        try {   // the exact text the system status area shows (right language, right time)
            String f = android.provider.Settings.System.getString(c.getContentResolver(),
                    android.provider.Settings.System.NEXT_ALARM_FORMATTED);
            if (f != null && !f.trim().isEmpty()) return f.trim();
        } catch (Throwable ignored) { }
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            AlarmManager.AlarmClockInfo next = am == null ? null : am.getNextAlarmClock();
            if (next != null) {
                long t = next.getTriggerTime(), now = System.currentTimeMillis();
                if (t > now && t - now < 8L * 24 * 3600_000L) {
                    return DateFormat.getTimeFormat(c).format(new Date(t));
                }
            }
        } catch (Throwable ignored) { }
        return null;
    }
}
