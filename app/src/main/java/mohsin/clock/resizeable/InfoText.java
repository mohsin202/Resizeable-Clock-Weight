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
            try {
                AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                AlarmManager.AlarmClockInfo next = am == null ? null : am.getNextAlarmClock();
                if (next != null) {
                    s += " • " + DateFormat.getTimeFormat(c).format(new Date(next.getTriggerTime()));
                }
            } catch (Throwable ignored) { }
            l.add(s);
        }
        if (weather) {
            String w = WeatherFetcher.text(c);
            if (w != null) l.add(w);
        }
        return l.toArray(new String[0]);
    }
}
