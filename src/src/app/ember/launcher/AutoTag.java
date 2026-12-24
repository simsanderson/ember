package app.ember.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Asks the model for search tags for apps that have none, a batch at a time. */
final class AutoTag {
    private AutoTag() { }

    interface Done {
        /** problem is null when it went well. Runs on the main thread. */
        void done(int tagged, String problem);
    }

    static volatile boolean running;

    static List<AppInfo> untagged(AppRepo repo) {
        List<AppInfo> out = new ArrayList<AppInfo>();
        for (AppInfo a : repo.apps) if (a.component != null && repo.prefs.getString("tags:" + a.key, "").isEmpty()) out.add(a);
        return out;
    }

    /** Tags every app that has none (at most limit of them). */
    static void run(Context c, SharedPreferences prefs, List<AppInfo> todo, int limit, Done cb) {
        if (running) return;
        if (todo.size() > limit) todo = new ArrayList<AppInfo>(todo.subList(0, limit));
        if (todo.isEmpty()) { cb.done(0, null); return; }
        running = true;
        batch(c, prefs, todo, 0, 0, cb);
    }

    private static void batch(final Context c, final SharedPreferences prefs, final List<AppInfo> todo, final int from, final int done, final Done cb) {
        if (from >= todo.size()) {
            running = false;
            cb.done(done, null);
            return;
        }
        final List<AppInfo> part = new ArrayList<AppInfo>(todo.subList(from, Math.min(todo.size(), from + 40)));
        List<String> lines = new ArrayList<String>();
        for (AppInfo a : part) lines.add(a.label + "|" + a.component.getPackageName());
        Brain.ask(c, prefs, Tags.RULES, Tags.question(lines), 4000, new Brain.Reply() {
            public void got(String text, String problem) {
                if (text == null) {
                    running = false;
                    cb.done(done, problem == null ? "It didn't work" : problem);
                    return;
                }
                int saved = 0;
                SharedPreferences.Editor e = prefs.edit();
                for (Map.Entry<Integer, List<String>> t : Tags.read(text, part.size()).entrySet()) {
                    e.putString("tags:" + part.get(t.getKey()).key, Tags.join(t.getValue()));
                    saved++;
                }
                e.putBoolean("aiTagged", true).apply();
                batch(c, prefs, todo, from + 40, done + saved, cb);
            }
        });
    }
}
