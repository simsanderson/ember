package app.ember.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Arrays;
import java.util.List;

/** The most used apps, as a grid, a list, or bubbles sized by use. Most used comes first. */
final class ClusterView extends ViewGroup {
    /** Home only: what a swipe up on this app does, or null. */
    interface Swipes { Runnable up(AppInfo a); }
    Swipes swipes;
    int columns = 4;
    String swipeKeys = ""; // changes when any swipe action does

    interface Listener {
        void open(AppInfo a, View v);
        void menu(AppInfo a, View v);
        void hold(AppInfo a, View v); // the menu, or a drag if the finger moves
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float[] radii = new float[0];
    private float[] heat = new float[0];
    private int[] colors = new int[0];
    private float[][] spots;
    private String signature = "";
    private List<AppInfo> shownApps;

    AppInfo app(int i) { return shownApps.get(i); }

    static final int GRID = 0, LIST = 1, BUBBLES = 2;
    static final String[] STYLES = {"Grid", "List", "Bubbles"};
    private int style = GRID;

    private boolean glow = true;

    /** The coloured halo behind each icon in the bubbles layout. */
    void glow(boolean on) {
        if (on == glow) return;
        glow = on;
        invalidate();
    }

    int style() { return style; }

    /**
     * While an icon is carried over home: the icons move as they will when it is dropped at cell `to`. `from` is
     * where it was among them, or -1 when it comes from elsewhere (the last icon then has nowhere to go and stays).
     */
    void shift(int from, int to) {
        int n = getChildCount();
        java.util.List<Integer> order = new java.util.ArrayList<Integer>();
        for (int i = 0; i < n; i++) if (i != from) order.add(i);
        order.add(Math.max(0, Math.min(order.size(), to)), -1); // the carried icon's place
        for (int slot = 0; slot < order.size() && slot < n; slot++) {
            int child = order.get(slot);
            if (child < 0) continue;
            View v = getChildAt(child), there = getChildAt(slot);
            v.animate().translationX(there.getLeft() - v.getLeft()).translationY(there.getTop() - v.getTop()).setDuration(Ui.ms(180)).start();
        }
    }

    void unshift() {
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).animate().translationX(0).translationY(0).setDuration(Ui.ms(150)).start();
    }

    void style(int s) {
        if (s == style) return;
        style = s;
        signature = "";
    }

    ClusterView(Context c) { super(c); setWillNotDraw(false); setClipChildren(false); }

    void show(List<AppInfo> apps, List<Double> scores, final Listener l) {
        double max = 0;
        for (Double s : scores) max = Math.max(max, s);
        StringBuilder sig = new StringBuilder().append(style).append(columns).append(swipeKeys);
        float[] h = new float[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            h[i] = max == 0 ? 0.35f : (float) Math.sqrt(scores.get(i) / max);
            // Only bubbles change size with use; grid and list only care about order.
            sig.append(apps.get(i).key).append(style == BUBBLES ? Math.round(h[i] * 6) : 0).append(';');
        }
        // Leave the layout alone unless something visibly changed.
        if (sig.toString().equals(signature)) return;
        signature = sig.toString();

        removeAllViews();
        shownApps = new java.util.ArrayList<AppInfo>(apps);
        heat = h;
        radii = new float[apps.size()];
        colors = new int[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            final AppInfo a = apps.get(i);
            radii[i] = Ui.dp(getContext(), (31 + 22 * heat[i]) * Ui.iconScale); // bubbles follow the icon size setting
            colors[i] = a.color & 0xFFFFFF;
            LinearLayout box = new LinearLayout(getContext());
            box.setOrientation(style == LIST ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            box.setGravity(style == LIST ? Gravity.CENTER_VERTICAL : Gravity.CENTER_HORIZONTAL);
            ImageView icon = new ImageView(getContext());
            icon.setImageDrawable(new Dots.Icon(a));
            TextView label = Ui.named(Ui.text(getContext(), a.label, style == LIST ? 19 : 12, Ui.INK));
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setGravity(style == LIST ? Gravity.START : Gravity.CENTER);
            box.addView(icon);
            box.addView(label);
            box.setContentDescription(a.label);
            box.setOnClickListener(new OnClickListener() {
                public void onClick(View v) { l.open(a, v); }
            });
            box.setOnLongClickListener(new OnLongClickListener() {
                public boolean onLongClick(View v) { l.hold(a, v); return true; }
            });
            Ui.springy(box);
            final Runnable second = swipes == null ? null : swipes.up(a);
            if (second != null) box.setOnTouchListener(new Swiper(second));
            addView(box);
        }
        bloom();
        requestLayout();
        invalidate();
    }

    /** The icons swell in one after another, biggest first. */
    void bloom() {
        for (int i = 0; i < getChildCount(); i++) {
            View box = getChildAt(i);
            box.animate().cancel();
            box.setScaleX(0.4f);
            box.setScaleY(0.4f);
            box.setAlpha(0);
            box.animate().scaleX(1).scaleY(1).alpha(1).setStartDelay(i * 35L).setDuration(Ui.ms(420))
                    .setInterpolator(new OvershootInterpolator(1.4f)).start();
        }
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(h));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (style != BUBBLES) {
            rows(r - l, b - t);
            return;
        }
        // In a tight space show only the top apps, so each stays big enough to read and tap.
        int cell = Ui.dp(getContext(), 82);
        int fit = Math.min(radii.length, Math.max(3, (r - l) * (b - t) / (cell * cell)));
        spots = Pack.pack(Arrays.copyOf(radii, fit), r - l, b - t, Ui.dp(getContext(), 3), 1.15f);
        for (int i = 0; i < getChildCount(); i++) {
            LinearLayout box = (LinearLayout) getChildAt(i);
            box.setVisibility(i < fit ? VISIBLE : GONE);
            if (i >= fit) continue;
            float rad = spots[i][2];
            int d = Math.round(rad * 2);
            boolean label = rad >= Ui.dp(getContext(), 22);
            int icon = Math.round(rad * (label ? 1.3f : 1.6f));
            View img = box.getChildAt(0), txt = box.getChildAt(1);
            img.setLayoutParams(new LinearLayout.LayoutParams(icon, icon));
            txt.setVisibility(label ? VISIBLE : GONE);
            txt.setLayoutParams(new LinearLayout.LayoutParams(Math.round(rad * 1.7f), LayoutParams.WRAP_CONTENT));
            box.measure(MeasureSpec.makeMeasureSpec(d, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(d, MeasureSpec.EXACTLY));
            int x = Math.round(spots[i][0] - rad), y = Math.round(spots[i][1] - rad);
            box.layout(x, y, x + d, y + d);
        }
    }

    /** Grid: four across, evenly spaced. List: one per line with a large name. Both sit at the bottom, near the thumb. */
    private void rows(int width, int height) {
        int columns = style == LIST ? 1 : this.columns;
        int rowHeight = Ui.dp(getContext(), style == LIST ? Ui.by(44, 50, 56) : Ui.by(72, 82, 92)) + Math.round(Ui.dp(getContext(), 40) * (Ui.iconScale - 1));
        int fit = Math.min(getChildCount(), Math.max(1, height / rowHeight) * columns);
        int used = (fit + columns - 1) / columns * rowHeight;
        int side = Ui.dp(getContext(), style == LIST ? 14 : 4);
        int cell = (width - 2 * side) / columns;
        int icon = Math.min(cell - Ui.dp(getContext(), 8), Ui.icon(getContext(), style == LIST ? Ui.by(32, 38, 42) : Ui.by(48, 54, 58)));
        for (int i = 0; i < getChildCount(); i++) {
            LinearLayout box = (LinearLayout) getChildAt(i);
            box.setVisibility(i < fit ? VISIBLE : GONE);
            if (i >= fit) continue;
            View img = box.getChildAt(0), txt = box.getChildAt(1);
            img.setLayoutParams(new LinearLayout.LayoutParams(icon, icon));
            txt.setVisibility(VISIBLE);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(style == LIST ? cell - icon - Ui.dp(getContext(), 18)
                    : cell - Ui.dp(getContext(), 6), LayoutParams.WRAP_CONTENT);
            if (style == LIST) tp.leftMargin = Ui.dp(getContext(), 18);
            else tp.topMargin = Ui.dp(getContext(), Ui.by(3, 5, 6));
            txt.setLayoutParams(tp);
            box.measure(MeasureSpec.makeMeasureSpec(cell, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(rowHeight, MeasureSpec.EXACTLY));
            int x = side + (i % columns) * cell, y = height - used + (i / columns) * rowHeight;
            box.layout(x, y, x + cell, y + rowHeight);
        }
    }

    @Override protected void onDraw(Canvas c) {
        if (spots == null || style != BUBBLES || !glow) return;
        for (int i = 0; i < spots.length && i < colors.length; i++) {
            float r = spots[i][2] * 1.25f;
            if (r <= 0) continue;
            int a = 0x22 + Math.round(0x55 * heat[i]);
            paint.setShader(new RadialGradient(spots[i][0], spots[i][1], r,
                    new int[] {(a << 24) | colors[i], (a / 2 << 24) | colors[i], colors[i]},
                    new float[] {0, 0.65f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(spots[i][0], spots[i][1], r, paint);
        }
    }
}
