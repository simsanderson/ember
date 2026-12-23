package app.ember.launcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Scores apps from launch events. Pure Java so it can be tested off-device. */
final class Ranker {
    static final long DAY = 86_400_000L;

    static final class Event {
        final String key; final long time; final int hour;
        Event(String key, long time, int hour) { this.key = key; this.time = time; this.hour = hour; }
    }

    /** What a moment is worth now: half as much for every half-life that has passed. */
    static double fade(long time, long now, double halfLifeDays) {
        return Math.pow(0.5, Math.max(0, now - time) / (double) DAY / halfLifeDays);
    }

    /** Recent events count more (by the half-life); events near this hour count up to 3x. */
    static Map<String, Double> score(List<Event> events, long now, int hourNow, double halfLifeDays) {
        Map<String, Double> out = new HashMap<String, Double>();
        int today = dayKind(now);
        for (Event e : events) {
            int d = Math.abs(e.hour - hourNow);
            d = Math.min(d, 24 - d);
            double near = Math.max(0, 1 - d / 3.0);
            double s = fade(e.time, now, halfLifeDays) * (1 + 2 * near);
            if (dayKind(e.time) == today) s *= 1.5; // Sundays look like other Sundays
            Double old = out.get(e.key);
            out.put(e.key, old == null ? s : old + s);
        }
        return out;
    }

    /** 0 for work days, 1 Saturday, 2 Sunday. */
    static int dayKind(long time) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(time);
        int d = c.get(java.util.Calendar.DAY_OF_WEEK);
        return d == java.util.Calendar.SATURDAY ? 1 : d == java.util.Calendar.SUNDAY ? 2 : 0;
    }

    /** Blends recent opens with total screen time, each scaled to 0..1. */
    static Map<String, Double> blend(Map<String, Double> opens, Map<String, Double> millis) {
        double maxOpen = 0, maxTime = 0;
        for (double v : opens.values()) maxOpen = Math.max(maxOpen, v);
        for (double v : millis.values()) maxTime = Math.max(maxTime, v);
        Map<String, Double> out = new HashMap<String, Double>();
        for (Map.Entry<String, Double> e : opens.entrySet()) out.put(e.getKey(), 0.65 * e.getValue() / maxOpen);
        for (Map.Entry<String, Double> e : millis.entrySet()) {
            if (e.getValue() < 60_000) continue; // under a minute is noise
            Double old = out.get(e.getKey());
            out.put(e.getKey(), (old == null ? 0 : old) + 0.35 * Math.sqrt(e.getValue() / maxTime));
        }
        return out;
    }

    static List<String> top(final Map<String, Double> scores, int n) {
        List<String> keys = new ArrayList<String>(scores.keySet());
        Collections.sort(keys, new Comparator<String>() {
            public int compare(String a, String b) {
                int c = Double.compare(scores.get(b), scores.get(a));
                return c != 0 ? c : a.compareTo(b);
            }
        });
        return new ArrayList<String>(keys.subList(0, Math.min(n, keys.size())));
    }
}
