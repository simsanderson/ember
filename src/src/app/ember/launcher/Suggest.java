package app.ember.launcher;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/** Search suggestions for the words typed so far, from DuckDuckGo (no account, no tracking). Pure Java. */
final class Suggest {
    private Suggest() { }

    static String url(String typed) {
        try {
            return "https://duckduckgo.com/ac/?type=list&q=" + URLEncoder.encode(typed, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** ["query", ["one", "two", ...]] gives the list, minus anything that is just what was typed. */
    static List<String> parse(String json, String typed, int most) {
        List<String> out = new ArrayList<String>();
        Object top = MiniJson.parse(json);
        if (!(top instanceof List) || ((List<?>) top).size() < 2 || !(((List<?>) top).get(1) instanceof List)) return out;
        for (Object o : (List<?>) ((List<?>) top).get(1)) {
            if (!(o instanceof String)) continue;
            String s = ((String) o).trim();
            if (s.isEmpty() || s.length() > 80 || s.equalsIgnoreCase(typed.trim())) continue;
            out.add(s);
            if (out.size() >= most) break;
        }
        return out;
    }

    /** The answer text, or null if it couldn't be had. Call off the main thread. */
    static String fetch(String typed) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url(typed)).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(6000);
            try {
                if (c.getResponseCode() != 200) return null;
                try (InputStream in = c.getInputStream()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    for (int n; (n = in.read(buf)) > 0; ) {
                        out.write(buf, 0, n);
                        if (out.size() > 20000) return null;
                    }
                    return out.toString("UTF-8");
                }
            } finally {
                c.disconnect();
            }
        } catch (IOException e) {
            return null;
        }
    }
}
