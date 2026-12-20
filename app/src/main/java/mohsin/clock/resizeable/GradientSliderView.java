package mohsin.clock.resizeable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** Horizontal slider 0..1 whose track is a colour gradient (like the picker in the reference). */
public class GradientSliderView extends View {
    interface Listener { void onChange(float value); }

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint check = new Paint();
    private final Paint thumb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int start, end;
    private boolean checker;
    private float value = 1f;
    private Listener listener;

    public GradientSliderView(Context c, boolean checker) {
        super(c);
        this.checker = checker;
        setLayerType(LAYER_TYPE_SOFTWARE, null);   // needed for the thumb's shadow
    }

    void setListener(Listener l) { listener = l; }
    void setColors(int start, int end) { this.start = start; this.end = end; invalidate(); }
    void setValue(float v) { value = v; invalidate(); }

    @Override
    protected void onMeasure(int w, int h) {
        float d = getResources().getDisplayMetrics().density;
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(40 * d));
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density;
        float pad = 16 * d, th = 26 * d, cy = getHeight() / 2f;
        rect.set(pad, cy - th / 2, getWidth() - pad, cy + th / 2);
        if (checker) {
            float sq = 6 * d;
            c.save(); c.clipRect(rect);
            for (float y = rect.top, row = 0; y < rect.bottom; y += sq, row++) {
                for (float x = rect.left, col = 0; x < rect.right; x += sq, col++) {
                    check.setColor(((row + col) % 2 == 0) ? 0xFFFFFFFF : 0xFFCCCCCC);
                    c.drawRect(x, y, x + sq, y + sq, check);
                }
            }
            c.restore();
        }
        track.setShader(new LinearGradient(rect.left, 0, rect.right, 0, start, end, Shader.TileMode.CLAMP));
        c.drawRoundRect(rect, 3 * d, 3 * d, track);
        track.setShader(null); track.setStyle(Paint.Style.STROKE); track.setStrokeWidth(d); track.setColor(0xFF999999);
        c.drawRoundRect(rect, 3 * d, 3 * d, track);
        track.setStyle(Paint.Style.FILL);

        float x = rect.left + value * rect.width();
        thumb.setStyle(Paint.Style.FILL); thumb.setColor(0xFFFFFFFF);
        thumb.setShadowLayer(3 * d, 0, d, 0x66000000);
        c.drawCircle(x, cy, 13 * d, thumb);
        thumb.clearShadowLayer(); thumb.setStyle(Paint.Style.STROKE); thumb.setStrokeWidth(d); thumb.setColor(0xFFAAAAAA);
        c.drawCircle(x, cy, 13 * d, thumb);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        float d = getResources().getDisplayMetrics().density;
        float pad = 16 * d;
        value = Math.max(0f, Math.min(1f, (e.getX() - pad) / (getWidth() - 2 * pad)));
        if (listener != null) listener.onChange(value);
        invalidate();
        return true;
    }
}
