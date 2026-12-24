package app.ember.launcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Your own picture source, from a web address. A source is "feed:" plus an https address that is either
 * one picture (.jpg, .jpeg, .png, .webp) or a page of text, JSON, RSS or Atom that holds picture addresses.
 */
final class Feeds {
    static final String PREFIX = "feed:";
    private static final Pattern URL = Pattern.compile("https://[^\\s\"'<>\\\\)]+");
    private static final Pattern TAG = Pattern.compile("<(?:enclosure|media:content|media:thumbnail)\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR = Pattern.compile("\\burl\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    private Feeds() { }

    static boolean is(String spec) { return spec != null && spec.startsWith(PREFIX); }

    /** The source for what was typed, or null if it isn't a usable https address. */
    static String clean(String text) {
        if (text == null) return null;
        String u = text.trim();
        if (!u.regionMatches(true, 0, "https://", 0, 8)) return null;
        u = "https://" + u.substring(8);
        if (u.length() > 300 || u.matches(".*[\\s\"'<>\\\\].*")) return null;
        String host = u.substring(8).split("[/?#]", 2)[0].toLowerCase(Locale.ROOT);
        if (host.isEmpty() || host.contains("@") || !host.contains(".") || privateHost(host.replaceFirst(":\\d+$", ""))) return null;
        return PREFIX + u;
    }

    /** Addresses that only mean something on your own network. */
    private static boolean privateHost(String h) {
        return h.equals("localhost") || h.endsWith(".local") || h.endsWith(".internal") || h.startsWith("127.") || h.startsWith("10.")
                || h.startsWith("192.168.") || h.startsWith("169.254.") || h.matches("172\\.(1[6-9]|2[0-9]|3[01])\\..*") || h.startsWith("[");
    }

    static String url(String spec) { return is(spec) ? spec.substring(PREFIX.length()) : null; }

    /** Whether an address is itself a picture. */
    static boolean image(String url) {
        if (url == null) return false;
        String low = url.toLowerCase(Locale.ROOT).split("[?#]", 2)[0];
        return low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".png") || low.endsWith(".webp");
    }

    /** Every picture address found in a text, JSON, RSS or Atom document, in order, without repeats. */
    static List<String> pictures(String body) {
        List<String> out = new ArrayList<String>();
        if (body == null) return out;
        String text = body.replace("\\/", "/").replace("&amp;", "&");
        Matcher t = TAG.matcher(text);
        while (t.find() && out.size() < 500) {
            String tag = t.group().toLowerCase(Locale.ROOT);
            Matcher a = ATTR.matcher(t.group());
            if (a.find() && (tag.contains("image") || image(a.group(1)))) add(out, a.group(1));
        }
        Matcher m = URL.matcher(text);
        while (m.find() && out.size() < 500) if (image(m.group())) add(out, m.group());
        return out;
    }

    private static void add(List<String> out, String u) {
        if (u.startsWith("https://") && !out.contains(u)) out.add(u);
    }

    /** What to call it in a list. */
    static String label(String spec) {
        String u = url(spec);
        if (u == null) return null;
        String rest = u.substring(8).replaceFirst("^www\\.", "");
        return rest.length() > 40 ? rest.substring(0, 39) + "\u2026" : rest;
    }
}
