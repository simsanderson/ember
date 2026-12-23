package app.ember.launcher;

import android.app.Activity;
import android.widget.Toast;

/** One place for screen time: this week, the goal and how you're doing, and what doesn't count. */
final class TimeHub {
    private TimeHub() { }

    /** today may be null where the per-app list for today isn't available. */
    static void show(final Activity a, final AppRepo repo, final Runnable today) {
        if (!repo.hasUsageAccess()) {
            Toast.makeText(a, "Turn on usage access first (Settings, Home screen)", Toast.LENGTH_LONG).show();
            return;
        }
        Sheet s = new Sheet(a, "Screen time");
        s.item(null, "How you're doing", "Today's allowance and the last six weeks", new Runnable() { public void run() { GoalSheet.show(a, repo); } });
        s.item(null, "This week", "Total, against last week, and the apps that took it", new Runnable() { public void run() { WeekSheet.show(a, repo); } });
        if (today != null) s.item(null, "App by app", "Today and the last 7 days", today);
        s.item(null, "Day by day", "Step back through the days, and tick what counts", new Runnable() { public void run() { DaySheet.show(a, repo); } });
        s.item(null, "Export the history", "Counted minutes per day, to share as a spreadsheet file's text", new Runnable() {
            public void run() {
                java.util.Map<Long, Integer> m = Goal.parse(repo.prefs.getString("goalDays", ""));
                if (m.isEmpty()) { Toast.makeText(a, "Nothing recorded yet", Toast.LENGTH_SHORT).show(); return; }
                android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, Goal.csv(m));
                a.startActivity(android.content.Intent.createChooser(send, "Export screen time"));
            }
        });
        s.item(null, "Daily goal", repo.prefs.getInt("goalMin", 0) > 0 ? "Change it" : "Not set. Set one to see what is left each day", new Runnable() { public void run() { GoalSheet.ask(a, repo); } });
        s.item(null, "Apps that don't count", "Maps, audiobooks, books and the like", new Runnable() { public void run() { GoalSheet.exempt(a, repo); } });
        s.show();
    }
}
