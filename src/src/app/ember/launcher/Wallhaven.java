package app.ember.launcher;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Picture sources from wallhaven.cc, searched through its public API (no account, no key).
 * How much it may show is the user's setting (safe, safe and suggestive, or everything with their own key),
 * never part of a saved source, so a source can't widen it by itself.
 *
 * A source is "wallhaven:" followed by either plain search words, or "?" and a few allowed parameters
 * such as "?categories=010&q=girl&ratios=portrait".
 */
final class Wallhaven {
    static final String PREFIX = "wallhaven:";
    static final String HOST = "https://w.wallhaven.cc/";
    private static final String[] KEYS = {"q", "categories", "ratios", "atleast", "sorting", "toprange", "colors"};
    private static final String VALUE = "[A-Za-z0-9 ,._x+'-]{0,60}";

    private Wallhaven() { }

    static boolean is(String spec) { return spec != null && spec.startsWith(PREFIX); }

    /** The search address for a source, in a stable shuffled order for this seed. Null if it can't be used. */
    static String url(String spec, String seed, int purity, boolean wide) {
        if (!is(spec)) return null;
        String rest = spec.substring(PREFIX.length());
        Map<String, String> p = new LinkedHashMap<String, String>();
        if (rest.startsWith("?")) {
            for (String pair : rest.substring(1).split("&")) {
                int eq = pair.indexOf('=');
                if (eq < 1) continue;
                String k = pair.substring(0, eq), v = pair.substring(eq + 1);
                boolean known = false;
                for (String key : KEYS) known |= key.equals(k);
                if (known && v.matches(VALUE)) p.put(k, v);
            }
        } else {
            if (rest.trim().isEmpty() || !rest.matches(VALUE)) return null;
            p.put("q", rest.trim());
            p.put("ratios", "portrait");
        }
        if (wide) { // the Fold's inner screen is nearly square
            p.put("ratios", "4x3,5x4,1x1");
            p.put("atleast", "1600x1200");
        }
        if (!p.containsKey("categories")) p.put("categories", "111");
        if (!p.containsKey("sorting")) p.put("sorting", "random");
        StringBuilder u = new StringBuilder("https://wallhaven.cc/api/v1/search?purity=" + (purity < 100 ? "0" : "") + (purity < 10 ? "0" : "") + purity);
        for (Map.Entry<String, String> e : p.entrySet()) u.append('&').append(e.getKey()).append('=').append(enc(e.getValue()));
        if (p.get("sorting").equals("random")) u.append("&seed=").append(seed);
        return u.toString();
    }

    /** The purity to ask for: 100 safe, 110 with suggestive, 111 with everything. Everything needs a key. */
    static int purity(int setting, boolean hasKey) {
        int s = setting == 100 || setting == 110 || setting == 111 ? setting : 110;
        if (!hasKey) s = s / 10 * 10;
        return s;
    }

    /** Whether a picture of this purity ("sfw", "sketchy", "nsfw") fits the chosen purity. */
    static boolean allowed(String kind, int purity) {
        if (kind.equals("sfw")) return true;
        if (kind.equals("sketchy")) return purity / 10 % 10 == 1;
        return kind.equals("nsfw") && purity % 10 == 1;
    }

    /** Six letters or digits that change each day, so a source reshuffles daily. */
    static String seed(long day) {
        String s = Long.toString(day * 7919L + 104729L, 36);
        while (s.length() < 6) s = "0" + s;
        return s.substring(s.length() - 6);
    }

    /** Accepts "wallhaven:words", "wallhaven words" or a wallhaven.cc search link. Null if it isn't one. */
    static String clean(String text) {
        if (text == null) return null;
        String t = text.trim();
        String words = null;
        if (t.matches("(?i)^(https?://)?(www\\.)?wallhaven\\.cc/search.*")) {
            int at = t.indexOf("?");
            if (at < 0) return null;
            for (String pair : t.substring(at + 1).split("&")) {
                if (pair.startsWith("q=")) words = decode(pair.substring(2));
            }
        } else if (t.toLowerCase(Locale.ROOT).startsWith(PREFIX)) {
            words = t.substring(PREFIX.length());
        } else if (t.toLowerCase(Locale.ROOT).matches("^wallhaven\\s.*")) {
            words = t.substring(9);
        }
        if (words == null) return null;
        words = words.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        return words.isEmpty() || !words.matches(VALUE) ? null : PREFIX + words;
    }

    /** A name for a source the user typed. Null for the built-in ones, which have titles. */
    static String label(String spec) {
        if (!is(spec) || spec.startsWith(PREFIX + "?")) return null;
        return "Wallhaven: " + spec.substring(PREFIX.length());
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (UnsupportedEncodingException e) { return s; }
    }

    private static String decode(String s) {
        try { return URLDecoder.decode(s, "UTF-8"); } catch (Exception e) { return ""; }
    }
}
