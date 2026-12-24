package app.ember.launcher;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.MediaStore;
import android.content.SharedPreferences;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.widget.Toast;
import android.view.View;
import android.graphics.Rect;
import android.app.ActivityOptions;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Installed apps, pins, hidden apps and the launch history. All stays on the phone. */
final class AppRepo {
    final Context ctx;
    final SharedPreferences prefs;
    final LauncherApps launcher;
    private final UserManager users;
    volatile List<AppInfo> apps = new ArrayList<AppInfo>();
    volatile Map<String, Double> lastScores = new HashMap<String, Double>();
    private Map<String, AppInfo> byKey = new HashMap<String, AppInfo>();

    AppRepo(Context c) {
        ctx = c;
        prefs = c.getSharedPreferences("ember", Context.MODE_PRIVATE);
        launcher = (LauncherApps) c.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        users = (UserManager) c.getSystemService(Context.USER_SERVICE);
    }

    /** Slow; call off the main thread. */
    void load() {
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        int size = Ui.dp(ctx, 72);
        Icons.kind = prefs.getInt("iconShape", 0);
        IconStyle style = new IconStyle(ctx, prefs.getString("iconPack", ""), prefs.getBoolean("monoIcons", false));
        style.ember = prefs.getBoolean("emberIcons", false);
        style.tile = prefs.getBoolean("packTile", true);
        style.clip = prefs.getBoolean("packClip", false);
        // Each app's icon is built on its own, so a few threads share the work and home fills in sooner.
        final List<LauncherActivityInfo> infos = new ArrayList<LauncherActivityInfo>();
        for (UserHandle u : users.getUserProfiles()) {
            for (LauncherActivityInfo i : launcher.getActivityList(null, u)) {
                if (!i.getComponentName().getPackageName().equals(ctx.getPackageName())) infos.add(i);
            }
        }
        final AppInfo[] built = new AppInfo[infos.size()];
        final IconStyle look = style;
        final int px = size;
        final java.util.concurrent.atomic.AtomicInteger next = new java.util.concurrent.atomic.AtomicInteger();
        Thread[] crew = new Thread[Math.min(4, Math.max(1, infos.size()))];
        for (int t = 0; t < crew.length; t++) {
            crew[t] = new Thread() {
                @Override public void run() {
                    for (int n; (n = next.getAndIncrement()) < built.length; ) {
                        try { built[n] = make(infos.get(n), look, px); } catch (RuntimeException skipped) { /* one odd app shouldn't empty home */ }
                    }
                }
            };
            crew[t].start();
        }
        for (Thread t : crew) {
            try { t.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        for (AppInfo a : built) {
            if (a == null) continue;
            list.add(a);
            map.put(a.key, a);
        }
        final Collator col = Collator.getInstance();
        Collections.sort(list, new Comparator<AppInfo>() {
            public int compare(AppInfo a, AppInfo b) { return col.compare(a.label, b.label); }
        });
        synchronized (this) { apps = list; byKey = map; }
    }

    private AppInfo make(LauncherActivityInfo i, IconStyle style, int size) {
        UserHandle u = i.getUser();
        AppInfo a = new AppInfo();
        a.component = i.getComponentName();
        a.user = u;
        a.label = String.valueOf(i.getLabel());
        a.key = a.component.flattenToShortString() + "#" + users.getSerialNumberForUser(u);
        android.graphics.drawable.Drawable own = i.getIcon(0), picked = style.pick(i.getComponentName(), own);
        a.icon = picked != own ? style.shape(picked, size, true) : style.mimic(own, size);
        if (!u.equals(Process.myUserHandle())) a.label = a.label + " (work)";
        android.graphics.Bitmap mine = Custom.icon(prefs, a.key);
        if (mine != null) a.icon = mine;
        String renamed = Custom.label(prefs, a.key);
        if (renamed != null) a.label = renamed;
        a.color = Icons.glow(a.icon);
        android.content.pm.ApplicationInfo ai = i.getApplicationInfo();
        a.category = ai.category;
        a.installed = (ai.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 ? 0 : i.getFirstInstallTime();
        return a;
    }

    AppInfo get(String key) {
        if (key.startsWith("folder:")) return folderEntry(key.substring(7));
        synchronized (this) { return byKey.get(key); }
    }

    /** A folder as an icon: up to four of its apps on a frosted tile. Null if it is empty. */
    AppInfo folderEntry(String id) {
        List<AppInfo> list = folderApps(id);
        if (list == null || list.isEmpty()) return null;
        AppInfo f = new AppInfo();
        f.key = "folder:" + id;
        f.label = folderName(id);
        f.component = new android.content.ComponentName(ctx.getPackageName(), "folder");
        f.user = Process.myUserHandle();
        f.inside = list;
        f.color = list.get(0).color;
        int size = Ui.dp(ctx, 72), pad = size / 8, gap = size / 20, each = (size - 2 * pad - gap) / 2;
        f.icon = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(f.icon);
        c.clipPath(Icons.squircle(size));
        c.drawColor(0xB3E8E6F0);
        for (int i = 0; i < Math.min(4, list.size()); i++) {
            int x = pad + (i % 2) * (each + gap), y = pad + (i / 2) * (each + gap);
            c.drawBitmap(list.get(i).icon, null, new Rect(x, y, x + each, y + each), Icons.BITMAP);
        }
        return f;
    }

    /** Apps and folders the user put on home, in their order. Keys like the dock's. */
    List<String> homePins() {
        String saved = prefs.getString("homePins", null);
        List<String> out = new ArrayList<String>();
        if (saved != null) {
            for (String k : saved.split("\n")) if (!k.isEmpty()) out.add(k);
        } else { // 2.1 kept folders only
            for (String id : prefs.getString("homeFolders", "").split("\n")) if (!id.isEmpty()) out.add("folder:" + id);
        }
        return out;
    }

    void setHomePins(List<String> keys) {
        StringBuilder all = new StringBuilder();
        for (String k : keys) all.append(k).append('\n');
        prefs.edit().putString("homePins", all.toString()).apply();
    }

    boolean hasUsageAccess() {
        AppOpsManager ops = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(),
                ctx.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    /** Lets home ask "are you sure?" before chosen apps. */
    interface Guard { boolean holds(AppInfo a, Runnable proceed); }
    Guard guard;
    Gate gate;

    /** Asks for the phone's own lock before a private app opens. Returns true when it took over. */
    interface Gate { boolean locked(AppInfo a, Runnable proceed); }

    /** Apps that focus mode is hiding right now. */
    Set<String> focused() { return focusOn() ? set("focusApps") : new HashSet<String>(); }

    /** Whether focus mode is running now, by its switch or its schedule. */
    boolean focusOn() {
        int when = prefs.getInt("focusWhen", 0); // 0 off, 1 on, then the widget schedules
        Calendar now = Calendar.getInstance();
        return when == 1 || when > 1 && Schedule.shows(when - 1, now.get(Calendar.DAY_OF_WEEK), now.get(Calendar.HOUR_OF_DAY));
    }

    /** Apps you usually open around this time of day, from the last two weeks. */
    private volatile List<AppInfo> aroundCache;
    private volatile long aroundAt;
    private volatile int aroundHour = -1;

    List<AppInfo> aroundNow(int n) {
        List<AppInfo> out = new ArrayList<AppInfo>();
        if (!hasUsageAccess()) return out;
        long now = System.currentTimeMillis();
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (aroundCache != null && hour == aroundHour && now - aroundAt < 600000L) { // two weeks of events is slow to read: once in ten minutes
            return aroundCache.size() > n ? new ArrayList<AppInfo>(aroundCache.subList(0, n)) : aroundCache;
        }
        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents ev = usm.queryEvents(now - 14L * 86400000L, now);
            UsageEvents.Event e = new UsageEvents.Event();
            final java.util.Map<String, Integer> count = new java.util.HashMap<String, Integer>();
            Calendar c = Calendar.getInstance();
            while (ev != null && ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() != UsageEvents.Event.ACTIVITY_RESUMED) continue;
                c.setTimeInMillis(e.getTimeStamp());
                int gap = Math.abs(c.get(Calendar.HOUR_OF_DAY) - hour);
                if (Math.min(gap, 24 - gap) > 1) continue;
                Integer old = count.get(e.getPackageName());
                count.put(e.getPackageName(), old == null ? 1 : old + 1);
            }
            for (AppInfo a : visible()) {
                Integer k = count.get(a.component.getPackageName());
                if (k != null && k >= 3 && !a.component.getPackageName().equals(ctx.getPackageName())) out.add(a);
            }
            Collections.sort(out, new Comparator<AppInfo>() {
                public int compare(AppInfo x, AppInfo y) { return count.get(y.component.getPackageName()) - count.get(x.component.getPackageName()); }
            });
        } catch (RuntimeException ignored) { }
        aroundCache = out;
        aroundAt = now;
        aroundHour = hour;
        return out.size() > n ? new ArrayList<AppInfo>(out.subList(0, n)) : out;
    }

    /** A newline-separated list of app keys kept in settings. */
    Set<String> set(String pref) {
        Set<String> out = new HashSet<String>(Arrays.asList(prefs.getString(pref, "").split("\n")));
        out.remove("");
        return out;
    }

    /** Tags in use and how many visible apps carry each, in alphabetical order. */
    java.util.Map<String, Integer> tagCounts() {
        java.util.Map<String, Integer> out = new java.util.TreeMap<String, Integer>();
        for (AppInfo a : visible()) {
            for (String t : Tags.parse(prefs.getString("tags:" + a.key, ""))) {
                Integer n = out.get(t);
                out.put(t, n == null ? 1 : n + 1);
            }
        }
        return out;
    }

    /** The visible apps that carry this tag. */
    List<AppInfo> tagged(String tag) {
        List<AppInfo> out = new ArrayList<AppInfo>();
        for (AppInfo a : visible()) if (Tags.parse(prefs.getString("tags:" + a.key, "")).contains(tag)) out.add(a);
        return out;
    }

    List<AppInfo> visible() {
        Set<String> away = focused(), secret = set("privateApps");
        List<AppInfo> out = new ArrayList<AppInfo>();
        for (AppInfo a : apps) if (!away.contains(a.key) && !secret.contains(a.key)) out.add(a);
        return out;
    }

    /** What search may look through. Private apps only turn up once enough letters are typed to mean them. */
    List<AppInfo> searchable(boolean withPrivate) {
        if (!withPrivate) return visible();
        Set<String> away = focused();
        List<AppInfo> out = new ArrayList<AppInfo>();
        for (AppInfo a : apps) if (!away.contains(a.key)) out.add(a);
        return out;
    }

    /** Minutes this app has been on screen since midnight, or 0 if Android can't say. */
    int minutesToday(AppInfo a) {
        if (!hasUsageAccess()) return 0;
        try {
            Calendar day = Calendar.getInstance();
            day.set(Calendar.HOUR_OF_DAY, 0);
            day.set(Calendar.MINUTE, 0);
            day.set(Calendar.SECOND, 0);
            day.set(Calendar.MILLISECOND, 0);
            long now = System.currentTimeMillis(), since = -1, total = 0;
            String pkg = a.component.getPackageName();
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents ev = usm.queryEvents(day.getTimeInMillis(), now);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev != null && ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (!pkg.equals(e.getPackageName())) continue;
                if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) since = e.getTimeStamp();
                else if (e.getEventType() == UsageEvents.Event.ACTIVITY_PAUSED && since >= 0) {
                    total += e.getTimeStamp() - since;
                    since = -1;
                }
            }
            return (int) (total / 60000);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Resumes of this app's screens since midnight, a fair count of the times it was opened. */
    int opensToday(AppInfo a) {
        if (!hasUsageAccess()) return 0;
        try {
            Calendar day = Calendar.getInstance();
            day.set(Calendar.HOUR_OF_DAY, 0);
            day.set(Calendar.MINUTE, 0);
            day.set(Calendar.SECOND, 0);
            day.set(Calendar.MILLISECOND, 0);
            String pkg = a.component.getPackageName();
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            UsageEvents ev = usm.queryEvents(day.getTimeInMillis(), System.currentTimeMillis());
            UsageEvents.Event e = new UsageEvents.Event();
            int n = 0;
            while (ev != null && ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (pkg.equals(e.getPackageName()) && e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) n++;
            }
            return n;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Apps you installed that haven't been opened for this many days: {AppInfo, last opened time or 0}, longest unused first. */
    List<Object[]> unused(int days) {
        List<Object[]> out = new ArrayList<Object[]>();
        if (!hasUsageAccess()) return out;
        try {
            long now = System.currentTimeMillis(), cut = now - days * 86400000L;
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            java.util.Map<String, android.app.usage.UsageStats> stats = usm.queryAndAggregateUsageStats(now - 365L * 86400000L, now);
            java.util.Set<String> seen = new java.util.HashSet<String>();
            for (AppInfo a : apps) {
                String pkg = a.component.getPackageName();
                if (!seen.add(pkg) || pkg.equals(ctx.getPackageName())) continue;
                try {
                    android.content.pm.PackageInfo info = ctx.getPackageManager().getPackageInfo(pkg, 0);
                    int f = info.applicationInfo.flags;
                    if ((f & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 && (f & android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0) continue;
                    if (info.firstInstallTime > cut) continue;
                } catch (android.content.pm.PackageManager.NameNotFoundException gone) {
                    continue;
                }
                android.app.usage.UsageStats u = stats.get(pkg);
                long last = u == null ? 0 : u.getLastTimeUsed();
                if (last < cut) out.add(new Object[] {a, last});
            }
            java.util.Collections.sort(out, new java.util.Comparator<Object[]>() {
                public int compare(Object[] x, Object[] y) { return Long.compare((Long) x[1], (Long) y[1]); }
            });
        } catch (RuntimeException ignored) { }
        return out;
    }

    List<AppInfo> everything() { return new ArrayList<AppInfo>(apps); }

    /** Time in the foreground per package since a moment, or an empty map without usage access. */
    java.util.Map<String, Long> screenTime(long since) { return screenTime(since, System.currentTimeMillis()); }

    java.util.Map<String, Long> screenTime(long since, long until) {
        java.util.Map<String, Long> out = new java.util.HashMap<String, Long>();
        if (!hasUsageAccess()) return out;
        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            for (java.util.Map.Entry<String, android.app.usage.UsageStats> e : usm.queryAndAggregateUsageStats(since, until).entrySet()) {
                out.put(e.getKey(), e.getValue().getTotalTimeInForeground());
            }
        } catch (RuntimeException ignored) { }
        return out;
    }

    /** Minutes of screen time between two moments, leaving out Ember itself and the apps you said don't count. */
    int countedMin(long from, long to) {
        Set<String> skip = new HashSet<String>();
        Set<String> keys = set("goalExempt");
        for (AppInfo a : apps) if (keys.contains(a.key)) skip.add(a.component.getPackageName());
        skip.add(ctx.getPackageName());
        long total = 0;
        for (java.util.Map.Entry<String, Long> e : screenTime(from, to).entrySet()) if (!skip.contains(e.getKey())) total += e.getValue();
        return (int) (total / 60000);
    }

    long dayStart(int daysAgo) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return c.getTimeInMillis();
    }

    /** {used today, today's allowance, then the daily average for each of the last six weeks, oldest first (-1 for no record)}. Slow: not for the main thread. */
    int[] goalStats() {
        long today = Walls.today(), now = System.currentTimeMillis();
        java.util.Map<Long, Integer> rec = Goal.parse(prefs.getString("goalDays", ""));
        for (int d = 7; d >= 1; d--) { // the system only keeps about a week of days, so Ember keeps its own record
            if (rec.containsKey(today - d)) continue;
            int v = countedMin(dayStart(d), dayStart(d - 1));
            if (v > 0) rec.put(today - d, v);
        }
        int used = countedMin(dayStart(0), now);
        rec.put(today, used);
        prefs.edit().putString("goalDays", Goal.format(rec, today)).apply();
        int idx = Goal.weekDay(today), before = 0;
        for (int d = 1; d <= idx; d++) before += rec.containsKey(today - d) ? rec.get(today - d) : 0;
        int[] out = new int[8];
        out[0] = used;
        out[1] = Goal.allowance(prefs.getInt("goalMin", 0), before, idx);
        for (int w = 0; w < 6; w++) {
            long start = today - idx - 7L * (5 - w);
            out[2 + w] = Goal.average(rec, start, Math.min(start + 6, today));
        }
        return out;
    }

    /** The daily limit chosen for this app, in minutes, or 0 for none. */
    int limit(AppInfo a) { return prefs.getInt("limit:" + a.key, 0); }

    boolean overLimit(AppInfo a) { return limit(a) > 0 && minutesToday(a) >= limit(a); }

    void launch(final AppInfo a, final View from) {
        if (gate != null && prefs.getBoolean("lockPrivate", false) && set("privateApps").contains(a.key) && gate.locked(a, new Runnable() {
            public void run() { start(a, from); }
        })) return;
        if (guard != null && (set("pauseApps").contains(a.key) || overLimit(a)) && guard.holds(a, new Runnable() {
            public void run() { start(a, from); }
        })) return;
        start(a, from);
    }

    /** Whether the pause or the daily limit is holding this app, which then runs proceed if the user goes ahead. */
    boolean held(final AppInfo a, Runnable proceed) {
        return guard != null && (set("pauseApps").contains(a.key) || overLimit(a)) && guard.holds(a, proceed);
    }

    void start(AppInfo a, View from) {
        try {
            Rect r = new Rect();
            android.os.Bundle opts = null;
            if (from != null) {
                from.getGlobalVisibleRect(r);
                opts = ActivityOptions.makeScaleUpAnimation(from, 0, 0, from.getWidth(), from.getHeight()).toBundle();
            }
            launcher.startMainActivity(a.component, a.user, r, opts);
            record(a.key);
        } catch (RuntimeException e) {
            Toast.makeText(ctx, "Couldn't open " + a.label, Toast.LENGTH_SHORT).show();
        }
    }

    // History: "time,hour,key" lines, newest last, capped.
    private void record(String key) {
        recentAt = 0; // what was opened last has changed
        prefs.edit().putString("recentApps", Recent.add(prefs.getString("recentApps", ""), key, 8)).apply();
        long now = System.currentTimeMillis();
        List<String> lines = new ArrayList<String>(Arrays.asList(prefs.getString("history", "").split("\n")));
        lines.remove("");
        lines.add(now + "," + Calendar.getInstance().get(Calendar.HOUR_OF_DAY) + "," + key);
        while (lines.size() > 600) lines.remove(0);
        StringBuilder sb = new StringBuilder();
        for (String l : lines) sb.append(l).append('\n');
        prefs.edit().putString("history", sb.toString()).apply();
    }

    /** What Android saw: each app opened, and its faded time on screen. Read in one pass. */
    private static final class Usage {
        final List<Ranker.Event> opens = new ArrayList<Ranker.Event>();
        final Map<String, Double> millis = new HashMap<String, Double>();
    }

    private Usage usage() {
        Usage out = new Usage();
        if (!hasUsageAccess()) return out;
        Map<String, String> pkgKey = new HashMap<String, String>();
        for (AppInfo a : apps) {
            if (a.user.equals(Process.myUserHandle())) pkgKey.put(a.component.getPackageName(), a.key);
        }
        long now = System.currentTimeMillis();
        double life = halfLife();
        UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
        // Individual events: Android's ready-made totals come in whole weeks or months.
        UsageEvents ev = usm.queryEvents(now - 10 * Ranker.DAY, now);
        UsageEvents.Event e = new UsageEvents.Event();
        Calendar cal = Calendar.getInstance();
        Map<String, Long> since = new HashMap<String, Long>();
        String last = null;
        while (ev != null && ev.hasNextEvent()) {
            ev.getNextEvent(e);
            String pkg = e.getPackageName();
            if (e.getEventType() == UsageEvents.Event.ACTIVITY_PAUSED) {
                Long from = since.remove(pkg);
                String key = pkgKey.get(pkg);
                if (from == null || key == null || e.getTimeStamp() <= from) continue;
                Double old = out.millis.get(key);
                out.millis.put(key, (old == null ? 0 : old) + (e.getTimeStamp() - from) * Ranker.fade(e.getTimeStamp(), now, life));
            } else if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                since.put(pkg, e.getTimeStamp());
                if (pkg.equals(last)) continue; // moving between screens of one app is one use
                last = pkg;
                String key = pkgKey.get(pkg);
                if (key == null) continue;
                cal.setTimeInMillis(e.getTimeStamp());
                out.opens.add(new Ranker.Event(key, e.getTimeStamp(), cal.get(Calendar.HOUR_OF_DAY)));
            }
        }
        return out;
    }

    /** Opens made from Ember, for when Android's record isn't available. */
    private List<Ranker.Event> history() {
        List<Ranker.Event> out = new ArrayList<Ranker.Event>();
        for (String line : prefs.getString("history", "").split("\n")) {
            String[] f = line.split(",", 3);
            if (f.length == 3) out.add(new Ranker.Event(f[2], Long.parseLong(f[0]), Integer.parseInt(f[1])));
        }
        return out;
    }

    private List<Ranker.Event> events() {
        List<Ranker.Event> system = usage().opens;
        return system.isEmpty() ? history() : system;
    }

    /** The last apps opened, newest first. */
    private volatile List<AppInfo> recentCache;
    private volatile long recentAt;

    /** Forgets what is remembered about recent and usual apps, so the next look reads the history again. */
    void forgetRecent() { recentAt = 0; aroundAt = 0; }

    /** Reading the usage history is slow, so the answer is kept for a minute. MainActivity fills it in the background. */
    List<AppInfo> recent(int n) {
        long now = System.currentTimeMillis();
        List<AppInfo> kept = recentCache;
        if (kept == null || now - recentAt > 60000L) {
            kept = latest(8);
            recentCache = kept;
            recentAt = now;
        }
        return kept.size() > n ? new ArrayList<AppInfo>(kept.subList(0, n)) : new ArrayList<AppInfo>(kept);
    }

    private List<AppInfo> latest(int n) {
        List<Ranker.Event> all = events();
        Collections.sort(all, new Comparator<Ranker.Event>() {
            public int compare(Ranker.Event a, Ranker.Event b) { return Long.compare(b.time, a.time); }
        });
        List<AppInfo> out = new ArrayList<AppInfo>();
        Set<String> away = focused();
        away.addAll(set("privateApps"));
        for (Ranker.Event e : all) {
            AppInfo a = get(e.key);
            if (a == null || out.contains(a) || away.contains(e.key)) continue;
            out.add(a);
            if (out.size() == n) break;
        }
        return out;
    }

    /** How much each app is used right now: recent opens, time of day and screen time. */
    Map<String, Double> scores() {
        Usage u = usage();
        Map<String, Double> opens = Ranker.score(u.opens.isEmpty() ? history() : u.opens, System.currentTimeMillis(),
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY), halfLife());
        lastScores = Ranker.blend(opens, u.millis);
        return lastScores;
    }

    /** How quickly old use stops counting, from the "Most used looks at" setting. */
    private double halfLife() {
        int days = prefs.getInt("rankDays", 3);
        return days <= 1 ? 1 / 3.0 : days <= 3 ? 1 : 5;
    }

    /** The apps for the cluster with their scores, best first, skipping docked and hidden ones.
     *  Only apps with real use appear: an unranked app is never passed off as a favourite. */
    List<AppInfo> suggestions(int n, List<Double> scoresOut) {
        Map<String, Double> scores = scores();
        Set<String> skip = hidden();
        skip.addAll(dock());
        skip.addAll(homePins());
        skip.addAll(focused());
        List<AppInfo> out = new ArrayList<AppInfo>();
        for (String k : Ranker.top(scores, scores.size())) {
            AppInfo a = get(k);
            if (a == null || skip.contains(k) || out.size() >= n) continue;
            out.add(a);
            scoresOut.add(scores.get(k));
        }
        return out;
    }

    // Folders have a fixed id (the built-in name, or what the user typed) and an optional new name.

    private String guess(AppInfo a) {
        String f = Folders.of(a.component.getPackageName(), a.label, a.category);
        // Unrecognised apps that came with the phone are almost always utilities.
        if (f.equals("Other") && a.installed == 0) f = "Utilities";
        return prefs.getStringSet("gone", new HashSet<String>()).contains(f) ? "Other" : f;
    }

    String folderOf(AppInfo a) {
        String chosen = prefs.getString("folder:" + a.key, null);
        return chosen != null ? chosen : auto(a);
    }

    /** Where it goes when you haven't moved it yourself: the model's choice, else the keyword guess. */
    private String auto(AppInfo a) {
        String ai = prefs.getString("ai:" + a.key, null);
        return ai != null ? ai : guess(a);
    }

    boolean sorted(AppInfo a) { return prefs.contains("folder:" + a.key) || prefs.contains("ai:" + a.key); }

    /** Folders the model has used, by the names shown. */
    List<String> aiFolderNames() {
        List<String> out = new ArrayList<String>();
        for (AppInfo a : apps) {
            String f = prefs.getString("ai:" + a.key, null);
            if (f != null && !out.contains(folderName(f))) out.add(folderName(f));
        }
        return out;
    }

    void applySort(List<AppInfo> asked, Map<Integer, String> found, boolean everything) {
        List<String> known = allFolders();
        android.content.SharedPreferences.Editor e = prefs.edit();
        if (everything) forget(e);
        for (Map.Entry<Integer, String> answer : found.entrySet()) {
            String name = answer.getValue(), id = name.equalsIgnoreCase("New") ? "Other" : name;
            for (String k : known) if (folderName(k).equalsIgnoreCase(name)) { id = k; break; }
            if (!known.contains(id)) known.add(id);
            e.putString("ai:" + asked.get(answer.getKey()).key, id);
        }
        e.putBoolean("aiSorted", true).apply();
    }

    /** Back to the built-in sorting. Apps you moved yourself stay put. */
    void forgetSort() {
        android.content.SharedPreferences.Editor e = prefs.edit();
        forget(e);
        e.remove("aiSorted").apply();
    }

    private void forget(android.content.SharedPreferences.Editor e) {
        for (String k : prefs.getAll().keySet()) if (k.startsWith("ai:")) e.remove(k);
    }

    /** One folder's apps, most used first, even if it is too small to get its own tile. */
    List<AppInfo> folderApps(String id) {
        if (id.equals("New")) {
            List<AppInfo> fresh = folders(lastScores).get(id);
            return fresh == null ? new ArrayList<AppInfo>() : fresh;
        }
        List<AppInfo> out = new ArrayList<AppInfo>();
        for (AppInfo a : visible()) if (folderOf(a).equals(id)) out.add(a);
        Collections.sort(out, new Comparator<AppInfo>() {
            public int compare(AppInfo a, AppInfo b) { return Double.compare(of(lastScores, b), of(lastScores, a)); }
        });
        return out;
    }

    String folderName(String id) { return prefs.getString("rename:" + id, id); }

    void renameFolder(String id, String name) { prefs.edit().putString("rename:" + id, name).apply(); }

    void setFolder(AppInfo a, String folder) {
        if (folder == null) prefs.edit().remove("folder:" + a.key).apply();
        else prefs.edit().putString("folder:" + a.key, folder).apply();
    }

    List<String> customFolders() {
        List<String> out = new ArrayList<String>();
        for (String s : prefs.getString("customFolders", "").split("\n")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    /** Every folder a user can move an app to. */
    List<String> allFolders() {
        List<String> out = customFolders();
        Set<String> gone = prefs.getStringSet("gone", new HashSet<String>());
        for (String f : Folders.NAMES) if (!gone.contains(f) && !out.contains(f)) out.add(f);
        for (AppInfo a : apps) {
            String f = prefs.getString("ai:" + a.key, null);
            if (f != null && !out.contains(f)) out.add(f);
        }
        return out;
    }

    /** Returns the id for a folder of this name, creating it if it is new. */
    String createFolder(String name) {
        for (String id : allFolders()) if (folderName(id).equalsIgnoreCase(name)) return id;
        Set<String> gone = new HashSet<String>(prefs.getStringSet("gone", new HashSet<String>()));
        String id = name;
        gone.remove(id);
        List<String> mine = customFolders();
        mine.add(id);
        prefs.edit().putString("customFolders", join(mine)).putStringSet("gone", gone).remove("rename:" + id).apply();
        return id;
    }

    /** Makes the folder hold exactly these apps. */
    void setFolderApps(String id, List<String> keys) {
        for (AppInfo a : apps) {
            boolean in = folderOf(a).equals(id);
            if (keys.contains(a.key)) {
                if (!in) setFolder(a, id);
            } else if (in) {
                setFolder(a, auto(a).equals(id) ? "Other" : null);
            }
        }
        // A built-in folder that has been hand-picked keeps even a single app.
        if (!customFolders().contains(id)) prefs.edit().putBoolean("kept:" + id, true).apply();
    }

    void deleteFolder(String id) {
        Set<String> gone = new HashSet<String>(prefs.getStringSet("gone", new HashSet<String>()));
        List<String> mine = customFolders();
        if (!mine.remove(id)) gone.add(id);
        prefs.edit().putString("customFolders", join(mine)).putStringSet("gone", gone)
                .remove("rename:" + id).remove("kept:" + id).apply();
        for (AppInfo a : apps) {
            if (id.equals(prefs.getString("folder:" + a.key, null))) setFolder(a, null);
            if (id.equals(prefs.getString("ai:" + a.key, null))) prefs.edit().remove("ai:" + a.key).apply();
        }
    }

    private static String join(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String s : l) sb.append(s).append('\n');
        return sb.toString();
    }

    /** Folder id to apps. "New" first, then A to Z (or busiest first), with "Other" last. */
    Map<String, List<AppInfo>> folders(final Map<String, Double> scores) {
        Map<String, List<AppInfo>> by = new HashMap<String, List<AppInfo>>();
        final List<String> mine = customFolders();
        for (String f : mine) by.put(f, new ArrayList<AppInfo>());
        List<AppInfo> fresh = new ArrayList<AppInfo>();
        for (AppInfo a : visible()) {
            String f = folderOf(a);
            if (!by.containsKey(f)) by.put(f, new ArrayList<AppInfo>());
            by.get(f).add(a);
            if (System.currentTimeMillis() - a.installed < 7 * Ranker.DAY) fresh.add(a);
        }
        // A guessed folder holding one app isn't worth a tile.
        for (String f : new ArrayList<String>(by.keySet())) {
            List<AppInfo> l = by.get(f);
            if (l.size() == 1 && !f.equals("Other") && !mine.contains(f) && !prefs.getBoolean("kept:" + f, false)
                    && !sorted(l.get(0))) {
                if (!by.containsKey("Other")) by.put("Other", new ArrayList<AppInfo>());
                by.get("Other").add(l.get(0));
                by.remove(f);
            }
        }
        final Map<String, Double> weight = new HashMap<String, Double>();
        for (Map.Entry<String, List<AppInfo>> e : by.entrySet()) {
            Collections.sort(e.getValue(), new Comparator<AppInfo>() {
                public int compare(AppInfo a, AppInfo b) { return a.label.compareToIgnoreCase(b.label); } // A to Z inside a folder
            });
            double w = 0;
            for (AppInfo a : e.getValue()) w += of(scores, a);
            weight.put(e.getKey(), e.getKey().equals("Other") ? -1 : mine.contains(e.getKey()) ? 1e9 + w : w);
        }
        Map<String, List<AppInfo>> out = new java.util.LinkedHashMap<String, List<AppInfo>>();
        if (!fresh.isEmpty()) out.put("New", fresh);
        final boolean byUse = prefs.getInt("folderOrder", 0) == 1;
        final Set<String> pinned = pinnedFolders();
        List<String> names = new ArrayList<String>(by.keySet());
        Collections.sort(names, new Comparator<String>() {
            public int compare(String a, String b) {
                if (pinned.contains(a) != pinned.contains(b)) return pinned.contains(a) ? -1 : 1; // pinned folders lead
                if (a.equals("Other") != b.equals("Other")) return a.equals("Other") ? 1 : -1; // Other goes last
                if (byUse) {
                    boolean ma = mine.contains(a), mb = mine.contains(b);
                    if (ma != mb) return ma ? -1 : 1; // your own folders first
                    int c = Double.compare(weight.get(b), weight.get(a));
                    if (c != 0) return c;
                }
                return a.compareToIgnoreCase(b);
            }
        });
        for (String f : names) out.put(f, by.get(f));
        return out;
    }

    /** The apps opened from Ember most recently, newest first. */
    List<AppInfo> recentApps() {
        List<AppInfo> out = new ArrayList<AppInfo>();
        for (String k : Recent.list(prefs.getString("recentApps", ""))) {
            AppInfo a = get(k);
            if (a != null && !hidden().contains(k)) out.add(a);
        }
        return out;
    }

    Set<String> pinnedFolders() {
        Set<String> out = new HashSet<String>();
        for (String l : prefs.getString("pinnedFolders", "").split("\n")) if (!l.isEmpty()) out.add(l);
        return out;
    }

    void pinFolder(String id, boolean on) {
        Set<String> now = pinnedFolders();
        if (on) now.add(id); else now.remove(id);
        StringBuilder sb = new StringBuilder();
        for (String s : now) sb.append(s).append('\n');
        prefs.edit().putString("pinnedFolders", sb.toString()).apply();
    }

    private static double of(Map<String, Double> scores, AppInfo a) {
        Double d = scores.get(a.key);
        return d == null ? 0 : d;
    }

    Set<String> hidden() {
        return new HashSet<String>(prefs.getStringSet("hidden", new HashSet<String>()));
    }

    void setHidden(String key, boolean h) {
        Set<String> s = hidden();
        if (h) s.add(key); else s.remove(key);
        prefs.edit().putStringSet("hidden", s).apply();
    }

    List<String> dock() {
        String d = prefs.getString("dock", null);
        List<String> out = new ArrayList<String>();
        if (d != null) {
            for (String k : d.split("\n")) if (!k.isEmpty()) out.add(k);
            return out;
        }
        // First run: dock whatever this phone uses to call, text, browse and take photos.
        Intent[] wanted = {
            new Intent(Intent.ACTION_DIAL),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
            new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        };
        for (Intent w : wanted) {
            ResolveInfo r = ctx.getPackageManager().resolveActivity(w, PackageManager.MATCH_DEFAULT_ONLY);
            if (r == null) continue;
            for (AppInfo a : apps) {
                if (a.component.getPackageName().equals(r.activityInfo.packageName) && !out.contains(a.key)) {
                    out.add(a.key);
                    break;
                }
            }
        }
        if (!apps.isEmpty()) setDock(out);
        return out;
    }

    void setDock(List<String> keys) {
        StringBuilder sb = new StringBuilder();
        for (String k : keys) sb.append(k).append('\n');
        prefs.edit().putString("dock", sb.toString()).apply();
    }
}
