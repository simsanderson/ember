package app.ember.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;

/** Gives every icon the same squircle shape and finds its glow colour. */
final class Icons {
    static Bitmap shape(Drawable d, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Path clip = squircle(size);
        c.save();
        c.clipPath(clip);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            int ext = size / 4;
            draw(c, a.getBackground(), -ext, size + ext);
            draw(c, a.getForeground(), -ext, size + ext);
        } else {
            // Legacy icons sit on a soft plate so they match the rest.
            c.drawColor(0xFFF4F1F8);
            int pad = size / 9;
            draw(c, d, pad, size - pad);
        }
        c.restore();
        return out;
    }

    private static void draw(Canvas c, Drawable d, int from, int to) {
        if (d == null) return;
        d.setBounds(from, from, to, to);
        d.draw(c);
    }

    /** 0 squircle, 1 circle, 2 rounded square, 3 square with softened corners. Set from Settings. */
    static int kind;

    static Path squircle(float size) {
        Path p = new Path();
        float h = size / 2f;
        if (kind == 1) { p.addCircle(h, h, h, Path.Direction.CW); return p; }
        if (kind == 2 || kind == 3) {
            float r = size * (kind == 2 ? 0.26f : 0.1f);
            p.addRoundRect(new android.graphics.RectF(0, 0, size, size), r, r, Path.Direction.CW);
            return p;
        }
        for (int i = 0; i <= 90; i++) {
            double a = i * Math.PI * 2 / 90;
            double cos = Math.cos(a), sin = Math.sin(a);
            float x = (float) (h + h * Math.signum(cos) * Math.pow(Math.abs(cos), 0.5));
            float y = (float) (h + h * Math.signum(sin) * Math.pow(Math.abs(sin), 0.5));
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    /** Average of the saturated pixels, brightened. Falls back to the accent. */
    static int glow(Bitmap b) {
        Bitmap s = Bitmap.createScaledBitmap(b, 16, 16, true);
        float r = 0, g = 0, bl = 0, total = 0;
        float[] hsv = new float[3];
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) {
            int px = s.getPixel(x, y);
            if (Color.alpha(px) < 128) continue;
            Color.colorToHSV(px, hsv);
            float w = hsv[1] * hsv[1] * hsv[2];
            r += Color.red(px) * w; g += Color.green(px) * w; bl += Color.blue(px) * w; total += w;
        }
        if (total < 4) return Ui.DEFAULT_ACCENT;
        Color.colorToHSV(Color.rgb((int) (r / total), (int) (g / total), (int) (bl / total)), hsv);
        hsv[2] = Math.max(hsv[2], 0.9f);
        return Color.HSVToColor(hsv);
    }

    /** A colour to use for accents, from the picture. Bright and saturated enough to read on the dark scrim. */
    static int accentOf(Bitmap b) {
        float[] hsv = new float[3];
        Color.colorToHSV(glow(b), hsv);
        hsv[1] = Math.max(hsv[1], 0.45f);
        hsv[2] = 1f;
        return Color.HSVToColor(hsv);
    }

    static final Paint BITMAP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
}
