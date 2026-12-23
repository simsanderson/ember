package app.ember.launcher;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** How many notifications each app posted on each day. Only counts: what they said is never kept. */
final class Digest {
    private static final int KEEP = 14;
    private static Digest shared;

    private final File file;
    private final Map<String, Integer> counts = new HashMap<String, Integer>();
    private long saved;

    static synchronized Digest shared(File f) {
        if (shared == null || !shared.file.equals(f)) shared = new Digest(f);
        return shared;
    }

    Digest(File f) {
        file = f;
        if (!f.exists()) return;
        BufferedReader in = null;
        try {
            in = new BufferedReader(new FileReader(f));
            String line;
            while ((line = in.readLine()) != null) {
                String[] p = line.split("\t");
                if (p.length == 3) counts.put(p[0] + " " + p[1], Integer.parseInt(p[2]));
            }
        } catch (IOException ignored) {
        } catch (NumberFormatException ignored) {
        } finally {
            if (in != null) try { in.close(); } catch (IOException ignored) { }
        }
    }

    synchronized void add(long day, String pkg) {
        String k = day + " " + pkg;
        Integer n = counts.get(k);
        counts.put(k, n == null ? 1 : n + 1);
        long now = System.currentTimeMillis();
        if (now - saved > 20000) { // chatty phones post hundreds, so the file is written now and then
            prune(day);
            save();
        }
    }

    private void prune(long today) {
        List<String> old = new ArrayList<String>();
        for (String k : counts.keySet()) if (today - Long.parseLong(k.substring(0, k.indexOf(' '))) >= KEEP) old.add(k);
        for (String k : old) counts.remove(k);
    }

    synchronized void save() {
        saved = System.currentTimeMillis();
        FileWriter out = null;
        try {
            out = new FileWriter(file);
            for (Map.Entry<String, Integer> e : counts.entrySet()) {
                int sp = e.getKey().indexOf(' ');
                out.write(e.getKey().substring(0, sp) + "\t" + e.getKey().substring(sp + 1) + "\t" + e.getValue() + "\n");
            }
        } catch (IOException ignored) {
        } finally {
            if (out != null) try { out.close(); } catch (IOException ignored) { }
        }
    }

    synchronized void clear() {
        counts.clear();
        save();
    }

    /** Package name to count, for days from through to, both included. */
    synchronized Map<String, Integer> totals(long from, long to) {
        Map<String, Integer> out = new HashMap<String, Integer>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            int sp = e.getKey().indexOf(' ');
            long day = Long.parseLong(e.getKey().substring(0, sp));
            if (day < from || day > to) continue;
            String pkg = e.getKey().substring(sp + 1);
            Integer had = out.get(pkg);
            out.put(pkg, (had == null ? 0 : had) + e.getValue());
        }
        return out;
    }

    static int sum(Map<String, Integer> m) {
        int n = 0;
        for (int v : m.values()) n += v;
        return n;
    }

    /** The busiest first. */
    static List<Map.Entry<String, Integer>> top(Map<String, Integer> m, int n) {
        List<Map.Entry<String, Integer>> all = new ArrayList<Map.Entry<String, Integer>>(m.entrySet());
        Collections.sort(all, new Comparator<Map.Entry<String, Integer>>() {
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) { return b.getValue() - a.getValue(); }
        });
        return all.size() > n ? all.subList(0, n) : all;
    }
}
