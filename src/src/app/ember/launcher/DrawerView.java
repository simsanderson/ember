package app.ember.launcher;

import android.app.Activity;
import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;

/** All apps: search, grid and an A to Z strip down the side. */
final class DrawerView extends LinearLayout {
    private final AppRepo repo;
    private final ClusterView.Listener listener;
    private final EditText search;
    private final GridView grid;
    private final AlphaSlider letters;
    private String glow; // the letter being slid over
    private final LinearLayout switches;
    private final List<AppInfo> shown = new ArrayList<AppInfo>();
    private final BaseAdapter adapter;
    private final LinearLayout tabs;
    private final android.widget.FrameLayout body;
    private final TextView foldersTab, allTab, tagsTab;
    private final GridView folderGrid;
    private final BaseAdapter folderAdapter;
    private final List<String> folderNames = new ArrayList<String>();
    private Map<String, List<AppInfo>> folders = new LinkedHashMap<String, List<AppInfo>>();
    private Map<String, Double> scores = new HashMap<String, Double>();
    private String openFolder;
    private android.graphics.drawable.Drawable full, card;
    private boolean shade;
    Runnable expand; // turns the search shade into the whole drawer
    private String spot; // the app being pointed out after "show in folder"
    private boolean searchOnly;
    private TextView sectionsTab;
    private android.widget.ScrollView sections;
    private LinearLayout sectionList;
    static final int TILES = 0, SECTIONS = 1, ALL = 2;

    DrawerView(Context c, AppRepo r, ClusterView.Listener l) {
        super(c);
        repo = r;
        listener = l;
        setOrientation(VERTICAL);
        full = new Frost(this, 0, 0xB8100D20);
        setBackground(full);
        setClickable(true);
        int m = Ui.dp(c, 16);

        search = new EditText(c);
        search.setHint("Search apps");
        search.setTextColor(Ui.INK);
        search.setHintTextColor(0x80FFFFFF);
        search.setTextSize(17);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        search.setBackground(Ui.glass(c, 28));
        search.setPadding(Ui.dp(c, 22), Ui.dp(c, 14), Ui.dp(c, 22), Ui.dp(c, 14));
        LayoutParams sp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sp.setMargins(m, m, m, Ui.dp(c, 8));
        addView(search, sp);
        googleOnSearch(c);

        switches = quickRow(c);
        addView(switches, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        extras = new LinearLayout(c);
        extras.setOrientation(VERTICAL);
        extras.setPadding(0, 0, 0, Ui.dp(c, 24));
        results = new android.widget.ScrollView(c);
        results.addView(extras);
        results.setVisibility(GONE);
        results.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            public void onScrollChange(View v, int x, int y, int oldX, int oldY) { if (y != oldY) hideKeyboard(); }
        });
        addView(results, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));

        tabs = new LinearLayout(c);
        foldersTab = Ui.pill(c, "Folders", new OnClickListener() {
            public void onClick(View v) { show(TILES); }
        });
        sectionsTab = Ui.pill(c, "Sections", new OnClickListener() {
            public void onClick(View v) { show(SECTIONS); }
        });
        allTab = Ui.pill(c, "All apps", new OnClickListener() {
            public void onClick(View v) { show(ALL); }
        });
        tagsTab = Ui.pill(c, "Tags", new OnClickListener() {
            public void onClick(View v) { chooseTag(); }
        });
        LayoutParams tp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        tp.setMargins(Ui.dp(c, 4), 0, Ui.dp(c, 4), 0);
        tabs.addView(foldersTab, tp);
        tabs.addView(sectionsTab, tp);
        tabs.addView(allTab, tp);
        tabs.addView(tagsTab, tp);
        LayoutParams tl = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        tl.setMargins(Ui.dp(c, 12), Ui.dp(c, 4), Ui.dp(c, 12), Ui.dp(c, 4));
        addView(tabs, tl);

        folderGrid = new GridView(c);
        folderGrid.setNumColumns(Layouts.open(c) ? 5 : 3);
        folderGrid.setVerticalSpacing(Ui.dp(c, 14));
        folderGrid.setHorizontalSpacing(Ui.dp(c, 12));
        folderGrid.setSelector(android.R.color.transparent);
        folderGrid.setClipToPadding(false);
        folderGrid.setPadding(m, Ui.dp(c, 8), m, Ui.dp(c, 24));
        folderAdapter = new BaseAdapter() {
            public int getCount() { return folderNames.size() + 1; } // the last tile makes a new folder
            public Object getItem(int i) { return i < folderNames.size() ? folderNames.get(i) : null; }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) { return i < folderNames.size() ? tile(folderNames.get(i), old) : newTile(); }
            public int getViewTypeCount() { return 2; }
            public int getItemViewType(int i) { return i < folderNames.size() ? 0 : 1; }
        };
        folderGrid.setAdapter(folderAdapter);
        folderGrid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int i, long id) {
                if (i >= folderNames.size()) { newFolder(); return; }
                openFolder = folderNames.get(i);
                spot = null;
                filter();
                grid.setSelection(0);
                rise(grid);
            }
        });
        folderGrid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> p, View v, int i, long id) {
                if (i >= folderNames.size() || folderNames.get(i).equals("New")) return false;
                folderMenu(folderNames.get(i));
                return true;
            }
        });
        addView(folderGrid, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));

        sectionList = new LinearLayout(c);
        sectionList.setOrientation(VERTICAL);
        sectionList.setPadding(0, 0, 0, Ui.dp(c, 24));
        sections = new android.widget.ScrollView(c);
        sections.addView(sectionList);
        sections.setVisibility(GONE);
        addView(sections, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));

        body = new android.widget.FrameLayout(c);
        grid = new GridView(c);
        grid.setNumColumns(repo.prefs.getInt("drawerColumns", Layouts.open(c) ? 6 : 4));
        grid.setVerticalSpacing(Ui.dp(c, 14));
        grid.setSelector(android.R.color.transparent);
        grid.setClipToPadding(false);
        grid.setPadding(Ui.dp(c, 6), Ui.dp(c, 8), 0, Ui.dp(c, 24));
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) { return cell(shown.get(i), old); }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int i, long id) { pick(shown.get(i), v); }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> p, View v, int i, long id) {
                listener.hold(shown.get(i), v);
                return true;
            }
        });
        grid.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int state) { if (state != 0) hideKeyboard(); }
            public void onScroll(AbsListView v, int a, int b, int t) { }
        });
        body.addView(grid, new android.widget.FrameLayout.LayoutParams(-1, -1));

        letters = new AlphaSlider(c);
        letters.listener = new AlphaSlider.Listener() {
            public void letter(String letter, int position) {
                hideKeyboard();
                glow = letter;
                adapter.notifyDataSetChanged();
                grid.setSelectionFromTop(position, 0); // after the redraw, which would otherwise keep the old place
            }
            public void done() {
                glow = null;
                adapter.notifyDataSetChanged();
            }
        };
        body.addView(letters, new android.widget.FrameLayout.LayoutParams(Ui.dp(c, 150), -1));
        placeLetters();
        addView(body, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        placeSearch();

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c2) { }
            public void onTextChanged(CharSequence s, int a, int b, int c2) { filter(); }
            public void afterTextChanged(Editable e) { }
        });
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int id, KeyEvent e) {
                if (search.length() == 0) return true;
                boolean secret = false;
                for (AppInfo a : repo.apps) if (repo.set("privateApps").contains(a.key) && a.label.equalsIgnoreCase(search.getText().toString().trim())) secret = true;
                if (repo.prefs.getBoolean("recentOn", true) && !secret) {
                    repo.prefs.edit().putString("recentSearches", Recent.add(repo.prefs.getString("recentSearches", ""), search.getText().toString(), 8)).apply();
                }
                if (on("searchApps") && !shown.isEmpty()) pick(shown.get(0), null);
                else if (firstExtra != null) firstExtra.run();
                else if (on("searchWeb")) webSearch();
                return true;
            }
        });
    }

    private View cell(AppInfo a, View old) {
        LinearLayout box = (LinearLayout) old;
        if (box == null) {
            box = new LinearLayout(getContext());
            box.setOrientation(VERTICAL);
            box.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView i = new ImageView(getContext());
            box.addView(i, new LayoutParams(Ui.icon(getContext(), 56), Ui.icon(getContext(), 56)));
            TextView t = Ui.named(Ui.text(getContext(), "", Ui.label(12), Ui.INK));
            if (Ui.hideLabels) t.setVisibility(GONE);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(getContext(), 6), 0, 0);
            box.addView(t, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            TextView note = Ui.text(getContext(), "", 10, Ui.DIM);
            note.setMaxLines(2);
            note.setEllipsize(TextUtils.TruncateAt.END);
            note.setGravity(Gravity.CENTER);
            note.setVisibility(GONE);
            box.addView(note, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        TextView line = (TextView) box.getChildAt(2);
        List<Dots.Note> waiting = repo.prefs.getBoolean("noteLines", false) && repo.prefs.getBoolean("previews", true)
                ? Dots.notes(a) : java.util.Collections.<Dots.Note>emptyList();
        if (waiting.isEmpty()) {
            line.setVisibility(GONE);
        } else {
            Dots.Note n = waiting.get(0);
            String said = (n.title == null || n.title.isEmpty() ? "" : n.title + ": ") + (n.text == null ? "" : n.text);
            line.setText(said.replace('\n', ' ').trim());
            line.setVisibility(said.trim().isEmpty() ? GONE : VISIBLE);
        }
        String initial = a.label.isEmpty() ? "#" : a.label.substring(0, 1).toUpperCase(Locale.getDefault());
        if (!Character.isLetter(initial.charAt(0))) initial = "#";
        box.setAlpha(glow == null || glow.equals(initial) ? 1 : 0.25f);
        box.setBackground(a.key.equals(spot) ? Ui.round(getContext(), 0x55FF8A3D, 18) : null);
        ((ImageView) box.getChildAt(0)).setImageDrawable(new Dots.Icon(a));
        ((TextView) box.getChildAt(1)).setText(a.label);
        box.setContentDescription(a.label);
        return box;
    }

    // Carrying an app around the drawer: hold over Folders to see the folders, drop on one to move it there.
    private boolean dragTiles;
    private View dragLit;
    private boolean overTab;
    private final Runnable dragFolders = new Runnable() {
        public void run() {
            dragTiles = true;
            openFolder = null;
            spot = null;
            filter();
            rise(folderGrid);
        }
    };

    private static boolean hit(View v, int sx, int sy) {
        if (!v.isShown()) return false;
        int[] l = new int[2];
        v.getLocationOnScreen(l);
        return sx >= l[0] && sx <= l[0] + v.getWidth() && sy >= l[1] && sy <= l[1] + v.getHeight();
    }

    private int tileAt(int sx, int sy) {
        if (!folderGrid.isShown()) return -1;
        for (int i = 0; i < folderGrid.getChildCount(); i++) {
            if (hit(folderGrid.getChildAt(i), sx, sy)) return folderGrid.getFirstVisiblePosition() + i;
        }
        return -1;
    }

    void dragOver(int sx, int sy) {
        boolean tab = tabs.isShown() && !folderGrid.isShown() && hit(foldersTab, sx, sy);
        if (tab != overTab) {
            overTab = tab;
            removeCallbacks(dragFolders);
            if (tab) postDelayed(dragFolders, 500);
        }
        int i = tileAt(sx, sy);
        View now = i < 0 ? null : folderGrid.getChildAt(i - folderGrid.getFirstVisiblePosition());
        if (now != dragLit) {
            if (dragLit != null) dragLit.animate().scaleX(1).scaleY(1).setDuration(120).start();
            dragLit = now;
            if (now != null) now.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120).start();
        }
    }

    boolean dragDrop(final AppInfo a, int sx, int sy) {
        int i = tileAt(sx, sy);
        if (i < 0) return false;
        if (i >= folderNames.size()) { // the last tile makes a new folder, and the app goes into it
            Picker.ask(activity(), "Name the folder", "", new Picker.Text() {
                public void entered(String name) {
                    repo.setFolder(a, repo.createFolder(name));
                    filter();
                    if (changed != null) changed.run();
                }
            });
            return true;
        }
        String id = folderNames.get(i);
        if (id.equals("New")) return false;
        repo.setFolder(a, id);
        android.widget.Toast.makeText(getContext(), "Moved " + a.label + " to " + repo.folderName(id), android.widget.Toast.LENGTH_SHORT).show();
        if (changed != null) changed.run();
        return true;
    }

    void dragEnd() {
        removeCallbacks(dragFolders);
        overTab = false;
        if (dragLit != null) { dragLit.setScaleX(1); dragLit.setScaleY(1); dragLit = null; }
        if (dragTiles) { dragTiles = false; filter(); }
    }

    private int mode() {
        if (dragTiles) return TILES;
        return repo.prefs.getInt("drawerView", repo.prefs.getBoolean("drawerFolders", true) ? TILES : ALL);
    }

    private boolean foldersMode() { return mode() == TILES; }

    private void show(int view) {
        repo.prefs.edit().putInt("drawerView", view).apply();
        openFolder = null;
        spot = null;
        hideKeyboard();
        search.setText("");
        filter();
        sections.scrollTo(0, 0);
        rise(view == TILES ? folderGrid : view == SECTIONS ? sections : grid);
    }

    /** The folder tile an app actually appears under (small folders are gathered into Other). */
    private String home(AppInfo a) {
        for (Map.Entry<String, List<AppInfo>> e : folders.entrySet()) {
            if (e.getKey().equals("New")) continue;
            for (AppInfo b : e.getValue()) if (b.key.equals(a.key)) return e.getKey();
        }
        return null;
    }

    /** Closes search and opens the app's folder with the app lit up. */
    private void locate(AppInfo a) {
        String id = home(a);
        if (id == null) return;
        searchOnly = false;
        if (shade) expand.run();
        repo.prefs.edit().putInt("drawerView", TILES).apply();
        hideKeyboard();
        search.setText("");
        openFolder = id;
        spot = a.key;
        filter();
        for (int i = 0; i < shown.size(); i++) if (shown.get(i).key.equals(spot)) grid.setSelection(i);
        rise(grid);
    }

    private void drawSections() {
        sectionList.removeAllViews();
        Context c = getContext();
        List<AppInfo> recent = repo.recent(4);
        if (!recent.isEmpty()) {
            section(sectionList, "Recent");
            appRows(sectionList, recent, 4);
        }
        for (final String id : folderNames) {
            TextView title = Ui.text(c, repo.folderName(id), 15, Ui.INK);
            title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            title.setPadding(Ui.dp(c, 22), Ui.dp(c, 18), Ui.dp(c, 22), Ui.dp(c, 8));
            if (!id.equals("New")) {
                title.setOnLongClickListener(new OnLongClickListener() {
                    public boolean onLongClick(View v) { folderMenu(id); return true; }
                });
            }
            sectionList.addView(title);
            appRows(sectionList, folders.get(id), Integer.MAX_VALUE);
        }
        TextView add = Ui.pill(c, "+  New folder", new OnClickListener() {
            public void onClick(View v) { newFolder(); }
        });
        row(sectionList, add);
    }

    /** Icons four across. */
    private void appRows(LinearLayout into, List<AppInfo> list, int max) {
        Context c = getContext();
        LinearLayout line = null;
        for (int i = 0; i < Math.min(max, list.size()); i++) {
            if (i % 4 == 0) {
                line = new LinearLayout(c);
                line.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
                into.addView(line);
            }
            final AppInfo a = list.get(i);
            View cell = cell(a, null);
            cell.setContentDescription(a.label);
            cell.setOnClickListener(new OnClickListener() {
                public void onClick(View v) { listener.open(a, v); }
            });
            cell.setOnLongClickListener(new OnLongClickListener() {
                public boolean onLongClick(View v) { listener.hold(a, v); return true; }
            });
            line.addView(cell, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        }
        if (line != null) for (int i = line.getChildCount(); i < 4; i++) line.addView(new View(c), new LayoutParams(0, 1, 1));
    }

    /** A search result: tap the row to open the app, tap the pill to see where it lives. */
    private View result(final AppInfo a) {
        Context c = getContext();
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(c, 24), Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 6));
        ImageView icon = new ImageView(c);
        icon.setImageDrawable(new Dots.Icon(a));
        r.addView(icon, new LayoutParams(Ui.dp(c, 46), Ui.dp(c, 46)));
        TextView name = Ui.text(c, a.label, 17, Ui.INK);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(Ui.dp(c, 14), 0, Ui.dp(c, 8), 0);
        r.addView(name, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        String id = home(a);
        if (id != null) {
            TextView pill = Ui.pill(c, repo.folderName(id) + "  \u203A", new OnClickListener() {
                public void onClick(View v) { locate(a); }
            });
            pill.setTextSize(12);
            pill.setSingleLine(true);
            pill.setEllipsize(TextUtils.TruncateAt.END);
            pill.setMaxWidth(Ui.dp(c, 150));
            pill.setContentDescription("Show " + a.label + " in " + repo.folderName(id));
            r.addView(pill, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }
        r.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { listener.open(a, v); }
        });
        r.setOnLongClickListener(new OnLongClickListener() {
            public boolean onLongClick(View v) { listener.hold(a, v); return true; }
        });
        return r;
    }

    /** Takes fresh usage scores and re-sorts the folders. */
    void data(Map<String, Double> s) {
        scores = s;
        filter();
    }

    /** True if Back was used up by leaving a folder. */
    boolean back() {
        if (openFolder == null) return false;
        openFolder = null;
        spot = null;
        filter();
        rise(folderGrid);
        return true;
    }

    /** A quick grow-and-fade whenever a grid appears. */
    private static void rise(View v) {
        v.animate().cancel();
        v.setAlpha(0);
        v.setScaleX(0.93f);
        v.setScaleY(0.93f);
        v.animate().alpha(1).scaleX(1).scaleY(1).setDuration(Ui.ms(240)).start();
    }

    private View tile(String name, View old) {
        Context c = getContext();
        List<AppInfo> list = folders.get(name);
        LinearLayout box = (LinearLayout) old;
        if (box == null) {
            box = new LinearLayout(c);
            box.setOrientation(VERTICAL);
            box.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout square = new LinearLayout(c);
            square.setOrientation(VERTICAL);
            square.setGravity(Gravity.CENTER);
            square.setBackground(Ui.glass(c, 24));
            for (int row = 0; row < 2; row++) {
                LinearLayout line = new LinearLayout(c);
                line.setGravity(Gravity.CENTER);
                for (int col = 0; col < 2; col++) {
                    LayoutParams p = new LayoutParams(Ui.dp(c, 34), Ui.dp(c, 34));
                    p.setMargins(Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3));
                    line.addView(new ImageView(c), p);
                }
                square.addView(line);
            }
            TextView face = Ui.text(c, "", 40, Ui.INK);
            face.setGravity(Gravity.CENTER);
            face.setVisibility(GONE);
            square.addView(face);
            box.addView(square, new LayoutParams(Ui.dp(c, 92), Ui.dp(c, 92)));
            TextView t = Ui.text(c, "", 12, Ui.INK);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(0, Ui.dp(c, 6), 0, 0);
            t.setGravity(Gravity.CENTER);
            box.addView(t, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        LinearLayout square = (LinearLayout) box.getChildAt(0);
        square.getChildAt(1).setVisibility(list.size() > 2 ? VISIBLE : GONE);
        for (int at = 0; at < 4; at++) {
            ImageView i = (ImageView) ((LinearLayout) square.getChildAt(at / 2)).getChildAt(at % 2);
            i.setImageDrawable(at < list.size() ? new Dots.Icon(list.get(at)) : null);
        }
        int tint = FolderIcon.colourOf(repo.prefs, name);
        String emoji = FolderIcon.emojiOf(repo.prefs, name);
        if (tint != 0) {
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setCornerRadius(Ui.dp(c, 24));
            g.setColor((tint & 0xFFFFFF) | 0x99000000);
            square.setBackground(g);
        } else {
            square.setBackground(Ui.glass(c, 24));
        }
        TextView face = (TextView) square.getChildAt(2);
        face.setText(emoji);
        face.setVisibility(emoji.isEmpty() ? GONE : VISIBLE);
        if (!emoji.isEmpty()) {
            square.getChildAt(0).setVisibility(GONE);
            square.getChildAt(1).setVisibility(GONE);
        } else {
            square.getChildAt(0).setVisibility(VISIBLE);
        }
        ((TextView) box.getChildAt(1)).setText(repo.folderName(name));
        box.setContentDescription("Folder " + repo.folderName(name) + ", " + list.size() + " apps");
        return box;
    }

    private View newTile() {
        Context c = getContext();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView plus = Ui.text(c, "+", 30, Ui.DIM);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(Ui.glass(c, 24));
        box.addView(plus, new LayoutParams(Ui.dp(c, 92), Ui.dp(c, 92)));
        TextView t = Ui.text(c, "New folder", 12, Ui.DIM);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(c, 6), 0, 0);
        box.addView(t);
        return box;
    }

    private Activity activity() { return (Activity) getContext(); }

    private void newFolder() {
        Picker.ask(activity(), "Name the folder", "", new Picker.Text() {
            public void entered(String name) { chooseApps(repo.createFolder(name)); }
        });
    }

    private void chooseApps(final String id) {
        List<String> now = new ArrayList<String>();
        for (AppInfo a : repo.apps) if (repo.folderOf(a).equals(id)) now.add(a.key);
        filter();
        Picker.show(activity(), repo.folderName(id), repo.apps, now, Integer.MAX_VALUE, new Picker.Done() {
            public void picked(List<String> keys) {
                repo.setFolderApps(id, keys);
                filter();
                if (changed != null) changed.run();
            }
        });
    }

    /** Hold a folder: rename it, choose what is in it, put it on home or delete it. */
    void folderMenu(final String id) {
        Sheet s = new Sheet(activity(), repo.folderName(id));
        s.item("Choose apps", new Runnable() { public void run() { chooseApps(id); } });
        s.item("Rename", new Runnable() {
            public void run() {
                Picker.ask(activity(), "Rename folder", repo.folderName(id), new Picker.Text() {
                    public void entered(String name) { repo.renameFolder(id, name); filter(); if (changed != null) changed.run(); }
                });
            }
        });
        s.item(null, "Colour and emoji", "Tint the folder or put an emoji on it", new Runnable() {
            public void run() {
                FolderIcon.style(activity(), repo.prefs, id, new Runnable() {
                    public void run() { folderAdapter.notifyDataSetChanged(); if (changed != null) changed.run(); }
                });
            }
        });
        final boolean pinnedNow = repo.pinnedFolders().contains(id);
        s.item(null, pinnedNow ? "Unpin from the top" : "Pin to the top", "Pinned folders stay first, under New", new Runnable() {
            public void run() { repo.pinFolder(id, !pinnedNow); filter(); }
        });
        s.item("Put on home or dock", new Runnable() {
            public void run() {
                repo.prefs.edit().putBoolean("kept:" + id, true).apply(); // pinned folders keep their tile
                pin.folder(id);
            }
        });
        if (!id.equals("Other")) {
            s.item(null, "Delete folder", "The apps stay installed", new Runnable() {
                public void run() { repo.deleteFolder(id); filter(); if (changed != null) changed.run(); }
            });
        }
        s.show();
    }

    interface Pin {
        void folder(String id);
        void note(String text);
        void ask(String text);
        void voiceNote();
        void contact(String name, String lookup);
    }
    Runnable close;
    Runnable changed; // a folder was edited, so home may need redrawing
    private float downX, downY;
    private boolean pulling;
    private LinearLayout extras;
    private int searchNumber;
    private Runnable firstExtra;

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (shade) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            pulling = false;
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && !pulling) {
            float dx = e.getX() - downX, dy = e.getY() - downY;
            View list = results.getVisibility() == VISIBLE ? results : sections.getVisibility() == VISIBLE ? sections
                    : folderGrid.getVisibility() == VISIBLE ? folderGrid : grid;
            boolean onLetters = list == grid
                    && (letters.left ? downX < Ui.dp(getContext(), AlphaSlider.STRIP)
                    : downX > getWidth() - Ui.dp(getContext(), AlphaSlider.STRIP));
            // Only once the list is already at its top does a downward drag belong to the drawer.
            pulling = !onLetters && dy > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop() * 2
                    && dy > Math.abs(dx) * 1.5f && (downY < list.getTop() || !list.canScrollVertically(-1));
            if (pulling) hideKeyboard();
        }
        return pulling;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (shade) return true;
        float dy = Math.max(0, e.getRawY() - (downY + getTop()));
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            if (!pulling && e.getY() - downY > Ui.dp(getContext(), 24)) pulling = true;
            if (pulling) setTranslationY(dy);
        } else if (pulling) {
            pulling = false;
            if (e.getActionMasked() == MotionEvent.ACTION_UP && dy > Ui.dp(getContext(), 90)) close.run();
            else animate().translationY(0).setDuration(Ui.ms(160)).start();
        }
        return true;
    }

    private android.widget.ScrollView results;

    private boolean on(String source) { return repo.prefs.getBoolean(source, true); }

    /** Everything that matches what is typed: apps, phone settings, contacts, files and the web. */
    private void results(final String typed) {
        final LinearLayout live = extras;
        if (typed.isEmpty()) {
            live.removeAllViews();
            if (searchOnly) idle();
            firstExtra = null;
            ++searchNumber;
            return;
        }
        // Built off to the side, then swapped in once the contacts, shortcuts and files have been found, so the
        // list is replaced in one go instead of being cleared and then filled in piece by piece on every key.
        final LinearLayout stage = new LinearLayout(getContext());
        stage.setOrientation(VERTICAL);
        final boolean[] swapped = {false};
        settle = new Runnable() {
            public void run() {
                if (swapped[0]) return;
                swapped[0] = true;
                if (stage.getChildCount() == 0 && live.getChildCount() == 0) return;
                if (searchNumber != staged) return; // a newer search has started
                live.removeAllViews();
                while (stage.getChildCount() > 0) {
                    View v = stage.getChildAt(0);
                    stage.removeViewAt(0);
                    live.addView(v);
                }
            }
        };
        final Runnable commit = settle;
        waiting = false;
        extras = stage;
        try { build(typed); } finally { extras = live; }
        staged = searchNumber;
        if (!waiting) commit.run();
        else postDelayed(commit, live.getChildCount() == 0 ? 120 : 300);
    }

    private Runnable settle;
    private boolean waiting;
    private int staged;

    private void build(final String typed) {
        firstExtra = null;
        final int mine = ++searchNumber;
        final Context c = getContext();
        final String q = typed.trim();

        if (on("searchApps") && !shown.isEmpty()) {
            section(extras, "Apps");
            for (int i = 0; i < Math.min(8, shown.size()); i++) extras.addView(result(shown.get(i)));
        }

        final String number = Commands.phone(typed);
        jobs(typed, number);
        String said = q.toLowerCase(Locale.ROOT);
        if (said.equals("voice note") || said.equals("dictate") || said.equals("speak a note") || said.equals("dictation")) {
            section(extras, "Notes");
            extra(extras, "Speak a note", new Runnable() {
                public void run() { pin.voiceNote(); }
            });
        }
        String solved = number == null ? Calc.solve(q) : null; // 555-1234 is not a subtraction
        if (solved == null && number == null) solved = Answers.solve(q, java.time.LocalDate.now(), java.time.Instant.now(), DICE);
        final String answer = solved;
        if (answer != null) {
            section(extras, "Answer");
            extra(extras, "=  " + answer, new Runnable() {
                public void run() {
                    android.content.ClipboardManager clip = (android.content.ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
                    clip.setPrimaryClip(android.content.ClipData.newPlainText("answer", answer));
                    android.widget.Toast.makeText(c, "Copied", android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        }

        final String[] cur = repo.prefs.getBoolean("currency", true) && number == null ? Money.parse(typed) : null;
        if (cur != null) {
            section(extras, "Currency");
            final String head = cur[0] + " " + cur[1] + " in " + cur[2] + ":  ";
            final String[] result = {null};
            final TextView line = extra(extras, head + "looking up\u2026", new Runnable() {
                public void run() {
                    if (result[0] == null) return;
                    android.content.ClipboardManager clip = (android.content.ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
                    clip.setPrimaryClip(android.content.ClipData.newPlainText("amount", result[0]));
                    android.widget.Toast.makeText(c, "Copied", android.widget.Toast.LENGTH_SHORT).show();
                }
            });
            new Thread() {
                @Override public void run() {
                    final double rate = Money.lookup(cur[1], cur[2]);
                    line.post(new Runnable() {
                        public void run() {
                            if (rate > 0) { result[0] = Money.show(Double.parseDouble(cur[0]), rate, cur[2]); line.setText(head + result[0]); }
                            else line.setText(head + "couldn't get today's rate");
                        }
                    });
                }
            }.start();
        }

        final Object[] when = number == null && answer == null ? Commands.event(typed, java.time.LocalDate.now()) : null;
        if (when != null) {
            final java.time.LocalDateTime at = (java.time.LocalDateTime) when[1];
            section(extras, "Calendar");
            extra(extras, "\uFF0B  Add \u201C" + when[0] + "\u201D, " + at.format(java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.SHORT)),
                    new Runnable() {
                public void run() {
                    long begin = at.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
                    open(new Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                            .putExtra(android.provider.CalendarContract.Events.TITLE, String.valueOf(when[0]))
                            .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                            .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, begin + 3600000L));
                }
            });
        }

        LinearLayout phone = group(), people = group(), files = group(), web = group(), near = group();
        if (on("searchSettings")) {
            List<String[]> found = SystemSettings.search(q);
            if (!found.isEmpty()) section(phone, "Phone settings");
            for (final String[] s : found) {
                extra(phone, "\u2699  " + s[0], new Runnable() {
                    public void run() { open(new Intent(s[1])); }
                });
            }
        }
        final String[] quickLink = on("searchWeb") ? SearchEngines.shortcut(typed, repo.prefs.getString("webShortcuts", "")) : null;
        if (quickLink != null) {
            row(web, Ui.pill(c, quickLink[0] + ": " + typed.substring(typed.indexOf(' ')).trim(), new OnClickListener() {
                public void onClick(View v) { open(new Intent(Intent.ACTION_VIEW, Uri.parse(quickLink[1]))); }
            }));
        }
        if (on("searchWeb")) {
            int engine = repo.prefs.getInt("engine", 0);
            String where = engine == 0 || engine == SearchEngines.CUSTOM ? "the web" : SearchEngines.NAMES[engine];
            TextView t = Ui.pill(c, "Search " + where + " for \u201C" + q + "\u201D", new OnClickListener() {
                public void onClick(View v) { webSearch(); }
            });
            row(web, t);
        }

        if (repo.prefs.getBoolean("aiAsk", false) && q.length() > 3 && Brain.ready(c)) {
            row(web, Ui.pill(c, "\u2726  Ask Ember: \u201C" + q + "\u201D", new OnClickListener() {
                public void onClick(View v) { pin.ask(typed); }
            }));
        }

        if (repo.prefs.getBoolean("searchQuick", true) && q.length() > 2) {
            LinearLayout quick = group();
            section(quick, "Quick add");
            row(quick, Ui.pill(c, "Save as a note on my first screen", new OnClickListener() {
                public void onClick(View v) { pin.note(typed); }
            }));
            row(quick, Ui.pill(c, "Share, or send to a to-do or notes app", new OnClickListener() {
                public void onClick(View v) {
                    open(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, typed), "Add to"));
                }
            }));
        }

        final boolean permitted = c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        final boolean contacts = repo.prefs.getBoolean("contacts", false) && permitted;
        // A name, number or address typed that isn't a contact yet gets an Add button.
        final String mail = Commands.email(typed);
        final boolean nameLike = number == null && mail == null && answer == null && cur == null && shown.isEmpty() && when == null
                && q.length() >= 3 && q.split("\\s+").length <= 4 && q.matches("\\p{L}[\\p{L} .'\\-]{1,38}");
        final boolean askSaved = permitted && (number != null || mail != null || nameLike);
        if (!permitted && (number != null || mail != null)) addContactRow(people, typed, number, mail); // can't tell, so offer it

        if (repo.prefs.getBoolean("webSuggest", false) && on("searchWeb") && q.length() >= 3 && number == null && answer == null) {
            final LinearLayout webGroup = web;
            new Thread(new Runnable() {
                public void run() {
                    try { Thread.sleep(350); } catch (InterruptedException ignored) { }
                    if (mine != searchNumber) return;
                    String json = Suggest.fetch(q);
                    final List<String> ideas = json == null ? new ArrayList<String>() : Suggest.parse(json, q, 4);
                    post(new Runnable() {
                        public void run() {
                            if (mine != searchNumber) return;
                            for (final String s : ideas) {
                                extra(webGroup, "\u2315  " + s, new Runnable() {
                                    public void run() { webSearchFor(s); }
                                });
                            }
                        }
                    });
                }
            }).start();
        }
        if (repo.prefs.getBoolean("places", false) && WeatherCard.allowed(c) && q.length() >= 3 && number == null && answer == null && cur == null) {
            final LinearLayout nearGroup = near;
            new Thread(new Runnable() {
                public void run() {
                    try { Thread.sleep(700); } catch (InterruptedException ignored) { }
                    if (mine != searchNumber) return;
                    final android.location.Location here = lastKnown(c);
                    String ql = here == null ? null : Places.query(q, here.getLatitude(), here.getLongitude(), 8000);
                    String json = ql == null ? null : Places.fetch(ql);
                    final List<Places.Place> found = json == null ? new ArrayList<Places.Place>() : Places.parse(json, here.getLatitude(), here.getLongitude(), 3);
                    post(new Runnable() {
                        public void run() {
                            if (mine != searchNumber || found.isEmpty()) return;
                            section(nearGroup, "Near you");
                            boolean miles = WeatherCard.fahrenheit(repo.prefs);
                            for (final Places.Place p : found) {
                                extra(nearGroup, "\u25CE  " + p.name + "  \u00B7  " + Places.far(p.meters, miles) + (p.kind.isEmpty() ? "" : "  \u00B7  " + p.kind), new Runnable() {
                                    public void run() {
                                        open(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + p.lat + "," + p.lon + "?q=" + p.lat + "," + p.lon + "(" + Uri.encode(p.name) + ")")));
                                    }
                                });
                            }
                        }
                    });
                }
            }).start();
        }
        final boolean wantFiles = repo.prefs.getBoolean("files", false) && FileSearch.allowed(c);
        final boolean wantEvents = repo.prefs.getBoolean("searchEvents", false) && Agenda.allowed(c);
        final boolean wantWiki = repo.prefs.getBoolean("wiki", false) && number == null && answer == null && q.length() >= 3;
        final boolean wantShortcuts = repo.prefs.getBoolean("searchShortcuts", true) && q.length() >= 3;
        if (q.length() < 2 || (!contacts && !askSaved && !wantFiles && !wantEvents && !wantWiki && !wantShortcuts)) return;
        final LinearLayout peopleGroup = people, fileGroup = files, eventGroup = group(), wikiGroup = group(), shortGroup = group();
        final Runnable done = settle;
        waiting = true;
        new Thread(new Runnable() {
            public void run() {
                final List<String[]> found = contacts ? people(c, q) : new ArrayList<String[]>();
                final boolean unsaved = askSaved && (number != null ? !savedNumber(c, number) : mail != null ? !savedEmail(c, mail)
                        : found.isEmpty() && (contacts || people(c, q).isEmpty()));
                final List<FileSearch.Found> docs = wantFiles ? FileSearch.find(c, q, 6) : new ArrayList<FileSearch.Found>();
                final List<Agenda.Event> dates = wantEvents ? Agenda.search(c, q, 4) : new ArrayList<Agenda.Event>();
                final List<ShortcutIndex.Hit> keys = wantShortcuts ? ShortcutIndex.find(repo, q, 4) : new ArrayList<ShortcutIndex.Hit>();
                String[] wiki = null;
                if (wantWiki) { // a short wait, so a word still being typed isn't sent
                    try { Thread.sleep(500); } catch (InterruptedException ignored) { }
                    if (mine == searchNumber) wiki = Wiki.lookup(q);
                }
                final String[] about = wiki;
                post(new Runnable() {
                    public void run() {
                        if (mine != searchNumber) return; // the query has changed since
                        if (!keys.isEmpty()) section(shortGroup, "App shortcuts");
                        for (final ShortcutIndex.Hit h : keys) {
                            extra(shortGroup, "\u2197  " + h.label + "  \u00B7  " + h.app.label, new Runnable() {
                                public void run() {
                                    try {
                                        repo.launcher.startShortcut(h.info, null, null);
                                        if (close != null) close.run();
                                    } catch (RuntimeException ignored) { }
                                }
                            });
                        }
                        if (!dates.isEmpty()) section(eventGroup, "Calendar");
                        for (final Agenda.Event ev : dates) {
                            extra(eventGroup, "\u25F7  " + ev.text, new Runnable() {
                                public void run() {
                                    open(new Intent(Intent.ACTION_VIEW, android.content.ContentUris.withAppendedId(android.provider.CalendarContract.Events.CONTENT_URI, ev.id)));
                                }
                            });
                        }
                        if (about != null) {
                            section(wikiGroup, "Wikipedia");
                            TextView card = Ui.text(c, about[0] + "\n" + about[1], 14, Ui.INK);
                            card.setPadding(Ui.dp(c, 18), Ui.dp(c, 12), Ui.dp(c, 18), Ui.dp(c, 12));
                            card.setBackground(Ui.ripple(Ui.glass(c, 18)));
                            card.setMaxLines(6);
                            card.setEllipsize(TextUtils.TruncateAt.END);
                            card.setOnClickListener(new OnClickListener() {
                                public void onClick(View v) { open(new Intent(Intent.ACTION_VIEW, Uri.parse(about[2]))); }
                            });
                            row(wikiGroup, card);
                        }
                        if (unsaved) addContactRow(peopleGroup, typed, number, mail);
                        if (!found.isEmpty()) section(peopleGroup, "Contacts");
                        for (final String[] f : found) contactRow(peopleGroup, f);
                        if (!docs.isEmpty()) section(fileGroup, "Files");
                        for (final FileSearch.Found d : docs) {
                            extra(fileGroup, "\u25A4  " + d.name, new Runnable() {
                                public void run() {
                                    open(new Intent(Intent.ACTION_VIEW).setDataAndType(d.uri, d.type)
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
                                }
                            });
                        }
                        if (done != null) done.run();
                    }
                });
            }
        }).start();
    }

    /** A timer, an alarm or a phone number typed into search. */
    private void jobs(String typed, final String number) {
        final int seconds = Commands.timer(typed);
        final int[] at = Commands.alarm(typed);
        if (seconds > 0) {
            section(extras, "Timer");
            extra(extras, "Start a " + Commands.length(seconds) + " timer", new Runnable() {
                public void run() {
                    open(new Intent(android.provider.AlarmClock.ACTION_SET_TIMER)
                            .putExtra(android.provider.AlarmClock.EXTRA_LENGTH, seconds)
                            .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, false));
                }
            });
        } else if (at != null) {
            java.util.Calendar when = java.util.Calendar.getInstance();
            when.set(java.util.Calendar.HOUR_OF_DAY, at[0]);
            when.set(java.util.Calendar.MINUTE, at[1]);
            section(extras, "Alarm");
            extra(extras, "Set an alarm for " + android.text.format.DateFormat.getTimeFormat(getContext()).format(when.getTime()),
                    new Runnable() {
                public void run() {
                    open(new Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
                            .putExtra(android.provider.AlarmClock.EXTRA_HOUR, at[0])
                            .putExtra(android.provider.AlarmClock.EXTRA_MINUTES, at[1])
                            .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, false));
                }
            });
        } else if (Commands.stopwatch(typed)) {
            section(extras, "Stopwatch");
            extra(extras, "Open the stopwatch", new Runnable() {
                public void run() { Stopwatch.show(getContext()); }
            });
        } else if (Commands.scan(typed)) {
            section(extras, "QR code");
            extra(extras, "Open the camera to scan a code", new Runnable() {
                public void run() { open(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); }
            });
        } else if (number != null) {
            section(extras, "Phone number");
            extra(extras, "Call " + typed, new Runnable() {
                public void run() { open(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))); }
            });
            extra(extras, "Text " + typed, new Runnable() {
                public void run() { open(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))); }
            });
        }
        final String mail = Commands.email(typed), site = Commands.site(typed), place = Commands.place(typed);
        if (mail != null) {
            section(extras, "Email");
            extra(extras, "Write to " + mail, new Runnable() {
                public void run() { open(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", mail, null))); }
            });
        } else if (site != null) {
            section(extras, "Website");
            extra(extras, "Open " + site.replace("https://", ""), new Runnable() {
                public void run() { open(new Intent(Intent.ACTION_VIEW, Uri.parse(site))); }
            });
        } else if (place != null) {
            section(extras, "Maps");
            extra(extras, "Search maps for \u201C" + place + "\u201D", new Runnable() {
                public void run() { open(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(place)))); }
            });
        }
    }

    /** A contact on one line: the name, and Call and Text at the right. */
    private void contactRow(LinearLayout into, final String[] f) {
        final Context c = getContext();
        final Runnable sheet = new Runnable() {
            public void run() {
                ContactSheet.show((android.app.Activity) c, f[0], f[1], new Runnable() {
                    public void run() { pin.contact(f[0], f[1]); }
                });
            }
        };
        if (firstExtra == null) firstExtra = sheet;
        LinearLayout line = new LinearLayout(c);
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = Ui.pill(c, "\u263A  " + f[0], new OnClickListener() {
            public void onClick(View v) { sheet.run(); }
        });
        name.setGravity(Gravity.CENTER_VERTICAL);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        line.addView(name, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        if (f[2] != null) {
            String[] labels = {"Call", "Text"};
            for (int i = 0; i < 2; i++) {
                final boolean call = i == 0;
                TextView b = Ui.pill(c, labels[i], new OnClickListener() {
                    public void onClick(View v) {
                        open(call ? new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", f[2], null))
                                : new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", f[2], null)));
                    }
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT);
                p.setMargins(Ui.dp(c, 6), 0, 0, 0);
                line.addView(b, p);
            }
        }
        LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dp(c, 16), Ui.dp(c, 3), Ui.dp(c, 16), Ui.dp(c, 3));
        into.addView(line, p);
    }

    /** An Add button for something typed that isn't in the contacts: it opens the phone's new-contact page filled in. */
    private void addContactRow(LinearLayout into, final String typed, final String number, final String mail) {
        section(into, "Not in your contacts");
        final String t = typed.trim();
        extra(into, "\uFF0B  Add \u201C" + t + "\u201D to contacts", new Runnable() {
            public void run() {
                Intent add = new Intent(Intent.ACTION_INSERT, android.provider.ContactsContract.Contacts.CONTENT_URI);
                if (number != null) add.putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, number);
                else if (mail != null) add.putExtra(android.provider.ContactsContract.Intents.Insert.EMAIL, mail);
                else add.putExtra(android.provider.ContactsContract.Intents.Insert.NAME, t);
                open(add);
            }
        });
    }

    private static boolean savedNumber(Context c, String number) {
        try (android.database.Cursor r = c.getContentResolver().query(Uri.withAppendedPath(
                android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)), new String[] {"_id"}, null, null, null)) {
            return r != null && r.moveToFirst();
        } catch (RuntimeException e) {
            return true; // can't tell, so don't nag
        }
    }

    private static boolean savedEmail(Context c, String mail) {
        try (android.database.Cursor r = c.getContentResolver().query(Uri.withAppendedPath(
                android.provider.ContactsContract.CommonDataKinds.Email.CONTENT_LOOKUP_URI, Uri.encode(mail)), new String[] {"_id"}, null, null, null)) {
            return r != null && r.moveToFirst();
        } catch (RuntimeException e) {
            return true;
        }
    }

    /** The newest place the phone knows it was, or null. */
    private static android.location.Location lastKnown(Context c) {
        android.location.LocationManager lm = (android.location.LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        android.location.Location best = null;
        if (lm == null) return null;
        for (String p : lm.getProviders(true)) {
            try {
                android.location.Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            } catch (SecurityException e) {
                return null;
            }
        }
        return best;
    }

    static String numberOf(Context c, String contactId) {
        try (android.database.Cursor r = c.getContentResolver().query(
                android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[] {android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER},
                android.provider.ContactsContract.CommonDataKinds.Phone.CONTACT_ID + "=?", new String[] {contactId},
                android.provider.ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY + " DESC")) {
            return r != null && r.moveToFirst() ? r.getString(0) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static List<String[]> people(Context c, String q) {
        List<String[]> found = new ArrayList<String[]>();
        Uri uri = Uri.withAppendedPath(android.provider.ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(q));
        try (android.database.Cursor r = c.getContentResolver().query(uri,
                new String[] {"_id", "lookup", "display_name"}, null, null, null)) {
            while (r != null && r.moveToNext() && found.size() < 4) {
                found.add(new String[] {r.getString(2), android.provider.ContactsContract.Contacts
                        .getLookupUri(r.getLong(0), r.getString(1)).toString(), numberOf(c, r.getString(0))});
            }
        } catch (RuntimeException ignored) { }
        return found;
    }

    /** A block of results. Blocks keep their order even when slow ones arrive late. */
    /** A link, number or address on the clipboard gets a button of its own, if that is switched on. */
    private void copied() {
        if (!repo.prefs.getBoolean("clipRow", false)) return;
        final Context c = getContext();
        String text = null;
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            android.content.ClipData d = cm.getPrimaryClip();
            if (d != null && d.getItemCount() > 0 && d.getItemAt(0).getText() != null) text = d.getItemAt(0).getText().toString().trim();
        } catch (RuntimeException ignored) { }
        if (text == null || text.isEmpty() || text.length() > 200) return;
        final String t = text, number = Commands.phone(t), mail = Commands.email(t);
        if (t.matches("(?i)https?://\\S+")) {
            section(extras, "Copied");
            row(extras, Ui.pill(c, "Open " + t.replaceFirst("(?i)https?://", ""), new OnClickListener() {
                public void onClick(View v) { open(new Intent(Intent.ACTION_VIEW, Uri.parse(t))); }
            }));
        } else if (number != null) {
            section(extras, "Copied");
            row(extras, Ui.pill(c, "Call " + t, new OnClickListener() {
                public void onClick(View v) { open(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))); }
            }));
            row(extras, Ui.pill(c, "Text " + t, new OnClickListener() {
                public void onClick(View v) { open(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))); }
            }));
        } else if (mail != null) {
            section(extras, "Copied");
            row(extras, Ui.pill(c, "Email " + t, new OnClickListener() {
                public void onClick(View v) { open(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", mail, null))); }
            }));
        }
    }

    /** Before anything is typed: switches, then what you used and installed lately. */
    private void idle() {
        extras.addView(quickRow(getContext()));
        row(extras, Ui.pill(getContext(), "\u25CF  Speak a note", new OnClickListener() {
            public void onClick(View v) { pin.voiceNote(); }
        }));
        copied();
        final List<String> searched = repo.prefs.getBoolean("recentOn", true) ? Recent.list(repo.prefs.getString("recentSearches", "")) : new ArrayList<String>();
        if (!searched.isEmpty()) {
            section(extras, "Recent searches");
            for (int i = 0; i < Math.min(4, searched.size()); i++) {
                final String q = searched.get(i);
                extra(extras, "\u21BA  " + q, new Runnable() {
                    public void run() { search.setText(q); search.setSelection(q.length()); }
                }).setOnLongClickListener(new OnLongClickListener() {
                    public boolean onLongClick(View v) { // hold one to forget just that search
                        repo.prefs.edit().putString("recentSearches", Recent.remove(repo.prefs.getString("recentSearches", ""), q)).apply();
                        filter();
                        return true;
                    }
                });
            }
            extra(extras, "Clear recent searches", new Runnable() {
                public void run() { repo.prefs.edit().remove("recentSearches").apply(); filter(); }
            });
        }
        if (repo.prefs.getBoolean("files", false) && repo.prefs.getBoolean("recentFiles", true) && FileSearch.allowed(getContext())) {
            final LinearLayout fileBlock = group();
            new Thread(new Runnable() {
                public void run() {
                    final List<FileSearch.Found> latest = FileSearch.recent(getContext(), 4);
                    post(new Runnable() {
                        public void run() {
                            if (latest.isEmpty()) return;
                            section(fileBlock, "Recent files");
                            for (final FileSearch.Found d : latest) {
                                extra(fileBlock, "\u25A4  " + d.name, new Runnable() {
                                    public void run() {
                                        open(new Intent(Intent.ACTION_VIEW).setDataAndType(d.uri, d.type)
                                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
                                    }
                                });
                            }
                        }
                    });
                }
            }).start();
        }
        if (repo.prefs.getBoolean("aiNow", false)) {
            Brain.suggest(getContext(), repo);
            List<AppInfo> picked = Brain.suggested(repo);
            if (!picked.isEmpty()) {
                section(extras, "Suggested for now");
                appRows(extras, picked, 4);
            }
        }
        if (repo.prefs.getBoolean("aroundNow", true)) {
            List<AppInfo> now = repo.aroundNow(4);
            if (!now.isEmpty()) {
                section(extras, "Around now");
                appRows(extras, now, 4);
            }
        }
        List<AppInfo> recent = repo.recent(4);
        if (!recent.isEmpty()) {
            section(extras, "Recent");
            appRows(extras, recent, 4);
        }
        List<AppInfo> fresh = folders.get("New");
        if (fresh != null) {
            section(extras, "Newly installed");
            appRows(extras, fresh, 4);
        }
    }

    private LinearLayout quickRow(Context c) {
        LinearLayout row = new LinearLayout(c);
        row.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 12), 0);
        String[] names = {"Flashlight", "Wi\u2011Fi", "Bluetooth", "Sound", "Voice"};
        for (int i = 0; i < names.length; i++) {
            final int which = i;
            TextView t = Ui.pill(c, names[i], new OnClickListener() {
                public void onClick(View v) { flip(which); }
            });
            t.setTextSize(12);
            t.setSingleLine(true);
            t.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 10));
            LayoutParams p = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            p.setMargins(Ui.dp(c, 3), 0, Ui.dp(c, 3), 0);
            row.addView(t, p);
        }
        return row;
    }

    private void flip(int which) {
        if (which == 0) Torch.toggle(getContext());
        else if (which == 1) open(new Intent(android.os.Build.VERSION.SDK_INT >= 29
                ? android.provider.Settings.Panel.ACTION_WIFI : android.provider.Settings.ACTION_WIFI_SETTINGS));
        else if (which == 2) open(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
        else if (which == 3) ((android.media.AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE))
                .adjustVolume(android.media.AudioManager.ADJUST_SAME, android.media.AudioManager.FLAG_SHOW_UI);
        else listen();
    }

    static final int REQ_VOICE = 72;

    /** Android's own speech screen; what it hears comes back to heard(). */
    private void listen() {
        try {
            ((android.app.Activity) getContext()).startActivityForResult(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM), REQ_VOICE);
        } catch (RuntimeException e) {
            android.widget.Toast.makeText(getContext(), "No speech recogniser on this phone", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    void heard(String text) {
        search.setText(text);
        search.setSelection(text.length());
    }

    /** A list of the tags in use; picking one searches for it. */
    private void chooseTag() {
        if (!(getContext() instanceof android.app.Activity)) return;
        Sheet s = new Sheet((android.app.Activity) getContext(), "Tags").searchable("Search tags");
        for (final Map.Entry<String, Integer> t : repo.tagCounts().entrySet()) {
            s.item(null, "#" + t.getKey(), t.getValue() + (t.getValue() == 1 ? " app" : " apps"), new Runnable() {
                public void run() {
                    search.setText(t.getKey());
                    search.setSelection(search.getText().length());
                }
            });
        }
        s.show();
    }

    private LinearLayout group() {
        LinearLayout g = new LinearLayout(getContext());
        g.setOrientation(VERTICAL);
        extras.addView(g);
        return g;
    }

    private void section(LinearLayout into, String title) {
        TextView t = Ui.text(getContext(), title.toUpperCase(Locale.getDefault()), 12, Ui.ACCENT);
        t.setPadding(Ui.dp(getContext(), 24), Ui.dp(getContext(), 14), 0, Ui.dp(getContext(), 4));
        into.addView(t);
    }

    private void row(LinearLayout into, TextView t) {
        LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dp(getContext(), 16), Ui.dp(getContext(), 3), Ui.dp(getContext(), 16), Ui.dp(getContext(), 3));
        into.addView(t, p);
    }

    private static final java.util.Random DICE = new java.util.Random();

    private TextView extra(LinearLayout into, String label, final Runnable r) {
        if (firstExtra == null) firstExtra = r;
        TextView t = Ui.pill(getContext(), label, new OnClickListener() {
            public void onClick(View v) { r.run(); }
        });
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        row(into, t);
        return t;
    }

    private void open(Intent i) {
        try {
            getContext().startActivity(i);
        } catch (RuntimeException e) {
            android.widget.Toast.makeText(getContext(), "Couldn't open that", android.widget.Toast.LENGTH_SHORT).show();
        }
    }
    Pin pin;

    /** The alphabet lies over one edge of the grid, which makes room for it on that side. */
    private void placeLetters() {
        boolean left = !"right".equals(repo.prefs.getString("lettersSide", "left"));
        letters.left = left;
        ((android.widget.FrameLayout.LayoutParams) letters.getLayoutParams()).gravity = left ? Gravity.LEFT : Gravity.RIGHT;
        int strip = Ui.dp(getContext(), AlphaSlider.STRIP), edge = Ui.dp(getContext(), 6);
        grid.setPadding(left ? strip : edge, Ui.dp(getContext(), 8), left ? edge : strip, Ui.dp(getContext(), 24));
        letters.requestLayout();
        letters.invalidate();
    }

    private double used(AppInfo a) {
        Double d = scores == null ? null : scores.get(a.key);
        return d == null ? 0 : d;
    }

    /** Opens an app from the list, remembering it against each start of what was typed. */
    private void pick(AppInfo a, View v) {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        if (!q.isEmpty()) {
            android.content.SharedPreferences.Editor e = repo.prefs.edit();
            for (int n = 1; n <= Math.min(q.length(), 8); n++) e.putString("picked:" + q.substring(0, n), a.key);
            e.apply();
        }
        listener.open(a, v);
    }

    /** The search box and quick switches go at the bottom, within thumb reach, if you chose that. */
    private void placeSearch() {
        boolean bottom = repo.prefs.getBoolean("drawerBottom", false);
        if (indexOfChild(search) < 0 || (indexOfChild(search) > indexOfChild(body)) == bottom) return;
        Context c = getContext();
        int m = Ui.dp(c, 16);
        removeView(search);
        removeView(switches);
        LayoutParams sp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        LayoutParams wp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        if (bottom) {
            sp.setMargins(m, Ui.dp(c, 8), m, m);
            addView(switches, wp);
            addView(search, sp);
        } else {
            sp.setMargins(m, m, m, Ui.dp(c, 8));
            addView(search, 0, sp);
            addView(switches, 1, wp);
        }
    }

    void filter() {
        placeLetters();
        placeSearch();
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        folders = repo.folders(scores);
        folderNames.clear();
        folderNames.addAll(folders.keySet());
        folderAdapter.notifyDataSetChanged();
        if (openFolder != null && !folders.containsKey(openFolder)) openFolder = null;
        boolean browsing = q.isEmpty() && !searchOnly;
        boolean tiles = browsing && foldersMode() && openFolder == null;
        boolean asSections = browsing && mode() == SECTIONS;
        folderGrid.setVisibility(tiles ? VISIBLE : GONE);
        sections.setVisibility(asSections ? VISIBLE : GONE);
        body.setVisibility(browsing && !tiles && !asSections ? VISIBLE : GONE);
        results.setVisibility(q.isEmpty() && !searchOnly ? GONE : VISIBLE);
        tabs.setVisibility(browsing ? VISIBLE : GONE);
        tagsTab.setVisibility(repo.tagCounts().isEmpty() ? GONE : VISIBLE);
        switches.setVisibility(browsing ? VISIBLE : GONE);
        foldersTab.setAlpha(mode() == TILES ? 1 : 0.5f);
        sectionsTab.setAlpha(mode() == SECTIONS ? 1 : 0.5f);
        allTab.setAlpha(mode() == ALL ? 1 : 0.5f);
        foldersTab.setText(openFolder == null ? "Folders" : "\u2039  " + repo.folderName(openFolder));
        if (q.isEmpty() && !searchOnly) {
            search.setHint(foldersMode() && openFolder != null && repo.prefs.getBoolean("searchInFolder", true) ? "Search in " + repo.folderName(openFolder)
                    : on("searchWeb") ? "Search phone and web" : "Search phone");
        }
        boolean inFolder = q.isEmpty() && foldersMode() && openFolder != null;
        shown.clear();
        if (q.isEmpty()) {
            shown.addAll(inFolder ? folders.get(openFolder) : repo.visible()); // A to Z, for the letter strip
        } else {
            final Map<AppInfo, Integer> rank = new HashMap<AppInfo, Integer>();
            List<AppInfo> wide = repo.searchable(q.length() >= 3);
            if (foldersMode() && openFolder != null && repo.prefs.getBoolean("searchInFolder", true)) {
                wide = new ArrayList<AppInfo>(wide);
                wide.retainAll(folders.get(openFolder));
            }
            final List<AppInfo> pool = wide;
            for (AppInfo a : pool) {
                int r = Match.rank(a.label, q);
                for (String nick : repo.prefs.getString("nick:" + a.key, "").split(",")) {
                    int n = nick.trim().isEmpty() ? Match.NONE : Match.rank(nick.trim(), q);
                    if (n != Match.NONE && (r == Match.NONE || n < r)) r = n;
                }
                int tag = Tags.rank(repo.prefs.getString("tags:" + a.key, ""), q);
                if (tag != Match.NONE && (r == Match.NONE || tag + 1 < r)) r = tag + 1; // a tag fits a little less well than the name
                if (r != Match.NONE) rank.put(a, r);
            }
            // Picked for these letters before, then how well the name fits, then how much you use it.
            final String picked = repo.prefs.getString("picked:" + q, "");
            for (AppInfo a : pool) if (rank.containsKey(a)) shown.add(a);
            Collections.sort(shown, new Comparator<AppInfo>() {
                public int compare(AppInfo a, AppInfo b) {
                    int c = Boolean.compare(b.key.equals(picked), a.key.equals(picked));
                    if (c == 0) c = rank.get(a) - rank.get(b);
                    return c != 0 ? c : Double.compare(used(b), used(a));
                }
            });
        }
        adapter.notifyDataSetChanged();
        results(search.getText().toString().trim());

        if (asSections) drawSections();

        letters.clear();
        if (!browsing || inFolder || asSections) return;
        String last = "";
        for (int i = 0; i < shown.size(); i++) {
            String l = shown.get(i).label.substring(0, shown.get(i).label.isEmpty() ? 0 : 1)
                    .toUpperCase(Locale.getDefault());
            if (l.isEmpty() || !Character.isLetter(l.charAt(0))) l = "#";
            if (l.equals(last)) continue;
            last = l;
            letters.add(l, i);
        }
    }

    private void webSearch() { webSearchFor(search.getText().toString().trim()); }

    private void webSearchFor(String q) {
        String url = SearchEngines.url(repo.prefs.getInt("engine", 0), repo.prefs.getString("engineUrl", ""), q);
        try {
            // The phone's own search only fills its box and waits for another tap, so go straight to the results.
            if (url == null) url = SearchEngines.url(1, "", q);
            getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (RuntimeException e) {
            open(new Intent(Intent.ACTION_VIEW, Uri.parse(SearchEngines.url(1, "", q))));
        }
    }

    /** A short card that grows with its results, or the whole screen. */
    void shade(boolean on) {
        shade = on;
        if (card == null) card = new Frost(this, 28, 0xE0181430);
        setBackground(on ? card : full);
        results.setLayoutParams(on ? new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                : new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        extras.setPadding(0, 0, 0, Ui.dp(getContext(), on ? 10 : 24));
    }

    @Override protected void onMeasure(int w, int h) {
        // The shade stops short of the keyboard; its results scroll inside it.
        if (shade) h = MeasureSpec.makeMeasureSpec(Math.round(getResources().getDisplayMetrics().heightPixels * 0.56f),
                MeasureSpec.AT_MOST);
        super.onMeasure(w, h);
    }

    /** Opened from the search bar on home: just a box and the keyboard, no drawer. Call after reset(). */
    void searchOnly() {
        searchOnly = true;
        filter();
        search.requestFocus();
        search.post(new Runnable() {
            public void run() { imm().showSoftInput(search, 0); }
        });
    }

    void reset(boolean keyboard) {
        searchOnly = false;
        openFolder = null;
        spot = null;
        search.setText("");
        search.setHint(on("searchWeb") ? "Search phone and web" : "Search phone");
        filter();
        results.scrollTo(0, 0);
        grid.setSelection(0);
        rise(folderGrid);
        rise(grid);
        if (keyboard && mode() == ALL) {
            search.requestFocus();
            imm().showSoftInput(search, 0);
        }
    }

    /** The Google app's icon at the right of the search box: tap it to search Google for what is typed. */
    private void googleOnSearch(final Context c) {
        final String google = "com.google.android.googlequicksearchbox";
        if (c.getPackageManager().getLaunchIntentForPackage(google) == null) return;
        try {
            android.graphics.drawable.Drawable icon = c.getPackageManager().getApplicationIcon(google);
            final int size = Ui.dp(c, 24);
            icon.setBounds(0, 0, size, size);
            search.setCompoundDrawables(null, null, icon, null);
            search.setCompoundDrawablePadding(Ui.dp(c, 8));
            search.setOnTouchListener(new View.OnTouchListener() {
                public boolean onTouch(View v, android.view.MotionEvent e) {
                    if (e.getActionMasked() != android.view.MotionEvent.ACTION_UP
                            || e.getX() < v.getWidth() - search.getPaddingRight() - size - Ui.dp(c, 12)) return false;
                    String typed = search.getText().toString().trim();
                    Intent go = typed.isEmpty() ? c.getPackageManager().getLaunchIntentForPackage(google)
                            : new Intent(Intent.ACTION_WEB_SEARCH).setPackage(google).putExtra(android.app.SearchManager.QUERY, typed);
                    try { c.startActivity(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
                    return true;
                }
            });
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
    }

    void hideKeyboard() {
        imm().hideSoftInputFromWindow(getWindowToken(), 0);
        search.clearFocus();
    }

    private InputMethodManager imm() {
        return (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
    }
}
