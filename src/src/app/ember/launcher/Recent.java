package app.ember.launcher;

import java.util.ArrayList;
import java.util.List;

/** A short newest-first list kept in one preference string, one entry per line. Pure Java. */
final class Recent {
    private Recent() { }

    static List<String> list(String stored) {
        List<String> out = new ArrayList<String>();
        if (stored == null) return out;
        for (String s : stored.split("\n")) if (!s.trim().isEmpty()) out.add(s);
        return out;
    }

    /** Puts the entry first, drops an earlier copy (ignoring case) and keeps at most max. Entries under 2 letters are ignored. */
    static String add(String stored, String entry, int max) {
        String e = entry == null ? "" : entry.trim().replace('\n', ' ');
        if (e.length() < 2) return stored == null ? "" : stored;
        List<String> all = list(stored);
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).equalsIgnoreCase(e)) all.remove(i);
        all.add(0, e);
        while (all.size() > max) all.remove(all.size() - 1);
        return join(all);
    }

    static String remove(String stored, String entry) {
        List<String> all = list(stored);
        all.remove(entry);
        return join(all);
    }

    private static String join(List<String> all) {
        StringBuilder s = new StringBuilder();
        for (String x : all) s.append(s.length() == 0 ? "" : "\n").append(x);
        return s.toString();
    }
}
