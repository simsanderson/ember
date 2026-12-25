package app.ember.launcher;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.UserHandle;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Real Android widgets on shelves: page 0 is home, pages 1 and up are widget screens. */
final class Widgets implements WidgetFrame.Host {
    static final int REQ_BIND = 1, REQ_CONFIGURE = 2;

    private static final class Item {
        int id, page, height, cols, when, col, row = -1; // height in dp; row -1 goes to the bottom
        Item(int id, int page, int height, int cols) { this.id = id; this.page = page; this.height = height; this.cols = cols; }
    }

    private final Activity a;
    private final AppRepo repo;
    private final AppWidgetManager manager;
    final AppWidgetHost host;
    private final List<Shelf> shelves = new ArrayList<Shelf>();
    private WidgetFrame editing;
    private final Runnable changed;
    private final List<Item> items = new ArrayList<Item>();
    private int pendingId = -1, pendingPage;
    private AppWidgetProviderInfo pending;
    private final Cards cards;
    private java.time.LocalDate renderedDay;

    Widgets(Activity activity, AppRepo r, Shelf home, Shelf page, Runnable onChange) {
        a = activity;
        repo = r;
        cards = new Cards(activity, r);
        changed = onChange;
        shelves.add(home);
        shelves.add(page);
        manager = AppWidgetManager.getInstance(a);
        host = new AppWidgetHost(a, 1024);
        for (String s : repo.prefs.getString("widgets", "").split(";")) {
            String[] f = s.split(",");
            if (f.length >= 3) try {
                items.add(new Item(Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        f.length > 3 ? Integer.parseInt(f[3]) : 2));
                Item last = items.get(items.size() - 1);
                if (f.length > 4) last.when = Integer.parseInt(f[4]);
                if (f.length > 6) {
                    last.col = Integer.parseInt(f[5]);
                    last.row = Integer.parseInt(f[6]);
                } else {
                    last.cols *= 2; // earlier versions had half and full width only
                }
            } catch (NumberFormatException damaged) { /* a damaged entry is skipped rather than stopping home from opening */ }
        }
        pendingId = repo.prefs.getInt("pendingId", -1);
        pendingPage = repo.prefs.getInt("pendingPage", 0);
        if (pendingId != -1) pending = manager.getAppWidgetInfo(pendingId);
    }

    private void save() {
        StringBuilder sb = new StringBuilder();
        for (Item i : items) sb.append(i.id).append(',').append(i.page).append(',').append(i.height).append(',').append(i.cols).append(',').append(i.when).append(',').append(i.col).append(',').append(i.row).append(';');
        repo.prefs.edit().putString("widgets", sb.toString()).apply();
    }

    /** Countdowns change at midnight and app rows when apps do. */
    void refreshCards(boolean appsChanged) {
        boolean any = false;
        for (Item i : items) any |= i.id < 0;
        if (any && (appsChanged || !java.time.LocalDate.now().equals(renderedDay))) render();
    }

    int count(int page) {
        int n = 0;
        for (WidgetFrame f : shelves.get(page).order) if (f.getVisibility() != android.view.View.GONE) n++;
        return n;
    }

    /** Home's shelf followed by one for each widget screen. */
    void screens(List<Shelf> all) {
        shelves.clear();
        shelves.addAll(all);
        for (final Shelf s : all) {
            s.tidied = new Runnable() {
                public void run() { // widgets were pulled back into view: remember where they are
                    for (WidgetFrame w : s.order) {
                        Item i = item(w.id);
                        if (i == null || w.getVisibility() == android.view.View.GONE) continue;
                        i.col = w.col;
                        i.row = w.row;
                        i.height = w.height;
                    }
                    save();
                }
            };
        }
    }

    int total(int page) {
        int n = 0;
        for (Item i : items) if (i.page == page) n++;
        return n;
    }

    int panes = 1; // pages side by side

    void swapScreens(int x, int y) {
        for (Item i : items) i.page = i.page == x ? y : i.page == y ? x : i.page;
        save();
    }

    /** Removes a screen with everything on it; later screens move up one. */
    void deleteScreen(int page) {
        for (java.util.Iterator<Item> all = items.iterator(); all.hasNext(); ) {
            Item i = all.next();
            if (i.page == page) {
                if (i.id > 0) host.deleteAppWidgetId(i.id);
                else repo.prefs.edit().remove("card:" + i.id).apply();
                all.remove();
            } else if (i.page > page) i.page--;
        }
        save();
    }

    Cards.Pairs pairs;
    Cards.Dirs dirs;

    /** The first card of a kind, or null. */
    private Item first(String type) {
        for (Item i : items) {
            JSONObject s = i.id < 0 ? spec(i.id) : null;
            if (s != null && type.equals(s.optString("type"))) return i;
        }
        return null;
    }

    boolean hasCard(String type) { return first(type) != null; }

    void removeCards(String type) {
        for (Item i = first(type); i != null; i = first(type)) {
            repo.prefs.edit().remove("card:" + i.id).apply();
            items.remove(i);
        }
        save();
        render();
    }

    void render() {
        editing = null;
        for (Shelf s : shelves) s.clear();
        renderedDay = java.time.LocalDate.now();
        for (Item it : items) {
            android.view.View content;
            if (it.id < 0) {
                JSONObject spec = spec(it.id);
                if (spec == null) continue;
                final int id = it.id;
                cards.keep = new Cards.Done() {
                    public void save(JSONObject changed) {
                        repo.prefs.edit().putString("card:" + id, changed.toString()).apply();
                        render();
                    }
                };
                cards.pairs = pairs;
                cards.dirs = dirs;
                content = cards.view(spec);
            } else {
                AppWidgetProviderInfo info = manager.getAppWidgetInfo(it.id);
                if (info == null) continue;
                content = host.createView(a.getApplicationContext(), it.id, info);
            }
            WidgetFrame frame = new WidgetFrame(a, it.id, it.height, it.cols, it.id < 0, content, this);
            frame.col = it.col;
            frame.row = it.row;
            if (it.page >= shelves.size()) it.page = shelves.size() - 1;
            shelves.get(it.page).add(frame);
            if (it.id > 0) resized(it, (android.appwidget.AppWidgetHostView) content);
        }
        schedule();
    }

    /** Set from the menu to reach widgets that are waiting for their time. */
    boolean showAll;

    /** Shows the widgets whose time it is. */
    void schedule() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        for (Shelf s : shelves) {
            for (WidgetFrame f : s.order) {
                Item i = item(f.id);
                boolean on = showAll || Schedule.shows(i.when, now.get(java.util.Calendar.DAY_OF_WEEK), now.get(java.util.Calendar.HOUR_OF_DAY));
                f.setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE);
                f.col = i.col;
                f.row = i.row;
            }
            s.settle(null);
            for (WidgetFrame f : s.order) { // new widgets now have a real row
                Item i = item(f.id);
                if (i.row < 0 && f.row >= 0) i.row = f.row;
            }
        }
        save();
        changed.run();
    }

    int hidden() {
        int n = 0;
        for (Shelf s : shelves) for (WidgetFrame f : s.order) if (f.getVisibility() == android.view.View.GONE) n++;
        return n;
    }

    private void resized(Item it, android.appwidget.AppWidgetHostView v) {
        float density = a.getResources().getDisplayMetrics().density;
        int width = Math.round(a.getResources().getDisplayMetrics().widthPixels / density) / panes - 32;
        width = (width + Shelf.GAP_DP) * it.cols / Grid.COLUMNS - Shelf.GAP_DP;
        v.updateAppWidgetSize(new Bundle(), width, it.height, width, it.height);
    }

    private Item item(int id) {
        for (Item i : items) if (i.id == id) return i;
        return null;
    }

    /** True if a widget was being edited and now isn't. */
    boolean stopEditing() {
        if (editing == null) return false;
        editing.edit(false);
        editing = null;
        return true;
    }

    @Override public void lifted(WidgetFrame f) {
        if (editing != null && editing != f) editing.edit(false);
        editing = f;
    }

    /** A drag or resize ended: remember the new order and sizes. */
    @Override public void changed(WidgetFrame f) {
        Item it = item(f.id);
        if (it == null) return;
        it.height = f.height;
        it.cols = f.cols;
        for (Shelf shelf : shelves) {
            for (WidgetFrame w : shelf.order) {
                Item i = item(w.id);
                if (w.getVisibility() == android.view.View.GONE) continue;
                i.col = w.col;
                i.row = w.row;
            }
        }
        save();
        if (f.id > 0) resized(it, (android.appwidget.AppWidgetHostView) f.getChildAt(0));
    }

    @Override public void action(WidgetFrame f, String what) {
        final Item it = item(f.id);
        stopEditing();
        if (it == null) return;
        if (what.equals("when")) {
            Sheet s = new Sheet(a, "Show this widget");
            for (int n = 0; n < Schedule.NAMES.length; n++) {
                final int when = n;
                s.item((it.when == n ? "\u2713  " : "") + Schedule.NAMES[n], new Runnable() {
                    public void run() {
                        it.when = when;
                        save();
                        schedule();
                    }
                });
            }
            s.show();
        } else if (what.equals("style")) {
            Sheet s = new Sheet(a, "Corners and see-through");
            final int[] radius = {8, 24, 40}, alpha = {45, 75, 100};
            String[] corners = {"Square corners", "Soft corners", "Round corners"}, glass = {"Clear", "Frosted", "Solid"};
            for (int n = 0; n < 3; n++) {
                final int r = radius[n], al = alpha[n];
                s.item(corners[n], new Runnable() { public void run() { restyle(it, "radius", r); } });
                s.item(glass[n], new Runnable() { public void run() { restyle(it, "alpha", al); } });
            }
            s.item("Back to normal", new Runnable() {
                public void run() { restyle(it, "radius", -1); restyle(it, "alpha", -1); }
            });
            s.show();
        } else if (what.equals("page")) {
            it.page = (it.page + 1) % shelves.size();
            it.row = -1;
            save();
            render();
        } else if (what.equals("remove")) {
            if (it.id > 0) host.deleteAppWidgetId(it.id);
            else repo.prefs.edit().remove("card:" + it.id).apply();
            items.remove(it);
            save();
            render();
        } else if (what.equals("edit")) {
            cards.edit(spec(it.id), new Cards.Done() {
                public void save(JSONObject spec) {
                    repo.prefs.edit().putString("card:" + it.id, spec.toString()).apply();
                    render();
                }
            });
        }
    }

    /** Everything that can be added, in one searchable list: the builder, then every app's widgets. */
    void pick(final int page) {
        final PackageManager pm = a.getPackageManager();
        final List<AppWidgetProviderInfo> all = new ArrayList<AppWidgetProviderInfo>();
        for (UserHandle u : ((android.os.UserManager) a.getSystemService(Context.USER_SERVICE)).getUserProfiles()) {
            all.addAll(manager.getInstalledProvidersForProfile(u));
        }
        final Collator col = Collator.getInstance();
        Collections.sort(all, new Comparator<AppWidgetProviderInfo>() {
            public int compare(AppWidgetProviderInfo x, AppWidgetProviderInfo y) {
                return col.compare(appName(pm, x.provider.getPackageName()), appName(pm, y.provider.getPackageName()));
            }
        });
        Sheet s = new Sheet(a, "Add a widget").searchable("Search widgets");
        s.item(null, "\u2728  Build your own", "Verse, note, countdown, app row or folder", new Runnable() {
            public void run() {
                cards.create(new Cards.Done() {
                    public void save(JSONObject spec) { addCard(spec, page); }
                });
            }
        });
        String last = "";
        float density = a.getResources().getDisplayMetrics().density;
        for (final AppWidgetProviderInfo i : all) {
            String app = appName(pm, i.provider.getPackageName());
            if (!app.equals(last)) s.header(app);
            last = app;
            Drawable preview = i.loadPreviewImage(a, 0);
            if (preview == null) preview = i.loadIcon(a, 0);
            int w = Math.max(1, Math.min(5, Math.round(i.minWidth / density / 73)));
            int h = Math.max(1, Math.min(5, Math.round(i.minHeight / density / 90)));
            s.preview(preview, i.loadLabel(pm), app + "  \u00B7  " + w + " \u00D7 " + h, new Runnable() {
                public void run() { add(i, page); }
            });
        }
        s.show();
    }

    /** True while the weather widget added from Settings is still on a screen. */
    // Built widgets share the shelves with real ones; their ids are negative.
    void addCard(JSONObject spec, int page) {
        int id = repo.prefs.getInt("cardId", 0) - 1;
        repo.prefs.edit().putInt("cardId", id).putString("card:" + id, spec.toString()).apply();
        String type = spec.optString("type");
        boolean tile = type.equals("app") || type.equals("dir") || type.equals("shortcut") || type.equals("contact");
        if (tile) { // one cell: the first free place, reading across then down, beside whatever is already there
            Item t = new Item(id, page, 84, 1);
            int rows = Shelf.rows(84);
            search:
            for (int row = 0; row < 300; row++) {
                for (int col = 0; col < Grid.COLUMNS; col++) {
                    Grid.Box b = new Grid.Box(col, row, 1, rows);
                    boolean clear = true;
                    for (Item o : items) {
                        if (o.page == page && o.row >= 0 && b.hits(new Grid.Box(o.col, o.row, o.cols, Shelf.rows(o.height)))) { clear = false; break; }
                    }
                    if (clear) { t.col = col; t.row = row; break search; }
                }
            }
            items.add(t);
            save();
            render();
            return;
        }
        items.add(new Item(id, page, heightOf(type, spec), Grid.COLUMNS));
        save();
        render();
    }

    /** How tall a new card of this kind starts, in dp. A stack takes the tallest of what is in it. */
    private static int heightOf(String type, JSONObject spec) {
        if (type.equals("stack")) {
            int most = 100;
            org.json.JSONArray in = spec.optJSONArray("items");
            for (int i = 0; in != null && i < in.length(); i++) {
                JSONObject c = in.optJSONObject(i);
                if (c != null) most = Math.max(most, heightOf(c.optString("type"), c));
            }
            return most;
        }
        return type.equals("apps") ? 90 : type.equals("verse") ? 150 : type.equals("folder") || type.equals("reading") ? 120
                : type.equals("weather") || type.equals("prayer") ? 180 : type.equals("worldclock") ? 150
                : type.equals("battery") || type.equals("storage") || type.equals("screenshots") ? 135
                : type.equals("screentime") || type.equals("pomodoro") || type.equals("clipboard") ? 130
                : type.equals("digest") ? 150
                : type.equals("news") ? 135
                : type.equals("goalchart") ? 210 : 100;
    }

    /** Changes one number in a card's look (corner size or see-through) and draws it again. */
    private void restyle(Item it, String key, int value) {
        JSONObject sp = spec(it.id);
        if (sp == null) return;
        try {
            if (value < 0) sp.remove(key); else sp.put(key, value);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        repo.prefs.edit().putString("card:" + it.id, sp.toString()).apply();
        render();
    }

    /** An app or folder tile on a screen's grid. */
    void addTile(int page, String type, String field, String value) {
        JSONObject o = new JSONObject();
        try { o.put("type", type).put(field, value); } catch (org.json.JSONException e) { throw new IllegalStateException(e); }
        addCard(o, page);
    }

    private JSONObject spec(int id) {
        try {
            return new JSONObject(repo.prefs.getString("card:" + id, ""));
        } catch (JSONException e) {
            return null;
        }
    }

    private static String appName(PackageManager pm, String p) {
        try {
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(p, 0)));
        } catch (PackageManager.NameNotFoundException e) {
            return p;
        }
    }

    private void add(AppWidgetProviderInfo info, int page) {
        pending = info;
        pendingPage = page;
        pendingId = host.allocateAppWidgetId();
        repo.prefs.edit().putInt("pendingId", pendingId).putInt("pendingPage", page).apply();
        if (manager.bindAppWidgetIdIfAllowed(pendingId, info.getProfile(), info.provider, null)) {
            configure();
        } else {
            // Android asks the user once whether this launcher may show widgets.
            Intent i = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.getProfile());
            a.startActivityForResult(i, REQ_BIND);
        }
    }

    private void configure() {
        boolean optional = android.os.Build.VERSION.SDK_INT >= 28
                && pending.configure != null
                && (pending.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
                && (pending.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0;
        if (pending.configure != null && !optional) {
            try {
                host.startAppWidgetConfigureActivityForResult(a, pendingId, 0, REQ_CONFIGURE, null);
                return;
            } catch (ActivityNotFoundException ignored) {
            } catch (SecurityException ignored) {
            }
        }
        finishAdd();
    }

    private void finishAdd() {
        int h = 110;
        if (pending != null) {
            float density = a.getResources().getDisplayMetrics().density;
            h = Math.max(80, Math.min(400, Math.round(pending.minHeight / density) + 16));
        }
        items.add(new Item(pendingId, pendingPage, h, Grid.COLUMNS));
        clearPending();
        save();
        render();
    }

    private void clearPending() {
        pendingId = -1;
        repo.prefs.edit().remove("pendingId").remove("pendingPage").apply();
    }

    void result(int request, int resultCode) {
        if (pendingId == -1) return;
        if (resultCode != Activity.RESULT_OK) {
            host.deleteAppWidgetId(pendingId);
            clearPending();
        } else if (request == REQ_BIND) {
            pending = manager.getAppWidgetInfo(pendingId);
            if (pending != null) configure();
        } else {
            finishAdd();
        }
    }
}
