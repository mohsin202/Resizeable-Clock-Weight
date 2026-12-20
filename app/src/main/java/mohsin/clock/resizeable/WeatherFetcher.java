package mohsin.clock.resizeable;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/** Current weather from Open-Meteo (free, no key) for the location saved in the Customisation screen. */
final class WeatherFetcher {
    private static final long REFRESH_MS = 30L * 60_000L, RETRY_MS = 5L * 60_000L;

    private WeatherFetcher() {}

    static boolean anyWidgetWantsWeather(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[][] all = {m.getAppWidgetIds(new ComponentName(c, SingleLineClockWidget.class)),
                       m.getAppWidgetIds(new ComponentName(c, DoubleLineClockWidget.class))};
        for (int[] ids : all) for (int id : ids) if (Prefs.weather(c, id)) return true;
        return false;
    }

    static boolean needsRefresh(Context c) {
        if (!Prefs.hasLocation(c) || !anyWidgetWantsWeather(c)) return false;
        long now = System.currentTimeMillis();
        return now - Prefs.weatherTime(c) > REFRESH_MS && now - Prefs.weatherAttempt(c) > RETRY_MS;
    }

    /** Fetch in the background if due, then finish the broadcast. pr may be null. */
    static void maybeRefresh(Context c, BroadcastReceiver.PendingResult pr) {
        if (!needsRefresh(c)) { if (pr != null) pr.finish(); return; }
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try { if (fetch(app)) ClockUpdater.updateAll(app); }
            catch (Throwable ignored) { }
            finally { if (pr != null) pr.finish(); }
        }).start();
    }

    /** Blocking network call - never call on the main thread. */
    static boolean fetch(Context c) {
        Prefs.setWeatherAttempt(c, System.currentTimeMillis());
        if (!Prefs.hasLocation(c)) return false;
        HttpURLConnection h = null;
        try {
            String u = String.format(Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code",
                    Prefs.lat(c), Prefs.lon(c));
            h = (HttpURLConnection) new URL(u).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(10000);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
            JSONObject cur = new JSONObject(sb.toString()).getJSONObject("current");
            Prefs.setWeather(c, (float) cur.getDouble("temperature_2m"), cur.getInt("weather_code"),
                    System.currentTimeMillis());
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (h != null) h.disconnect();
        }
    }

    /** "Haze 9°" in the phone's language, or null when nothing is cached yet. */
    static String text(Context c) {
        long t = Prefs.weatherTime(c);
        if (t == 0 || System.currentTimeMillis() - t > 6L * 3600_000L) return null;
        return c.getString(label(Prefs.weatherCode(c))) + " " + Math.round(Prefs.weatherTemp(c)) + "°";
    }

    private static int label(int code) {
        if (code == 0) return R.string.w_clear;
        if (code == 1) return R.string.w_mostly_clear;
        if (code == 2) return R.string.w_partly_cloudy;
        if (code == 3) return R.string.w_overcast;
        if (code == 45 || code == 48) return R.string.w_fog;
        if (code >= 51 && code <= 57) return R.string.w_drizzle;
        if ((code >= 61 && code <= 67)) return R.string.w_rain;
        if (code >= 71 && code <= 77) return R.string.w_snow;
        if (code >= 80 && code <= 82) return R.string.w_showers;
        if (code == 85 || code == 86) return R.string.w_snow_showers;
        if (code >= 95) return R.string.w_thunder;
        return R.string.w_clear;
    }
}
