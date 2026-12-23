package app.ember.launcher;

import android.app.Activity;
import android.content.Intent;
import android.provider.Settings;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Which apps have been pinging you: today, yesterday and the week. */
final class DigestSheet {
    private DigestSheet() { }

    static void show(final Activity a, AppRepo repo) {
        Sheet s = new Sheet(a, "Notifications");
        if (!Dots.allowed(a)) {
            s.item(null, "Turn on notification access", "Ember counts the notifications each app posts. It never reads them", new Runnable() {
                public void run() { a.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
            });
            s.show();
            return;
        }
        final Digest d = Digest.shared(new File(a.getNoBackupFilesDir(), "digest.txt"));
        long today = Walls.today();
        Map<String, Integer> now = d.totals(today, today), before = d.totals(today - 1, today - 1), week = d.totals(today - 6, today);
        Map<String, String> label = new HashMap<String, String>();
        for (AppInfo app : repo.everything()) label.put(app.component.getPackageName(), app.label);
        if (Digest.sum(week) == 0) {
            s.item(null, "Nothing counted yet", "Ember starts counting when the access is on. Check back later today", new Runnable() { public void run() { } });
        } else {
            s.header("Today \u00B7 " + Digest.sum(now));
            if (now.isEmpty()) s.item(null, "Quiet so far", null, new Runnable() { public void run() { } });
            for (Map.Entry<String, Integer> e : Digest.top(now, 6)) line(s, label, e);
            s.header("Yesterday \u00B7 " + Digest.sum(before) + "   Past 7 days \u00B7 " + Digest.sum(week));
            for (Map.Entry<String, Integer> e : Digest.top(week, 3)) line(s, label, e);
        }
        s.item(null, "Clear the counts", null, new Runnable() {
            public void run() { d.clear(); }
        });
        s.show();
    }

    private static void line(Sheet s, Map<String, String> label, Map.Entry<String, Integer> e) {
        String name = label.get(e.getKey());
        if (name == null) name = e.getKey();
        s.item(null, name, e.getValue() + (e.getValue() == 1 ? " notification" : " notifications"), new Runnable() { public void run() { } });
    }
}
