package app.ember.launcher;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/** Frosted glass: a blurred copy of the sky, lined up with what is behind the view. */
final class Frost extends Drawable {
    /** The sky at 1/SCALE size, blurred. Null when we cannot see the background (system wallpaper). */
    static Bitmap backdrop;
    static boolean on = true;
    static final int SCALE = 12;

    private final View view;
    private final float radius;
    private final int tint;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    Frost(View v, float radiusDp, int tintColor) {
        view = v;
        radius = Ui.dp(v.getContext(), radiusDp);
        tint = tintColor;
    }

    @Override public void draw(Canvas c) {
        RectF r = new RectF(getBounds());
        Bitmap b = backdrop;
        if (on && b != null) {
            int[] at = new int[2];
            view.getLocationOnScreen(at);
            BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(SCALE, SCALE);
            m.postTranslate(-at[0], -at[1]);
            s.setLocalMatrix(m);
            paint.setShader(s);
            paint.setColor(0xFF000000);
            c.drawRoundRect(r, radius, radius, paint);
            paint.setShader(null);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(tint);
        c.drawRoundRect(r, radius, radius, paint);
        if (radius > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(view.getContext(), 1));
            paint.setColor(0x30FFFFFF);
            r.inset(1, 1);
            c.drawRoundRect(r, radius, radius, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    /** Three box-blur passes, which looks close to a Gaussian. */
    static void blur(Bitmap b, int reach) {
        int w = b.getWidth(), h = b.getHeight();
        int[] a = new int[w * h], t = new int[w * h];
        b.getPixels(a, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < 3; pass++) {
            line(a, t, w, h, 1, w, reach);
            line(t, a, h, w, w, 1, reach);
        }
        b.setPixels(a, 0, w, 0, 0, w, h);
    }

    private static void line(int[] in, int[] out, int length, int lines, int step, int stride, int reach) {
        for (int l = 0; l < lines; l++) {
            for (int i = 0; i < length; i++) {
                int red = 0, green = 0, blue = 0, n = 0;
                for (int k = Math.max(0, i - reach); k <= Math.min(length - 1, i + reach); k++) {
                    int px = in[l * stride + k * step];
                    red += (px >> 16) & 255; green += (px >> 8) & 255; blue += px & 255; n++;
                }
                out[l * stride + i * step] = 0xFF000000 | (red / n) << 16 | (green / n) << 8 | blue / n;
            }
        }
    }

    @Override public void setAlpha(int a) { paint.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
