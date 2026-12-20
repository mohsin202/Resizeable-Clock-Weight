package mohsin.clock.resizeable;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/** A small "home screen" showing the widget exactly as it will look. */
public class PreviewView extends View {

    private Drawable wallpaper;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pic = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path clip = new Path();
    private int lines = 1;
    private DigitRenderer.Style style = DigitRenderer.Style.glass(true);
    private float wDp = 160, hDp = 70;
    private String[] info = new String[0];

    public PreviewView(Context c) {
        super(c);
        try {
            wallpaper = WallpaperManager.getInstance(c).getDrawable();   // may be refused on newer Android
        } catch (Throwable ignored) { wallpaper = null; }
    }

    void update(int lines, DigitRenderer.Style style, float wDp, float hDp, String[] info) {
        this.info = info; this.lines = lines; this.style = style; this.wDp = wDp; this.hDp = hDp;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        float radius = 18f * getResources().getDisplayMetrics().density;
        clip.reset();
        clip.addRoundRect(new RectF(0, 0, w, h), radius, radius, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);

        if (wallpaper != null && wallpaper.getIntrinsicWidth() > 0) {
            float s = Math.max((float) w / wallpaper.getIntrinsicWidth(), (float) h / wallpaper.getIntrinsicHeight());
            int dw = Math.round(wallpaper.getIntrinsicWidth() * s), dh = Math.round(wallpaper.getIntrinsicHeight() * s);
            wallpaper.setBounds((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2);
            wallpaper.draw(canvas);
        } else {
            bg.setShader(new LinearGradient(0, 0, w, h, 0xFFAEB48A, 0xFF8E9C1F, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, bg);
        }

        // the preview is a miniature of the real screen: same proportions, so sizes match reality
        float screenW = getResources().getDisplayMetrics().widthPixels;
        float density = getResources().getDisplayMetrics().density;
        float scale = w / screenW;
        float bw = (wDp - 2 * ClockUpdater.PADDING_DP) * density * scale;
        float bh = (hDp - 2 * ClockUpdater.PADDING_DP) * density * scale;
        float fit = Math.min(1f, Math.min(w * 0.96f / bw, h * 0.80f / bh));
        bw *= fit; bh *= fit;
        if (bw >= 4 && bh >= 4) {
            Bitmap b = DigitRenderer.render(ClockUpdater.rows(getContext(), lines),
                    Math.round(bw), Math.round(bh), style, info);
            canvas.drawBitmap(b, (w - bw) / 2f, h * 0.10f, pic);
        }
        canvas.restore();
    }
}
