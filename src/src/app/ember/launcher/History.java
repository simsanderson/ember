package app.ember.launcher;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Snapshots of how home was arranged, taken just before it changes, so you can go back. */
final class History {
    static final int KEEP = 12;
    private static final String PREF = "layoutHistory";
    private static final String[] KEYS = {"homePins", "dock", "hidden", "widgets", "screens", "appPages"};

    static final class Entry {
        final long time; final String why; final boolean open; final JSONObject values;
        Entry(long time, String why, boolean open, JSONObject values) {
            this.time = time; this.why = why; this.open = open; this.values = values;
        }
    }

    interface Widgets { boolean exists(int id); }

    private static boolean layout(String k) {
        if (k.startsWith("page:") || k.startsWith("card:")) return true;
        for (String s : KEYS) if (s.equals(k)) return true;
        return false;
    }

    private static JSONObject snapshot(SharedPreferences p) throws JSONException {
        JSONObject out = new JSONObject();
        for (Map.Entry<String, ?> e : new java.util.TreeMap<String, Object>(p.getAll()).entrySet()) {
            if (!layout(e.getKey())) continue;
            Object v = e.getValue();
            out.put(e.getKey(), v instanceof Set ? new JSONArray(new java.util.TreeSet<Object>((Set<?>) v)) : v);
        }
        return out;
    }

    /** Remembers the arrangement as it is now, unless that's already the newest one kept. */
    static void keep(SharedPreferences p, String why, boolean open) {
        try {
            JSONObject now = snapshot(p);
            JSONArray old = new JSONArray(p.getString(PREF, "[]"));
            if (old.length() > 0 && same(old.getJSONObject(0).getJSONObject("v"), now)) return;
            JSONArray all = new JSONArray().put(new JSONObject().put("at", System.currentTimeMillis())
                    .put("why", why).put("open", open).put("v", now));
            for (int i = 0; i < old.length() && all.length() < KEEP; i++) all.put(old.get(i));
            p.edit().putString(PREF, all.toString()).apply();
        } catch (JSONException e) {
            p.edit().remove(PREF).apply(); // a damaged history is no use to anyone
        }
    }

    private static boolean same(JSONObject a, JSONObject b) throws JSONException {
        if (a.length() != b.length()) return false;
        for (java.util.Iterator<String> it = a.keys(); it.hasNext(); ) {
            String k = it.next();
            if (!b.has(k) || !String.valueOf(a.get(k)).equals(String.valueOf(b.get(k)))) return false;
        }
        return true;
    }

    static List<Entry> list(SharedPreferences p) {
        List<Entry> out = new ArrayList<Entry>();
        try {
            JSONArray all = new JSONArray(p.getString(PREF, "[]"));
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.getJSONObject(i);
                out.add(new Entry(o.getLong("at"), o.getString("why"), o.getBoolean("open"), o.getJSONObject("v")));
            }
        } catch (JSONException ignored) { }
        return out;
    }

    /** Puts an arrangement back. Widgets from other apps return only if Android still has them. */
    static void restore(SharedPreferences p, Entry to, boolean open, Widgets widgets) {
        keep(p, "before going back", open);
        SharedPreferences.Editor e = p.edit();
        for (String k : p.getAll().keySet()) if (layout(k)) e.remove(k);
        try {
            for (java.util.Iterator<String> it = to.values.keys(); it.hasNext(); ) {
                String k = it.next();
                Object v = to.values.get(k);
                if (k.equals("widgets")) {
                    StringBuilder kept = new StringBuilder();
                    for (String item : String.valueOf(v).split(";")) {
                        if (item.isEmpty()) continue;
                        int id = Integer.parseInt(item.substring(0, item.indexOf(',')));
                        if (id < 0 || widgets.exists(id)) kept.append(item).append(';');
                    }
                    e.putString(k, kept.toString());
                } else if (v instanceof Integer) {
                    e.putInt(k, (Integer) v);
                } else if (v instanceof JSONArray) {
                    Set<String> s = new java.util.HashSet<String>();
                    for (int i = 0; i < ((JSONArray) v).length(); i++) s.add(((JSONArray) v).getString(i));
                    e.putStringSet(k, s);
                } else {
                    e.putString(k, String.valueOf(v));
                }
            }
        } catch (JSONException bad) {
            return;
        }
        e.apply();
    }
}
