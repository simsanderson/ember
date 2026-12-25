package app.ember.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Folding phones: one home layout for both screens, or one each. The one in use always sits under the
 * ordinary setting names; the other waits under "other:". Changing screens swaps them.
 */
final class Layouts {
    private static final String[] KEYS = {"homePins", "dock", "hidden", "count", "columns", "drawerColumns", "homeStyle",
        "density", "iconSize", "widgets", "screens", "appPages"};

    /** The big inner screen, whichever way up. */
    static boolean open(Context c) { return c.getResources().getConfiguration().smallestScreenWidthDp >= 560; }

    static boolean separate(SharedPreferences p) { return p.getBoolean("splitLayouts", false); }

    private static boolean layout(String k) {
        if (k.startsWith("page:") || k.startsWith("pageCols:")) return true;
        for (String s : KEYS) if (s.equals(k)) return true;
        return false;
    }

    /** Call before showing anything: brings in the layout that belongs to this screen. */
    static void sync(SharedPreferences p, boolean open) {
        int now = open ? 1 : 0;
        if (!separate(p) || p.getInt("profile", now) == now) return;
        Map<String, ?> all = p.getAll();
        SharedPreferences.Editor e = p.edit();
        List<String> names = new ArrayList<String>();
        for (String k : all.keySet()) {
            String bare = k.startsWith("other:") ? k.substring(6) : k;
            if (layout(bare) && !names.contains(bare)) names.add(bare);
        }
        for (String k : names) {
            put(e, k, all.get("other:" + k));
            put(e, "other:" + k, all.get(k));
        }
        e.putInt("profile", now).apply();
    }

    /** Starts keeping two layouts. The other screen begins as a copy of this one, the first time. */
    static void split(SharedPreferences p, boolean open) {
        SharedPreferences.Editor e = p.edit().putBoolean("splitLayouts", true).putInt("profile", open ? 1 : 0);
        if (!p.getBoolean("otherMade", false)) {
            int card = p.getInt("cardId", 0);
            for (Map.Entry<String, ?> v : p.getAll().entrySet()) {
                String k = v.getKey();
                // Columns and counts are left to suit the other screen's size.
                if (!layout(k) || k.equals("widgets") || k.equals("columns") || k.equals("drawerColumns") || k.equals("count")) continue;
                put(e, "other:" + k, v.getValue());
            }
            // Ember's own cards are copied. Another app's widget can only exist in one place.
            StringBuilder cards = new StringBuilder();
            for (String item : p.getString("widgets", "").split(";")) {
                if (!item.startsWith("-")) continue;
                int comma = item.indexOf(',');
                String spec = p.getString("card:" + item.substring(0, comma), null);
                if (spec == null) continue;
                card--;
                e.putString("card:" + card, spec);
                cards.append(card).append(item.substring(comma)).append(';');
            }
            e.putString("other:widgets", cards.toString()).putInt("cardId", card).putBoolean("otherMade", true);
        }
        e.apply();
    }

    /**
     * A ready-made layout for the open Fold: its own home apart from the folded one, two pages side by side, a taskbar,
     * six icons across, and the first screen filled with weather, the day's digest, a focus timer and battery.
     * Call it while the phone is open. Cards are only added if the first screen is empty.
     */
    static void starter(SharedPreferences p) {
        split(p, true);
        SharedPreferences.Editor e = p.edit().putBoolean("sideBySide", true).putInt("dockMode", 2).putInt("columns", 6)
                .putInt("drawerColumns", 6).putInt("screens", Math.max(1, p.getInt("screens", 1)));
        String have = p.getString("widgets", "");
        boolean empty = true;
        for (String item : have.split(";")) {
            String[] f = item.split(",");
            if (f.length > 1 && f[1].equals("1")) empty = false;
        }
        if (empty) {
            int id = p.getInt("cardId", 0);
            String[][] cards = {{"weather", "180"}, {"digest", "150"}, {"pomodoro", "130"}, {"battery", "135"}};
            StringBuilder all = new StringBuilder(have);
            for (String[] c : cards) {
                id--;
                e.putString("card:" + id, "{\"type\":\"" + c[0] + "\"}");
                all.append(id).append(",1,").append(c[1]).append(",4,0,0,-1;");
            }
            e.putString("widgets", all.toString()).putInt("cardId", id);
        }
        e.apply();
    }

    /** Both screens show what this one shows. The other layout is kept in case you split again. */
    static void mirror(SharedPreferences p) { p.edit().putBoolean("splitLayouts", false).apply(); }

    @SuppressWarnings("unchecked")
    private static void put(SharedPreferences.Editor e, String k, Object v) {
        if (v == null) e.remove(k);
        else if (v instanceof String) e.putString(k, (String) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Long) e.putLong(k, (Long) v);
        else if (v instanceof Set) e.putStringSet(k, (Set<String>) v);
    }
}
