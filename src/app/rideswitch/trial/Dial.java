package app.rideswitch.trial;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** The waiting dial: forty ticks that turn gold until the app asks again. */
final class Dial extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float part;
    Dial(Context c) { super(c); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
    void set(float x) { part = Math.max(0, Math.min(1, x)); invalidate(); }
    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, r = Math.min(getWidth() / 2f - 16 * d, getHeight() - 20 * d), x = getWidth() / 2f, y = getHeight() - 5 * d;
        p.setStrokeWidth(4 * d);
        for (int i = 0; i < 40; i++) {
            double a = Math.PI + Math.PI * i / 39; float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            p.setColor(i < part * 40 ? Look.GOLD : 0x38FFFFFF);
            c.drawLine(x + (r - 26 * d) * cos, y + (r - 26 * d) * sin, x + r * cos, y + r * sin, p);
        }
    }
}
