package mohsin.clock.resizeable;

import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * Digit shapes of the "Special" clock (taken from the desktop launcher's special clock):
 * rounded-rectangle numerals made of straight lines and quarter circles, one stroke thickness everywhere.
 * When the box gets taller or wider only the straight parts get longer; the corners stay true circles.
 * A very narrow digit turns its corners into half circles, a wide one gets squarer corners.
 */
final class SpecialGlyphs {
    private SpecialGlyphs() {}

    /** Width of a digit cell relative to a normal digit ("1" is narrower). */
    static float factor(char ch) { return ch == '1' ? 0.55f : 1f; }

    private static void arc(Path p, float cx, float cy, float r, float start, float sweep) {
        p.arcTo(new RectF(cx - r, cy - r, cx + r, cy + r), start, sweep);
    }

    private static void box(Path p, float x0, float y0, float x1, float y1, float r) {
        p.addRoundRect(new RectF(x0, y0, x1, y1), r, r, Path.Direction.CW);
    }

    /** Centre line of digit ch in a w x h box (origin top-left) for a stroke of thickness s. */
    static Path build(char ch, float w, float h, float s) {
        Path p = new Path();
        float aspect = h / Math.max(w, 1f);
        float nat = 1.25f;
        float base = 1.6f * s;
        float rc;
        if (aspect >= nat) {
            float t = Math.min(1f, (aspect - nat) / 1.2f);
            rc = base + (Math.max(w / 2, base) - base) * t;
        } else {
            rc = base * Math.max(0.4f, aspect / nat);
        }
        switch (ch) {
            case '0':
                box(p, 0f, 0f, w, h, Math.min(rc, Math.min(w / 2, h / 2)));
                break;
            case '1': {
                float we = Math.min(w, h * 0.3f);
                p.moveTo(0f, we * 0.5f); p.lineTo(we, 0f); p.lineTo(we, h);
                p.offset((w - we) / 2f, 0f);
                break;
            }
            case '2': {
                float r = Math.min(rc, Math.min(w / 2, h / 4)), ym = h * .5f;
                p.moveTo(0f, r); arc(p, r, r, r, 180f, 90f); p.lineTo(w - r, 0f); arc(p, w - r, r, r, 270f, 90f);
                p.lineTo(w, ym - r); arc(p, w - r, ym - r, r, 0f, 90f); p.lineTo(r, ym); arc(p, r, ym + r, r, 270f, -90f);
                p.lineTo(0f, h); p.lineTo(w, h);
                break;
            }
            case '3': {
                float r = Math.min(rc, Math.min(w / 2, h / 4)), ym = h * .5f;
                p.moveTo(0f, r); arc(p, r, r, r, 180f, 90f); p.lineTo(w - r, 0f); arc(p, w - r, r, r, 270f, 90f);
                p.lineTo(w, ym - r); arc(p, w - r, ym - r, r, 0f, 90f); p.lineTo(w * .4f, ym);
                p.moveTo(w - r, ym); arc(p, w - r, ym + r, r, 270f, 90f); p.lineTo(w, h - r); arc(p, w - r, h - r, r, 0f, 90f);
                p.lineTo(r, h); arc(p, r, h - r, r, 90f, 90f);
                break;
            }
            case '4': {
                float r = Math.min(rc, Math.min(w / 2, h / 4)), ym = h * .62f;
                p.moveTo(0f, 0f); p.lineTo(0f, ym - r); arc(p, r, ym - r, r, 180f, -90f); p.lineTo(w, ym);
                p.moveTo(.72f * w, 0f); p.lineTo(.72f * w, h);
                break;
            }
            case '5': {
                float r = Math.min(rc, Math.min(w / 2, h / 4)), yb = h * .45f;
                p.moveTo(w, 0f); p.lineTo(0f, 0f); p.lineTo(0f, yb); p.lineTo(w - r, yb);
                arc(p, w - r, yb + r, r, 270f, 90f); p.lineTo(w, h - r); arc(p, w - r, h - r, r, 0f, 90f);
                p.lineTo(r, h); arc(p, r, h - r, r, 90f, 90f);
                break;
            }
            case '6':
            case '9': {
                float r = Math.min(rc, Math.min(w / 2, h * .28f)), lh = h * .55f;
                box(p, 0f, 0f, w, lh, Math.min(r, lh / 2));
                p.moveTo(w, lh * .5f); p.lineTo(w, h - r); arc(p, w - r, h - r, r, 0f, 90f);
                p.lineTo(r, h); arc(p, r, h - r, r, 90f, 90f);
                if (ch == '6') { Matrix m = new Matrix(); m.postRotate(180f, w / 2, h / 2); p.transform(m); }
                break;
            }
            case '7':
                p.moveTo(0f, 0f); p.lineTo(w, 0f); p.lineTo(w * .32f, h);
                break;
            default: // '8'
                box(p, 0f, 0f, w, h * .48f, Math.min(rc, Math.min(w / 2, h * .24f)));
                box(p, 0f, h * .48f, w, h, Math.min(rc, Math.min(w / 2, h * .26f)));
                break;
        }
        return p;
    }
}
