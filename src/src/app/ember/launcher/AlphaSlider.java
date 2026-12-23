package app.ember.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** The alphabet down the side. Slide on it: the letters swell away from your thumb and the list jumps. */
final class AlphaSlider extends View {
    interface Listener {
        void letter(String letter, int position);
        void done();
    }

    static final int STRIP = 34; // dp: the part that answers to touch; the rest is room for the bubble
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<String> letters = new ArrayList<String>();
    private final List<Integer> positions = new ArrayList<Integer>();
    Listener listener;
    private float finger = -1;
    int current = -1;
    boolean left = true;

    AlphaSlider(Context c) {
        super(c);
        paint.setTextAlign(Paint.Align.CENTER);
        setContentDescription("Alphabet");
    }

    void clear() {
        letters.clear();
        positions.clear();
        current = -1;
        invalidate();
    }

    void add(String letter, int position) {
        letters.add(letter);
        positions.add(position);
        invalidate();
    }

    int count() { return letters.size(); }

    private float top() { return Ui.dp(getContext(), 8); }

    /** Height given to each letter; a short alphabet stays bunched in the middle of the strip. */
    private float step() {
        return Math.min(Ui.dp(getContext(), 26), (getHeight() - 2 * top()) / Math.max(1, letters.size()));
    }

    private float first() { return (getHeight() - step() * letters.size()) / 2; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (letters.isEmpty()) return false;
        int action = e.getActionMasked();
        // Touches beside the letters belong to the apps underneath.
        if (action == MotionEvent.ACTION_DOWN && (left ? e.getX() > Ui.dp(getContext(), STRIP)
                : e.getX() < getWidth() - Ui.dp(getContext(), STRIP))) return false;
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            finger = -1;
            current = -1;
            if (listener != null) listener.done();
        } else {
            getParent().requestDisallowInterceptTouchEvent(true); // or the drawer takes it as a swipe to close
            finger = e.getY();
            int i = Math.max(0, Math.min(letters.size() - 1, (int) ((finger - first()) / step())));
            if (i != current) {
                current = i;
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (listener != null) listener.letter(letters.get(i), positions.get(i));
            }
        }
        invalidate();
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, step = step(), half = Ui.dp(getContext(), STRIP) / 2f;
        float x = left ? half : getWidth() - half, in = left ? 1 : -1; // "in" points towards the apps
        for (int i = 0; i < letters.size(); i++) {
            float y = first() + step * (i + 0.5f);
            float near = finger < 0 ? 0 : (float) Math.exp(-Math.pow((y - finger) / (step * 2.2f), 2));
            paint.setTextSize(Math.min(12 * d, step * 0.85f) * (1 + near));
            paint.setColor(i == current ? Ui.ACCENT : near > 0.2f ? Ui.INK : Ui.DIM);
            paint.setFakeBoldText(i == current);
            c.drawText(letters.get(i), x + in * near * 42 * d, y + paint.getTextSize() * 0.36f, paint);
        }
        if (current < 0) return;
        float bx = x + in * 100 * d, by = Math.max(34 * d, Math.min(getHeight() - 34 * d, finger));
        paint.setFakeBoldText(true);
        paint.setColor(Ui.ACCENT);
        c.drawCircle(bx, by, 32 * d, paint);
        paint.setColor(0xFF1C1830);
        paint.setTextSize(30 * d);
        c.drawText(letters.get(current), bx, by + 11 * d, paint);
    }
}
