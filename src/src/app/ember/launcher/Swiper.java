package app.ember.launcher;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Lets an icon claim an upward swipe for its second app, while sideways swipes still turn the page. */
final class Swiper implements View.OnTouchListener {
    private final Runnable up;
    private float x, y;
    private boolean done;

    Swiper(Runnable onUp) { up = onUp; }

    @Override public boolean onTouch(View v, MotionEvent e) {
        float dx = e.getRawX() - x, dy = e.getRawY() - y;
        int slop = ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x = e.getRawX();
                y = e.getRawY();
                done = false;
                v.getParent().requestDisallowInterceptTouchEvent(true);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (!done && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) {
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                } else if (!done && dy < -Ui.dp(v.getContext(), 36) && -dy > Math.abs(dx)) {
                    done = true;
                    v.cancelLongPress();
                    v.setPressed(false);
                    up.run();
                } else if (Math.abs(dy) > slop) {
                    v.cancelLongPress();
                }
                return done;
            case MotionEvent.ACTION_UP:
                if (done) v.setPressed(false);
                return done; // swallow the tap that would have opened the first app
            default:
                return done;
        }
    }
}
