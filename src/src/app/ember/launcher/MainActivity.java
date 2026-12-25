package app.ember.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity implements ClusterView.Listener, Pager.Listener {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private AppRepo repo;
    private SkyView sky;
    private Pager pager;
    private ClusterView cluster;
    private DrawerView drawer;
    private LinearLayout content, dock, dots;
    private Shelf homeShelfView;
    private ScrollView homeShelfScroll;
    private TextView greeting, searchBar;
    private final List<TextView> hints = new ArrayList<TextView>();
    private Shelf homeShelf;
    private View scrim;
    private boolean shade;
    private int insetTop, insetBottom;
    private static final int MAX_SCREENS = 4;
    private LinearLayout agenda;
    private Widgets widgets;
    private Walls walls;
    private TextView rankCard, rain, alarm;
    private MediaBar media;
    private View undoBar;
    private Runnable hideUndo;
    private HomeDrag drag;
    private boolean fetching;
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private boolean drawerOpen, wasAway;
    private static final int REQ_HOME = 3;
    private static final int REQ_ICON = 71, REQ_LOCK = 72, REQ_SCREENPIC = 73;
    private String screenPicFor = "";
    private Runnable afterUnlock;
    private boolean builtOpen;
    private final List<GridPage> gridPages = new ArrayList<GridPage>();
    /** Apps on a widget screen, in a strip under the widgets. Their places are kept as page 1000 plus the screen's number. */
    private final List<GridPage> strips = new ArrayList<GridPage>();
    private static final int STRIP = 1000;

    private final LauncherApps.Callback packages = new LauncherApps.Callback() {
        public void onPackageRemoved(String p, UserHandle u) { reload(); }
        public void onPackageAdded(String p, UserHandle u) { reload(); }
        public void onPackageChanged(String p, UserHandle u) { reload(); }
        public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { reload(); }
        public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { reload(); }
    };
    private final BroadcastReceiver ticks = new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) { tick(); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Layouts.sync(getSharedPreferences("ember", MODE_PRIVATE), Layouts.open(this));
        builtOpen = Layouts.open(this);
        sizes(getSharedPreferences("ember", MODE_PRIVATE));
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        repo = new AppRepo(this);
        Ui.system(this);
        Ui.theme(repo.prefs);
        walls = new Walls(this, repo.prefs);
        // 1.0 stored a yes/no for the wallpaper; keep that choice.
        if (!repo.prefs.contains("bg") && repo.prefs.getBoolean("wallpaper", false)) {
            repo.prefs.edit().putString("bg", "wallpaper").apply();
        }
        build();
        repo.launcher.registerCallback(packages, main);
        reload();
        // A walk-through the very first time. Anyone updating has been through this already.
        if (!repo.prefs.getBoolean("setupDone", false) && !repo.prefs.getBoolean("askedHome", false)) {
            repo.prefs.edit().putBoolean("askedHome", true).apply();
            Setup.show(this, repo.prefs, repo, new Runnable() {
                public void run() {
                    if (isDestroyed()) return;
                    applyLook();
                    refresh();
                    if (!repo.prefs.getBoolean("tourDone", false)) Tour.show(MainActivity.this, repo.prefs);
                }
            });
        }
    }

    private void build() {
        FrameLayout root = rootView = new FrameLayout(this);
        root.setTag("home-root");
        sky = new SkyView(this);
        root.addView(sky);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);

        pager = new Pager(this);
        pager.listener = this;
        pager.span = span();

        // Page 0: header, home widgets, embers.
        LinearLayout home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.addView(header());

        Shelf homeShelf = shelf();
        homeShelfScroll = new ScrollView(this) {
            @Override protected void onMeasure(int w, int h) {
                if (homeFree()) { // your own arrangement fills the page
                    ((Shelf) getChildAt(0)).fit = MeasureSpec.getSize(h);
                    super.onMeasure(w, h);
                    return;
                }
                // Widgets get up to about a third of the screen, but must leave room for the apps.
                int screen = (int) (getResources().getDisplayMetrics().heightPixels * Ui.by(22, 28, 34) / 100f);
                // Keep room for the rows of apps there actually are.
                int rows = (cluster.getChildCount() + cluster.columns - 1) / Math.max(1, cluster.columns);
                int spare = MeasureSpec.getSize(h) - Ui.dp(getContext(), 20 + Ui.by(72, 82, 92) * Math.max(1, Math.min(Ui.by(4, 3, 2), rows)));
                int max = Math.min(screen, Math.max(spare, Ui.dp(getContext(), 84)));
                ((Shelf) getChildAt(0)).fit = max;
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
            }
        };
        homeShelfScroll.addView(homeShelf);
        home.addView(homeShelfScroll);

        rankCard = Ui.pill(this, "", new View.OnClickListener() {
            public void onClick(View v) {
                if (homeFree()) { pager.pressed = 0; longPressEmpty(); } else rankingHelp();
            }
        });
        rankCard.setVisibility(View.GONE);
        rankCard.setBackground(Ui.ripple(new Frost(rankCard, 24, 0x24FFFFFF)));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.setMargins(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), 0);
        home.addView(rankCard, rp);

        cluster = new ClusterView(this);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        cp.setMargins(Ui.dp(this, Ui.by(6, 8, 10)), Ui.dp(this, Ui.by(2, 4, 6)), Ui.dp(this, Ui.by(6, 8, 10)), Ui.dp(this, Ui.by(2, 4, 6)));
        home.addView(cluster, cp);
        media = new MediaBar(this);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, Ui.bar(this, Ui.by(40, 44, 48)));
        mp.setMargins(barSide(), 0, barSide(), Ui.dp(this, 4));
        home.addView(media, mp);
        searchBar = Ui.pill(this, "\u2315   Search", new View.OnClickListener() {
            public void onClick(View v) {
                openSearch();
            }
        });
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        // No top or bottom padding: a clipped label would count as scrollable and eat swipes.
        searchBar.setPadding(searchBar.getPaddingLeft(), 0, searchBar.getPaddingRight(), 0);
        searchBar.setTextColor(Ui.DIM);
        searchBar.setContentDescription("Search");
        googleOnSearchBar();
        searchBar.setBackground(Ui.ripple(new Frost(searchBar, 28, 0x2EFFFFFF)));
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(-1, Ui.bar(this, Ui.by(40, 44, 48)));
        qp.setMargins(barSide(), Ui.dp(this, 2), barSide(), Ui.dp(this, 6));
        home.addView(searchBar, qp);
        pager.addView(home);

        content.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1));

        dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        content.addView(dots, new LinearLayout.LayoutParams(-1, Ui.dp(this, Ui.by(12, 14, 16))));

        dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        dockStyle();
        dock.setPadding(Ui.dp(this, 6), Ui.dp(this, Ui.by(6, 8, 10)), Ui.dp(this, 6), Ui.dp(this, Ui.by(6, 8, 10)));
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
        dp.setMargins(Ui.side(this, 12), Ui.dp(this, 2), Ui.side(this, 12), Ui.dp(this, 10));
        content.addView(dock, dp);
        root.addView(content);

        drawer = new DrawerView(this, repo, this);
        drawer.setVisibility(View.GONE);
        scrim = new View(this);
        scrim.setBackgroundColor(0x66000000);
        scrim.setVisibility(View.GONE);
        scrim.setContentDescription("Close search");
        scrim.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { closeDrawer(); }
        });
        root.addView(scrim);
        root.addView(drawer);
        drag = new HomeDrag(root, cluster, dock, repo, new HomeDrag.Host() {
            public void dragMoved() {
                remember("before moving an icon");
                if (drawerOpen) closeDrawer();
                widgets.stopEditing();
                for (GridPage g : strips) g.spread(true); // somewhere to drop on every widget screen
            }
            public GridPage dragPage(float x) {
                int at = pager.indexAt(x);
                if (at >= 1 && at <= screenCount() && at <= strips.size()) return strips.get(at - 1);
                int i = at - 1 - screenCount();
                return i >= 0 && i < gridPages.size() ? gridPages.get(i) : null;
            }
            public void dragTurn(int by) {
                pager.go(pager.page + by, true);
            }
            public void dragToPage(AppInfo a, GridPage from, GridPage to, int col, int row) {
                List<Slots.Slot> target = slots(to.index);
                Slots.Slot onto = Slots.at(target, col, row);
                if (onto != null && onto.key.startsWith("dir:") && !a.key.startsWith("dir:")) { // dropped on a folder: it goes inside
                    putInFolder(onto.key.substring(4), a.key);
                    if (from != null) {
                        List<Slots.Slot> old = slots(from.index);
                        Slots.Slot gone = Slots.of(old, a.key);
                        if (gone != null) old.remove(gone);
                        save(from.index, old);
                    }
                    return;
                }
                if (from != null && from.index != to.index) {
                    List<Slots.Slot> old = slots(from.index);
                    Slots.Slot gone = Slots.of(old, a.key);
                    if (!Slots.room(target, a.key, col, row, to.columns, to.rows(), repo.prefs.getInt("makeRoom", 0), HomeDrag.heading[0], HomeDrag.heading[1])) return;
                    if (gone != null) old.remove(gone);
                    save(from.index, old);
                } else if (!Slots.room(target, a.key, col, row, to.columns, to.rows(), repo.prefs.getInt("makeRoom", 0), HomeDrag.heading[0], HomeDrag.heading[1])) {
                    Toast.makeText(MainActivity.this, "That page is full", Toast.LENGTH_SHORT).show();
                    return;
                }
                save(to.index, target);
            }
            public void dragOffPage(AppInfo a, GridPage from) {
                List<Slots.Slot> s = slots(from.index);
                Slots.Slot gone = Slots.of(s, a.key);
                if (gone != null) s.remove(gone);
                save(from.index, s);
            }
            public void dragHeld(AppInfo a, View from) {
                if (a.key.startsWith("dir:")) folderMenu(a.key.substring(4));
                else menu(a, from);
            }
            public void dragDone() {
                for (GridPage g : strips) g.spread(false);
                drawPages();
                drawer.filter();
                refresh();
            }
            public void dragRemoving(AppInfo a) { undoable(a.label); }
            public void dragInfo(AppInfo a) { appInfo(a); }
            public void dragUninstall(AppInfo a) { uninstall(a); }
            public void dragFolder(AppInfo a) { chooseFolder(a); }
            public boolean dragInDrawer() { return drawerOpen; }
            public void dragDrawerOver(int x, int y) { drawer.dragOver(x, y); }
            public boolean dragDrawerDrop(AppInfo a, int x, int y) { return drawer.dragDrop(a, x, y); }
            public void dragDrawerEnd() { drawer.dragEnd(); }
        });

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                int t = in.getSystemWindowInsetTop(), b = in.getSystemWindowInsetBottom();
                content.setPadding(0, t, 0, b);
                insetTop = t;
                insetBottom = b;
                place(shade);
                return in;
            }
        });
        setContentView(root);
        sky.redrawn = new Runnable() {
            public void run() {
                dock.invalidate();
                rankCard.invalidate();
                searchBar.invalidate();
            }
        };
        drawer.expand = new Runnable() {
            public void run() {
                shade = false;
                place(false);
                scrim.setVisibility(View.GONE);
                content.animate().alpha(0).setDuration(Ui.ms(160)).start();
            }
        };
        drawer.close = new Runnable() {
            public void run() { closeDrawer(); }
        };
        drawer.changed = new Runnable() {
            public void run() { refresh(); }
        };
        drawer.pin = new DrawerView.Pin() {
            public void ask(String text) { askEmber(text); }
            public void note(String text) {
                keepNote(text, "note");
                closeDrawer();
            }

            public void voiceNote() {
                closeDrawer();
                startVoiceNote();
            }

            public void contact(String name, String lookup) {
                try {
                    widgets.addCard(new org.json.JSONObject().put("type", "contact").put("name", name).put("lookup", lookup), 1);
                    Toast.makeText(MainActivity.this, name + " added to your first screen", Toast.LENGTH_SHORT).show();
                } catch (org.json.JSONException e) {
                    throw new IllegalStateException(e);
                }
                closeDrawer();
            }

            public void folder(String id) {
                closeDrawer();
                placeFolder(id);
            }
        };

        this.homeShelf = homeShelf;
        Shelf pageShelf = shelf(); // replaced by buildScreens()
        widgets = new Widgets(this, repo, homeShelf, pageShelf, new Runnable() {
            public void run() {
                for (int i = 0; i < hints.size(); i++) hints.get(i).setVisibility(widgets.count(i + 1) == 0 ? View.VISIBLE : View.GONE);
                homeShelfScroll.setVisibility(widgets.count(0) == 0 && !homeFree() ? View.GONE : View.VISIBLE);
                homeLayout();
            }
        });
        widgets.dirs = new Cards.Dirs() {
            public List<AppInfo> apps(String id) { return folderApps(id); }
            public String name(String id) { return repo.prefs.getString("dirName:" + id, "Folder"); }
            public void open(String id) { openFolder(id); }
        };
        widgets.pairs = new Cards.Pairs() {
            public void open(AppInfo first, AppInfo second) { openPair(first, second); }
        };
        FolderIcon.prefs = repo.prefs;
        Cards.focusChanged = new Runnable() {
            public void run() { if (!isDestroyed()) refresh(); }
        };
        repo.gate = new AppRepo.Gate() {
            public boolean locked(AppInfo a, Runnable proceed) {
                android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                if (km == null || !km.isDeviceSecure()) return false;
                Intent ask = km.createConfirmDeviceCredentialIntent(a.label, "Private app. Confirm it's you.");
                if (ask == null) return false;
                afterUnlock = proceed;
                startActivityForResult(ask, REQ_LOCK);
                return true;
            }
        };
        repo.guard = new AppRepo.Guard() {
            public boolean holds(AppInfo a, Runnable proceed) { return pause(a, proceed); }
        };
        cluster.swipes = new ClusterView.Swipes() {
            public Runnable up(AppInfo a) { return swipeFor(a); }
        };
        WeatherCard.arrived = new Runnable() {
            public void run() { if (!isDestroyed()) drawRain(); }
        };
        widgets.panes = pager.span;
        buildScreens();
        drawDots();
        look = "";
        applyLook();
    }

    private static void sizes(android.content.SharedPreferences p) {
        Ui.density = Math.max(0, Math.min(2, p.getInt("density", 0)));
        Ui.iconScale = new float[] {0.85f, 1, 1.15f, 0.7f}[Math.max(0, Math.min(3, p.getInt("iconSize", 1)))];
        Ui.textScale = new float[] {0.9f, 1, 1.15f}[Math.max(0, Math.min(2, p.getInt("textSize", 1)))];
    }

    /** Two pages at once on the big screen, unless turned off. */
    private int span() {
        return builtOpen && repo.prefs.getBoolean("sideBySide", true)
                && getResources().getConfiguration().screenWidthDp >= 600 ? 2 : 1;
    }

    /** Room at each side of the bars on the home page. */
    private int barSide() { return pager.span > 1 ? Ui.dp(this, 12) : Ui.side(this, 20); }

    private Shelf shelf() {
        Shelf s = new Shelf(this);
        // The grid covers its whole area, so it has to report presses on its empty parts itself.
        s.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                longPressEmpty();
                return true;
            }
        });
        s.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        return s;
    }

    /** What the user called a widget screen, or empty. They aren't given names unless asked. */
    private String screenName(int page) { return repo.prefs.getString("screenName:" + page, ""); }

    private void setScreenName(int page, String name) {
        android.content.SharedPreferences.Editor e = repo.prefs.edit();
        if (name.trim().isEmpty()) e.remove("screenName:" + page); else e.putString("screenName:" + page, name.trim());
        e.apply();
    }

    private int screenCount() { return repo.prefs.getInt("screens", 1); }

    /** One page per widget screen, after the apps page. */
    private void buildScreens() {
        while (pager.getChildCount() > 1) pager.removeViewAt(1);
        // app pages come after the widget screens, so widget screen numbers match pager positions
        hints.clear();
        strips.clear();
        List<Shelf> shelves = new ArrayList<Shelf>();
        shelves.add(homeShelf);
        int n = screenCount();
        for (int i = 1; i <= n; i++) {
            // The grid fills everything under the title, so there is room to drag.
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 6));
            TextView title = Ui.text(this, screenName(i), 30, Ui.INK);
            title.setVisibility(screenName(i).isEmpty() ? View.GONE : View.VISIBLE); // only screens the user has named show a title
            title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            title.setPadding(Ui.dp(this, 24), 0, 0, Ui.dp(this, 14));
            col.addView(title);
            ScrollView page = new ScrollView(this);
            page.setFillViewport(true);
            Shelf s = shelf();
            shelves.add(s);
            page.addView(s);
            android.widget.FrameLayout area = new android.widget.FrameLayout(this);
            area.addView(page, new android.widget.FrameLayout.LayoutParams(-1, -1));
            TextView hint = Ui.text(this, "", 14, Ui.DIM); // an empty screen explains itself
            hint.setGravity(Gravity.CENTER);
            hint.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), 0);
            area.addView(hint, new android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
            hints.add(hint);
            col.addView(area, new LinearLayout.LayoutParams(-1, 0, 1));
            GridPage strip = new GridPage(this, STRIP + i, repo.prefs.getInt("columns", Ui.columns() + (builtOpen && pager.span == 1 ? 2 : 0)));
            strip.fixed = 2;
            strip.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), 0);
            strips.add(strip);
            col.addView(strip, new LinearLayout.LayoutParams(-1, -2));
            pager.addView(col);
        }
        gridPages.clear();
        for (int i = 0; i < appPages(); i++) {
            int ownCols = repo.prefs.getInt("pageCols:" + i, 0); // this page's own number of columns, or 0 for the home setting
            GridPage page = new GridPage(this, i, ownCols > 0 ? ownCols : repo.prefs.getInt("columns", Ui.columns() + (builtOpen && pager.span == 1 ? 2 : 0)));
            page.setPadding(Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8), 0);
            gridPages.add(page);
            pager.addView(page);
        }
        widgets.screens(shelves);
        widgets.render();
        drawPages();
        applyScreens();
        loadScreenPics();
        if (pager.page > pager.last()) pager.go(pager.last(), false);
        drawDots();
        if (overview != null) { // the zoomed-out view is showing: draw it again once the new screens have a size
            rootView.removeView(overview);
            overview = null;
            pager.postDelayed(new Runnable() { public void run() { organize(false); } }, 150);
        }
    }

    /** An apps-only screen's name in the list of screens: the user's, or "Screen 4", numbered after the others. */
    private String appName(int page) { return repo.prefs.getString("appName:" + page, "Screen " + (screenCount() + page + 1)); }

    private int appPages() { return repo.prefs.getInt("appPages", 0); }

    private List<Slots.Slot> slots(int page) { return Slots.read(repo.prefs.getString("page:" + page, "")); }

    private void save(int page, List<Slots.Slot> s) { repo.prefs.edit().putString("page:" + page, Slots.write(s)).apply(); }

    private void drawPages() {
        List<GridPage> all = new ArrayList<GridPage>(gridPages);
        all.addAll(strips);
        for (GridPage page : all) {
            List<Slots.Slot> s = slots(page.index);
            List<AppInfo> found = new ArrayList<AppInfo>();
            java.util.Map<String, List<AppInfo>> folders = new java.util.HashMap<String, List<AppInfo>>();
            java.util.Map<String, String> names = new java.util.HashMap<String, String>();
            java.util.Set<String> away = repo.focused();
            away.addAll(repo.set("privateApps"));
            for (Slots.Slot x : s) {
                if (x.key.startsWith("dir:")) {
                    String id = x.key.substring(4);
                    folders.put(id, folderApps(id));
                    names.put(id, repo.prefs.getString("dirName:" + id, "Folder"));
                    continue;
                }
                AppInfo a = repo.get(x.key);
                if (a != null && !away.contains(x.key)) found.add(a);
            }
            page.show(s, found, folders, names, new GridPage.Listener() {
                public void open(AppInfo a, View v) { MainActivity.this.open(a, v); }
                public void hold(AppInfo a, View v) { MainActivity.this.hold(a, v); }
                public void folder(String id, View v) { openFolder(id); }
                public void holdFolder(String id, View v) {
                    AppInfo f = new AppInfo(); // stands in for the folder while it is carried
                    f.key = "dir:" + id;
                    f.label = repo.prefs.getString("dirName:" + id, "Folder");
                    f.user = android.os.Process.myUserHandle();
                    f.inside = new ArrayList<AppInfo>();
                    int px = Ui.dp(MainActivity.this, 72);
                    android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888);
                    FolderIcon d = new FolderIcon(folderApps(id), id);
                    d.setBounds(0, 0, px, px);
                    d.draw(new android.graphics.Canvas(b));
                    f.icon = b;
                    drag.start(f, v); // let go without moving and it opens its menu
                }
            });
            if (page.fixed > 0) page.setVisibility(page.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    /** The apps in a home folder that can be shown. */
    private List<AppInfo> folderApps(String id) {
        List<AppInfo> out = new ArrayList<AppInfo>();
        java.util.Set<String> away = repo.focused();
        away.addAll(repo.set("privateApps"));
        for (String k : repo.prefs.getString("dirApps:" + id, "").split("\n")) {
            AppInfo a = k.isEmpty() ? null : repo.get(k);
            if (a != null && !away.contains(k)) out.add(a);
        }
        return out;
    }

    private void putInFolder(String id, String key) {
        String now = repo.prefs.getString("dirApps:" + id, "");
        if (!java.util.Arrays.asList(now.split("\n")).contains(key)) repo.prefs.edit().putString("dirApps:" + id, now + key + "\n").apply();
    }

    private void openFolder(final String id) {
        List<AppInfo> inside = folderApps(id);
        if (repo.prefs.getInt("folderOpen", 0) == 1) {
            FolderScreen.show(this, repo.prefs.getString("dirName:" + id, "Folder"), inside, null, new Sheet.Apps() {
                public void open(AppInfo app, View from) { repo.launch(app, null); }
                public void hold(AppInfo app, View from) { menu(app, null); }
            });
            return;
        }
        Sheet s = new Sheet(this, repo.prefs.getString("dirName:" + id, "Folder"));
        for (final AppInfo a : inside) {
            s.item(new Dots.Icon(a), a.label, null, new Runnable() {
                public void run() { open(a, null); }
            });
        }
        if (inside.isEmpty()) s.item(null, "Nothing in it yet", "Hold the folder to add apps", new Runnable() { public void run() { } });
        s.show();
    }

    private void folderMenu(final String id) {
        Sheet s = new Sheet(this, repo.prefs.getString("dirName:" + id, "Folder"));
        if (!folderApps(id).isEmpty()) { // a look inside
            s.apps(folderApps(id), new Sheet.Apps() {
                public void open(AppInfo app, View from) { repo.launch(app, null); }
                public void hold(AppInfo app, View from) { menu(app, null); }
            });
        }
        s.item(null, "Colour and emoji", "Tint the folder or put an emoji on it", new Runnable() {
            public void run() {
                FolderIcon.style(MainActivity.this, repo.prefs, id, new Runnable() {
                    public void run() { drawPages(); widgets.render(); }
                });
            }
        });
        s.item(null, "Cover", FolderIcon.COVERS[Math.max(0, Math.min(FolderIcon.COVERS.length - 1, repo.prefs.getInt("dirCover:" + id, repo.prefs.getInt("folderCover", 0))))],
                new Runnable() {
            public void run() {
                Sheet c = new Sheet(MainActivity.this, "Folder cover");
                for (int i = 0; i < FolderIcon.COVERS.length; i++) {
                    final int pick = i;
                    c.item(FolderIcon.COVERS[i], new Runnable() {
                        public void run() { repo.prefs.edit().putInt("dirCover:" + id, pick).apply(); drawPages(); widgets.render(); }
                    });
                }
                c.show();
            }
        });
        s.item("Add apps", new Runnable() {
            public void run() {
                Picker.show(MainActivity.this, "Add to the folder", repo.visible(), new ArrayList<String>(), Integer.MAX_VALUE, new Picker.Done() {
                    public void picked(List<String> keys) {
                        for (String k : keys) putInFolder(id, k);
                        drawPages();
                    }
                });
            }
        });
        s.item("Take apps out", new Runnable() {
            public void run() {
                List<String> have = new ArrayList<String>();
                for (AppInfo a : folderApps(id)) have.add(a.key);
                Picker.show(MainActivity.this, "Choose apps to take out", folderApps(id), new ArrayList<String>(), Integer.MAX_VALUE, new Picker.Done() {
                    public void picked(List<String> keys) {
                        StringBuilder left = new StringBuilder();
                        for (String k : repo.prefs.getString("dirApps:" + id, "").split("\n")) if (!k.isEmpty() && !keys.contains(k)) left.append(k).append('\n');
                        repo.prefs.edit().putString("dirApps:" + id, left.toString()).apply();
                        drawPages();
                    }
                });
            }
        });
        s.item("Rename", new Runnable() {
            public void run() {
                Picker.ask(MainActivity.this, "Folder name", repo.prefs.getString("dirName:" + id, "Folder"), new Picker.Text() {
                    public void entered(String name) {
                        if (!name.trim().isEmpty()) repo.prefs.edit().putString("dirName:" + id, name.trim()).apply();
                        drawPages();
                    }
                });
            }
        });
        s.item(null, "Delete the folder", "The apps stay installed", new Runnable() {
            public void run() {
                remember("before deleting a folder");
                List<GridPage> all = new ArrayList<GridPage>(gridPages);
                all.addAll(strips);
                for (GridPage p : all) {
                    List<Slots.Slot> sl = slots(p.index);
                    Slots.Slot mine = Slots.of(sl, "dir:" + id);
                    if (mine != null) { sl.remove(mine); save(p.index, sl); }
                }
                repo.prefs.edit().remove("dirApps:" + id).remove("dirName:" + id).apply();
                drawPages();
            }
        });
        s.show();
    }

    /** Asks for a name and some apps, and puts the folder in the first free place on the page. */
    /** A folder as a tile among a widget screen's widgets. */
    private void newFolderTile(final int screen) {
        Picker.ask(this, "Folder name", "Folder", new Picker.Text() {
            public void entered(final String name) {
                Picker.show(MainActivity.this, "Choose apps for the folder", repo.visible(), new ArrayList<String>(), Integer.MAX_VALUE, new Picker.Done() {
                    public void picked(List<String> keys) {
                        int id = repo.prefs.getInt("dirNext", 1);
                        StringBuilder inside = new StringBuilder();
                        for (String k : keys) inside.append(k).append('\n');
                        repo.prefs.edit().putInt("dirNext", id + 1).putString("dirApps:" + id, inside.toString())
                                .putString("dirName:" + id, name.trim().isEmpty() ? "Folder" : name.trim()).apply();
                        widgets.addTile(screen, "dir", "id", String.valueOf(id));
                        pager.go(screen, true);
                    }
                });
            }
        });
    }

    private void newFolder(final int index, final GridPage view, final int go) {
        Picker.ask(this, "Folder name", "Folder", new Picker.Text() {
            public void entered(final String name) {
                Picker.show(MainActivity.this, "Choose apps for the folder", repo.visible(), new ArrayList<String>(), Integer.MAX_VALUE, new Picker.Done() {
                    public void picked(List<String> keys) {
                        List<Slots.Slot> s = slots(index);
                        int[] at = Slots.free(s, view.columns, view.rows());
                        if (at == null) {
                            Toast.makeText(MainActivity.this, "That page is full", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        int id = repo.prefs.getInt("dirNext", 1);
                        StringBuilder inside = new StringBuilder();
                        for (String k : keys) inside.append(k).append('\n');
                        repo.prefs.edit().putInt("dirNext", id + 1).putString("dirApps:" + id, inside.toString())
                                .putString("dirName:" + id, name.trim().isEmpty() ? "Folder" : name.trim()).apply();
                        s.add(new Slots.Slot("dir:" + id, at[0], at[1]));
                        save(index, s);
                        drawPages();
                        pager.go(go, true);
                    }
                });
            }
        });
    }

    private void remember(String why) { History.keep(repo.prefs, why, builtOpen); }

    private int newPage() {
        int n = appPages();
        repo.prefs.edit().putInt("appPages", n + 1).remove("page:" + n).apply();
        buildScreens();
        return n;
    }

    private void deletePage(int page) {
        remember("before deleting a screen");
        int n = appPages();
        android.content.SharedPreferences.Editor e = repo.prefs.edit();
        for (int i = page; i < n - 1; i++) {
            e.putString("page:" + i, repo.prefs.getString("page:" + (i + 1), ""));
            if (repo.prefs.contains("appName:" + (i + 1))) e.putString("appName:" + i, repo.prefs.getString("appName:" + (i + 1), ""));
            else e.remove("appName:" + i);
            if (repo.prefs.contains("pageCols:" + (i + 1))) e.putInt("pageCols:" + i, repo.prefs.getInt("pageCols:" + (i + 1), 0));
            else e.remove("pageCols:" + i);
        }
        e.remove("pageCols:" + (n - 1));
        ScreenPics.drop(this, "a", page, n);
        e.putString("screensOff", Screens.drop(repo.prefs.getString("screensOff", ""), "a", page));
        e.remove("appName:" + (n - 1)).remove("page:" + (n - 1)).putInt("appPages", n - 1).apply();
        buildScreens();
    }

    /** Adds to the first free places; says so if the page fills up. */
    private void addToPage(int page, List<String> keys) {
        addTo(page, gridPages.get(page), 1 + screenCount() + page, keys);
    }

    private void addTo(int page, GridPage view, int go, List<String> keys) {
        List<Slots.Slot> s = slots(page);
        for (String k : keys) {
            if (Slots.of(s, k) != null) continue;
            int[] at = Slots.free(s, view.columns, view.rows());
            if (at == null) {
                Toast.makeText(this, "That page is full", Toast.LENGTH_SHORT).show();
                break;
            }
            s.add(new Slots.Slot(k, at[0], at[1]));
        }
        save(page, s);
        drawPages();
        pager.go(go, true);
    }

    private void choosePage(final String key, String name) {
        Sheet s = new Sheet(this, "Put " + name + " on\u2026");
        for (int i = 0; i < appPages(); i++) {
            final int page = i;
            s.item(appName(i), new Runnable() {
                public void run() { addToPage(page, java.util.Collections.singletonList(key)); }
            });
        }
        if (appPages() < MAX_SCREENS) {
            s.item("+ A new screen", new Runnable() {
                public void run() { addToPage(newPage(), java.util.Collections.singletonList(key)); }
            });
        }
        s.show();
    }

    private FrameLayout rootView, overview;

    /** Zoomed out: every screen as a small picture of itself. Tap one to go there, hold it for more. */
    private void organize() { organize(true); }

    private void organize(boolean zoom) {
        if (overview != null) return;
        widgets.stopEditing();
        if (drawerOpen) closeDrawer();
        final FrameLayout o = overview = new FrameLayout(this);
        o.setBackgroundColor(0xF5101018);
        o.setClickable(true);
        o.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeOverview(); } });
        View first = pager.getChildAt(0);
        int pw = Math.max(1, first.getWidth()), ph = Math.max(1, first.getHeight());
        // Four at a time: two across and two down, or four across when unfolded.
        final int across = pager.span == 2 ? 4 : 2;
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int cardW = (dm.widthPixels - Ui.dp(this, 32)) / across - Ui.dp(this, 22);
        int rowsFit = across == 4 ? 1 : 2;
        int roomH = dm.heightPixels - insetTop - insetBottom - Ui.dp(this, 150);
        cardW = Math.min(cardW, (int) ((roomH / rowsFit - Ui.dp(this, 44)) * (float) pw / ph));
        int cardH = Math.round(cardW * (float) ph / pw);
        TextView title = Ui.text(this, "Screens", 22, Ui.INK);
        title.setPadding(Ui.dp(this, 24), insetTop + Ui.dp(this, 28), 0, 0);
        o.addView(title, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP));
        TextView hint = Ui.text(this, "Tap to go there. Hold to rename, move or delete.", 13, Ui.DIM);
        hint.setPadding(Ui.dp(this, 24), insetTop + Ui.dp(this, 62), Ui.dp(this, 24), 0);
        o.addView(hint, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP));
        // One flat board: every card sits at a slot worked out from its number, so nothing depends on rows, clipping or screen positions.
        final int pad6 = Ui.dp(this, 6), gap = Ui.dp(this, 26);
        final int[] geo = {across, cardW + pad6 + gap, cardH + Ui.dp(this, 80), gap / 2, Ui.dp(this, 12), cardW + pad6, cardH + pad6};
        final FrameLayout board = new FrameLayout(this);
        board.setClipChildren(false);
        final List<View> cards = new ArrayList<View>();
        final android.widget.ScrollView[] scrollHolder = new android.widget.ScrollView[1];
        final int n = screenCount(), total = 1 + n + appPages();
        for (int i = 0; i < total; i++) {
            String label = i == 0 ? "Home" : i <= n ? (screenName(i).isEmpty() ? "Screen " + i : screenName(i)) : appName(i - 1 - n);
            cards.add(screenCard(i, label, cardW, cardH, i >= pager.page && i < pager.page + pager.span));
        }
        if (n < MAX_SCREENS || appPages() < MAX_SCREENS) {
            TextView plus = Ui.text(this, "+", 44, Ui.DIM);
            plus.setGravity(Gravity.CENTER);
            plus.setBackground(Ui.round(this, 0x1AFFFFFF, 20));
            plus.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { closeOverview(); addScreen(); }
            });
            cards.add(plus);
        }
        for (int i = 0; i < cards.size(); i++) {
            boolean isPlus = i >= total;
            FrameLayout.LayoutParams lp = isPlus ? new FrameLayout.LayoutParams(geo[5], geo[6]) : new FrameLayout.LayoutParams(-2, -2);
            lp.leftMargin = slotX(geo, i);
            lp.topMargin = slotY(geo, i);
            board.addView(cards.get(i), lp);
            if (!isPlus) touchCard(cards.get(i), i, n, scrollHolder, cards, board, geo);
        }
        final android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scrollHolder[0] = scroll;
        scroll.setClipChildren(false);
        scroll.setVerticalScrollBarEnabled(false);
        int rows = (cards.size() + across - 1) / across;
        scroll.addView(board, new FrameLayout.LayoutParams(across * geo[1], rows * geo[2] + Ui.dp(this, 24), Gravity.CENTER_HORIZONTAL));
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, -1);
        sp.topMargin = insetTop + Ui.dp(this, 100);
        sp.bottomMargin = insetBottom;
        o.addView(scroll, sp);
        rootView.addView(o, new FrameLayout.LayoutParams(-1, -1));
        if (zoom) {
            o.setAlpha(0);
            board.setScaleX(1.3f);
            board.setScaleY(1.3f);
            o.animate().alpha(1).setDuration(Ui.ms(200)).start();
            board.animate().scaleX(1).scaleY(1).setDuration(Ui.ms(240)).start(); // the zoom out
        }
    }

    private static int slotX(int[] geo, int i) { return (i % geo[0]) * geo[1] + geo[3]; }
    private static int slotY(int[] geo, int i) { return (i / geo[0]) * geo[2] + geo[4]; }

    /** Tap goes to the screen. Hold picks it up: drag it to another place, or let go without moving for its menu. */
    private void touchCard(final View card, final int at, final int n, final android.widget.ScrollView[] scroll, final List<View> cards,
                           final FrameLayout board, final int[] geo) {
        final int slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        final float[] down = new float[2];
        final boolean[] lifted = new boolean[1], moved = new boolean[1];
        final ImageView[] ghost = new ImageView[1];
        final int[] hot = {-1};
        final Runnable lift = new Runnable() {
            public void run() {
                if (at == 0 || at > n + appPages()) return; // home stays first
                if (card.getWidth() <= 0 || card.getHeight() <= 0) return;
                lifted[0] = true;
                card.performHapticFeedback(0);
                scroll[0].requestDisallowInterceptTouchEvent(true);
                android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(card.getWidth(), card.getHeight(), android.graphics.Bitmap.Config.ARGB_8888);
                card.draw(new android.graphics.Canvas(b));
                ghost[0] = new ImageView(MainActivity.this);
                ghost[0].setImageBitmap(b);
                ghost[0].setScaleX(1.06f);
                ghost[0].setScaleY(1.06f);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(card.getWidth(), card.getHeight());
                lp.leftMargin = slotX(geo, at);
                lp.topMargin = slotY(geo, at);
                board.addView(ghost[0], lp); // last child, so drawn over the rest
                card.setAlpha(0.3f);
            }
        };
        card.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        down[0] = e.getRawX();
                        down[1] = e.getRawY();
                        lifted[0] = moved[0] = false;
                        v.postDelayed(lift, 350);
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - down[0], dy = e.getRawY() - down[1];
                        if (!lifted[0]) {
                            if (Math.hypot(dx, dy) > slop) { // a scroll, not a hold
                                v.removeCallbacks(lift);
                                moved[0] = true;
                                return false;
                            }
                            return true;
                        }
                        if (Math.hypot(dx, dy) > slop) moved[0] = true;
                        ghost[0].setTranslationX(dx);
                        ghost[0].setTranslationY(dy);
                        int near = nearestSlot(slotX(geo, at) + card.getWidth() / 2f + dx, slotY(geo, at) + card.getHeight() / 2f + dy, at, n, geo, card);
                        if (near != hot[0]) {
                            hot[0] = near;
                            slideAside(cards, at, near, geo);
                        }
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL: {
                        v.removeCallbacks(lift);
                        boolean up = e.getActionMasked() == android.view.MotionEvent.ACTION_UP;
                        if (lifted[0]) {
                            board.removeView(ghost[0]);
                            card.setAlpha(1);
                            int landed = hot[0];
                            hot[0] = -1;
                            slideAside(cards, at, -1, geo);
                            if (!up) return true;
                            if (!moved[0]) {
                                if (at <= n) screen(at); else appScreen(at - 1 - n); // held without moving: its menu, still in the zoomed-out view
                            } else if (landed >= 0) {
                                reorder(at, landed, n);
                            }
                        } else if (up && !moved[0]) {
                            closeOverview();
                            pager.go(at, true);
                        }
                        return true;
                    }
                    default: return true;
                }
            }
        });
    }

    /** Cards between the lifted one and where it would land move over one place, and its gap moves to the landing slot. */
    private void slideAside(List<View> cards, int from, int to, int[] geo) {
        for (int i = 1; i < cards.size(); i++) {
            int slot = i;
            if (to >= 0) {
                if (i == from) slot = to;
                else if (from < to && i > from && i <= to) slot = i - 1;
                else if (from > to && i >= to && i < from) slot = i + 1;
            }
            cards.get(i).animate().translationX(slotX(geo, slot) - slotX(geo, i)).translationY(slotY(geo, slot) - slotY(geo, i))
                    .setDuration(Ui.ms(160)).start();
        }
    }

    /** The place among its own kind that a dragged card's centre is nearest to. Over Home means first. -1 when it would stay put. */
    private int nearestSlot(float cx, float cy, int at, int n, int[] geo, View card) {
        boolean widgetKind = at <= n;
        int lo = widgetKind ? 1 : n + 1, hi = widgetKind ? n : n + appPages();
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i <= hi; i++) {
            if (i != 0 && i < lo) continue;
            int target = i == 0 ? lo : i;
            double d = Math.hypot(cx - (slotX(geo, i) + card.getWidth() / 2f), cy - (slotY(geo, i) + card.getHeight() / 2f));
            if (d < bestD) { bestD = d; best = target; }
        }
        return best == at ? -1 : best;
    }

    /** Moves a screen to another's place, the ones between shifting along. Only screens of one kind trade places. */
    private void reorder(int from, int to, int n) {
        if (to < 1 || to == from) return;
        boolean widgetKind = from <= n;
        if ((to <= n) != widgetKind || to > n + appPages()) {
            Toast.makeText(this, "Screens with widgets and apps-only screens each keep to their own order", Toast.LENGTH_SHORT).show();
            return;
        }
        remember("before moving a screen");
        int dir = to > from ? 1 : -1;
        for (int p = from; p != to; p += dir) {
            if (widgetKind) swapScreens(p, p + dir);
            else swapAppPages(p - 1 - n, p + dir - 1 - n);
        }
        buildScreens();
    }

    private void swapAppPages(int a, int b) {
        android.content.SharedPreferences.Editor e = repo.prefs.edit();
        String pa = repo.prefs.getString("page:" + a, ""), pb = repo.prefs.getString("page:" + b, "");
        e.putString("page:" + a, pb).putString("page:" + b, pa);
        ScreenPics.swap(this, "a" + a, "a" + b);
        e.putString("screensOff", Screens.swap(repo.prefs.getString("screensOff", ""), "a" + a, "a" + b));
        String na = repo.prefs.getString("appName:" + a, null), nb = repo.prefs.getString("appName:" + b, null);
        if (nb == null) e.remove("appName:" + a); else e.putString("appName:" + a, nb);
        if (na == null) e.remove("appName:" + b); else e.putString("appName:" + b, na);
        e.apply();
    }

    private void closeOverview() {
        final FrameLayout o = overview;
        if (o == null) return;
        overview = null;
        o.animate().alpha(0).setDuration(Ui.ms(140)).withEndAction(new Runnable() {
            public void run() { rootView.removeView(o); }
        }).start();
    }

    /** One screen as a small picture of itself with its name under it. */
    private View screenCard(int position, String label, int w, int h, boolean here) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(Ui.round(this, here ? Ui.ACCENT : 0x26FFFFFF, 20));
        int pad = Ui.dp(this, 3);
        frame.setPadding(pad, pad, pad, pad);
        android.widget.ImageView img = new android.widget.ImageView(this);
        img.setBackground(Ui.round(this, 0xFF1C1B2B, 17));
        img.setClipToOutline(true);
        img.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
        View page = pager.getChildAt(position);
        try {
            if (page != null && page.getWidth() > 0 && page.getHeight() > 0) {
                android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
                android.graphics.Canvas c = new android.graphics.Canvas(b);
                c.scale((float) w / page.getWidth(), (float) h / page.getHeight());
                page.draw(c);
                img.setImageBitmap(b);
            }
        } catch (RuntimeException ignored) { } // a widget that won't draw leaves a blank card
        frame.addView(img, new FrameLayout.LayoutParams(w, h));
        col.addView(frame);
        TextView name = Ui.text(this, label, 14, Ui.INK);
        name.setPadding(0, Ui.dp(this, 8), 0, 0);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(name, new LinearLayout.LayoutParams(w, -2));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        col.setLayoutParams(p);
        return col;
    }

    /** Adds a screen: one for widgets with room for apps underneath, or a plain grid of icons. */
    private void addScreen() {
        final int n = screenCount();
        Sheet s = new Sheet(this, "Add a screen");
        if (n < MAX_SCREENS) {
            s.item(null, "A screen", "For widgets, with room for apps underneath", new Runnable() {
                public void run() {
                    repo.prefs.edit().putInt("screens", n + 1).apply();
                    buildScreens();
                    pager.go(n + 1, true);
                }
            });
        }
        if (appPages() < MAX_SCREENS) {
            s.item(null, "An apps-only screen", "A plain grid for icons and folders", new Runnable() {
                public void run() {
                    int page = newPage();
                    pager.go(1 + screenCount() + page, true);
                }
            });
        }
        s.show();
    }

    private void appScreen(final int page) {
        Sheet s = new Sheet(this, appName(page));
        s.item("Go to it", new Runnable() { public void run() { closeOverview(); pager.go(1 + screenCount() + page, true); } });
        s.item(null, "Name it", "Shown in the list of screens", new Runnable() {
            public void run() {
                Picker.ask(MainActivity.this, "Name this screen", repo.prefs.getString("appName:" + page, ""), new Picker.Text() {
                    public void entered(String text) {
                        String name = text.trim().length() > 24 ? text.trim().substring(0, 24) : text.trim();
                        android.content.SharedPreferences.Editor e = repo.prefs.edit();
                        if (name.isEmpty()) e.remove("appName:" + page); else e.putString("appName:" + page, name);
                        e.apply();
                        buildScreens();
                    }
                });
            }
        });
        final int own = repo.prefs.getInt("pageCols:" + page, 0);
        s.item(null, "Icons across", own == 0 ? "Same as the home setting" : own + " across, just on this screen", new Runnable() {
            public void run() {
                Sheet c = new Sheet(MainActivity.this, "Icons across this screen");
                int[] choices = {0, 3, 4, 5, 6, 7, 8};
                for (int i = 0; i < choices.length; i++) {
                    final int n = choices[i];
                    c.item(n == 0 ? "Same as home" : n + " across", new Runnable() {
                        public void run() {
                            android.content.SharedPreferences.Editor e = repo.prefs.edit();
                            if (n == 0) e.remove("pageCols:" + page); else e.putInt("pageCols:" + page, n);
                            e.apply();
                            buildScreens();
                        }
                    });
                }
                c.show();
            }
        });
        s.item(null, "Delete page", "The apps stay installed", new Runnable() { public void run() { deletePage(page); } });
        s.show();
    }

    private void screen(final int page) {
        final int n = screenCount(), count = widgets.total(page);
        Sheet s = new Sheet(this, screenName(page).isEmpty() ? "Screen " + page : screenName(page));
        s.item("Go to it", new Runnable() { public void run() { closeOverview(); pager.go(page, true); } });
        s.item(null, "Name it", screenName(page).isEmpty() ? "Shows at the top of the screen" : "Leave it empty to show no name", new Runnable() {
            public void run() {
                Picker.ask(MainActivity.this, "Name this screen", screenName(page), new Picker.Text() {
                    public void entered(String text) {
                        setScreenName(page, text.length() > 24 ? text.substring(0, 24) : text);
                        buildScreens();
                    }
                });
            }
        });
        if (page > 1) s.item("Move earlier", new Runnable() { public void run() { move(page, page - 1); } });
        if (page < n) s.item("Move later", new Runnable() { public void run() { move(page, page + 1); } });
        s.item(null, "Delete screen", count == 0 ? "It's empty" : "Also removes what's on it", new Runnable() {
            public void run() {
                if (count == 0) {
                    delete(page);
                    return;
                }
                Sheet sure = new Sheet(MainActivity.this, "Delete " + (screenName(page).isEmpty() ? "Screen " + page : screenName(page)) + "?");
                sure.item(null, "Delete", "Removes " + (count == 1 ? "1 widget" : count + " widgets"), new Runnable() {
                    public void run() { delete(page); }
                });
                sure.item("Keep it", new Runnable() { public void run() { } });
                sure.show();
            }
        });
        s.show();
    }

    private void move(int from, int to) {
        swapScreens(from, to);
        buildScreens();
        pager.go(to, true);
    }

    /** Two widget screens trade places, with their names and the apps under their widgets. */
    private void swapScreens(int from, int to) {
        String a = screenName(from), b = screenName(to);
        setScreenName(from, b);
        setScreenName(to, a);
        widgets.swapScreens(from, to);
        ScreenPics.swap(this, "w" + from, "w" + to);
        repo.prefs.edit().putString("screensOff", Screens.swap(repo.prefs.getString("screensOff", ""), "w" + from, "w" + to)).apply();
        String x = repo.prefs.getString("page:" + (STRIP + from), ""), y = repo.prefs.getString("page:" + (STRIP + to), "");
        repo.prefs.edit().putString("page:" + (STRIP + from), y).putString("page:" + (STRIP + to), x).apply();
    }

    private void delete(int page) {
        remember("before deleting a screen");
        for (int i = page; i < screenCount(); i++) setScreenName(i, screenName(i + 1)); // later names move up
        widgets.deleteScreen(page);
        ScreenPics.drop(this, "w", page, screenCount() + 1);
        android.content.SharedPreferences.Editor e = repo.prefs.edit();
        e.putString("screensOff", Screens.drop(repo.prefs.getString("screensOff", ""), "w", page));
        for (int i = page; i < screenCount(); i++) { // the apps under the widgets move up with them
            if (repo.prefs.contains("page:" + (STRIP + i + 1))) e.putString("page:" + (STRIP + i), repo.prefs.getString("page:" + (STRIP + i + 1), ""));
            else e.remove("page:" + (STRIP + i));
        }
        e.remove("page:" + (STRIP + screenCount())).putInt("screens", screenCount() - 1).apply();
        buildScreens();
    }

    /** Lays the drawer out as a short card under the status bar, or over the whole screen. */
    private void place(boolean asShade) {
        android.widget.FrameLayout.LayoutParams p = new android.widget.FrameLayout.LayoutParams(-1, asShade ? -2 : -1, Gravity.TOP);
        if (asShade) p.setMargins(Ui.dp(this, 10), insetTop + Ui.dp(this, 8), Ui.dp(this, 10), 0);
        drawer.setLayoutParams(p);
        drawer.shade(asShade);
        drawer.setPadding(0, asShade ? 0 : insetTop, 0, asShade ? 0 : insetBottom);
    }

    private static final String GOOGLE_APP = "com.google.android.googlequicksearchbox";

    /** The Google app's own icon at the left of the search pill: tap it to search Google, tap the rest to search your apps. */
    private void googleOnSearchBar() {
        final android.content.Intent go = getPackageManager().getLaunchIntentForPackage(GOOGLE_APP);
        if (go == null) return;
        try {
            android.graphics.drawable.Drawable icon = getPackageManager().getApplicationIcon(GOOGLE_APP);
            final int size = Ui.dp(this, 22);
            icon.setBounds(0, 0, size, size);
            searchBar.setText("  Search");
            searchBar.setCompoundDrawables(icon, null, null, null);
            searchBar.setCompoundDrawablePadding(Ui.dp(this, 6));
            final int reach = searchBar.getPaddingLeft() + size + Ui.dp(this, 14);
            searchBar.setOnTouchListener(new View.OnTouchListener() {
                public boolean onTouch(View v, android.view.MotionEvent e) {
                    if (e.getActionMasked() != android.view.MotionEvent.ACTION_UP || e.getX() > reach) return false;
                    v.setPressed(false);
                    try { startActivity(go.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
                    return true;
                }
            });
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
    }

    /** Search drops down over home, which stays in view behind it. */
    private void openSearch() {
        drawerOpen = true;
        shade = true;
        widgets.stopEditing();
        drawer.reset(false);
        place(true);
        drawer.searchOnly();
        scrim.setVisibility(View.VISIBLE);
        scrim.setAlpha(0);
        scrim.animate().alpha(1).setDuration(Ui.ms(200)).start();
        drawer.setVisibility(View.VISIBLE);
        drawer.setTranslationY(-Ui.dp(this, 120));
        drawer.setAlpha(0);
        drawer.animate().translationY(0).alpha(1).setDuration(Ui.ms(220)).withEndAction(null).start();
    }

    private LinearLayout headerBox;
    private String greetBase = "", alarmText = "", goalText = "";
    private long goalAt;

    private int headerStyle() { return repo.prefs.getInt("headerStyle", 0); } // 0 tidy, 1 full, 2 minimal

    private void greet() {
        greeting.setText(greetBase + (!alarmText.isEmpty() && headerStyle() != 1 ? "  \u00B7  " + alarmText : ""));
    }

    /** A soft shade behind the header so the words stay readable on a bright picture, and the style of header chosen. */
    private void styleHeader() {
        int level = repo.prefs.getInt("headerBackdrop", 1), a = level == 1 ? 0x55 : 0x8C;
        if (level == 0) headerBox.setBackground(null);
        else headerBox.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[] {a << 24, 0}));
        if (headerStyle() == 2) { // minimal: the greeting, clock, date and next event
            dailyLine.setVisibility(View.GONE);
            countLine.setVisibility(View.GONE);
        }
    }

    /** Tap and hold on a piece of the header do what Settings, Gestures says. */
    private void tapOn(View v, final String tapKey, final String tapDefault, final String holdKey) {
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { gesture(repo.prefs.getString(tapKey, tapDefault)); }
        });
        v.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View x) {
                String a = repo.prefs.getString(holdKey, "none");
                if (a.equals("none")) return false;
                x.performHapticFeedback(0);
                gesture(a);
                return true;
            }
        });
    }

    private View header() {
        LinearLayout h = headerBox = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setPadding(Ui.dp(this, 24), Ui.dp(this, Ui.by(4, 10, 14)), Ui.dp(this, 24), Ui.dp(this, Ui.by(2, 6, 8)));
        greeting = Ui.legible(Ui.text(this, "", 14, 0xE6FFFFFF));
        greeting.setSingleLine(true);
        greeting.setEllipsize(android.text.TextUtils.TruncateAt.END);
        h.addView(greeting);
        TextClock clock = clockView = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(Ui.by(46, 58, 68));
        clock.setTextColor(Ui.INK);
        clock.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        clock.setIncludeFontPadding(false);
        clock.setShadowLayer(Ui.dp(this, 6), 0, Ui.dp(this, 1), 0x99000000);
        tapOn(clock, "clockTap", "alarms", "clockHold");
        h.addView(clock, new LinearLayout.LayoutParams(-2, -2));
        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, MMMM d");
        date.setFormat24Hour("EEEE, MMMM d");
        date.setTextSize(Ui.by(14, 16, 17));
        date.setTextColor(Ui.INK);
        Ui.legible(date);
        tapOn(date, "dateTap", "calendar", "dateHold");
        h.addView(date, new LinearLayout.LayoutParams(-2, -2));
        dailyLine = Ui.legible(Ui.text(this, "", Ui.by(13, 14, 15), 0xF2FFFFFF));
        dailyLine.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 2));
        dailyLine.setMaxLines(3);
        dailyLine.setVisibility(View.GONE);
        h.addView(dailyLine, new LinearLayout.LayoutParams(-2, -2));
        countLine = Ui.legible(Ui.text(this, "", Ui.by(13, 14, 15), 0xF2FFFFFF));
        countLine.setPadding(0, Ui.dp(this, 2), 0, 0);
        countLine.setVisibility(View.GONE);
        h.addView(countLine, new LinearLayout.LayoutParams(-2, -2));
        peopleRow = new LinearLayout(this);
        peopleRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        peopleRow.setVisibility(View.GONE);
        h.addView(peopleRow, new LinearLayout.LayoutParams(-2, -2));
        alarm = Ui.legible(Ui.text(this, "", Ui.by(13, 14, 15), 0xE6FFFFFF));
        alarm.setPadding(0, Ui.dp(this, Ui.by(1, 3, 4)), 0, 0);
        alarm.setVisibility(View.GONE);
        alarm.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openAlarm(); }
        });
        h.addView(alarm, new LinearLayout.LayoutParams(-2, -2));
        rain = Ui.legible(Ui.text(this, "", 15, Ui.INK));
        rain.setPadding(0, Ui.dp(this, Ui.by(2, 4, 6)), 0, 0);
        rain.setVisibility(View.GONE);
        h.addView(rain);
        agenda = new LinearLayout(this);
        agenda.setOrientation(LinearLayout.VERTICAL);
        agenda.setPadding(0, Ui.dp(this, 6), 0, 0);
        h.addView(agenda);
        return h;
    }

    private void start(Intent i) {
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            Toast.makeText(this, "No app can open that", Toast.LENGTH_SHORT).show();
        }
    }

    private void tick() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (Looks.auto(repo.prefs, hour, Wifi.current(this))) { // the day look, the night look or the network's look has come round
            Ui.load(repo.prefs);
            recreate();
            return;
        }
        String g = hour < 5 ? "Still up" : hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon"
                : hour < 22 ? "Good evening" : "Good night";
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        int level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        if (level > 0) g += "  \u00B7  " + level + "%" + (bm.isCharging() ? " charging" : " battery");
        greetBase = g;
        greet();
        Dots.redraw(getWindow().getDecorView()); // live icons: the date and the clock's hands
        if (quietNow() != wasQuiet) applyLook();
        syncDnd();
        drawDaily();
        if (searchBar != null) searchBar.setVisibility(repo.prefs.getBoolean("homeSearch", true) ? View.VISIBLE : View.GONE);
        if (widgets != null) widgets.schedule();
        drawAgenda();
        updateDockInfo();
        drawRain();
        drawAlarm();
        styleHeader();
        if (media != null) media.draw(); // a paused player drops away after a while
        if (repo.prefs.getBoolean("rainWarn", true)) WeatherCard.refresh(this, repo.prefs);
        sky.refresh(background().equals("wallpaper"));
        if (widgets != null) widgets.refreshCards(false);
        screen();
        if (background().equals("repo") && walls.due()) fetch(true);
    }

    /** Tells the pictures which screen is in use: the Fold's inner screen and its cover screen each have their own. */
    private void screen() {
        walls.screen(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels);
    }

    private String background() { return repo.prefs.getString("bg", "sky"); }

    private TextClock clockView;
    private TextView dailyLine, countLine;
    private List<String> starred;
    private long starredAt;

    private void drawCountdown() {
        String text = Answers.countdown(repo.prefs.getString("countName", ""), repo.prefs.getString("countDate", ""), java.time.LocalDate.now());
        countLine.setText(text);
        countLine.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private static int dayKey() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR);
    }

    private int habitCount() { return repo.prefs.getInt("habitDay", 0) == dayKey() ? repo.prefs.getInt("habitCount", 0) : 0; }
    private LinearLayout peopleRow;
    private boolean wasQuiet;

    /** Extra darkening from the dim setting, quiet hours, and a bright picture that would drown the text. */
    private int dimNow() {
        int d = Math.max(repo.prefs.getInt("wallDim", 0), wasQuiet ? 35 : 0);
        String bg = background();
        int mean = repo.prefs.getInt("picMean", -1);
        if (repo.prefs.getBoolean("readable", true) && (bg.equals("repo") || bg.equals("photo")) && !repo.prefs.getBoolean("picHidden", false) && mean > 135) {
            d = Math.max(d, Math.min(40, (mean - 135) * 40 / 80));
        }
        return d;
    }

    private android.hardware.SensorManager sensors;
    private final android.hardware.SensorEventListener tilter = new android.hardware.SensorEventListener() {
        private float ax, az;
        public void onSensorChanged(android.hardware.SensorEvent e) {
            // Which way is across the screen depends on how the phone is turned.
            int turned = getWindowManager().getDefaultDisplay().getRotation();
            float across = turned == android.view.Surface.ROTATION_90 ? -e.values[1] : turned == android.view.Surface.ROTATION_180 ? -e.values[0]
                    : turned == android.view.Surface.ROTATION_270 ? e.values[1] : e.values[0];
            ax += (across - ax) * 0.15f;
            az += (e.values[2] - az) * 0.15f;
            float w = sky.getWidth(), h = sky.getHeight(), power = repo.prefs.getInt("tiltPower", 2);
            // a tilt of about 25 degrees either way moves the picture as far as it can go
            float nx = Math.max(-1, Math.min(1, -ax / 4f)), ny = Math.max(-1, Math.min(1, az / 4f));
            sky.tilt(nx * w * 0.07f * power, ny * h * 0.04f * power);
        }
        public void onAccuracyChanged(android.hardware.Sensor s, int a) { }
    };

    private void startTilt() {
        stopTilt();
        if (!repo.prefs.getBoolean("tilt", false) || Ui.reduce) { sky.tilt(0, 0); sky.tiltOff(); return; }
        sky.tiltPower(repo.prefs.getInt("tiltPower", 2));
        sensors = (android.hardware.SensorManager) getSystemService(SENSOR_SERVICE);
        android.hardware.Sensor s = sensors == null ? null : sensors.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER);
        if (s != null) sensors.registerListener(tilter, s, android.hardware.SensorManager.SENSOR_DELAY_UI);
    }

    /** Shortcuts other apps asked to pin (Chrome's Install app, say) become tiles on the first screen. */
    private void adoptShortcuts() {
        String waiting = repo.prefs.getString("newShortcuts", "");
        if (waiting.isEmpty()) return;
        repo.prefs.edit().remove("newShortcuts").apply();
        for (String line : waiting.split("\n")) {
            String[] f = line.split("\u0001");
            if (f.length < 3) continue;
            try {
                widgets.addCard(new org.json.JSONObject().put("type", "shortcut").put("pkg", f[0]).put("id", f[1]).put("label", f[2]), 1);
            } catch (org.json.JSONException e) { throw new IllegalStateException(e); }
        }
    }

    private final Shake shaker = new Shake();
    private android.hardware.SensorManager shakeSensors;
    private final android.hardware.SensorEventListener shakeListener = new android.hardware.SensorEventListener() {
        public void onSensorChanged(android.hardware.SensorEvent e) {
            if (shaker.feed(android.os.SystemClock.uptimeMillis(), e.values[0], e.values[1], e.values[2])) {
                gesture(repo.prefs.getString("shakeAction", "none"));
            }
        }
        public void onAccuracyChanged(android.hardware.Sensor s, int a) { }
    };

    /** Shaking the phone does what you chose, while home is showing. */
    private void startShake() {
        stopShake();
        if (repo.prefs.getString("shakeAction", "none").equals("none")) return;
        shakeSensors = (android.hardware.SensorManager) getSystemService(SENSOR_SERVICE);
        android.hardware.Sensor s = shakeSensors == null ? null : shakeSensors.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER);
        if (s != null) shakeSensors.registerListener(shakeListener, s, android.hardware.SensorManager.SENSOR_DELAY_GAME);
    }

    private void stopShake() {
        if (shakeSensors != null) shakeSensors.unregisterListener(shakeListener);
        shakeSensors = null;
    }

    private void stopTilt() {
        if (sensors != null) sensors.unregisterListener(tilter);
        sensors = null;
    }

    @Override protected void onPause() {
        stopTilt();
        stopShake();
        super.onPause();
    }

    private boolean quietNow() {
        return repo.prefs.getBoolean("quietOn", false)
                && Quiet.active(Calendar.getInstance().get(Calendar.HOUR_OF_DAY), repo.prefs.getInt("quietFrom", 22), repo.prefs.getInt("quietTo", 7));
    }

    /** The saying or verse for today, if one is chosen. */
    private void drawDaily() {
        int kind = repo.prefs.getInt("dailyLine", 0);
        Calendar now = Calendar.getInstance();
        int day = now.get(Calendar.DAY_OF_YEAR);
        String line = Daily.line(kind, day);
        int hourNow = now.get(Calendar.HOUR_OF_DAY);
        if (repo.prefs.getBoolean("quietOn", false) && repo.prefs.getBoolean("quietNudge", true) && Quiet.windDown(hourNow, repo.prefs.getInt("quietFrom", 22))) {
            line = "It's " + Quiet.clock(hourNow) + ". Time to wind down.";
            dailyLine.setText(line);
            dailyLine.setVisibility(View.VISIBLE);
            return;
        }
        final int source = kind == 1 ? repo.prefs.getInt("verseSrc", 0) : kind == 2 ? repo.prefs.getInt("saySrc", 0) : 0;
        if (source > 0) {
            String own = repo.prefs.getString("sayUrl", "");
            final String key = kind + "|" + source + "|" + now.get(Calendar.YEAR) + "-" + day + (kind == 2 && source == 2 ? "|" + own.hashCode() : "");
            String cached = repo.prefs.getString("dailyCache", "");
            if (cached.startsWith(key + "\t")) line = cached.substring(key.length() + 1);
            else fetchDaily(kind, source, key, day, own);
        }
        dailyLine.setText(line);
        dailyLine.setVisibility(line.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private volatile boolean dailyBusy;
    private String dailyTried = "";
    private long dailyTriedAt;

    /** Gets today's online line once, keeps it, and redraws. Until then the built-in line shows. */
    private void fetchDaily(final int kind, final int source, final String key, final int day, final String own) {
        if (dailyBusy || key.equals(dailyTried) && System.currentTimeMillis() - dailyTriedAt < 600000L) return; // try again after ten minutes
        if (kind == 2 && source == 2 && !own.startsWith("https://")) return;
        dailyBusy = true;
        dailyTried = key;
        dailyTriedAt = System.currentTimeMillis();
        net.execute(new Runnable() {
            public void run() {
                String text = "";
                try {
                    if (kind == 1) {
                        text = Daily.verse(Daily.fetch("https://bible-api.com/" + java.net.URLEncoder.encode(Daily.ref(day), "UTF-8").replace("+", "%20")
                                + "?translation=kjv", 60000));
                    } else if (source == 1) text = Daily.zen(Daily.fetch("https://zenquotes.io/api/today", 20000));
                    else text = Daily.fromList(Daily.fetch(own, 100000), day);
                } catch (Exception ignored) { }
                if (!text.isEmpty()) repo.prefs.edit().putString("dailyCache", key + "\t" + text).apply();
                dailyBusy = false;
                final boolean got = !text.isEmpty();
                main.post(new Runnable() { public void run() { if (got && !isDestroyed()) drawDaily(); } });
            }
        });
    }

    /** Up to four people to ring with a tap or text with a hold. */
    private void drawPeople() {
        peopleRow.removeAllViews();
        List<String> who = Recent.list(repo.prefs.getString("favPeople", ""));
        if (repo.prefs.getBoolean("starredPeople", false) && checkSelfPermission(android.Manifest.permission.READ_CONTACTS)
                == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            if (starred == null || System.currentTimeMillis() - starredAt > 300000L) { // the contacts database is slow: look again every five minutes
                starred = new ArrayList<String>();
                starredAt = System.currentTimeMillis();
                try (android.database.Cursor c = getContentResolver().query(android.provider.ContactsContract.Contacts.CONTENT_URI,
                        new String[] {android.provider.ContactsContract.Contacts._ID, android.provider.ContactsContract.Contacts.DISPLAY_NAME},
                        android.provider.ContactsContract.Contacts.STARRED + "=1 AND " + android.provider.ContactsContract.Contacts.HAS_PHONE_NUMBER + "=1",
                        null, android.provider.ContactsContract.Contacts.DISPLAY_NAME)) {
                    while (c != null && c.moveToNext() && starred.size() < 4) {
                        try (android.database.Cursor n = getContentResolver().query(android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                                new String[] {android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER},
                                android.provider.ContactsContract.CommonDataKinds.Phone.CONTACT_ID + "=?", new String[] {c.getString(0)}, null)) {
                            if (n == null || !n.moveToFirst() || n.getString(0) == null) continue;
                            starred.add(c.getString(1).replace('\t', ' ') + "\t" + n.getString(0).replace('\t', ' '));
                        }
                    }
                } catch (RuntimeException ignored) { }
            }
            for (String entry : starred) {
                boolean have = false;
                for (String w : who) if (w.equals(entry) || w.endsWith(entry.substring(entry.indexOf('\t')))) have = true;
                if (!have && who.size() < 4) who.add(entry);
            }
        }
        final String habit = repo.prefs.getString("habitName", "");
        final boolean goalOn = repo.prefs.getInt("goalMin", 0) > 0 && repo.prefs.getBoolean("goalPill", true);
        peopleRow.setVisibility(who.isEmpty() && habit.isEmpty() && !goalOn ? View.GONE : View.VISIBLE);
        for (int i = 0; i < Math.min(4, who.size()); i++) {
            String[] part = who.get(i).split("\t");
            if (part.length < 2) continue;
            final String number = part[1];
            String first = part[0].trim().split(" ")[0];
            TextView p = Ui.pill(this, first, new View.OnClickListener() {
                public void onClick(View v) { start(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))); }
            });
            p.setSingleLine(true);
            p.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            p.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    start(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))));
                    return true;
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = Ui.dp(this, 8);
            peopleRow.addView(p, lp);
        }
        if (!habit.isEmpty()) {
            final TextView h = Ui.pill(this, habit + "  " + habitCount(), null);
            h.setSingleLine(true);
            h.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            h.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    repo.prefs.edit().putInt("habitCount", habitCount() + 1).putInt("habitDay", dayKey()).apply();
                    h.setText(habit + "  " + habitCount());
                    v.performHapticFeedback(0);
                }
            });
            h.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    repo.prefs.edit().putInt("habitCount", 0).putInt("habitDay", dayKey()).apply();
                    h.setText(habit + "  0");
                    return true;
                }
            });
            peopleRow.addView(h, new LinearLayout.LayoutParams(-2, -2));
        }
        if (goalOn && !repo.hasUsageAccess()) { // the goal quietly stops counting without it, so say so
            TextView off = Ui.pill(this, "\u26A0 Screen time is off. Tap to allow", new View.OnClickListener() {
                public void onClick(View v) { start(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
            });
            off.setSingleLine(true);
            off.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-2, -2);
            if (peopleRow.getChildCount() > 0) op.leftMargin = Ui.dp(this, 8);
            peopleRow.addView(off, op);
        } else if (goalOn) {
            final TextView g = Ui.pill(this, goalText.isEmpty() ? "Screen time" : goalText, new View.OnClickListener() {
                public void onClick(View v) { GoalSheet.show(MainActivity.this, repo); }
            });
            g.setSingleLine(true);
            g.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-2, -2);
            if (peopleRow.getChildCount() > 0) gp.leftMargin = Ui.dp(this, 8);
            peopleRow.addView(g, gp);
            if (System.currentTimeMillis() - goalAt > 120000) { // reading the usage history is slow, so once in two minutes
                worker.execute(new Runnable() {
                    public void run() {
                        try {
                            int[] s = repo.goalStats();
                            goalText = Goal.left(s[1], s[0]);
                            goalAt = System.currentTimeMillis();
                            main.post(new Runnable() { public void run() { g.setText(goalText); } });
                        } catch (RuntimeException ignored) { }
                    }
                });
            }
        }
    }

    /** Weight and 12 or 24 hour format, as chosen in Settings. */
    private void styleClock() {
        if (clockView == null) return;
        int style = Math.max(0, Math.min(3, repo.prefs.getInt("clockStyle", 0)));
        String[] faces = {"sans-serif-thin", "sans-serif-light", "sans-serif", "sans-serif-medium"};
        clockView.setTypeface(Typeface.create(faces[style], style == 3 ? Typeface.BOLD : Typeface.NORMAL));
        int fmt = repo.prefs.getInt("clockFormat", 0); // 0 follow the phone, 1 twelve hour, 2 twenty-four
        if (fmt == 0) { clockView.setFormat12Hour("h:mm"); clockView.setFormat24Hour("HH:mm"); }
        else { String f = fmt == 1 ? "h:mm" : "HH:mm"; clockView.setFormat12Hour(f); clockView.setFormat24Hour(f); }
    }

    private boolean gray;
    private String look = "";

    /** Picks up anything changed on the settings screen. */
    private boolean homeFree() { return repo.prefs.getBoolean("homeFree", false); }

    /** On your own arrangement the automatic apps step aside and the grid you fill takes the whole page. */
    private void homeLayout() {
        if (homeShelfScroll == null || cluster == null) return;
        boolean free = homeFree();
        cluster.setVisibility(free ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) homeShelfScroll.getLayoutParams();
        int want = free ? 0 : LinearLayout.LayoutParams.WRAP_CONTENT;
        float weight = free ? 1 : 0;
        if (lp.height != want || lp.weight != weight) {
            lp.height = want;
            lp.weight = weight;
            homeShelfScroll.setLayoutParams(lp);
        }
        if (free) {
            homeShelfScroll.setVisibility(View.VISIBLE);
            boolean empty = widgets.count(0) == 0;
            rankCard.setText("Your home is yours to arrange.\nHold anywhere to add apps, folders and widgets.");
            rankCard.setVisibility(empty ? View.VISIBLE : View.GONE);
        }
    }

    private void applyLook() {
        pager.wrap = repo.prefs.getBoolean("wrapPages", false);
        homeLayout();
        if (pager.getChildCount() > 1) applyScreens();
        dockLayout();
        Frost.on = repo.prefs.getBoolean("frost", true);
        Dots.show = repo.prefs.getBoolean("dots", true);
        Dots.counts = repo.prefs.getBoolean("badgeCounts", false);
        Ui.load(repo.prefs);
        wasQuiet = quietNow();
        gray = wasQuiet && repo.prefs.getBoolean("quietGray", true);
        if (!repo.prefs.getBoolean("accentPic", false) || repo.prefs.getInt("accentChoice", 0) != 0) Ui.ACCENT = Ui.chosen(repo.prefs.getInt("accentChoice", 0));
        String bg = background();
        sky.gray(gray);
        sky.focus(repo.prefs.getInt("cropX", 50) / 100f, repo.prefs.getInt("cropY", 50) / 100f);
        screen();
        String now = bg + (Walls.isWide(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels) ? "w" : "t")
                + repo.prefs.getString("sources", "") + walls.stamp() + repo.prefs.getLong("picked", 0)
                + repo.prefs.getInt("wallBlur", 0) + repo.prefs.getBoolean("accentPic", false) + repo.prefs.getBoolean("picHidden", false);
        sky.dim(dimNow());
        styleClock();
        drawDaily();
        drawCountdown();
        drawPeople();
        if (!now.equals(look)) {
            look = now;
            if ((bg.equals("repo") || bg.equals("photo")) && !repo.prefs.getBoolean("picHidden", false)) showPhoto();
            else sky.photo(null);
        }
        if (bg.equals("repo") && repo.prefs.getBoolean("wallAsk", false)) {
            repo.prefs.edit().remove("wallAsk").apply();
            fetch(false);
        }
        Dots.redraw(getWindow().getDecorView());
    }

    private void showPhoto() {
        screen();
        net.execute(new Runnable() {
            public void run() {
                int w = getResources().getDisplayMetrics().widthPixels, h = getResources().getDisplayMetrics().heightPixels;
                android.graphics.Bitmap raw = background().equals("photo") ? walls.picked(w, h) : walls.current(w, h);
                if (repo.prefs.getBoolean("accentPic", false) && raw != null) {
                    int colour = Icons.accentOf(raw);
                    Ui.ACCENT = colour;
                    repo.prefs.edit().putInt("accentColor", colour).apply();
                } else if (!repo.prefs.getBoolean("accentPic", false)) {
                    Ui.ACCENT = Ui.DEFAULT_ACCENT;
                }
                if (repo.prefs.getInt("accentChoice", 0) != 0) Ui.ACCENT = Ui.chosen(repo.prefs.getInt("accentChoice", 0)); // a colour you picked wins
                if (raw != null) {
                    android.graphics.Bitmap tiny = android.graphics.Bitmap.createScaledBitmap(raw, 24, 24, true);
                    int[] px = new int[24 * 24];
                    tiny.getPixels(px, 0, 24, 0, 0, 24, 24);
                    repo.prefs.edit().putInt("picMean", Tone.mean(px)).apply();
                }
                final android.graphics.Bitmap b = Walls.blur(raw, repo.prefs.getInt("wallBlur", 0));
                main.post(new Runnable() {
                    public void run() {
                        if (!isDestroyed() && (background().equals("repo") || background().equals("photo"))
                                && !repo.prefs.getBoolean("picHidden", false)) { sky.photo(b); sky.dim(dimNow()); }
                    }
                });
            }
        });
    }

    private long lastTry;

    /** Gets the next photo. Quiet runs happen on their own, at most every 15 minutes if they fail. */
    private void fetch(final boolean quiet) {
        long gap = repo.prefs.getInt("wallEvery", 24) < 0 ? 30_000 : 900_000; // each unlock may come soon after the last
        if (fetching || (quiet && (System.currentTimeMillis() - lastTry < gap || walls.holdBack()))) return;
        fetching = true;
        screen();
        lastTry = System.currentTimeMillis();
        if (!quiet) Toast.makeText(this, "Getting a picture\u2026", Toast.LENGTH_SHORT).show();
        net.execute(new Runnable() {
            public void run() {
                String error = null;
                try { walls.next(); } catch (Throwable e) { error = e instanceof OutOfMemoryError ? "That picture is too large" : String.valueOf(e.getMessage()); }
                final String failed = error;
                final boolean ok = error == null;
                main.post(new Runnable() {
                    public void run() {
                        fetching = false;
                        if (isDestroyed()) return;
                        if (failed == null) showPhoto();
                        else if (!quiet) Toast.makeText(MainActivity.this, "Background: " + failed, Toast.LENGTH_LONG).show();
                    }
                });
                try { if (ok) walls.prefetch(); } catch (Throwable ignored) { } // the one after, ready for next time
            }
        });
    }

    /** The next alarm, if it is within a day. */
    private void drawAlarm() {
        android.app.AlarmManager.AlarmClockInfo next = ((android.app.AlarmManager) getSystemService(ALARM_SERVICE)).getNextAlarmClock();
        boolean soon = repo.prefs.getBoolean("showAlarm", true) && next != null
                && next.getTriggerTime() - System.currentTimeMillis() < 24 * 3600000L;
        boolean apart = headerStyle() == 1; // in the tidy header the alarm shares the greeting's line
        alarm.setVisibility(soon && apart ? View.VISIBLE : View.GONE);
        if (!soon) {
            alarmText = "";
            greet();
            return;
        }
        String from = next.getShowIntent() == null ? null : next.getShowIntent().getCreatorPackage();
        // The calendar registers its event reminders as alarms. They aren't ones you set, and the events are listed below.
        if ("com.android.providers.calendar".equals(from)) {
            alarm.setVisibility(View.GONE);
            alarmText = "";
            greet();
            return;
        }
        String text = "\u23F0  " + android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(next.getTriggerTime()));
        // Android reports the next alarm from any app, so say whose it is when it isn't the clock's.
        if (from != null && !from.toLowerCase(java.util.Locale.ROOT).contains("clock")) text += "  \u00B7  " + appName(from);
        alarm.setText(text);
        alarmText = text;
        greet();
    }

    private String appName(String pkg) {
        for (AppInfo a : repo.apps) if (a.component.getPackageName().equals(pkg)) return a.label;
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    /** Opens whatever set the alarm, or the clock. */
    private void openAlarm() {
        android.app.AlarmManager.AlarmClockInfo next = ((android.app.AlarmManager) getSystemService(ALARM_SERVICE)).getNextAlarmClock();
        if (next != null && next.getShowIntent() != null) {
            try {
                next.getShowIntent().send();
                return;
            } catch (android.app.PendingIntent.CanceledException ignored) { }
        }
        start(new Intent(AlarmClock.ACTION_SHOW_ALARMS));
    }

    private void drawRain() {
        String text = null;
        if (repo.prefs.getBoolean("rainWarn", true) && WeatherCard.allowed(this)
                && System.currentTimeMillis() - repo.prefs.getLong("wxTime", 0) < 6 * 3600000L) {
            Forecast f = WeatherCard.forecast(repo.prefs);
            if (f != null) {
                text = f.warning(java.time.LocalDateTime.now(), java.time.format.DateTimeFormatter.ofPattern(
                        android.text.format.DateFormat.is24HourFormat(this) ? "HH:mm" : "h a"));
            }
        }
        rain.setText(text);
        Forecast now = System.currentTimeMillis() - repo.prefs.getLong("wxTime", 0) < 2 * 3600000L
                ? WeatherCard.forecast(repo.prefs) : null;
        sky.sky(repo.prefs.getBoolean("skyMotion", true), now == null ? 1 : now.code);
        rain.setVisibility(text == null ? View.GONE : View.VISIBLE);
    }

    private void drawAgenda() {
        if (!repo.prefs.getBoolean("agenda", false)) {
            agenda.removeAllViews();
            return;
        }
        worker.execute(new Runnable() {
            public void run() {
                List<Agenda.Event> found;
                try { found = Agenda.upcoming(MainActivity.this, headerStyle() == 1 ? 3 : headerStyle() == 2 ? 1 : 2); } catch (RuntimeException e) { found = new ArrayList<Agenda.Event>(); }
                final List<Agenda.Event> events = found;
                main.post(new Runnable() {
                    public void run() {
                        agenda.removeAllViews();
                        for (final Agenda.Event e : events) {
                            TextView t = Ui.legible(Ui.text(MainActivity.this, e.text, 14, 0xE6FFFFFF));
                            t.setSingleLine(true);
                            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                            t.setPadding(0, Ui.dp(MainActivity.this, Ui.by(1, 4, 6)), 0, 0);
                            t.setOnClickListener(new View.OnClickListener() {
                                public void onClick(View v) {
                                    start(new Intent(Intent.ACTION_VIEW, android.content.ContentUris.withAppendedId(
                                            CalendarContract.Events.CONTENT_URI, e.id))
                                            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
                                            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end));
                                }
                            });
                            agenda.addView(t);
                        }
                    }
                });
            }
        });
    }

    @Override public void doubleTap() {
        gesture(repo.prefs.getString("doubleTapAction", repo.prefs.getBoolean("doubleTap", false) ? "lock" : "none"));
    }

    static final int REQ_VOICENOTE = 73;

    /** Android's speech screen; what it hears is kept as a note. */
    private void startVoiceNote() {
        try {
            startActivityForResult(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say your note"), REQ_VOICENOTE);
        } catch (RuntimeException e) {
            Toast.makeText(this, "No speech recogniser on this phone", Toast.LENGTH_SHORT).show();
        }
    }

    /** A note card on the first screen, and a Markdown file in the vault folder if one is chosen. */
    private void keepNote(final String text, final String tag) {
        try {
            widgets.addCard(new org.json.JSONObject().put("type", "note").put("text", text).put("color", 0), 1);
        } catch (org.json.JSONException e) {
            throw new IllegalStateException(e);
        }
        if (!Vault.ready(repo.prefs)) {
            Toast.makeText(this, "Note saved", Toast.LENGTH_SHORT).show();
            return;
        }
        worker.execute(new Runnable() {
            public void run() {
                final boolean ok = Vault.save(MainActivity.this, repo.prefs, text, tag);
                main.post(new Runnable() {
                    public void run() {
                        Toast.makeText(MainActivity.this, ok ? "Note saved, and in your vault" : "Saved on home, but the vault folder didn't take it", Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void gesture(String action) {
        if (action.equals("shade")) statusBar("expandNotificationsPanel");
        else if (action.equals("quick")) statusBar("expandSettingsPanel");
        else if (action.equals("search")) openSearch();
        else if (action.equals("flashlight")) Torch.toggle(this);
        else if (action.equals("panel")) quickPanel();
        else if (action.equals("recent")) recentPanel();
        else if (action.equals("profile")) switchProfile();
        else if (action.equals("drawer")) openDrawer(true);
        else if (action.equals("voicenote")) startVoiceNote();
        else if (action.equals("assistant")) {
            try { start(new Intent(Intent.ACTION_ASSIST)); } catch (RuntimeException e) { start(new Intent(Intent.ACTION_VOICE_COMMAND)); }
        } else if (action.equals("camera")) start(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
        else if (action.equals("settings")) settings();
        else if (action.equals("digest")) DigestSheet.show(this, repo);
        else if (action.equals("goal")) GoalSheet.show(this, repo);
        else if (action.equals("week")) {
            if (!repo.hasUsageAccess()) Toast.makeText(this, "Turn on usage access first (Home screen settings)", Toast.LENGTH_LONG).show();
            else WeekSheet.show(this, repo);
        } else if (action.equals("alarms")) start(new Intent(AlarmClock.ACTION_SHOW_ALARMS));
        else if (action.equals("calendar")) {
            start(new Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon()
                    .appendPath("time").appendPath(String.valueOf(System.currentTimeMillis())).build()));
        } else if (action.equals("lock")) {
            if (!LockService.lock()) Toast.makeText(this, "Turn on Ember's screen lock service in Settings", Toast.LENGTH_LONG).show();
        } else if (action.startsWith("app:")) {
            AppInfo a = repo.get(action.substring(4));
            if (a != null) repo.launch(a, null);
        }
    }

    /** Pick one of the saved looks and profiles from anywhere. */
    private void switchProfile() {
        List<String> names = Looks.names(repo.prefs);
        if (names.isEmpty()) {
            Toast.makeText(this, "Save a look first in Settings, Look", Toast.LENGTH_LONG).show();
            return;
        }
        Sheet s = new Sheet(this, "Switch look");
        String now = repo.prefs.getString("lookNow", "");
        for (final String name : names) {
            s.item((name.equals(now) ? "\u2713  " : "") + name, new Runnable() {
                public void run() {
                    Looks.apply(repo.prefs, name);
                    repo.prefs.edit().putString("lookNow", name).apply();
                    Ui.load(repo.prefs);
                    recreate();
                }
            });
        }
        s.show();
    }

    /** A small sheet of the apps you chose, one gesture away from anywhere. */
    private void recentPanel() {
        java.util.List<AppInfo> list = repo.recentApps();
        if (list.isEmpty()) {
            Toast.makeText(this, "Nothing opened from Ember yet", Toast.LENGTH_SHORT).show();
            return;
        }
        Sheet s = new Sheet(this, "Recent apps");
        s.apps(list, new Sheet.Apps() {
            public void open(AppInfo app, View v) { repo.launch(app, v); }
            public void hold(AppInfo app, View v) { repo.launch(app, v); }
        });
        s.show();
    }

    private void quickPanel() {
        java.util.List<AppInfo> list = new java.util.ArrayList<AppInfo>();
        for (String k : repo.set("panelApps")) {
            AppInfo a = repo.get(k);
            if (a != null) list.add(a);
        }
        if (list.isEmpty()) {
            Toast.makeText(this, "Choose the panel's apps in Settings, Gestures", Toast.LENGTH_LONG).show();
            return;
        }
        java.util.Collections.sort(list, new java.util.Comparator<AppInfo>() {
            public int compare(AppInfo x, AppInfo y) { return x.label.compareToIgnoreCase(y.label); }
        });
        Sheet s = new Sheet(this, "Quick apps");
        s.apps(list, new Sheet.Apps() {
            public void open(AppInfo app, View v) { repo.launch(app, v); }
            public void hold(AppInfo app, View v) { repo.launch(app, v); }
        });
        s.show();
    }

    private void statusBar(String method) {
        try {
            Object bar = getSystemService("statusbar");
            bar.getClass().getMethod(method).invoke(bar);
        } catch (Exception ignored) { }
    }

    private void settings() { start(new Intent(this, SettingsActivity.class)); }

    private void rankingHelp() {
        Sheet s = new Sheet(this, "Smart ranking");
        s.item(null, "1. Open usage access", "Find Ember and turn it on", new Runnable() {
            public void run() { start(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
        });
        s.item(null, "Switch greyed out or blocked?", "Open App info, then \u22EE, Allow restricted settings, and repeat step 1",
                new Runnable() {
            public void run() {
                start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            }
        });
        s.show();
    }

    /** Newly installed apps get search tags from the model, once tagging has been used. */
    private void tagNew() {
        if (!repo.prefs.getBoolean("aiTagged", false) || !repo.prefs.getBoolean("aiTagAuto", true) || !Brain.ready(this)) return;
        if (System.currentTimeMillis() - repo.prefs.getLong("aiTagFailed", 0) < 3600000L) return;
        java.util.List<AppInfo> todo = AutoTag.untagged(repo);
        if (todo.isEmpty()) return;
        AutoTag.run(this, repo.prefs, todo, 40, new AutoTag.Done() {
            public void done(int tagged, String problem) {
                if (problem != null) repo.prefs.edit().putLong("aiTagFailed", System.currentTimeMillis()).apply();
                else if (!isDestroyed() && tagged > 0) { drawer.filter(); widgets.refreshCards(true); }
            }
        });
    }

    /** Once a month, if asked to, says how many apps have gone unused. */
    private void tidyNudge() {
        if (!repo.prefs.getBoolean("tidyNudge", false) || !repo.hasUsageAccess()) return;
        if (System.currentTimeMillis() - repo.prefs.getLong("tidyAt", 0) < 30L * 86400000L) return;
        final int n = Tidy.find(repo, 60).size();
        if (n < 3) return;
        repo.prefs.edit().putLong("tidyAt", System.currentTimeMillis()).apply();
        Sheet s = new Sheet(this, n + " apps you haven't opened in 60 days");
        s.item(null, "Review them", "Remove, hide or keep each one", new Runnable() {
            public void run() { Tidy.show(MainActivity.this, repo, 60); }
        });
        s.item("Not now", new Runnable() { public void run() { } });
        s.show();
    }

    /** Newly installed apps get a folder from the model, if smart folders are in use. */
    private void sortNew() {
        if (!repo.prefs.getBoolean("aiSorted", false) || !repo.prefs.getBoolean("aiAuto", true)) return;
        if (System.currentTimeMillis() - repo.prefs.getLong("aiFailed", 0) < 3600000L) return;
        SmartSort.run(this, repo, true, new SmartSort.Done() {
            public void done(int sorted, String problem) {
                if (problem != null) repo.prefs.edit().putLong("aiFailed", System.currentTimeMillis()).apply();
                else if (!isDestroyed()) {
                    if (drawerOpen) drawer.filter();
                    refresh();
                }
            }
        });
    }

    private void reload() {
        worker.execute(new Runnable() {
            public void run() {
                try { repo.load(); } catch (RuntimeException broken) { /* keep what was loaded; the next change reloads */ }
                main.post(new Runnable() {
                    public void run() {
                        if (isDestroyed()) return;
                        if (drawerOpen) drawer.filter();
                        widgets.refreshCards(true);
                        refresh();
                        sortNew();
                        tagNew();
                        tidyNudge();
                    }
                });
            }
        });
    }

    /** Re-ranks the embers and redraws the dock. */
    private void refresh() {
        worker.execute(new Runnable() {
            public void run() {
                final List<Double> scores = new ArrayList<Double>();
                // What the user placed comes first, in their order; the rest of the places go to the most used apps.
                List<AppInfo> pins = new ArrayList<AppInfo>();
                java.util.Set<String> away = repo.focused();
                away.addAll(repo.set("privateApps"));
                for (String key : repo.homePins()) {
                    AppInfo pinned = repo.get(key);
                    if (pinned != null && !away.contains(key)) pins.add(pinned);
                }
                List<Double> used = new ArrayList<Double>();
                List<AppInfo> best = repo.suggestions(Math.max(0, repo.prefs.getInt("count", Ui.appsOnHome() * (builtOpen && pager.span == 1 ? 3 : 2) / 2) - pins.size()), used);
                double most = 1;
                for (Double d : used) most = Math.max(most, d);
                for (int i = 0; i < pins.size(); i++) scores.add(most);
                scores.addAll(used);
                final boolean none = best.isEmpty();
                pins.addAll(best);
                final List<AppInfo> top = pins;
                final java.util.Map<String, Double> all = repo.lastScores; // worked out by suggestions() just now
                final boolean access = repo.hasUsageAccess();
                main.post(new Runnable() {
                    public void run() {
                        if (isDestroyed()) return;
                        cluster.style(repo.prefs.getInt("homeStyle", ClusterView.GRID));
                        cluster.glow(repo.prefs.getBoolean("bubbleGlow", true));
                        cluster.columns = repo.prefs.getInt("columns", Ui.columns() + (builtOpen && pager.span == 1 ? 2 : 0));
                        StringBuilder swipes = new StringBuilder();
                        for (AppInfo a : top) {
                            swipes.append(repo.prefs.getString("swipe:" + a.key, "")).append(';');
                            if (a.inside != null) for (AppInfo in : a.inside) swipes.append(in.key);
                            swipes.append(a.label);
                        }
                        cluster.swipeKeys = swipes.toString();
                        cluster.show(top, scores, MainActivity.this);
                        if (!homeFree()) rankCard.setVisibility(access ? View.GONE : View.VISIBLE);
                        if (!homeFree()) rankCard.setText(none
                                ? "Ember can\u2019t see which apps you use yet.\nTap to turn on smart ranking."
                                : "Only counting apps opened from Ember. Tap to fix.");
                        drawer.data(all);
                        drawDock();
                        drawPages();
                    }
                });
            }
        });
    }

    private boolean dockUp, edgeDown, edgeSwallow;
    private float edgeY;

    /** The dock waits out of sight until you swipe up from the bottom edge. */
    private boolean dockFloat() { return repo.prefs.getInt("dockMode", 0) == 1 && repo.prefs.getBoolean("dockShow", true); }

    private LinearLayout.LayoutParams dockParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(Ui.side(this, 12), Ui.dp(this, 2), Ui.side(this, 12), Ui.dp(this, 10));
        return p;
    }

    /** The dock's own look: frosted glass, no background or a solid bar, with square, soft or round corners. */
    private void dockStyle() {
        int style = repo.prefs.getInt("dockStyle", 0), corners = repo.prefs.getInt("dockCorners", 2);
        float r = corners == 0 ? 8 : corners == 1 ? 20 : 32;
        if (style == 1) dock.setBackground(null);
        else if (style == 2) dock.setBackground(Ui.round(this, 0xF2000000 | (Ui.pSurface() & 0xFFFFFF), r));
        else dock.setBackground(new Frost(dock, r, 0x24FFFFFF));
    }

    /** Puts the dock where the chosen dock style wants it. */
    private void dockLayout() {
        if (dock == null || content == null) return;
        dockStyle();
        boolean float1 = dockFloat();
        if (dockUp && float1) return;
        dockUp = false;
        if (dock.getParent() == rootView) {
            rootView.removeView(dock);
            content.addView(dock, dockParams());
        }
        dock.setTranslationY(0);
        dock.setVisibility(repo.prefs.getBoolean("dockShow", true) && !float1 ? View.VISIBLE : View.GONE);
    }

    private void raiseDock() {
        if (!dockFloat() || dockUp) return;
        dockUp = true;
        Ui.tick(dock, 0);
        content.removeView(dock);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        p.setMargins(Ui.side(this, 12), 0, Ui.side(this, 12), content.getPaddingBottom() + Ui.dp(this, 10));
        rootView.addView(dock, p);
        dock.setVisibility(View.VISIBLE);
        dock.setTranslationY(Ui.dp(this, 140));
        dock.animate().translationY(0).setDuration(Ui.ms(260)).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        dock.removeCallbacks(lowerDock);
        dock.postDelayed(lowerDock, 5000);
    }

    private final Runnable lowerDock = new Runnable() {
        public void run() {
            if (!dockUp) return;
            dock.animate().translationY(Ui.dp(MainActivity.this, 160)).setDuration(Ui.ms(200)).withEndAction(new Runnable() {
                public void run() { dockUp = false; dockLayout(); }
            }).start();
        }
    };

    private TextView dockInfo;
    private String dockEvent = "";

    /** The dock's own small widget: the time and date, the battery, or the next calendar event. */
    private void updateDockInfo() {
        int kind = repo.prefs.getInt("dockInfo", 0);
        if (dockInfo == null || kind == 0) return;
        if (kind == 1) {
            java.util.Date now = new java.util.Date();
            dockInfo.setText(android.text.format.DateFormat.getTimeFormat(this).format(now) + "\n"
                    + new java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.getDefault()).format(now));
        } else if (kind == 2) {
            BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
            int level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            dockInfo.setText((level > 0 ? level + "%" : "Battery") + "\n" + (bm.isCharging() ? "Charging" : "On battery"));
        } else if (kind == 4) {
            if (!WeatherCard.allowed(this)) {
                dockInfo.setText("Weather\ntap to allow");
                return;
            }
            Forecast f = WeatherCard.forecast(repo.prefs);
            dockInfo.setText(f == null ? "Weather\ngetting it\u2026" : f.temp + "\u00B0 " + Weather.symbol(f.code, f.day) + "\n" + Weather.words(f.code));
            WeatherCard.refresh(this, repo.prefs);
            main.postDelayed(new Runnable() { // the new forecast arrives a moment later
                public void run() {
                    Forecast g = WeatherCard.forecast(repo.prefs);
                    if (g != null && dockInfo != null && repo.prefs.getInt("dockInfo", 0) == 4 && !isDestroyed()) {
                        dockInfo.setText(g.temp + "\u00B0 " + Weather.symbol(g.code, g.day) + "\n" + Weather.words(g.code));
                    }
                }
            }, 6000);
        } else if (kind == 5) {
            if (!WeatherCard.allowed(this)) {
                dockInfo.setText("Sun times\ntap to allow");
                return;
            }
            Forecast f = WeatherCard.forecast(repo.prefs);
            String sun = f == null ? null : f.sun(java.time.LocalDateTime.now());
            dockInfo.setText(sun == null ? "Sun times\ngetting them\u2026" : sun);
            WeatherCard.refresh(this, repo.prefs);
            main.postDelayed(new Runnable() {
                public void run() {
                    Forecast g = WeatherCard.forecast(repo.prefs);
                    String s = g == null ? null : g.sun(java.time.LocalDateTime.now());
                    if (s != null && dockInfo != null && repo.prefs.getInt("dockInfo", 0) == 5 && !isDestroyed()) dockInfo.setText(s);
                }
            }, 6000);
        } else {
            dockInfo.setText(dockEvent.isEmpty() ? (Agenda.allowed(this) ? "No events\nsoon" : "Calendar\nnot allowed") : dockEvent);
            if (!Agenda.allowed(this)) return;
            net.execute(new Runnable() {
                public void run() {
                    String text = "";
                    try {
                        List<Agenda.Event> next = Agenda.upcoming(MainActivity.this, 1);
                        if (!next.isEmpty()) text = next.get(0).text.replace(" \u00B7 ", "\n");
                    } catch (RuntimeException ignored) { }
                    final String found = text;
                    main.post(new Runnable() {
                        public void run() {
                            if (isDestroyed() || found.equals(dockEvent)) return;
                            dockEvent = found;
                            if (dockInfo != null) dockInfo.setText(found.isEmpty() ? "No events\nsoon" : found);
                        }
                    });
                }
            });
        }
    }

    private void drawDock() {
        dock.removeAllViews();
        dockInfo = null;
        boolean showDock = repo.prefs.getBoolean("dockShow", true);
        dock.setVisibility(showDock && (!dockFloat() || dockUp) ? View.VISIBLE : View.GONE);
        if (!showDock) return;
        int placed = 0, most = repo.prefs.getInt("dockMax", 5);
        if (repo.prefs.getInt("dockMode", 0) == 2 && builtOpen && pager.span == 2) most = Math.max(most, 8); // a taskbar on the big screen
        java.util.Set<String> hidden = repo.focused();
        hidden.addAll(repo.set("privateApps"));
        final int infoKind = repo.prefs.getInt("dockInfo", 0);
        if (infoKind != 0) {
            dockInfo = Ui.text(this, "", 12, Ui.INK);
            dockInfo.setGravity(Gravity.CENTER);
            dockInfo.setMaxLines(3);
            dockInfo.setEllipsize(android.text.TextUtils.TruncateAt.END);
            dockInfo.setTextSize(13);
            dockInfo.setLineSpacing(0, 0.95f);
            dockInfo.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
            dockInfo.setBackground(Ui.ripple(Ui.glass(this, 26))); // the same shape as the All apps button
            dockInfo.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    try {
                        if (infoKind == 1) start(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS));
                        else if (infoKind == 2) start(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY));
                        else if (infoKind == 4 || infoKind == 5) {
                            if (WeatherCard.allowed(MainActivity.this)) start(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=weather")));
                            else requestPermissions(new String[] {android.Manifest.permission.ACCESS_COARSE_LOCATION}, WeatherCard.REQ_LOCATION);
                        }
                        else start(new Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time")));
                    } catch (RuntimeException ignored) { }
                }
            });
        }
        final boolean swapped = repo.prefs.getBoolean("dockAllLeft", false);
        ImageView all = new ImageView(this);
        all.setImageDrawable(new AllAppsIcon());
        all.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        all.setContentDescription("All apps");
        all.setBackground(Ui.ripple(Ui.glass(this, 26)));
        all.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openDrawer(false); }
        });
        Ui.springy(all);
        if (swapped) dockSlot(all);
        else addDockInfo();
        for (String key : repo.dock()) {
            final AppInfo a = repo.get(key);
            if (a == null || hidden.contains(key) || placed >= most) continue;
            placed++;
            ImageView i = new ImageView(this);
            i.setImageDrawable(new Dots.Icon(a));
            i.setContentDescription(a.label);
            i.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { open(a, v); }
            });
            i.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) { hold(a, v); return true; }
            });
            Ui.springy(i);
            Runnable second = swipeFor(a);
            if (second != null) i.setOnTouchListener(new Swiper(second));
            dockSlot(i);
        }
        if (swapped) addDockInfo();
        else dockSlot(all);
    }

    /** The dock's widget, when one is chosen, at the end the All apps button isn't. */
    private void addDockInfo() {
        if (dockInfo == null) return;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1.8f);
        p.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        dock.addView(dockInfo, p);
        updateDockInfo();
    }

    private void dockSlot(View v) {
        FrameLayout slot = new FrameLayout(this);
        slot.addView(v, new FrameLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52), Gravity.CENTER));
        dock.addView(slot, new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1));
    }

    private void drawDots() {
        dots.removeAllViews();
        int stops = pager.stops();
        dots.setContentDescription("Page " + (pager.stopOf(pager.page) + 1) + " of " + stops);
        for (int i = 0; stops > 1 && i < stops; i++) {
            View d = new View(this);
            boolean on = i == pager.stopOf(pager.page);
            d.setBackground(Ui.round(this, on ? Ui.INK : 0x66FFFFFF, 4));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, on ? 18 : 6), Ui.dp(this, 6));
            p.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            dots.addView(d, p);
            if (on && !Ui.reduce) { // the current dot stretches out of the one before
                d.setPivotX(0);
                d.setScaleX(0.33f);
                d.animate().scaleX(1).setDuration(Ui.ms(260)).setInterpolator(new android.view.animation.OvershootInterpolator(2)).start();
            }
        }
    }

    @Override public void page(int p) {
        widgets.stopEditing();
        drawDots();
        if (Ui.reduce || !Ui.arrive) return;
        View now = pager.getChildAt(p);
        if (now != null && !(now instanceof ClusterView)) Ui.cascade(Ui.parts(now), Ui.dp(this, 22), 45);
        int n = dock.getChildCount(); // the dock hops, one icon after another
        for (int i = 0; i < n; i++) {
            View slot = dock.getChildAt(i);
            slot.animate().cancel();
            slot.setTranslationY(0);
            slot.animate().translationY(-Ui.dp(this, 7)).setStartDelay(i * 30L).setDuration(Ui.ms(110)).withEndAction(new Runnable() {
                public void run() { }
            }).start();
            slot.animate().setListener(null);
        }
        dock.postDelayed(new Runnable() {
            public void run() {
                for (int i = 0; i < dock.getChildCount(); i++)
                    dock.getChildAt(i).animate().translationY(0).setStartDelay(i * 30L).setDuration(Ui.ms(320))
                            .setInterpolator(new android.view.animation.OvershootInterpolator(3)).start();
            }
        }, Ui.ms(170));
    }

    @Override public void scrolled(float position) { sky.shift(position); }

    @Override public void open(AppInfo a, View v) {
        if (a.inside != null) {
            Sheet.Apps inside = new Sheet.Apps() {
                public void open(AppInfo app, View from) { repo.launch(app, null); }
                public void hold(AppInfo app, View from) { menu(app, null); }
            };
            if (repo.prefs.getInt("folderOpen", 0) == 1) FolderScreen.show(this, a.label, a.inside, v, inside);
            else new Sheet(this, a.label).beside(v).apps(a.inside, inside).show();
            return;
        }
        repo.launch(a, v);
    }

    @Override public void hold(AppInfo a, View v) {
        android.view.accessibility.AccessibilityManager reader =
                (android.view.accessibility.AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        if (reader != null && reader.isTouchExplorationEnabled()) {
            menu(a, v);
            return;
        }
        underFinger = true;
        menu(a, v);
        underFinger = false;
        heldApp = a;
        heldView = v;
        heldX = touchX;
        heldY = touchY;
    }

    private boolean underFinger;
    private Sheet shownMenu, heldMenu;
    private AppInfo heldApp;
    private View heldView;
    private float touchX, touchY, heldX, heldY;

    private void showMenu(Sheet s) {
        if (underFinger) {
            s.underFinger();
            heldMenu = s;
        }
        shownMenu = s;
        s.show();
    }

    /** While a held icon's menu is up, moving the finger swaps the menu for a drag. */
    private android.view.ScaleGestureDetector pinch;
    private float pinched = 1;
    private boolean squeezing;

    private boolean twoOn, edgeTry, edgeFired;
    private float twoX0, twoY0, twoGap0, edgeX0;

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        final String twoUp = repo.prefs.getString("twoUpAction", "none"), twoDown = repo.prefs.getString("twoDownAction", "none");
        final String edgeAct = repo.prefs.getString("edgeAction", "none");
        if (!drawerOpen) {
            int act = e.getActionMasked();
            if (!twoUp.equals("none") || !twoDown.equals("none")) {
                if (act == android.view.MotionEvent.ACTION_DOWN) twoOn = false;
                if (act == android.view.MotionEvent.ACTION_POINTER_DOWN && e.getPointerCount() == 2) {
                    twoOn = true;
                    twoX0 = (e.getX(0) + e.getX(1)) / 2;
                    twoY0 = (e.getY(0) + e.getY(1)) / 2;
                    twoGap0 = Math.max(1, (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)));
                }
                if (twoOn && (act == android.view.MotionEvent.ACTION_POINTER_UP || act == android.view.MotionEvent.ACTION_UP) && e.getPointerCount() >= 2) {
                    twoOn = false;
                    float gap = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
                    int dir = TwoFinger.swipe((e.getX(0) + e.getX(1)) / 2 - twoX0, (e.getY(0) + e.getY(1)) / 2 - twoY0, gap / twoGap0, Ui.dp(this, 90));
                    if (dir != 0) gesture(dir < 0 ? twoUp : twoDown);
                }
            }
            if (!edgeAct.equals("none")) { // a swipe in from the screen edge, in the middle of its height
                android.util.DisplayMetrics m = getResources().getDisplayMetrics();
                boolean left = repo.prefs.getInt("edgeSide", 0) == 1;
                if (act == android.view.MotionEvent.ACTION_DOWN) {
                    edgeFired = false;
                    float x = e.getRawX(), y = e.getRawY();
                    edgeTry = (left ? x < Ui.dp(this, 18) : x > m.widthPixels - Ui.dp(this, 18)) && y > m.heightPixels * 0.25f && y < m.heightPixels * 0.85f;
                    edgeX0 = x;
                } else if (act == android.view.MotionEvent.ACTION_MOVE && edgeTry && (left ? e.getRawX() - edgeX0 : edgeX0 - e.getRawX()) > Ui.dp(this, 36)) {
                    edgeTry = false;
                    edgeFired = true;
                    android.view.MotionEvent off = android.view.MotionEvent.obtain(e);
                    off.setAction(android.view.MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(off);
                    off.recycle();
                    gesture(edgeAct);
                }
                if (edgeFired) {
                    if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL) edgeFired = false;
                    return true;
                }
            }
        }
        if ((repo.prefs.getBoolean("pinchScreens", true) || !twoUp.equals("none") || !twoDown.equals("none")) && !drawerOpen) {
            if (pinch == null) {
                pinch = new android.view.ScaleGestureDetector(this, new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScaleBegin(android.view.ScaleGestureDetector d) { pinched = 1; return true; }
                    @Override public boolean onScale(android.view.ScaleGestureDetector d) { pinched *= d.getScaleFactor(); return true; }
                    @Override public void onScaleEnd(android.view.ScaleGestureDetector d) {
                        if (pinched < 0.75f && !drawerOpen && repo.prefs.getBoolean("pinchScreens", true)) organize(); // zoom out to every screen
                    }
                });
            }
            pinch.setQuickScaleEnabled(false); // a double-tap and drag is not a pinch
            int act = e.getActionMasked();
            if (act == android.view.MotionEvent.ACTION_DOWN) squeezing = false;
            if (act == android.view.MotionEvent.ACTION_POINTER_DOWN && !squeezing) {
                squeezing = true; // two fingers are never a swipe: call off whatever the first one had begun, so the shade stays up
                android.view.MotionEvent off = android.view.MotionEvent.obtain(e);
                off.setAction(android.view.MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(off);
                off.recycle();
            }
            pinch.onTouchEvent(e);
            if (squeezing) {
                if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL) squeezing = false;
                return true;
            }
        }
        if (dockFloat() && !drawerOpen) { // a swipe up from the bottom edge brings the dock
            int act = e.getActionMasked();
            if (dockUp && act == android.view.MotionEvent.ACTION_DOWN) { // keep it up while it is in use
                dock.removeCallbacks(lowerDock);
                dock.postDelayed(lowerDock, 5000);
            }
            if (act == android.view.MotionEvent.ACTION_DOWN) {
                edgeSwallow = false;
                edgeDown = !dockUp && e.getRawY() > getResources().getDisplayMetrics().heightPixels - Ui.dp(this, 80);
                edgeY = e.getRawY();
            } else if (act == android.view.MotionEvent.ACTION_MOVE && edgeDown && edgeY - e.getRawY() > Ui.dp(this, 22)) {
                edgeDown = false;
                edgeSwallow = true;
                android.view.MotionEvent off = android.view.MotionEvent.obtain(e);
                off.setAction(android.view.MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(off);
                off.recycle();
                raiseDock();
            }
            if (edgeSwallow) {
                if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL) edgeSwallow = false;
                return true;
            }
        }
        touchX = e.getRawX();
        touchY = e.getRawY();
        if (heldApp != null) {
            int action = e.getActionMasked();
            if (action == android.view.MotionEvent.ACTION_MOVE) {
                if (Math.hypot(touchX - heldX, touchY - heldY) > android.view.ViewConfiguration.get(this).getScaledTouchSlop() * 2) {
                    AppInfo a = heldApp;
                    View from = heldView;
                    heldMenu.dismiss();
                    heldApp = null;
                    if (from.isAttachedToWindow()) drag.start(a, from);
                }
                return true; // nothing else (page turning, swipe-up icons) gets to react
            }
            if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
                heldMenu.release();
                heldApp = null;
            }
        }
        return super.dispatchTouchEvent(e);
    }

    @Override public void menu(final AppInfo a, View v) {
        if (v != null) v.performHapticFeedback(0);
        widgets.stopEditing();
        drawer.hideKeyboard();
        if (a.inside != null) {
            folderActions(a, v);
            return;
        }
        final boolean fromHome = isWithin(v, cluster);
        Sheet s = new Sheet(this, a.label).beside(v).app(new Dots.Icon(a), a.label, new Runnable() {
            public void run() { appInfo(a); }
        });
        if (repo.prefs.getBoolean("previews", true)) {
            List<Dots.Note> waiting = Dots.notes(a);
            for (int i = 0; i < waiting.size() && i < 3; i++) {
                final Dots.Note n = waiting.get(i);
                s.item(null, n.title.isEmpty() ? a.label : n.title, n.text, new Runnable() {
                    public void run() { if (!Dots.open(n)) repo.launch(a, null); }
                });
            }
            if (!waiting.isEmpty()) {
                int shownActions = 0;
                for (final android.app.Notification.Action act : waiting.get(0).actions) {
                    if (act == null || act.title == null || act.actionIntent == null || shownActions >= 2) continue;
                    shownActions++;
                    final boolean reply = Dots.wantsText(act);
                    s.item(null, act.title.toString(), reply ? "Type your reply here" : "From the notification", new Runnable() {
                        public void run() {
                            if (!reply) {
                                Toast.makeText(MainActivity.this, Dots.act(MainActivity.this, act, null) ? "Done" : "That didn't work", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            Picker.ask(MainActivity.this, act.title.toString(), "", new Picker.Text() {
                                public void entered(String text) {
                                    Toast.makeText(MainActivity.this, Dots.act(MainActivity.this, act, text) ? "Sent" : "That didn't work", Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    });
                }
                s.item(null, "Clear " + (waiting.size() == 1 ? "this notification" : "these notifications"), "Dismisses them without opening", new Runnable() {
                    public void run() {
                        int gone = Dots.clear(a);
                        Toast.makeText(MainActivity.this, gone == 0 ? "Nothing to clear" : "Cleared", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }
        if (repo.hasUsageAccess()) {
            int opens = repo.opensToday(a);
            if (opens > 0) s.header("Opened " + opens + (opens == 1 ? " time" : " times") + " today \u00B7 " + repo.minutesToday(a) + " min");
        }
        // Android only hands app shortcuts to the default home app.
        if (!repo.launcher.hasShortcutHostPermission()) {
            s.header("Make Ember your home app to see this app's own shortcuts here");
        }
        try {
            if (repo.launcher.hasShortcutHostPermission()) {
                LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
                q.setPackage(a.component.getPackageName());
                q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
                List<ShortcutInfo> list = repo.launcher.getShortcuts(q, a.user);
                for (int i = 0; list != null && i < list.size() && i < 4; i++) {
                    final ShortcutInfo si = list.get(i);
                    s.item(repo.launcher.getShortcutIconDrawable(si, 0), String.valueOf(si.getShortLabel()), null,
                            new Runnable() {
                        public void run() {
                            try {
                                repo.launcher.startShortcut(si, null, null);
                            } catch (RuntimeException ignored) { }
                        }
                    });
                }
            }
        } catch (RuntimeException ignored) { }

        final boolean onHome = repo.homePins().contains(a.key);
        final View pinFrom = v;
        s.tile(Glyph.PIN, onHome ? "Unpin" : "Pin", new Runnable() {
            public void run() {
                if (onHome) { undoable(a.label); unpinHome(a.key); } else {
                    for (GridPage g : strips) if (isWithin(pinFrom, g)) { // pinned from a screen: it lives in the cluster now
                        List<Slots.Slot> on = slots(g.index);
                        Slots.Slot gone = Slots.of(on, a.key);
                        if (gone != null) { on.remove(gone); save(g.index, on); }
                    }
                    repo.setHidden(a.key, false); pinHome(a.key);
                }
            }
        });
        if (fromHome) s.tile(Glyph.REMOVE, "Remove", new Runnable() {
            public void run() { undoable(a.label); repo.setHidden(a.key, true); refresh(); }
        });
        final boolean docked = repo.dock().contains(a.key);
        s.tile(Glyph.DOCK, docked ? "Undock" : "Dock", new Runnable() {
            public void run() {
                if (docked) { undoable(a.label); undock(a.key); } else dockAdd(a.key);
            }
        });
        s.tile(Glyph.FOLDER, "Folder", new Runnable() { public void run() { chooseFolder(a); } });
        s.tile(Glyph.EDIT, "Edit", new Runnable() { public void run() { editApp(a); } });
        if (a.installed != 0) s.tile(Glyph.TRASH, "Uninstall", new Runnable() { public void run() { uninstall(a); } });
        showMenu(s);
    }

    private static boolean isWithin(View v, View parent) {
        for (Object at = v; at instanceof View; at = ((View) at).getParent()) if (at == parent) return true;
        return false;
    }

    /** The things you do to an app once in a while. */
    private void editApp(final AppInfo a) {
        Sheet s = new Sheet(this, "Edit " + a.label);
        s.item("Rename", new Runnable() { public void run() { rename(a); } });
        s.item("Change icon", new Runnable() { public void run() { chooseIcon(a); } });
        final int limit = repo.limit(a);
        s.item(null, "Daily time limit", !repo.hasUsageAccess() ? "Needs usage access (Settings, Home screen)"
                : limit == 0 ? "A nudge when you've had enough today" : limit + " minutes a day", new Runnable() {
            public void run() {
                Sheet l = new Sheet(MainActivity.this, "Daily limit for " + a.label);
                final int[] choices = {0, 15, 30, 60, 120};
                for (final int m : choices) {
                    l.item((m == limit ? "\u2713  " : "") + (m == 0 ? "No limit" : m < 60 ? m + " minutes" : m / 60 + (m == 60 ? " hour" : " hours")), new Runnable() {
                        public void run() {
                            if (m == 0) repo.prefs.edit().remove("limit:" + a.key).apply();
                            else repo.prefs.edit().putInt("limit:" + a.key, m).apply();
                        }
                    });
                }
                l.show();
            }
        });
        final String nick = repo.prefs.getString("nick:" + a.key, "");
        s.item(null, "Search nicknames", nick.isEmpty() ? "Other words that find it" : nick, new Runnable() {
            public void run() {
                Picker.ask(MainActivity.this, "Nicknames, separated by commas", nick, new Picker.Text() {
                    public void entered(String words) {
                        repo.prefs.edit().putString("nick:" + a.key, words.trim()).apply();
                        drawer.filter();
                    }
                });
            }
        });
        final String tags = repo.prefs.getString("tags:" + a.key, "");
        s.item(null, "Tags", tags.isEmpty() ? "What it is for, so search finds it" : tags, new Runnable() {
            public void run() { editTags(a, tags); }
        });
        s.item(null, "Folder", "Now in " + repo.folderName(repo.folderOf(a)), new Runnable() {
            public void run() { chooseFolder(a); }
        });
        s.item("Put on a screen", new Runnable() { public void run() { choosePage(a.key, a.label); } });
        s.item(null, "Swipe up on the icon", "Opens a second app", new Runnable() { public void run() { chooseSwipe(a); } });
        s.item(null, "Pair with another app", "Open two side by side", new Runnable() { public void run() { choosePair(a); } });
        s.item("Select several apps", new Runnable() { public void run() { selectSeveral(a); } });
        if (repo.hidden().contains(a.key)) {
            s.item("Allow on home again", new Runnable() { public void run() { repo.setHidden(a.key, false); refresh(); } });
        }
        s.show();
    }

    private void chooseFolder(final AppInfo a) {
        Sheet f = new Sheet(this, "Move " + a.label).searchable("Search folders");
        f.item("Sort automatically", new Runnable() {
            public void run() { repo.setFolder(a, null); drawer.filter(); }
        });
        for (final String name : repo.allFolders()) {
            f.item(repo.folderName(name), new Runnable() {
                public void run() { repo.setFolder(a, name); drawer.filter(); }
            });
        }
        f.item("+ New folder", new Runnable() {
            public void run() {
                Picker.ask(MainActivity.this, "Name the folder", "", new Picker.Text() {
                    public void entered(String n) { repo.setFolder(a, repo.createFolder(n)); drawer.filter(); }
                });
            }
        });
        f.show();
    }

    @Override public void longPressEmpty() {
        pager.performHapticFeedback(0);
        if (widgets.stopEditing()) return;
        String hold = repo.prefs.getString("holdAction", "edit");
        if (!hold.equals("edit")) { // the hold on empty space does what Settings, Gestures says
            gesture(hold);
            return;
        }
        Sheet s = new Sheet(this, "Ember").untitled();
        final int appPage = pager.pressed - 1 - screenCount();
        final int onScreen = pager.pressed >= 1 && pager.pressed <= screenCount() && pager.pressed <= strips.size() ? pager.pressed : 0;
        // Apps can sit on an app page, or in a strip under the widgets of a widget screen.
        final int into = appPage >= 0 ? appPage : onScreen > 0 ? STRIP + onScreen : -1;
        final GridPage intoView = appPage >= 0 && appPage < gridPages.size() ? gridPages.get(appPage) : onScreen > 0 ? strips.get(onScreen - 1) : null;
        final int goTo = appPage >= 0 ? 1 + screenCount() + appPage : onScreen;
        if (appPage < 0) s.tile(Glyph.WIDGET, "Widgets", new Runnable() { public void run() { widgets.pick(Math.min(pager.pressed, screenCount())); } });
        if (appPage < 0 && (onScreen > 0 || homeFree())) { // a widget screen: apps and folders go on the same grid as the widgets
            s.tile(Glyph.ADD, "Add apps", new Runnable() {
                public void run() {
                    Picker.show(MainActivity.this, "Add to this screen", repo.visible(), new ArrayList<String>(), Integer.MAX_VALUE,
                            new Picker.Done() {
                        public void picked(List<String> keys) {
                            for (String k : keys) widgets.addTile(onScreen, "app", "key", k);
                            pager.go(onScreen, true);
                        }
                    });
                }
            });
            s.tile(Glyph.FOLDER, "App folder", new Runnable() { public void run() { newFolderTile(onScreen); } });
        } else if (into >= 0 && intoView != null) {
            s.tile(Glyph.ADD, "Add apps", new Runnable() {
                public void run() {
                    Picker.show(MainActivity.this, "Add to this screen", repo.visible(), new ArrayList<String>(), Integer.MAX_VALUE,
                            new Picker.Done() {
                        public void picked(List<String> keys) { addTo(into, intoView, goTo, keys); }
                    });
                }
            });
            s.tile(Glyph.FOLDER, "App folder", new Runnable() { public void run() { newFolder(into, intoView, goTo); } });
        }
        s.tile(Glyph.FOLDER, "New folder", new Runnable() { public void run() { addFolder(); } });
        s.tile(Glyph.FOCUS, "Screen time", new Runnable() { public void run() { TimeHub.show(MainActivity.this, repo, null); } });
        final int here = pager.pressed;
        s.tile(Glyph.PICTURE, "Pictures", new Runnable() { public void run() { pictureMenu(); } });
        s.tile(Glyph.PICTURE, "This screen", new Runnable() { public void run() { screenPicture(here); } });
        s.tile(Glyph.SCREENS, "Screens", new Runnable() { public void run() { organize(); } });
        s.tile(Glyph.GEAR, "Settings", new Runnable() { public void run() { settings(); } });
        if (background().equals("repo")) {
            final boolean plain = walls.plain();
            s.item("Take a screenshot", new Runnable() {
                public void run() {
                    if (!PhoneControl.access()) {
                        Toast.makeText(MainActivity.this, "Turn on Ember's accessibility control first (Settings, Phone controls)", Toast.LENGTH_LONG).show();
                        return;
                    }
                    main.postDelayed(new Runnable() { public void run() { LockService.global(9); } }, 500); // after this menu has gone
                }
            });
            s.item(plain ? "Back to my pictures" : "Plain backdrop", new Runnable() {
                public void run() {
                    screen();
                    walls.plain(!plain);
                    sky.photo(null); // gone at once; the new one fades in when it arrives
                    look = "";
                    fetch(false);
                }
            });
        }
        if (background().equals("repo") || background().equals("photo")) {
            final boolean hidden = repo.prefs.getBoolean("picHidden", false);
            s.item(hidden ? "Show picture" : "Hide picture", new Runnable() {
                public void run() {
                    repo.prefs.edit().putBoolean("picHidden", !hidden).apply();
                    look = ""; // the sky takes over at once, or the picture comes back
                    applyLook();
                }
            });
        }
        if (widgets.showAll || widgets.hidden() > 0) {
            s.item(widgets.showAll ? "Hide off-schedule widgets" : "Show hidden widgets (" + widgets.hidden() + ")", new Runnable() {
                public void run() { widgets.showAll = !widgets.showAll; widgets.schedule(); }
            });
        }
        s.show();
    }

    /** What can be done with the picture on show, kept out of the main menu so that stays short. */
    /** Sends what was typed to the model, shows what it means to do, and does it only when you agree. */
    private void askEmber(final String typed) {
        final Toast wait = Toast.makeText(this, "Asking\u2026", Toast.LENGTH_LONG);
        wait.show();
        final List<String> looks = Looks.names(repo.prefs);
        String now = new java.text.SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", java.util.Locale.US).format(new java.util.Date());
        Brain.ask(this, repo.prefs, Assist.rules(looks), Assist.question(typed, now), 900, new Brain.Reply() {
            public void got(String text, String problem) {
                wait.cancel();
                if (isDestroyed()) return;
                if (text == null) {
                    Toast.makeText(MainActivity.this, problem, Toast.LENGTH_LONG).show();
                    return;
                }
                showPlan(Assist.parse(text, looks, Looks.settingKeys()));
            }
        });
    }

    private void showPlan(final Assist.Plan plan) {
        StringBuilder m = new StringBuilder(plan.say.isEmpty() && plan.acts.isEmpty() ? "I couldn't work out what to do with that." : plan.say);
        for (Assist.Act a : plan.acts) m.append("\n\u2022 ").append(a.describe());
        android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(this, Ui.alertTheme()).setTitle("Ember").setMessage(m.toString());
        if (plan.acts.isEmpty()) b.setPositiveButton("OK", null);
        else b.setPositiveButton("Do it", new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int w) { runPlan(plan); }
        }).setNegativeButton("Not now", null);
        b.show();
    }

    private AppInfo findApp(String name) {
        String n = name.trim().toLowerCase(java.util.Locale.ROOT);
        AppInfo starts = null, has = null;
        for (AppInfo a : repo.apps) {
            String l = a.label.toLowerCase(java.util.Locale.ROOT);
            if (l.equals(n)) return a;
            if (starts == null && l.startsWith(n)) starts = a;
            if (has == null && l.contains(n)) has = a;
        }
        return starts != null ? starts : has;
    }

    private void runPlan(Assist.Plan plan) {
        boolean changed = false;
        if (drawerOpen) closeDrawer();
        for (Assist.Act a : plan.acts) {
            try {
                if (a.kind.equals("open")) {
                    AppInfo app = findApp(a.text);
                    if (app == null) Toast.makeText(this, "No app called " + a.text, Toast.LENGTH_SHORT).show();
                    else repo.launch(app, null);
                } else if (a.kind.equals("phone")) {
                    final Assist.Act act = a;
                    PhoneControl.run(this, act, new LockService.Result() {
                        public void done(String problem) {
                            if (problem != null) Toast.makeText(MainActivity.this, problem, Toast.LENGTH_LONG).show();
                        }
                    });
                } else if (a.kind.equals("set")) {
                    if (Assist.isBool(a.key)) repo.prefs.edit().putBoolean(a.key, a.num != 0).apply();
                    else repo.prefs.edit().putInt(a.key, a.num).apply();
                    changed = true;
                } else if (a.kind.equals("system")) {
                    try {
                        startActivity(new Intent(a.extra).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (RuntimeException e) {
                        startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    }
                } else if (a.kind.equals("torch")) {
                    android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager) getSystemService(CAMERA_SERVICE);
                    for (String id : cm.getCameraIdList()) {
                        android.hardware.camera2.CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                        Boolean flash = cc.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                        Integer face = cc.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING);
                        if (flash != null && flash && face != null && face == android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK) {
                            cm.setTorchMode(id, a.on);
                            break;
                        }
                    }
                } else if (a.kind.equals("timer")) {
                    startActivity(new Intent(android.provider.AlarmClock.ACTION_SET_TIMER)
                            .putExtra(android.provider.AlarmClock.EXTRA_LENGTH, a.num * 60)
                            .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, "Ember")
                            .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true));
                } else if (a.kind.equals("web")) {
                    String url = SearchEngines.url(repo.prefs.getInt("engine", 0), repo.prefs.getString("engineUrl", ""), a.text);
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url != null ? url : SearchEngines.url(1, "", a.text))));
                } else if (a.kind.equals("look")) {
                    changed |= Looks.apply(repo.prefs, a.text);
                } else if (a.kind.equals("newlook")) {
                    String name = Looks.create(repo.prefs, a.text, a.set);
                    Toast.makeText(this, name == null ? "Couldn't save the look" : "Saved \u201C" + name + "\u201D in Settings, Look. Tap it to use it", Toast.LENGTH_LONG).show();
                } else if (a.kind.equals("card")) {
                    org.json.JSONObject spec = new org.json.JSONObject().put("type", a.extra).put("text", a.text);
                    if (a.extra.equals("countdown")) spec.put("date", a.key);
                    widgets.addCard(spec, Math.max(1, Math.min(pager.pressed, screenCount())));
                } else if (a.kind.equals("nextpicture")) {
                    fetch(false);
                }
            } catch (Exception e) {
                Toast.makeText(this, "Couldn't do: " + a.describe(), Toast.LENGTH_SHORT).show();
            }
        }
        if (changed) recreate();
    }

    /** A picture of your own behind one screen, or back to the usual one. */
    private void screenPicture(final int index) {
        final String key = Screens.key(index, screenCount());
        Sheet s = new Sheet(this, "Picture for this screen");
        s.item(null, ScreenPics.has(this, key) ? "Choose another photo" : "Choose a photo", "It stays inside Ember, only behind this screen", new Runnable() {
            public void run() {
                screenPicFor = key;
                try {
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), REQ_SCREENPIC);
                } catch (RuntimeException e) {
                    Toast.makeText(MainActivity.this, "No photo picker found", Toast.LENGTH_SHORT).show();
                }
            }
        });
        if (ScreenPics.has(this, key)) {
            s.item(null, "Use the usual picture", "Same as the other screens", new Runnable() {
                public void run() {
                    ScreenPics.clear(MainActivity.this, key);
                    loadScreenPics();
                }
            });
        }
        s.show();
    }

    /** Reads every screen's own picture, if any, and hands them to the sky behind the pages. */
    private void loadScreenPics() {
        if (isDestroyed()) return;
        final int count = pager.getChildCount(), widgets = screenCount();
        if (!ScreenPics.any(this)) {
            sky.pagePhotos(new java.util.HashMap<Integer, android.graphics.Bitmap>());
            return;
        }
        net.execute(new Runnable() {
            public void run() {
                final java.util.Map<Integer, android.graphics.Bitmap> found = new java.util.HashMap<Integer, android.graphics.Bitmap>();
                for (int i = 0; i < count; i++) {
                    android.graphics.Bitmap b = ScreenPics.load(MainActivity.this, Screens.key(i, widgets));
                    if (b != null) found.put(i, Walls.blur(b, repo.prefs.getInt("wallBlur", 0)));
                }
                main.post(new Runnable() {
                    public void run() { if (!isDestroyed()) { sky.pagePhotos(found); sky.backdrop(); } }
                });
            }
        });
    }

    /** Leaves out the screens the current profile doesn't use. Home is always there. */
    private void applyScreens() {
        java.util.List<String> off = Screens.split(repo.prefs.getString("screensOff", ""));
        for (int i = 1; i < pager.getChildCount(); i++) {
            boolean gone = off.contains(Screens.key(i, screenCount()));
            View v = pager.getChildAt(i);
            if (v.getVisibility() != (gone ? View.GONE : View.VISIBLE)) v.setVisibility(gone ? View.GONE : View.VISIBLE);
        }
        pager.refreshScreens();
        drawDots();
    }

    private void pictureMenu() {
        if (!background().equals("repo")) {
            startActivity(new Intent(this, SettingsActivity.class).putExtra("page", "Background"));
            return;
        }
        screen();
        Sheet s = new Sheet(this, "Picture");
        s.tile(Glyph.PICTURE, "Next", new Runnable() { public void run() { fetch(false); } });
        if (walls.canBack()) {
            s.tile(Glyph.SWIPE, "Back", new Runnable() {
                public void run() { screen(); if (walls.back()) { look = ""; applyLook(); } }
            });
        }
        s.tile(Glyph.PIN, walls.kept() ? "Release" : "Keep", new Runnable() {
            public void run() {
                walls.keep(!walls.kept());
                Toast.makeText(MainActivity.this, walls.kept() ? "Keeping this picture" : "Pictures change again", Toast.LENGTH_SHORT).show();
                look = ""; // redraw so the setting takes hold
            }
        });
        s.tile(Glyph.TRASH, "Hide", new Runnable() {
            public void run() { screen(); walls.block(); fetch(false); }
        });
        final boolean loved = walls.isLoved();
        s.tile(loved ? Glyph.REMOVE : Glyph.ADD, loved ? "Unsave" : "Save", new Runnable() {
            public void run() {
                screen();
                String said = loved ? (walls.unlove() ? "Removed from Favourites" : "Couldn't remove it")
                        : walls.love() ? "Saved to Favourites" : "Couldn't save it (300 is the most, or no picture yet)";
                Toast.makeText(MainActivity.this, said, Toast.LENGTH_SHORT).show();
            }
        });
        s.tile(Glyph.GEAR, "Choose", new Runnable() {
            public void run() { startActivity(new Intent(MainActivity.this, SettingsActivity.class).putExtra("page", "Background")); }
        });
        s.show();
    }

    /** Dock keys that still lead somewhere; uninstalled apps and emptied folders don't take up room. */
    private List<String> dockNow() {
        List<String> out = new ArrayList<String>();
        for (String k : repo.dock()) if (repo.get(k) != null) out.add(k);
        return out;
    }

    private void dockAdd(final String key) {
        final List<String> pinned = dockNow();
        if (pinned.contains(key)) return;
        if (pinned.size() < HomeDrag.DOCK) {
            pinned.add(key);
            repo.setDock(pinned);
            refresh();
            return;
        }
        Sheet s = new Sheet(this, "The dock is full. Replace which?");
        for (int i = 0; i < pinned.size(); i++) {
            final int at = i;
            AppInfo old = repo.get(pinned.get(i));
            s.item(new Dots.Icon(old), old.label, null, new Runnable() {
                public void run() {
                    pinned.set(at, key);
                    repo.setDock(pinned);
                    refresh();
                }
            });
        }
        s.show();
    }

    private void undock(String key) {
        List<String> pinned = dockNow();
        pinned.remove(key);
        repo.setDock(pinned);
        refresh();
    }

    private void folderToHome(String id) {
        pinHome("folder:" + id);
        repo.prefs.edit().putBoolean("kept:" + id, true).apply();
    }

    private void pinHome(String key) {
        List<String> pins = repo.homePins();
        if (!pins.contains(key)) pins.add(key);
        repo.setHomePins(pins);
        refresh();
    }

    private void unpinHome(String key) {
        List<String> pins = repo.homePins();
        pins.remove(key);
        repo.setHomePins(pins);
        refresh();
    }

    /** Where a folder should go. */
    private void placeFolder(final String id) {
        Sheet s = new Sheet(this, repo.folderName(id));
        s.item(null, "Folder icon on home", "Sits with your most used apps", new Runnable() {
            public void run() { folderToHome(id); pager.go(0, true); }
        });
        s.item(null, "Folder icon in dock", "Always at the bottom", new Runnable() {
            public void run() { repo.prefs.edit().putBoolean("kept:" + id, true).apply(); dockAdd("folder:" + id); }
        });
        s.item(null, "Wide widget", "Its top five apps in a row", new Runnable() {
            public void run() {
                try {
                    widgets.addCard(new org.json.JSONObject().put("type", "folder").put("name", id).put("color", 0), 0);
                } catch (org.json.JSONException e) {
                    throw new IllegalStateException(e);
                }
                pager.go(0, true);
            }
        });
        s.show();
    }

    private void addFolder() {
        Sheet s = new Sheet(this, "Which folder?").searchable("Search folders");
        s.item(null, "+ New folder", "Choose a name and the apps in it", new Runnable() {
            public void run() {
                Picker.ask(MainActivity.this, "Folder name", "", new Picker.Text() {
                    public void entered(final String typed) {
                        final String name = typed.trim();
                        if (name.isEmpty() || name.equalsIgnoreCase("New")) return;
                        Picker.show(MainActivity.this, "Choose apps for " + name, repo.visible(), new ArrayList<String>(), Integer.MAX_VALUE, new Picker.Done() {
                            public void picked(List<String> keys) {
                                String id = repo.createFolder(name);
                                repo.setFolderApps(id, keys);
                                drawer.filter();
                                folderToHome(id);
                            }
                        });
                    }
                });
            }
        });
        for (final String id : repo.folders(repo.lastScores).keySet()) {
            if (id.equals("New")) continue;
            s.item(repo.folderName(id), new Runnable() { public void run() { placeFolder(id); } });
        }
        s.show();
    }

    private void folderActions(final AppInfo folder, View v) {
        final String id = folder.key.substring(7);
        Sheet s = new Sheet(this, folder.label).beside(v);
        final boolean onHome = repo.homePins().contains(folder.key);
        s.tile(Glyph.PIN, onHome ? "Unpin" : "Pin", new Runnable() {
            public void run() {
                if (onHome) { undoable(folder.label); unpinHome(folder.key); } else folderToHome(id);
            }
        });
        final boolean docked = repo.dock().contains(folder.key);
        s.tile(Glyph.DOCK, docked ? "Undock" : "Dock", new Runnable() {
            public void run() {
                if (docked) { undoable(folder.label); undock(folder.key); } else dockAdd(folder.key);
            }
        });
        s.tile(Glyph.SCREENS, "Screen", new Runnable() { public void run() { choosePage(folder.key, folder.label); } });
        s.tile(Glyph.EDIT, "Edit", new Runnable() { public void run() { drawer.folderMenu(id); } });
        showMenu(s);
    }

    /** Call just before taking something off home or the dock; offers to put it back. */
    private void undoable(String what) {
        remember("before removing " + what);
        final String dockWas = repo.prefs.getString("dock", null), pinsWas = repo.prefs.getString("homePins", null);
        final java.util.Set<String> hiddenWas = repo.hidden();
        final android.widget.FrameLayout root = (android.widget.FrameLayout) findViewById(android.R.id.content).getRootView()
                .findViewWithTag("home-root");
        clearUndo();
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 6), 0);
        bar.setBackground(Ui.round(this, 0xF5262038, 24));
        bar.addView(Ui.text(this, "Removed " + what, 14, Ui.INK), new LinearLayout.LayoutParams(0, -2, 1));
        TextView undo = Ui.text(this, "Undo", 15, Ui.ACCENT);
        undo.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        undo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                android.content.SharedPreferences.Editor e = repo.prefs.edit();
                if (dockWas == null) e.remove("dock"); else e.putString("dock", dockWas);
                if (pinsWas == null) e.remove("homePins"); else e.putString("homePins", pinsWas);
                e.putStringSet("hidden", hiddenWas).apply();
                clearUndo();
                refresh();
            }
        });
        bar.addView(undo);
        android.widget.FrameLayout.LayoutParams p = new android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        p.setMargins(Ui.dp(this, 14), 0, Ui.dp(this, 14), insetBottom + Ui.dp(this, 100));
        root.addView(bar, p);
        undoBar = bar;
        hideUndo = new Runnable() { public void run() { clearUndo(); } };
        main.postDelayed(hideUndo, 6000);
    }

    private void clearUndo() {
        if (hideUndo != null) main.removeCallbacks(hideUndo);
        if (undoBar != null) ((android.view.ViewGroup) undoBar.getParent()).removeView(undoBar);
        undoBar = null;
    }

    private void selectSeveral(AppInfo first) {
        List<String> start = new ArrayList<String>();
        start.add(first.key);
        Picker.show(this, "Select apps", repo.visible(), start, Integer.MAX_VALUE, new Picker.Done() {
            public void picked(final List<String> keys) {
                if (keys.isEmpty()) return;
                Sheet s = new Sheet(MainActivity.this, keys.size() == 1 ? "1 app" : keys.size() + " apps");
                s.item("Move to a folder", new Runnable() { public void run() { moveAll(keys); } });
                s.item("Pin to home", new Runnable() {
                    public void run() {
                        List<String> pins = repo.homePins();
                        for (String k : keys) {
                            if (!pins.contains(k)) pins.add(k);
                            repo.setHidden(k, false);
                        }
                        repo.setHomePins(pins);
                        refresh();
                    }
                });
                s.item("Remove from home screen", new Runnable() {
                    public void run() {
                        undoable(keys.size() + " apps");
                        List<String> pins = repo.homePins();
                        pins.removeAll(keys);
                        repo.setHomePins(pins);
                        for (String k : keys) repo.setHidden(k, true);
                        refresh();
                    }
                });
                s.show();
            }
        });
    }

    private void moveAll(final List<String> keys) {
        Sheet f = new Sheet(this, "Move to folder").searchable("Search folders");
        for (final String name : repo.allFolders()) {
            f.item(repo.folderName(name), new Runnable() { public void run() { fill(keys, name); } });
        }
        f.item("+ New folder", new Runnable() {
            public void run() {
                Picker.ask(MainActivity.this, "Name the folder", "", new Picker.Text() {
                    public void entered(String n) { fill(keys, repo.createFolder(n)); }
                });
            }
        });
        f.show();
    }

    private void fill(List<String> keys, String folder) {
        for (String k : keys) {
            AppInfo a = repo.get(k);
            if (a != null) repo.setFolder(a, folder);
        }
        drawer.filter();
        refresh();
    }

    private void rename(final AppInfo a) {
        final android.widget.EditText in = new android.widget.EditText(this);
        in.setSingleLine(true);
        in.setText(a.label);
        new android.app.AlertDialog.Builder(this, Ui.alertTheme())
                .setTitle("Rename").setView(in).setNegativeButton("Cancel", null)
                .setNeutralButton("Original name", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) { named(a.key, null); }
                })
                .setPositiveButton("Save", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        String name = in.getText().toString().replace('\n', ' ').trim();
                        if (!name.isEmpty()) named(a.key, name);
                    }
                }).show();
    }

    private void named(String key, String name) {
        Custom.setLabel(repo.prefs, key, name);
        reload();
    }

    private void chooseIcon(final AppInfo a) {
        Sheet s = new Sheet(this, "Icon for " + a.label);
        s.item("A picture of mine", new Runnable() {
            public void run() {
                repo.prefs.edit().putString("pendingIcon", a.key).apply();
                try {
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), REQ_ICON);
                } catch (RuntimeException e) {
                    Toast.makeText(MainActivity.this, "No picture picker on this phone", Toast.LENGTH_SHORT).show();
                }
            }
        });
        for (final java.util.Map.Entry<String, String> pack : IconStyle.installed(this).entrySet()) {
            IconStyle style = new IconStyle(this, pack.getKey(), false);
            final android.graphics.drawable.Drawable d = style.pick(a.component, null);
            if (d == null) continue; // this pack has nothing for this app
            final android.graphics.Bitmap icon = style.shape(d, Ui.dp(this, 72));
            s.item(new android.graphics.drawable.BitmapDrawable(getResources(), icon), "From " + pack.getValue(), null,
                    new Runnable() {
                public void run() {
                    Custom.setIcon(repo.prefs, a.key, icon);
                    reload();
                }
            });
        }
        s.item("Original icon", new Runnable() {
            public void run() {
                Custom.setIcon(repo.prefs, a.key, null);
                reload();
            }
        });
        s.show();
    }

    private void iconPicked(final android.net.Uri from) {
        final String key = repo.prefs.getString("pendingIcon", null);
        if (key == null) return;
        repo.prefs.edit().remove("pendingIcon").apply();
        final int size = Ui.dp(this, 72);
        worker.execute(new Runnable() {
            public void run() {
                try {
                    android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    java.io.InputStream in = getContentResolver().openInputStream(from);
                    android.graphics.BitmapFactory.decodeStream(in, null, o);
                    in.close();
                    o.inSampleSize = Math.max(1, Math.min(o.outWidth, o.outHeight) / size);
                    o.inJustDecodeBounds = false;
                    in = getContentResolver().openInputStream(from);
                    android.graphics.Bitmap whole = android.graphics.BitmapFactory.decodeStream(in, null, o);
                    in.close();
                    // The middle square, shaped like the other icons.
                    int side = Math.min(whole.getWidth(), whole.getHeight());
                    android.graphics.Bitmap icon = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas c = new android.graphics.Canvas(icon);
                    c.clipPath(Icons.squircle(size));
                    int left = (whole.getWidth() - side) / 2, top = (whole.getHeight() - side) / 2;
                    c.drawBitmap(whole, new android.graphics.Rect(left, top, left + side, top + side),
                            new android.graphics.Rect(0, 0, size, size), Icons.BITMAP);
                    Custom.setIcon(repo.prefs, key, icon);
                    main.post(new Runnable() { public void run() { reload(); } });
                } catch (Exception e) {
                    main.post(new Runnable() {
                        public void run() { Toast.makeText(MainActivity.this, "That picture couldn't be used", Toast.LENGTH_SHORT).show(); }
                    });
                }
            }
        });
    }

    /** Once a day, if a folder was chosen for it. */
    private void autoBackup() {
        if (!AutoBackup.due(repo.prefs)) return;
        new Thread() { // its own thread: a slow cloud folder mustn't hold up the pictures
            @Override public void run() { AutoBackup.run(getApplicationContext(), repo.prefs); }
        }.start();
    }

    /** Text shared to Ember from other apps becomes a note on the first widget screen. */
    private void takeShared() {
        String waiting = repo.prefs.getString("sharedNotes", "");
        if (waiting.isEmpty()) return;
        repo.prefs.edit().remove("sharedNotes").apply();
        for (String text : waiting.split("\u0001")) {
            if (text.trim().isEmpty()) continue;
            try {
                widgets.addCard(new org.json.JSONObject().put("type", "note").put("text", text).put("color", 0), 1);
            } catch (org.json.JSONException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** Sunday evening: offers last week's screen time, once. */
    private void weekly() {
        if (!repo.prefs.getBoolean("weekly", true) || !repo.hasUsageAccess()) return;
        Calendar c = Calendar.getInstance();
        String key = c.get(Calendar.YEAR) + "-" + c.get(Calendar.WEEK_OF_YEAR);
        if (!Weekly.due(c.get(Calendar.DAY_OF_WEEK), c.get(Calendar.HOUR_OF_DAY), repo.prefs.getString("weeklyDone", ""), key)) return;
        repo.prefs.edit().putString("weeklyDone", key).apply();
        WeekSheet.show(this, repo);
    }

    /** With "Do Not Disturb during focus" on, quiets the phone while focus runs and puts it back afterwards. */
    private void syncDnd() {
        android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        boolean mine = repo.prefs.getBoolean("dndByEmber", false);
        boolean want = repo.prefs.getBoolean("focusDnd", false) && repo.focusOn();
        try {
            if (!nm.isNotificationPolicyAccessGranted()) return;
            if (want && !mine && nm.getCurrentInterruptionFilter() == android.app.NotificationManager.INTERRUPTION_FILTER_ALL) {
                nm.setInterruptionFilter(android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                repo.prefs.edit().putBoolean("dndByEmber", true).apply();
            } else if (!want && mine) {
                nm.setInterruptionFilter(android.app.NotificationManager.INTERRUPTION_FILTER_ALL);
                repo.prefs.edit().putBoolean("dndByEmber", false).apply();
            }
        } catch (SecurityException ignored) { }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /** After an update, says what changed. Not on a first install, where setup comes first. */
    private void whatsNew() {
        String now = versionName(), seen = repo.prefs.getString("seenVersion", "");
        if (now.isEmpty() || now.equals(seen)) return;
        repo.prefs.edit().putString("seenVersion", now).apply();
        if (seen.isEmpty() && !repo.prefs.getBoolean("setupDone", false)) return;
        widgets.removeCards("news"); // no card on home any more: what changed stays in Settings
    }

    /** Once a day, looks at the GitHub releases for a newer version. */
    private void checkUpdate() {
        if (repo.prefs.getBoolean("ghAuto", true)) {
            if (System.currentTimeMillis() - repo.prefs.getLong("ghAt", 0) < 20L * 3600000L) return;
            repo.prefs.edit().putLong("ghAt", System.currentTimeMillis()).apply();
            Updater.check(this, repo.prefs, new Updater.Checked() {
                public void got(final GitUpdate.Found f, String problem) {
                    if (f == null || isDestroyed() || f.version.equals(repo.prefs.getString("ghSkip", ""))
                            || System.currentTimeMillis() < repo.prefs.getLong("ghRemind", 0)) return;
                    Sheet s = new Sheet(MainActivity.this, "Ember " + f.version + " is available");
                    s.item(null, "Download and install", "Android asks you to confirm", new Runnable() {
                        public void run() {
                            Toast.makeText(MainActivity.this, "Downloading\u2026", Toast.LENGTH_SHORT).show();
                            Updater.install(MainActivity.this, repo.prefs, f, new Updater.Done() {
                                public void done(String problem) {
                                    if (problem != null) Toast.makeText(MainActivity.this, problem, Toast.LENGTH_LONG).show();
                                }
                            });
                        }
                    });
                    s.item(null, "Remind me in 3 days", "It stays in Settings, Check for updates", new Runnable() {
                        public void run() { repo.prefs.edit().putLong("ghRemind", System.currentTimeMillis() + 3L * 86400000L).apply(); }
                    });
                    s.item(null, "Skip this version", "Ask again only for a newer one", new Runnable() {
                        public void run() { repo.prefs.edit().putString("ghSkip", f.version).apply(); }
                    });
                    s.show();
                }
            });
            return;
        }
    }

    /** Asks for an app's tags, offering to fill them in with the model when a key is set. */
    private void editTags(final AppInfo a, final String now) {
        final Runnable ask = new Runnable() {
            public void run() {
                Picker.ask(MainActivity.this, "Tags for " + a.label + ", separated by commas", now, new Picker.Text() {
                    public void entered(String words) {
                        String clean = Tags.join(Tags.parse(words));
                        repo.prefs.edit().putString("tags:" + a.key, clean).apply();
                        drawer.filter();
                        widgets.refreshCards(true);
                    }
                });
            }
        };
        if (!Brain.ready(this)) { ask.run(); return; }
        Sheet s = new Sheet(this, "Tags for " + a.label);
        s.item(null, "Type them", "Words that should find this app", ask);
        s.item(null, "Suggest with AI", "Sends this app's name to OpenRouter", new Runnable() {
            public void run() {
                Toast.makeText(MainActivity.this, "Thinking\u2026", Toast.LENGTH_SHORT).show();
                final java.util.List<String> one = new ArrayList<String>();
                one.add(a.label + "|" + a.component.getPackageName());
                Brain.ask(MainActivity.this, repo.prefs, Tags.RULES, Tags.question(one), 200, new Brain.Reply() {
                    public void got(String text, String problem) {
                        if (isDestroyed()) return;
                        java.util.List<String> found = text == null ? null : Tags.read(text, 1).get(0);
                        if (found == null) {
                            Toast.makeText(MainActivity.this, problem != null ? problem : "No suggestion came back", Toast.LENGTH_LONG).show();
                            return;
                        }
                        Picker.ask(MainActivity.this, "Tags for " + a.label + " (edit or keep)", Tags.join(found), new Picker.Text() {
                            public void entered(String words) {
                                repo.prefs.edit().putString("tags:" + a.key, Tags.join(Tags.parse(words))).apply();
                                drawer.filter();
                            }
                        });
                    }
                });
            }
        });
        s.show();
    }

    private void crashNotice() {
        if (!CrashLog.fresh(this)) return;
        Sheet s = new Sheet(this, "Ember stopped unexpectedly");
        if (CrashLog.canSend() && CrashLog.choice(repo.prefs) == 0) {
            final android.content.Context app = getApplicationContext();
            s.item(null, "Send it to the developer", "Only the crash text, Ember's version and your phone's model", new Runnable() {
                public void run() {
                    new Thread() { @Override public void run() { CrashLog.report(app); } }.start();
                    Toast.makeText(MainActivity.this, "Sending it now", Toast.LENGTH_SHORT).show();
                }
            });
            s.item(null, "Always send crashes", "Change it in Settings, Help and privacy", new Runnable() {
                public void run() {
                    repo.prefs.edit().putInt("crashShare", 1).apply();
                    new Thread() { @Override public void run() { CrashLog.report(app); } }.start();
                }
            });
            s.item(null, "Never send", "Crashes stay on this phone", new Runnable() {
                public void run() { repo.prefs.edit().putInt("crashShare", 2).apply(); }
            });
        }
        s.item(null, "Copy the report", "Then paste it to whoever is fixing Ember", new Runnable() {
            public void run() { CrashLog.copy(MainActivity.this); }
        });
        s.item("Not now", new Runnable() { public void run() { } });
        s.show();
    }

    private void appInfo(AppInfo a) {
        try {
            repo.launcher.startAppDetailsActivity(a.component, a.user, null, null);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Couldn't open app info", Toast.LENGTH_SHORT).show();
        }
    }

    private void uninstall(AppInfo a) {
        if (!a.user.equals(Process.myUserHandle())) {
            appInfo(a); // work apps are removed from their info page
            return;
        }
        start(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.component.getPackageName())));
    }

    private void chooseSwipe(final AppInfo a) {
        List<String> now = new ArrayList<String>();
        String key = repo.prefs.getString("swipe:" + a.key, null);
        if (key != null) now.add(key);
        Picker.show(this, "Swipe up on " + a.label + " opens", repo.visible(), now, 1, new Picker.Done() {
            public void picked(List<String> keys) {
                if (keys.isEmpty()) repo.prefs.edit().remove("swipe:" + a.key).apply();
                else repo.prefs.edit().putString("swipe:" + a.key, keys.get(0)).apply();
                drawDock();
                refresh();
            }
        });
    }

    private Runnable swipeFor(AppInfo a) {
        final AppInfo other = repo.get(repo.prefs.getString("swipe:" + a.key, ""));
        if (other == null || repo.focused().contains(other.key)) return null;
        return new Runnable() {
            public void run() { repo.launch(other, null); }
        };
    }

    private void choosePair(final AppInfo first) {
        Picker.show(this, "Open beside " + first.label, repo.visible(), new ArrayList<String>(), 1, new Picker.Done() {
            public void picked(List<String> keys) {
                final AppInfo second = keys.isEmpty() ? null : repo.get(keys.get(0));
                if (second == null) return;
                Sheet s = new Sheet(MainActivity.this, first.label + " + " + second.label);
                s.item("Open both now", new Runnable() { public void run() { openPair(first, second); } });
                s.item("Keep as a button on my first screen", new Runnable() {
                    public void run() {
                        try {
                            widgets.addCard(new org.json.JSONObject().put("type", "pair").put("color", 0)
                                    .put("apps", new org.json.JSONArray().put(first.key).put(second.key)), 1);
                        } catch (org.json.JSONException e) {
                            throw new IllegalStateException(e);
                        }
                    }
                });
                s.show();
            }
        });
    }

    /** Split screen. Android only lets a launcher start it with the help of its accessibility service. */
    private void openPair(final AppInfo first, final AppInfo second) {
        // A pair obeys the pause and the daily limit like any other way of opening an app.
        final Runnable go = new Runnable() { public void run() { openPairNow(first, second); } };
        Runnable checkSecond = new Runnable() {
            public void run() { if (!repo.held(second, go)) go.run(); }
        };
        if (!repo.held(first, checkSecond)) checkSecond.run();
    }

    private void openPairNow(final AppInfo first, final AppInfo second) {
        repo.start(first, null);
        main.postDelayed(new Runnable() {
            public void run() {
                if (!LockService.split()) {
                    Toast.makeText(getApplicationContext(), "For split screen, turn on Ember's accessibility service",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                main.postDelayed(new Runnable() {
                    public void run() {
                        try {
                            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                                    .setComponent(second.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                            | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT));
                        } catch (RuntimeException e) {
                            repo.start(second, null);
                        }
                    }
                }, 500);
            }
        }, 700);
    }

    /** A breath before apps you said you want to open less. */
    private boolean pause(final AppInfo a, final Runnable proceed) {
        if (isFinishing()) return false;
        final boolean limited = repo.overLimit(a), paused = repo.set("pauseApps").contains(a.key);
        final android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, Ui.alertTheme())
                .setTitle("Open " + a.label + "?")
                .setMessage(limited ? "You've had " + repo.minutesToday(a) + " minutes in it today. Your limit is " + repo.limit(a) + "."
                        : "Take a breath. Is this what you meant to do right now?")
                .setNegativeButton("Not now", null)
                .setPositiveButton("Open", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface x, int w) { proceed.run(); }
                }).create();
        d.show();
        final android.widget.Button go = d.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
        go.setEnabled(false);
        final int[] left = {paused || !limited ? 5 : 3};
        new Runnable() {
            public void run() {
                if (left[0] > 0) {
                    go.setText("Open in " + left[0]--);
                    main.postDelayed(this, 1000);
                } else {
                    go.setText("Open");
                    go.setEnabled(true);
                }
            }
        }.run();
        return true;
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        if (request == WeatherCard.REQ_LOCATION) {
            updateDockInfo();
            widgets.render();
            WeatherCard.refresh(this, repo.prefs);
        }
    }

    private void openDrawer(boolean keyboard) {
        drawerOpen = true;
        shade = false;
        widgets.stopEditing();
        place(false);
        scrim.setVisibility(View.GONE);
        drawer.reset(keyboard);
        // With the system wallpaper we can only ask Android to blur what is behind us.
        if (android.os.Build.VERSION.SDK_INT >= 31 && background().equals("wallpaper")) {
            getWindow().setBackgroundBlurRadius(Frost.on ? Ui.dp(this, 24) : 0);
        }
        drawer.setVisibility(View.VISIBLE);
        drawer.setTranslationY(Ui.dp(this, 120));
        drawer.setAlpha(0);
        drawer.animate().translationY(0).alpha(1).setDuration(Ui.ms(220)).withEndAction(null).start();
        content.animate().alpha(0).setDuration(Ui.ms(160)).start();
    }

    private void closeDrawer() {
        if (!drawerOpen) return;
        drawerOpen = false;
        drawer.hideKeyboard();
        if (android.os.Build.VERSION.SDK_INT >= 31) getWindow().setBackgroundBlurRadius(0);
        content.animate().alpha(1).setDuration(Ui.ms(160)).start();
        scrim.setVisibility(View.GONE);
        float away = shade ? -Ui.dp(this, 120) : Math.max(Ui.dp(this, 120), drawer.getTranslationY() + Ui.dp(this, 80));
        drawer.animate().translationY(away).alpha(0).setDuration(Ui.ms(160)).withEndAction(new Runnable() {
            public void run() { drawer.setVisibility(View.GONE); }
        }).start();
    }

    @Override public void swipeUp() { gesture(repo.prefs.getString("swipeUpAction", "drawer")); }

    @Override public void swipeDown() { gesture(repo.prefs.getString("swipeDownAction", "shade")); }

    @Override protected void onStart() {
        super.onStart();
        widgets.host.startListening();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(ticks, f);
    }

    @Override protected void onStop() {
        super.onStop();
        wasAway = true;
        sky.live(false);
        media.stop();
        widgets.stopEditing();
        widgets.host.stopListening();
        unregisterReceiver(ticks);
        closeDrawer();
    }

    @Override protected void onResume() {
        super.onResume();
        if (SettingsActivity.restored) {
            SettingsActivity.restored = false;
            recreate();
            return;
        }
        homeLayout();
        String card = repo.prefs.getString("cardAsk", null);
        if (card != null) {
            repo.prefs.edit().remove("cardAsk").apply();
            if (card.equals("off")) widgets.removeCards("weather");
            else if (!widgets.hasCard("weather")) {
                try {
                    widgets.addCard(new org.json.JSONObject().put("type", "weather").put("color", 0), 0);
                } catch (org.json.JSONException e) {
                    throw new IllegalStateException(e);
                }
                if (!WeatherCard.allowed(this)) {
                    requestPermissions(new String[] {android.Manifest.permission.ACCESS_COARSE_LOCATION}, WeatherCard.REQ_LOCATION);
                }
            }
            pager.go(0, false);
        }
        applyLook();
        tick();
        sky.live(true);
        media.wanted = repo.prefs.getBoolean("mediaBar", true);
        media.start();
        Dots.changed = new Runnable() {
            public void run() { Dots.redraw(getWindow().getDecorView()); }
        };
        if (!repo.apps.isEmpty()) refresh();
        if (wasAway) cluster.bloom();
        autoBackup();
        takeShared();
        repo.forgetRecent(); // private apps or focus may have changed in Settings
        worker.execute(new Runnable() {
            public void run() { // read the usage history now, off the main thread, so search opens quickly
                try {
                    repo.recent(4);
                    repo.aroundNow(4);
                } catch (RuntimeException ignored) { }
            }
        });
        startTilt();
        startShake();
        adoptShortcuts();
        weekly();
        syncDnd();
        crashNotice();
        whatsNew();
        checkUpdate();
        wasAway = false;
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // Home pressed while already home.
        widgets.stopEditing();
        if (drawerOpen) closeDrawer(); else pager.go(0, true);
    }

    @Override public void onBackPressed() {
        if (overview != null) closeOverview();
        else if (drawerOpen) { if (!drawer.back()) closeDrawer(); } else if (!widgets.stopEditing()) pager.go(0, true);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        Ui.system(this);
        Ui.theme(repo.prefs);
        if (Layouts.open(this) != builtOpen) {
            recreate(); // folded or unfolded
            return;
        }
        if (pager.span != span()) { // turned between upright and sideways
            pager.span = span();
            pager.requestLayout();
            pager.go(0, false);
            drawDots();
        }
        widgets.render();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == REQ_HOME) return;
        if (request == REQ_VOICENOTE) {
            java.util.ArrayList<String> said = result == RESULT_OK && data != null
                    ? data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS) : null;
            if (said != null && !said.isEmpty() && !said.get(0).trim().isEmpty()) {
                String t = said.get(0).trim();
                keepNote(Character.toUpperCase(t.charAt(0)) + t.substring(1), "voice");
            }
            return;
        }
        if (request == DrawerView.REQ_VOICE) {
            java.util.ArrayList<String> said = result == RESULT_OK && data != null
                    ? data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS) : null;
            if (said != null && !said.isEmpty()) drawer.heard(said.get(0));
            return;
        }
        if (request == REQ_SCREENPIC) {
            if (result == RESULT_OK && data != null && data.getData() != null && !screenPicFor.isEmpty()) {
                try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
                    android.util.DisplayMetrics m = getResources().getDisplayMetrics();
                    if (!ScreenPics.save(this, screenPicFor, in, m.widthPixels, m.heightPixels)) throw new java.io.IOException("unreadable");
                    loadScreenPics();
                } catch (Exception e) {
                    Toast.makeText(this, "Couldn't read that picture", Toast.LENGTH_SHORT).show();
                }
            }
            screenPicFor = "";
            return;
        }
        if (request == REQ_LOCK) {
            Runnable go = afterUnlock;
            afterUnlock = null;
            if (result == RESULT_OK && go != null) go.run();
            return;
        }
        if (request == REQ_ICON) {
            if (result == RESULT_OK && data != null && data.getData() != null) iconPicked(data.getData());
            return;
        }
        widgets.result(request, result);
    }

    @Override protected void onDestroy() {
        repo.launcher.unregisterCallback(packages);
        Dots.changed = null;
        worker.shutdown();
        net.shutdown();
        super.onDestroy();
    }
}
