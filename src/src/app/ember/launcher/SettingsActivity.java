package app.ember.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Everything adjustable, in one place. */
public final class SettingsActivity extends Activity {
    private static final int REQ_PHOTO = 7, REQ_SAVE = 8, REQ_LOAD = 9, REQ_TREE = 10, REQ_PEOPLE = 11, REQ_VAULT = 12;
    static boolean restored;
    private AppRepo repo;
    private SharedPreferences prefs;
    private Walls walls;
    private LinearLayout list;
    private ScrollView scroll;
    private android.widget.EditText find;
    private TextView back, title;
    private String page; // the open category, or null for the front page
    private final java.util.List<String[]> sections = new java.util.ArrayList<String[]>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ui.density = getSharedPreferences("ember", MODE_PRIVATE).getInt("density", 0);
        repo = new AppRepo(this);
        prefs = repo.prefs;
        Ui.system(this);
        Ui.theme(prefs);
        getWindow().getDecorView().setSystemUiVisibility(Ui.light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        walls = new Walls(this, prefs);
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.pBg());
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        list.setPadding(p, p, p, p * 2);
        scroll.addView(list);

        page = state == null ? getIntent().getStringExtra("page") : state.getString("page");
        find = new android.widget.EditText(this);
        find.setHint("Search settings");
        find.setSingleLine(true);
        find.setTextColor(Ui.pInk());
        find.setHintTextColor(Ui.wash(0x80FFFFFF));
        find.setTextSize(16);
        find.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        find.setBackground(Ui.pglass(this, 24));
        find.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 12));
        find.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(android.text.Editable e) {
                filter();
                scroll.scrollTo(0, 0);
            }
        });

        // The box stays put above the list.
        LinearLayout page0 = new LinearLayout(this);
        page0.setOrientation(LinearLayout.VERTICAL);
        page0.setBackgroundColor(Ui.pBg());
        page0.setFitsSystemWindows(true);
        page0.setFocusableInTouchMode(true); // so the keyboard waits to be asked for
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.setMargins(p, Ui.dp(this, 4), p, Ui.dp(this, 4));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        back = Ui.text(this, "\u2190", 24, Ui.pInk());
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("Back");
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { go(null); }
        });
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        title = Ui.text(this, "Ember settings", 26, Ui.pInk());
        title.setPadding(Ui.dp(this, 4), 0, 0, 0);
        top.addView(title);
        top.setMinimumHeight(Ui.dp(this, 56));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.setMargins(Ui.dp(this, 8), Ui.dp(this, 6), p, 0);
        page0.addView(top, tp);
        page0.addView(find, fp);
        page0.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(page0);
        page0.requestFocus();
    }

    @Override protected void onResume() {
        super.onResume();
        Layouts.sync(prefs, Layouts.open(this));
        draw();
    }

    /** Starts a category: a card on the front page, and a page of its own. */
    private void section(int glyph, String name, String summary) {
        TextView t = Ui.text(this, name.toUpperCase(java.util.Locale.getDefault()), 14, Ui.ACCENT);
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 18), 0, Ui.dp(this, 6));
        t.setTag("section:" + name);
        list.addView(t);
        sections.add(new String[] {String.valueOf(glyph), name, summary});
    }

    private void cards() {
        for (int i = 0; i < sections.size(); i++) {
            final int glyph = Integer.parseInt(sections.get(i)[0]);
            final String name = sections.get(i)[1], summary = sections.get(i)[2];
            LinearLayout card = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setMinimumHeight(Ui.dp(this, 68));
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
            card.setBackground(Ui.pripple(Ui.pglass(this, 20)));
            android.widget.ImageView mark = new android.widget.ImageView(this);
            mark.setImageDrawable(new Glyph(glyph, Ui.ACCENT));
            mark.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
            mark.setBackground(Ui.round(this, 0x22FF8A3D, 20));
            mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            card.addView(mark, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(Ui.dp(this, 14), 0, 0, 0);
            col.addView(Ui.text(this, name, 17, Ui.pInk()));
            col.addView(Ui.text(this, summary, 13, Ui.pDim()));
            card.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            card.setTag("card:" + name);
            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { go(name); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Ui.dp(this, 8);
            list.addView(card, i, lp);
        }
    }

    private void go(String name) {
        page = name;
        find.setText("");
        filter();
        scroll.scrollTo(0, 0);
    }

    @Override public void onBackPressed() {
        if (find.getText().length() > 0) find.setText("");
        else if (page != null) go(null);
        else super.onBackPressed();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("page", page);
    }

    /** The front page, one category, or whatever mentions every typed word. */
    private void filter() {
        String q = find.getText().toString().trim().toLowerCase(java.util.Locale.getDefault());
        boolean searching = !q.isEmpty();
        View section = null, heading = null;
        String in = null;
        boolean wholeSection = false, wholeHeading = false;
        for (int i = 0; i < list.getChildCount(); i++) {
            View v = list.getChildAt(i);
            String tag = v.getTag() instanceof String ? (String) v.getTag() : "";
            if (tag.startsWith("card:")) {
                v.setVisibility(!searching && page == null ? View.VISIBLE : View.GONE);
            } else if (tag.startsWith("section:")) {
                section = v;
                heading = null;
                in = tag.substring(8);
                wholeSection = searching && mentions(words(v), q);
                wholeHeading = false;
                v.setVisibility(wholeSection ? View.VISIBLE : View.GONE);
            } else if (tag.equals("heading")) {
                heading = v;
                wholeHeading = searching && mentions(words(v), q);
                v.setVisibility(wholeSection || wholeHeading || !searching && in != null && in.equals(page) ? View.VISIBLE : View.GONE);
            } else {
                boolean show = searching ? wholeSection || wholeHeading || mentions(words(v), q) : in != null && in.equals(page);
                v.setVisibility(show ? View.VISIBLE : View.GONE);
                if (show && searching) {
                    if (section != null) section.setVisibility(View.VISIBLE);
                    if (heading != null) heading.setVisibility(View.VISIBLE);
                }
            }
        }
        boolean inside = page != null && !searching;
        back.setVisibility(inside ? View.VISIBLE : View.GONE);
        title.setText(inside ? page : "Ember settings");
    }

    private static boolean mentions(String text, String query) {
        for (String w : query.split("\\s+")) if (!text.contains(w)) return false;
        return true;
    }

    /** Other words people reach for, so a search finds a setting even when it uses different ones. */
    private static final String[][] RELATED = {
        {"picture", "wallpaper background photo image"}, {"background", "wallpaper picture photo image"},
        {"icon pack", "theme style"}, {"dim", "dark darken brightness"}, {"blur", "soften frost"},
        {"wi-fi", "wifi data mobile cellular"}, {"widget", "card"}, {"notification", "badge dot alert"},
        {"backup", "export restore save import"}, {"weather", "rain forecast temperature"}, {"alarm", "clock timer"},
        {"tone", "dark light brightness"}, {"density", "spacing size"}, {"grid", "layout arrangement columns"},
        {"folder", "group category"}, {"fold", "foldable inner outer cover screen"}, {"swipe", "gesture"},
        {"shape", "round square circle"}, {"colour", "color accent"}, {"hide", "hidden private"},
    };

    private static String words(View v) {
        if (v instanceof TextView) {
            String text = ((TextView) v).getText().toString().toLowerCase(java.util.Locale.getDefault());
            StringBuilder out = new StringBuilder(text).append(' ');
            for (String[] r : RELATED) if (text.contains(r[0])) out.append(r[1]).append(' ');
            return out.toString();
        }
        StringBuilder all = new StringBuilder();
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) all.append(words(g.getChildAt(i)));
        }
        return all.toString();
    }

    private void heading(String s) {
        TextView t = Ui.text(this, s, 14, Ui.ACCENT);
        t.setTag("heading");
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 22), 0, Ui.dp(this, 6));
        list.addView(t);
    }

    private void row(String title, String sub, String value, final Runnable r) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 60));
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        row.setBackground(Ui.pripple(Ui.pglass(this, 18)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(this, title, 16, Ui.pInk()));
        if (sub != null) col.addView(Ui.text(this, sub, 13, Ui.pDim()));
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        if (value != null && (value.equals("On") || value.equals("Off"))) {
            android.widget.Switch sw = new android.widget.Switch(this);
            sw.setChecked(value.equals("On"));
            sw.setClickable(false); // the whole row is the button
            sw.setFocusable(false);
            int[][] states = {{android.R.attr.state_checked}, {}};
            sw.setThumbTintList(new android.content.res.ColorStateList(states, new int[] {Ui.ACCENT, 0xFFB8B4C8}));
            sw.setTrackTintList(new android.content.res.ColorStateList(states, new int[] {0x99FF8A3D, Ui.wash(0x55FFFFFF)}));
            sw.setPadding(Ui.dp(this, 12), 0, 0, 0);
            row.addView(sw);
        } else if (value != null) {
            TextView v = Ui.text(this, value, 14, Ui.ACCENT);
            v.setPadding(Ui.dp(this, 12), 0, 0, 0);
            row.addView(v);
        }
        row.setContentDescription(title);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { r.run(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(this, 6);
        list.addView(row, lp);
    }

    private void toggle(String title, String sub, final String key, boolean byDefault) {
        final boolean on = prefs.getBoolean(key, byDefault);
        row(title, sub, on ? "On" : "Off", new Runnable() {
            public void run() { prefs.edit().putBoolean(key, !on).apply(); draw(); }
        });
    }

    /** The one command that grants the advanced access, with a button to copy it. */
    private void advancedAccess() {
        final String cmd = "adb shell pm grant " + getPackageName() + " " + PhoneControl.SECURE;
        new android.app.AlertDialog.Builder(this, Ui.alertTheme()).setTitle("Advanced access")
                .setMessage((PhoneControl.secure(this) ? "This is already on.\n\n" : "")
                        + "On a computer with the phone plugged in and USB debugging on, run:\n\n" + cmd
                        + "\n\nIt is a one-time step. It lets Ember change battery saver, the phone's dark mode and animations, and turn its own accessibility control on. "
                        + "Nothing else on the phone can use it, and you can undo it with: adb shell pm revoke " + getPackageName() + " " + PhoneControl.SECURE)
                .setPositiveButton("Copy the command", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("adb", cmd));
                        Toast.makeText(SettingsActivity.this, "Copied", Toast.LENGTH_SHORT).show();
                    }
                }).setNegativeButton("Close", null).show();
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            Toast.makeText(this, "This phone doesn't offer that screen", Toast.LENGTH_SHORT).show();
        }
    }

    /** Well-known packs that work with Ember (the common ADW / Nova format), each opening a store search. */
    private static final String[][] PACKS = {
        {"Arcticons", "Thin outline icons, free and open source"},
        {"Lawnicons", "Clean Pixel-style icons, free and open source"},
        {"Delta Icon Pack", "Soft, rounded and colourful"},
        {"Whicons", "Flat white-and-colour icons"},
        {"Lines Free", "Fine line icons"},
        {"Candycons", "Bright and glossy"},
    };

    /** Ready-made icon looks: shape and colours set together. */
    private static final Object[][] STYLES = { // name, about, shape, black and white, ember
        {"Original", "The apps' own colours in a squircle", 0, false, false},
        {"Round", "The apps' own colours in circles", 1, false, false},
        {"Soft square", "Own colours, rounded square tiles", 2, false, false},
        {"Sharp", "Own colours, almost square tiles", 3, false, false},
        {"Mono", "Black and white marks in squircles", 0, true, false},
        {"Mono round", "Black and white marks in circles", 1, true, false},
        {"Ember", "Warm orange marks in squircles", 0, true, true},
        {"Ember round", "Warm orange marks in circles", 1, true, true},
    };

    private void iconStyles() {
        Sheet s = new Sheet(this, "Icon style");
        for (final Object[] st : STYLES) {
            s.item(st[0] + " \u00B7 " + st[1], new Runnable() {
                public void run() {
                    prefs.edit().putInt("iconShape", (Integer) st[2]).putBoolean("emberIcons", (Boolean) st[4]).putInt("iconTint", 0).apply();
                    restyle("monoIcons", st[3]);
                }
            });
        }
        s.show();
    }

    private void findPacks() {
        Sheet s = new Sheet(this, "Icon packs to try");
        for (final String[] p : PACKS) {
            s.item(p[0] + " \u00B7 " + p[1], new Runnable() { public void run() { store(p[0] + " icon pack"); } });
        }
        s.show();
    }

    private void store(String search) {
        String q = Uri.encode(search);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + q + "&c=apps")));
        } catch (RuntimeException noStore) {
            open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=" + q + "&c=apps")));
        }
    }

    private String sourceName(String spec) {
        for (Walls.Source s : Walls.SOURCES) if (s.spec.equals(spec)) return s.title;
        return spec;
    }

    private boolean helpMore;

    private void draw() {
        final int y = scroll.getScrollY();
        list.removeAllViews();
        sections.clear();

        section(Glyph.PICTURE, "Background", "Living sky, your wallpaper, photos and picture collections");
        final String bg = prefs.getString("bg", "sky");
        heading("CHOOSE A BACKGROUND");
        row("Living sky", "Sun, moon, clouds and your weather", bg.equals("sky") ? "\u2713" : null, background("sky"));
        row("My phone wallpaper", "Frosted panels are limited with this one", bg.equals("wallpaper") ? "\u2713" : null, background("wallpaper"));
        if (bg.equals("wallpaper")) {
            row("Change phone wallpaper", "Opens Android's own picker", null, new Runnable() {
                public void run() { open(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")); }
            });
        }
        row("A photo of mine", "Pick from your gallery", bg.equals("photo") ? "\u2713" : null, new Runnable() {
            public void run() {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
                try {
                    startActivityForResult(i, REQ_PHOTO);
                } catch (RuntimeException e) {
                    Toast.makeText(SettingsActivity.this, "No photo picker found", Toast.LENGTH_SHORT).show();
                }
            }
        });
        row("Choose picture repositories", bg.equals("repo") ? "Now: " + (walls.chosen().size() > 1
                ? walls.chosen().size() + " sources taking turns" : sourceName(walls.repo()))
                : Walls.SOURCES.length + " to pick from, or add your own", bg.equals("repo") ? "\u2713" : null, new Runnable() {
            public void run() { sources(); }
        });
        if (bg.equals("repo")) {
            heading("CHANGING PICTURES");
            cycle("Change picture", "wallEvery", 24, new String[] {"Each time I unlock", "Every hour", "Every 6 hours", "Daily", "Weekly", "Only when I ask"},
                    new int[] {-1, 1, 6, 24, 168, 0});
            row("Next picture", "Loads when you go back home", null, new Runnable() {
                public void run() {
                    prefs.edit().putBoolean("wallAsk", true).apply();
                    finish();
                }
            });
            cycle("Tone", "wallTone", 0, new String[] {"Any", "Dark only", "Light only", "Dark at night"}, new int[] {0, 1, 2, 3});
            toggle("Only on Wi-Fi", "Waits for Wi-Fi before downloading. Asking for a picture yourself still works anywhere", "wallWifi", false);
            toggle("Get the next one ahead", "Downloads it in the background so the change is instant", "wallAhead", true);
        }
        if (bg.equals("repo") || bg.equals("photo")) {
            heading("HOW THE PICTURE LOOKS");
            cycle("Dim the picture", "wallDim", 0, new String[] {"Off", "Light", "Medium", "Strong"}, new int[] {0, 20, 40, 60});
            cycle("Blur the picture", "wallBlur", 0, new String[] {"Off", "Soft", "Medium", "Strong"}, new int[] {0, 1, 2, 3});
            toggle("Colours from the picture", "Accents take on a colour from the picture", "accentPic", false);
            toggle("Tilt the picture", "The picture moves as you tilt the phone", "tilt", false);
            cycle("Tilt strength", "tiltPower", 2, new String[] {"Gentle", "Medium", "Strong"}, new int[] {1, 2, 3});
            toggle("Keep text readable", "Darkens very bright pictures a little so the clock and labels stay clear", "readable", true);
            row("Picture position", "Choose which part of the picture shows", null, new Runnable() {
                public void run() { position(); }
            });
        }
        heading("SKY AND GLASS");
        if (bg.equals("sky")) toggle("Moving sky", "Clouds, stars, and rain or snow from your forecast", "skyMotion", true);
        toggle("Frosted glass", "Blur behind the dock and app drawer", "frost", true);

        section(Glyph.LOOK, "Look", "Icons, sizes, density and columns");
        final String chosen = prefs.getString("iconPack", "");
        final java.util.Map<String, String> packs = IconStyle.installed(this);
        row("Icon pack", packs.containsKey(chosen) ? packs.get(chosen) : packs.isEmpty() ? "None installed. Tap to find some" : "The apps' own icons",
                null, new Runnable() {
            public void run() {
                Sheet s = new Sheet(SettingsActivity.this, "Icon pack");
                s.item("The apps' own icons", new Runnable() { public void run() { restyle("iconPack", ""); } });
                for (final java.util.Map.Entry<String, String> p : packs.entrySet()) {
                    s.item(p.getValue(), new Runnable() { public void run() { restyle("iconPack", p.getKey()); } });
                }
                s.item("Find more icon packs\u2026", new Runnable() { public void run() { findPacks(); } });
                s.show();
            }
        });
        row("Icon style", "Pick a ready-made look: shape and colours together", null, new Runnable() {
            public void run() { iconStyles(); }
        });
        final int colours = !prefs.getBoolean("monoIcons", false) ? 0 : prefs.getBoolean("emberIcons", false) ? 2 : 1;
        row("Icon colours", "Tap to change", new String[] {"Original", "Black and white", "Ember"}[colours], new Runnable() {
            public void run() {
                int next = (colours + 1) % 3;
                prefs.edit().putBoolean("emberIcons", next == 2).apply();
                restyle("monoIcons", next > 0);
            }
        });
        cycle("Icon shape", "iconShape", 0, new String[] {"Squircle", "Circle", "Rounded square", "Square"}, new int[] {0, 1, 2, 3});
        cycle("Home density", "density", 0, Ui.DENSITY, new int[] {0, 1, 2});
        toggle("Show the dock", "The row of apps at the bottom. Swipe up still opens all apps", "dockShow", true);
        cycle("Most dock icons", "dockMax", 5, new String[] {"3", "4", "5", "6"}, new int[] {3, 4, 5, 6});
        cycle("App name size", "labelSize", 1, new String[] {"Small", "Normal", "Large", "Hidden"}, new int[] {0, 1, 2, 3});
        final boolean tiled = prefs.getBoolean("packTile", true);
        row("Marks on a tile", "For icon packs of white marks, like Whicons: a dark tile behind each, or the marks bare", tiled ? "On" : "Off", new Runnable() {
            public void run() { restyle("packTile", !tiled); }
        });
        toggle("Clip pack icons to my shape", "Cuts coloured pack icons to the icon shape above, so square ones match", "packClip", false);
        cycle("Icon colour", "iconTint", 0, new String[] {"Original", "Accent", "Grey"}, new int[] {0, 1, 2});
        cycle("Page animation", "pageFx", 0, new String[] {"Fade", "Cube", "Stack", "Tilt", "Zoom", "Flip", "Plain slide"}, new int[] {0, 1, 2, 3, 4, 5, 6});
        toggle("Arrival animations", "Rows, cards and the dock float in when a sheet opens or a screen arrives", "arrive", true);
        toggle("Live calendar and clock icons", "The calendar shows today's date and the clock shows the time", "liveIcons", true);
        cycle("Folder cover", "folderCover", 0, FolderIcon.COVERS, new int[] {0, 1, 2, 3});
        cycle("Folders open as", "folderOpen", 0, new String[] {"A card by the icon", "The whole screen"}, new int[] {0, 1});
        toggle("All apps button on the left", "Swaps it with the dock widget's side", "dockAllLeft", false);
        cycle("Dock widget", "dockInfo", 0, new String[] {"None", "Time and date", "Battery", "Next event", "Weather here", "Sunrise and sunset"}, new int[] {0, 1, 2, 3, 4, 5});
        cycle("Dock style", "dockStyle", 0, new String[] {"Frosted glass", "No background", "Solid"}, new int[] {0, 1, 2});
        cycle("Dock corners", "dockCorners", 2, new String[] {"Square", "Soft", "Round"}, new int[] {0, 1, 2});
        cycle("Dock", "dockMode", 0, new String[] {"Always there", "Hidden until I swipe up from the bottom", "A taskbar when unfolded"}, new int[] {0, 1, 2});
        cycle("Haptic feedback", "haptics", 1, new String[] {"Off", "Light", "Strong"}, new int[] {0, 1, 2});
        cycle("Icon bounce", "bounce", 1, new String[] {"None", "Soft", "Springy"}, new int[] {0, 1, 2});
        cycle("App name font", "labelFont", 0, new String[] {"Normal", "Medium", "Light", "Serif", "Typewriter", "Casual"}, new int[] {0, 1, 2, 3, 4, 5});
        toggle("Reduce motion", "No sliding or fading, and the picture stays still", "reduceMotion", false);
        cycle("Accent colour", "accentChoice", 0, new String[] {"Ember", "Rose", "Sky", "Green", "Violet", "Gold"}, new int[] {0, 1, 2, 3, 4, 5});
        cycle("Clock weight", "clockStyle", 0, new String[] {"Thin", "Light", "Regular", "Bold"}, new int[] {0, 1, 2, 3});
        cycle("Clock format", "clockFormat", 0, new String[] {"Follow phone", "12-hour", "24-hour"}, new int[] {0, 1, 2});
        cycle("Home header", "headerStyle", 0, new String[] {"Tidy", "Full", "Minimal"}, new int[] {0, 1, 2});
        cycle("Header backdrop", "headerBackdrop", 1, new String[] {"Off", "Soft", "Strong"}, new int[] {0, 1, 2});
        cycle("Theme", "theme", 0, new String[] {"Dark", "Light", "Follow the phone"}, new int[] {0, 1, 2});
        cycle("Icon size", "iconSize", 1, new String[] {"Tiny", "Small", "Medium", "Large"}, new int[] {3, 0, 1, 2});
        cycle("Text size", "textSize", 1, new String[] {"Small", "Medium", "Large"}, new int[] {0, 1, 2});
        cycle("Home grid columns", "columns", Ui.columns() + (Layouts.open(this) ? 2 : 0),
                new String[] {"3", "4", "5", "6", "7", "8"}, new int[] {3, 4, 5, 6, 7, 8});
        cycle("App drawer columns", "drawerColumns", Layouts.open(this) ? 6 : 4, new String[] {"4", "5", "6", "7"}, new int[] {4, 5, 6, 7});
        final boolean lettersLeft = !"right".equals(prefs.getString("lettersSide", "left"));
        toggle("Search at the bottom of the drawer", "Within thumb reach, with the apps above it", "drawerBottom", false);
        row("Alphabet slider side", "In the drawer under All apps", lettersLeft ? "Left" : "Right", new Runnable() {
            public void run() {
                prefs.edit().putString("lettersSide", lettersLeft ? "right" : "left").apply();
                draw();
            }
        });

        row("Screens shown", "Leave screens out for now. A saved look remembers which ones, so a profile can have its own", null, new Runnable() {
            public void run() { screensShown(); }
        });
        toggle("Arrange my home myself", "Hides the automatic apps. Hold the home screen to place apps, folders and widgets anywhere", "homeFree", false);
        heading("LOOKS");
        row("Save this look", "Keeps the colours, clock, icons and picture choices under a name", null, new Runnable() {
            public void run() {
                Picker.ask(SettingsActivity.this, "Name this look", "", new Picker.Text() {
                    public void entered(String name) {
                        if (name.trim().isEmpty()) return;
                        Looks.save(prefs, name);
                        Toast.makeText(SettingsActivity.this, "Saved", Toast.LENGTH_SHORT).show();
                        draw();
                    }
                });
            }
        });
        row("Import a look", "Paste a look someone sent you. It is saved with the others, and nothing changes until you use it", null, new Runnable() {
            public void run() {
                String clip = "";
                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                try {
                    if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                        CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(SettingsActivity.this);
                        if (t != null && t.toString().contains(LookCode.PREFIX)) clip = t.toString();
                    }
                } catch (RuntimeException ignored) { }
                Picker.ask(SettingsActivity.this, "Paste the look", clip, new Picker.Text() {
                    public void entered(String code) {
                        String saved = Looks.receive(prefs, code);
                        Toast.makeText(SettingsActivity.this, saved == null ? "That isn't a look" : "Saved as \u201C" + saved + "\u201D", Toast.LENGTH_LONG).show();
                        draw();
                    }
                });
            }
        });
        for (final String look : Looks.names(prefs)) {
            int sched = prefs.getInt("lookWhen:" + look, 0);
            String tag = sched > 0 ? Schedule.NAMES[sched] : look.equals(prefs.getString("lookDay", "")) ? "Day" : look.equals(prefs.getString("lookNight", "")) ? "Night" : null;
            row(look, "Tap to use it, set it for day or night, or delete it", tag, new Runnable() {
                public void run() {
                    Sheet s = new Sheet(SettingsActivity.this, look);
                    s.item("Use it now", new Runnable() {
                        public void run() {
                            Looks.apply(prefs, look);
                            // A look picked by hand stands until the next change of day and night.
                            prefs.edit().putString("lookNow", Looks.wanted(prefs, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))).apply();
                            restyle("lookUsed", look);
                        }
                    });
                    s.item("Share it", new Runnable() {
                        public void run() {
                            String code = Looks.share(prefs, look);
                            if (code == null) return;
                            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_TEXT, "My Ember look \u201C" + look + "\u201D. Copy this whole line, then in Ember go to Settings, Look, Import a look.\n\n" + code), "Share look"));
                        }
                    });
                    s.item("Update it with what I have now", new Runnable() {
                        public void run() { Looks.save(prefs, look); draw(); }
                    });
                    s.item("Use it on certain days or hours\u2026", new Runnable() {
                        public void run() {
                            Sheet w = new Sheet(SettingsActivity.this, "When to use " + look);
                            w.item("No schedule", new Runnable() { public void run() { prefs.edit().remove("lookWhen:" + look).apply(); draw(); } });
                            for (int n = 1; n < Schedule.NAMES.length; n++) {
                                final int when = n;
                                w.item(Schedule.NAMES[n], new Runnable() {
                                    public void run() {
                                        prefs.edit().putInt("lookWhen:" + look, when).putBoolean("lookAuto", true).apply();
                                        draw();
                                    }
                                });
                            }
                            w.show();
                        }
                    });
                    s.item("Use it on a Wi-Fi network\u2026", new Runnable() {
                        public void run() { wifiLook(look); }
                    });
                    s.item("Use it by day", new Runnable() {
                        public void run() { prefs.edit().putString("lookDay", look).apply(); draw(); }
                    });
                    s.item("Use it at night", new Runnable() {
                        public void run() { prefs.edit().putString("lookNight", look).apply(); draw(); }
                    });
                    s.item("Delete it", new Runnable() {
                        public void run() { Looks.delete(prefs, look); draw(); }
                    });
                    s.show();
                }
            });
        }
        toggle("Switch looks by time", "Uses each look's own days and hours first, then the day and night looks. A look can hold the colours, icons, picture and focus apps, so it works as a profile (Work, Home, Night)", "lookAuto", false);
        cycle("Night starts", "lookFrom", 20, hourNames(), hourValues());
        cycle("Night ends", "lookTo", 7, hourNames(), hourValues());

        section(Glyph.HOME, "Home screen", "App layout, how many, folding phone");
        heading("HOME");
        row("Starter layouts", "Essentials, minimal or listening. The last one is kept so you can undo", null, new Runnable() {
            public void run() { starters(); }
        });
        final int style = prefs.getInt("homeStyle", ClusterView.GRID);
        row("Most used apps layout", "Tap to switch between grid, list and bubbles", ClusterView.STYLES[style], new Runnable() {
            public void run() {
                prefs.edit().putInt("homeStyle", (style + 1) % ClusterView.STYLES.length).apply();
                draw();
            }
        });
        if (style == ClusterView.BUBBLES) toggle("Glow behind icons", "The soft coloured halo in the bubbles layout", "bubbleGlow", true);
        final int count = prefs.getInt("count", Ui.appsOnHome());
        row("Apps on home", "Tap to change. A short screen may fit fewer.", String.valueOf(count), new Runnable() {
            public void run() {
                prefs.edit().putInt("count", count >= 24 ? 4 : count / 4 * 4 + 4).apply();
                draw();
            }
        });
        row("Smart ranking", repo.hasUsageAccess() ? "Uses your phone's app history. It stays on this phone."
                : "Needs usage access", repo.hasUsageAccess() ? "On" : "Off", new Runnable() {
            public void run() { open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
        });
        cycle("Most used looks at", "rankDays", 3, new String[] {"Today", "Last few days", "Last couple of weeks"},
                new int[] {1, 3, 14});
        row("Default home app", null, null, new Runnable() {
            public void run() { open(new Intent(Settings.ACTION_HOME_SETTINGS)); }
        });
        toggle("Search bar on home", "Above the dock", "homeSearch", true);
        row("Layout history", "Go back to how home looked before a change", null, new Runnable() {
            public void run() { history(); }
        });
        heading("FOLDING PHONE");
        row("Fold starter layout", "Set up the open phone: two pages, taskbar, widgets. Do it with the phone open", null, new Runnable() {
            public void run() {
                if (!Layouts.open(SettingsActivity.this)) {
                    Toast.makeText(SettingsActivity.this, "Open your phone first. This sets up the inner screen", Toast.LENGTH_LONG).show();
                    return;
                }
                History.keep(prefs, "before the Fold starter layout", true);
                Layouts.starter(prefs);
                restored = true; // rebuild home
                Toast.makeText(SettingsActivity.this, "Done. Layout history can take it back", Toast.LENGTH_LONG).show();
                draw();
            }
        });
        toggle("Loop around the screens", "Swipe past the last screen to come back to the first, and the other way", "wrapPages", false);
        cycle("Dropping an icon on another", "makeRoom", 0, new String[] {"Swaps them", "Pushes it away", "Shifts the row along"}, new int[] {0, 1, 2});
        toggle("Two pages side by side", "When the phone is open", "sideBySide", true);
        final boolean split = Layouts.separate(prefs);
        row("Folded and open layouts", split ? "Each screen keeps its own home, dock, pages and widgets. You're editing the "
                + (Layouts.open(this) ? "open" : "folded") + " one." : "Both screens show the same home",
                split ? "Separate" : "Same", new Runnable() {
            public void run() {
                if (!split) {
                    Layouts.split(prefs, Layouts.open(SettingsActivity.this));
                    Toast.makeText(SettingsActivity.this, "Other apps' widgets need adding again on the other screen",
                            Toast.LENGTH_LONG).show();
                } else Layouts.mirror(prefs);
                restored = true; // rebuild home
                draw();
            }
        });

        section(Glyph.CLOUD, "Info on home", "Weather, calendar, alarm, music and dots");
        cycle("Line of the day", "dailyLine", 0, new String[] {"Off", "A verse", "A saying"}, new int[] {0, 1, 2});
        permission("Starred contacts under the date", "Fills the favourite people row from contacts you've starred", "starredPeople", android.Manifest.permission.READ_CONTACTS);
        cycle("Verses come from", "verseSrc", 0, new String[] {"Built in", "Online (bible-api.com)"}, new int[] {0, 1});
        cycle("Sayings come from", "saySrc", 0, new String[] {"Built in", "ZenQuotes.io", "My own list"}, new int[] {0, 1, 2});
        if (prefs.getInt("saySrc", 0) == 1) {
            row("Quotes provided by ZenQuotes.io", "Tap to visit zenquotes.io", null, new Runnable() {
                public void run() { open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://zenquotes.io/"))); }
            });
        }
        if (prefs.getInt("saySrc", 0) == 2) {
            row("My list address", prefs.getString("sayUrl", "").isEmpty() ? "A text file on the web, one saying per line (https only)" : prefs.getString("sayUrl", ""),
                    null, new Runnable() {
                public void run() {
                    Picker.ask(SettingsActivity.this, "Address of your list (https://\u2026)", prefs.getString("sayUrl", ""), new Picker.Text() {
                        public void entered(String text) {
                            String t = text.trim();
                            if (!t.isEmpty() && !t.startsWith("https://")) {
                                Toast.makeText(SettingsActivity.this, "It has to start with https://", Toast.LENGTH_LONG).show();
                                return;
                            }
                            prefs.edit().putString("sayUrl", t).apply();
                            restored = true;
                            draw();
                        }
                    });
                }
            });
        }
        row("Countdown", prefs.getString("countName", "").isEmpty() ? "A date to count down to, under the date" : prefs.getString("countName", "") + " \u00B7 " + prefs.getString("countDate", ""),
                null, new Runnable() {
            public void run() { countdown(); }
        });
        row("Habit counter", prefs.getString("habitName", "").isEmpty() ? "A button that counts taps each day, such as Water" : prefs.getString("habitName", ""),
                null, new Runnable() {
            public void run() {
                Picker.ask(SettingsActivity.this, "What are you counting? (empty turns it off)", prefs.getString("habitName", ""), new Picker.Text() {
                    public void entered(String text) {
                        prefs.edit().putString("habitName", text.trim().replace('\n', ' ')).apply();
                        restored = true;
                        draw();
                    }
                });
            }
        });
        row("Favourite people", "Up to four, under the date. Tap to call, hold to text", prefs.getString("favPeople", "").isEmpty() ? null : "On", new Runnable() {
            public void run() { people(); }
        });
        final boolean ember = hasWeatherCard();
        row("Weather card", "Now, hourly and the days ahead for where you are. Sends a rounded position to the National Weather Service (US) or Open-Meteo.com",
                ember ? "On" : "Off", new Runnable() {
            public void run() {
                prefs.edit().putString("cardAsk", ember ? "off" : "on").apply();
                finish();
            }
        });
        toggle("Rain warning under the clock", WeatherCard.allowed(this) ? "When rain is likely in the next 12 hours"
                : "Turn on the Weather card first, so Ember may use your location", "rainWarn", true);
        final boolean own = prefs.getInt("wxProvider", 0) == 1;
        row("Weather data", "In the US the National Weather Service, which is free and official; elsewhere Open-Meteo.com", own ? "Open-Meteo only" : "Automatic", new Runnable() {
            public void run() {
                prefs.edit().putInt("wxProvider", own ? 0 : 1).remove("wxJson").remove("wxTime").apply();
                restored = true;
                draw();
            }
        });
        final boolean f = WeatherCard.fahrenheit(prefs);
        row("Temperature", null, f ? "\u00B0F" : "\u00B0C", new Runnable() {
            public void run() {
                prefs.edit().putBoolean("wxF", !f).remove("wxJson").remove("wxTime").apply();
                restored = true;
                draw();
            }
        });
        permission("Calendar under the clock", "Your next two events. Read on this phone only.", "agenda", android.Manifest.permission.READ_CALENDAR);
        toggle("Next alarm under the date", "When one is set within a day", "showAlarm", true);
        row("Music controls", Dots.allowed(this) ? "A bar above search while something is playing"
                : "Needs notification access. Tap to allow", Dots.allowed(this) && prefs.getBoolean("mediaBar", true) ? "On" : "Off",
                new Runnable() {
            public void run() {
                if (!Dots.allowed(SettingsActivity.this)) {
                    prefs.edit().putBoolean("mediaBar", true).apply();
                    open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
                } else {
                    prefs.edit().putBoolean("mediaBar", !prefs.getBoolean("mediaBar", true)).apply();
                    draw();
                }
            }
        });

        final boolean allowed = Dots.allowed(this);
        row("Notification dots", allowed ? "Tap to show or hide them" : "Needs notification access. Nothing is saved or sent.",
                allowed && prefs.getBoolean("dots", true) ? "On" : "Off", new Runnable() {
            public void run() {
                if (allowed) {
                    prefs.edit().putBoolean("dots", !prefs.getBoolean("dots", true)).apply();
                    draw();
                } else {
                    prefs.edit().putBoolean("dots", true).apply();
                    open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                }
            }
        });
        toggle("Count on the badge", "A number instead of a dot", "badgeCounts", false);
        toggle("Latest message under app names", "A short line of what is waiting, under the name on the home screen and in the app drawer. Uses Messages in the hold menu, below", "noteLines", false);
        toggle("Messages in the hold menu", "Hold an app to read what's waiting", "previews", true);

        heading("NOTIFICATION DIGEST");
        toggle("Count notifications", "How many each app posts. Counts only, never what they say", "digestOn", true);
        row("Show the digest", "Today, yesterday and the week", null, new Runnable() {
            public void run() { DigestSheet.show(SettingsActivity.this, repo); }
        });

        section(Glyph.SWIPE, "Gestures", "What each swipe, tap and hold does");
        toggle("Pinch for screens", "Pinch in on home to see and arrange all your screens", "pinchScreens", true);
        heading("ON HOME");
        gestureRow("Swipe down", "swipeDownAction", "shade");
        gestureRow("Swipe up", "swipeUpAction", "drawer");
        gestureRow("Double-tap", "doubleTapAction", prefs.getBoolean("doubleTap", false) ? "lock" : "none");
        gestureRow("Hold on empty space", "holdAction", "edit");
        gestureRow("Shake the phone", "shakeAction", "none");
        gestureRow("Swipe in from the edge", "edgeAction", "none");
        cycle("Edge swipe side", "edgeSide", 0, new String[] {"Right edge", "Left edge"}, new int[] {0, 1});
        gestureRow("Two fingers swipe down", "twoDownAction", "none");
        gestureRow("Two fingers swipe up", "twoUpAction", "none");
        apps("Apps in the quick panel", "panelApps", "Shown when a gesture opens the panel");
        heading("CLOCK AND DATE");
        gestureRow("Tap the clock", "clockTap", "alarms");
        gestureRow("Hold the clock", "clockHold", "none");
        gestureRow("Tap the date", "dateTap", "calendar");
        gestureRow("Hold the date", "dateHold", "none");

        section(Glyph.SEARCH, "Search", "What it finds and which engine");
        toggle("Apps", null, "searchApps", true);
        toggle("Phone settings", "Wi-Fi, Bluetooth, display and so on", "searchSettings", true);
        permission("Calendar events", "Finds event titles in the next three months. Read on this phone only", "searchEvents", android.Manifest.permission.READ_CALENDAR);
        toggle("App shortcuts", "Things apps offer, such as Compose or New event, found by the words you type", "searchShortcuts", true);
        toggle("Offer what you copied", "A link, number or email address on the clipboard gets a button in search. Android may show a notice when Ember reads the clipboard", "clipRow", false);
        row("Notes vault folder", "Notes you save, and spoken ones, also become Markdown files here. Pick an Obsidian vault folder",
                Vault.ready(prefs) ? Vault.name(this, prefs) : "Off", new Runnable() {
            public void run() {
                Sheet s = new Sheet(SettingsActivity.this, "Notes vault folder");
                s.item("Choose a folder\u2026", new Runnable() {
                    public void run() {
                        pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), REQ_VAULT);
                    }
                });
                if (Vault.ready(prefs)) s.item("Stop saving to the vault", new Runnable() {
                    public void run() { prefs.edit().remove("vaultUri").apply(); draw(); }
                });
                s.show();
            }
        });
        toggle("Web suggestions as you type", "Search ideas under what you type. Sends the words to duckduckgo.com", "webSuggest", false);
        permission("Places near me", "Shops and places whose names fit. Sends the words you type, and where you are to about a kilometre, to OpenStreetMap's Overpass service", "places", android.Manifest.permission.ACCESS_COARSE_LOCATION);
        toggle("Wikipedia answers", "A short summary under your search. Sends the words you type to wikipedia.org", "wiki", false);
        permission("Contacts", "Read on this phone only", "contacts", android.Manifest.permission.READ_CONTACTS);
        filesRow();
        toggle("Web", "A button to search online", "searchWeb", true);
        toggle("Quick add", "Save what you typed as a note or to-do", "searchQuick", true);
        final int engine = prefs.getInt("engine", 0);
        row("Search engine", SearchEngines.NAMES[engine], null, new Runnable() {
            public void run() { engines(); }
        });

        toggle("Around now", "Apps you usually open at this time of day, shown when you open search", "aroundNow", true);
        toggle("Remember searches", "The last few things you searched for, shown when you open search", "recentOn", true);
        toggle("Currency in search", "Type \u201C20 usd to eur\u201D or \u201C$50 in pounds\u201D. Asks the European Central Bank's rates (frankfurter.app) when you do", "currency", true);
        row("Web shortcuts", "Type " + SearchEngines.keys() + " then your words, such as \u201Cw tokyo\u201D. Tap to add your own",
                prefs.getString("webShortcuts", "").isEmpty() ? null : "Yours", new Runnable() {
            public void run() {
                Picker.ask(SettingsActivity.this, "Your shortcuts: key=address with %s, separated by ;", prefs.getString("webShortcuts", ""), new Picker.Text() {
                    public void entered(String text) {
                        StringBuilder ok = new StringBuilder();
                        for (String pair : text.split(";")) {
                            int eq = pair.indexOf('=');
                            if (eq > 0 && pair.substring(0, eq).trim().matches("[A-Za-z0-9]{1,6}") && SearchEngines.valid(pair.substring(eq + 1).trim())) {
                                ok.append(ok.length() == 0 ? "" : ";").append(pair.trim());
                            }
                        }
                        prefs.edit().putString("webShortcuts", ok.toString()).apply();
                        draw();
                    }
                });
            }
        });
        row("Forget what I usually pick", "Search learns which app you choose for the letters you type", null, new Runnable() {
            public void run() {
                android.content.SharedPreferences.Editor e = prefs.edit();
                for (String k : prefs.getAll().keySet()) if (k.startsWith("picked:")) e.remove(k);
                e.apply();
                Toast.makeText(SettingsActivity.this, "Forgotten", Toast.LENGTH_SHORT).show();
            }
        });

        section(Glyph.FOLDER, "Folders", "AI sorting and your app list");
        toggle("Search inside an open folder", "Typing while a folder is open looks only in that folder", "searchInFolder", true);
        cycle("Folder order", "folderOrder", 0, new String[] {"A to Z", "Most used first"}, new int[] {0, 1});
        row("Edit several apps", "Hide, make private, pause or add to focus in one go", null, new Runnable() {
            public void run() { bulkEdit(); }
        });
        heading("AI");
        final String key = SmartSort.key(this);
        row("OpenRouter key", key.isEmpty() ? "From openrouter.ai, under Keys" : "Kept on this phone, left out of backups",
                key.isEmpty() ? "Add" : "\u2026" + key.substring(Math.max(0, key.length() - 4)), new Runnable() {
            public void run() { askKey(); }
        });
        if (!key.isEmpty()) {
            final String model = prefs.getString("aiModel", SmartSort.DEFAULT_MODEL);
            row("Model", model, null, new Runnable() {
                public void run() {
                    Picker.ask(SettingsActivity.this, "Model id from openrouter.ai/models", model, new Picker.Text() {
                        public void entered(String m) {
                            prefs.edit().putString("aiModel", m).apply();
                            draw();
                        }
                    });
                }
            });
            row(SmartSort.running ? "Sorting\u2026" : "Sort my apps with AI",
                    "Sends app names and package ids to OpenRouter, charged to your key", null, new Runnable() {
                public void run() { smartSort(); }
            });
            toggle("Tag new apps too", "After the first tagging, each install gets tags for you", "aiTagAuto", true);
            row(tagging ? "Tagging\u2026" : "Tag my apps with AI", "Adds search tags such as banking or photos to apps that have none. Sends app names and package ids to OpenRouter, charged to your key", null, new Runnable() {
                public void run() { tagApps(); }
            });
            toggle("Sort new apps too", "After the first sort, each install is filed for you", "aiAuto", true);
            toggle("Ask Ember", "Adds an Ask row to search. What you type goes to OpenRouter, and Ember shows what it means to do before it does anything", "aiAsk", false);
            toggle("Suggested apps", "Once an hour, sends the names of apps you use and the time to pick four for now", "aiNow", false);
        }
        if (prefs.getBoolean("aiSorted", false)) {
            row("Undo AI sorting", "Back to built-in folders. Apps you moved stay put.", null, new Runnable() {
                public void run() {
                    repo.load();
                    repo.forgetSort();
                    draw();
                }
            });
        }
        heading("APP LIST");
        row("Copy my tags", "One line per app, to edit anywhere", null, new Runnable() {
            public void run() { copyTags(); }
        });
        row("Paste tags", "Reads lines like \u201CBank | banking, money\u201D from the clipboard", null, new Runnable() {
            public void run() { pasteTags(); }
        });
        row("Unused apps", "Apps you installed and haven't opened in 60 days, to remove, hide or keep. Needs usage access", null, new Runnable() {
            public void run() { repo.load(); Tidy.show(SettingsActivity.this, repo, 60); }
        });
        toggle("Monthly tidy reminder", "Once a month, if three or more apps have gone unused", "tidyNudge", false);
        row("Copy my app list", "Each app and the folder it is in, to paste anywhere", null, new Runnable() {
            public void run() { copyApps(); }
        });
        row("Share my app list", "Names and package ids, to improve sorting. You choose who receives it.", null, new Runnable() {
            public void run() { shareApps(); }
        });

        section(Glyph.FOCUS, "Focus", "Hide or pause distracting apps");
        cycle("Focus mode", "focusWhen", 0, new String[] {"Off", "On", "Sundays", "Mon to Fri", "Weekends", "Mornings", "Evenings"},
                new int[] {0, 1, 2, 3, 4, 5, 6});
        apps("Apps that focus mode hides", "focusApps");
        apps("Pause 5 seconds before opening", "pauseApps");
        toggle("Lock private apps", "Ask for your fingerprint, face or PIN before a private app opens", "lockPrivate", false);
        apps("Private apps", "privateApps", "Hidden from the drawer and home. Search finds them once you type three letters");
        row("Unused apps", repo.hasUsageAccess() ? "Apps you haven't opened for two months" : "Needs usage access (Home screen settings)", null, new Runnable() {
            public void run() { unused(); }
        });
        row("Screen time", repo.hasUsageAccess() ? "The week, your goal, and app by app" : "Needs usage access (Home screen settings)", null, new Runnable() {
            public void run() { TimeHub.show(SettingsActivity.this, repo, new Runnable() { public void run() { screenTime(); } }); }
        });
        final boolean policy = ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).isNotificationPolicyAccessGranted();
        row("Do Not Disturb during focus", policy ? "Silences all but priority calls and alerts while focus is on" : "Needs Do Not Disturb access. Tap to allow",
                policy && prefs.getBoolean("focusDnd", false) ? "On" : "Off", new Runnable() {
            public void run() {
                if (!policy) {
                    open(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                    return;
                }
                prefs.edit().putBoolean("focusDnd", !prefs.getBoolean("focusDnd", false)).apply();
                draw();
            }
        });
        toggle("Weekly summary", "On Sunday evening, your screen time for the week", "weekly", true);
        row("Show this week's summary", null, null, new Runnable() {
            public void run() {
                if (!repo.hasUsageAccess()) Toast.makeText(SettingsActivity.this, "Turn on usage access first (Home screen settings)", Toast.LENGTH_LONG).show();
                else WeekSheet.show(SettingsActivity.this, repo);
            }
        });
        heading("SCREEN-TIME GOAL");
        final int goalNow = prefs.getInt("goalMin", 0);
        row("Daily goal", "A daily average. Home shows what is left of today's allowance", goalNow > 0 ? Goal.span(goalNow) : "Off", new Runnable() {
            public void run() { GoalSheet.ask(SettingsActivity.this, repo); }
        });
        toggle("Show on home", "A pill under the date: how much of today is left", "goalPill", true);
        row("Apps that don't count", "Maps, audiobooks, books and anything that isn't a distraction", String.valueOf(repo.set("goalExempt").size()), new Runnable() {
            public void run() { GoalSheet.exempt(SettingsActivity.this, repo); }
        });
        row("See how you're doing", "Today's allowance and the last six weeks", null, new Runnable() {
            public void run() { GoalSheet.show(SettingsActivity.this, repo); }
        });
        heading("QUIET HOURS");
        toggle("Quiet hours", "At night the picture dims and goes grey", "quietOn", false);
        cycle("Quiet from", "quietFrom", 22, hourNames(), hourValues());
        cycle("Quiet until", "quietTo", 7, hourNames(), hourValues());
        toggle("Dark pictures only", "New pictures in quiet hours are dark ones", "quietDark", true);
        toggle("Grey at night", "Takes the colour out of the picture", "quietGray", true);
        toggle("Wind-down nudge", "A line under the date in the first hour of quiet time", "quietNudge", true);

        section(Glyph.BACKUP, "Backup", "Save, restore and daily copies");
        final boolean auto = prefs.getString("autoBackupTree", null) != null;
        long last = prefs.getLong("autoBackupAt", 0);
        row("Share layout as text", "Your settings and layout, without your people. Paste them on another phone", null, new Runnable() {
            public void run() {
                try {
                    startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, Backup.share(prefs)), "Share layout"));
                } catch (Exception e) {
                    Toast.makeText(SettingsActivity.this, "Couldn't share it", Toast.LENGTH_SHORT).show();
                }
            }
        });
        row("Restore from copied text", "Reads a shared layout from the clipboard", null, new Runnable() {
            public void run() {
                try {
                    android.content.ClipData clip = ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
                    String text = clip == null || clip.getItemCount() == 0 ? "" : String.valueOf(clip.getItemAt(0).coerceToText(SettingsActivity.this));
                    History.keep(prefs, "before pasting a layout", Layouts.open(SettingsActivity.this));
                    Backup.read(prefs, text);
                    restored = true;
                    Toast.makeText(SettingsActivity.this, "Restored", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(SettingsActivity.this, "The clipboard doesn't hold an Ember layout", Toast.LENGTH_LONG).show();
                }
                draw();
            }
        });
        row("Automatic backup", !auto ? "A copy each day in a folder you choose" : last == 0 ? "Folder chosen"
                : "Last saved " + android.text.format.DateUtils.getRelativeTimeSpanString(last), auto ? "On" : "Off", new Runnable() {
            public void run() {
                if (auto) {
                    prefs.edit().remove("autoBackupTree").remove("autoBackupAt").apply();
                    draw();
                } else pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_TREE);
            }
        });
        row("Save a backup", "Folders, dock, built widgets and settings", null, new Runnable() {
            public void run() {
                pickFile(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json").putExtra(Intent.EXTRA_TITLE, "ember-backup.json"), REQ_SAVE);
            }
        });
        row("Restore a backup", "Replaces your current setup. Widgets from other apps need adding again.", null, new Runnable() {
            public void run() {
                pickFile(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_LOAD);
            }
        });

        section(Glyph.GEAR, "Phone controls", "Let Ask Ember change the phone's own settings");
        row("Modify system settings", "Brightness, screen timeout and auto-rotate", PhoneControl.canWrite(this) ? "\u2713" : "Allow", new Runnable() {
            public void run() {
                open(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())));
            }
        });
        row("Do not disturb access", "Turn do not disturb on and off, and silence the ringer", PhoneControl.dnd(this) ? "\u2713" : "Allow", new Runnable() {
            public void run() { open(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); }
        });
        row("Accessibility control", "Lock, screenshot, quick settings, and flipping Wi-Fi, Bluetooth, mobile data and more. It watches no events and looks at the screen only while pressing a tile you asked for. Some banking apps object to any accessibility service",
                PhoneControl.access() ? "\u2713" : "Turn on", new Runnable() {
            public void run() {
                if (PhoneControl.access()) {
                    open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                } else if (PhoneControl.enableAccess(SettingsActivity.this)) {
                    Toast.makeText(SettingsActivity.this, "Turned on", Toast.LENGTH_SHORT).show();
                    draw();
                } else {
                    open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                }
            }
        });
        row("Test the controls", "Tries each one in turn and says which worked on this phone. Nothing is changed except turning Wi-Fi, Bluetooth and mobile data on", null, new Runnable() {
            public void run() { testControls(); }
        });
        row("Advanced access", "Battery saver, the phone's dark mode, animations, and turning the accessibility control on by itself. Set up once from a computer",
                PhoneControl.secure(this) ? "\u2713" : "Set up", new Runnable() {
            public void run() { advancedAccess(); }
        });

        section(Glyph.HELP, "Help and privacy", "Setup, privacy and blocked switches");
        if (Secrets.DONATE_URL.startsWith("https://")) {
            row("Support Ember", "Ember is free, with no ads and no tracking. A tip helps keep it that way", null, new Runnable() {
                public void run() { open(new Intent(Intent.ACTION_VIEW, Uri.parse(Secrets.DONATE_URL))); }
            });
        }
        row("What's new", "What changed in the latest versions", null, new Runnable() {
            public void run() { Changes.show(SettingsActivity.this, ""); }
        });
        heading("UPDATES");
        row("Check for updates", "Looks at the newest release now", null, new Runnable() {
            public void run() { checkGithub(); }
        });
        toggle("Check automatically", "About once a day when Ember opens. Contacts github.com, and asks before installing anything", "ghAuto", true);
        row("Gesture tour", "A one-minute walk through the main gestures", null, new Runnable() {
            public void run() { Tour.show(SettingsActivity.this, prefs); }
        });
        row("How to use Ember", "Every gesture, menu and search trick in one place", null, new Runnable() {
            public void run() { Guide.show(SettingsActivity.this); }
        });
        row("Privacy", "What stays on your phone and what leaves it", null, new Runnable() {
            public void run() { privacy(); }
        });
        if (CrashLog.canSend()) {
            cycle("Send crash reports", "crashShare", 1, new String[] {"Ask me", "Always", "Never"}, new int[] {0, 1, 2});
        }
        if (CrashLog.canSend()) {
            row("Send logs to the developer", "A text file with Ember's version, your phone's model, the last crash and Ember's recent log lines. Nothing else", null, new Runnable() {
                public void run() {
                    Toast.makeText(SettingsActivity.this, "Sending\u2026", Toast.LENGTH_SHORT).show();
                    final android.content.Context app = getApplicationContext();
                    new Thread() {
                        @Override public void run() {
                            final boolean ok = CrashLog.sendLogs(app);
                            runOnUiThread(new Runnable() {
                                public void run() { Toast.makeText(app, ok ? "Logs sent. Thank you" : "Couldn't send them. Check your connection", Toast.LENGTH_LONG).show(); }
                            });
                        }
                    }.start();
                }
            });
        }
        if (!CrashLog.read(this).isEmpty()) {
            row("Copy the last crash report", "Stays on this phone until you paste it somewhere", null, new Runnable() {
                public void run() { CrashLog.copy(SettingsActivity.this); }
            });
        }
        row("More options", helpMore ? "Hide the rarely needed ones" : "Restart home, setup again", helpMore ? "Hide" : "Show", new Runnable() {
            public void run() { helpMore = !helpMore; draw(); }
        });
        if (helpMore) {
            heading("RARELY NEEDED");
        row("Restart home", "Rebuilds home from scratch if a change didn't show", null, new Runnable() {
            public void run() {
                restored = true;
                startActivity(new Intent(SettingsActivity.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                finish();
            }
        });
        row("Run setup again", null, null, new Runnable() {
            public void run() { Setup.show(SettingsActivity.this, prefs, repo, new Runnable() { public void run() { draw(); } }); }
        });
        }
        heading("IF A SWITCH IS GREYED OUT");
        row("Allow restricted settings", "Open App info, tap \u22EE, choose Allow restricted settings, then try again", null, new Runnable() {
            public void run() {
                open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            }
        });
        cards();
        filter();
        scroll.post(new Runnable() { public void run() { scroll.scrollTo(0, y); } });
    }

    /** A feature that stays off until both switched on and permitted. */
    private void permission(String title, String sub, final String key, final String permission) {
        final boolean on = prefs.getBoolean(key, false)
                && checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        row(title, sub, on ? "On" : "Off", new Runnable() {
            public void run() {
                prefs.edit().putBoolean(key, !on).apply();
                if (!on && checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[] {permission}, 1);
                }
                draw();
            }
        });
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        draw();
        if (results.length > 0 && results[0] != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Not allowed. You can change this in App info, Permissions.", Toast.LENGTH_LONG).show();
        }
    }

    private void pickFile(Intent i, int request) {
        try {
            startActivityForResult(i, request);
        } catch (RuntimeException e) {
            Toast.makeText(this, "No file picker found", Toast.LENGTH_SHORT).show();
        }
    }

    private void backup(int request, Uri file) {
        try {
            if (request == REQ_SAVE) {
                try (OutputStream out = getContentResolver().openOutputStream(file, "wt")) {
                    out.write(Backup.write(prefs, ScreenPics.pack(this)).getBytes("UTF-8"));
                }
                Toast.makeText(this, "Backup saved", Toast.LENGTH_SHORT).show();
            } else {
                java.io.ByteArrayOutputStream text = new java.io.ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(file)) {
                    byte[] buf = new byte[65536];
                    for (int n; (n = in.read(buf)) > 0; ) {
                        text.write(buf, 0, n);
                        if (text.size() > 32 << 20) throw new java.io.IOException("too large");
                    }
                }
                History.keep(prefs, "before restoring a backup", Layouts.open(this));
                String whole = text.toString("UTF-8");
                Backup.read(prefs, whole);
                ScreenPics.unpack(this, Backup.files(whole));
                restored = true;
                Toast.makeText(this, "Restored", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, request == REQ_SAVE ? "Couldn't save the backup" : "That isn't an Ember backup", Toast.LENGTH_LONG).show();
        }
        draw();
    }

    private boolean hasWeatherCard() {
        for (String item : prefs.getString("widgets", "").split(";")) {
            String id = item.split(",")[0];
            if (id.startsWith("-") && prefs.getString("card:" + id, "").contains("\"weather\"")) return true;
        }
        return false;
    }

    /** Icon changes need home rebuilt. */
    private void restyle(String key, Object value) {
        if (value instanceof Boolean) prefs.edit().putBoolean(key, (Boolean) value).apply();
        else if (value instanceof Integer) prefs.edit().putInt(key, (Integer) value).apply();
        else prefs.edit().putString(key, String.valueOf(value)).apply();
        restored = true;
        Ui.load(prefs);
        if (key.equals("theme")) { // every colour on this screen is drawn again
            recreate();
            return;
        }
        if (key.equals("accentChoice")) Ui.ACCENT = Ui.chosen((Integer) value); // settings itself changes colour at once
        draw();
    }

    private static final String[] ACTIONS = {"shade", "quick", "search", "drawer", "alarms", "calendar", "settings", "digest", "goal", "week",
        "flashlight", "lock", "panel", "profile", "edit", "recent", "assistant", "camera", "voicenote", "none"};
    private static final String[] ACTION_NAMES = {"Notifications", "Quick settings", "Search", "All apps", "Alarms", "Calendar", "Ember settings",
        "Notification digest", "Screen-time goal", "Your week", "Flashlight", "Lock the screen", "Quick apps panel", "Switch look or profile", "Ember's menu", "Recent apps", "Phone's assistant", "Camera", "Speak a note", "Nothing"};

    /** Which screens are on show: tick the ones to keep. Home always stays. */
    private void screensShown() {
        int widgetScreens = Math.max(1, prefs.getInt("screens", 1)), pages = prefs.getInt("appPages", 0);
        final java.util.List<String> keys = new java.util.ArrayList<String>(), names = new java.util.ArrayList<String>();
        for (int i = 1; i <= widgetScreens; i++) {
            keys.add("w" + i);
            String n = prefs.getString("screenName:" + i, "");
            names.add(n.isEmpty() ? "Screen " + (i + 1) : n);
        }
        for (int i = 0; i < pages; i++) {
            keys.add("a" + i);
            names.add(prefs.getString("appName:" + i, "Screen " + (widgetScreens + i + 2)));
        }
        if (keys.isEmpty()) {
            Toast.makeText(this, "You only have the home screen", Toast.LENGTH_SHORT).show();
            return;
        }
        final java.util.List<String> off = Screens.split(prefs.getString("screensOff", ""));
        final boolean[] on = new boolean[keys.size()];
        for (int i = 0; i < on.length; i++) on[i] = !off.contains(keys.get(i));
        new android.app.AlertDialog.Builder(this, Ui.alertTheme()).setTitle("Screens shown")
                .setMultiChoiceItems(names.toArray(new String[0]), on, new android.content.DialogInterface.OnMultiChoiceClickListener() {
                    public void onClick(android.content.DialogInterface d, int which, boolean checked) { on[which] = checked; }
                })
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Done", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        java.util.List<String> hide = new java.util.ArrayList<String>();
                        for (int i = 0; i < on.length; i++) if (!on[i]) hide.add(keys.get(i));
                        prefs.edit().putString("screensOff", Screens.join(hide)).apply();
                        restyle("screensOffNow", System.currentTimeMillis());
                    }
                }).show();
    }

    private void gestureRow(final String title, final String key, String byDefault) {
        String now = prefs.getString(key, byDefault), name = "Nothing";
        for (int i = 0; i < ACTIONS.length; i++) if (ACTIONS[i].equals(now)) name = ACTION_NAMES[i];
        if (now.startsWith("app:")) {
            repo.load();
            AppInfo a = repo.get(now.substring(4));
            name = a == null ? "Nothing" : "Open " + a.label;
        }
        row(title, now.equals("lock") && LockService.running == null ? "Turn on Ember's accessibility service for this" : null,
                name, new Runnable() {
            public void run() {
                Sheet s = new Sheet(SettingsActivity.this, title);
                for (int i = 0; i < ACTIONS.length; i++) {
                    final String action = ACTIONS[i];
                    s.item(ACTION_NAMES[i], new Runnable() {
                        public void run() {
                            prefs.edit().putString(key, action).apply();
                            // Some banking apps object to accessibility services, so it is only asked for here.
                            if (action.equals("lock") && LockService.running == null) open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                            draw();
                        }
                    });
                }
                s.item("Open an app\u2026", new Runnable() {
                    public void run() {
                        repo.load();
                        Picker.show(SettingsActivity.this, title, repo.apps, new java.util.ArrayList<String>(), 1, new Picker.Done() {
                            public void picked(java.util.List<String> keys) {
                                if (!keys.isEmpty()) prefs.edit().putString(key, "app:" + keys.get(0)).apply();
                                draw();
                            }
                        });
                    }
                });
                s.show();
            }
        });
    }

    /** Choose some apps, then one thing to do to all of them. */
    private void bulkEdit() {
        repo.load();
        Picker.show(this, "Choose apps", repo.visible(), new java.util.ArrayList<String>(), Integer.MAX_VALUE, new Picker.Done() {
            public void picked(final java.util.List<String> keys) {
                if (keys.isEmpty()) return;
                Sheet s = new Sheet(SettingsActivity.this, keys.size() + (keys.size() == 1 ? " app" : " apps"));
                s.item(null, "Hide from the drawer", "They still show in search if you allow it", new Runnable() {
                    public void run() {
                        for (String k : keys) repo.setHidden(k, true);
                        done("Hidden");
                    }
                });
                s.item(null, "Make private", "Gone from every list and from search", addAll("privateApps", keys, "Made private"));
                s.item(null, "Ask before opening", "A short pause first", addAll("pauseApps", keys, "Pause added"));
                s.item(null, "Hide during focus", "Added to your focus list", addAll("focusApps", keys, "Added to focus"));
                s.show();
            }
        });
    }

    private Runnable addAll(final String pref, final java.util.List<String> keys, final String said) {
        return new Runnable() {
            public void run() {
                java.util.Set<String> now = repo.set(pref);
                now.addAll(keys);
                StringBuilder b = new StringBuilder();
                for (String k : now) b.append(k).append('\n');
                prefs.edit().putString(pref, b.toString()).apply();
                done(said);
            }
        };
    }

    private void done(String said) {
        restored = true;
        Toast.makeText(this, said, Toast.LENGTH_SHORT).show();
        draw();
    }

    private String find(String spec) {
        String[] words = spec.split("\\|");
        for (String w : words) for (AppInfo a : repo.apps) if (a.label.equalsIgnoreCase(w)) return a.key;
        for (String w : words) for (AppInfo a : repo.apps) if (a.label.toLowerCase(java.util.Locale.ROOT).contains(w)) return a.key;
        return null;
    }

    private void starters() {
        repo.load();
        Sheet s = new Sheet(this, "Starter layouts");
        s.item(null, "Essentials", "Phone, messages, browser and camera below. Maps, photos, calendar and clock on home", layout(
                new String[] {"phone|dialer", "messages|messaging", "chrome|firefox|browser|brave", "camera"},
                new String[] {"maps", "photos|gallery", "calendar", "clock"}));
        s.item(null, "Minimal", "Just phone, messages and camera, and a bare home screen", layout(
                new String[] {"phone|dialer", "messages|messaging", "camera"}, new String[0]));
        s.item(null, "Listening and reading", "Essentials, then video, music, audiobooks and books", layout(
                new String[] {"phone|dialer", "messages|messaging", "chrome|firefox|browser|brave", "camera"},
                new String[] {"youtube", "spotify|music", "audiobookshelf|audible|podcast", "bible|kindle|books"}));
        if (prefs.contains("starterDock")) {
            s.item(null, "Undo the last one", "Brings back your dock and home apps", new Runnable() {
                public void run() {
                    SharedPreferences.Editor e = prefs.edit();
                    String dock = prefs.getString("starterDock", "~none"), pins = prefs.getString("starterPins", "~none");
                    if (dock.equals("~none")) e.remove("dock"); else e.putString("dock", dock);
                    if (pins.equals("~none")) e.remove("homePins"); else e.putString("homePins", pins);
                    e.remove("starterDock").remove("starterPins").apply();
                    done("Back as it was");
                }
            });
        }
        s.show();
    }

    private Runnable layout(final String[] dock, final String[] pins) {
        return new Runnable() {
            public void run() {
                StringBuilder d = new StringBuilder(), p = new StringBuilder();
                java.util.Set<String> used = new java.util.HashSet<String>();
                for (String spec : dock) { String k = find(spec); if (k != null && used.add(k)) d.append(k).append('\n'); }
                for (String spec : pins) { String k = find(spec); if (k != null && used.add(k)) p.append(k).append('\n'); }
                prefs.edit().putString("starterDock", prefs.getString("dock", "~none")).putString("starterPins", prefs.getString("homePins", "~none"))
                        .putString("dock", d.toString()).putString("homePins", p.toString()).apply();
                done("Layout changed");
            }
        };
    }

    private void checkGithub() {
        Toast.makeText(this, "Checking\u2026", Toast.LENGTH_SHORT).show();
        Updater.check(this, prefs, new Updater.Checked() {
            public void got(final GitUpdate.Found f, String problem) {
                if (isDestroyed()) return;
                if (problem != null) {
                    Toast.makeText(SettingsActivity.this, problem, Toast.LENGTH_LONG).show();
                    return;
                }
                if (f == null) {
                    Toast.makeText(SettingsActivity.this, "You have the newest version (" + Updater.versionName(SettingsActivity.this) + ")", Toast.LENGTH_LONG).show();
                    return;
                }
                new android.app.AlertDialog.Builder(SettingsActivity.this, Ui.alertTheme())
                        .setTitle("Ember " + f.version + " is available")
                        .setMessage(f.notes.isEmpty() ? "You have " + Updater.versionName(SettingsActivity.this) + "." : f.notes)
                        .setNegativeButton("Later", null)
                        .setPositiveButton("Download and install", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) {
                                Toast.makeText(SettingsActivity.this, "Downloading\u2026", Toast.LENGTH_SHORT).show();
                                Updater.install(SettingsActivity.this, prefs, f, new Updater.Done() {
                                    public void done(String problem) {
                                        if (problem != null) Toast.makeText(SettingsActivity.this, problem, Toast.LENGTH_LONG).show();
                                    }
                                });
                            }
                        }).show();
            }
        });
    }

    private void askKey() {
        final android.widget.EditText in = new android.widget.EditText(this);
        in.setSingleLine(true);
        in.setHint("sk-or-\u2026");
        in.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new android.app.AlertDialog.Builder(this, Ui.alertTheme())
                .setTitle("OpenRouter key").setView(in).setNegativeButton("Cancel", null)
                .setNeutralButton("Remove", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        SmartSort.setKey(SettingsActivity.this, "");
                        draw();
                    }
                })
                .setPositiveButton("Save", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        if (in.getText().toString().trim().isEmpty()) return;
                        SmartSort.setKey(SettingsActivity.this, in.getText().toString());
                        draw();
                    }
                }).show();
    }

    private void testControls() {
        final Sheet s = new Sheet(this, "Test a control");
        String[][] tests = {
            {"Brightness setting (changes nothing)", "autoBrightness", "write"},
            {"Media volume", "mediaVolume", "none"},
            {"Quick settings panel", "quickSettings", "access"},
            {"Wi-Fi tile (turns it on)", "wifi", "access"},
            {"Bluetooth tile (turns it on)", "bluetooth", "access"},
            {"Mobile data tile (turns it on)", "mobiledata", "access"},
        };
        for (final String[] t : tests) {
            s.item(null, t[0], null, new Runnable() {
                public void run() {
                    Assist.Act a = new Assist.Act();
                    a.kind = "phone";
                    a.key = t[1];
                    try {
                        if (t[1].equals("autoBrightness")) a.num = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
                        else if (t[1].equals("mediaVolume")) {
                            android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
                            a.num = Math.round(am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) * 100f / Math.max(1, am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)));
                        } else a.num = 1;
                    } catch (RuntimeException e) { a.num = 1; }
                    Toast.makeText(SettingsActivity.this, "Trying\u2026", Toast.LENGTH_SHORT).show();
                    PhoneControl.run(SettingsActivity.this, a, new LockService.Result() {
                        public void done(String problem) {
                            Toast.makeText(SettingsActivity.this, problem == null ? t[0].replaceAll(" \\(.*", "") + ": worked" : t[0].replaceAll(" \\(.*", "") + ": " + problem, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            });
        }
        s.show();
    }

    private void wifiLook(final String look) {
        if (!Wifi.allowed(this)) {
            Toast.makeText(this, "Android only tells apps the Wi-Fi name if they may see your precise location. Ember uses it for nothing else", Toast.LENGTH_LONG).show();
            requestPermissions(new String[] {Wifi.PERMISSION}, 2);
            return;
        }
        String now = Wifi.current(this);
        Picker.ask(this, "Wi-Fi network name for " + look + " (empty removes it)", prefs.getString("lookWifi:" + look, now), new Picker.Text() {
            public void entered(String text) {
                String t = text.trim();
                if (t.isEmpty()) prefs.edit().remove("lookWifi:" + look).apply();
                else prefs.edit().putString("lookWifi:" + look, t).apply();
                Toast.makeText(SettingsActivity.this, t.isEmpty() ? "Removed" : look + " will switch on when you join " + t, Toast.LENGTH_LONG).show();
                draw();
            }
        });
    }

    private boolean tagging;

    /** Asks the model for tags for every app that has none, a batch at a time. */
    private void tagApps() {
        if (tagging || AutoTag.running) return;
        java.util.List<AppInfo> todo = AutoTag.untagged(repo);
        if (todo.isEmpty()) {
            Toast.makeText(this, "Every app already has tags", Toast.LENGTH_SHORT).show();
            return;
        }
        tagging = true;
        draw();
        AutoTag.run(this, prefs, todo, Integer.MAX_VALUE, new AutoTag.Done() {
            public void done(int tagged, String problem) {
                tagging = false;
                if (isDestroyed()) return;
                Toast.makeText(SettingsActivity.this, problem == null ? "Tagged " + tagged + " apps"
                        : problem + (tagged > 0 ? ". Tagged " + tagged + " first" : ""), Toast.LENGTH_LONG).show();
                draw();
            }
        });
    }

    private void copyTags() {
        repo.load();
        java.util.List<String[]> rows = new java.util.ArrayList<String[]>();
        for (AppInfo a : repo.apps) rows.add(new String[] {a.label, prefs.getString("tags:" + a.key, "")});
        String text = Tags.export(rows);
        if (text.isEmpty()) {
            Toast.makeText(this, "No app has tags yet", Toast.LENGTH_SHORT).show();
            return;
        }
        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Ember tags", text));
        Toast.makeText(this, "Tags copied. Paste them anywhere to edit, then use Paste tags", Toast.LENGTH_LONG).show();
    }

    private void pasteTags() {
        String clip = "";
        try {
            android.content.ClipData d = ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
            if (d != null && d.getItemCount() > 0 && d.getItemAt(0).getText() != null) clip = d.getItemAt(0).getText().toString();
        } catch (RuntimeException ignored) { }
        java.util.Map<String, String> found = Tags.importText(clip);
        if (found.isEmpty()) {
            Toast.makeText(this, "Copy lines like \u201CBank | banking, money\u201D first", Toast.LENGTH_LONG).show();
            return;
        }
        repo.load();
        int n = 0;
        SharedPreferences.Editor e = prefs.edit();
        for (AppInfo a : repo.apps) {
            String t = found.get(a.label.toLowerCase(java.util.Locale.ROOT));
            if (t != null) { e.putString("tags:" + a.key, t); n++; }
        }
        e.apply();
        Toast.makeText(this, "Tags set for " + n + " apps", Toast.LENGTH_LONG).show();
    }

    private void smartSort() {
        if (SmartSort.running) return;
        repo.load();
        SmartSort.run(this, repo, false, new SmartSort.Done() {
            public void done(int sorted, String problem) {
                android.widget.Toast.makeText(getApplicationContext(),
                        problem == null ? sorted + " apps sorted" : problem, android.widget.Toast.LENGTH_LONG).show();
                if (!isDestroyed()) draw();
            }
        });
        draw();
    }

    private void privacy() {
        new android.app.AlertDialog.Builder(this, Ui.alertTheme()).setTitle("Privacy")
                .setMessage("Ember has no account, ads, analytics or server.\n\n"
                        + "Stays on your phone: app usage, notification senders, what's playing, calendar, contacts, file names, "
                        + "folders and notes. Crash reports and logs are sent only as described in Help and privacy.\n\n"
                        + "Leaves your phone only for features you use:\n"
                        + "\u2022 Weather: your location rounded to about 1 km, to the US National Weather Service (or open-meteo.com outside the US) and your phone's geocoder\n"
                        + "\u2022 Picture backgrounds: a download from GitHub or a museum, whichever sources you tick\n"
                        + "\u2022 AI sorting: app names and package ids, to OpenRouter and the model you choose\n"
                        + "\u2022 Web search: what you typed, to your search engine\n\n"
                        + "Android's own backup may copy settings to your Google account. Your OpenRouter key is never backed up.")
                .setPositiveButton("Close", null).show();
    }

    private void copyApps() {
        repo.load();
        java.util.List<String> lines = new java.util.ArrayList<String>();
        for (AppInfo a : repo.visible()) lines.add(repo.folderName(repo.folderOf(a)) + " | " + a.label);
        java.util.Collections.sort(lines, String.CASE_INSENSITIVE_ORDER);
        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(
                android.content.ClipData.newPlainText("Apps", android.text.TextUtils.join("\n", lines)));
        android.widget.Toast.makeText(this, lines.size() + " apps copied", android.widget.Toast.LENGTH_SHORT).show();
    }

    private void cycle(String title, final String key, int byDefault, String[] names, final int[] values) {
        int now = prefs.getInt(key, byDefault), at = 0;
        for (int i = 0; i < values.length; i++) if (values[i] == now) at = i;
        final int next = values[(at + 1) % values.length];
        row(title, "Tap to change", names[at], new Runnable() {
            public void run() { restyle(key, next); }
        });
    }

    private static String[] hourNames() {
        String[] n = new String[24];
        for (int i = 0; i < 24; i++) n[i] = Quiet.clock(i);
        return n;
    }

    private static int[] hourValues() {
        int[] v = new int[24];
        for (int i = 0; i < 24; i++) v[i] = i;
        return v;
    }

    private static String spent(long ms) {
        long m = ms / 60000;
        return m < 1 ? "under a minute" : m < 60 ? m + " min" : m / 60 + " h " + m % 60 + " min";
    }

    /** Time per app, today and over the past week. */
    private void screenTime() {
        if (!repo.hasUsageAccess()) {
            Toast.makeText(this, "Turn on usage access first (Home screen settings)", Toast.LENGTH_LONG).show();
            return;
        }
        java.util.Calendar day = java.util.Calendar.getInstance();
        day.set(java.util.Calendar.HOUR_OF_DAY, 0);
        day.set(java.util.Calendar.MINUTE, 0);
        day.set(java.util.Calendar.SECOND, 0);
        final java.util.Map<String, Long> today = repo.screenTime(day.getTimeInMillis());
        final java.util.Map<String, Long> week = repo.screenTime(System.currentTimeMillis() - 7L * 86400000L);
        java.util.List<AppInfo> list = new java.util.ArrayList<AppInfo>();
        java.util.Set<String> seen = new java.util.HashSet<String>();
        long total = 0;
        for (AppInfo a : repo.everything()) {
            String pkg = a.component.getPackageName();
            if (!seen.add(pkg)) continue;
            Long t = week.get(pkg);
            if (t != null && t >= 60000) list.add(a);
            Long d = today.get(pkg);
            if (d != null) total += d;
        }
        java.util.Collections.sort(list, new java.util.Comparator<AppInfo>() {
            public int compare(AppInfo x, AppInfo y) {
                Long a = week.get(y.component.getPackageName()), b = week.get(x.component.getPackageName());
                return Long.compare(a == null ? 0 : a, b == null ? 0 : b);
            }
        });
        Sheet s = new Sheet(this, "Screen time \u00B7 today " + spent(total));
        for (int i = 0; i < Math.min(12, list.size()); i++) {
            AppInfo a = list.get(i);
            Long d = today.get(a.component.getPackageName());
            s.item(null, a.label, "Today " + spent(d == null ? 0 : d) + "  \u00B7  7 days " + spent(week.get(a.component.getPackageName())), new Runnable() { public void run() { } });
        }
        if (list.isEmpty()) s.item(null, "Nothing yet", "Android hasn't recorded any time", new Runnable() { public void run() { } });
        s.show();
    }

    private void unused() {
        if (!repo.hasUsageAccess()) {
            Toast.makeText(this, "Turn on usage access first (Home screen settings)", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "Looking\u2026", Toast.LENGTH_SHORT).show();
        new Thread() { // a year of usage history takes a moment to read
            @Override public void run() {
                final java.util.List<Object[]> found = repo.unused(60);
                runOnUiThread(new Runnable() {
                    public void run() { if (!isDestroyed()) unusedSheet(found); }
                });
            }
        }.start();
    }

    private void unusedSheet(java.util.List<Object[]> list) {
        Sheet s = new Sheet(this, list.isEmpty() ? "Nothing unused" : "Not opened for two months");
        for (int i = 0; i < Math.min(15, list.size()); i++) {
            final AppInfo a = (AppInfo) list.get(i)[0];
            long last = (Long) list.get(i)[1];
            s.item(null, a.label, (last == 0 ? "Not opened in the last year" : "Last opened " + android.text.format.DateUtils.getRelativeTimeSpanString(last)) + ". Tap for App info",
                    new Runnable() {
                public void run() {
                    try {
                        repo.launcher.startAppDetailsActivity(a.component, a.user, null, null);
                    } catch (RuntimeException e) {
                        Toast.makeText(SettingsActivity.this, "Couldn't open app info", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
        s.show();
    }

    private void countdown() {
        Picker.ask(this, "What are you counting down to? (empty turns it off)", prefs.getString("countName", ""), new Picker.Text() {
            public void entered(String text) {
                final String name = text.trim().replace('\n', ' ');
                if (name.isEmpty()) {
                    prefs.edit().remove("countName").remove("countDate").apply();
                    restored = true;
                    draw();
                    return;
                }
                java.util.Calendar c = java.util.Calendar.getInstance();
                new android.app.DatePickerDialog(SettingsActivity.this, Ui.alertTheme(),
                        new android.app.DatePickerDialog.OnDateSetListener() {
                    public void onDateSet(android.widget.DatePicker p, int y, int m, int d) {
                        prefs.edit().putString("countName", name).putString("countDate", String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m + 1, d)).apply();
                        restored = true;
                        draw();
                    }
                }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show();
            }
        });
    }

    /** The people shown under the date. */
    private void people() {
        Sheet s = new Sheet(this, "Favourite people");
        for (final String entry : Recent.list(prefs.getString("favPeople", ""))) {
            String[] part = entry.split("\t");
            s.item(null, part[0], "Tap to remove", new Runnable() {
                public void run() {
                    prefs.edit().putString("favPeople", Recent.remove(prefs.getString("favPeople", ""), entry)).apply();
                    draw();
                }
            });
        }
        s.item("+ Add someone", new Runnable() {
            public void run() {
                pickFile(new Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_PEOPLE);
            }
        });
        s.show();
    }

    private void apps(final String title, final String key) { apps(title, key, "Only affects opening from Ember"); }

    private void apps(final String title, final String key, String note) {
        final java.util.Set<String> chosen = repo.set(key);
        row(title, note, chosen.isEmpty() ? "None" : String.valueOf(chosen.size()), new Runnable() {
            public void run() {
                repo.load();
                Picker.show(SettingsActivity.this, title, repo.apps, new java.util.ArrayList<String>(chosen), Integer.MAX_VALUE,
                        new Picker.Done() {
                    public void picked(java.util.List<String> keys) {
                        StringBuilder all = new StringBuilder();
                        for (String k : keys) all.append(k).append('\n');
                        prefs.edit().putString(key, all.toString()).apply();
                        restored = true;
                        draw();
                    }
                });
            }
        });
    }

    /** Two sliders: left to right and top to bottom. */
    private void position() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, p, p, p);
        final android.widget.SeekBar across = slider(box, "Left to right", "cropX"), down = slider(box, "Top to bottom", "cropY");
        new android.app.AlertDialog.Builder(this, Ui.alertTheme())
                .setTitle("Picture position").setView(box).setNegativeButton("Cancel", null)
                .setPositiveButton("Save", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        prefs.edit().putInt("cropX", across.getProgress()).putInt("cropY", down.getProgress()).apply();
                        finish(); // go home to see it
                    }
                }).show();
    }

    private android.widget.SeekBar slider(LinearLayout box, String label, String key) {
        box.addView(Ui.text(this, label, 14, Ui.pInk()));
        android.widget.SeekBar s = new android.widget.SeekBar(this);
        s.setMax(100);
        s.setProgress(prefs.getInt(key, 50));
        box.addView(s, new LinearLayout.LayoutParams(-1, Ui.dp(this, 44)));
        return s;
    }

    /** Seeing files by name needs Android's "All files access" (a storage permission before Android 11). */
    private void filesRow() {
        final boolean wanted = prefs.getBoolean("files", false), allowed = FileSearch.allowed(this);
        if (wanted && allowed) toggle("Recent files when search is empty", "The newest four files, above your recent apps", "recentFiles", true);
        row("Files", wanted && !allowed ? "Now allow Ember to access your files"
                : "Find files by name. Needs access to all files.", wanted && allowed ? "On" : wanted ? "Waiting" : "Off", new Runnable() {
            public void run() {
                boolean on = !(wanted && allowed);
                prefs.edit().putBoolean("files", on).apply();
                if (on && !allowed) {
                    if (android.os.Build.VERSION.SDK_INT >= 30) {
                        open(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:" + getPackageName())));
                    } else {
                        requestPermissions(new String[] {android.Manifest.permission.READ_EXTERNAL_STORAGE}, 2);
                    }
                }
                draw();
            }
        });
    }

    private void history() {
        Sheet s = new Sheet(this, "Go back to\u2026");
        final boolean open = Layouts.open(this);
        int shown = 0;
        for (final History.Entry e : History.list(prefs)) {
            if (Layouts.separate(prefs) && e.open != open) continue; // that arrangement belongs to the other screen
            shown++;
            s.item(null, android.text.format.DateUtils.getRelativeTimeSpanString(e.time, System.currentTimeMillis(),
                    android.text.format.DateUtils.MINUTE_IN_MILLIS).toString(), "Home as it was " + e.why, new Runnable() {
                public void run() {
                    History.restore(prefs, e, open, new History.Widgets() {
                        public boolean exists(int id) {
                            return android.appwidget.AppWidgetManager.getInstance(SettingsActivity.this).getAppWidgetInfo(id) != null;
                        }
                    });
                    restored = true;
                    Toast.makeText(SettingsActivity.this, "Home put back", Toast.LENGTH_SHORT).show();
                    draw();
                }
            });
        }
        if (shown == 0) s.item(null, "Nothing yet", "A copy is kept each time you remove, move or delete something", new Runnable() {
            public void run() { }
        });
        s.show();
    }

    private void engines() {
        Sheet s = new Sheet(this, "Search engine");
        for (int i = 0; i < SearchEngines.NAMES.length; i++) {
            final int n = i;
            s.item((prefs.getInt("engine", 0) == n ? "\u2713  " : "") + SearchEngines.NAMES[n], new Runnable() {
                public void run() {
                    if (n != SearchEngines.CUSTOM) {
                        prefs.edit().putInt("engine", n).apply();
                        draw();
                        return;
                    }
                    Picker.ask(SettingsActivity.this, "Web address, with %s for the words",
                            prefs.getString("engineUrl", "https://"), new Picker.Text() {
                        public void entered(String url) {
                            if (SearchEngines.valid(url.trim())) {
                                prefs.edit().putInt("engine", n).putString("engineUrl", url.trim()).apply();
                                draw();
                            } else {
                                Toast.makeText(SettingsActivity.this, "It needs http and %s", Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                }
            });
        }
        s.show();
    }

    private void shareApps() {
        repo.load();
        StringBuilder text = new StringBuilder("Ember app list: name | package | folder\n");
        for (AppInfo a : repo.visible()) {
            text.append(a.label).append(" | ").append(a.component.getPackageName()).append(" | ")
                    .append(repo.folderName(repo.folderOf(a))).append('\n');
        }
        open(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text.toString()), "Share app list"));
    }

    private Runnable background(final String which) {
        return new Runnable() {
            public void run() { prefs.edit().putString("bg", which).apply(); draw(); }
        };
    }

    /** Every picture source, searchable; grayscale ones first. */
    void sources() {
        final java.util.List<String> before = prefs.getString("bg", "").equals("repo") ? walls.chosen() : new java.util.ArrayList<String>();
        final Sheet s = new Sheet(this, "Picture sources").searchable("Search: mountain, cartoon, people\u2026");
        s.item(null, "Done", "Tick as many as you like. Pictures take turns between them", new Runnable() {
            public void run() { }
        });
        s.item(null, "+ Add your own source", "A web address (https://\u2026), owner/repo/folder, \u201Cmet: words\u201D or \u201Cartic: words\u201D", new Runnable() {
            public void run() {
                Picker.ask(SettingsActivity.this, "Web address, repository or search", "", new Picker.Text() {
                    public void entered(String text) {
                        String spec = Museums.clean(text);
                        if (spec == null) spec = Walls.clean(text);
                        if (spec == null) spec = Feeds.clean(text);
                        if (spec == null) Toast.makeText(SettingsActivity.this, "That isn't a web address, repository or known search", Toast.LENGTH_LONG).show();
                        else if (!prefs.getString("bg", "").equals("repo") || !walls.chosen().contains(spec)) walls.toggle(spec);
                        sources();
                    }
                });
            }
        });
        s.item(null, "Presets", "Save what is ticked, or switch to a set you saved", new Runnable() {
            public void run() { presets(); }
        });
        s.item(null, "Select all", "Use every picture source below", new Runnable() {
            public void run() { walls.all(true); sources(); }
        });
        s.item(null, "Select none", "Back to just the first collection", new Runnable() {
            public void run() { walls.all(false); sources(); }
        });
        for (String mine : walls.mine()) source(s, mine, Walls.label(mine), "Added by you");
        String group = "";
        for (Walls.Source src : Walls.SOURCES) {
            if (!src.group.equals(group)) s.header(group = src.group);
            source(s, src.spec, src.title, src.note);
            s.keywords(src.group);
        }
        s.closed(new Runnable() {
            public void run() {
                java.util.List<String> after = prefs.getString("bg", "").equals("repo") ? walls.chosen() : new java.util.ArrayList<String>();
                if (!after.equals(before)) prefs.edit().putBoolean("wallAsk", true).apply(); // show one of them on the way home
                draw();
            }
        });
        s.show();
    }

    private void presets() {
        final Sheet p = new Sheet(this, "Picture presets");
        p.item(null, "Save what is ticked now\u2026", "Give this set of sources a name", new Runnable() {
            public void run() {
                Picker.ask(SettingsActivity.this, "Name this set", "", new Picker.Text() {
                    public void entered(String name) {
                        walls.savePreset(name);
                        Toast.makeText(SettingsActivity.this, "Saved", Toast.LENGTH_SHORT).show();
                        sources();
                    }
                });
            }
        });
        final java.util.List<String> names = walls.presetNames();
        if (!names.isEmpty()) p.header("Tap one to use it");
        for (final String n : names) {
            p.item(null, n, null, new Runnable() {
                public void run() {
                    if (!walls.usePreset(n)) Toast.makeText(SettingsActivity.this, "Those sources are gone", Toast.LENGTH_SHORT).show();
                    else prefs.edit().putBoolean("wallAsk", true).apply();
                    sources();
                }
            });
        }
        if (!names.isEmpty()) {
            p.header("Delete");
            for (final String n : names) {
                p.item(null, "Delete \u201C" + n + "\u201D", null, new Runnable() {
                    public void run() { walls.deletePreset(n); presets(); }
                });
            }
        }
        p.show();
    }

    private void source(Sheet s, final String spec, String title, String note) {
        boolean on = prefs.getString("bg", "").equals("repo") && walls.chosen().contains(spec);
        s.check(title, note, on, new Sheet.Check() {
            public boolean toggle() { return walls.toggle(spec); }
        });
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == REQ_PEOPLE) {
            try (android.database.Cursor c = getContentResolver().query(data.getData(),
                    new String[] {android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null)) {
                if (c != null && c.moveToFirst() && c.getString(1) != null) {
                    String entry = c.getString(0).replace('\t', ' ') + "\t" + c.getString(1).replace('\t', ' ').replace('\n', ' ');
                    prefs.edit().putString("favPeople", Recent.add(prefs.getString("favPeople", ""), entry, 4)).apply();
                }
            } catch (RuntimeException e) {
                Toast.makeText(this, "Couldn't read that contact", Toast.LENGTH_SHORT).show();
            }
            draw();
            return;
        }
        if (request == REQ_VAULT) {
            try {
                getContentResolver().takePersistableUriPermission(data.getData(),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                prefs.edit().putString("vaultUri", data.getData().toString()).apply();
            } catch (SecurityException e) {
                Toast.makeText(this, "That folder can't be kept. Pick another", Toast.LENGTH_LONG).show();
            }
            draw();
            return;
        }
        if (request == REQ_TREE) {
            try {
                getContentResolver().takePersistableUriPermission(data.getData(),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (SecurityException e) {
                Toast.makeText(this, "That folder can't be kept. Pick another", Toast.LENGTH_LONG).show();
                return;
            }
            prefs.edit().putString("autoBackupTree", data.getData().toString()).remove("autoBackupAt").apply();
            final android.content.Context app = getApplicationContext();
            new Thread() {
                @Override public void run() {
                    final String problem = AutoBackup.run(app, prefs);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            Toast.makeText(app, problem == null ? "First backup saved" : problem, Toast.LENGTH_LONG).show();
                            if (!isDestroyed()) draw();
                        }
                    });
                }
            }.start();
            return;
        }
        if (request == REQ_SAVE || request == REQ_LOAD) {
            backup(request, data.getData());
            return;
        }
        if (request != REQ_PHOTO) return;
        java.io.File tmp = new java.io.File(walls.pickedFile().getPath() + ".tmp"); // the old photo stays until the new one is whole
        try (InputStream in = getContentResolver().openInputStream(data.getData());
             OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            out.close();
            if (!tmp.renameTo(walls.pickedFile())) throw new java.io.IOException("rename");
            prefs.edit().putString("bg", "photo").putLong("picked", System.currentTimeMillis()).apply();
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't read that picture", Toast.LENGTH_SHORT).show();
        }
        draw();
    }
}
