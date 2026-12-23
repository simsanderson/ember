package app.ember.launcher;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A short Wikipedia answer for what was typed into search. Pure Java apart from the one request. */
final class Wiki {
    private Wiki() { }

    static String url(String q) {
        try {
            return "https://en.wikipedia.org/w/api.php?action=query&format=json&generator=search&gsrlimit=1&prop=extracts%7Cinfo"
                    + "&exintro=1&explaintext=1&exsentences=2&exlimit=1&inprop=url&redirects=1&gsrsearch="
                    + java.net.URLEncoder.encode(q, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    /** {title, summary, address} from the reply, or null when it holds no page. */
    static String[] parse(String json) {
        if (json == null) return null;
        String title = field(json, "title"), extract = field(json, "extract"), page = field(json, "fullurl");
        if (title == null || extract == null || extract.trim().isEmpty() || page == null) return null;
        if (!page.startsWith("https://en.wikipedia.org/")) return null;
        return new String[] {title, extract.trim(), page};
    }

    /** Whether the page is about what was typed, not just a loose match for some of its words. */
    static boolean about(String title, String typed) {
        String t = norm(title), q = norm(typed);
        if (t.isEmpty() || q.isEmpty()) return false;
        return q.equals(t) || q.startsWith(t + " ") || q.endsWith(" " + t) || t.startsWith(q + " ") || t.startsWith(q);
    }

    private static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("\\(.*?\\)", " ").replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
        return m.find() ? unescape(m.group(1)) : null;
    }

    static String unescape(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) { out.append(c); continue; }
            char n = s.charAt(++i);
            if (n == 'n') out.append(' ');
            else if (n == 't') out.append(' ');
            else if (n == 'u' && i + 4 < s.length()) {
                try {
                    out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                    i += 4;
                } catch (NumberFormatException e) {
                    out.append('u');
                }
            } else out.append(n);
        }
        return out.toString();
    }

    private static final java.util.Map<String, String[]> CACHE = new java.util.HashMap<String, String[]>();

    /** Asks Wikipedia. Call off the main thread. */
    static String[] lookup(String typed) {
        String key = typed.toLowerCase(Locale.ROOT);
        synchronized (CACHE) { if (CACHE.containsKey(key)) return CACHE.get(key); }
        java.net.HttpURLConnection h = null;
        try {
            h = (java.net.HttpURLConnection) new java.net.URL(url(typed)).openConnection();
            h.setConnectTimeout(6000);
            h.setReadTimeout(6000);
            h.setRequestProperty("User-Agent", "EmberLauncher/1.0");
            if (h.getResponseCode() != 200) return null;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = h.getInputStream()) {
                byte[] buf = new byte[4096];
                for (int n; (n = in.read(buf)) > 0 && out.size() < 60000; ) out.write(buf, 0, n);
            }
            String[] r = parse(out.toString("UTF-8"));
            if (r != null && !about(r[0], typed)) r = null;
            synchronized (CACHE) { if (CACHE.size() > 40) CACHE.clear(); CACHE.put(key, r); }
            return r;
        } catch (Exception e) {
            return null;
        } finally {
            if (h != null) h.disconnect();
        }
    }
}
