package mohsin.clock.resizeable;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.widget.Toast;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.transition.TransitionManager;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.List;

/**
 * "Customisation" screen: opened when the widget is added and from the launcher's
 * long-press menu (Edit / Reconfigure) on launchers that support it.
 */
public class ConfigActivity extends AppCompatActivity {

    private interface Check { boolean on(); }

    private static final int[] PRESET = {0xFFFFFFFF, 0xFF000000, 0xFFF44336, 0xFFFF9800, 0xFFFFEB3B,
            0xFF4CAF50, 0xFF009688, 0xFF2196F3, 0xFF9C27B0, 0xFFE91E63};
    private static final String[] PRESET_NAMES = {"White", "Black", "Red", "Orange", "Yellow",
            "Green", "Teal", "Blue", "Purple", "Pink"};

    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private int lines, mode, color;
    private String font = "default";
    private boolean showDate, showWeather;
    private int thick = 50;
    private int liquid = 0xFF5AA9E6;
    private int wave = 0;
    private static final int[] LIQ = {0xFF5AA9E6, 0xFFF08A00, 0xFFE53935, 0xFFEC407A, 0xFF8E24AA, 0xFF3F51B5, 0xFF1E88E5, 0xFF00ACC1, 0xFF43A047, 0xFFC0CA33, 0xFFFFD600, 0xFF6D4C41};
    private static final String[] LIQ_NAMES = {"Water", "Orange", "Red", "Pink", "Purple", "Indigo", "Blue", "Cyan", "Green", "Lime", "Yellow", "Brown"};
    private static boolean isLiq(int c) { for (int v : LIQ) if (v == c) return true; return false; }
    private MaterialSwitch weatherSwitch;
    private ActivityResultLauncher<String> locPermission;
    private float wDp, hDp;
    private PreviewView preview;
    private final List<Runnable> updaters = new ArrayList<>();
    private final List<View[]> sections = new ArrayList<>();   // {header, content}
    private ViewGroup cardBody;

    private int primary, onSurface, tileText;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle b) {
        DynamicColors.applyToActivityIfAvailable(this);
        super.onCreate(b);

        Bundle ex = getIntent().getExtras();
        if (ex != null) widgetId = ex.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }

        AppWidgetManager m = AppWidgetManager.getInstance(this);
        lines = Prefs.lines(this, widgetId, ClockUpdater.defaultLines(m, widgetId));
        mode = Prefs.mode(this, widgetId);
        color = Prefs.color(this, widgetId);
        font = Prefs.font(this, widgetId);
        DigitRenderer.initWave(this);
        thick = Prefs.thick(this, widgetId);
        liquid = Prefs.liquid(this, widgetId);
        wave = Prefs.wave(this, widgetId);
        showDate = Prefs.date(this, widgetId);
        showWeather = Prefs.weather(this, widgetId);
        locPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> {
            if (ok) startWeather(); else setWeatherOff(R.string.need_location);
        });
        float[] size = ClockUpdater.sizeDp(this, m, widgetId, lines);
        wDp = size[0]; hDp = size[1];

        primary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary, 0xFF5E6D10);
        onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, 0xFF1B1C15);
        tileText = onSurface;
        int pageBg = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerHigh, 0xFFE7EBD3);
        int cardBg = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerLow, 0xFFF0F2E1);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(pageBg);
        scroll.setClipToPadding(false);
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (v, insets) -> {
            Insets s = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, s.top, 0, s.bottom);
            return insets;
        });
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(16), dp(20), dp(32));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));

        TextView title = new TextView(this);
        title.setText(R.string.customisation);
        title.setTextSize(28);
        title.setTextColor(primary);
        col.addView(title, new LinearLayout.LayoutParams(-1, -2));

        // preview shaped like this phone's screen
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int pw = Math.round(dm.widthPixels * 0.50f);
        int ph = Math.round(pw * (float) dm.heightPixels / dm.widthPixels);
        preview = new PreviewView(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(pw, ph);
        plp.gravity = Gravity.CENTER_HORIZONTAL;
        plp.topMargin = dp(16);
        col.addView(preview, plp);

        MaterialButton save = new MaterialButton(this);
        save.setText("Save");
        save.setMinWidth(dp(140));
        save.setOnClickListener(v -> save());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.gravity = Gravity.CENTER_HORIZONTAL;
        slp.topMargin = dp(14); slp.bottomMargin = dp(20);
        col.addView(save, slp);

        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(24));
        card.setCardElevation(0);
        card.setCardBackgroundColor(cardBg);
        cardBody = new LinearLayout(this);
        ((LinearLayout) cardBody).setOrientation(LinearLayout.VERTICAL);
        card.addView(cardBody, new ViewGroup.LayoutParams(-1, -2));
        col.addView(card, new LinearLayout.LayoutParams(-1, -2));

        addSection("Style", buildStyle(), true);
        addSection("Font", buildFont(), false);
        addSection("Color", buildColor(), false);
        addSection("Liquid (Glass)", buildLiquid(), false);
        addSection("Thickness", buildThickness(), false);
        addSection("Info", buildInfo(), false);

        TextView hint = new TextView(this);
        hint.setText("If the time stops updating on the home screen:");
        hint.setTextSize(13);
        hint.setTextColor(onSurface);
        hint.setPadding(dp(4), dp(24), dp(4), dp(8));
        col.addView(hint);
        LinearLayout row = new LinearLayout(this);
        row.addView(helperButton("Battery: no restrictions", v -> openBattery()),
                new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(helperButton("Autostart", v -> openAutostart()),
                new LinearLayout.LayoutParams(0, -2, 1));
        col.addView(row);

        setContentView(scroll);
        refreshAll();
    }

    private MaterialButton helperButton(String text, View.OnClickListener l) {
        MaterialButton bt = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        bt.setText(text);
        bt.setAllCaps(false);
        bt.setOnClickListener(l);
        return bt;
    }

    // ---- sections -------------------------------------------------------------------------

    private void addSection(String name, View content, boolean open) {
        TextView header = new TextView(this);
        header.setText(name);
        header.setTextSize(16);
        header.setTextColor(onSurface);
        header.setPadding(dp(20), dp(16), dp(20), dp(16));
        content.setVisibility(open ? View.VISIBLE : View.GONE);
        final View[] pair = {header, content};
        sections.add(pair);
        header.setOnClickListener(v -> {
            TransitionManager.beginDelayedTransition(cardBody);
            boolean wasOpen = content.getVisibility() == View.VISIBLE;
            for (View[] s : sections) s[1].setVisibility(View.GONE);
            content.setVisibility(wasOpen ? View.GONE : View.VISIBLE);
        });
        cardBody.addView(header, new LinearLayout.LayoutParams(-1, -2));
        cardBody.addView(content, new LinearLayout.LayoutParams(-1, -2));
    }

    private View buildStyle() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_HORIZONTAL);
        row.setPadding(dp(8), 0, dp(8), dp(16));
        row.addView(tile(sample(new String[]{"04:46"}, 64, 84), "Single Line", () -> lines == 1, () -> lines = 1), tileLp());
        row.addView(tile(sample(new String[]{"04", "46"}, 84, 84), "Double Line", () -> lines == 2, () -> lines = 2), tileLp());
        return row;
    }

    private View buildFont() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(8), 0, dp(8), dp(16));
        hs.addView(row);
        row.addView(tile(sample(new String[]{"04:46"}, 64, 84), "Default", () -> "default".equals(font), () -> font = "default"), tileLp());
        row.addView(tile(sample(new String[]{"04:46"}, 64, 84, "system"), "System", () -> "system".equals(font), () -> font = "system"), tileLp());
        row.addView(tile(sample(new String[]{"04:46"}, 64, 84, "roboto"), "Roboto", () -> "roboto".equals(font), () -> font = "roboto"), tileLp());
        row.addView(tile(sample(new String[]{"04:46"}, 64, 84, "roboto2"), "Roboto 2", () -> "roboto2".equals(font), () -> font = "roboto2"), tileLp());
        row.addView(tile(sample(new String[]{"04", "46"}, 84, 84, "led"), "LED", () -> "led".equals(font), () -> font = "led"), tileLp());
        row.addView(tile(sample(new String[]{"04", "46"}, 84, 84, "special"), "Special", () -> "special".equals(font), () -> font = "special"), tileLp());
        row.addView(tile(sample(new String[]{"04", "46"}, 84, 84, "geo"), "Geometric", () -> "geo".equals(font), () -> font = "geo"), tileLp());
        return hs;
    }

    private View buildColor() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(12), 0, dp(12), dp(16));
        hs.addView(row);

        row.addView(dot("Glass", ColorDotView.GLASS, 0, () -> mode == Prefs.MODE_GLASS,
                () -> mode = Prefs.MODE_GLASS, null));
        row.addView(dot("Blur Glass", ColorDotView.BLUR, 0, () -> mode == Prefs.MODE_BLUR,
                () -> mode = Prefs.MODE_BLUR, null));
        row.addView(dot("Transparent", ColorDotView.TRANSPARENT, 0, () -> mode == Prefs.MODE_TRANSPARENT,
                () -> mode = Prefs.MODE_TRANSPARENT, null));
        row.addView(dot("Material", ColorDotView.SOLID, Prefs.materialColor(this), () -> mode == Prefs.MODE_MATERIAL,
                () -> mode = Prefs.MODE_MATERIAL, null));
        for (int i = 0; i < PRESET.length; i++) {
            final int c = PRESET[i];
            row.addView(dot(PRESET_NAMES[i], ColorDotView.SOLID, c,
                    () -> mode == Prefs.MODE_SOLID && color == c,
                    () -> { mode = Prefs.MODE_SOLID; color = c; }, null));
        }
        final ColorDotView[] pickDot = new ColorDotView[1];
        row.addView(dot("Pick", ColorDotView.PICK, 0, () -> mode == Prefs.MODE_SOLID && !isPreset(color),
                null, pickDot));
        pickDot[0].setOnClickListener(v ->
                ColorPickerDialog.show(this, isPreset(color) ? 0xFFFF0000 : color, c -> {
                    mode = Prefs.MODE_SOLID; color = c; refreshAll();
                }));
        updaters.add(() -> pickDot[0].setCenterColor(mode == Prefs.MODE_SOLID && !isPreset(color) ? color : 0));
        return hs;
    }

    private View buildLiquid() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(12), 0, dp(12), dp(16));
        hs.addView(row);
        row.addView(dot("None", ColorDotView.TRANSPARENT, 0, () -> liquid == 0, () -> liquid = 0, null));
        for (int i = 0; i < LIQ.length; i++) {
            final int c = LIQ[i];
            row.addView(dot(LIQ_NAMES[i], ColorDotView.SOLID, c, () -> liquid == c, () -> liquid = c, null));
        }
        final ColorDotView[] pickDot = new ColorDotView[1];
        row.addView(dot("Pick", ColorDotView.PICK, 0, () -> liquid != 0 && !isLiq(liquid), null, pickDot));
        pickDot[0].setOnClickListener(v ->
                ColorPickerDialog.show(this, isLiq(liquid) || liquid == 0 ? 0xFFFF8800 : liquid, c -> {
                    liquid = c | 0xFF000000; refreshAll();
                }));
        updaters.add(() -> pickDot[0].setCenterColor(liquid != 0 && !isLiq(liquid) ? liquid : 0));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(hs);
        HorizontalScrollView hs2 = new HorizontalScrollView(this);
        hs2.setHorizontalScrollBarEnabled(false);
        LinearLayout wrow = new LinearLayout(this);
        wrow.setPadding(dp(12), 0, dp(12), dp(16));
        hs2.addView(wrow);
        int thumbCol = liquid != 0 ? liquid : 0xFF5AA9E6;
        wrow.addView(tile(DigitRenderer.waveThumb(0, thumbCol, dp(96), dp(96)), "wave 1", () -> wave == 0, () -> wave = 0), tileLp());
        wrow.addView(tile(DigitRenderer.waveThumb(1, thumbCol, dp(96), dp(96)), "wave 2", () -> wave == 1, () -> wave = 1), tileLp());
        box.addView(hs2);
        return box;
    }

    private View buildThickness() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), 0, dp(20), dp(12));
        com.google.android.material.slider.Slider sl = new com.google.android.material.slider.Slider(this);
        sl.setValueFrom(0f);
        sl.setValueTo(100f);
        sl.setStepSize(1f);
        sl.setValue(Math.max(0, Math.min(100, thick)));
        sl.addOnChangeListener((s2, v, fromUser) -> { thick = Math.round(v); refreshAll(); });
        TextView hint = new TextView(this);
        hint.setText("Thin  <->  Thick");
        hint.setTextColor(onSurface);
        hint.setTextSize(13);
        box.addView(sl, new LinearLayout.LayoutParams(-1, -2));
        box.addView(hint, new LinearLayout.LayoutParams(-2, -2));
        return box;
    }

    private View buildInfo() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), 0, dp(20), dp(12));
        MaterialSwitch d = new MaterialSwitch(this);
        d.setText("Date & next alarm");
        d.setTextColor(onSurface);
        d.setChecked(showDate);
        d.setOnCheckedChangeListener((v, on) -> { showDate = on; refreshAll(); });
        box.addView(d, new LinearLayout.LayoutParams(-1, -2));
        weatherSwitch = new MaterialSwitch(this);
        weatherSwitch.setText("Weather");
        weatherSwitch.setTextColor(onSurface);
        weatherSwitch.setChecked(showWeather);
        weatherSwitch.setOnCheckedChangeListener((v, on) -> {
            if (on == showWeather) return;
            showWeather = on;
            if (on) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED) startWeather();
                else locPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION);
            }
            refreshAll();
        });
        box.addView(weatherSwitch, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    private void setWeatherOff(int msg) {
        showWeather = false;
        if (weatherSwitch != null) weatherSwitch.setChecked(false);
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        refreshAll();
    }

    /** Remember the phone's rough location, then download the weather in the background. */
    @SuppressWarnings("MissingPermission")
    private void startWeather() {
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            Location best = null;
            for (String p : new String[]{LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER,
                    LocationManager.GPS_PROVIDER}) {
                try {
                    Location l = lm.getLastKnownLocation(p);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                } catch (Exception ignored) { }
            }
            if (best != null) Prefs.setLocation(this, best.getLatitude(), best.getLongitude());
        } catch (Exception ignored) { }
        if (!Prefs.hasLocation(this)) { setWeatherOff(R.string.no_location); return; }
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            boolean ok = WeatherFetcher.fetch(app);
            runOnUiThread(() -> {
                if (ok) refreshAll();
                else Toast.makeText(this, R.string.weather_failed, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private boolean isPreset(int c) {
        for (int p : PRESET) if (p == c) return true;
        return false;
    }

    // ---- building blocks ------------------------------------------------------------------

    private LinearLayout.LayoutParams tileLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(120), -2);
        lp.setMargins(dp(8), 0, dp(8), 0);
        return lp;
    }

    private Bitmap sample(String[] rows, int wDp, int hDp) { return sample(rows, wDp, hDp, "default"); }

    private Bitmap sample(String[] rows, int wDp, int hDp, String f) {
        return DigitRenderer.render(rows, dp(wDp), dp(hDp), DigitRenderer.Style.solid(0xFF1B1C15, false).font(f));
    }

    private View tile(Bitmap bmp, String label, Check sel, Runnable pick) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(0);
        card.setCardBackgroundColor(Color.TRANSPARENT);
        card.setStrokeColor(primary);
        card.setStrokeWidth(0);
        card.setClickable(true);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(dp(8), dp(10), dp(8), dp(10));
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(bmp);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        l.addView(iv, new LinearLayout.LayoutParams(dp(96), dp(96)));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13);
        t.setTextColor(tileText);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(6), 0, 0);
        l.addView(t);
        card.addView(l);
        card.setOnClickListener(v -> { pick.run(); refreshAll(); });
        updaters.add(() -> card.setStrokeWidth(sel.on() ? dp(2) : 0));
        return card;
    }

    private View dot(String label, int kind, int c, Check sel, Runnable pick, ColorDotView[] out) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        item.setPadding(dp(6), dp(4), dp(6), dp(4));
        ColorDotView d = new ColorDotView(this);
        d.set(kind, c, primary);
        item.addView(d, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(12);
        t.setTextColor(onSurface);
        t.setGravity(Gravity.CENTER);
        item.addView(t, new LinearLayout.LayoutParams(dp(64), -2));
        if (pick != null) item.setOnClickListener(v -> { pick.run(); refreshAll(); });
        if (out != null) { out[0] = d; item.setClickable(false); d.setClickable(true); }
        updaters.add(() -> d.setSelectedState(sel.on()));
        return item;
    }

    private void refreshAll() {
        for (Runnable r : updaters) r.run();
        preview.update(lines, Prefs.style(this, mode, color, true).font(font).thick(Prefs.thickFactor(thick)).liquid(liquid).wave(wave), wDp, hDp,
                DigitRenderer.infoFits(wDp, hDp) ? InfoText.lines(this, showDate, showWeather) : new String[0]);
    }

    // ---- actions --------------------------------------------------------------------------

    private void save() {
        Prefs.save(this, widgetId, lines, mode, color, font, showDate, showWeather, thick, liquid, wave);
        if (showWeather && Prefs.hasLocation(this)) {
            final android.content.Context app = getApplicationContext();
            new Thread(() -> { if (WeatherFetcher.fetch(app)) ClockUpdater.updateAll(app); }).start();
        }
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        try { ClockUpdater.update(this, m, widgetId); } catch (Throwable ignored) { }
        ClockUpdater.reschedule(this);
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
        finish();
    }

    private void openBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
            catch (Exception ignored) { openAppDetails(); }
        }
    }

    private void openAutostart() {
        try {
            startActivity(new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity")));
        } catch (Exception e) {
            openAppDetails();
        }
    }

    private void openAppDetails() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception ignored) { }
    }
}
