package app.ember.launcher;

/** Wording for the Sunday summary of screen time. Pure Java. */
final class Weekly {
    private Weekly() { }

    static String span(long ms) {
        long m = ms / 60000;
        return m < 1 ? "under a minute" : m < 60 ? m + " min" : m / 60 + " h " + m % 60 + " min";
    }

    /** How this week compares with the one before, or "" if there is too little to compare. */
    static String change(long cur, long prev) {
        if (prev < 10 * 60000L) return "";
        int pct = (int) Math.round((cur - prev) * 100.0 / prev);
        if (Math.abs(pct) < 5) return "about the same as the week before";
        return (pct > 0 ? "up " : "down ") + Math.abs(pct) + "% on the week before";
    }

    /** Sunday (1) from 6 pm, once per week. */
    static boolean due(int dayOfWeek, int hour, String doneKey, String thisWeekKey) {
        return dayOfWeek == 1 && hour >= 18 && !thisWeekKey.equals(doneKey);
    }
}
