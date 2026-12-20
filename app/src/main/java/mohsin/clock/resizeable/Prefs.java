package mohsin.clock.resizeable;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;

import androidx.core.content.ContextCompat;

/** Per-widget look: number of lines, colour mode, colour, font. */
final class Prefs {
    static final int MODE_GLASS = 0, MODE_TRANSPARENT = 1, MODE_MATERIAL = 2, MODE_SOLID = 3;

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("widgets", Context.MODE_PRIVATE);
    }

    static int lines(Context c, int id, int def) { return sp(c).getInt("lines_" + id, def); }
    static int mode(Context c, int id)  { return sp(c).getInt("mode_" + id, MODE_GLASS); }
    static int color(Context c, int id) { return sp(c).getInt("color_" + id, Color.WHITE); }
    static String font(Context c, int id) { return sp(c).getString("font_" + id, "default"); }

    static void save(Context c, int id, int lines, int mode, int color, String font) {
        sp(c).edit().putInt("lines_" + id, lines).putInt("mode_" + id, mode)
                .putInt("color_" + id, color).putString("font_" + id, font).apply();
    }

    static void delete(Context c, int id) {
        sp(c).edit().remove("lines_" + id).remove("mode_" + id)
                .remove("color_" + id).remove("font_" + id).apply();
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
            case MODE_TRANSPARENT: return DigitRenderer.Style.outline(shadow);
            case MODE_MATERIAL:    return DigitRenderer.Style.solid(materialColor(c), shadow);
            case MODE_SOLID:       return DigitRenderer.Style.solid(color, shadow);
            default:               return DigitRenderer.Style.glass(shadow);
        }
    }
}
