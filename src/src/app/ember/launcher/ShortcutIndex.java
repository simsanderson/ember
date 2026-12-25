package app.ember.launcher;

import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What apps offer as shortcuts ("Compose", "New event"), found by the words you type. Read again every few minutes. */
final class ShortcutIndex {
    private ShortcutIndex() { }

    static final class Hit {
        ShortcutInfo info;
        AppInfo app;
        String label;
        int rank;
    }

    private static volatile List<Hit> all = new ArrayList<Hit>();
    private static volatile long at;

    static void stale() { at = 0; }

    private static synchronized void rebuild(AppRepo repo) {
        if (System.currentTimeMillis() - at < 300000L) return;
        List<Hit> out = new ArrayList<Hit>();
        Set<String> seen = new HashSet<String>();
        for (AppInfo a : new ArrayList<AppInfo>(repo.apps)) {
            try {
                LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
                q.setPackage(a.component.getPackageName());
                q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
                List<ShortcutInfo> list = repo.launcher.getShortcuts(q, a.user);
                for (int i = 0; list != null && i < list.size() && i < 8; i++) {
                    ShortcutInfo si = list.get(i);
                    CharSequence label = si.getShortLabel();
                    if (label == null || label.length() == 0 || !si.isEnabled() || !seen.add(a.key + "/" + si.getId())) continue;
                    Hit h = new Hit();
                    h.info = si;
                    h.app = a;
                    h.label = label.toString();
                    out.add(h);
                }
            } catch (RuntimeException ignored) { }
        }
        all = out;
        at = System.currentTimeMillis();
    }

    /** The shortcuts whose names fit what was typed, best first. Slow the first time: call it off the main thread. */
    static List<Hit> find(AppRepo repo, String q, int most) {
        rebuild(repo);
        List<Hit> out = new ArrayList<Hit>();
        for (Hit h : all) {
            int r = Match.rank(h.label, q);
            if (r != Match.NONE && r != Match.TYPO && r != Match.FUZZY) {
                Hit copy = new Hit();
                copy.info = h.info;
                copy.app = h.app;
                copy.label = h.label;
                copy.rank = r;
                out.add(copy);
            }
        }
        Collections.sort(out, new Comparator<Hit>() {
            public int compare(Hit a, Hit b) { return a.rank - b.rank; }
        });
        return out.size() > most ? new ArrayList<Hit>(out.subList(0, most)) : out;
    }
}
