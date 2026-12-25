package app.ember.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/** A free grid for widgets: four columns across, small rows down. Put them anywhere. */
final class Shelf extends ViewGroup {
    static final int ROW_DP = 20, GAP_DP = 8;

    final List<WidgetFrame> order = new ArrayList<WidgetFrame>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private WidgetFrame dragged;
    private final List<int[]> before = new ArrayList<int[]>(); // rows as they were when the drag began

    Shelf(Context c) {
        super(c);
        setClipChildren(false);
        setClipToPadding(false);
        setWillNotDraw(false);
    }

    void clear() {
        dragged = null;
        order.clear();
        removeAllViews();
    }

    void add(WidgetFrame f) {
        order.add(f);
        addView(f);
    }

    static int rows(int heightDp) { return (heightDp + GAP_DP + ROW_DP - 1) / ROW_DP; }

    int cell() {
        int inner = getWidth() - getPaddingLeft() - getPaddingRight();
        return (inner - (Grid.COLUMNS - 1) * Ui.dp(getContext(), GAP_DP)) / Grid.COLUMNS;
    }

    /** Resolves overlaps and writes the result back to the frames. */
    void settle(WidgetFrame fixed) {
        List<Grid.Box> boxes = new ArrayList<Grid.Box>();
        List<WidgetFrame> shown = new ArrayList<WidgetFrame>();
        Grid.Box keep = null;
        for (WidgetFrame f : order) {
            if (f.getVisibility() == GONE) continue;
            Grid.Box b = new Grid.Box(f.col, f.row, f.cols, rows(f.height));
            if (f == fixed) keep = b;
            boxes.add(b);
            shown.add(f);
        }
        Grid.settle(boxes, keep);
        for (int i = 0; i < shown.size(); i++) shown.get(i).row = boxes.get(i).row;
        requestLayout();
        invalidate();
    }

    /** How many rows are in view on a widget screen, so nothing can be pushed below the page. Unlimited on home. */
    private int limitRows() {
        if (fit > 0 || !(getParent() instanceof android.widget.ScrollView) || ((View) getParent()).getHeight() <= 0) return Integer.MAX_VALUE;
        int room = ((View) getParent()).getHeight() - getPaddingTop() - Ui.dp(getContext(), GAP_DP);
        return Math.max(1, room / Ui.dp(getContext(), ROW_DP));
    }

    private boolean overflows() {
        int limit = limitRows();
        if (limit == Integer.MAX_VALUE) return false;
        for (WidgetFrame f : order) if (f.getVisibility() != GONE && Math.max(0, f.row) + rows(f.height) > limit) return true;
        return false;
    }

    private boolean tidying;
    private int tidyTries;
    /** Called when something was saved: what to remember after widgets were pulled back into view. */
    Runnable tidied;

    /** Widgets that reach below the page come back up into it, and one too tall for the page is cut down to fit. */
    void tidy() {
        int limit = limitRows();
        if (limit == Integer.MAX_VALUE) return;
        for (int pass = 0; pass < 4 && overflows(); pass++) {
            for (WidgetFrame f : order) {
                if (f.getVisibility() == GONE) continue;
                int need = rows(f.height);
                if (need > limit) f.height = Math.max(60, limit * ROW_DP - GAP_DP);
                if (Math.max(0, f.row) + rows(f.height) > limit) f.row = Math.max(0, limit - rows(f.height));
            }
            settle(null);
        }
        requestLayout();
    }

    private int lastCol, lastRow, lastCols, lastHeight; // where the lifted one last fitted

    void dragStart(WidgetFrame f) {
        tidyTries = 0;
        lastCol = f.col;
        lastRow = f.row;
        lastCols = f.cols;
        lastHeight = f.height;
        dragged = f;
        before.clear();
        for (WidgetFrame w : order) before.add(new int[] {w.row, w.col});
        requestLayout();
    }

    /** Puts the others back where they were, then makes room around the dragged one. */
    void preview() {
        for (int i = 0; i < order.size(); i++) {
            if (order.get(i) != dragged) { order.get(i).row = before.get(i)[0]; order.get(i).col = before.get(i)[1]; }
        }
        if (dragged != null) { // the dragged one gives way to what it lands on, so nothing else is shoved about
            List<Grid.Box> others = new ArrayList<Grid.Box>();
            for (WidgetFrame f : order) {
                if (f != dragged && f.getVisibility() != GONE) others.add(new Grid.Box(f.col, f.row, f.cols, rows(f.height)));
            }
            Grid.Box mine = new Grid.Box(dragged.col, dragged.row, dragged.cols, rows(dragged.height));
            int[] start = before.get(order.indexOf(dragged));
            int traded = Grid.swap(others, mine, start[1], start[0], Grid.COLUMNS);
            if (traded >= 0) { // dropped on one other widget: they trade places
                WidgetFrame other = null;
                int n = 0;
                for (WidgetFrame f : order) {
                    if (f == dragged || f.getVisibility() == GONE) continue;
                    if (n++ == traded) other = f;
                }
                if (other != null) {
                    other.col = others.get(traded).col;
                    other.row = others.get(traded).row;
                }
            } else {
                Grid.yield(others, mine, start[0]);
                dragged.row = mine.row;
            }
        }
        settle(dragged);
        if (dragged != null && overflows()) { // that would push something below the page: stay where it last fitted
            for (int i = 0; i < order.size(); i++) if (order.get(i) != dragged) order.get(i).row = before.get(i)[0];
            dragged.col = lastCol;
            dragged.row = lastRow;
            dragged.cols = lastCols;
            dragged.height = lastHeight;
            settle(dragged);
        } else if (dragged != null) {
            lastCol = dragged.col;
            lastRow = dragged.row;
            lastCols = dragged.cols;
            lastHeight = dragged.height;
        }
    }

    void dragEnd() {
        dragged = null;
        requestLayout();
        invalidate();
    }

    /** The most height in view, for a shelf that shouldn't need scrolling; 0 means no limit. */
    int fit;

    private int arrange(int width, boolean place) {
        int gap = Ui.dp(getContext(), GAP_DP), pad = getPaddingLeft(), unit = Ui.dp(getContext(), ROW_DP);
        int cell = (width - pad - getPaddingRight() - (Grid.COLUMNS - 1) * gap) / Grid.COLUMNS;
        int bottom = 0, shown = 0;
        for (WidgetFrame f : order) if (f.getVisibility() != GONE) shown++;
        for (WidgetFrame f : order) {
            if (f.getVisibility() == GONE) continue;
            int w = f.cols * cell + (f.cols - 1) * gap, h = Ui.dp(getContext(), f.height);
            int x = pad + f.col * (cell + gap), y = getPaddingTop() + Math.max(0, f.row) * unit;
            if (fit > 0) {
                h = Math.min(h, fit - getPaddingTop() - gap);
                // On its own it is pulled up into view, however far down it was dropped.
                if (shown == 1) y = Math.min(y, Math.max(getPaddingTop(), fit - h - gap));
                if (f.getMeasuredHeight() != h && place) f.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
            }
            if (place) {
                int was = f.getTop(), wasLeft = f.getLeft();
                boolean seen = f.getWidth() > 0 && f != dragged && dragged != null;
                f.layout(x, y, x + w, y + h);
                if (seen && (was != y || wasLeft != x)) { // the others slide to their new places rather than jumping
                    f.setTranslationY(was - y);
                    f.setTranslationX(wasLeft - x);
                    f.animate().translationX(0).translationY(0).setDuration(Ui.ms(160)).start();
                }
            }
            else f.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
            bottom = Math.max(bottom, y + h + gap);
        }
        // While something is in the air, leave room underneath to drop it lower.
        return bottom + (dragged != null ? Ui.dp(getContext(), 220) : 0) + getPaddingBottom();
    }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        int wanted = arrange(width, false);
        // Take all the height offered, so widgets can be dropped anywhere on the page.
        if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) wanted = Math.max(wanted, MeasureSpec.getSize(h));
        setMeasuredDimension(width, wanted);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        arrange(r - l, true);
        for (WidgetFrame f : order) f.follow();
        if (dragged == null && !tidying && tidyTries < 3 && overflows()) { // from an earlier version, or a smaller screen
            tidying = true;
            tidyTries++; // a few goes, never a loop
            post(new Runnable() {
                public void run() {
                    tidying = false;
                    tidy();
                    if (tidied != null) tidied.run();
                }
            });
        }
    }

    /** Shows where the lifted widget will land. */
    @Override protected void onDraw(Canvas c) {
        if (dragged == null) return;
        float d = getResources().getDisplayMetrics().density;
        RectF r = new RectF(dragged.getLeft(), dragged.getTop(), dragged.getRight(), dragged.getBottom());
        paint.setColor(0x33FFFFFF);
        c.drawRoundRect(r, 24 * d, 24 * d, paint);
    }

    @Override public boolean shouldDelayChildPressedState() { return false; }
}
