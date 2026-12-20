package mohsin.clock.resizeable;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Colour wheel + brightness + opacity, like the picker in the reference screenshot. */
final class ColorPickerDialog {
    interface OnPicked { void onPicked(int color); }

    private ColorPickerDialog() {}

    static void show(Context ctx, int initial, OnPicked cb) {
        final float d = ctx.getResources().getDisplayMetrics().density;
        final float[] hsv = new float[3];
        Color.colorToHSV(initial, hsv);
        final float[] alpha = {Color.alpha(initial) / 255f};

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Math.round(20 * d);
        root.setPadding(pad, pad, pad, 0);

        final View dot = new View(ctx);
        root.addView(dot, new LinearLayout.LayoutParams(Math.round(48 * d), Math.round(48 * d)));

        final TextView info = new TextView(ctx);
        info.setGravity(Gravity.CENTER);
        info.setTextSize(15);
        info.setPadding(0, Math.round(10 * d), 0, Math.round(10 * d));
        root.addView(info, new LinearLayout.LayoutParams(-1, -2));

        final ColorWheelView wheel = new ColorWheelView(ctx);
        root.addView(wheel, new LinearLayout.LayoutParams(-1, -2));

        final GradientSliderView val = new GradientSliderView(ctx, false);
        final GradientSliderView alp = new GradientSliderView(ctx, true);
        root.addView(val, new LinearLayout.LayoutParams(-1, -2));
        root.addView(alp, new LinearLayout.LayoutParams(-1, -2));

        final Runnable refresh = () -> {
            int a = Math.round(alpha[0] * 255);
            int color = Color.HSVToColor(a, hsv);
            int opaque = Color.HSVToColor(255, hsv);
            int full = Color.HSVToColor(255, new float[]{hsv[0], hsv[1], 1f});
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL); g.setColor(color); g.setStroke(Math.round(d), 0x55000000);
            dot.setBackground(g);
            info.setText(String.format("#%02X%02X%02X - (%d,%d,%d,%d)", Color.red(color), Color.green(color),
                    Color.blue(color), a, Color.red(color), Color.green(color), Color.blue(color)));
            val.setColors(0xFF000000, full);
            alp.setColors(opaque & 0x00FFFFFF, opaque);
            val.setValue(hsv[2]);
            alp.setValue(alpha[0]);
        };
        wheel.set(hsv[0], hsv[1]);
        wheel.setListener((h, s) -> { hsv[0] = h; hsv[1] = s; refresh.run(); });
        val.setListener(v -> { hsv[2] = v; refresh.run(); });
        alp.setListener(v -> { alpha[0] = v; refresh.run(); });
        refresh.run();

        new MaterialAlertDialogBuilder(ctx)
                .setView(root)
                .setPositiveButton("OK", (dlg, w) -> cb.onPicked(Color.HSVToColor(Math.round(alpha[0] * 255), hsv)))
                .setNegativeButton("Cancel", null)
                .show();
    }
}
