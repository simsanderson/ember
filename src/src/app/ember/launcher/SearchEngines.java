package app.ember.launcher;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** Where a web search goes. Pure Java. */
final class SearchEngines {
    static final String[] NAMES = {"Phone's default", "Google", "DuckDuckGo", "Brave", "Bing", "Startpage", "Your own"};
    static final int CUSTOM = 6;
    private static final String[] URLS = {null, "https://www.google.com/search?q=%s", "https://duckduckgo.com/?q=%s",
            "https://search.brave.com/search?q=%s", "https://www.bing.com/search?q=%s", "https://www.startpage.com/do/search?q=%s"};

    private static final String[][] SHORTCUTS = {
        {"w", "Wikipedia", "https://en.wikipedia.org/w/index.php?search=%s"},
        {"yt", "YouTube", "https://www.youtube.com/results?search_query=%s"},
        {"m", "Maps", "https://www.google.com/maps/search/%s"},
        {"img", "Images", "https://www.google.com/search?tbm=isch&q=%s"},
        {"tr", "Translate", "https://translate.google.com/?sl=auto&text=%s"},
        {"gh", "GitHub", "https://github.com/search?q=%s"},
    };

    /** The built-in shortcut keys, for showing in Settings. */
    static String keys() {
        StringBuilder s = new StringBuilder();
        for (String[] x : SHORTCUTS) s.append(s.length() == 0 ? "" : ", ").append(x[0]);
        return s.toString();
    }

    /**
     * "w tokyo" or "yt jazz": a short key, a space, then the words. Your own are "key=address" pairs separated by
     * semicolons, with %s where the words go, and they win over the built-in ones.
     * @return {name, address}, or null if the first word isn't a shortcut key
     */
    static String[] shortcut(String query, String custom) {
        if (query == null) return null;
        String q = query.trim();
        int sp = q.indexOf(' ');
        if (sp < 1 || q.substring(sp).trim().isEmpty()) return null;
        String key = q.substring(0, sp).toLowerCase(java.util.Locale.ROOT), words = q.substring(sp).trim();
        String name = null, template = null;
        if (custom != null) {
            for (String pair : custom.split(";")) {
                int eq = pair.indexOf('=');
                if (eq < 1) continue;
                String k = pair.substring(0, eq).trim().toLowerCase(java.util.Locale.ROOT), u = pair.substring(eq + 1).trim();
                if (k.equals(key) && valid(u)) { name = k; template = u; }
            }
        }
        if (template == null) {
            for (String[] x : SHORTCUTS) if (x[0].equals(key)) { name = x[1]; template = x[2]; }
        }
        if (template == null) return null;
        try {
            return new String[] {name, template.replace("%s", URLEncoder.encode(words, "UTF-8"))};
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    /** A usable address for your own engine: a web address with %s where the words go. */
    static boolean valid(String template) {
        return template != null && template.matches("https?://[^\\s]+") && template.contains("%s");
    }

    /** @return the address to open, or null to hand the words to the phone's own search. */
    static String url(int engine, String custom, String query) {
        String template = engine == CUSTOM ? (valid(custom) ? custom : URLS[1])
                : engine > 0 && engine < URLS.length ? URLS[engine] : null;
        if (template == null) return null;
        try {
            return template.replace("%s", URLEncoder.encode(query, "UTF-8"));
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }
}
