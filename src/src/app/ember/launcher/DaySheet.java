package app.ember.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** One day of screen time at a time: step back through the week, and tick which apps count toward the allowance. */
final class DaySheet {
    private final Activity a;
    private final AppRepo repo;
    private final LinearLayout body;
    private int ago;
    private int generation;

    private DaySheet(Activity activity, AppRepo r) {
        a = activity;
        repo = r;
        body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(a, 20), Ui.dp(a, 14), Ui.dp(a, 20), Ui.dp(a, 4));
    }

    static void show(Activity a, AppRepo repo) {
        if (!repo.hasUsageAccess()) {
            android.widget.Toast.makeText(a, "Turn on usage access first (Home screen settings)", android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        repo.load();
        DaySheet d = new DaySheet(a, repo);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(d.body);
        new AlertDialog.Builder(a, Ui.alertTheme()).setView(scroll).setNegativeButton("Close", null).show();
        d.render();
    }

    private String title() {
        if (ago == 0) return "Today";
        if (ago == 1) return "Yesterday";
        return new SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(new Date(repo.dayStart(ago) + 3600000L));
    }

    private void render() {
        body.removeAllViews();
        final int mine = ++generation;
        LinearLayout nav = new LinearLayout(a);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.text(a, "\u2039", 30, ago < 42 ? Ui.pInk() : Ui.wash(0x33FFFFFF));
        back.setPadding(Ui.dp(a, 8), 0, Ui.dp(a, 16), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (ago < 42) { ago++; render(); } }
        });
        TextView fwd = Ui.text(a, "\u203A", 30, ago > 0 ? Ui.pInk() : Ui.wash(0x33FFFFFF));
        fwd.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 8), 0);
        fwd.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (ago > 0) { ago--; render(); } }
        });
        TextView t = Ui.text(a, title(), 18, Ui.pInk());
        t.setGravity(Gravity.CENTER);
        nav.addView(back);
        nav.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        nav.addView(fwd);
        body.addView(nav);
        final TextView wait = Ui.text(a, "\u2026", 14, Ui.pDim());
        wait.setPadding(0, Ui.dp(a, 20), 0, Ui.dp(a, 20));
        body.addView(wait);
        final int day = ago;
        new Thread() {
            @Override public void run() {
                long to = day == 0 ? System.currentTimeMillis() : repo.dayStart(day - 1);
                final Map<String, Long> times = repo.screenTime(repo.dayStart(day), to);
                a.runOnUiThread(new Runnable() {
                    public void run() { if (!a.isDestroyed() && mine == generation) fill(times, wait); }
                });
            }
        }.start();
    }

    private void fill(Map<String, Long> times, View wait) {
        body.removeView(wait);
        final Set<String> exempt = repo.set("goalExempt");
        final List<AppInfo> list = new ArrayList<AppInfo>();
        Set<String> seen = new HashSet<String>();
        long all = 0, counted = 0;
        for (AppInfo app : repo.everything()) {
            String pkg = app.component.getPackageName();
            Long ms = times.get(pkg);
            if (ms == null || pkg.equals(a.getPackageName()) || !seen.add(pkg)) continue;
            all += ms;
            if (!exempt.contains(app.key)) counted += ms;
            if (ms >= 60000) list.add(app);
        }
        final Map<String, Long> t = times;
        Collections.sort(list, new Comparator<AppInfo>() {
            public int compare(AppInfo x, AppInfo y) { return Long.compare(t.get(y.component.getPackageName()), t.get(x.component.getPackageName())); }
        });
        LinearLayout totals = new LinearLayout(a);
        totals.addView(stat(Goal.span((int) (all / 60000)), "Total usage \u00B7 all apps"), new LinearLayout.LayoutParams(0, -2, 1));
        totals.addView(stat(Goal.span((int) (counted / 60000)), "Counted toward allowance"), new LinearLayout.LayoutParams(0, -2, 1));
        totals.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 12));
        body.addView(totals);
        if (ago > 0) addEdit();
        if (list.isEmpty()) {
            Integer kept = Goal.parse(repo.prefs.getString("goalDays", "")).get(Walls.today() - ago);
            TextView none = Ui.text(a, kept != null ? "Ember kept " + Goal.span(kept) + " counted for this day. Android no longer has the apps." : "Nothing recorded for this day. Android keeps about a week.", 14, Ui.pDim());
            none.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 12));
            body.addView(none);
            return;
        }
        for (final AppInfo app : list) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
            ImageView icon = new ImageView(a);
            icon.setImageDrawable(new Dots.Icon(app));
            row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
            TextView name = Ui.text(a, app.label, 16, Ui.pInk());
            name.setSingleLine(true);
            name.setPadding(Ui.dp(a, 14), 0, 0, 0);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(Ui.text(a, Goal.span((int) (t.get(app.component.getPackageName()) / 60000)), 15, Ui.pDim()));
            final boolean counts = !exempt.contains(app.key);
            TextView tick = Ui.text(a, counts ? "\u2713" : "", 15, 0xFF101018);
            tick.setTypeface(Typeface.DEFAULT_BOLD);
            tick.setGravity(Gravity.CENTER);
            tick.setBackground(counts ? Ui.round(a, Ui.ACCENT, 14) : Ui.round(a, Ui.wash(0x22FFFFFF), 14));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(Ui.dp(a, 28), Ui.dp(a, 28));
            tp.leftMargin = Ui.dp(a, 14);
            row.addView(tick, tp);
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Set<String> now = repo.set("goalExempt");
                    if (!now.add(app.key)) now.remove(app.key);
                    StringBuilder b = new StringBuilder();
                    for (String k : now) b.append(k).append('\n');
                    repo.prefs.edit().putString("goalExempt", b.toString()).apply();
                    SettingsActivity.restored = true;
                    render();
                }
            });
            body.addView(row);
        }
        TextView hint = Ui.text(a, "Tap an app to leave it out of, or put it back into, your allowance.", 12, Ui.pDim());
        hint.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 6));
        body.addView(hint);
    }

    /** A day Ember never saw, or saw wrongly: type the counted minutes in. */
    private void addEdit() {
        final long day = Walls.today() - ago;
        TextView edit = Ui.text(a, "Set this day's counted minutes", 13, Ui.ACCENT);
        edit.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 8));
        edit.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Map<Long, Integer> rec = Goal.parse(repo.prefs.getString("goalDays", ""));
                Integer now = rec.get(day);
                Picker.ask(a, "Counted minutes for this day (empty clears it)", now == null ? "" : String.valueOf(now), new Picker.Text() {
                    public void entered(String text) {
                        Map<Long, Integer> m = Goal.parse(repo.prefs.getString("goalDays", ""));
                        try {
                            if (text.trim().isEmpty()) m.remove(day);
                            else m.put(day, Math.max(0, Math.min(1440, Integer.parseInt(text.trim()))));
                        } catch (NumberFormatException e) { return; }
                        repo.prefs.edit().putString("goalDays", Goal.format(m, Walls.today())).apply();
                        render();
                    }
                });
            }
        });
        body.addView(edit);
    }

    private View stat(String big, String small) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.addView(Ui.text(a, big, 24, Ui.pInk()));
        TextView s = Ui.text(a, small, 11, Ui.pDim());
        s.setGravity(Gravity.CENTER);
        c.addView(s);
        return c;
    }
}
