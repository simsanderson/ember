package app.ember.launcher;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * Public-domain paintings and prints from two museums' open interfaces, with no account or key.
 * A source is "museum:artic:words" (Art Institute of Chicago) or "museum:met:words" (the Metropolitan Museum of Art).
 */
final class Museums {
    static final String PREFIX = "museum:";
    static final String ARTIC = PREFIX + "artic:", MET = PREFIX + "met:";
    private static final String WORDS = "[A-Za-z0-9 ,._+'-]{1,60}";
    private static final int PER_PAGE = 40;

    private Museums() { }

    static boolean is(String spec) { return spec != null && spec.startsWith(PREFIX); }

    static boolean artic(String spec) { return spec != null && spec.startsWith(ARTIC); }

    /** The search words, or null if the source isn't usable. */
    static String words(String spec) {
        if (!is(spec)) return null;
        String w = spec.substring(artic(spec) ? ARTIC.length() : MET.length());
        return (artic(spec) || spec.startsWith(MET)) && w.matches(WORDS) ? w : null;
    }

    /** A page of search results; the page changes with the day so a source doesn't repeat itself. */
    static String url(String spec, long day) {
        String w = words(spec);
        if (w == null) return null;
        int page = (int) (day % 15);
        if (artic(spec)) {
            return "https://api.artic.edu/api/v1/artworks/search?q=" + enc(w) + "&query%5Bterm%5D%5Bis_public_domain%5D=true"
                    + "&fields=id,title,image_id&limit=" + PER_PAGE + "&page=" + (page + 1);
        }
        return "https://collectionapi.metmuseum.org/public/collection/v1.1/search?q=" + enc(w)
                + "&hasImages=true&isPublicDomain=true&medium=Paintings&limit=" + PER_PAGE + "&offset=" + (page * PER_PAGE);
    }

    /** The first page, for when a later one has nothing. */
    static String first(String spec) {
        String u = url(spec, 0);
        return u;
    }

    /** A large version of an Art Institute picture, wide enough for the Fold's inner screen. */
    static String articImage(String imageId) {
        return imageId != null && imageId.matches("[0-9a-f-]{36}") ? "https://www.artic.edu/iiif/2/" + imageId + "/full/1686,/0/default.jpg" : null;
    }

    static String metObject(String id) {
        return id != null && id.matches("[0-9]{1,9}") ? "https://collectionapi.metmuseum.org/public/collection/v1/objects/" + id : null;
    }

    /** Whether an address is on a museum's own picture host. */
    static boolean trusted(String url) {
        return url != null && (url.startsWith("https://images.metmuseum.org/") || url.startsWith("https://www.artic.edu/iiif/2/"));
    }

    /** Accepts "met: words" or "artic: words" (also with the museum: prefix). Null if it isn't one. */
    static String clean(String text) {
        if (text == null) return null;
        String t = text.trim().toLowerCase(Locale.ROOT).replaceFirst("^museum:", "");
        String who = t.startsWith("met") ? MET : t.startsWith("artic") ? ARTIC : null;
        if (who == null) return null;
        String words = t.replaceFirst("^(met|artic)[: ]*", "").trim().replaceAll("\\s+", " ");
        return words.matches(WORDS) ? who + words : null;
    }

    static String label(String spec) {
        String w = words(spec);
        return w == null ? null : (artic(spec) ? "Art Institute: " : "The Met: ") + w;
    }

    private static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (UnsupportedEncodingException e) { return s; }
    }
}
