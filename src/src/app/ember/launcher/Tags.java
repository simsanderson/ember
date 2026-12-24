package app.ember.launcher;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Short words that describe what an app is for ("banking", "photos"), typed by hand or suggested by the model. Pure Java. */
final class Tags {
    private Tags() { }

    static final int MOST = 6;

    static final String RULES =
        "You label the apps on one person's Android phone with search tags.\n"
        + "You get one app per line as number|name|package.\n"
        + "For every app give 2 to 5 tags: single lowercase words (or two short words) that a person might type when looking for that app "
        + "by what it does, not by its name. Examples: banking, money, photos, editing, music, podcasts, maps, travel, notes, kids, shopping. "
        + "Do not repeat the app's own name as a tag. No punctuation inside a tag.\n"
        + "Reply with one line per app as number|tag, tag, tag, and nothing else.";

    /** The tags in a typed or saved string, tidied: lowercase, no repeats, plain letters, at most MOST. */
    static List<String> parse(String text) {
        List<String> out = new ArrayList<String>();
        if (text == null) return out;
        for (String raw : text.split("[,;\\n]")) {
            String t = raw.replaceAll("[^\\p{L}\\p{N} -]", "").trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
            if (t.length() < 2 || t.length() > 24 || out.contains(t)) continue;
            out.add(t);
            if (out.size() >= MOST) break;
        }
        return out;
    }

    static String join(List<String> tags) {
        StringBuilder s = new StringBuilder();
        for (String t : tags) s.append(s.length() == 0 ? "" : ", ").append(t);
        return s.toString();
    }

    /** How well typed letters fit these tags: the best Match rank of any tag, or Match.NONE. */
    static int rank(String saved, String typed) {
        int best = Match.NONE;
        for (String t : parse(saved)) {
            int r = Match.rank(t, typed);
            if (r != Match.NONE && (best == Match.NONE || r < best)) best = r;
        }
        return best;
    }

    /** One line per app: the app's name, a bar, then its tags. Apps without tags are left out. */
    static String export(List<String[]> labelAndTags) {
        StringBuilder s = new StringBuilder();
        for (String[] e : labelAndTags) {
            List<String> t = parse(e[1]);
            if (!t.isEmpty() && !e[0].isEmpty()) s.append(e[0].replace('|', ' ').replace('\n', ' ')).append(" | ").append(join(t)).append('\n');
        }
        return s.toString();
    }

    /** Lower-cased app name to its tags, from text written by export() (or by hand). Bad lines are skipped. */
    static Map<String, String> importText(String text) {
        Map<String, String> out = new LinkedHashMap<String, String>();
        if (text == null) return out;
        for (String line : text.split("\n")) {
            int bar = line.indexOf('|');
            if (bar < 1) continue;
            String name = line.substring(0, bar).trim().toLowerCase(Locale.ROOT);
            List<String> t = parse(line.substring(bar + 1));
            if (!name.isEmpty() && !t.isEmpty()) out.put(name, join(t));
        }
        return out;
    }

    static String question(List<String> apps) {
        StringBuilder q = new StringBuilder();
        for (int i = 0; i < apps.size(); i++) q.append(i + 1).append('|').append(apps.get(i)).append('\n');
        return q.toString();
    }

    /** App index (from 0) to its tags. Lines that aren't an answer are ignored. */
    static Map<Integer, List<String>> read(String reply, int apps) {
        Map<Integer, List<String>> out = new LinkedHashMap<Integer, List<String>>();
        if (reply == null) return out;
        for (String line : reply.split("\n")) {
            String clean = line.replace("*", "").replace("`", "");
            int bar = clean.indexOf('|');
            if (bar < 1) continue;
            int n;
            try {
                n = Integer.parseInt(clean.substring(0, bar).trim()) - 1;
            } catch (NumberFormatException e) {
                continue;
            }
            List<String> tags = parse(clean.substring(bar + 1));
            if (n >= 0 && n < apps && !tags.isEmpty() && !out.containsKey(n)) out.put(n, tags);
        }
        return out;
    }
}
