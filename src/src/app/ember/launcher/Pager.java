package app.ember.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.OverScroller;

/** Side-by-side pages, plus swipe up, swipe down and long press on empty space. */
final class Pager extends ViewGroup {
    interface Listener {
        void swipeUp();
        void swipeDown();
        void longPressEmpty();
        void doubleTap();
        void page(int p);
        void scrolled(float position);
    }

    private final OverScroller scroller;
    private final int slop;
    private float downX, downY, lastX;
    private int mode; // 0 undecided, 1 paging, 2 vertical, 3 done
    private VelocityTracker velocity;
    int page;           // the leftmost one on screen
    int span = 1;       // how many are side by side: two on an unfolded phone
    int pressed;        // the page under the last touch
    private long lastTap;
    private float lastTapX, lastTapY;
    Listener listener;
    private final Runnable longPress = new Runnable() {
        public void run() {
            if (mode == 0) { mode = 3; listener.longPressEmpty(); }
        }
    };

    Pager(Context c) {
        super(c);
        scroller = new OverScroller(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    /** A screen the current profile leaves out is GONE: it takes no room and the swipe passes over it. */
    private boolean off(int i) { return i >= 0 && i < getChildCount() && getChildAt(i).getVisibility() == GONE; }

    /** How many screens are on show. */
    private int count() {
        int n = 0;
        for (int i = 0; i < getChildCount(); i++) if (!off(i)) n++;
        return n;
    }

    /** How many on-show screens come before this one. */
    int vis(int i) {
        int n = 0;
        for (int k = 0; k < i && k < getChildCount(); k++) if (!off(k)) n++;
        return n;
    }

    /** The screen that is the n-th one on show. */
    private int childOf(int n) {
        n = Math.max(0, n);
        int seen = 0;
        for (int k = 0; k < getChildCount(); k++) {
            if (off(k)) continue;
            if (seen == n) return k;
            seen++;
        }
        return Math.max(0, getChildCount() - 1);
    }

    /** The nearest screen on show from p, looking the way given (1 on, -1 back), then the other way. */
    private int snap(int p, int dir) {
        p = Math.max(0, Math.min(getChildCount() - 1, p));
        for (int k = p; k >= 0 && k < getChildCount(); k += dir) if (!off(k)) return k;
        for (int k = p; k >= 0 && k < getChildCount(); k -= dir) if (!off(k)) return k;
        return 0;
    }

    /** The next screen on show either side of this one. */
    int neighbour(int from, int dir) { return snap(from + dir, dir); }

    private int shown() { return Math.max(1, Math.min(span, count())); }

    /** The furthest the pages can be turned. */
    int last() { return childOf(Math.max(0, count() - shown())); }

    /** How many places the page dots stand for, and which one this page is. */
    int stops() { return Math.max(1, count() - shown() + 1); }

    int stopOf(int p) { return vis(p); }

    /** Called after screens are shown or left out. */
    void refreshScreens() {
        if (off(page)) page = snap(page, 1);
        requestLayout();
        if (listener != null) listener.page(page);
    }

    private int wide() { return getWidth() / Math.max(1, span); }

    /** Which page is at this distance from the left edge. */
    int indexAt(float x) {
        if (wide() == 0) return page;
        return childOf(Math.max(0, Math.min(count() - 1, (int) ((x + getScrollX()) / wide()))));
    }

    boolean visible(int p) { return !off(p) && vis(p) >= vis(page) && vis(p) < vis(page) + shown(); }

    void go(int p, boolean animate) {
        int want = Math.max(0, Math.min(getChildCount() - 1, p));
        pressed = want; // asked for by name, so that's the one meant
        int target = snap(Math.max(0, Math.min(last(), p)), p >= page ? 1 : -1);
        if (target > last()) target = last();
        if (target != page) { page = target; listener.page(page); Ui.tick(this, 0); }
        int x = vis(page) * wide();
        if (animate) scroller.startScroll(getScrollX(), 0, x - getScrollX(), 0, 280);
        else { scroller.forceFinished(true); scrollTo(x, 0); }
        invalidate();
    }

    @Override public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            postInvalidateOnAnimation();
        }
    }

    /** Pages fade and sink a little as they leave, and the sky drifts behind them. */
    @Override protected void onScrollChanged(int l, int t, int oldl, int oldt) {
        super.onScrollChanged(l, t, oldl, oldt);
        int w = wide();
        if (w == 0) return;
        float position = l / (float) w;
        int fx = span > 1 || Ui.reduce ? 0 : Ui.pageFx;
        for (int i = 0; i < getChildCount(); i++) {
            if (off(i)) continue;
            int v = vis(i);
            float away = Math.min(1, Math.max(0, Math.max(position - v, v - (position + shown() - 1))));
            View p = getChildAt(i);
            effect(p, fx, v - position, away, w);
        }
        if (listener != null) listener.scrolled(position);
    }

    /** One page's look while it slides: d is how many pages it is from the middle, negative on the left. */
    private void effect(View p, int fx, float d, float away, int w) {
        float a = Math.min(1, Math.abs(d));
        p.setCameraDistance(getResources().getDisplayMetrics().density * 9000);
        p.setPivotX(w / 2f);
        p.setPivotY(p.getHeight() / 2f);
        p.setTranslationX(0);
        p.setRotationY(0);
        p.setRotationX(0);
        float alpha = 1 - 0.7f * away, scale = 1 - 0.08f * away;
        if (fx == 1) { // a cube
            p.setPivotX(d < 0 ? w : 0);
            p.setRotationY(-70 * Math.max(-1, Math.min(1, d)));
            alpha = 1 - 0.5f * a;
            scale = 1;
        } else if (fx == 2) { // pages sink behind the one coming in
            if (d > 0 && d < 1) { alpha = 1 - d; p.setTranslationX(-d * w); scale = 0.78f + 0.22f * (1 - d); }
            else { alpha = 1; scale = 1; }
        } else if (fx == 3) { // tilt like a card
            p.setRotationY(-28 * Math.max(-1, Math.min(1, d)));
            alpha = 1 - 0.6f * a;
            scale = 1 - 0.1f * a;
        } else if (fx == 4) { // zoom
            alpha = 1 - a;
            scale = 1 - 0.35f * a;
        } else if (fx == 5) { // flip
            p.setRotationX(40 * Math.max(-1, Math.min(1, d)));
            alpha = 1 - 0.8f * a;
            scale = 1 - 0.15f * a;
        } else if (fx == 6) { // plain slide
            alpha = 1;
            scale = 1;
        }
        p.setAlpha(Math.max(0, alpha));
        p.setScaleX(scale);
        p.setScaleY(scale);
    }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w), height = MeasureSpec.getSize(h);
        setMeasuredDimension(width, height);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width / Math.max(1, span), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = (r - l) / Math.max(1, span), v = 0;
        for (int i = 0; i < getChildCount(); i++) {
            if (off(i)) continue;
            getChildAt(i).layout(v * w, 0, (v + 1) * w, b - t);
            v++;
        }
        if (off(page)) page = snap(page, 1);
        if (page > last()) {
            page = last();
            listener.page(page);
        }
        if (changed) scrollTo(vis(page) * w, 0);
    }

    private boolean canScrollUnder(float x, float y, int dir) {
        int i = indexAt(x);
        return scrolls(getChildAt(i), x + getScrollX() - vis(i) * wide(), y, dir);
    }

    /** Whether anything under the finger, at any depth, can still scroll that way. */
    private static boolean scrolls(View v, float x, float y, int dir) {
        if (v == null || v.getVisibility() != VISIBLE) return false;
        if (v.canScrollVertically(dir)) return true;
        if (!(v instanceof ViewGroup)) return false;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            float cx = x + g.getScrollX() - c.getLeft(), cy = y + g.getScrollY() - c.getTop();
            if (cx >= 0 && cy >= 0 && cx < c.getWidth() && cy < c.getHeight() && scrolls(c, cx, cy, dir)) return true;
        }
        return false;
    }

    private void start(MotionEvent e) {
        downX = lastX = e.getX();
        downY = e.getY();
        pressed = indexAt(downX);
        mode = 0;
        if (velocity != null) velocity.recycle();
        velocity = VelocityTracker.obtain();
    }

    private void decide(MotionEvent e) {
        float dx = e.getX() - downX, dy = e.getY() - downY;
        if (mode != 0 || Math.hypot(dx, dy) < slop * 1.5f) return;
        removeCallbacks(longPress);
        if (Math.abs(dx) > Math.abs(dy)) mode = 1;
        else mode = canScrollUnder(downX, downY, dy < 0 ? 1 : -1) ? 3 : 2;
        lastX = e.getX();
    }

    /** Set from Settings: swiping past either end comes round to the other. */
    boolean wrap;
    private boolean wrapping;

    private boolean wrapOn() { return wrap && count() - shown() >= 1; }

    /** Slides off one end and in from the other. dir 1 goes from the last screen to the first, -1 the other way. */
    void wrapAround(final int dir) {
        if (wrapping || !wrapOn() || getWidth() == 0) return;
        final int target = dir > 0 ? childOf(0) : last();
        wrapping = true;
        scroller.forceFinished(true);
        final float shift = dir * wide() * 0.12f;
        animate().alpha(0).translationX(-shift).setDuration(Ui.ms(110)).withEndAction(new Runnable() {
            public void run() {
                go(target, false);
                setTranslationX(shift);
                animate().alpha(1).translationX(0).setDuration(Ui.ms(220)).withEndAction(new Runnable() {
                    public void run() { wrapping = false; }
                }).start();
            }
        }).start();
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (wrapping) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) start(e);
        velocity.addMovement(e);
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) decide(e);
        return mode == 1 || mode == 2;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (wrapping) return true;
        if (action == MotionEvent.ACTION_DOWN) {
            // Only reached here directly when no child took the touch.
            postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
            return true;
        }
        if (velocity == null) return true;
        velocity.addMovement(e);
        if (action == MotionEvent.ACTION_MOVE) {
            decide(e);
            if (mode == 1) {
                int max = Math.max(0, count() - shown()) * wide(), cur = getScrollX(), lim = wrapOn() ? wide() / 4 : 0;
                float d = lastX - e.getX();
                if (lim > 0 && ((cur <= 0 && d < 0) || (cur >= max && d > 0))) d *= 0.45f; // the end gives a little, like a rubber band
                scrollTo(Math.max(-lim, Math.min(max + lim, cur + Math.round(d))), 0);
                lastX = e.getX();
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            removeCallbacks(longPress);
            velocity.computeCurrentVelocity(1000);
            float dx = e.getX() - downX, dy = e.getY() - downY;
            if (mode == 0 && action == MotionEvent.ACTION_UP) {
                long now = android.os.SystemClock.uptimeMillis();
                if (now - lastTap < ViewConfiguration.getDoubleTapTimeout()
                        && Math.hypot(e.getX() - lastTapX, e.getY() - lastTapY) < Ui.dp(getContext(), 48)) {
                    lastTap = 0;
                    listener.doubleTap();
                } else {
                    lastTap = now;
                    lastTapX = e.getX();
                    lastTapY = e.getY();
                }
            }
            if (mode == 1) {
                float vx = velocity.getXVelocity();
                int top = Math.max(0, count() - shown()) * wide(), at = getScrollX();
                int over = at > top ? at - top : at < 0 ? -at : 0;
                boolean flung = Math.abs(vx) > Ui.dp(getContext(), 400) && over > wide() * 0.03f;
                if (wrapOn() && over > 0 && (over > wide() * 0.12f || flung)) {
                    wrapAround(at > top ? 1 : -1);
                    mode = 3;
                    return true;
                }
                int p = Math.abs(vx) > Ui.dp(getContext(), 400) ? neighbour(page, vx < 0 ? 1 : -1)
                        : childOf(Math.round(getScrollX() / (float) Math.max(1, wide())));
                go(p, true);
            } else if (mode == 2 && action == MotionEvent.ACTION_UP && Math.abs(dy) > Ui.dp(getContext(), 56)
                    && Math.abs(dy) > Math.abs(dx)) {
                if (dy < 0) listener.swipeUp(); else listener.swipeDown();
            }
            mode = 3;
        }
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(longPress);
        super.onDetachedFromWindow();
    }
}
