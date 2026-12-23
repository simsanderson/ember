package app.ember.launcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Keeps widgets from overlapping on a free grid. Gaps the user leaves stay. Pure Java. */
final class Grid {
    static final int COLUMNS = 4;

    static final class Box {
        int col, row, cols, rows;
        Box(int col, int row, int cols, int rows) { this.col = col; this.row = row; this.cols = cols; this.rows = rows; }
        boolean hits(Box o) {
            return col < o.col + o.cols && o.col < col + cols && row < o.row + o.rows && o.row < row + rows;
        }
    }

    /** The fixed box stays put; anything it (or a pushed box) covers moves down. Row -1 means "at the bottom". */
    static void settle(List<Box> boxes, Box fixed) {
        List<Box> rest = new ArrayList<Box>(boxes);
        rest.remove(fixed);
        Collections.sort(rest, new Comparator<Box>() {
            public int compare(Box a, Box b) {
                int x = a.row < 0 ? Integer.MAX_VALUE : a.row, y = b.row < 0 ? Integer.MAX_VALUE : b.row;
                return x != y ? (x < y ? -1 : 1) : a.col - b.col;
            }
        });
        List<Box> placed = new ArrayList<Box>();
        if (fixed != null) placed.add(fixed);
        for (Box b : rest) {
            if (b.row < 0) {
                b.row = 0;
                for (Box p : placed) b.row = Math.max(b.row, p.row + p.rows);
            }
            for (boolean moved = true; moved; ) {
                moved = false;
                for (Box p : placed) {
                    if (b.hits(p)) { b.row = p.row + p.rows; moved = true; }
                }
            }
            placed.add(b);
        }
    }
}
