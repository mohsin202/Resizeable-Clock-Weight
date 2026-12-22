package mohsin.clock.resizeable;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;

import androidx.core.content.ContextCompat;

/** Per-widget look: number of lines, colour mode, colour, font. */
final class Prefs {
    static final int MODE_GLASS = 0, MODE_TRANSPARENT = 1, MODE_MATERIAL = 2, MODE_SOLID = 3, MODE_BLUR = 4;

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("widgets", Context.MODE_PRIVATE);
    }

    static int lines(Context c, int id, int def) { return sp(c).getInt("lines_" + id, def); }
    static int mode(Context c, int id)  { return sp(c).getInt("mode_" + id, MODE_GLASS); }
    static int color(Context c, int id) { return sp(c).getInt("color_" + id, Color.WHITE); }
    static String font(Context c, int id) { return sp(c).getString("font_" + id, "default"); }
    /** line thickness 0..100 (50 = normal) */
    static int thick(Context c, int id) { return sp(c).getInt("thick_" + id, 50); }
    static float thickFactor(int t) { return 0.55f + 0.9f * Math.max(0, Math.min(100, t)) / 100f; }
    /** liquid colour in clear Glass (0 = none) */
    static int liquid(Context c, int id) { return sp(c).getInt("liquid_" + id, 0xFF5AA9E6); }
    static int wave(Context c, int id) { return sp(c).getInt("wave_" + id, 0); }
    static boolean date(Context c, int id) { return sp(c).getBoolean("date_" + id, true); }
    static boolean weather(Context c, int id) { return sp(c).getBoolean("weather_" + id, false); }

    static void save(Context c, int id, int lines, int mode, int color, String font, boolean date, boolean weather, int thick, int liquid, int wave) {
        sp(c).edit().putInt("lines_" + id, lines).putInt("mode_" + id, mode)
                .putInt("color_" + id, color).putString("font_" + id, font)
                .putBoolean("date_" + id, date).putBoolean("weather_" + id, weather).putInt("thick_" + id, thick).putInt("liquid_" + id, liquid).putInt("wave_" + id, wave).apply();
    }

    // ---- weather cache (shared by all widgets) ----
    static boolean hasLocation(Context c) { return sp(c).contains("lat"); }
    static double lat(Context c) { return Double.longBitsToDouble(sp(c).getLong("lat", 0)); }
    static double lon(Context c) { return Double.longBitsToDouble(sp(c).getLong("lon", 0)); }
    static void setLocation(Context c, double lat, double lon) {
        sp(c).edit().putLong("lat", Double.doubleToLongBits(lat)).putLong("lon", Double.doubleToLongBits(lon)).apply();
    }
    static long weatherTime(Context c) { return sp(c).getLong("w_time", 0); }
    static long weatherAttempt(Context c) { return sp(c).getLong("w_attempt", 0); }
    static float weatherTemp(Context c) { return sp(c).getFloat("w_temp", 0); }
    static int weatherCode(Context c) { return sp(c).getInt("w_code", 0); }
    static void setWeatherAttempt(Context c, long t) { sp(c).edit().putLong("w_attempt", t).apply(); }
    static void setWeather(Context c, float temp, int code, long time) {
        sp(c).edit().putFloat("w_temp", temp).putInt("w_code", code).putLong("w_time", time).apply();
    }

    static void delete(Context c, int id) {
        sp(c).edit().remove("lines_" + id).remove("mode_" + id)
                .remove("color_" + id).remove("font_" + id)
                .remove("date_" + id).remove("weather_" + id).remove("thick_" + id).remove("liquid_" + id).remove("wave_" + id).apply();
    }

    /** The phone's Material You accent (Android 12+), else a green fallback. */
    static int materialColor(Context c) {
        if (Build.VERSION.SDK_INT >= 31) {
            return ContextCompat.getColor(c, android.R.color.system_accent1_400);
        }
        return 0xFF6F7F1E;
    }

    static DigitRenderer.Style style(Context c, int mode, int color, boolean shadow) {
        switch (mode) {
            case MODE_BLUR:        return DigitRenderer.Style.blur(shadow);
            case MODE_TRANSPARENT: return DigitRenderer.Style.outline(shadow);
            case MODE_MATERIAL:    return DigitRenderer.Style.solid(materialColor(c), shadow);
            case MODE_SOLID:       return DigitRenderer.Style.solid(color, shadow);
            default:               return DigitRenderer.Style.glass(shadow);
        }
    }
}
