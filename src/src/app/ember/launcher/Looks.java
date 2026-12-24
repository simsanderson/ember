package app.ember.launcher;

import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Saved looks: the colours, clock, icons and picture choices under a name, switched by hand or by the hour. */
final class Looks {
    private Looks() { }

    static final String[] KEYS = {"accentChoice", "iconTint", "iconShape", "monoIcons", "emberIcons", "clockStyle", "clockFormat", "labelSize",
        "density", "iconSize", "textSize", "reduceMotion", "headerStyle", "headerBackdrop", "homeStyle", "dockShow", "dailyLine",
        "bg", "sources", "repo", "quietOn", "focusWhen", "focusApps", "pauseApps", "pageFx", "bounce", "labelFont", "theme", "haptics",
        "folderCover", "folderOpen", "liveIcons", "packTile", "packClip", "arrive", "screensOff", "dockStyle", "dockCorners", "dockInfo"};

    static List<String> names(SharedPreferences p) {
        List<String> out = new ArrayList<String>();
        for (String n : p.getString("lookNames", "").split("\n")) if (!n.isEmpty()) out.add(n);
        return out;
    }

    static void save(SharedPreferences p, String name) {
        name = name.trim().replace('\n', ' ');
        if (name.isEmpty()) return;
        Map<String, ?> all = p.getAll();
        JSONObject o = new JSONObject();
        try {
            for (String k : KEYS) {
                Object v = all.get(k);
                if (v == null) continue;
                String t = v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Float ? "f" : "s";
                o.put(k, new JSONObject().put("t", t).put("v", v));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        List<String> names = names(p);
        if (!names.contains(name)) names.add(name);
        p.edit().putString("look:" + name, o.toString()).putString("lookNames", join(names)).apply();
    }

    static boolean apply(SharedPreferences p, String name) {
        String saved = p.getString("look:" + name, null);
        if (saved == null) return false;
        try {
            JSONObject o = new JSONObject(saved);
            SharedPreferences.Editor e = p.edit();
            for (Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                if (!Arrays.asList(KEYS).contains(k) && !k.equals("columns") && !k.equals("dockMax") && !k.equals("dockMode")) continue; // only what a look is made of
                JSONObject v = o.getJSONObject(k);
                String t = v.getString("t");
                if (t.equals("b")) e.putBoolean(k, v.getBoolean("v"));
                else if (t.equals("i")) e.putInt(k, v.getInt("v"));
                else if (t.equals("l")) e.putLong(k, v.getLong("v"));
                else if (t.equals("f")) e.putFloat(k, (float) v.getDouble("v"));
                else e.putString(k, v.getString("v"));
            }
            e.apply();
            return true;
        } catch (JSONException bad) {
            return false;
        }
    }

    /** What a shared look carries: colours, icons and layout. Never pictures, apps or anything personal. */
    private static final java.util.Set<String> NOT_SHARED = new java.util.HashSet<String>(Arrays.asList(
            "bg", "sources", "repo", "quietOn", "focusWhen", "focusApps", "pauseApps", "dailyLine", "screensOff"));

    /** Every key a look can hold. */
    static java.util.Set<String> settingKeys() {
        java.util.Set<String> s = new java.util.HashSet<String>(Arrays.asList(KEYS));
        s.addAll(Arrays.asList("columns", "dockMax", "dockMode"));
        return s;
    }

    /** Saves a new look made of these settings, under a name that isn't taken. Returns the name. */
    static String create(SharedPreferences p, String base, java.util.Map<String, Integer> set) {
        try {
            JSONObject o = new JSONObject();
            for (java.util.Map.Entry<String, Integer> e : set.entrySet()) {
                boolean bool = Assist.isBool(e.getKey());
                o.put(e.getKey(), new JSONObject().put("t", bool ? "b" : "i").put("v", bool ? (Object) Boolean.valueOf(e.getValue() != 0) : (Object) e.getValue()));
            }
            List<String> names = names(p);
            String name = base;
            for (int n = 2; names.contains(name); n++) name = base + " " + n;
            names.add(name);
            p.edit().putString("look:" + name, o.toString()).putString("lookNames", join(names)).apply();
            return name;
        } catch (JSONException e) {
            return null;
        }
    }

    /** The look as a line of text to send to someone, or null if it isn't saved. */
    static String share(SharedPreferences p, String name) {
        String saved = p.getString("look:" + name, null);
        if (saved == null) return null;
        try {
            JSONObject in = new JSONObject(saved), out = new JSONObject();
            for (Iterator<String> it = in.keys(); it.hasNext(); ) {
                String k = it.next();
                if (!NOT_SHARED.contains(k) && Arrays.asList(KEYS).contains(k)) out.put(k, in.get(k));
            }
            for (String extra : new String[] {"columns", "dockMax", "dockMode"}) {
                Object v = p.getAll().get(extra);
                if (v instanceof Integer) out.put(extra, new JSONObject().put("t", "i").put("v", v));
            }
            return LookCode.pack(name, out.toString());
        } catch (JSONException e) {
            return null;
        }
    }

    /** Saves a look someone sent. Returns the name it was saved under, or null if the text isn't a look. */
    static String receive(SharedPreferences p, String code) {
        String[] got = LookCode.unpack(code);
        if (got == null) return null;
        try {
            JSONObject in = new JSONObject(got[1]), out = new JSONObject();
            for (Iterator<String> it = in.keys(); it.hasNext(); ) {
                String k = it.next();
                if (NOT_SHARED.contains(k)) continue;
                if (!Arrays.asList(KEYS).contains(k) && !k.equals("columns") && !k.equals("dockMax") && !k.equals("dockMode")) continue;
                JSONObject v = in.getJSONObject(k);
                String t = v.getString("t");
                if (!(t.equals("b") || t.equals("i") || t.equals("s")) || v.length() != 2) continue;
                Object val = v.get("v");
                if (t.equals("b") ? !(val instanceof Boolean) : t.equals("i") ? !(val instanceof Integer) : !(val instanceof String && ((String) val).length() < 200)) continue;
                out.put(k, v);
            }
            if (out.length() == 0) return null;
            String base = got[0].isEmpty() ? "Shared look" : got[0], name = base;
            List<String> names = names(p);
            for (int n = 2; names.contains(name); n++) name = base + " " + n;
            names.add(name);
            p.edit().putString("look:" + name, out.toString()).putString("lookNames", join(names)).apply();
            return name;
        } catch (JSONException e) {
            return null;
        }
    }

    static void delete(SharedPreferences p, String name) {
        List<String> names = names(p);
        names.remove(name);
        SharedPreferences.Editor e = p.edit().remove("look:" + name).remove("lookWhen:" + name).remove("lookWifi:" + name).putString("lookNames", join(names));
        if (name.equals(p.getString("lookDay", ""))) e.remove("lookDay");
        if (name.equals(p.getString("lookNight", ""))) e.remove("lookNight");
        e.apply();
    }

    /** The look that belongs to this hour, or "" when none is set. */
    static String wanted(SharedPreferences p, int hour) {
        return wanted(p, hour, java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK));
    }

    /** A look with its own days and hours wins; otherwise the day look or the night look. */
    static String wanted(SharedPreferences p, int hour, int dayOfWeek) {
        if (!p.getBoolean("lookAuto", false)) return "";
        for (String name : names(p)) {
            int when = p.getInt("lookWhen:" + name, 0);
            if (when > 0 && Schedule.shows(when, dayOfWeek, hour)) return name;
        }
        int from = p.getInt("lookFrom", 20), to = p.getInt("lookTo", 7);
        boolean night = from < to ? hour >= from && hour < to : hour >= from || hour < to;
        String name = p.getString(night ? "lookNight" : "lookDay", "");
        return p.getString("look:" + name, null) == null ? "" : name;
    }

    /** The look tied to the Wi-Fi network the phone is on, or "". */
    static String byNetwork(SharedPreferences p, String ssid) {
        if (ssid == null || ssid.isEmpty()) return "";
        for (String name : names(p)) if (ssid.equals(p.getString("lookWifi:" + name, ""))) return name;
        return "";
    }

    static boolean auto(SharedPreferences p, int hour) { return auto(p, hour, ""); }

    /** Switches to the look for this network or hour if it isn't the one in use. True when something changed. */
    static boolean auto(SharedPreferences p, int hour, String ssid) {
        String w = byNetwork(p, ssid);
        if (w.isEmpty()) w = wanted(p, hour);
        if (w.isEmpty() || w.equals(p.getString("lookNow", ""))) return false;
        boolean ok = apply(p, w);
        p.edit().putString("lookNow", w).apply();
        return ok;
    }

    private static String join(List<String> l) {
        StringBuilder s = new StringBuilder();
        for (String x : l) s.append(s.length() == 0 ? "" : "\n").append(x);
        return s.toString();
    }
}
