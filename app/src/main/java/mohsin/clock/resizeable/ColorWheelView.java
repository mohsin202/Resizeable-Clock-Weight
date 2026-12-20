package mohsin.clock.resizeable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.MotionEvent;
import android.view.View;

/** Hue (angle) and saturation (distance from the centre). */
public class ColorWheelView extends View {
    interface Listener { void onChange(float hue, float sat); }

    private final Paint sweep = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint radial = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float cx, cy, r;
    private float hue, sat;
    private Listener listener;

    public ColorWheelView(Context c) { super(c); ring.setStyle(Paint.Style.STROKE); }

    void setListener(Listener l) { listener = l; }
    void set(float hue, float sat) { this.hue = hue; this.sat = sat; invalidate(); }

    @Override
    protected void onMeasure(int w, int h) {
        int size = MeasureSpec.getSize(w);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float d = getResources().getDisplayMetrics().density;
        cx = w / 2f; cy = h / 2f; r = Math.min(cx, cy) - 8 * d;
        sweep.setShader(new SweepGradient(cx, cy, new int[]{0xFFFF0000, 0xFFFFFF00, 0xFF00FF00,
                0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000}, null));
        radial.setShader(new RadialGradient(cx, cy, r, 0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        c.drawCircle(cx, cy, r, sweep);
        c.drawCircle(cx, cy, r, radial);
        ring.setStrokeWidth(d); ring.setColor(0x66000000);
        c.drawCircle(cx, cy, r, ring);
        double a = Math.toRadians(hue);
        float tx = cx + (float) Math.cos(a) * sat * r, ty = cy + (float) Math.sin(a) * sat * r;
        ring.setStrokeWidth(2.5f * d); ring.setColor(0xFFFFFFFF);
        c.drawCircle(tx, ty, 9 * d, ring);
        ring.setStrokeWidth(d); ring.setColor(0x99000000);
        c.drawCircle(tx, ty, 11 * d, ring);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        float dx = e.getX() - cx, dy = e.getY() - cy;
        float ang = (float) Math.toDegrees(Math.atan2(dy, dx));
        if (ang < 0) ang += 360f;
        hue = ang;
        sat = Math.min(1f, (float) Math.hypot(dx, dy) / r);
        if (listener != null) listener.onChange(hue, sat);
        invalidate();
        return true;
    }
}
