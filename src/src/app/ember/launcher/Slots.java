package app.ember.launcher;

import java.util.ArrayList;
import java.util.List;

/** Where each icon sits on a page you arrange yourself. Pure Java. */
final class Slots {
    static final class Slot {
        final String key;
        int col, row;
        Slot(String key, int col, int row) { this.key = key; this.col = col; this.row = row; }
    }

    static List<Slot> read(String saved) {
        List<Slot> out = new ArrayList<Slot>();
        for (String line : saved.split("\n")) {
            String[] f = line.split(",", 3);
            if (f.length < 3) continue;
            try {
                out.add(new Slot(f[2], Integer.parseInt(f[0]), Integer.parseInt(f[1])));
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    static String write(List<Slot> slots) {
        StringBuilder s = new StringBuilder();
        for (Slot x : slots) s.append(x.col).append(',').append(x.row).append(',').append(x.key).append('\n');
        return s.toString();
    }

    static Slot at(List<Slot> slots, int col, int row) {
        for (Slot s : slots) if (s.col == col && s.row == row) return s;
        return null;
    }

    static Slot of(List<Slot> slots, String key) {
        for (Slot s : slots) if (s.key.equals(key)) return s;
        return null;
    }

    /** The first empty place reading left to right, or null when the page is full. */
    static int[] free(List<Slot> slots, int cols, int rows) {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) if (at(slots, c, r) == null) return new int[] {c, r};
        }
        return null;
    }

    static final int SWAP = 0, PUSH = 1, SHIFT = 2;

    /** Making room: swap places, push away, or shift along the row. dx, dy is the way the finger is moving. */
    static boolean room(List<Slot> slots, String key, int col, int row, int cols, int rows, int mode, int dx, int dy) {
        return mode == PUSH ? push(slots, key, col, row, cols, rows, dx, dy)
                : mode == SHIFT ? reflow(slots, key, col, row, cols, rows) : put(slots, key, col, row, cols, rows);
    }

    /**
     * Puts an icon in a place the way Android's own launcher does: the icon there is pushed on in the direction the
     * finger is moving, taking with it the icons in a line in front of it, until there is a gap. If that way is blocked
     * it tries the opposite way, then sideways, and last of all sends the icon to the nearest empty place.
     * False, with nothing changed, when the page is full.
     */
    static boolean push(List<Slot> slots, String key, int col, int row, int cols, int rows, int dx, int dy) {
        col = Math.max(0, Math.min(cols - 1, col));
        row = Math.max(0, Math.min(rows - 1, row));
        Slot mine = of(slots, key);
        if (mine != null) slots.remove(mine);
        java.util.Map<Integer, Slot> at = new java.util.HashMap<Integer, Slot>();
        for (Slot s : slots) if (s.col >= 0 && s.col < cols && s.row >= 0 && s.row < rows) at.put(s.row * cols + s.col, s);
        boolean done = !at.containsKey(row * cols + col);
        if (dx == 0 && dy == 0) dx = 1;
        if (dx != 0 && dy != 0) { // a diagonal: the stronger part first
            if (Math.abs(dx) >= Math.abs(dy)) dy = 0; else dx = 0;
        }
        int[][] ways = {{dx, dy}, {-dx, -dy}, {dy, dx}, {-dy, -dx}};
        for (int w = 0; w < ways.length && !done; w++) {
            int sx = ways[w][0], sy = ways[w][1], c = col, r = row;
            while (c >= 0 && c < cols && r >= 0 && r < rows && at.containsKey(r * cols + c)) { c += sx; r += sy; }
            if (c < 0 || c >= cols || r < 0 || r >= rows) continue;
            for (int pc = c - sx, pr = r - sy; ; pc -= sx, pr -= sy) { // each one in the line steps into the one ahead
                Slot s = at.get(pr * cols + pc);
                s.col = pc + sx;
                s.row = pr + sy;
                if (pc == col && pr == row) break;
            }
            done = true;
        }
        if (!done) { // the nearest empty place for whoever is in the way
            Slot there = at.get(row * cols + col);
            int best = -1;
            double near = 1e9;
            for (int i = 0; i < cols * rows; i++) {
                if (at.containsKey(i)) continue;
                double d = Math.hypot(i % cols - col, i / cols - row);
                if (d < near) { near = d; best = i; }
            }
            if (best >= 0 && there != null) {
                there.col = best % cols;
                there.row = best / cols;
                done = true;
            }
        }
        if (!done) {
            if (mine != null) slots.add(mine);
            return false;
        }
        if (mine == null) mine = new Slot(key, col, row);
        mine.col = col;
        mine.row = row;
        slots.add(mine);
        return true;
    }

    /**
     * Puts an icon in a place the way a list takes an insert: what is there, and the run of icons after it, shift along by
     * one until there is a gap. Dragging forward on a page shifts them back instead, into the place the icon left.
     * Icons keep their own places beyond the first gap. False, with nothing changed, when the page has no room.
     */
    static boolean reflow(List<Slot> slots, String key, int col, int row, int cols, int rows) {
        int total = cols * rows, target = Math.max(0, Math.min(total - 1, row * cols + col));
        Slot mine = of(slots, key);
        int was = mine == null ? -1 : mine.row * cols + mine.col;
        if (mine != null) slots.remove(mine);
        java.util.Map<Integer, Slot> at = new java.util.HashMap<Integer, Slot>();
        for (Slot s : slots) if (s.col >= 0 && s.col < cols && s.row >= 0 && s.row < rows) at.put(s.row * cols + s.col, s);
        int[] order = was >= 0 && was < target ? new int[] {-1, 1} : new int[] {1, -1};
        boolean room = !at.containsKey(target);
        for (int d = 0; d < 2 && !room; d++) {
            int i = target;
            while (i >= 0 && i < total && at.containsKey(i)) i += order[d];
            if (i < 0 || i >= total) continue;
            for (int j = i - order[d]; ; j -= order[d]) { // from the gap back to the target, each one steps along
                Slot s = at.get(j);
                int to = j + order[d];
                s.col = to % cols;
                s.row = to / cols;
                if (j == target) break;
            }
            room = true;
        }
        if (!room) {
            if (mine != null) slots.add(mine);
            return false;
        }
        if (mine == null) mine = new Slot(key, col, row);
        mine.col = target % cols;
        mine.row = target / cols;
        slots.add(mine);
        return true;
    }

    /**
     * Puts an icon in a place. Whatever was there takes the icon's old place, or the next empty one.
     * False when there is nowhere for it to go.
     */
    static boolean put(List<Slot> slots, String key, int col, int row, int cols, int rows) {
        Slot mine = of(slots, key), there = at(slots, col, row);
        if (there != null && there != mine) {
            if (mine != null) {
                there.col = mine.col;
                there.row = mine.row;
            } else {
                int[] next = free(slots, cols, rows);
                if (next == null) return false;
                there.col = next[0];
                there.row = next[1];
            }
        }
        if (mine == null) slots.add(new Slot(key, col, row));
        else {
            mine.col = col;
            mine.row = row;
        }
        return true;
    }
}
