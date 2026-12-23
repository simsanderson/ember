package app.ember.launcher;

import java.util.HashMap;
import java.util.Map;

/** A daily screen-time goal: how much of today's allowance is left, and the days that count toward it. Pure Java. */
final class Goal {
    private Goal() { }

    /** Days since Monday, 0 to 6, for a day number counted from 1 January 1970 (a Thursday). */
    static int weekDay(long day) { return (int) (((day + 3) % 7 + 7) % 7); }

    /** Today's allowance: what is left of the week's total (goal times seven) after earlier days, shared over the days still to go. */
    static int allowance(int goal, int usedBefore, int weekDay) {
        return Math.max(0, (goal * 7 - usedBefore) / (7 - weekDay));
    }

    static String span(int min) {
        min = Math.max(0, min);
        return min < 60 ? min + " min" : min % 60 == 0 ? min / 60 + " h" : min / 60 + " h " + min % 60 + " min";
    }

    static String left(int allowance, int used) {
        int d = allowance - used;
        return d >= 0 ? span(d) + " left" : span(-d) + " over";
    }

    /** A goal a little under what you really use, rounded to five minutes. 0 when there is nothing to go on. */
    static int suggest(int average) {
        return average <= 0 ? 0 : Math.max(15, (int) Math.round(average * 0.9 / 5) * 5);
    }

    /** "day:minutes;day:minutes". */
    static Map<Long, Integer> parse(String s) {
        Map<Long, Integer> out = new HashMap<Long, Integer>();
        for (String part : s.split(";")) {
            int c = part.indexOf(':');
            if (c < 1) continue;
            try {
                out.put(Long.parseLong(part.substring(0, c)), Integer.parseInt(part.substring(c + 1)));
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    /** Keeps the last 60 days. */
    static String format(Map<Long, Integer> m, long today) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<Long, Integer> e : m.entrySet()) {
            if (today - e.getKey() > 60) continue;
            b.append(b.length() == 0 ? "" : ";").append(e.getKey()).append(':').append(e.getValue());
        }
        return b.toString();
    }

    /** Whole days up to yesterday, counting back, that stayed at or under the goal. A day with no record ends the run. */
    static int streak(Map<Long, Integer> m, long today, int goal) {
        if (goal <= 0) return 0;
        int n = 0;
        for (long d = today - 1; d > today - 60; d--) {
            Integer v = m.get(d);
            if (v == null || v > goal) break;
            n++;
        }
        return n;
    }

    /** The run of days in a row after one more tap today: last is the ISO date of the previous tap, or "". */
    static int nextStreak(String last, String today, int streak) {
        if (today.equals(last)) return Math.max(1, streak);
        try {
            if (!last.isEmpty() && java.time.LocalDate.parse(last).plusDays(1).equals(java.time.LocalDate.parse(today))) return Math.max(0, streak) + 1;
        } catch (java.time.format.DateTimeParseException ignored) { }
        return 1;
    }

    /** The run still counting today: kept if the last tap was today or yesterday, otherwise over. */
    static int liveStreak(String last, String today, int streak) {
        try {
            if (last.isEmpty()) return 0;
            long gap = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(last), java.time.LocalDate.parse(today));
            return gap == 0 || gap == 1 ? streak : 0;
        } catch (java.time.format.DateTimeParseException e) {
            return 0;
        }
    }

    /** "day,minutes" lines with ISO dates, oldest first, for a spreadsheet. */
    static String csv(Map<Long, Integer> m) {
        java.util.TreeMap<Long, Integer> sorted = new java.util.TreeMap<Long, Integer>(m);
        StringBuilder b = new StringBuilder("date,counted_minutes\n");
        for (Map.Entry<Long, Integer> e : sorted.entrySet()) b.append(java.time.LocalDate.ofEpochDay(e.getKey())).append(',').append(e.getValue()).append('\n');
        return b.toString();
    }

    /** The average over the days from through to that have a record, or -1 if none do. */
    static int average(Map<Long, Integer> m, long from, long to) {
        long sum = 0;
        int n = 0;
        for (long d = from; d <= to; d++) {
            Integer v = m.get(d);
            if (v == null) continue;
            sum += v;
            n++;
        }
        return n == 0 ? -1 : (int) (sum / n);
    }
}
