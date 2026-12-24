package app.ember.launcher;

import android.app.Activity;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Apps you installed and haven't opened in a while, with a one-tap way to remove or hide each. */
final class Tidy {
    private Tidy() { }

    static final class Idle {
        AppInfo app;
        long last; // 0 when Android has no record of it being opened
    }

    /** Apps put on the phone by the user, not opened for this many days, and not marked "keep". Needs usage access. */
    static List<Idle> find(AppRepo repo, int days) {
        List<Idle> out = new ArrayList<Idle>();
        if (!repo.hasUsageAccess()) return out;
        long now = System.currentTimeMillis(), cutoff = now - days * 86400000L;
        Map<String, UsageStats> use;
        try {
            UsageStatsManager usm = (UsageStatsManager) repo.ctx.getSystemService(android.content.Context.USAGE_STATS_SERVICE);
            use = usm.queryAndAggregateUsageStats(now - 400L * 86400000L, now);
        } catch (RuntimeException e) {
            return out;
        }
        Set<String> keep = repo.set("tidyKeep");
        for (AppInfo a : repo.visible()) {
            if (a.component == null || a.installed == 0 || a.installed > cutoff || keep.contains(a.key)) continue;
            if (!a.user.equals(android.os.Process.myUserHandle())) continue;
            UsageStats u = use.get(a.component.getPackageName());
            long last = u == null ? 0 : u.getLastTimeUsed();
            if (last > cutoff) continue;
            Idle i = new Idle();
            i.app = a;
            i.last = last;
            out.add(i);
        }
        Collections.sort(out, new Comparator<Idle>() {
            public int compare(Idle x, Idle y) { return Long.compare(x.last, y.last); }
        });
        return out;
    }

    static String ago(long last) {
        if (last <= 0) return "Not opened in over a year";
        long days = (System.currentTimeMillis() - last) / 86400000L;
        return days >= 60 ? "Last opened " + (days / 30) + " months ago" : "Last opened " + days + " days ago";
    }

    static void show(final Activity a, final AppRepo repo, final int days) {
        if (!repo.hasUsageAccess()) {
            Toast.makeText(a, "Allow usage access in Settings first, so Ember can see what you open", Toast.LENGTH_LONG).show();
            return;
        }
        final List<Idle> idle = find(repo, days);
        Sheet s = new Sheet(a, idle.isEmpty() ? "Nothing to tidy" : idle.size() + (idle.size() == 1 ? " app" : " apps") + " not opened in " + days + " days");
        if (idle.isEmpty()) s.header("Every app you installed has been opened lately");
        for (final Idle i : idle) {
            s.item(null, i.app.label, ago(i.last), new Runnable() {
                public void run() { choose(a, repo, i, days); }
            });
        }
        s.show();
    }

    private static void choose(final Activity a, final AppRepo repo, final Idle i, final int days) {
        Sheet s = new Sheet(a, i.app.label);
        s.item(null, "Uninstall", "Android asks you to confirm", new Runnable() {
            public void run() {
                a.startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + i.app.component.getPackageName())));
            }
        });
        s.item(null, "Hide from the drawer", "Still installed, and still found in search if you allow it", new Runnable() {
            public void run() {
                repo.setHidden(i.app.key, true);
                Toast.makeText(a, "Hidden", Toast.LENGTH_SHORT).show();
                show(a, repo, days);
            }
        });
        s.item(null, "Keep it", "Don't suggest it again", new Runnable() {
            public void run() {
                Set<String> keep = repo.set("tidyKeep");
                keep.add(i.app.key);
                StringBuilder joined = new StringBuilder();
                for (String k : keep) joined.append(k).append('\n');
                repo.prefs.edit().putString("tidyKeep", joined.toString()).apply();
                show(a, repo, days);
            }
        });
        s.show();
    }
}
