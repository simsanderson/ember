package app.ember.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** The screen-time goal: today's allowance, and the last six weeks against it. */
final class GoalSheet {
    private GoalSheet() { }

    /** A thin bar of how much of the allowance is used, with a tick at the allowance once it is passed. */
    static final class Meter extends View {
        boolean panel; // on a light dialog the track and marker turn dark
        private int used, allowance;
        int w(int c) { return panel ? Ui.wash(c) : c; }
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Meter(Context c) { super(c); }
        void set(int u, int al) { used = u; allowance = al; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float h = Ui.dp(getContext(), 8), y = (getHeight() - h) / 2, w = getWidth(), r = h / 2;
            paint.setColor(w(0x22FFFFFF));
            c.drawRoundRect(0, y, w, y + h, r, r, paint);
            if (allowance <= 0) return;
            boolean over = used > allowance;
            float span = Math.max(used, allowance) * 1.05f;
            paint.setColor(over ? 0xFFE0675A : Ui.ACCENT);
            c.drawRoundRect(0, y, Math.max(h, w * used / span), y + h, r, r, paint);
            if (over) {
                paint.setColor(w(0xFFFFFFFF));
                c.drawRect(w * allowance / span - 1, y - h / 2, w * allowance / span + 1, y + h * 1.5f, paint);
            }
        }
    }

    static void show(final Activity a, final AppRepo repo) {
        if (!repo.hasUsageAccess()) {
            Toast.makeText(a, "Turn on usage access first (Home screen settings)", Toast.LENGTH_LONG).show();
            return;
        }
        final int goal = repo.prefs.getInt("goalMin", 0);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 24), Ui.dp(a, 18), Ui.dp(a, 24), Ui.dp(a, 4));
        LinearLayout goals = new LinearLayout(a);
        goals.addView(pair(a, "This week's goal", goal > 0 ? String.valueOf(goal) : "\u2013", "min/day average"), new LinearLayout.LayoutParams(0, -2, 1));
        final TextView allow = Ui.text(a, "\u2026", 30, Ui.pInk());
        LinearLayout ac = new LinearLayout(a);
        ac.setOrientation(LinearLayout.VERTICAL);
        ac.addView(Ui.text(a, "Daily allowance", 12, Ui.pDim()));
        ac.addView(allow);
        ac.addView(Ui.text(a, "min/day", 12, Ui.pDim()));
        goals.addView(ac, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(goals);
        TextView adj = Ui.text(a, goal > 0 ? "Allowance adjusted for earlier usage this week." : "Set a goal and Ember works out what you can use each day.", 12, Ui.pDim());
        adj.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 14));
        box.addView(adj);

        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "Today", 20, Ui.pInk()), new LinearLayout.LayoutParams(0, -2, 1));
        final TextView chip = Ui.text(a, goal > 0 ? "" : "Set a goal for an allowance", 12, Ui.pInk());
        chip.setPadding(Ui.dp(a, 12), Ui.dp(a, 5), Ui.dp(a, 12), Ui.dp(a, 5));
        chip.setBackground(Ui.round(a, Ui.wash(0x22FFFFFF), 14));
        head.addView(chip);
        box.addView(head);
        final TextView big = Ui.text(a, "\u2026", 44, Ui.pInk());
        box.addView(big);
        box.addView(Ui.text(a, "min counted toward your allowance \u00B7 selected apps excluded", 12, Ui.pDim()));
        final Meter meter = new Meter(a);
        meter.panel = true;
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 22));
        mp.topMargin = Ui.dp(a, 8);
        box.addView(meter, mp);
        final TextView state = Ui.text(a, "", 13, Ui.pInk());
        box.addView(state);

        LinearLayout trend = new LinearLayout(a);
        trend.setPadding(0, Ui.dp(a, 18), 0, 0);
        trend.addView(Ui.text(a, "Your trend", 20, Ui.pInk()), new LinearLayout.LayoutParams(0, -2, 1));
        trend.addView(Ui.text(a, "Last 6 weeks", 12, Ui.pDim()));
        box.addView(trend);
        box.addView(Ui.text(a, "Counted minutes per day", 12, Ui.pDim()));
        final GoalChart chart = new GoalChart(a, goal);
        chart.panel = true;
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, Ui.dp(a, 170));
        cp.topMargin = Ui.dp(a, 8);
        box.addView(chart, cp);
        TextView cap = Ui.text(a, "Bars: each day \u00B7 solid line: that week's average \u00B7 dashed: your goal \u00B7 outlined: today", 11, Ui.pDim());
        cap.setPadding(0, Ui.dp(a, 6), 0, 0);
        box.addView(cap);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        new AlertDialog.Builder(a, Ui.alertTheme()).setView(scroll)
                .setPositiveButton(goal > 0 ? "Change goal" : "Set goal", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) { ask(a, repo); }
                })
                .setNeutralButton("Day by day", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) { DaySheet.show(a, repo); }
                })
                .setNegativeButton("Close", null).show();
        new Thread() {
            @Override public void run() {
                final int[] s = repo.goalStats();
                final java.util.Map<Long, Integer> days = Goal.parse(repo.prefs.getString("goalDays", ""));
                a.runOnUiThread(new Runnable() {
                    public void run() {
                        if (a.isDestroyed()) return;
                        chart.set(s, days);
                        big.setText(String.valueOf(s[0]));
                        allow.setText(goal > 0 ? String.valueOf(s[1]) : "\u2013");
                        meter.set(s[0], goal > 0 ? s[1] : 0);
                        if (goal > 0) {
                            boolean over = s[0] > s[1];
                            chip.setText(over ? "Over your allowance" : "Within your allowance");
                            chip.setTextColor(over ? 0xFFFFB4AB : Ui.pInk());
                            chip.setBackground(Ui.round(a, over ? 0x44E0675A : Ui.wash(0x22FFFFFF), 14));
                            state.setText(over ? (s[0] - s[1]) + " min over today  \u00B7  " + s[1] + " min allowance" : (s[1] - s[0]) + " min left  \u00B7  " + s[1] + " min allowance");
                        }
                    }
                });
            }
        }.start();
    }

    private static View pair(Activity a, String label, String value, String unit) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.addView(Ui.text(a, label, 12, Ui.pDim()));
        c.addView(Ui.text(a, value, 30, Ui.pInk()));
        c.addView(Ui.text(a, unit, 12, Ui.pDim()));
        return c;
    }

    /** Asks for the daily goal, with a suggestion from what you really use. */
    static void ask(final Activity a, final AppRepo repo) {
        int now = repo.prefs.getInt("goalMin", 0);
        if (now == 0) {
            int[] s = repo.goalStats();
            int sum = 0, n = 0;
            for (int i = 2; i < 8; i++) if (s[i] > 0) { sum += s[i]; n++; }
            now = n == 0 ? 120 : Goal.suggest(sum / n);
        }
        Picker.ask(a, "Daily goal in minutes (0 turns it off)", String.valueOf(now), new Picker.Text() {
            public void entered(String text) {
                int m;
                try { m = Math.max(0, Math.min(1440, Integer.parseInt(text.trim()))); } catch (NumberFormatException e) { return; }
                repo.prefs.edit().putInt("goalMin", m).apply();
                SettingsActivity.restored = true;
                show(a, repo);
            }
        });
    }

    static void exempt(final Activity a, final AppRepo repo) {
        repo.load();
        Picker.show(a, "Apps that don't count (maps, audiobooks, books\u2026)", repo.everything(),
                new ArrayList<String>(repo.set("goalExempt")), Integer.MAX_VALUE, new Picker.Done() {
            public void picked(List<String> keys) {
                StringBuilder b = new StringBuilder();
                for (String k : keys) b.append(k).append('\n');
                repo.prefs.edit().putString("goalExempt", b.toString()).apply();
                SettingsActivity.restored = true;
            }
        });
    }
}
