package app.ember.launcher;

import android.app.Activity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The last seven days of screen time: the total, how it compares, and the apps that took it. */
final class WeekSheet {
    private WeekSheet() { }

    static void show(Activity a, AppRepo repo) {
        long now = System.currentTimeMillis(), week = 7L * 86400000L;
        final Map<String, Long> cur = repo.screenTime(now - week, now), prev = repo.screenTime(now - 2 * week, now - week);
        long total = 0, before = 0;
        for (long v : cur.values()) total += v;
        for (long v : prev.values()) before += v;
        List<AppInfo> list = new ArrayList<AppInfo>();
        Set<String> seen = new HashSet<String>();
        for (AppInfo app : repo.everything()) {
            String pkg = app.component.getPackageName();
            Long t = cur.get(pkg);
            if (seen.add(pkg) && t != null && t >= 60000) list.add(app);
        }
        Collections.sort(list, new Comparator<AppInfo>() {
            public int compare(AppInfo x, AppInfo y) { return Long.compare(cur.get(y.component.getPackageName()), cur.get(x.component.getPackageName())); }
        });
        Sheet s = new Sheet(a, "Your week");
        String change = Weekly.change(total, before);
        s.item(null, Weekly.span(total) + " on your phone", change.isEmpty() ? "The last seven days" : change.substring(0, 1).toUpperCase() + change.substring(1), new Runnable() { public void run() { } });
        int goal = a.getSharedPreferences("ember", 0).getInt("goalMin", 0);
        if (goal > 0 && total > 0) { // the week's daily average against the goal
            int avg = (int) (total / 60000 / 7);
            int next = Goal.suggest(avg);
            s.item(null, avg <= goal ? "Goal met" : "Over the goal", Goal.span(avg) + " a day against " + Goal.span(goal)
                    + (avg > goal && next > 0 ? ". Try " + Goal.span(next) + " next week" : ""), new Runnable() { public void run() { } });
        }
        for (int i = 0; i < Math.min(5, list.size()); i++) {
            AppInfo app = list.get(i);
            s.item(null, app.label, Weekly.span(cur.get(app.component.getPackageName())), new Runnable() { public void run() { } });
        }
        s.show();
    }
}
