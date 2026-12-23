package app.ember.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Calendar;
import java.util.Random;

/** A sky that follows the clock: dawn, day, dusk and night, with stars after dark. */
final class SkyView extends View {
    private static final float[] HOURS = {0, 5, 7, 10, 16, 19, 21, 24};
    private static final int[][] SKY = { // top, bottom, glow
        {0xFF070B1F, 0xFF1B1842, 0xFF4B3A8C},
        {0xFF141A3D, 0xFF4A2F5E, 0xFF9A4C7A},
        {0xFF33477D, 0xFFC9746A, 0xFFFFB070},
        {0xFF1E5B94, 0xFF5E93B8, 0xFF9FE0D8},
        {0xFF234C86, 0xFF7A78A8, 0xFFFFC98A},
        {0xFF2A2158, 0xFFA8486A, 0xFFFF8A55},
        {0xFF0E1033, 0xFF33205A, 0xFF7A48A0},
        {0xFF070B1F, 0xFF1B1842, 0xFF4B3A8C},
    };
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean wallpaper;
    private android.graphics.Bitmap photo, previous;
    private float fade = 1, shift;
    private boolean gray;
    private float hour;

    SkyView(Context c) { super(c); refresh(false); }

    private int dim;

    /** Extra darkening over the picture, in percent. */
    void dim(int percent) { if (percent == dim) return; dim = percent; invalidate(); }

    void gray(boolean g) { gray = g; backdrop(); invalidate(); }

    /** Renders a small blurred copy of what is showing, for the frosted panels. */
    void backdrop() {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0 || wallpaper) { Frost.backdrop = null; return; }
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w / Frost.SCALE + 1, h / Frost.SCALE + 1,
                android.graphics.Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(1f / Frost.SCALE, 1f / Frost.SCALE);
        float wait = fade;
        fade = 1;
        still = true; // the blurred copy needs no clouds or rain
        onDraw(c);
        still = false;
        fade = wait;
        Frost.blur(b, 3);
        Frost.backdrop = b;
        if (redrawn != null) redrawn.run();
    }

    Runnable redrawn;
    private boolean live, motion = true, still;
    private int weather; // WMO code of the current weather

    /** Moving only while home is on screen. */
    void live(boolean on) {
        live = on;
        invalidate();
    }

    void sky(boolean moving, int code) {
        if (moving == motion && code == weather) return;
        motion = moving;
        weather = code;
        backdrop();
        invalidate();
    }

    private boolean moving() {
        if (!live || !motion || !android.animation.ValueAnimator.areAnimatorsEnabled()) return false;
        android.os.PowerManager power = (android.os.PowerManager) getContext().getSystemService(android.content.Context.POWER_SERVICE);
        return power == null || !power.isPowerSaveMode(); // still in battery saver
    }
    private float focusX = .5f, focusY = .5f;

    void focus(float x, float y) {
        if (x == focusX && y == focusY) return;
        focusX = x;
        focusY = y;
        backdrop();
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { backdrop(); }

    void refresh(boolean useWallpaper) {
        wallpaper = useWallpaper;
        Calendar now = Calendar.getInstance();
        hour = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60f;
        backdrop();
        invalidate();
    }

    void photo(android.graphics.Bitmap b) {
        if (b == photo) return;
        previous = photo;
        photo = b;
        if (previous == null || b == null) { fade = 1; backdrop(); invalidate(); return; }
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0, 1).setDuration(Ui.ms(900));
        a.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(android.animation.ValueAnimator v) {
                fade = (Float) v.getAnimatedValue();
                if (fade >= 1) previous = null;
                invalidate();
            }
        });
        fade = 0;
        backdrop();
        a.start();
    }

    /** 0 on the home page, 1 on the first widget page. Later pages stay at 1: the picture only has room to drift that far. */
    private float tiltX, tiltY, tiltRoom = 2;

    /** 1 gentle, 2 medium, 3 strong: how much extra picture there is to slide over. */
    void tiltPower(int power) { tiltRoom = Math.max(1, Math.min(3, power)); tiltOn = true; }

    private boolean tiltOn;

    void tiltOff() { tiltOn = false; tiltX = 0; tiltY = 0; invalidate(); }

    /** A small shift of the picture from tilting the phone, in pixels. */
    void tilt(float x, float y) {
        if (Math.abs(x - tiltX) < 1 && Math.abs(y - tiltY) < 1 && !(x == 0 && y == 0 && (tiltX != 0 || tiltY != 0))) return;
        tiltX = x;
        tiltY = y;
        if (photo != null) invalidate();
    }

    private final java.util.Map<Integer, android.graphics.Bitmap> pages = new java.util.HashMap<Integer, android.graphics.Bitmap>();
    private float position;

    /** Pictures chosen for single screens, by place in the pager. Anything not listed shows the usual picture or sky. */
    void pagePhotos(java.util.Map<Integer, android.graphics.Bitmap> now) {
        pages.clear();
        pages.putAll(now);
        invalidate();
    }

    private android.graphics.Bitmap at(int page) {
        android.graphics.Bitmap own = pages.get(page);
        return own != null ? own : photo;
    }

    void shift(float s) {
        shift = Math.max(0, Math.min(1, s));
        position = Math.max(0, s);
        if (photo != null || !pages.isEmpty()) invalidate();
    }

    private void cover(Canvas c, android.graphics.Bitmap b, int alpha) {
        int w = getWidth(), h = getHeight();
        // A little wider than the screen, so there is room to drift between pages.
        boolean tilting = tiltOn || tiltX != 0 || tiltY != 0; // the larger picture is there from the start, so nothing jumps
        float room = tilting ? 1 + 0.08f * tiltRoom : 1; // more picture to slide over while tilting
        float s = Math.max(w * 1.08f * room / b.getWidth(), h * room / (float) b.getHeight());
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(s, s);
        // Which part of the picture to keep, as chosen in Settings (the middle unless moved).
        float tx = -(b.getWidth() * s - w * 1.08f) * focusX - w * 0.08f * shift, ty = (h - b.getHeight() * s) * focusY;
        if (tilting) { // slide, but never past the picture's edge
            tx = Math.max(w - b.getWidth() * s, Math.min(0, tx + tiltX));
            ty = Math.max(h - b.getHeight() * s, Math.min(0, ty + tiltY));
        }
        m.postTranslate(tx, ty);
        paint.setShader(null);
        paint.setColor((alpha << 24) | 0xFFFFFF);
        paint.setFilterBitmap(true);
        if (gray) {
            android.graphics.ColorMatrix none = new android.graphics.ColorMatrix();
            none.setSaturation(0);
            paint.setColorFilter(new android.graphics.ColorMatrixColorFilter(none));
        }
        c.drawBitmap(b, m, paint);
        paint.setColorFilter(null);
        paint.setColor(0xFFFFFFFF);
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int x = (a >>> s) & 255, y = (b >>> s) & 255;
            out |= Math.round(x + (y - x) * t) << s;
        }
        return out;
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        if (wallpaper) { c.drawColor(0x26000000); return; } // your own picture, barely dimmed
        int i = 0;
        while (i < HOURS.length - 2 && hour >= HOURS[i + 1]) i++;
        float t = (hour - HOURS[i]) / (HOURS[i + 1] - HOURS[i]);
        int top = mix(SKY[i][0], SKY[i + 1][0], t), bottom = mix(SKY[i][1], SKY[i + 1][1], t);
        int glow = mix(SKY[i][2], SKY[i + 1][2], t) & 0xFFFFFF;
        boolean someone = photo != null || !pages.isEmpty();
        if (someone && gray) { top = 0x101014; bottom = 0x303036; }

        if (someone) {
            // The photo, tinted toward the hour's sky so text stays readable. A screen with a picture of its own crossfades with its neighbour.
            int left = (int) Math.floor(position);
            float part = position - left;
            android.graphics.Bitmap a = at(left), b = at(left + 1);
            if (pages.isEmpty()) { a = photo; b = photo; }
            if (a == null || b == null) { // some of what shows is the plain sky
                paint.setColor(0xFF000000);
                paint.setShader(new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, paint);
                paint.setShader(null);
            }
            if (previous != null && a == photo) cover(c, previous, 255);
            if (a != null) cover(c, a, Math.round(255 * (a == photo ? fade : 1) * (b == null ? 1 - part : 1)));
            if (b != null && b != a && part > 0.001f) cover(c, b, Math.round(255 * part));
            paint.setShader(new LinearGradient(0, 0, 0, h, new int[] {
                    0x99000000 | (top & 0xFFFFFF), 0x22000000 | (bottom & 0xFFFFFF), 0x88000000 | (top & 0xFFFFFF)},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            if (dim > 0) { paint.setColor((dim * 255 / 100) << 24); c.drawRect(0, 0, w, h, paint); paint.setColor(0xFFFFFFFF); }
            return;
        }

        // A shader is faded by the paint's own alpha, which the stars and rain below leave low.
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        blob(c, w * 0.85f, h * 0.18f, w * 0.8f, glow, 0x66);
        blob(c, w * 0.05f, h * 0.72f, w * 0.9f, glow, 0x4D);
        paint.setShader(null);

        // Seconds of drifting; frozen when motion is off.
        float time = moving() ? (android.os.SystemClock.uptimeMillis() % 3600000L) / 1000f : 0;
        float d = getResources().getDisplayMetrics().density;
        float night = hour < 6 || hour > 20 ? 1 : hour < 8 ? (8 - hour) / 2 : hour > 18 ? (hour - 18) / 2 : 0;
        if (night > 0) {
            Random r = new Random(7);
            for (int n = 0; n < 90; n++) {
                int shine = 40 + r.nextInt(150);
                float x = r.nextFloat() * w, y = r.nextFloat() * h * 0.75f, size = 0.4f + r.nextFloat();
                float twinkle = 0.65f + 0.35f * (float) Math.sin(time * (0.8f + size) + n);
                paint.setColor(((int) (night * shine * twinkle) << 24) | 0xFFFFFF);
                c.drawCircle(x, y, size * d, paint);
            }
        }
        if (still) return;
        sun(c, w, h, d);
        clouds(c, w, h, time);
        if (Weather.wet(weather)) fall(c, w, h, d, time);
        if (moving()) postInvalidateDelayed(66);
    }

    /** The sun by day and the moon by night, crossing from left to right. */
    private void sun(Canvas c, int w, int h, float d) {
        boolean day = hour >= 6.5f && hour < 19.5f;
        float across = day ? (hour - 6.5f) / 13 : ((hour - 19.5f + 24) % 24) / 11;
        float x = w * (0.1f + 0.8f * across), y = h * (0.36f - 0.14f * (float) Math.sin(Math.PI * Math.min(1, across)));
        int rgb = day ? 0xFFE9B0 : 0xE8ECFF;
        paint.setColor(0xFF000000);
        paint.setShader(new RadialGradient(x, y, 70 * d, 0x66000000 | rgb, rgb, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, 70 * d, paint);
        paint.setShader(null);
        paint.setColor(0xF0000000 | rgb);
        c.drawCircle(x, y, (day ? 20 : 15) * d, paint);
    }

    private void clouds(Canvas c, int w, int h, float time) {
        int count = weather == 0 ? 2 : weather <= 2 ? 4 : 9;
        int alpha = weather >= 3 ? 0x3C : 0x2A;
        Random r = new Random(11);
        for (int i = 0; i < count; i++) {
            float size = w * (0.22f + r.nextFloat() * 0.2f), y = h * (0.06f + r.nextFloat() * 0.42f);
            float speed = w * (0.006f + r.nextFloat() * 0.012f), start = r.nextFloat() * (w + 2 * size);
            float x = (start + time * speed) % (w + 2 * size) - size;
            // Three soft puffs, flattened.
            c.save();
            c.scale(1, 0.45f, x, y);
            blob(c, x, y, size * 0.7f, 0xFFFFFF, alpha);
            blob(c, x - size * 0.45f, y + size * 0.12f, size * 0.5f, 0xFFFFFF, alpha);
            blob(c, x + size * 0.5f, y + size * 0.15f, size * 0.55f, 0xFFFFFF, alpha);
            c.restore();
        }
        paint.setShader(null);
    }

    private void fall(Canvas c, int w, int h, float d, float time) {
        boolean snow = weather >= 71 && weather <= 77 || weather == 85 || weather == 86;
        Random r = new Random(23);
        paint.setStrokeWidth(1.3f * d);
        for (int i = 0; i < (snow ? 90 : 130); i++) {
            float speed = h * (snow ? 0.05f + r.nextFloat() * 0.05f : 0.55f + r.nextFloat() * 0.35f);
            float y = (r.nextFloat() * h + time * speed) % h, x = r.nextFloat() * w;
            if (snow) {
                paint.setColor(0xB0FFFFFF);
                c.drawCircle(x + (float) Math.sin(time + i) * 6 * d, y, (1 + r.nextFloat() * 1.6f) * d, paint);
            } else {
                paint.setColor(0x66CFE4FF);
                c.drawLine(x, y, x - 3 * d, y + 14 * d, paint);
            }
        }
    }

    private void blob(Canvas c, float x, float y, float r, int rgb, int alpha) {
        paint.setColor(0xFF000000);
        paint.setShader(new RadialGradient(x, y, r, (alpha << 24) | rgb, rgb, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, paint);
    }
}
