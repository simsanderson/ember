package app.ember.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Holds one widget. Hold to lift it, drag to move, pull the corner to resize. */
final class WidgetFrame extends FrameLayout {
    interface Host {
        void lifted(WidgetFrame f);
        void changed(WidgetFrame f);   // order or size settled
        void action(WidgetFrame f, String what);
    }

    final int id;
    int wantCol = -1, wantRow = -1; // the cell under the finger while dragging; the widget itself may sit elsewhere
    int height, cols, col, row; // height in dp; position and width on the four-column grid
    final boolean editable;
    private final Host host;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private LinearLayout tools;
    boolean editing;
    private int mode; // 0 idle, 1 drag, 2 resize
    private float downX, downY, rawX, rawY, startRawX, startRawY;
    private int startLeft, startTop, startScroll, startHeight, startWidth;

    private final Runnable hold = new Runnable() {
        public void run() {
            cancelContent();
            edit(true);
            performHapticFeedback(0);
            begin(1);
        }
    };

    WidgetFrame(Context c, int id, int height, int cols, boolean editable, View content, Host host) {
        super(c);
        this.id = id;
        this.height = height;
        this.cols = cols;
        this.editable = editable;
        this.host = host;
        setClipChildren(false);
        setWillNotDraw(false);
        addView(content, new LayoutParams(-1, -1));
    }

    void edit(boolean on) {
        if (on == editing) return;
        editing = on;
        if (on) {
            host.lifted(this);
            tools = new LinearLayout(getContext());
            tools.setGravity(Gravity.END);
            tool("\u21C4", "page", "Move to other page");
            tool("\u25F7", "when", "When to show");
            if (editable) tool("\u270E", "edit", "Edit");
            if (editable) tool("\u25D0", "style", "Corners and see-through");
            tool("\u2715", "remove", "Remove");
            tool("\u2713", "done", "Done");
            addView(tools, new LayoutParams(-1, -2, Gravity.TOP));
            wiggle(true);
        } else {
            wiggle(false);
            removeView(tools);
            tools = null;
            if (mode != 0) { // interrupted mid-drag: put it down where it is
                mode = 0;
                setTranslationX(0);
                setTranslationY(0);
                setScaleX(1);
                setScaleY(1);
                setTranslationZ(0);
                if (getParent() != null) ((Shelf) getParent()).dragEnd();
                host.changed(this);
            }
        }
        invalidate();
    }

    private android.animation.ObjectAnimator wobble;

    /** A slight tremble while a widget is being arranged, like icons on a phone you are rearranging. */
    private void wiggle(boolean on) {
        if (wobble != null) { wobble.cancel(); wobble = null; }
        setRotation(0);
        if (!on || Ui.reduce || !Ui.arrive) return;
        setRotation(-0.6f);
        wobble = android.animation.ObjectAnimator.ofFloat(this, "rotation", -0.6f, 0.6f);
        wobble.setDuration(130);
        wobble.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        wobble.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        wobble.start();
    }

    private void tool(String glyph, final String what, String label) {
        TextView t = Ui.text(getContext(), glyph, 15, Ui.INK);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(getContext(), 0xF01C1830, 18));
        t.setContentDescription(label);
        t.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { host.action(WidgetFrame.this, what); }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(getContext(), 34), 1);
        p.setMargins(Ui.dp(getContext(), 2), Ui.dp(getContext(), 4), Ui.dp(getContext(), 2), 0);
        tools.addView(t, p);
    }

    @Override protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (!editing) return;
        float d = getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * d);
        paint.setColor(Ui.ACCENT);
        c.drawRoundRect(new RectF(d, d, getWidth() - d, getHeight() - d), 24 * d, 24 * d, paint);
        paint.setStyle(Paint.Style.FILL);
        c.drawCircle(getWidth() - 16 * d, getHeight() - 16 * d, 11 * d, paint);
        paint.setColor(0xFF1C1830);
        paint.setStrokeWidth(2 * d);
        for (int i = 0; i < 2; i++) {
            float o = (12 + i * 5) * d;
            c.drawLine(getWidth() - o - 4 * d, getHeight() - 11 * d, getWidth() - 11 * d, getHeight() - o - 4 * d, paint);
        }
    }

    private ScrollView scroller() {
        for (ViewParent p = getParent(); p != null; p = p.getParent()) if (p instanceof ScrollView) return (ScrollView) p;
        return null;
    }

    private void begin(int what) {
        mode = what;
        wantCol = col;
        wantRow = row;
        wiggle(false);
        Ui.tick(this, 1);
        getParent().requestDisallowInterceptTouchEvent(true);
        startRawX = rawX;
        startRawY = rawY;
        startLeft = getLeft();
        startTop = getTop();
        ScrollView s = scroller();
        startScroll = s == null ? 0 : s.getScrollY();
        startHeight = height;
        startWidth = getWidth();
        if (what == 1) animate().scaleX(1.03f).scaleY(1.03f).setDuration(Ui.ms(120)).start();
        ((Shelf) getParent()).dragStart(this);
        setTranslationZ(Ui.dp(getContext(), 8));
    }

    /** Keeps a lifted widget under the finger while the others shuffle around it. */
    void follow() {
        if (mode != 1) return;
        ScrollView s = scroller();
        int scrolled = s == null ? 0 : s.getScrollY() - startScroll;
        setTranslationX(rawX - startRawX - (getLeft() - startLeft));
        setTranslationY(rawY - startRawY - (getTop() - startTop) + scrolled);
    }

    private void drag() {
        ScrollView s = scroller();
        if (s != null) {
            int[] at = new int[2];
            s.getLocationOnScreen(at);
            int edge = Ui.dp(getContext(), 56), step = Ui.dp(getContext(), 10);
            if (rawY > at[1] + s.getHeight() - edge) s.scrollBy(0, step);
            else if (rawY < at[1] + edge) s.scrollBy(0, -step);
        }
        Shelf shelf = (Shelf) getParent();
        float d = getResources().getDisplayMetrics().density;
        int across = shelf.cell() + Math.round(Shelf.GAP_DP * d);
        float left = startLeft + rawX - startRawX;
        float top = startTop + rawY - startRawY + (s == null ? 0 : s.getScrollY() - startScroll);
        int toCol = Math.max(0, Math.min(Grid.COLUMNS - cols, Math.round((left - shelf.getPaddingLeft()) / across)));
        int toRow = Math.max(0, Math.round((top - shelf.getPaddingTop()) / (Shelf.ROW_DP * d)));
        if (toCol != wantCol || toRow != wantRow) { // only when the finger enters a different cell
            wantCol = toCol;
            wantRow = toRow;
            col = toCol;
            row = toRow;
            shelf.preview();
        }
        follow();
    }

    private void resize() {
        Shelf shelf = (Shelf) getParent();
        float d = getResources().getDisplayMetrics().density;
        height = Math.max(60, Math.min(560, startHeight + Math.round((rawY - startRawY) / d)));
        int gap = Math.round(Shelf.GAP_DP * d);
        cols = Math.max(1, Math.min(Grid.COLUMNS, Math.round((startWidth + rawX - startRawX + gap) / (shelf.cell() + gap))));
        col = Math.min(col, Grid.COLUMNS - cols);
        shelf.preview();
        requestLayout();
    }

    private boolean onTools(float y) { return editing && y < Ui.dp(getContext(), 42); }

    private void track(MotionEvent e) {
        rawX = e.getRawX();
        rawY = e.getRawY();
    }

    private boolean moved(MotionEvent e) {
        return Math.hypot(e.getX() - downX, e.getY() - downY) > ViewConfiguration.get(getContext()).getScaledTouchSlop();
    }

    /**
     * Everything is decided here rather than in onInterceptTouchEvent: a widget with a scrolling list
     * can switch interception off, which used to leave it stuck mid-drag.
     */
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        track(e);
        float d = getResources().getDisplayMetrics().density;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                removeCallbacks(hold);
                if (editing) {
                    if (onTools(downY)) return super.dispatchTouchEvent(e);
                    begin(downX > getWidth() - 48 * d && downY > getHeight() - 48 * d ? 2 : 1);
                    return true;
                }
                postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                super.dispatchTouchEvent(e);
                return true; // keep receiving the gesture even if the widget ignores it
            case MotionEvent.ACTION_MOVE:
                if (mode == 1) drag();
                else if (mode == 2) resize();
                else {
                    if (moved(e)) removeCallbacks(hold);
                    super.dispatchTouchEvent(e);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);
                if (mode != 0) drop();
                else super.dispatchTouchEvent(e);
                return true;
            default:
                return mode != 0 || super.dispatchTouchEvent(e);
        }
    }

    private void drop() {
        mode = 0;
        setTranslationZ(0);
        ((Shelf) getParent()).dragEnd();
        Ui.tick(this, 0);
        animate().translationX(0).translationY(0).scaleX(1).scaleY(1).setDuration(Ui.ms(300))
                .setInterpolator(new android.view.animation.OvershootInterpolator(2.2f)).withEndAction(new Runnable() {
            public void run() { if (editing) wiggle(true); }
        }).start();
        ((Shelf) getParent()).tidy();
        host.changed(this);
    }

    /** Tells the widget its touch is over, so lifting it never also taps or scrolls it. */
    private void cancelContent() {
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0, 0, 0);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(hold);
        super.onDetachedFromWindow();
    }
}
