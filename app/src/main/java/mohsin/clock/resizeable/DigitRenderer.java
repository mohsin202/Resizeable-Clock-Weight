package mohsin.clock.resizeable;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;

/**
 * Draws the time as monoline "glass" digits. Each digit is a skeleton (straight segments with
 * rounded corners) that is stretched to fill its cell, while the STROKE WIDTH and the corner
 * radius are chosen separately. So the digits can become tall, wide or small and still look
 * like they were designed at exactly that size - the line thickness never gets distorted.
 */
final class DigitRenderer {

    private DigitRenderer() {}

    /** How the digits are painted. */
    static final class Style {
        static final int GLASS = 0, OUTLINE = 1, SOLID = 2;
        final int type, color;
        final boolean shadow;
        final boolean system;      // true = the phone's own font instead of the built-in monoline digits

        private Style(int type, int color, boolean shadow, boolean system) {
            this.type = type; this.color = color; this.shadow = shadow; this.system = system;
        }
        private Style(int type, int color, boolean shadow) { this(type, color, shadow, false); }

        /** same look, with the font chosen in the Customisation screen ("default" or "system") */
        Style font(String f) { return new Style(type, color, shadow, "system".equals(f)); }
        static Style glass(boolean shadow)  { return new Style(GLASS, 0, shadow); }
        static Style outline(boolean shadow) { return new Style(OUTLINE, 0, shadow); }
        static Style solid(int color, boolean shadow) { return new Style(SOLID, color, shadow); }
    }

    /** polyline = {closed(0/1), x0, y0, x1, y1, ...} in a 0..1 box */
    private static float[][] glyph(char c) {
        switch (c) {
            case '0': return new float[][]{{1, 0, 0, 1, 0, 1, 1, 0, 1}};
            case '1': return new float[][]{{0, .05f, .16f, .62f, 0, .62f, 1}};
            case '2': return new float[][]{{0, 0, 0, 1, 0, 1, .5f, 0, .5f, 0, 1, 1, 1}};
            case '3': return new float[][]{{0, 0, 0, 1, 0, 1, 1, 0, 1}, {0, .3f, .5f, 1, .5f}};
            case '4': return new float[][]{{0, 0, 0, 0, .58f, 1, .58f}, {0, .72f, 0, .72f, 1}};
            case '5': return new float[][]{{0, 1, 0, 0, 0, 0, .5f, 1, .5f, 1, 1, 0, 1}};
            case '6': return new float[][]{{0, 1, 0, 0, 0, 0, 1, 1, 1, 1, .5f, 0, .5f}};
            case '7': return new float[][]{{0, 0, 0, 1, 0, 1, 1}};
            case '8': return new float[][]{{1, 0, 0, 1, 0, 1, 1, 0, 1}, {0, 0, .5f, 1, .5f}};
            default:  return new float[][]{{0, 1, .5f, 0, .5f, 0, 0, 1, 0, 1, 1, 0, 1}}; // 9
        }
    }

    static Bitmap render(String[] rows, int w, int h, Style st) {
        return render(rows, w, h, st, null);
    }

    /** Fraction of the height (0..1) taken by the info lines at the bottom, or 0 when they are hidden. */
    /** True when a widget of this size (dp) is big enough for readable info lines. */
    static boolean infoFits(float wDp, float hDp) {
        return Math.min(0.06f * wDp, 0.045f * hDp) >= 8.5f;
    }

    static float infoFraction(int w, int h, int infoLines) {
        float m = Math.max(4f, 0.03f * Math.max(w, h));
        float iw = w - 2 * m, ih = h - 2 * m;
        float textPx = Math.min(0.06f * iw, 0.045f * ih);
        if (infoLines <= 0) return 0f;
        return (infoLines * textPx * 1.4f + textPx * 0.6f + m) / h;
    }

    /** rows: one string per line, e.g. {"02:15"} or {"02", "15"}; info: small text lines under the time (or null) */
    static Bitmap render(String[] rows, int w, int h, Style st, String[] info) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        // keep a small free margin all around so the soft shadow is never cut off
        float m = Math.max(4f, 0.03f * Math.max(w, h));
        float iw = w - 2 * m, ih = h - 2 * m;
        c.translate(m, m);

        // room for the date / alarm / weather lines (only when the widget is big enough to read them)
        float textPx = Math.min(0.06f * iw, 0.045f * ih);
        float infoH = 0f;
        if (info != null && info.length > 0) {
            infoH = info.length * textPx * 1.4f + textPx * 0.6f;
        } else {
            info = null;
        }
        float dh = ih - infoH;

        int n = rows.length;
        float gap = n > 1 ? 0.10f * dh / n : 0f;
        float rowH = (dh - gap * (n - 1)) / n;
        for (int i = 0; i < n; i++) {
            drawRow(c, rows[i], 0f, i * (rowH + gap), iw, rowH, st);
        }

        if (info != null) {
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setColor(st.type == Style.SOLID ? st.color : 0xF2FFFFFF);
            if (st.shadow) tp.setShadowLayer(textPx * 0.15f, 0f, textPx * 0.06f, 0x66000000);
            for (int i = 0; i < info.length; i++) {
                tp.setTextSize(textPx);
                float tw = tp.measureText(info[i]);
                if (tw > iw) tp.setTextSize(textPx * iw / tw);     // shrink to fit the width
                float base = dh + textPx * 0.6f + (i + 1) * textPx * 1.4f - textPx * 0.4f;
                c.drawText(info[i], iw / 2f, base, tp);
            }
        }
        return bmp;
    }

    /** Digits taken from the phone's system font, stretched to fill the cell (strokes stretch with them). */
    // Where each system digit may be stretched without making a stroke thicker or thinner:
    // only inside these bands (fractions of the digit's height / width), where the strokes just get longer.
    private static final float[][][] SYS_Y = {
            {{.30f, .70f}},                 // 0
            {{.35f, 1f}},                   // 1
            {{.45f, .80f}},                 // 2
            {{.18f, .40f}, {.60f, .82f}},   // 3
            {{.05f, .58f}, {.80f, 1f}},     // 4
            {{.15f, .40f}, {.65f, .85f}},   // 5
            {{.25f, .50f}},                 // 6
            {{.20f, .95f}},                 // 7
            {{.18f, .40f}, {.60f, .82f}},   // 8
            {{.50f, .78f}}                  // 9
    };
    private static final float[][] SYS_X_DEFAULT = {{.30f, .65f}};
    private static final float[][] SYS_X_ONE = {};
    private static final float[][] SYS_X_FOUR = {{.10f, .50f}};

    private static float[][] sysX(char d) {
        return d == '1' ? SYS_X_ONE : d == '4' ? SYS_X_FOUR : SYS_X_DEFAULT;
    }

    /** natural position (already scaled by k, relative to the glyph's start) -> stretched position */
    private static float stretch(float nat, float natLen, float[][] zones, float extra) {
        if (zones.length == 0 || extra <= 0f || natLen <= 0f) return nat;
        float total = 0f;
        for (float[] z : zones) total += z[1] - z[0];
        float f = nat / natLen, add = 0f;
        for (float[] z : zones) {
            float len = z[1] - z[0];
            float covered = Math.max(0f, Math.min(1f, (f - z[0]) / len)) * len;
            add += extra * covered / total;
        }
        return nat + add;
    }

    /** Digits from the phone's system font. The shape is the font's own; thickness is the same constant everywhere. */
    private static void drawSystemRow(Canvas c, String text, float x, float y, float w, float h, Style st) {
        int digits = 0, colons = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == ':') colons++; else digits++;
        }
        float total = digits + colons * 0.30f + (text.length() - 1) * 0.22f;
        float u = w / total;
        // line thickness: exactly the same rule as the default digits
        float sd = 0.13f * (float) Math.sqrt(u * h);
        sd = Math.max(3f, Math.min(sd, Math.min(0.27f * u, 0.27f * h)));

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        Typeface tf;
        try { tf = Typeface.create("sans-serif-light", Typeface.NORMAL); } catch (Throwable t) { tf = Typeface.DEFAULT; }
        tp.setTypeface(tf != null ? tf : Typeface.DEFAULT);
        tp.setTextSize(200f);
        Rect zb = new Rect();
        tp.getTextBounds("0", 0, 1, zb);
        float dH = Math.max(1f, zb.height());
        Path lp = new Path();
        tp.getTextPath("l", 0, 1, 0f, 0f, lp);
        RectF lb = new RectF();
        lp.computeBounds(lb, true);
        float stem = Math.max(1f, lb.width());
        float wn = 1f;
        Path[] gl = new Path[10];
        RectF[] gb = new RectF[10];
        for (int d = 0; d < 10; d++) {
            gl[d] = new Path();
            tp.getTextPath(String.valueOf((char) ('0' + d)), 0, 1, 0f, 0f, gl[d]);
            gb[d] = new RectF();
            gl[d].computeBounds(gb[d], true);
            wn = Math.max(wn, gb[d].width());
        }

        // uniform scale k: stems get as thick as the stroke allows, the digit still fits its cell;
        // anything still missing to reach the stroke thickness is added evenly all around
        float k = sd / stem;
        if (wn > stem) k = Math.min(k, (u - sd) / (wn - stem));
        if (dH > stem) k = Math.min(k, (h - sd) / (dH - stem));
        k = Math.max(0.01f, k);
        float extra = Math.max(0f, sd - k * stem);
        float boxW = Math.max(1f, u - extra), boxH = Math.max(1f, h - extra);
        float natH = k * dH;
        float extraY = Math.max(0f, boxH - natH);

        Paint thick = new Paint(Paint.ANTI_ALIAS_FLAG);
        thick.setStyle(Paint.Style.FILL_AND_STROKE);
        thick.setStrokeJoin(Paint.Join.ROUND);
        thick.setStrokeCap(Paint.Cap.ROUND);
        thick.setStrokeWidth(Math.max(0.01f, extra));

        Path path = new Path();
        float cx = x;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == ':') {
                float cw = 0.30f * u, mx = cx + cw / 2f;
                for (float f : new float[]{0.30f, 0.70f}) {
                    path.addCircle(mx, y + sd / 2f + (h - sd) * f, sd / 2f, Path.Direction.CW);
                }
                cx += cw + 0.22f * u;
                continue;
            }
            int d = Math.max(0, Math.min(9, ch - '0'));
            float[][] zy = SYS_Y[d], zx = sysX(ch);
            float natW = k * gb[d].width();
            float extraX = zx.length == 0 ? 0f : Math.max(0f, boxW - natW);
            float outW = natW + extraX;
            float ox = cx + extra / 2f + (boxW - outW) / 2f;
            float oy = y + extra / 2f;

            Path fat = new Path();
            PathMeasure pm = new PathMeasure(gl[d], false);
            do {
                float len = pm.getLength();
                if (len <= 0f) continue;
                int n = Math.max(8, (int) Math.ceil(len / 1.5f));
                float[] pos = new float[2];
                for (int j = 0; j < n; j++) {
                    pm.getPosTan(len * j / n, pos, null);
                    float px = stretch(k * (pos[0] - gb[d].left), natW, zx, extraX) + ox;
                    float py = stretch(k * (pos[1] - zb.top), natH, zy, extraY) + oy;
                    if (j == 0) fat.moveTo(px, py); else fat.lineTo(px, py);
                }
                fat.close();
            } while (pm.nextContour());

            Path glyphOut = fat;
            if (extra > 0.5f) {
                Path t2 = new Path();
                thick.getFillPath(fat, t2);
                glyphOut = t2;
            }
            Path merged = new Path();       // one clean outline per glyph
            path.addPath(merged.op(glyphOut, glyphOut, Path.Op.UNION) ? merged : glyphOut);
            cx += u + 0.22f * u;
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float rim = Math.max(1.5f, sd * 0.08f);

        if (st.shadow) {
            int shadowAlpha = 0x47;
            if (st.type == Style.SOLID) shadowAlpha = Math.round(0x47 * (Color.alpha(st.color) / 255f));
            p.setStyle(Paint.Style.FILL);
            p.setColor(shadowAlpha << 24);
            p.setMaskFilter(new BlurMaskFilter(Math.max(2f, 0.01f * h), BlurMaskFilter.Blur.NORMAL));
            c.save();
            c.translate(0f, 0.008f * h);
            c.drawPath(path, p);
            c.restore();
            p.setMaskFilter(null);
        }

        if (st.type == Style.SOLID) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(st.color);
            c.drawPath(path, p);
            return;
        }
        // glass body replaces what is underneath (so the shadow doesn't show through); outline clears it
        p.setStyle(Paint.Style.FILL);
        if (st.type == Style.OUTLINE) {
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        } else {
            p.setShader(new LinearGradient(0, y, 0, y + h, 0xB8FFFFFF, 0x66FFFFFF, Shader.TileMode.CLAMP));
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
        }
        c.drawPath(path, p);
        p.setShader(null);
        p.setXfermode(null);

        // bright rim, only on the inside edge of the outline
        c.save();
        c.clipPath(path);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(rim * 2f);
        p.setColor(0xEBFFFFFF);
        c.drawPath(path, p);
        c.restore();
    }

    private static void drawRow(Canvas c, String text, float x, float y, float w, float h, Style st) {
        if (st.system) { drawSystemRow(c, text, x, y, w, h, st); return; }
        int digits = 0, colons = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == ':') colons++; else digits++;
        }
        float total = digits + colons * 0.30f + (text.length() - 1) * 0.22f;
        float u = w / total;                                   // outer width of one digit
        float s = 0.13f * (float) Math.sqrt(u * h);            // stroke width
        s = Math.max(3f, Math.min(s, Math.min(0.27f * u, 0.27f * h)));
        float wd = Math.max(1f, u - s);                        // skeleton box of a digit
        float ht = Math.max(1f, h - s);
        float r = 0.5f * Math.min(wd, ht * 0.5f);              // corner radius

        Path path = new Path();
        float cx = x;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == ':') {
                float cw = 0.30f * u, mx = cx + cw / 2f;
                float[] fr = {0.30f, 0.70f};
                for (float f : fr) {
                    path.moveTo(mx, y + s / 2f + ht * f);
                    path.lineTo(mx, y + s / 2f + ht * f + 0.01f);
                }
                cx += cw + 0.22f * u;
            } else {
                for (float[] poly : glyph(ch)) {
                    addPoly(path, poly, cx + s / 2f, y + s / 2f, wd, ht, r);
                }
                cx += u + 0.22f * u;
            }
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);

        float rim = Math.max(1.5f, s * 0.08f);

        // soft shadow
        if (st.shadow) {
            int shadowAlpha = 0x47;
            if (st.type == Style.SOLID) shadowAlpha = Math.round(0x47 * (Color.alpha(st.color) / 255f));
            p.setStrokeWidth(s);
            p.setColor(shadowAlpha << 24);
            p.setMaskFilter(new BlurMaskFilter(Math.max(2f, s * 0.12f), BlurMaskFilter.Blur.NORMAL));
            c.save();
            c.translate(0f, s * 0.15f);
            c.drawPath(path, p);
            c.restore();
            p.setMaskFilter(null);
        }

        if (st.type == Style.SOLID) {
            p.setColor(st.color);
            p.setStrokeWidth(s);
            c.drawPath(path, p);
            return;
        }

        // bright glass rim
        p.setColor(0xEBFFFFFF);
        p.setStrokeWidth(s);
        c.drawPath(path, p);

        if (s - 2 * rim > 1f) {
            p.setStrokeWidth(s - 2 * rim);
            if (st.type == Style.OUTLINE) {
                // hollow: only the rim stays
                p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            } else {
                // translucent glass body (replaces the middle of the stroke, the rim stays)
                p.setShader(new LinearGradient(0, y, 0, y + h, 0xB8FFFFFF, 0x66FFFFFF, Shader.TileMode.CLAMP));
                p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
            }
            c.drawPath(path, p);
        }
    }

    /** polyline with rounded corners (like CornerPathEffect, but computed explicitly) */
    private static void addPoly(Path path, float[] poly, float ox, float oy, float wd, float ht, float r) {
        boolean closed = poly[0] == 1f;
        int n = (poly.length - 1) / 2;
        float[] px = new float[n], py = new float[n];
        for (int i = 0; i < n; i++) {
            px[i] = ox + poly[1 + 2 * i] * wd;
            py[i] = oy + poly[2 + 2 * i] * ht;
        }
        if (closed) {
            for (int i = 0; i < n; i++) {
                int a = (i + n - 1) % n, b = (i + 1) % n;
                float[] q = corner(px[i], py[i], px[a], py[a], px[b], py[b], r);
                if (i == 0) path.moveTo(q[2], q[3]); else path.lineTo(q[0], q[1]);
                if (i != 0) path.quadTo(px[i], py[i], q[2], q[3]);
            }
            float[] q = corner(px[0], py[0], px[n - 1], py[n - 1], px[1], py[1], r);
            path.lineTo(q[0], q[1]);
            path.quadTo(px[0], py[0], q[2], q[3]);
            path.close();
        } else {
            path.moveTo(px[0], py[0]);
            for (int i = 1; i < n - 1; i++) {
                float[] q = corner(px[i], py[i], px[i - 1], py[i - 1], px[i + 1], py[i + 1], r);
                path.lineTo(q[0], q[1]);
                path.quadTo(px[i], py[i], q[2], q[3]);
            }
            path.lineTo(px[n - 1], py[n - 1]);
        }
    }

    /** points on the two edges next to corner P, at distance min(r, half edge) from P */
    private static float[] corner(float x, float y, float ax, float ay, float bx, float by, float r) {
        float d1 = (float) Math.hypot(ax - x, ay - y), d2 = (float) Math.hypot(bx - x, by - y);
        float k = Math.min(r, Math.min(d1 / 2f, d2 / 2f));
        return new float[]{x + (ax - x) / d1 * k, y + (ay - y) / d1 * k,
                           x + (bx - x) / d2 * k, y + (by - y) / d2 * k};
    }
}
