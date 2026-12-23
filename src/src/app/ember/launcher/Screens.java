package app.ember.launcher;

import java.util.ArrayList;
import java.util.List;

/** Which kind of screen Ember is on, and names for each of your screens that stay put when others come and go. */
final class Screens {
    private Screens() { }

    static boolean wide(int width, int height) { return width * 10 >= height * 7; }

    /** A lasting name for the screen at this place in the pager: "h" for home, "w2" for the second widget screen, "a0" for the first apps page. */
    static String key(int index, int widgetScreens) {
        if (index <= 0) return "h";
        return index <= widgetScreens ? "w" + index : "a" + (index - 1 - widgetScreens);
    }

    /** The place in the pager for a name from key(), or -1. */
    static int place(String key, int widgetScreens) {
        try {
            if (key.equals("h")) return 0;
            int n = Integer.parseInt(key.substring(1));
            if (key.startsWith("w")) return n >= 1 && n <= widgetScreens ? n : -1;
            if (key.startsWith("a")) return n >= 0 ? 1 + widgetScreens + n : -1;
        } catch (RuntimeException e) {
            return -1;
        }
        return -1;
    }

    static List<String> split(String csv) {
        List<String> out = new ArrayList<String>();
        if (csv == null) return out;
        for (String s : csv.split(",")) if (!s.trim().isEmpty()) out.add(s.trim());
        return out;
    }

    static String join(List<String> keys) {
        StringBuilder b = new StringBuilder();
        for (String k : keys) b.append(b.length() == 0 ? "" : ",").append(k);
        return b.toString();
    }

    /** Two screens trade places: whatever was said of one is now said of the other. */
    static String swap(String csv, String a, String b) {
        List<String> out = new ArrayList<String>();
        for (String k : split(csv)) out.add(k.equals(a) ? b : k.equals(b) ? a : k);
        return join(out);
    }

    /** A screen is deleted: it drops out and the later ones of its kind move up one. */
    static String drop(String csv, String prefix, int removed) {
        List<String> out = new ArrayList<String>();
        for (String k : split(csv)) {
            if (!k.startsWith(prefix)) { out.add(k); continue; }
            try {
                int n = Integer.parseInt(k.substring(prefix.length()));
                if (n == removed) continue;
                out.add(n > removed ? prefix + (n - 1) : k);
            } catch (NumberFormatException e) {
                out.add(k);
            }
        }
        return join(out);
    }
}
