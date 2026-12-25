package app.ember.launcher;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** A home page where every icon stays exactly where you put it. */
final class GridPage extends ViewGroup {
    interface Listener {
        void open(AppInfo a, View from);
        void hold(AppInfo a, View from);
        void folder(String id, View from);
        void holdFolder(String id, View from);
    }

    /** More than 0 on a strip of apps under the widgets of a widget screen: that many rows, however few are used. */
    int fixed;
    private boolean spread;
    private int used;

    /** Shows every row, so there is somewhere to drop while dragging. */
    void spread(boolean on) {
        spread = on;
        requestLayout();
    }

    boolean isEmpty() { return places.isEmpty(); }

    private int ghostCol = -1, ghostRow = -1;
    private final android.graphics.Paint ghostPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private View lifted; // the icon being carried, out of sight while it is away

    /**
     * While an icon is carried over this page: the icons make room as they will on drop, sliding along, and the
     * cell it will land in is marked. A folder under the finger makes no room: the icon would go inside it.
     */
    boolean occupied(int col, int row) {
        for (int[] p : places) if (p[0] == col && p[1] == row) return true;
        return false;
    }

    /** Close enough to the middle of its cell to mean it: passing across the edge between two cells doesn't. */
    boolean nearCentre(float x, float y, int col, int row) {
        int cw = (getWidth() - getPaddingLeft() - getPaddingRight()) / Math.max(1, columns), ch = cellHeight();
        return Math.abs(x - (getPaddingLeft() + (col + 0.5f) * cw)) < cw * 0.42f && Math.abs(y - (getPaddingTop() + (row + 0.5f) * ch)) < ch * 0.42f;
    }

    /**
     * What Android's own launcher does: first a hint, the icons that will have to move lean a little way towards where
     * they are going; and only if the finger stays, `full` is true and they actually go.
     */
    void preview(String key, int col, int row, boolean full, int mode, int headX, int headY) {
        List<Slots.Slot> now = new ArrayList<Slots.Slot>();
        for (int i = 1; i < getChildCount(); i++) {
            Object tag = getChildAt(i).getTag();
            int[] at = places.get(i - 1);
            if (tag instanceof String) now.add(new Slots.Slot((String) tag, at[0], at[1]));
        }
        Slots.Slot onto = Slots.at(now, col, row);
        boolean inside = onto != null && onto.key.startsWith("dir:") && !key.startsWith("dir:");
        List<Slots.Slot> then = new ArrayList<Slots.Slot>();
        for (Slots.Slot s : now) then.add(new Slots.Slot(s.key, s.col, s.row));
        boolean room = inside || Slots.room(then, key, col, row, columns, rows(), mode, headX, headY);
        ghostCol = col;
        ghostRow = row;
        int cw = (getWidth() - getPaddingLeft() - getPaddingRight()) / Math.max(1, columns), ch = cellHeight();
        for (int i = 1; i < getChildCount(); i++) {
            View v = getChildAt(i);
            Object tag = v.getTag();
            if (!(tag instanceof String)) continue;
            Slots.Slot was = Slots.of(now, (String) tag), to = Slots.of(then, (String) tag);
            if (tag.equals(key)) {
                lifted = v;
                v.animate().alpha(0f).setDuration(Ui.ms(120)).start();
            }
            boolean moves = room && !inside && was != null && to != null;
            float lean = Ui.dp(getContext(), 7);
            float dx = !moves ? 0 : full ? (to.col - was.col) * cw : Math.signum(to.col - was.col) * lean;
            float dy = !moves ? 0 : full ? (to.row - was.row) * ch : Math.signum(to.row - was.row) * lean;
            v.animate().translationX(dx).translationY(dy).setDuration(Ui.ms(full ? 180 : 120)).start();
        }
        invalidate();
    }

    /** Everything goes back where it is. */
    void unpreview() {
        ghostCol = ghostRow = -1;
        for (int i = 1; i < getChildCount(); i++) getChildAt(i).animate().translationX(0).translationY(0).setDuration(Ui.ms(150)).start();
        if (lifted != null) lifted.animate().alpha(1f).setDuration(Ui.ms(120)).start();
        lifted = null;
        invalidate();
    }

    @Override protected void onDraw(android.graphics.Canvas c) {
        super.onDraw(c);
        if (ghostCol < 0) return;
        int cw = (getWidth() - getPaddingLeft() - getPaddingRight()) / Math.max(1, columns), ch = cellHeight(), pad = Ui.dp(getContext(), 4);
        float x = getPaddingLeft() + ghostCol * cw, y = getPaddingTop() + ghostRow * ch;
        ghostPaint.setColor(0x26FFFFFF);
        c.drawRoundRect(new android.graphics.RectF(x + pad, y + pad, x + cw - pad, y + ch - pad), Ui.dp(getContext(), 18), Ui.dp(getContext(), 18), ghostPaint);
    }

    final int index;
    final int columns;
    private final List<int[]> places = new ArrayList<int[]>(); // as shown, one per child
    private final TextView hint;

    GridPage(Context c, int index, int columns) {
        super(c);
        this.index = index;
        this.columns = columns;
        setWillNotDraw(false);
        hint = Ui.text(c, "Drag apps here from the app drawer,\nor hold an empty space.", 14, Ui.DIM);
        hint.setGravity(Gravity.CENTER);
        addView(hint);
    }

    private int cellHeight() { return Ui.dp(getContext(), Ui.by(84, 96, 108)); }

    int rows() {
        if (fixed > 0) return fixed;
        int h = getHeight() > 0 ? getHeight() : Math.round(getResources().getDisplayMetrics().heightPixels * 0.72f);
        return Math.max(1, (h - getPaddingTop()) / cellHeight());
    }

    void show(List<Slots.Slot> slots, List<AppInfo> apps, java.util.Map<String, List<AppInfo>> folders, java.util.Map<String, String> names, final Listener l) {
        removeAllViews();
        places.clear();
        addView(hint);
        hint.setVisibility(slots.isEmpty() && fixed == 0 ? VISIBLE : GONE);
        used = 0;
        // A place off this screen (folded, say) is shown in the first gap, without forgetting it.
        List<Slots.Slot> fit = new ArrayList<Slots.Slot>();
        List<Integer> moved = new ArrayList<Integer>();
        int rows = rows();
        for (int i = 0; i < slots.size(); i++) {
            Slots.Slot s = slots.get(i);
            if (s.col < columns && s.row < rows) fit.add(new Slots.Slot(s.key, s.col, s.row));
            else moved.add(i);
        }
        for (int i : moved) {
            int[] gap = Slots.free(fit, columns, Math.max(rows, slots.size()));
            if (gap != null) fit.add(new Slots.Slot(slots.get(i).key, gap[0], gap[1]));
        }
        Context c = getContext();
        for (Slots.Slot s : fit) {
            if (s.key.startsWith("dir:")) {
                folderCell(c, s, folders, names, l);
                continue;
            }
            AppInfo found = null;
            for (AppInfo a : apps) if (a.key.equals(s.key)) found = a;
            if (found == null) continue;
            final AppInfo a = found;
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView icon = new ImageView(c);
            icon.setImageDrawable(new Dots.Icon(a));
            cell.addView(icon, new LinearLayout.LayoutParams(Ui.icon(c, Ui.by(48, 54, 58)), Ui.icon(c, Ui.by(48, 54, 58))));
            TextView name = Ui.named(Ui.text(c, a.label, Ui.label(12), Ui.INK));
            if (Ui.hideLabels) name.setVisibility(View.GONE);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            name.setPadding(Ui.dp(c, 2), Ui.dp(c, 4), Ui.dp(c, 2), 0);
            cell.addView(name, new LinearLayout.LayoutParams(-1, -2));
            cell.setContentDescription(a.label);
            cell.setTag(a.key);
            cell.setOnClickListener(new OnClickListener() {
                public void onClick(View v) { l.open(a, v); }
            });
            cell.setOnLongClickListener(new OnLongClickListener() {
                public boolean onLongClick(View v) { l.hold(a, v); return true; }
            });
            Ui.springy(cell);
            addView(cell);
            places.add(new int[] {s.col, s.row});
            used = Math.max(used, s.row + 1);
        }
    }

    private void folderCell(Context c, Slots.Slot s, java.util.Map<String, List<AppInfo>> folders, java.util.Map<String, String> names, final Listener l) {
        final String id = s.key.substring(4);
        List<AppInfo> inside = folders.get(id);
        if (inside == null) inside = new ArrayList<AppInfo>();
        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView icon = new ImageView(c);
        icon.setImageDrawable(new FolderIcon(inside, id));
        int size = Ui.icon(c, Ui.by(48, 54, 58));
        cell.addView(icon, new LinearLayout.LayoutParams(size, size));
        String label = names.get(id) == null ? "Folder" : names.get(id);
        TextView name = Ui.named(Ui.text(c, label, Ui.label(12), Ui.INK));
        if (Ui.hideLabels) name.setVisibility(View.GONE);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER);
        name.setPadding(Ui.dp(c, 2), Ui.dp(c, 4), Ui.dp(c, 2), 0);
        cell.addView(name, new LinearLayout.LayoutParams(-1, -2));
        cell.setContentDescription(label + ", folder");
        cell.setTag(s.key);
        cell.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { l.folder(id, v); }
        });
        cell.setOnLongClickListener(new OnLongClickListener() {
            public boolean onLongClick(View v) { l.holdFolder(id, v); return true; }
        });
        Ui.springy(cell);
        addView(cell);
        places.add(new int[] {s.col, s.row});
        used = Math.max(used, s.row + 1);
    }

    /** Column and row under a point in this page. */
    int[] cellAt(float x, float y) {
        int col = (int) ((x - getPaddingLeft()) / Math.max(1, (getWidth() - getPaddingLeft() - getPaddingRight()) / columns));
        int row = (int) ((y - getPaddingTop()) / cellHeight());
        return new int[] {Math.max(0, Math.min(columns - 1, col)), Math.max(0, Math.min(rows() - 1, row))};
    }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w), height = MeasureSpec.getSize(h);
        if (fixed > 0) height = getPaddingTop() + cellHeight() * (spread ? fixed : Math.max(1, Math.min(fixed, used)));
        setMeasuredDimension(width, height);
        int cw = (width - getPaddingLeft() - getPaddingRight()) / columns;
        for (int i = 1; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(cellHeight(), MeasureSpec.EXACTLY));
        }
        hint.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int cw = (r - l - getPaddingLeft() - getPaddingRight()) / columns, ch = cellHeight();
        hint.layout(0, (b - t) / 2 - hint.getMeasuredHeight() / 2, r - l, (b - t) / 2 + hint.getMeasuredHeight() / 2);
        for (int i = 1; i < getChildCount(); i++) {
            int[] at = places.get(i - 1);
            int x = getPaddingLeft() + at[0] * cw, y = getPaddingTop() + at[1] * ch;
            getChildAt(i).layout(x, y, x + cw, y + ch);
        }
    }
}
