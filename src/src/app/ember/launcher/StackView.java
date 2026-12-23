package app.ember.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

import java.util.List;

/** Several widgets in one slot. Swipe up or down to turn through them, and round again. */
final class StackView extends FrameLayout {
    private final List<View> pages;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int slop;
    private int index;
    private float downX, downY;
    private boolean drag;
    private VelocityTracker velocity;

    StackView(Context c, List<View> views) {
        super(c);
        pages = views;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setWillNotDraw(false);
        for (View v : pages) addView(v, new LayoutParams(-1, -1));
        show();
        setContentDescription("Widget stack of " + pages.size() + ". Swipe up or down for the next.");
    }

    int count() { return pages.size(); }

    private void show() {
        for (int i = 0; i < pages.size(); i++) {
            View v = pages.get(i);
            v.animate().cancel();
            v.setTranslationY(0);
            v.setAlpha(1);
            v.setScaleX(1);
            v.setScaleY(1);
            v.setVisibility(i == index ? VISIBLE : GONE);
        }
        invalidate();
    }

    private int other(int dir) { return ((index + dir) % pages.size() + pages.size()) % pages.size(); }

    /** The page the finger is dragging in: below when swiping up, above when swiping down. */
    private void follow(float dy) {
        if (pages.size() < 2) return;
        float h = Math.max(1, getHeight());
        float t = Math.max(-h, Math.min(h, dy));
        int dir = t < 0 ? 1 : -1;
        View now = pages.get(index), next = pages.get(other(dir));
        for (int i = 0; i < pages.size(); i++) if (i != index && i != other(dir)) pages.get(i).setVisibility(GONE);
        next.setVisibility(VISIBLE);
        float k = Math.abs(t) / h;
        now.setTranslationY(t * 0.6f);
        now.setAlpha(1 - k);
        now.setScaleX(1 - 0.06f * k);
        now.setScaleY(1 - 0.06f * k);
        next.setTranslationY(t + (dir > 0 ? h : -h));
        next.setAlpha(Math.min(1, 0.3f + k));
    }

    private void settle(float dy, float vy) {
        float h = Math.max(1, getHeight());
        boolean commit = pages.size() > 1 && (Math.abs(dy) > h * 0.25f || Math.abs(vy) > Ui.dp(getContext(), 700));
        int dir = (Math.abs(vy) > Ui.dp(getContext(), 700) ? vy : dy) < 0 ? 1 : -1;
        final View now = pages.get(index), next = pages.get(other(dir));
        final int go = other(dir);
        long ms = Ui.ms(220);
        if (!commit) {
            now.animate().translationY(0).alpha(1).scaleX(1).scaleY(1).setDuration(ms).start();
            next.animate().translationY(dir > 0 ? h : -h).alpha(0).setDuration(ms).withEndAction(new Runnable() {
                public void run() { show(); }
            }).start();
            return;
        }
        Ui.tick(this, 0);
        now.animate().translationY(dir > 0 ? -h * 0.6f : h * 0.6f).alpha(0).setDuration(ms).setInterpolator(new DecelerateInterpolator()).start();
        next.animate().translationY(0).alpha(1).setDuration(ms).setInterpolator(new DecelerateInterpolator()).withEndAction(new Runnable() {
            public void run() {
                index = go;
                show();
            }
        }).start();
    }

    @Override public boolean canScrollVertically(int direction) { return pages.size() > 1; }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                drag = false;
                if (velocity != null) velocity.recycle();
                velocity = VelocityTracker.obtain();
                velocity.addMovement(e);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (velocity != null) velocity.addMovement(e);
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (pages.size() > 1 && !drag && Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx) * 1.2f) {
                    drag = true;
                    return true;
                }
                return drag;
            default:
                return false;
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (velocity != null) velocity.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: // nothing inside took the touch, so this view follows it from here
                downX = e.getX();
                downY = e.getY();
                drag = false;
                if (velocity != null) velocity.recycle();
                velocity = VelocityTracker.obtain();
                velocity.addMovement(e);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!drag && pages.size() > 1 && Math.abs(e.getY() - downY) > slop
                        && Math.abs(e.getY() - downY) > Math.abs(e.getX() - downX) * 1.2f) drag = true;
                if (drag) follow(e.getY() - downY);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (drag) {
                    float vy = 0;
                    if (velocity != null) {
                        velocity.computeCurrentVelocity(1000);
                        vy = velocity.getYVelocity();
                    }
                    settle(e.getY() - downY, vy);
                }
                drag = false;
                return true;
            default:
                return drag;
        }
    }

    @Override protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        int n = pages.size();
        if (n < 2) return;
        float d = getResources().getDisplayMetrics().density;
        float x = getWidth() - 8 * d, step = 9 * d, top = getHeight() / 2f - step * (n - 1) / 2f;
        for (int i = 0; i < n; i++) {
            paint.setColor(i == index ? Ui.INK : 0x66FFFFFF);
            c.drawCircle(x, top + i * step, (i == index ? 3 : 2.2f) * d, paint);
        }
    }
}
