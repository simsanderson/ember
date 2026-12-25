package app.ember.launcher;

import android.graphics.Canvas;
import android.graphics.Point;
import android.graphics.Rect;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Hold an app and move: drop it on home, in the dock, into a folder, or on a button at the top. */
final class HomeDrag implements View.OnDragListener {
    interface Host {
        void dragMoved();                       // show the apps page with nothing over it
        void dragHeld(AppInfo a, View from);    // let go without going anywhere: back to the menu
        void dragDone();                        // something changed
        void dragRemoving(AppInfo a);           // about to take it off home or the dock
        void dragInfo(AppInfo a);
        void dragUninstall(AppInfo a);
        void dragFolder(AppInfo a);
        boolean dragInDrawer();                 // the drawer is open: leave it open, so the app can go to one of its folders
        void dragDrawerOver(int screenX, int screenY);
        boolean dragDrawerDrop(AppInfo a, int screenX, int screenY);
        void dragDrawerEnd();             // dropped on Folder: pick which one, or make a new one
        GridPage dragPage(float x);             // the arranged page under the finger, or null
        void dragTurn(int by);                  // held at an edge
        void dragToPage(AppInfo a, GridPage from, GridPage to, int col, int row);
        void dragOffPage(AppInfo a, GridPage from);
    }

    static final int DOCK = 5;
    private static final String REMOVE = "Remove", INFO = "App info", UNINSTALL = "Uninstall", FOLDER = "Folder";

    private final FrameLayout root;
    private final ClusterView cluster;
    private final LinearLayout dock;
    private final AppRepo repo;
    private final Host host;
    private AppInfo app;
    private View source;
    private boolean moved;
    private float startX, startY;
    private LinearLayout targets;
    private GridPage from; // the arranged page it was picked up from
    private int edge;
    private GridPage over; // the page an icon is being carried across
    private int[] overCell;
    private boolean overArmed;
    /** Which way the finger last moved across the cells (column, row), for pushing icons on ahead of it. Dropping reads it too. */
    static final int[] heading = {1, 0};
    private int mode() { return repo.prefs.getInt("makeRoom", 0); }
    private final Runnable hover = new Runnable() {
        public void run() {
            if (app != null && over != null && overCell != null) over.preview(app.key, overCell[0], overCell[1], true, mode(), heading[0], heading[1]);
            if (app != null && over == null && clusterAt >= 0) previewCluster();
        }
    };
    private boolean inDrawer, lowNow;
    private TextView hint;
    private final Runnable toHome = new Runnable() {
        public void run() {
            if (app == null || !inDrawer) return;
            inDrawer = false; // carried down to the bottom: on to the home screen
            if (hint != null) root.removeView(hint);
            hint = null;
            host.dragDrawerEnd();
            host.dragMoved();
            showTargets();
        }
    };
    private int clusterAt = -1, clusterShown = -2;
    private final Runnable turn = new Runnable() {
        public void run() {
            if (app == null || edge == 0) return;
            host.dragTurn(edge);
            root.postDelayed(this, 900);
        }
    };

    HomeDrag(FrameLayout root, ClusterView cluster, LinearLayout dock, AppRepo repo, Host host) {
        this.root = root;
        this.cluster = cluster;
        this.dock = dock;
        this.repo = repo;
        this.host = host;
        root.setOnDragListener(this);
    }

    void start(final AppInfo a, View from) {
        heading[0] = 1;
        heading[1] = 0;
        inDrawer = false;
        lowNow = false;
        app = a;
        source = from;
        this.from = from.getParent() instanceof GridPage ? (GridPage) from.getParent() : null;
        moved = false;
        startX = startY = -1;
        from.performHapticFeedback(0);
        final int size = Ui.icon(from.getContext(), 64);
        View.DragShadowBuilder shadow = new View.DragShadowBuilder(from) {
            @Override public void onProvideShadowMetrics(Point out, Point touch) {
                out.set(size, size);
                touch.set(size / 2, size * 3 / 4); // the icon rides just above the finger
            }
            @Override public void onDrawShadow(Canvas c) {
                c.drawBitmap(a.icon, null, new Rect(0, 0, size, size), Icons.BITMAP);
            }
        };
        if (!from.startDragAndDrop(null, shadow, null, 0)) host.dragHeld(a, from);
    }

    @Override public boolean onDrag(View v, DragEvent e) {
        if (app == null) return false;
        switch (e.getAction()) {
            case DragEvent.ACTION_DRAG_LOCATION: move(e.getX(), e.getY()); break;
            case DragEvent.ACTION_DROP: if (moved) drop(e.getX(), e.getY()); break;
            case DragEvent.ACTION_DRAG_ENDED: end(); break;
            default: break;
        }
        return true;
    }

    void move(float x, float y) {
        if (startX < 0) {
            startX = x;
            startY = y;
        }
        if (moved) {
            if (inDrawer) {
                int[] at = new int[2];
                root.getLocationOnScreen(at);
                host.dragDrawerOver((int) x + at[0], (int) y + at[1]);
                boolean low = y > root.getHeight() - Ui.dp(root.getContext(), 120);
                if (low != lowNow) {
                    lowNow = low;
                    root.removeCallbacks(toHome);
                    if (low) root.postDelayed(toHome, 600);
                    if (hint != null) hint.setAlpha(low ? 1 : 0.75f);
                }
                return;
            }
            int side = x < Ui.dp(root.getContext(), 24) ? -1 : x > root.getWidth() - Ui.dp(root.getContext(), 24) ? 1 : 0;
            if (side != edge) {
                edge = side;
                root.removeCallbacks(turn);
                if (side != 0) root.postDelayed(turn, 600);
            }
            carry(x, y);
            return;
        }
        if (Math.hypot(x - startX, y - startY) < ViewConfiguration.get(root.getContext()).getScaledTouchSlop() * 2) return;
        moved = true;
        if (host.dragInDrawer()) { // stay in the drawer: folders are right there to drop on
            inDrawer = true;
            hint = Ui.text(root.getContext(), "Hold here to go to your home screen", 14, Ui.INK);
            hint.setGravity(Gravity.CENTER);
            hint.setAlpha(0.75f);
            hint.setBackground(Ui.round(root.getContext(), 0xF02A2440, 24));
            FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(-1, Ui.dp(root.getContext(), 52), Gravity.BOTTOM);
            hp.setMargins(Ui.dp(root.getContext(), 24), 0, Ui.dp(root.getContext(), 24), Ui.dp(root.getContext(), 28));
            root.addView(hint, hp);
            return;
        }
        host.dragMoved();
        showTargets();
    }

    /** Icons make room where the finger is, after a short pause so they don't jump about as it passes. */
    private void carry(float x, float y) {
        boolean overButtons = targets != null && y < targets.getBottom() + Ui.dp(root.getContext(), 12);
        boolean overDock = y >= in(dock).top - Ui.dp(root.getContext(), 12) && !app.key.startsWith("dir:");
        GridPage page = overButtons || overDock ? null : host.dragPage(x);
        if (page != over) {
            root.removeCallbacks(hover);
            if (over != null) over.unpreview();
            over = page;
            overCell = null;
        }
        int hit = -1;
        if (page != null) {
            Rect g = in(page);
            int[] cell = page.cellAt(x - g.left, y - g.top);
            boolean armed = !page.occupied(cell[0], cell[1]) || page.nearCentre(x - g.left, y - g.top, cell[0], cell[1]);
            if (overCell != null && (cell[0] != overCell[0] || cell[1] != overCell[1])) { // the way the finger is going
                int mx = cell[0] - overCell[0], my = cell[1] - overCell[1];
                heading[0] = Math.abs(mx) >= Math.abs(my) ? Integer.signum(mx) : 0;
                heading[1] = heading[0] == 0 ? Integer.signum(my) : 0;
            }
            if (overCell == null || cell[0] != overCell[0] || cell[1] != overCell[1] || armed != overArmed) {
                overCell = cell;
                overArmed = armed;
                root.removeCallbacks(hover);
                if (!armed) {
                    page.unpreview(); // only passing across the edge of a cell: nothing moves
                } else {
                    page.preview(app.key, cell[0], cell[1], false, mode(), heading[0], heading[1]); // lean now, make room if it stays
                    root.postDelayed(hover, 450);
                }
            }
            if (clusterShown >= 0) { clusterShown = -2; cluster.unshift(); }
            clusterAt = -1;
            return;
        }
        clusterAt = -1;
        if (!overButtons && !overDock && cluster.isShown() && cluster.style() != ClusterView.BUBBLES && !app.key.startsWith("dir:")) {
            Rect c = in(cluster);
            float cx = x - c.left, cy = y - c.top;
            for (int i = 0; i < cluster.getChildCount(); i++) {
                View cell = cluster.getChildAt(i);
                if (cell.getVisibility() == View.VISIBLE && cx >= cell.getLeft() && cx <= cell.getRight() && cy >= cell.getTop() && cy <= cell.getBottom()) hit = i;
            }
        }
        if (hit != clusterAt || hit != clusterShown) {
            clusterAt = hit;
            root.removeCallbacks(hover);
            if (hit < 0) { if (clusterShown >= 0) { clusterShown = -2; cluster.unshift(); } }
            else root.postDelayed(hover, 450);
        }
    }

    /** The home icons slide to make room for the one being carried, as they will once it is dropped. */
    private void previewCluster() {
        int pos = source != null && source.getParent() == cluster ? cluster.indexOfChild(source) : -1;
        clusterShown = clusterAt;
        cluster.shift(pos, clusterAt);
    }

    private void showTargets() {
        List<String> names = new ArrayList<String>();
        if (repo.homePins().contains(app.key) || repo.dock().contains(app.key) || source.getParent() == cluster || from != null) names.add(REMOVE);
        if (app.inside == null) {
            if (!app.key.startsWith("dir:") && !app.key.startsWith("folder:")) names.add(FOLDER);
            names.add(INFO);
            if (app.user.equals(android.os.Process.myUserHandle())) names.add(UNINSTALL);
        }
        targets = new LinearLayout(root.getContext());
        for (String n : names) {
            TextView t = Ui.text(root.getContext(), n, 15, Ui.INK);
            t.setGravity(Gravity.CENTER);
            t.setBackground(Ui.round(root.getContext(), 0xF02A2440, 24));
            t.setTag(n);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(root.getContext(), 52), 1);
            p.setMargins(Ui.dp(root.getContext(), 4), 0, Ui.dp(root.getContext(), 4), 0);
            targets.addView(t, p);
        }
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        p.setMargins(Ui.dp(root.getContext(), 8), Ui.dp(root.getContext(), 40), Ui.dp(root.getContext(), 8), 0);
        root.addView(targets, p);
    }

    /** Where a view sits inside the root, in the root's coordinates. */
    private Rect in(View v) {
        Rect r = new Rect(0, 0, v.getWidth(), v.getHeight());
        root.offsetDescendantRectToMyCoords(v, r);
        return r;
    }

    void drop(float x, float y) {
        if (inDrawer) {
            int[] at = new int[2];
            root.getLocationOnScreen(at);
            host.dragDrawerDrop(app, (int) x + at[0], (int) y + at[1]);
            return;
        }
        if (targets != null && y < targets.getBottom() + Ui.dp(root.getContext(), 12)) {
            for (int i = 0; i < targets.getChildCount(); i++) {
                View t = targets.getChildAt(i);
                if (x >= targets.getLeft() + t.getLeft() && x <= targets.getLeft() + t.getRight()) act((String) t.getTag());
            }
            return;
        }
        boolean folder = app.key.startsWith("dir:"); // a folder can only be put somewhere else on a page
        Rect d = in(dock);
        if (!folder && y >= d.top - Ui.dp(root.getContext(), 12)) {
            toDock((int) ((x - d.left) / Math.max(1, d.width() / Math.max(1, dock.getChildCount()))));
            if (from != null) host.dragOffPage(app, from);
            return;
        }
        GridPage page = host.dragPage(x);
        if (page != null) {
            Rect g = in(page);
            int[] cell = page.cellAt(x - g.left, y - g.top);
            host.dragToPage(app, from, page, cell[0], cell[1]);
            return;
        }
        Rect c = in(cluster);
        if (!folder && y >= c.top - Ui.dp(root.getContext(), 24) && cluster.isShown()) {
            toHome(x - c.left, y - c.top);
            if (from != null) host.dragOffPage(app, from);
        }
    }

    private void act(String what) {
        if (what.equals(FOLDER)) host.dragFolder(app);
        else if (what.equals(INFO)) host.dragInfo(app);
        else if (what.equals(UNINSTALL)) host.dragUninstall(app);
        else remove();
    }

    private void remove() {
        if (from != null) {
            host.dragOffPage(app, from);
            return;
        }
        host.dragRemoving(app);
        if (repo.dock().contains(app.key)) {
            List<String> keys = repo.dock();
            keys.remove(app.key);
            repo.setDock(keys);
        } else if (repo.homePins().contains(app.key)) {
            List<String> pins = repo.homePins();
            pins.remove(app.key);
            repo.setHomePins(pins);
        } else {
            repo.setHidden(app.key, true); // a suggested app: don't suggest it again
        }
    }

    private void toDock(int slot) {
        List<String> keys = new ArrayList<String>();
        for (String k : repo.dock()) if (repo.get(k) != null) keys.add(k);
        boolean here = keys.remove(app.key);
        int at = Math.max(0, Math.min(keys.size(), slot));
        if (!here && keys.size() >= DOCK) keys.set(Math.min(at, DOCK - 1), app.key); // full: take that one's place
        else keys.add(at, app.key);
        repo.setDock(keys);
        List<String> pins = repo.homePins();
        if (pins.remove(app.key)) repo.setHomePins(pins);
    }

    /** x and y are within the apps area. */
    private void toHome(float x, float y) {
        List<String> pins = repo.homePins();
        int at = pins.size();
        for (int i = 0; i < cluster.getChildCount(); i++) {
            View cell = cluster.getChildAt(i);
            if (cell.getVisibility() != View.VISIBLE || x < cell.getLeft() || x > cell.getRight()
                    || y < cell.getTop() || y > cell.getBottom()) continue;
            AppInfo under = cluster.app(i);
            float middle = Math.abs(x - (cell.getLeft() + cell.getRight()) / 2f);
            if (under.inside != null && app.inside == null && middle < cell.getWidth() * 0.3f) {
                repo.setFolder(app, under.key.substring(7)); // into the folder
                return;
            }
            at = Math.min(i, pins.size());
        }
        int was = pins.indexOf(app.key);
        if (was >= 0) pins.remove(was);
        pins.add(Math.min(at, pins.size()), app.key);
        repo.setHomePins(pins);
        repo.setHidden(app.key, false);
        List<String> keys = repo.dock();
        if (keys.remove(app.key)) repo.setDock(keys);
    }

    void end() {
        if (app == null) return;
        root.removeCallbacks(hover);
        if (over != null) over.unpreview();
        over = null;
        overCell = null;
        if (clusterShown >= -1) cluster.unshift();
        clusterAt = -1;
        clusterShown = -2;
        root.removeCallbacks(toHome);
        if (hint != null) root.removeView(hint);
        hint = null;
        inDrawer = false;
        host.dragDrawerEnd();
        AppInfo a = app;
        View from = source;
        boolean dragged = moved;
        if (targets != null) root.removeView(targets);
        targets = null;
        edge = 0;
        root.removeCallbacks(turn);
        app = null;
        source = null;
        if (dragged) host.dragDone();
        else if (from.isAttachedToWindow()) host.dragHeld(a, from);
    }
}
