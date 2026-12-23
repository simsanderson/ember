package app.ember.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/** Asks the model the person's own OpenRouter key reaches, off the main thread, and hands back plain text. */
final class Brain {
    private Brain() { }

    interface Reply {
        /** text is null when problem says why. Runs on the main thread. */
        void got(String text, String problem);
    }

    static boolean ready(Context c) { return !SmartSort.key(c).isEmpty(); }

    static void ask(final Context c, final SharedPreferences p, final String rules, final String question, final int most, final Reply r) {
        final String key = SmartSort.key(c);
        final String model = p.getString("aiModel", SmartSort.DEFAULT_MODEL);
        final Handler main = new Handler(Looper.getMainLooper());
        if (key.isEmpty()) {
            r.got(null, "Add your OpenRouter key in Settings first");
            return;
        }
        new Thread() {
            @Override public void run() {
                String text = null, problem = null;
                try {
                    text = SmartSort.ask(key, model, rules, question, most);
                } catch (java.io.IOException e) {
                    problem = e.getMessage();
                } catch (Exception e) {
                    problem = "The reply couldn't be read";
                }
                final String t = text, bad = problem;
                main.post(new Runnable() { public void run() { r.got(t, bad); } });
            }
        }.start();
    }

    private static boolean suggesting;

    /** Once an hour, asks which of the apps you use most fit this time of day. Read back with suggested(). */
    static void suggest(final Context c, final AppRepo repo) {
        if (suggesting || !repo.prefs.getBoolean("aiNow", false) || !ready(c)) return;
        long now = System.currentTimeMillis();
        if (now - repo.prefs.getLong("aiNowAt", 0) < 3600000L) return;
        List<String> names = new ArrayList<String>();
        for (AppInfo a : repo.aroundNow(12)) if (!names.contains(a.label) && names.size() < 25) names.add(a.label);
        for (AppInfo a : repo.recent(12)) if (!names.contains(a.label) && names.size() < 25) names.add(a.label);
        if (names.size() < 5) return;
        suggesting = true;
        java.util.Calendar cal = java.util.Calendar.getInstance();
        String when = new java.text.SimpleDateFormat("EEEE HH:mm", java.util.Locale.US).format(cal.getTime());
        ask(c, repo.prefs, Assist.NOW_RULES, "It is " + when + ". Apps: " + Assist.join(names), 300, new Reply() {
            public void got(String text, String problem) {
                suggesting = false;
                repo.prefs.edit().putLong("aiNowAt", System.currentTimeMillis()).apply();
                if (text == null) return;
                List<String> picked = Assist.names(text, 4);
                if (!picked.isEmpty()) repo.prefs.edit().putString("aiNowList", Assist.join(picked)).apply();
            }
        });
    }

    /** The apps the model chose last time, still installed. */
    static List<AppInfo> suggested(AppRepo repo) {
        List<AppInfo> out = new ArrayList<AppInfo>();
        if (!repo.prefs.getBoolean("aiNow", false)) return out;
        for (String n : repo.prefs.getString("aiNowList", "").split(", ")) {
            for (AppInfo a : repo.apps) if (a.label.equalsIgnoreCase(n.trim()) && !out.contains(a)) { out.add(a); break; }
        }
        return out;
    }
}
