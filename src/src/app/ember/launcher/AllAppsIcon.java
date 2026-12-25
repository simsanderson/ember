package app.ember.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** The dock's All apps button: nine soft squares in a grid, the middle one in the accent colour. */
final class AllAppsIcon extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    @Override public void draw(Canvas c) {
        float w = getBounds().width(), h = getBounds().height();
        float s = Math.min(w, h) * 0.17f, gap = Math.min(w, h) * 0.085f;
        float total = s * 3 + gap * 2;
        float x0 = getBounds().left + (w - total) / 2f, y0 = getBounds().top + (h - total) / 2f;
        for (int r = 0; r < 3; r++) {
            for (int q = 0; q < 3; q++) {
                paint.setColor(r == 1 && q == 1 ? Ui.ACCENT : 0xE6FFFFFF);
                box.set(x0 + q * (s + gap), y0 + r * (s + gap), x0 + q * (s + gap) + s, y0 + r * (s + gap) + s);
                c.drawRoundRect(box, s * 0.34f, s * 0.34f, paint);
            }
        }
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
