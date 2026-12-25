package app.ember.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** The widget builder: notes, countdowns and app rows that live inside Ember. */
final class Cards {
    interface Done { void save(JSONObject spec); }

    private static final String[] COLOR_NAMES = {"Glass", "Ember", "Ocean", "Forest", "Plum"};
    private static final int[] COLORS = {0x26FFFFFF, 0xD9B4502E, 0xD9205C8A, 0xD92E6B4A, 0xD96A3A7C};

    private final Activity a;
    private final AppRepo repo;

    Cards(Activity activity, AppRepo r) { a = activity; repo = r; }

    static String countdown(LocalDate today, LocalDate date, String title) {
        long days = ChronoUnit.DAYS.between(today, date);
        if (days == 0) return title + " is today";
        long n = Math.abs(days);
        return n + (n == 1 ? " day " : " days ") + (days > 0 ? "until " : "since ") + title;
    }

    /** Cards that change as you use them save themselves through this. */
    Done keep;
    Pairs pairs;
    interface Pairs { void open(AppInfo first, AppInfo second); }

    /** What a folder tile needs from home: its apps, its name, and a way to open it. */
    interface Dirs {
        List<AppInfo> apps(String id);
        String name(String id);
        void open(String id);
    }
    Dirs dirs;

    /** An app or a folder as a one-cell tile, to sit on the grid beside widgets. */
    private View tile(JSONObject s) {
        final String type = s.optString("type");
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        int size = Ui.icon(a, Ui.by(48, 54, 58));
        final ImageView pic = new ImageView(a);
        String label;
        if (type.equals("app")) {
            final AppInfo app = repo.get(s.optString("key"));
            if (app == null) {
                label = "Gone";
            } else {
                label = app.label;
                pic.setImageDrawable(new Dots.Icon(app));
                pic.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { repo.launch(app, v); } });
                box.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { repo.launch(app, v); } });
            }
        } else if (type.equals("contact")) {
            final String who = s.optString("name", "Contact"), lookup = s.optString("lookup");
            label = who;
            pic.setImageDrawable(ContactSheet.photo(a, who, lookup, size));
            View.OnClickListener go = new View.OnClickListener() {
                public void onClick(View v) { ContactSheet.show(a, who, lookup, null); }
            };
            pic.setOnClickListener(go);
            box.setOnClickListener(go);
        } else if (type.equals("shortcut")) {
            label = s.optString("label", "Shortcut");
            try {
                android.content.pm.LauncherApps.ShortcutQuery q = new android.content.pm.LauncherApps.ShortcutQuery();
                q.setPackage(s.optString("pkg"));
                q.setShortcutIds(java.util.Collections.singletonList(s.optString("id")));
                q.setQueryFlags(android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                        | android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                        | android.content.pm.LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
                java.util.List<android.content.pm.ShortcutInfo> found = repo.launcher.getShortcuts(q, android.os.Process.myUserHandle());
                if (found != null && !found.isEmpty()) {
                    final android.content.pm.ShortcutInfo si = found.get(0);
                    pic.setImageDrawable(repo.launcher.getShortcutIconDrawable(si, 0));
                    View.OnClickListener go = new View.OnClickListener() {
                        public void onClick(View v) {
                            try { repo.launcher.startShortcut(si, null, null); } catch (RuntimeException ignored) { }
                        }
                    };
                    pic.setOnClickListener(go);
                    box.setOnClickListener(go);
                }
            } catch (RuntimeException ignored) { }
        } else {
            final String id = s.optString("id");
            label = dirs == null ? "Folder" : dirs.name(id);
            pic.setImageDrawable(new FolderIcon(dirs == null ? new ArrayList<AppInfo>() : dirs.apps(id), id));
            box.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (dirs != null) dirs.open(id); } });
        }
        box.addView(pic, new LinearLayout.LayoutParams(size, size));
        TextView name = Ui.named(Ui.text(a, label, Ui.label(12), Ui.INK));
        if (Ui.hideLabels) name.setVisibility(View.GONE);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER);
        name.setPadding(Ui.dp(a, 2), Ui.dp(a, 4), Ui.dp(a, 2), 0);
        box.addView(name, new LinearLayout.LayoutParams(-1, -2));
        if (type.equals("app")) {
            AppInfo shown = repo.get(s.optString("key"));
            if (shown != null) box.addView(new Dots.NoteLine(a, shown, repo.prefs), new LinearLayout.LayoutParams(-1, -2));
        }
        box.setContentDescription(label);
        Ui.springy(box);
        return box;
    }

    View view(JSONObject s) {
        if (s.optString("type").equals("app") || s.optString("type").equals("dir") || s.optString("type").equals("shortcut") || s.optString("type").equals("contact")) return tile(s);
        if (s.optString("type").equals("stack")) return stack(s);
        final Done keep = this.keep; // what this card saves to, kept even if the field is pointed elsewhere later
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 10), Ui.dp(a, 20), Ui.dp(a, 10));
        int color = s.optInt("color");
        int tint = COLORS[Math.max(0, Math.min(COLORS.length - 1, color))];
        tint = (tint & 0xFFFFFF) | (Math.round((tint >>> 24) * Math.max(0, Math.min(100, s.optInt("alpha", 100))) / 100f) << 24);
        GradientDrawable bg = Ui.round(a, tint, Math.max(0, Math.min(48, s.optInt("radius", 24))));
        bg.setStroke(Ui.dp(a, 1), 0x26FFFFFF);
        box.setBackground(bg);
        String type = s.optString("type");
        if (type.equals("weather")) {
            WeatherCard w = new WeatherCard(a, repo.prefs);
            if (color == 0) bg.setColor(0xA6181524); // forecast text must read over pale pictures
            w.setBackground(bg);
            return w;
        }
        if (type.equals("reading")) {
            reading(box, s, keep);
        } else if (type.equals("prayer")) {
            prayer(box, s, keep);
        } else if (type.equals("pair")) {
            pair(box, s);
        } else if (type.equals("verse")) {
            verse(box);
        } else if (type.equals("folder")) {
            folder(box, s.optString("name"));
        } else if (type.equals("news")) {
            news(box, s.optString("text"));
        } else if (type.equals("screentime")) {
            screenTimeCard(box);
        } else if (type.equals("battery")) {
            batteryCard(box);
        } else if (type.equals("storage")) {
            storageCard(box);
        } else if (type.equals("worldclock")) {
            worldClock(box, s.optString("text"));
        } else if (type.equals("goalchart")) {
            goalChartCard(box);
        } else if (type.equals("pomodoro")) {
            pomodoro(box, s, keep);
        } else if (type.equals("clipboard")) {
            clipboardCard(box);
        } else if (type.equals("screenshots")) {
            shotsCard(box);
        } else if (type.equals("digest")) {
            digestCard(box, s, keep);
        } else if (type.equals("note")) {
            box.addView(Ui.text(a, s.optString("text"), 17, Ui.INK));
        } else if (type.equals("habit")) {
            final String today = LocalDate.now().toString();
            final boolean fresh = !today.equals(s.optString("day"));
            final int count = fresh ? 0 : s.optInt("count");
            box.addView(Ui.text(a, s.optString("text"), 13, Ui.DIM));
            box.addView(Ui.text(a, String.valueOf(count), 34, Ui.INK));
            int run = Goal.liveStreak(s.optString("last"), today, s.optInt("streak"));
            box.addView(Ui.text(a, run > 1 ? run + " days in a row. Tap to add one" : "Tap to add one. Hold to start over", 12, Ui.DIM));
            box.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    put(s, "streak", Goal.nextStreak(s.optString("last"), today, s.optInt("streak")));
                    put(s, "last", today);
                    put(s, "day", today);
                    put(s, "count", count + 1);
                    keep.save(s);
                }
            });
            box.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    put(s, "day", today);
                    put(s, "count", 0);
                    keep.save(s);
                    return true;
                }
            });
        } else if (type.equals("countdown")) {
            TextView t = Ui.text(a, countdown(LocalDate.now(), LocalDate.parse(s.optString("date")), s.optString("text")),
                    22, Ui.INK);
            box.addView(t);
        } else {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER);
            JSONArray keys = s.optJSONArray("apps");
            for (int i = 0; keys != null && i < keys.length(); i++) {
                final AppInfo app = repo.get(keys.optString(i));
                if (app != null) row.addView(icon(app), new LinearLayout.LayoutParams(0, Ui.dp(a, 54), 1));
            }
            box.addView(row);
        }
        return box;
    }

    /** Phone Sense style: used of the allowance, what is left, a bar, and the run of days under the goal. */
    private void screenTimeCard(LinearLayout box) {
        final boolean access = repo.hasUsageAccess();
        final int goal = repo.prefs.getInt("goalMin", 0);
        LinearLayout head = new LinearLayout(a);
        head.addView(Ui.text(a, "TODAY", 12, Ui.DIM), new LinearLayout.LayoutParams(0, -2, 1));
        final TextView of = Ui.text(a, "", 12, Ui.INK);
        head.addView(of);
        box.addView(head);
        final TextView big = Ui.text(a, access ? "\u2026" : "Needs usage access", access ? 28 : 18, Ui.INK);
        big.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        big.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        box.addView(big);
        final GoalSheet.Meter meter = new GoalSheet.Meter(a);
        box.addView(meter, new LinearLayout.LayoutParams(-1, Ui.dp(a, 18)));
        final TextView streak = Ui.text(a, "", 12, Ui.DIM);
        box.addView(streak);
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!access) a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));
                else TimeHub.show(a, repo, null);
            }
        });
        if (!access) return;
        new Thread() {
            @Override public void run() {
                final int[] st = repo.goalStats();
                final int run = Goal.streak(Goal.parse(repo.prefs.getString("goalDays", "")), Walls.today(), goal);
                a.runOnUiThread(new Runnable() {
                    public void run() {
                        if (a.isDestroyed()) return;
                        meter.set(st[0], goal > 0 ? st[1] : 0);
                        if (goal > 0) {
                            of.setText(st[0] + " / " + st[1] + " min");
                            big.setText(st[0] <= st[1] ? (st[1] - st[0]) + " min left" : (st[0] - st[1]) + " min over");
                            streak.setText(run > 0 ? run + (run == 1 ? " day" : " days") + " under your goal" : "");
                        } else {
                            of.setText(st[0] + " min");
                            big.setText(st[0] + " min today");
                            streak.setText("Set a daily goal for an allowance");
                        }
                    }
                });
            }
        }.start();
    }

    private void batteryCard(LinearLayout box) {
        android.content.Intent b = a.registerReceiver(null, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
        int level = 0, status = 0, temp = 0;
        if (b != null) {
            int scale = Math.max(1, b.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100));
            level = b.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, 0) * 100 / scale;
            status = b.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, 0);
            temp = b.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, 0);
        }
        boolean charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || status == android.os.BatteryManager.BATTERY_STATUS_FULL;
        box.addView(Ui.text(a, "BATTERY", 12, Ui.DIM));
        TextView big = Ui.text(a, level + "%", 28, Ui.INK);
        big.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        big.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 6));
        box.addView(big);
        GoalSheet.Meter m = new GoalSheet.Meter(a);
        m.set(level, 100);
        box.addView(m, new LinearLayout.LayoutParams(-1, Ui.dp(a, 18)));
        box.addView(Ui.text(a, (status == android.os.BatteryManager.BATTERY_STATUS_FULL ? "Full" : charging ? "Charging" : "On battery")
                + (temp > 0 ? "  \u00B7  " + Math.round(temp / 10f) + "\u00B0C" : ""), 12, Ui.DIM));
    }

    private void storageCard(LinearLayout box) {
        android.os.StatFs st = new android.os.StatFs(android.os.Environment.getDataDirectory().getPath());
        long total = st.getTotalBytes(), free = st.getAvailableBytes();
        int usedPct = total == 0 ? 0 : (int) ((total - free) * 100 / total);
        box.addView(Ui.text(a, "STORAGE", 12, Ui.DIM));
        TextView big = Ui.text(a, String.format(java.util.Locale.US, "%.0f GB free", free / 1073741824.0), 28, Ui.INK);
        big.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        big.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 6));
        box.addView(big);
        GoalSheet.Meter m = new GoalSheet.Meter(a);
        m.set(usedPct, 100);
        box.addView(m, new LinearLayout.LayoutParams(-1, Ui.dp(a, 18)));
        box.addView(Ui.text(a, String.format(java.util.Locale.US, "%.0f of %.0f GB used", (total - free) / 1073741824.0, total / 1073741824.0), 12, Ui.DIM));
    }

    private void worldClock(LinearLayout box, String text) {
        int shown = 0;
        for (String line : text.split("\n")) {
            String zone = Calc.zone(line);
            if (zone == null || shown >= 4) continue;
            shown++;
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(Ui.text(a, line.trim(), 15, Ui.INK), new LinearLayout.LayoutParams(0, -2, 1));
            android.widget.TextClock clock = new android.widget.TextClock(a);
            clock.setTimeZone(zone);
            clock.setFormat12Hour("h:mm a");
            clock.setFormat24Hour("HH:mm");
            clock.setTextColor(Ui.INK);
            clock.setTextSize(17);
            row.addView(clock);
            box.addView(row);
        }
        if (shown == 0) box.addView(Ui.text(a, "Add cities, one on each line: London, Tokyo, New York", 14, Ui.DIM));
    }

    /** The six-week chart on its own. */
    private void goalChartCard(LinearLayout box) {
        final int goal = repo.prefs.getInt("goalMin", 0);
        LinearLayout head = new LinearLayout(a);
        TextView t = Ui.text(a, "Last six weeks", 15, Ui.INK);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(Ui.text(a, "min/day", 12, Ui.DIM));
        box.addView(head);
        final GoalChart chart = new GoalChart(a, goal);
        box.addView(chart, new LinearLayout.LayoutParams(-1, Ui.dp(a, 150)));
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { TimeHub.show(a, repo, null); }
        });
        if (!repo.hasUsageAccess()) return;
        new Thread() {
            @Override public void run() {
                final int[] st = repo.goalStats();
                final java.util.Map<Long, Integer> days = Goal.parse(repo.prefs.getString("goalDays", ""));
                a.runOnUiThread(new Runnable() { public void run() { if (!a.isDestroyed()) chart.set(st, days); } });
            }
        }.start();
    }

    private ImageView icon(final AppInfo app) {
        ImageView icon = new ImageView(a);
        icon.setImageDrawable(new Dots.Icon(app));
        icon.setContentDescription(app.label);
        icon.setPadding(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
        Ui.springy(icon);
        icon.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { repo.launch(app, v); }
        });
        return icon;
    }

    /** "reference|text" lines, King James Version. */
    static List<String[]> verses(android.content.Context c) {
        List<String[]> out = new ArrayList<String[]>();
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(
                c.getResources().openRawResource(R.raw.verses), "UTF-8"))) {
            for (String line; (line = r.readLine()) != null; ) {
                String[] f = line.split("\\|", 2);
                if (f.length == 2) out.add(f);
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    /** A new verse each day; tap for another. */
    private void verse(LinearLayout box) {
        final List<String[]> all = verses(a);
        final TextView text = Ui.text(a, "", 17, Ui.INK);
        text.setTypeface(android.graphics.Typeface.SERIF);
        text.setGravity(Gravity.CENTER);
        final TextView ref = Ui.text(a, "", 13, Ui.DIM);
        ref.setGravity(Gravity.CENTER);
        ref.setPadding(0, Ui.dp(a, 6), 0, 0);
        // Long verses shrink to fit instead of being cut off.
        text.setAutoSizeTextTypeUniformWithConfiguration(11, 19, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        box.addView(text, new LinearLayout.LayoutParams(-1, 0, 1));
        box.addView(ref, new LinearLayout.LayoutParams(-1, -2));
        final int[] at = {(int) (LocalDate.now().toEpochDay() % all.size())};
        final Runnable fill = new Runnable() {
            public void run() {
                text.setText(all.get(at[0])[1]);
                ref.setText(all.get(at[0])[0] + "  (KJV)");
            }
        };
        fill.run();
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                at[0] = (at[0] + 1) % all.size();
                fill.run();
            }
        });
    }

    /** What changed in this version. A tap opens the whole list. */
    private void news(LinearLayout box, String text) {
        String[] lines = text.split("\n", 2);
        box.addView(Ui.text(a, lines[0], 13, Ui.ACCENT));
        TextView body = Ui.text(a, lines.length > 1 ? lines[1] : "", 13, Ui.INK);
        body.setMaxLines(4);
        body.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(body);
        box.addView(Ui.text(a, "Tap to read more. Hold to remove this card", 11, Ui.DIM));
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { Changes.show(a, ""); }
        });
    }

    private void folder(LinearLayout box, String id) {
        boolean tag = id.startsWith("tag:");
        List<AppInfo> list = tag ? repo.tagged(id.substring(4)) : repo.folderApps(id);
        box.addView(Ui.text(a, tag ? "#" + id.substring(4) : repo.folderName(id), 13, Ui.DIM));
        LinearLayout row = new LinearLayout(a);
        for (int i = 0; i < 5; i++) {
            View v = list != null && i < list.size() ? icon(list.get(i)) : new View(a);
            row.addView(v, new LinearLayout.LayoutParams(0, Ui.dp(a, 54), 1));
        }
        box.addView(row);
    }

    /** Today's reading, with a button that moves the plan on. */
    private void reading(LinearLayout box, final JSONObject s, final Done saver) {
        final int plan = Math.max(0, Math.min(Plans.NAMES.length - 1, s.optInt("plan")));
        final String today = LocalDate.now().toString();
        final boolean done = today.equals(s.optString("doneOn"));
        // Once ticked, keep showing what was read until tomorrow.
        int step = s.optInt("step") - (done ? 1 : 0);
        box.addView(Ui.text(a, Plans.NAMES[plan], 13, Ui.DIM));
        TextView what = Ui.text(a, Plans.reading(plan, step, LocalDate.now().getDayOfMonth()), 22, Ui.INK);
        what.setTypeface(android.graphics.Typeface.SERIF);
        box.addView(what);
        TextView tick = Ui.text(a, done ? "\u2713  Read today" : "Tap when you've read it", 14, done ? Ui.ACCENT : Ui.DIM);
        box.addView(tick);
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean was = today.equals(s.optString("doneOn"));
                put(s, "doneOn", was ? "" : today);
                put(s, "step", Math.max(0, s.optInt("step") + (was ? -1 : 1)));
                saver.save(s);
            }
        });
    }

    /** One request per line; ticks clear each day. */
    private void prayer(LinearLayout box, final JSONObject s, final Done saver) {
        final String today = LocalDate.now().toString();
        final java.util.Set<String> done = new java.util.HashSet<String>();
        JSONArray old = s.optJSONArray("done");
        if (today.equals(s.optString("doneOn"))) for (int i = 0; old != null && i < old.length(); i++) done.add(old.optString(i));
        final List<String> requests = new ArrayList<String>();
        for (String line : s.optString("text").split("\n")) if (!line.trim().isEmpty()) requests.add(line.trim());
        box.setGravity(Gravity.TOP);
        box.addView(Ui.text(a, "Prayer  \u00B7  " + done.size() + " of " + requests.size() + " today", 13, Ui.DIM));
        android.widget.ScrollView scroll = new android.widget.ScrollView(a);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        for (final String r : requests) {
            TextView t = Ui.text(a, (done.contains(r) ? "\u2611  " : "\u2610  ") + r, 16, done.contains(r) ? Ui.DIM : Ui.INK);
            t.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!done.remove(r)) done.add(r);
                    put(s, "doneOn", today);
                    put(s, "done", new JSONArray(done));
                    saver.save(s);
                }
            });
            list.addView(t);
        }
        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private void pair(LinearLayout box, JSONObject s) {
        JSONArray keys = s.optJSONArray("apps");
        final AppInfo x = keys == null ? null : repo.get(keys.optString(0)), y = keys == null ? null : repo.get(keys.optString(1));
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER);
        for (AppInfo app : new AppInfo[] {x, y}) {
            if (app == null) continue;
            ImageView i = new ImageView(a);
            i.setImageDrawable(new Dots.Icon(app));
            row.addView(i, new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        }
        box.addView(row);
        TextView t = Ui.text(a, x == null || y == null ? "An app in this pair is gone" : x.label + " + " + y.label, 13, Ui.INK);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (x != null && y != null && pairs != null) pairs.open(x, y); }
        });
    }

    /** Menu of things that can be built. */
    void create(final Done done) {
        new Sheet(a, "Build a widget")
                .item(null, "Weather", "Now, hourly and ten days, for where you are", new Runnable() {
                    public void run() { done.save(spec("weather")); }
                })
                .item(null, "Reading plan", "Today's chapter, with a tick", new Runnable() {
                    public void run() { pickPlan(spec("reading"), done); }
                })
                .item(null, "Prayer list", "Your requests, ticked off each day", new Runnable() {
                    public void run() { edit(spec("prayer"), done); }
                })
                .item(null, "App pair", "Two apps at once in split screen", new Runnable() {
                    public void run() { edit(spec("pair"), done); }
                })
                .item(null, "Verse of the day", "King James Version. Tap it for another", new Runnable() {
                    public void run() { pickColor(spec("verse"), done); }
                })
                .item(null, "Folder", "A folder's top five apps on your home", new Runnable() {
                    public void run() { pickFolder(spec("folder"), done); }
                })
                .item(null, "Note", "A reminder, a verse, a list", new Runnable() {
                    public void run() { edit(spec("note"), done); }
                })
                .item(null, "Countdown", "Days until (or since) a date", new Runnable() {
                    public void run() { edit(spec("countdown"), done); }
                })
                .item(null, "Screen time", "Today's total, what is left of your goal, and the top apps", new Runnable() {
                    public void run() { done.save(spec("screentime")); }
                })
                .item(null, "Battery", "Charge, and whether it is charging", new Runnable() {
                    public void run() { pickColor(spec("battery"), done); }
                })
                .item(null, "Storage", "How much space is free", new Runnable() {
                    public void run() { pickColor(spec("storage"), done); }
                })
                .item(null, "World clock", "The time in up to four cities", new Runnable() {
                    public void run() { edit(spec("worldclock"), done); }
                })
                .item(null, "Six-week chart", "Your days, weekly averages and goal", new Runnable() {
                    public void run() { done.save(spec("goalchart")); }
                })
                .item(null, "Habit counter", "Counts your taps each day, such as Water", new Runnable() {
                    public void run() { edit(spec("habit"), done); }
                })
                .item(null, "Focus timer", "A countdown that turns focus mode on while it runs", new Runnable() {
                    public void run() { pickColor(spec("pomodoro"), done); }
                })
                .item(null, "Clipboard", "What you last copied, to search or share", new Runnable() {
                    public void run() { pickColor(spec("clipboard"), done); }
                })
                .item(null, "Notification digest", "Tap to sum up what is waiting. Needs your AI key", new Runnable() {
                    public void run() { pickColor(spec("digest"), done); }
                })
                .item(null, "Recent screenshots", "Your last three, one tap to open", new Runnable() {
                    public void run() { pickColor(spec("screenshots"), done); }
                })
                .item(null, "Widget stack", "Several widgets in one slot. Swipe up or down", new Runnable() {
                    public void run() { pickStack(done); }
                })
                .item(null, "App row", "Up to five apps you pick", new Runnable() {
                    public void run() { edit(spec("apps"), done); }
                })
                .show();
    }

    private static JSONObject spec(String type) {
        JSONObject o = new JSONObject();
        put(o, "type", type);
        return o;
    }

    private static void put(JSONObject o, String k, Object v) {
        try { o.put(k, v); } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    void edit(final JSONObject s, final Done done) {
        String type = s.optString("type");
        if (type.equals("app") || type.equals("dir") || type.equals("shortcut") || type.equals("contact")) return; // nothing to change but where it sits
        if (type.equals("apps")) {
            pickApps(s, done);
            return;
        }
        if (type.equals("weather") || type.equals("stack")) {
            done.save(s);
            return;
        }
        if (type.equals("pomodoro") || type.equals("clipboard") || type.equals("screenshots") || type.equals("digest")) {
            pickColor(s, done);
            return;
        }
        if (type.equals("reading")) {
            pickPlan(s, done);
            return;
        }
        if (type.equals("pair")) {
            pickPair(s, done);
            return;
        }
        if (type.equals("folder")) {
            pickFolder(s, done);
            return;
        }
        if (type.equals("verse")) {
            pickColor(s, done);
            return;
        }
        final boolean countdown = type.equals("countdown");
        final EditText in = new EditText(a);
        in.setText(s.optString("text"));
        in.setHint(countdown ? "What are you counting to?" : type.equals("habit") ? "What are you counting? Water, pages, walks" : type.equals("prayer") ? "One request on each line" : type.equals("worldclock") ? "One city on each line: London, Tokyo, New York" : "Type your note");
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | (countdown || type.equals("habit") ? 0 : InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        dialog(countdown ? "Countdown" : type.equals("habit") ? "Habit counter" : type.equals("prayer") ? "Prayer list" : type.equals("worldclock") ? "World clock" : "Note").setView(in)
                .setPositiveButton("Next", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        put(s, "text", in.getText().toString().trim());
                        if (countdown) pickDate(s, done); else pickColor(s, done);
                    }
                }).show();
    }

    private void pickPlan(final JSONObject s, final Done done) {
        Sheet sheet = new Sheet(a, "Reading plan");
        for (int i = 0; i < Plans.NAMES.length; i++) {
            final int n = i;
            sheet.item(Plans.NAMES[i], new Runnable() {
                public void run() {
                    put(s, "plan", n);
                    put(s, "step", 0);
                    put(s, "doneOn", "");
                    pickColor(s, done);
                }
            });
        }
        sheet.show();
    }

    private void pickPair(final JSONObject s, final Done done) {
        Picker.show(a, "Pick two apps", repo.apps, new ArrayList<String>(), 2, new Picker.Done() {
            public void picked(List<String> keys) {
                if (keys.size() != 2) {
                    android.widget.Toast.makeText(a, "Pick two apps", android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                put(s, "apps", new JSONArray(keys));
                pickColor(s, done);
            }
        });
    }

    private AlertDialog.Builder dialog(String title) {
        return new AlertDialog.Builder(a, Ui.alertTheme())
                .setTitle(title).setNegativeButton("Cancel", null);
    }

    private void pickDate(final JSONObject s, final Done done) {
        LocalDate d = s.has("date") ? LocalDate.parse(s.optString("date")) : LocalDate.now().plusDays(7);
        new DatePickerDialog(a, Ui.alertTheme(), new DatePickerDialog.OnDateSetListener() {
            public void onDateSet(DatePicker v, int y, int m, int day) {
                put(s, "date", LocalDate.of(y, m + 1, day).toString());
                pickColor(s, done);
            }
        }, d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth()).show();
    }

    private void pickApps(final JSONObject s, final Done done) {
        List<String> have = new ArrayList<String>();
        JSONArray old = s.optJSONArray("apps");
        for (int j = 0; old != null && j < old.length(); j++) have.add(old.optString(j));
        Picker.show(a, "Pick up to five apps", repo.apps, have, 5, new Picker.Done() {
            public void picked(List<String> keys) {
                if (keys.isEmpty()) return;
                put(s, "apps", new JSONArray(keys));
                pickColor(s, done);
            }
        });
    }

    private void pickFolder(final JSONObject s, final Done done) {
        Sheet sheet = new Sheet(a, "Which folder?").searchable("Search folders");
        for (final java.util.Map.Entry<String, Integer> t : repo.tagCounts().entrySet()) {
            sheet.item(null, "#" + t.getKey(), t.getValue() + (t.getValue() == 1 ? " app tagged" : " apps tagged"), new Runnable() {
                public void run() {
                    put(s, "name", "tag:" + t.getKey());
                    pickColor(s, done);
                }
            });
        }
        for (final String id : repo.folders(repo.lastScores).keySet()) {
            sheet.item(repo.folderName(id), new Runnable() {
                public void run() {
                    put(s, "name", id);
                    pickColor(s, done);
                }
            });
        }
        sheet.show();
    }

    /** Which of the ready-made widgets go into one stack. */
    private static final String[][] STACKABLE = {{"weather", "Weather"}, {"verse", "Verse of the day"}, {"screentime", "Screen time"},
        {"battery", "Battery"}, {"storage", "Storage"}, {"goalchart", "Six-week chart"}, {"pomodoro", "Focus timer"},
        {"clipboard", "Clipboard"}, {"screenshots", "Recent screenshots"}};

    private void pickStack(final Done done) {
        final boolean[] on = new boolean[STACKABLE.length];
        String[] names = new String[STACKABLE.length];
        for (int i = 0; i < names.length; i++) names[i] = STACKABLE[i][1];
        new android.app.AlertDialog.Builder(a, Ui.alertTheme()).setTitle("Put in the stack")
                .setMultiChoiceItems(names, on, new android.content.DialogInterface.OnMultiChoiceClickListener() {
                    public void onClick(android.content.DialogInterface d, int which, boolean checked) { on[which] = checked; }
                })
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Make the stack", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        JSONArray items = new JSONArray();
                        for (int i = 0; i < on.length; i++) if (on[i]) items.put(spec(STACKABLE[i][0]));
                        if (items.length() < 2) {
                            android.widget.Toast.makeText(a, "Choose at least two", android.widget.Toast.LENGTH_SHORT).show();
                            return;
                        }
                        JSONObject o = spec("stack");
                        put(o, "items", items);
                        done.save(o);
                    }
                }).show();
    }

    /** The cards of a stack, each saving into the stack's own record. */
    private View stack(final JSONObject s) {
        final JSONArray items = s.optJSONArray("items");
        final Done outer = keep;
        List<View> views = new ArrayList<View>();
        for (int i = 0; items != null && i < items.length(); i++) {
            final int at = i;
            JSONObject child = items.optJSONObject(i);
            if (child == null) continue;
            if (s.has("radius")) put(child, "radius", s.optInt("radius"));
            if (s.has("alpha")) put(child, "alpha", s.optInt("alpha"));
            keep = new Done() {
                public void save(JSONObject changed) {
                    try { items.put(at, changed); } catch (JSONException e) { throw new IllegalStateException(e); }
                    if (outer != null) outer.save(s);
                }
            };
            views.add(view(child));
        }
        keep = outer;
        return new StackView(a, views);
    }

    private void pomodoro(final LinearLayout box, final JSONObject s, final Done keep) {
        final int len = Math.max(1, s.optInt("len", 25));
        final TextView head = Ui.text(a, "Focus timer", 13, Ui.DIM);
        final TextView big = Ui.text(a, "", 36, Ui.INK);
        big.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        final TextView go = Ui.pill(a, "Start", null);
        final TextView size = Ui.pill(a, len + " min", null);
        box.addView(head);
        box.addView(big);
        LinearLayout row = new LinearLayout(a);
        row.addView(go);
        View gap = new View(a);
        row.addView(gap, new LinearLayout.LayoutParams(Ui.dp(a, 8), 1));
        row.addView(size);
        box.addView(row);
        final Runnable[] tick = new Runnable[1];
        tick[0] = new Runnable() {
            public void run() {
                long end = repo.prefs.getLong("pomoEnd", 0), left = end - System.currentTimeMillis();
                if (end > 0 && left <= 0) {
                    endFocus();
                    Ui.tick(box, 1);
                    end = 0;
                }
                if (end > 0) {
                    long sec = Math.max(0, left / 1000);
                    big.setText(String.format(java.util.Locale.US, "%d:%02d", sec / 60, sec % 60));
                    go.setText("Stop");
                    head.setText("Focus mode is on");
                } else {
                    big.setText(String.format(java.util.Locale.US, "%d:00", len));
                    go.setText("Start");
                    head.setText("Focus timer");
                }
                size.setVisibility(end > 0 ? View.GONE : View.VISIBLE);
                if (box.isAttachedToWindow()) box.postDelayed(this, 1000);
            }
        };
        box.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { box.removeCallbacks(tick[0]); box.post(tick[0]); }
            public void onViewDetachedFromWindow(View v) { box.removeCallbacks(tick[0]); }
        });
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (repo.prefs.getLong("pomoEnd", 0) > System.currentTimeMillis()) {
                    endFocus();
                    try {
                        a.startActivity(new android.content.Intent(android.provider.AlarmClock.ACTION_DISMISS_TIMER));
                    } catch (RuntimeException ignored) { } // some clock apps can't be told to stop
                } else {
                    repo.prefs.edit().putLong("pomoEnd", System.currentTimeMillis() + len * 60000L)
                            .putInt("pomoBefore", repo.prefs.getInt("focusWhen", 0)).putInt("focusWhen", 1).apply();
                    if (focusChanged != null) focusChanged.run();
                    try {
                        a.startActivity(new android.content.Intent(android.provider.AlarmClock.ACTION_SET_TIMER)
                                .putExtra(android.provider.AlarmClock.EXTRA_LENGTH, len * 60)
                                .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, "Focus time is up")
                                .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true));
                    } catch (RuntimeException ignored) { } // no clock app: the card still counts down
                }
                box.removeCallbacks(tick[0]);
                box.post(tick[0]);
            }
        });
        size.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int[] steps = {15, 25, 45, 60};
                int next = steps[0];
                for (int i = 0; i < steps.length; i++) if (steps[i] == len) next = steps[(i + 1) % steps.length];
                put(s, "len", next);
                keep.save(s);
            }
        });
    }

    /** Puts focus mode back to what it was before the timer began. */
    private void endFocus() {
        int before = repo.prefs.getInt("pomoBefore", -1);
        android.content.SharedPreferences.Editor e = repo.prefs.edit().remove("pomoEnd").remove("pomoBefore");
        if (before >= 0) e.putInt("focusWhen", before);
        e.apply();
        if (focusChanged != null) focusChanged.run();
    }

    static Runnable focusChanged;
    private static String clipText;

    /** A summary of waiting notifications, made only when you tap it, because their text goes to your AI model. */
    private void digestCard(final LinearLayout box, final JSONObject s, final Done keep) {
        box.addView(Ui.text(a, "Notification digest", 13, Ui.DIM));
        final TextView body = Ui.text(a, s.optString("text", "Tap to sum up what is waiting. The notification text goes to your AI model"), 14, Ui.INK);
        body.setMaxLines(5);
        body.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(body);
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!Brain.ready(a)) {
                    body.setText("Add your OpenRouter key in Settings, Folders");
                    return;
                }
                List<String> lines = Dots.digestLines(repo.apps, 30);
                if (lines.isEmpty()) {
                    body.setText("Nothing waiting. Needs notification access, and Messages in the hold menu on");
                    return;
                }
                body.setText("Reading\u2026");
                Brain.ask(a, repo.prefs, Assist.DIGEST_RULES, Assist.join(lines, "\n"), 400, new Brain.Reply() {
                    public void got(String text, String problem) {
                        String out = text == null ? problem : text.trim();
                        body.setText(out);
                        if (text != null) {
                            put(s, "text", out);
                            keep.save(s);
                        }
                    }
                });
            }
        });
    }

    private void clipboardCard(final LinearLayout box) {
        box.addView(Ui.text(a, "Clipboard", 13, Ui.DIM));
        final TextView body = Ui.text(a, "", 15, Ui.INK);
        body.setMaxLines(3);
        body.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(body);
        final android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        final Runnable show = new Runnable() {
            public void run() { body.setText(clipText == null || clipText.trim().isEmpty() ? "Nothing copied yet" : clipText.trim()); }
        };
        if (clipText == null) clipText = readClip(cm);
        show.run();
        final android.content.ClipboardManager.OnPrimaryClipChangedListener listener = new android.content.ClipboardManager.OnPrimaryClipChangedListener() {
            public void onPrimaryClipChanged() {
                clipText = readClip(cm);
                show.run();
            }
        };
        box.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { cm.addPrimaryClipChangedListener(listener); }
            public void onViewDetachedFromWindow(View v) { cm.removePrimaryClipChangedListener(listener); }
        });
        LinearLayout row = new LinearLayout(a);
        row.addView(Ui.pill(a, "Search", new View.OnClickListener() {
            public void onClick(View v) {
                if (clipText == null || clipText.trim().isEmpty()) return;
                try {
                    String url = SearchEngines.url(repo.prefs.getInt("engine", 0), repo.prefs.getString("engineUrl", ""), clipText.trim());
                    a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(url != null ? url : SearchEngines.url(1, "", clipText.trim()))));
                } catch (RuntimeException ignored) { }
            }
        }));
        View gap = new View(a);
        row.addView(gap, new LinearLayout.LayoutParams(Ui.dp(a, 8), 1));
        row.addView(Ui.pill(a, "Share", new View.OnClickListener() {
            public void onClick(View v) {
                if (clipText == null || clipText.trim().isEmpty()) return;
                a.startActivity(android.content.Intent.createChooser(new android.content.Intent(android.content.Intent.ACTION_SEND)
                        .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, clipText.trim()), "Share"));
            }
        }));
        box.addView(row);
    }

    private String readClip(android.content.ClipboardManager cm) {
        try {
            android.content.ClipData d = cm.getPrimaryClip();
            if (d == null || d.getItemCount() == 0) return "";
            CharSequence t = d.getItemAt(0).coerceToText(a);
            return t == null ? "" : t.toString();
        } catch (RuntimeException e) {
            return "";
        }
    }

    private void shotsCard(final LinearLayout box) {
        box.addView(Ui.text(a, "Recent screenshots", 13, Ui.DIM));
        final String permission = android.os.Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_IMAGES" : android.Manifest.permission.READ_EXTERNAL_STORAGE;
        if (a.checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            box.addView(Ui.text(a, "Tap to let Ember show your last screenshots", 14, Ui.INK));
            box.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { a.requestPermissions(new String[] {permission}, 93); }
            });
            return;
        }
        final LinearLayout row = new LinearLayout(a);
        box.addView(row, new LinearLayout.LayoutParams(-1, Ui.dp(a, 96)));
        new Thread(new Runnable() {
            public void run() {
                final List<android.net.Uri> uris = new ArrayList<android.net.Uri>();
                final List<android.graphics.Bitmap> pics = new ArrayList<android.graphics.Bitmap>();
                try (android.database.Cursor q = a.getContentResolver().query(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        new String[] {android.provider.MediaStore.Images.Media._ID},
                        android.provider.MediaStore.Images.Media.BUCKET_DISPLAY_NAME + " LIKE ?", new String[] {"%creenshot%"},
                        android.provider.MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                    while (q != null && q.moveToNext() && uris.size() < 3) {
                        android.net.Uri u = android.content.ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, q.getLong(0));
                        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                        o.inSampleSize = 4;
                        try (java.io.InputStream in = a.getContentResolver().openInputStream(u)) {
                            android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeStream(in, null, o);
                            if (b != null) { uris.add(u); pics.add(b); }
                        } catch (java.io.IOException ignored) { }
                    }
                } catch (RuntimeException ignored) { }
                row.post(new Runnable() {
                    public void run() {
                        if (pics.isEmpty()) {
                            row.addView(Ui.text(a, "No screenshots yet", 14, Ui.INK));
                            return;
                        }
                        for (int i = 0; i < pics.size(); i++) {
                            final android.net.Uri u = uris.get(i);
                            ImageView v = new ImageView(a);
                            v.setImageBitmap(pics.get(i));
                            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
                            v.setBackground(Ui.round(a, 0x22FFFFFF, 12));
                            v.setClipToOutline(true);
                            v.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
                            v.setOnClickListener(new View.OnClickListener() {
                                public void onClick(View x) {
                                    try {
                                        a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(u, "image/*")
                                                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION));
                                    } catch (RuntimeException ignored) { }
                                }
                            });
                            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
                            p.setMargins(i == 0 ? 0 : Ui.dp(a, 4), 0, 0, 0);
                            row.addView(v, p);
                        }
                    }
                });
            }
        }).start();
    }

    private void pickColor(final JSONObject s, final Done done) {
        Sheet sheet = new Sheet(a, "Colour");
        for (int i = 0; i < COLOR_NAMES.length; i++) {
            final int c = i;
            sheet.item(Ui.round(a, i == 0 ? 0x66FFFFFF : COLORS[i] | 0xFF000000, 20), COLOR_NAMES[i], null,
                    new Runnable() {
                public void run() {
                    put(s, "color", c);
                    done.save(s);
                }
            });
        }
        sheet.show();
    }
}
