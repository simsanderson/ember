package app.ember.launcher;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

final class Ui {
    static final int DEFAULT_ACCENT = 0xFFFF9A5C, INK = 0xFFFFFFFF, DIM = 0xB3FFFFFF;
    /** Orange, or a colour taken from the picture if Settings says so. */
    static int ACCENT = DEFAULT_ACCENT;

    /** Look settings every screen reads: label size, hidden labels, icon tint (0 none, 1 accent, 2 grey) and reduced motion. */
    static float labelScale = 1;
    static boolean hideLabels, reduce;
    static int pageFx, labelFont, bounce;
    static boolean arrive = true, live = true;
    static int haptics = 1;
    static int tint;

    static void load(android.content.SharedPreferences p) {
        int size = p.getInt("labelSize", 1);
        labelScale = size == 0 ? 0.85f : size == 2 ? 1.2f : 1;
        hideLabels = size == 3;
        tint = p.getInt("iconTint", 0);
        reduce = p.getBoolean("reduceMotion", false);
        pageFx = p.getInt("pageFx", 0);
        labelFont = p.getInt("labelFont", 0);
        bounce = p.getInt("bounce", 1);
        arrive = p.getBoolean("arrive", true);
        haptics = p.getInt("haptics", 1);
        live = p.getBoolean("liveIcons", true);
        theme(p);
    }

    /** The panel theme: sheets, settings, dialogs. Home stays light-on-picture either way. 0 dark, 1 light, 2 follow the phone. */
    static boolean light, systemDark = true;

    static void theme(android.content.SharedPreferences p) {
        int t = p.getInt("theme", 0);
        light = t == 1 || (t == 2 && !systemDark);
    }

    static void system(Context c) {
        systemDark = (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    static int pInk() { return light ? 0xFF1B1830 : INK; }
    static int pDim() { return light ? 0xB31B1830 : DIM; }
    static int pBg() { return light ? 0xFFF6F3FA : 0xFF14111F; }
    static int pSurface() { return light ? 0xFFFFFFFF : 0xFF1C1830; }
    static int alertTheme() { return light ? android.R.style.Theme_Material_Light_Dialog_Alert : android.R.style.Theme_Material_Dialog_Alert; }
    static int dialogTheme() { return light ? android.R.style.Theme_Material_Light_Dialog_NoActionBar : android.R.style.Theme_Material_Dialog_NoActionBar; }
    static int fullTheme() { return light ? android.R.style.Theme_Material_Light_NoActionBar : android.R.style.Theme_Material_NoActionBar; }

    /** A white wash on dark panels becomes a dark one on light panels. */
    static int wash(int argb) {
        if (!light || (argb & 0xFFFFFF) != 0xFFFFFF) return argb;
        return (Math.round((argb >>> 24) * 0.55f) << 24) | 0x1B1830;
    }

    static GradientDrawable pglass(Context c, float radius) {
        GradientDrawable g = round(c, wash(0x26FFFFFF), radius);
        g.setStroke(dp(c, 1), wash(0x26FFFFFF));
        return g;
    }

    static Drawable pripple(Drawable base) {
        return new RippleDrawable(ColorStateList.valueOf(wash(0x33FFFFFF)), base, base);
    }

    static TextView ppill(Context c, CharSequence s, View.OnClickListener l) {
        TextView t = pill(c, s, l);
        t.setTextColor(pInk());
        t.setBackground(pripple(pglass(c, 24)));
        return t;
    }

    static int label(int sp) { return Math.round(sp * labelScale); }

    static int ms(int duration) { return reduce ? 0 : duration; }

    /** Turns icons into one colour of the same picture, or null for ordinary icons. */
    private static android.graphics.ColorFilter filterMade;
    private static int filterFor = -1;

    static android.graphics.ColorFilter iconFilter() {
        if (tint == 0) return null;
        int c = tint == 1 ? ACCENT : 0xFFFFFFFF;
        if (c == filterFor && filterMade != null) return filterMade;
        filterFor = c;
        filterMade = makeFilter(c);
        return filterMade;
    }

    private static android.graphics.ColorFilter makeFilter(int c) {
        float r = ((c >> 16) & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = (c & 255) / 255f;
        return new android.graphics.ColorMatrixColorFilter(new float[] {
            0.299f * r, 0.587f * r, 0.114f * r, 0, 0,
            0.299f * g, 0.587f * g, 0.114f * g, 0, 0,
            0.299f * b, 0.587f * b, 0.114f * b, 0, 0,
            0, 0, 0, 1, 0});
    }
    static final int[] PALETTE = {DEFAULT_ACCENT, 0xFFFF6B8B, 0xFF5CB8FF, 0xFF6FD08C, 0xFFB08CFF, 0xFFFFD25C};

    static int chosen(int index) { return PALETTE[Math.max(0, Math.min(PALETTE.length - 1, index))]; }

    /** How tightly home is packed: compact, normal or roomy. */
    static int density;
    static final String[] DENSITY = {"Compact", "Normal", "Roomy"};

    /** The value for the chosen density. */
    static int by(int compact, int normal, int roomy) { return density == 0 ? compact : density == 1 ? normal : roomy; }

    static int columns() { return by(5, 4, 4); }

    static int appsOnHome() { return by(20, 12, 8); }

    /** From Settings: how big icons and words are. */
    static float iconScale = 1, textScale = 1;

    static int icon(Context c, float v) { return dp(c, v * iconScale); }

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable round(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static GradientDrawable glass(Context c, float radius) {
        GradientDrawable g = round(c, 0x26FFFFFF, radius);
        g.setStroke(dp(c, 1), 0x26FFFFFF);
        return g;
    }

    static Drawable ripple(Drawable base) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), base, base);
    }

    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp * textScale);
        t.setTextColor(color);
        if ((color & 0xFFFFFF) != 0x1B1830) t.setShadowLayer(dp(c, 3), 0, dp(c, 1), 0x55000000); // dark text on a light panel needs none
        return t;
    }

    /** A firmer shadow, for text that sits straight on a picture. */
    static TextView legible(TextView t) {
        t.setShadowLayer(dp(t.getContext(), 5), 0, dp(t.getContext(), 1), 0xB3000000);
        return t;
    }

    /** A touch of feedback. weight 0 for a tap or a page turn, 1 for picking something up. Follows the Haptic feedback setting. */
    static void tick(View v, int weight) {
        if (haptics == 0 || v == null) return;
        int kind;
        if (haptics == 2) kind = android.os.Build.VERSION.SDK_INT >= 30 && weight == 1 ? android.view.HapticFeedbackConstants.CONFIRM : android.view.HapticFeedbackConstants.LONG_PRESS;
        else kind = weight == 1 ? android.view.HapticFeedbackConstants.LONG_PRESS : android.view.HapticFeedbackConstants.CLOCK_TICK;
        v.performHapticFeedback(kind);
    }

    /** Rows or cards float up one after another, as a sheet opens or a screen arrives. */
    static void cascade(java.util.List<View> items, float rise, int step) {
        if (reduce || !arrive) return;
        for (int i = 0; i < items.size() && i < 14; i++) {
            View v = items.get(i);
            v.animate().cancel();
            v.setAlpha(0);
            v.setTranslationY(rise);
            v.animate().alpha(1).translationY(0).setStartDelay(60L + i * step).setDuration(ms(300))
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
        }
    }

    /** The things on a screen: down through any lone wrapper to the group that holds several. */
    static java.util.List<View> parts(View page) {
        java.util.List<View> out = new java.util.ArrayList<View>();
        View v = page;
        while (v instanceof android.view.ViewGroup && ((android.view.ViewGroup) v).getChildCount() == 1) v = ((android.view.ViewGroup) v).getChildAt(0);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (g.getChildAt(i).getVisibility() == View.VISIBLE) out.add(g.getChildAt(i));
        }
        return out;
    }

    /** The typeface chosen for app names under icons. */
    static TextView named(TextView t) {
        String[] faces = {null, "sans-serif-medium", "sans-serif-light", "serif", "monospace", "casual"};
        int f = Math.max(0, Math.min(faces.length - 1, labelFont));
        if (faces[f] != null) t.setTypeface(android.graphics.Typeface.create(faces[f], android.graphics.Typeface.NORMAL));
        return t;
    }

    /** Icons dip when touched and spring back. */
    static void springy(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, android.view.MotionEvent e) {
                int a = e.getActionMasked();
                if (a == android.view.MotionEvent.ACTION_DOWN) {
                    tick(v, 0);
                    v.animate().scaleX(0.88f).scaleY(0.88f).setStartDelay(0).setDuration(Ui.ms(90)).setInterpolator(null).start();
                } else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1).scaleY(1).setStartDelay(0).setDuration(Ui.ms(bounce == 0 ? 160 : bounce == 2 ? 520 : 320))
                            .setInterpolator(bounce == 0 ? new android.view.animation.DecelerateInterpolator() : new android.view.animation.OvershootInterpolator(bounce == 2 ? 6 : 3)).start();
                }
                return false; // clicks and long presses carry on as normal
            }
        });
    }

    /** A fixed-height bar grows with the phone's large-text setting, so words aren't cut off. */
    static int bar(Context c, float height) { return dp(c, height * Math.max(1, Math.min(2, c.getResources().getConfiguration().fontScale))); }

    /** Side margins that stop bars stretching right across a wide screen. */
    static int side(Context c, int least) {
        return Math.max(dp(c, least), (c.getResources().getDisplayMetrics().widthPixels - dp(c, 560)) / 2);
    }

    static TextView pill(Context c, CharSequence s, View.OnClickListener l) {
        TextView t = text(c, s, 14, INK);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 18), dp(c, 11), dp(c, 18), dp(c, 11));
        t.setBackground(ripple(glass(c, 24)));
        t.setOnClickListener(l);
        return t;
    }
}
