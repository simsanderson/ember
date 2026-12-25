package app.ember.launcher;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Places near you whose names fit what was typed, from OpenStreetMap's Overpass service. Pure Java. */
final class Places {
    private Places() { }

    static final class Place {
        String name, kind;
        double lat, lon, meters;
    }

    /** Only plain words are sent, and the place only to about a kilometre. Null if the words aren't plain. */
    static String query(String typed, double lat, double lon, int radiusMeters) {
        String q = typed.trim();
        if (q.length() < 3 || q.length() > 40 || !q.matches("[\\p{L}\\p{N} '\\-]+")) return null;
        String safe = q.replaceAll("[^\\p{L}\\p{N} ]", "."); // an apostrophe or hyphen matches any one character
        return String.format(Locale.US, "[out:json][timeout:8];nwr[\"name\"~\"%s\",i](around:%d,%.2f,%.2f);out center 40;",
                safe, radiusMeters, lat, lon);
    }

    static String url(String overpassQuery) {
        try {
            return "https://overpass-api.de/api/interpreter?data=" + URLEncoder.encode(overpassQuery, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Metres between two points on the earth. */
    static double distance(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371000, p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2);
        double dp = p2 - p1, dl = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** The nearest few, from where the phone really is. */
    static List<Place> parse(String json, double lat, double lon, int most) {
        List<Place> out = new ArrayList<Place>();
        Object top = MiniJson.parse(json);
        if (!(top instanceof Map) || !(((Map<?, ?>) top).get("elements") instanceof List)) return out;
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (Object o : (List<?>) ((Map<?, ?>) top).get("elements")) {
            if (!(o instanceof Map)) continue;
            Map<?, ?> e = (Map<?, ?>) o;
            Object tags = e.get("tags");
            if (!(tags instanceof Map) || !(((Map<?, ?>) tags).get("name") instanceof String)) continue;
            Object la = e.get("lat"), lo = e.get("lon");
            if (!(la instanceof Double) && e.get("center") instanceof Map) {
                la = ((Map<?, ?>) e.get("center")).get("lat");
                lo = ((Map<?, ?>) e.get("center")).get("lon");
            }
            if (!(la instanceof Double) || !(lo instanceof Double)) continue;
            Place p = new Place();
            p.name = ((String) ((Map<?, ?>) tags).get("name")).trim();
            if (p.name.isEmpty() || p.name.length() > 80) continue;
            p.lat = (Double) la;
            p.lon = (Double) lo;
            p.meters = distance(lat, lon, p.lat, p.lon);
            Object k = ((Map<?, ?>) tags).get("amenity");
            if (!(k instanceof String)) k = ((Map<?, ?>) tags).get("shop");
            if (!(k instanceof String)) k = ((Map<?, ?>) tags).get("tourism");
            p.kind = k instanceof String ? ((String) k).replace('_', ' ') : "";
            if (seen.add(p.name + Math.round(p.lat * 1000) + Math.round(p.lon * 1000))) out.add(p);
        }
        Collections.sort(out, new Comparator<Place>() {
            public int compare(Place a, Place b) { return Double.compare(a.meters, b.meters); }
        });
        return out.size() > most ? new ArrayList<Place>(out.subList(0, most)) : out;
    }

    /** "350 m", "1.2 km" or "0.7 mi". */
    static String far(double meters, boolean miles) {
        if (miles) {
            double mi = meters / 1609.344;
            return mi < 0.1 ? Math.round(meters * 3.281 / 10) * 10 + " ft" : String.format(Locale.US, "%.1f mi", mi);
        }
        return meters < 1000 ? Math.round(meters / 10) * 10 + " m" : String.format(Locale.US, "%.1f km", meters / 1000);
    }

    /** The answer text, or null. Call off the main thread. */
    static String fetch(String overpassQuery) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url(overpassQuery)).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "Ember launcher");
            try {
                if (c.getResponseCode() != 200) return null;
                try (InputStream in = c.getInputStream()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    for (int n; (n = in.read(buf)) > 0; ) {
                        out.write(buf, 0, n);
                        if (out.size() > 29000) return null; // MiniJson's limit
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
