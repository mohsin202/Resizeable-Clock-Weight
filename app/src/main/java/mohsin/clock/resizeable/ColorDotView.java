package mohsin.clock.resizeable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.SweepGradient;
import android.view.View;

/** A round colour swatch with an optional selection ring. */
public class ColorDotView extends View {
    static final int GLASS = 0, TRANSPARENT = 1, SOLID = 2, PICK = 3, BLUR = 4;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int kind = SOLID, color = 0xFF000000, ringColor = 0xFF5E6D10;
    private int centerColor = 0;      // for PICK: the picked colour, 0 = none
    private boolean selected;

    public ColorDotView(Context c) { super(c); }

    void set(int kind, int color, int ringColor) {
        this.kind = kind; this.color = color; this.ringColor = ringColor; invalidate();
    }
    void setCenterColor(int c) { centerColor = c; invalidate(); }
    void setSelectedState(boolean s) { selected = s; invalidate(); }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(cx, cy) - 5 * d;

        if (selected) {
            p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(ringColor);
            c.drawCircle(cx, cy, r + 3.5f * d, p);
        }
        p.setStyle(Paint.Style.FILL); p.setShader(null);
        switch (kind) {
            case PICK:
                p.setShader(new SweepGradient(cx, cy, new int[]{0xFFFF0000, 0xFFFFFF00, 0xFF00FF00,
                        0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000}, null));
                c.drawCircle(cx, cy, r, p);
                p.setShader(null);
                if (centerColor != 0) {
                    p.setColor(centerColor);
                    c.drawCircle(cx, cy, r * 0.55f, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f * d); p.setColor(0xFFFFFFFF);
                    c.drawCircle(cx, cy, r * 0.55f, p);
                }
                return;
            case GLASS:
                p.setColor(0xFFC9CFB4); c.drawCircle(cx, cy, r, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(0xCCFFFFFF);
                c.drawCircle(cx, cy, r - d, p);
                return;
            case BLUR:
                p.setColor(0xFFC9CFB4); c.drawCircle(cx, cy, r, p);
                p.setColor(0x99FFFFFF); c.drawCircle(cx, cy, r, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * d); p.setColor(0xB3FFFFFF);
                c.drawCircle(cx, cy, r - d, p);
                return;
            case TRANSPARENT:
                p.setColor(0xFFFFFFFF); c.drawCircle(cx, cy, r, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x33000000);
                c.drawCircle(cx, cy, r, p);
                return;
            default:
                p.setColor(color); c.drawCircle(cx, cy, r, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x33000000);
                c.drawCircle(cx, cy, r, p);
        }
    }
}
