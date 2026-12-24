package app.ember.launcher;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** Writes folders, dock, built widgets and settings to a file, and reads them back. */
final class Backup {
    /** A copy to hand to someone else: leaves out the people and searches that are yours. */
    private static final String[] DEVICE_KEYS = {"autoBackupTree", "autoBackupAt", "ghAt", "ghSeen", "ghSkip", "ghRemind", "sayUrl", "webShortcuts", "crashShare"};

    static String share(SharedPreferences prefs) throws JSONException {
        JSONObject all = new JSONObject(write(prefs));
        JSONObject v = all.getJSONObject("values");
        java.util.List<String> drop = new java.util.ArrayList<String>();
        for (Iterator<String> it = v.keys(); it.hasNext(); ) {
            String k = it.next();
            if (k.equals("favPeople") || k.equals("crashShare") || k.equals("privateApps") || k.equals("history") || k.equals("sharedNotes")
                    || k.startsWith("habit") || k.startsWith("count") || k.startsWith("picked:") || k.startsWith("nick:") || k.startsWith("card:")
                    || k.equals("dailyCache") || k.equals("updateSeen")) drop.add(k);
        }
        for (String k : drop) v.remove(k);
        for (String key : new String[] {"widgets", "other:widgets"}) { // cards you built hold your own notes and lists
            if (!v.has(key)) continue;
            StringBuilder keep = new StringBuilder();
            for (String w : v.getJSONObject(key).getString("v").split(";")) if (!w.isEmpty() && !w.startsWith("-")) keep.append(w).append(';');
            v.getJSONObject(key).put("v", keep.toString());
        }
        return all.toString();
    }

    /** A backup that also holds the pictures chosen for single screens. */
    static String write(SharedPreferences prefs, JSONObject files) throws JSONException {
        JSONObject all = new JSONObject(write(prefs));
        if (files != null && files.length() > 0) all.put("files", files);
        return all.toString();
    }

    /** The screen pictures in a backup, or null if it has none. */
    static JSONObject files(String text) {
        try {
            return new JSONObject(text).optJSONObject("files");
        } catch (JSONException e) {
            return null;
        }
    }

    static String write(SharedPreferences prefs) throws JSONException {
        JSONObject values = new JSONObject();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            if (e.getKey().startsWith("pending") || e.getKey().startsWith("wx") || e.getKey().startsWith("autoBackup")
                    || e.getKey().equals("layoutHistory") || e.getKey().equals("recentSearches")) continue; // no location in backups
            Object v = e.getValue();
            String type = v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Set ? "set" : "s";
            if (v instanceof Set) v = new JSONArray((Set<?>) v);
            values.put(e.getKey(), new JSONObject().put("t", type).put("v", v));
        }
        return new JSONObject().put("ember", 1).put("values", values).toString();
    }

    /** Widgets from other apps are tied to this install, so the ones already here are kept and the file's are skipped. */
    static void read(SharedPreferences prefs, String text) throws JSONException {
        JSONObject file = new JSONObject(text);
        if (file.getInt("ember") != 1) throw new JSONException("Not an Ember backup");
        JSONObject values = file.getJSONObject("values");
        StringBuilder real = new StringBuilder();
        for (String w : prefs.getString("widgets", "").split(";")) {
            if (!w.isEmpty() && !w.startsWith("-")) real.append(w).append(';');
        }
        String history = prefs.getString("layoutHistory", "[]"); // stays with this phone
        SharedPreferences.Editor out = prefs.edit().clear().putString("layoutHistory", history);
        // These stay as they are on this phone: where updates, lines and backups come from, and what is sent out.
        for (String keepKey : DEVICE_KEYS) {
            Object now = prefs.getAll().get(keepKey);
            if (now instanceof String) out.putString(keepKey, (String) now);
            else if (now instanceof Long) out.putLong(keepKey, (Long) now);
            else if (now instanceof Integer) out.putInt(keepKey, (Integer) now);
        }
        String widgets = "";
        for (Iterator<String> it = values.keys(); it.hasNext(); ) {
            String k = it.next();
            if (java.util.Arrays.asList(DEVICE_KEYS).contains(k)) continue;
            JSONObject o = values.getJSONObject(k);
            String t = o.getString("t");
            if (k.equals("widgets")) widgets = o.getString("v");
            else if (k.equals("other:widgets")) continue;
            else if (t.equals("b")) out.putBoolean(k, o.getBoolean("v"));
            else if (t.equals("i")) out.putInt(k, o.getInt("v"));
            else if (t.equals("l")) out.putLong(k, o.getLong("v"));
            else if (t.equals("set")) {
                Set<String> s = new HashSet<String>();
                JSONArray a = o.getJSONArray("v");
                for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
                out.putStringSet(k, s);
            } else out.putString(k, o.getString("v"));
        }
        StringBuilder all = new StringBuilder(real);
        for (String w : widgets.split(";")) if (w.startsWith("-")) all.append(w).append(';');
        // The same goes for the layout kept for a folding phone's other screen.
        StringBuilder other = new StringBuilder();
        if (values.has("other:widgets")) {
            for (String w : values.getJSONObject("other:widgets").getString("v").split(";")) if (w.startsWith("-")) other.append(w).append(';');
            out.putString("other:widgets", other.toString());
        }
        out.putString("widgets", all.toString()).apply();
    }
}
