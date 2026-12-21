package mohsin.clock.resizeable;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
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
        static final int GLASS = 0, OUTLINE = 1, SOLID = 2, BLUR = 3;
        final int type, color;
        final boolean shadow;
        final boolean system;      // true = the phone's own font, drawn from its outlines
        final String glyphs;       // "default", "geo", "roboto", "roboto2", "special" or "led"
        final float thick;         // line thickness multiplier (1 = normal)
        final int liquid;          // colour of the liquid inside clear Glass digits (0 = none)

        private Style(int type, int color, boolean shadow, boolean system, String glyphs, float thick, int liquid) {
            this.type = type; this.color = color; this.shadow = shadow; this.system = system;
            this.glyphs = glyphs; this.thick = thick; this.liquid = liquid;
        }
        private Style(int type, int color, boolean shadow) { this(type, color, shadow, false, "default", 1f, 0); }

        /** same look, with the font chosen in the Customisation screen */
        Style font(String f) { return new Style(type, color, shadow, "system".equals(f), f == null ? "default" : f, thick, liquid); }
        /** same look, with the line thickness multiplier chosen in the Customisation screen */
        Style thick(float t) { return new Style(type, color, shadow, system, glyphs, t, liquid); }
        /** liquid colour (ARGB) shown inside clear Glass digits; 0 = empty glass */
        Style liquid(int c) { return new Style(type, color, shadow, system, glyphs, thick, c); }
        static Style glass(boolean shadow)  { return new Style(GLASS, 0, shadow); }
        static Style blur(boolean shadow)   { return new Style(BLUR, 0, shadow); }
        static Style outline(boolean shadow) { return new Style(OUTLINE, 0, shadow); }
        static Style solid(int color, boolean shadow) { return new Style(SOLID, color, shadow); }
    }

    /** polyline = {closed(0/1), x0, y0, x1, y1, ...} in a 0..1 box */
    private static float[][] glyph(char c, String set) {
        if ("roboto".equals(set)) return RobotoGlyphs.get(c);
        if ("roboto2".equals(set)) return Roboto2Glyphs.get(c);
        if ("geo".equals(set)) {
            // geometric set: the open ends of 2, 3, 5, 6, 7 and 9 curl round (a short hooked end)
            switch (c) {
                case '2': return new float[][]{{0, 0, .26f, 0, 0, 1, 0, 1, .5f, 0, .5f, 0, 1, 1, 1}};
                case '3': return new float[][]{{0, 0, .26f, 0, 0, 1, 0, 1, .5f, 0, .5f},
                                               {0, 0, .74f, 0, 1, 1, 1, 1, .5f, 0, .5f}};
                case '5': return new float[][]{{0, 1, 0, 0, 0, 0, .5f, 1, .5f, 1, 1, 0, 1, 0, .74f}};
                case '6': return new float[][]{{0, 1, .26f, 1, 0, 0, 0, 0, 1, 1, 1, 1, .5f, 0, .5f}};
                case '7': return new float[][]{{0, 0, .26f, 0, 0, 1, 0, 1, 1}};
                case '9': return new float[][]{{0, 1, .5f, 0, .5f, 0, 0, 1, 0, 1, 1, 0, 1, 0, .74f}};
                default: break;
            }
        }
        switch (c) {
            case '0': return new float[][]{{1, 0, 0, 1, 0, 1, 1, 0, 1}};
            case '1': return new float[][]{{0, .05f, .16f, .62f, 0, .62f, 1}};
            case '2': return new float[][]{{0, 0, 0, 1, 0, 1, .5f, 0, .5f, 0, 1, 1, 1}};
            case '3': return new float[][]{{0, 0, 0, 1, 0, 1, .5f, .05f, .5f}, {0, 0, 1, 1, 1, 1, .5f, .05f, .5f}};
            case '4': return new float[][]{{0, 0, 0, 0, .58f, 1, .58f}, {0, .72f, 0, .72f, 1}};
            case '5': return new float[][]{{0, 1, 0, 0, 0, 0, .5f, 1, .5f, 1, 1, 0, 1}};
            case '6': return new float[][]{{0, 1, 0, 0, 0, 0, 1, 1, 1, 1, .5f, 0, .5f}};
            case '7': return new float[][]{{0, 0, 0, 1, 0, 1, 1}};
            case '8': return new float[][]{{1, 0, 0, 1, 0, 1, .5f, 0, .5f}, {1, 0, .5f, 1, .5f, 1, 1, 0, 1}};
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
    private static void drawSystemRow(Canvas c, String text, float x, float y, float w, float h, Style st) {
        int digits = 0, colons = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == ':') colons++; else digits++;
        }
        float total = digits + colons * 0.30f + (text.length() - 1) * 0.22f;
        float u = w / total;
        // line thickness: exactly the same rule as the default digits, so it is equal on every side
        float sd = 0.13f * (float) Math.sqrt(u * h);
        sd = Math.max(3f, Math.min(sd, Math.min(0.27f * u, 0.27f * h)));

        // Take the THINNEST weight of the phone's font as a skeleton, stretch it to the cell, and then
        // thicken it by a constant amount. The stretch only moves the skeleton; the thickness comes
        // from the constant stroke, so it is the same left, right, top and bottom.
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        Typeface tf;
        try { tf = Typeface.create("sans-serif-thin", Typeface.NORMAL); } catch (Throwable t) { tf = Typeface.DEFAULT; }
        tp.setTypeface(tf != null ? tf : Typeface.DEFAULT);
        tp.setTextSize(200f);
        Rect zb = new Rect();
        tp.getTextBounds("0", 0, 1, zb);
        float dH = Math.max(1f, zb.height());
        float maxAdv = 1f;
        for (char d = '0'; d <= '9'; d++) maxAdv = Math.max(maxAdv, tp.measureText(String.valueOf(d)));

        float sx = Math.max(0.01f, (u - sd)) / maxAdv, sy = Math.max(1f, (h - sd)) / dH;

        Paint thick = new Paint(Paint.ANTI_ALIAS_FLAG);
        thick.setStyle(Paint.Style.FILL_AND_STROKE);
        thick.setStrokeJoin(Paint.Join.ROUND);
        thick.setStrokeCap(Paint.Cap.ROUND);
        thick.setStrokeWidth(sd * 0.9f);

        Path path = new Path();
        float cx = x;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            String t = String.valueOf(ch);
            Path gp = new Path();
            tp.getTextPath(t, 0, 1, 0f, 0f, gp);
            float adv = tp.measureText(t);
            float cell = ch == ':' ? 0.30f * u : u;
            Matrix m = new Matrix();
            m.setScale(sx, sy);
            m.postTranslate(cx + (cell - adv * sx) / 2f, y + sd / 2f - zb.top * sy);
            gp.transform(m);
            Path fat = new Path();
            thick.getFillPath(gp, fat);
            Path merged = new Path();       // one clean outline per glyph
            path.addPath(merged.op(fat, fat, Path.Op.UNION) ? merged : fat);
            cx += cell + 0.22f * u;
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float rim = Math.max(1.5f, sd * 0.08f);
        final boolean glassy = st.type == Style.GLASS || st.type == Style.BLUR;

        if (st.shadow && !glassy) {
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
        if (glassy) { drawGlassShape(c, path, sd, y, h, st.type == Style.BLUR, st.liquid); return; }
        // outline clears the inside, only the rim stays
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

    /**
     * The "Special" clock from the desktop launcher: rounded-rectangle digits drawn as one merged outline
     * (square stroke ends, mitred corners), glass = soft gradient fill with a thin bright edge.
     */
    private static void drawSpecialRow(Canvas c, String text, float x, float y, float w, float h, Style st) {
        int n = text.length();
        float units = 0f;
        for (int i = 0; i < n; i++) {
            char ch = text.charAt(i);
            units += ch == ':' ? 0.3f : SpecialGlyphs.factor(ch);
        }
        units += 0.16f * (n - 1);
        float cw = w / units;
        float sw = Math.min(0.20f * Math.min(cw, h * 0.8f), cw * 0.3f);
        sw = Math.max(3f, Math.min(sw * st.thick, 0.45f * Math.min(cw, h)));

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.SQUARE);
        stroke.setStrokeJoin(Paint.Join.MITER);
        stroke.setStrokeMiter(3f);
        stroke.setStrokeWidth(sw);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeJoin(Paint.Join.ROUND);
        edge.setStrokeWidth(Math.max(1.5f, sw * 0.05f));

        float cx = x;
        for (int i = 0; i < n; i++) {
            char ch = text.charAt(i);
            float cellW = (ch == ':' ? 0.3f : SpecialGlyphs.factor(ch)) * cw;
            Path shape = new Path();
            if (ch == ':') {
                shape.addCircle(cx + cellW / 2f, y + 0.33f * h, sw * 0.6f, Path.Direction.CW);
                shape.addCircle(cx + cellW / 2f, y + 0.67f * h, sw * 0.6f, Path.Direction.CW);
            } else {
                float m = sw * 0.8f;
                Path g = SpecialGlyphs.build(ch, Math.max(1f, cellW - 2 * m), Math.max(1f, h - 2 * m), sw);
                g.offset(cx + m, y + m);
                Path raw = new Path();
                stroke.getFillPath(g, raw);
                // merge the overlapping parts so only the outer shape is left (no inner lines)
                boolean ok;
                try { ok = shape.op(raw, new Path(), Path.Op.UNION); } catch (Throwable t) { ok = false; }
                if (!ok) { shape.reset(); shape.addPath(raw); }
            }
            paintSpecial(c, shape, fill, edge, sw, y, h, st);
            cx += cellW + 0.16f * cw;
        }
    }

    private static void paintSpecial(Canvas c, Path shape, Paint fill, Paint edge, float sw, float top, float h, Style st) {
        if (st.type == Style.SOLID) {
            if (st.shadow) {
                int a = Math.round(0x40 * (Color.alpha(st.color) / 255f));
                fill.setColor(a << 24);
                fill.setMaskFilter(new BlurMaskFilter(Math.max(2f, sw * 0.12f), BlurMaskFilter.Blur.NORMAL));
                c.save();
                c.translate(0f, sw * 0.12f);
                c.drawPath(shape, fill);
                c.restore();
                fill.setMaskFilter(null);
            }
            fill.setShader(null);
            fill.setColor(st.color);
            c.drawPath(shape, fill);
            return;
        }
        if (st.type == Style.OUTLINE) {
            edge.setColor(0xF2FFFFFF);
            edge.setStrokeWidth(Math.max(1.5f, sw * 0.08f));
            c.drawPath(shape, edge);
            return;
        }
        drawGlassShape(c, shape, sw, top, h, st.type == Style.BLUR, st.liquid);
    }

    /**
     * Glass look for a filled shape (used by the System, Special and LED fonts): clear glass has an almost
     * transparent body, a bright edge, a light streak on the upper-left and a soft shade on the lower-right;
     * blur glass is a milky frosted body with a soft inner glow.
     */
    private static void drawGlassShape(Canvas c, Path shape, float t, float top, float h, boolean frosted, int liquid) {
        RectF b = new RectF();
        shape.computeBounds(b, true);
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setStyle(Paint.Style.FILL);
        f.setShader(new LinearGradient(0f, top, 0f, top + h,
                frosted ? 0x99FFFFFF : 0x30FFFFFF, frosted ? 0x59FFFFFF : 0x12FFFFFF, Shader.TileMode.CLAMP));
        c.drawPath(shape, f);

        Paint e = new Paint(Paint.ANTI_ALIAS_FLAG);
        e.setStyle(Paint.Style.STROKE);
        e.setStrokeJoin(Paint.Join.ROUND);
        e.setStrokeWidth(Math.max(1.5f, t * 0.06f));
        e.setColor(frosted ? 0xB3FFFFFF : 0x1FFFFFFF);
        c.drawPath(shape, e);

        c.save();
        c.clipPath(shape);
        if (!frosted && liquid != 0) drawLiquid(c, b.left, b.right, top, h, liquid, t);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeJoin(Paint.Join.ROUND);
        if (frosted) {
            q.setStrokeWidth(Math.max(2f, t * 0.55f));
            q.setColor(0x73FFFFFF);
            q.setMaskFilter(new BlurMaskFilter(Math.max(2f, t * 0.3f), BlurMaskFilter.Blur.NORMAL));
            c.drawPath(shape, q);
        } else {
            q.setStrokeWidth(Math.max(1.5f, t * 0.26f));
            q.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom,
                    new int[]{0xCCFFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x59FFFFFF}, new float[]{0f, 0.45f, 0.65f, 1f},
                    Shader.TileMode.CLAMP));
            c.save();
            c.translate(t * 0.16f, t * 0.16f);
            c.drawPath(shape, q);
            c.restore();
            q.setShader(null);
            q.setStrokeWidth(Math.max(1.5f, t * 0.2f));
            q.setColor(0x1F000000);
            q.setMaskFilter(new BlurMaskFilter(Math.max(1.5f, t * 0.1f), BlurMaskFilter.Blur.NORMAL));
            c.save();
            c.translate(-t * 0.2f, -t * 0.2f);
            c.drawPath(shape, q);
            c.restore();
        }
        c.restore();
    }


    /**
     * Liquid inside a clear glass digit: fills the lower part of the row, with a wave that has risen on
     * the surface, a few splash drops above it, a lighter surface line and a deeper colour at the bottom.
     * The caller has already clipped the canvas to the glass.
     */
    private static void drawLiquid(Canvas c, float l, float r, float top, float h, int col, float t) {
        float w = Math.max(1f, r - l);
        float level = top + h * 0.46f;
        final float[] cu = {0.10f, 0.31f, 0.58f, 0.86f};          // where the waves rise (fraction of width)
        final float[] ch = {0.085f, 0.06f, 0.095f, 0.07f};         // wave heights (fraction of row height)
        Path surf = new Path();
        int n = 120;
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n;
            float y = level + h * 0.008f * (float) Math.sin(u * 40.0);
            for (int k = 0; k < cu.length; k++) {
                float d = u - cu[k];
                float sg = d < 0 ? 0.012f : 0.035f;                  // steep front, long back: a wave that has curled over
                y -= h * ch[k] * (float) Math.exp(-(d * d) / (2 * sg * sg));
            }
            float x = l + w * u;
            if (i == 0) surf.moveTo(x, y); else surf.lineTo(x, y);
        }
        Path body = new Path(surf);
        body.lineTo(r, top + h + 2f);
        body.lineTo(l, top + h + 2f);
        body.close();

        int light = Color.argb(0xE6, mix(Color.red(col), 255, 0.30f), mix(Color.green(col), 255, 0.30f), mix(Color.blue(col), 255, 0.30f));
        int deep = Color.argb(0xF5, mix(Color.red(col), 0, 0.30f), mix(Color.green(col), 0, 0.30f), mix(Color.blue(col), 0, 0.30f));
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setStyle(Paint.Style.FILL);
        f.setShader(new LinearGradient(0f, level - h * 0.1f, 0f, top + h, light, deep, Shader.TileMode.CLAMP));
        c.drawPath(body, f);

        // bright surface line
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setStyle(Paint.Style.STROKE);
        sp.setStrokeJoin(Paint.Join.ROUND);
        sp.setStrokeWidth(Math.max(1.5f, t * 0.07f));
        sp.setColor(0xB3FFFFFF);
        c.drawPath(surf, sp);

        // splash drops
        Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setColor(0xCCFFFFFF);
        for (int k = 0; k < 36; k++) {
            float u = cu[k % cu.length] + (frac(k * 0.6180339f + 0.13f) - 0.5f) * 0.10f;
            float up = 0.03f + 0.20f * frac(k * 0.7548776f + 0.31f);
            float rad = t * (0.04f + 0.09f * frac(k * 0.5698403f + 0.7f));
            float px = l + w * u, py = level - h * up;
            dp.setColor(Color.argb(0xE0, Color.red(col), Color.green(col), Color.blue(col)));
            c.drawCircle(px, py, rad, dp);
            c.drawCircle(px - rad * 0.3f, py - rad * 0.3f, Math.max(0.8f, rad * 0.28f), hp);
        }
        // a few bubbles inside the liquid
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setStyle(Paint.Style.STROKE);
        bp.setStrokeWidth(Math.max(1f, t * 0.03f));
        bp.setColor(0x80FFFFFF);
        for (int k = 0; k < 18; k++) {
            float px = l + w * frac(k * 0.4142136f + 0.2f);
            float py = level + h * (0.06f + 0.4f * frac(k * 0.7320508f + 0.4f));
            c.drawCircle(px, py, t * (0.05f + 0.07f * frac(k * 0.236068f + 0.1f)), bp);
        }
    }

    private static float frac(float v) { return v - (float) Math.floor(v); }
    private static int mix(int a, int b, float k) { return Math.round(a + (b - a) * k); }

    // ---------------------------------------------------------------- LED (seven-segment) digits

    private static final String[] SEG = {"abcdef", "bc", "abdeg", "abcdg", "bcfg", "acdfg", "acdefg", "abc", "abcdefg", "abcdfg"};

    /** Digit made of 7 bars with pointed ends. Every bar has the same thickness t; only the bars get longer. */
    private static Path ledDigit(int d, float x0, float y0, float wd, float hd, float t) {
        Path p = new Path();
        float g = t * 0.14f;
        float xl = x0 + t / 2f, xr = x0 + wd - t / 2f;
        float yt = y0 + t / 2f, yb = y0 + hd - t / 2f, ym = y0 + hd / 2f;
        String on = SEG[d];
        if (on.indexOf('a') >= 0) hbar(p, xl + t / 2f + g, xr - t / 2f - g, yt, t);
        if (on.indexOf('g') >= 0) hbar(p, xl + t / 2f + g, xr - t / 2f - g, ym, t);
        if (on.indexOf('d') >= 0) hbar(p, xl + t / 2f + g, xr - t / 2f - g, yb, t);
        if (on.indexOf('f') >= 0) vbar(p, xl, yt + t / 2f + g, ym - t / 2f - g, t);
        if (on.indexOf('b') >= 0) vbar(p, xr, yt + t / 2f + g, ym - t / 2f - g, t);
        if (on.indexOf('e') >= 0) vbar(p, xl, ym + t / 2f + g, yb - t / 2f - g, t);
        if (on.indexOf('c') >= 0) vbar(p, xr, ym + t / 2f + g, yb - t / 2f - g, t);
        return p;
    }

    private static void hbar(Path p, float xa, float xb, float yc, float t) {
        if (xb - xa < t) { float m = (xa + xb) / 2f; xa = m - t / 2f; xb = m + t / 2f; }
        p.moveTo(xa - t / 2f, yc); p.lineTo(xa, yc - t / 2f); p.lineTo(xb, yc - t / 2f);
        p.lineTo(xb + t / 2f, yc); p.lineTo(xb, yc + t / 2f); p.lineTo(xa, yc + t / 2f); p.close();
    }

    private static void vbar(Path p, float xc, float ya, float yb, float t) {
        if (yb - ya < t) { float m = (ya + yb) / 2f; ya = m - t / 2f; yb = m + t / 2f; }
        p.moveTo(xc, ya - t / 2f); p.lineTo(xc + t / 2f, ya); p.lineTo(xc + t / 2f, yb);
        p.lineTo(xc, yb + t / 2f); p.lineTo(xc - t / 2f, yb); p.lineTo(xc - t / 2f, ya); p.close();
    }

    private static void drawLedRow(Canvas c, String text, float x, float y, float w, float h, Style st) {
        int n = text.length();
        float units = 0f;
        for (int i = 0; i < n; i++) units += text.charAt(i) == ':' ? 0.3f : 1f;
        units += 0.22f * (n - 1);
        float cw = w / units;
        float t = Math.min(0.17f * Math.min(cw, h * 0.7f), 0.3f * cw);
        t = Math.max(3f, Math.min(t * st.thick, 0.4f * Math.min(cw, h)));
        float edgeW = Math.max(1.5f, t * 0.05f);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setStyle(Paint.Style.FILL);
        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeJoin(Paint.Join.ROUND);

        float cx = x;
        for (int i = 0; i < n; i++) {
            char ch = text.charAt(i);
            float cell = (ch == ':' ? 0.3f : 1f) * cw;
            Path shape;
            if (ch == ':') {
                shape = new Path();
                float mx = cx + cell / 2f;
                for (float f : new float[]{0.30f, 0.70f}) {
                    shape.addRect(mx - t / 2f, y + f * h - t / 2f, mx + t / 2f, y + f * h + t / 2f, Path.Direction.CW);
                }
            } else {
                shape = ledDigit(Math.max(0, Math.min(9, ch - '0')), cx, y, cell, h, t);
            }
            paintSpecial(c, shape, fill, edge, t, y, h, st);
            cx += cell + 0.22f * cw;
        }
    }

    private static void drawRow(Canvas c, String text, float x, float y, float w, float h, Style st) {
        if (st.system) { drawSystemRow(c, text, x, y, w, h, st); return; }
        if ("special".equals(st.glyphs)) { drawSpecialRow(c, text, x, y, w, h, st); return; }
        if ("led".equals(st.glyphs)) { drawLedRow(c, text, x, y, w, h, st); return; }
        int digits = 0, colons = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == ':') colons++; else digits++;
        }
        float total = digits + colons * 0.30f + (text.length() - 1) * 0.22f;
        float u = w / total;                                   // outer width of one digit
        float s = 0.13f * (float) Math.sqrt(u * h);            // stroke width
        s = Math.max(3f, Math.min(s, Math.min(0.27f * u, 0.27f * h)));
        s = Math.max(3f, Math.min(s * st.thick, 0.45f * Math.min(u, h)));
        float wd = Math.max(1f, u - s);                        // skeleton box of a digit
        float ht = Math.max(1f, h - s);
        float r = 0.5f * Math.min(wd, ht * 0.5f);              // corner radius
        if ("geo".equals(st.glyphs)) {
            // geometric style: corners keep a fixed radius (about 2 stroke widths) while the straight
            // parts grow, until the radius reaches half the digit's width or height (then it is a pill shape)
            r = Math.min(2.0f * s, Math.min(0.5f * wd, 0.25f * ht));
        }
        final boolean flat = "roboto2".equals(st.glyphs);     // Roboto 2: flat stroke ends, sharp-ish corners
        if (flat) r = 0.4f * s;

        Path path = new Path();
        float cx = x;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == ':') {
                float cw = 0.30f * u, mx = cx + cw / 2f;
                float[] fr = {0.30f, 0.70f};
                for (float f : fr) {
                    float cyy = y + s / 2f + ht * f;
                    path.moveTo(mx, cyy - (flat ? s / 2f : 0f));
                    path.lineTo(mx, cyy + (flat ? s / 2f : 0.01f));
                }
                cx += cw + 0.22f * u;
            } else {
                for (float[] poly : glyph(ch, st.glyphs)) {
                    addPoly(path, poly, cx + s / 2f, y + s / 2f, wd, ht, r);
                }
                cx += u + 0.22f * u;
            }
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(flat ? Paint.Cap.BUTT : Paint.Cap.ROUND);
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

        if (st.type == Style.GLASS || st.type == Style.BLUR) {
            drawGlass(c, path, p, s, rim, x, y, w, h, st.type == Style.BLUR, st.liquid);
            return;
        }

        // bright glass rim
        p.setColor(0xEBFFFFFF);
        p.setStrokeWidth(s);
        c.drawPath(path, p);

        if (s - 2 * rim > 1f) {
            p.setStrokeWidth(s - 2 * rim);
            // hollow: only the rim stays
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            c.drawPath(path, p);
        }
    }

    /**
     * Glass look. clear glass: almost transparent body, thin bright edge, a light streak on the upper-left
     * and a soft shade on the lower-right (like the bubble in a liquid-glass mock-up).
     * blur glass: milky frosted body with a soft inner glow.
     * (A widget cannot see what is behind it, so refraction and a real blur of the wallpaper are imitated.)
     */
    private static void drawGlass(Canvas c, Path path, Paint p, float s, float rim,
                                  float x, float y, float w, float h, boolean frosted, int liquid) {
        // edge
        p.setStrokeWidth(s);
        p.setColor(frosted ? 0xA6FFFFFF : 0x1FFFFFFF);
        c.drawPath(path, p);

        float inner = Math.max(1f, s - 2 * rim);
        p.setStrokeWidth(inner);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
        p.setShader(new LinearGradient(x, y, x, y + h,
                frosted ? 0x8CFFFFFF : 0x30FFFFFF, frosted ? 0x4DFFFFFF : 0x12FFFFFF, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
        p.setXfermode(null);

        // everything below stays inside the stroke
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setStyle(Paint.Style.STROKE);
        fp.setStrokeWidth(s);
        fp.setStrokeCap(p.getStrokeCap());
        fp.setStrokeJoin(Paint.Join.ROUND);
        Path outline = new Path();
        fp.getFillPath(path, outline);
        c.save();
        c.clipPath(outline);
        if (!frosted && liquid != 0) drawLiquid(c, x, x + w, y, h, liquid, s);

        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeCap(p.getStrokeCap());
        q.setStrokeJoin(Paint.Join.ROUND);
        if (frosted) {
            q.setStrokeWidth(s * 0.55f);
            q.setColor(0x73FFFFFF);
            q.setMaskFilter(new BlurMaskFilter(Math.max(2f, s * 0.3f), BlurMaskFilter.Blur.NORMAL));
            c.drawPath(path, q);
        } else {
            // bright streak along the upper-left side of every stroke
            q.setStrokeWidth(Math.max(1.5f, s * 0.26f));
            q.setShader(new LinearGradient(x, y, x + w, y + h,
                    new int[]{0xCCFFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x59FFFFFF}, new float[]{0f, 0.45f, 0.65f, 1f},
                    Shader.TileMode.CLAMP));
            c.save();
            c.translate(-s * 0.26f, -s * 0.26f);
            c.drawPath(path, q);
            c.restore();
            // soft shade on the lower-right side
            q.setShader(null);
            q.setStrokeWidth(Math.max(1.5f, s * 0.2f));
            q.setColor(0x1F000000);
            q.setMaskFilter(new BlurMaskFilter(Math.max(1.5f, s * 0.1f), BlurMaskFilter.Blur.NORMAL));
            c.save();
            c.translate(s * 0.32f, s * 0.32f);
            c.drawPath(path, q);
            c.restore();
        }
        c.restore();
    }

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
        if (d1 < 0.0001f || d2 < 0.0001f) return new float[]{x, y, x, y};
        float k = Math.min(r, Math.min(d1 / 2f, d2 / 2f));
        return new float[]{x + (ax - x) / d1 * k, y + (ay - y) / d1 * k,
                           x + (bx - x) / d2 * k, y + (by - y) / d2 * k};
    }
}
