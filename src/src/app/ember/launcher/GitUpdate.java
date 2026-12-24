package app.ember.launcher;

import java.util.List;
import java.util.Map;

/** Reads a GitHub release and decides whether it is a real Ember update worth downloading. Pure Java. */
final class GitUpdate {
    private GitUpdate() { }

    static final String DEFAULT_REPO = "simsanderson/ember";

    static final class Found {
        String version = "", notes = "", apkUrl = "", shaUrl = "", digest = "";
        long size;
    }

    /** owner/name, nothing else. */
    static boolean validRepo(String r) { return r != null && r.matches("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_][A-Za-z0-9_.-]{0,99}") && !r.endsWith(".git"); }

    static String latestUrl(String repo) { return "https://api.github.com/repos/" + repo + "/releases/latest"; }

    /** GitHub's ordinary web address for the newest release; it answers with a redirect to the tagged page and isn't rate-limited like the API. */
    static String webLatest(String repo) { return "https://github.com/" + repo + "/releases/latest"; }

    /** The version in a redirect to "/releases/tag/v1.2.3", or "" if it isn't one for this repository. */
    static String versionFromRedirect(String location, String repo) {
        String start = "https://github.com/" + repo + "/releases/tag/";
        if (location == null || !location.startsWith(start)) return "";
        String tag = location.substring(start.length());
        String v = tag.startsWith("v") ? tag.substring(1) : tag;
        return v.matches("[0-9]{1,4}\\.[0-9]{1,4}\\.[0-9]{1,4}") && Update.code(v) >= 0 ? v : "";
    }

    static String assetUrl(String repo, String version, String name) {
        return "https://github.com/" + repo + "/releases/download/v" + version + "/" + name;
    }

    /** The release found through the web address instead of the API. The notes file is optional. */
    static Found fromWeb(String repo, String version) {
        Found f = new Found();
        f.version = version;
        f.apkUrl = assetUrl(repo, version, "ember-" + version + ".apk");
        f.shaUrl = assetUrl(repo, version, "ember-" + version + ".apk.sha256");
        f.size = 1; // not known until it downloads
        return f;
    }

    /** Only download links of this repository's own releases are ever followed. */
    static boolean trusted(String url, String repo) {
        return url != null && url.startsWith("https://api.github.com/repos/" + repo + "/releases/assets/")
                && url.substring(("https://api.github.com/repos/" + repo + "/releases/assets/").length()).matches("[0-9]{1,20}");
    }

    /** The release as an update, or null if it isn't one (draft, test release, odd tag, no matching APK). */
    @SuppressWarnings("unchecked")
    static Found parse(String json, String repo) {
        Object top = json == null ? null : MiniJson.parse(json);
        if (!(top instanceof Map)) return null;
        Map<String, Object> m = (Map<String, Object>) top;
        if (Boolean.TRUE.equals(m.get("draft")) || Boolean.TRUE.equals(m.get("prerelease"))) return null;
        Object tag = m.get("tag_name");
        if (!(tag instanceof String)) return null;
        String version = ((String) tag).startsWith("v") ? ((String) tag).substring(1) : (String) tag;
        if (Update.code(version) < 0) return null;
        Found f = new Found();
        f.version = version;
        Object body = m.get("body");
        if (body instanceof String) f.notes = ((String) body).length() > 800 ? ((String) body).substring(0, 800) : (String) body;
        Object assets = m.get("assets");
        if (!(assets instanceof List)) return null;
        for (Object o : (List<Object>) assets) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> a = (Map<String, Object>) o;
            Object name = a.get("name"), url = a.get("url");
            if (!(name instanceof String) || !(url instanceof String) || !trusted((String) url, repo)) continue;
            if (name.equals("ember-" + version + ".apk")) {
                f.apkUrl = (String) url;
                Object size = a.get("size"), digest = a.get("digest");
                if (size instanceof Double) f.size = ((Double) size).longValue();
                if (digest instanceof String && ((String) digest).matches("sha256:[0-9a-fA-F]{64}")) f.digest = ((String) digest).substring(7).toLowerCase(java.util.Locale.ROOT);
            } else if (name.equals("ember-" + version + ".apk.sha256")) {
                f.shaUrl = (String) url;
            }
        }
        return f.apkUrl.isEmpty() || f.size <= 0 || f.size > 300L * 1024 * 1024 ? null : f;
    }

    /** The 64 hex digits at the start of a "hash  filename" line, or "". */
    static String hashIn(String text) {
        if (text == null) return "";
        String t = text.trim();
        return t.length() >= 64 && t.substring(0, 64).matches("[0-9a-fA-F]{64}") ? t.substring(0, 64).toLowerCase(java.util.Locale.ROOT) : "";
    }
}
