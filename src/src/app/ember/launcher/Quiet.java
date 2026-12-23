package app.ember.launcher;

/** Quiet hours: whether an hour of the day falls in a window that may cross midnight. Pure Java. */
final class Quiet {
    private Quiet() { }

    /** From (inclusive) to to (exclusive), both 0 to 23. Equal hours mean never. */
    static boolean active(int hour, int from, int to) {
        if (from == to) return false;
        return from < to ? hour >= from && hour < to : hour >= from || hour < to;
    }

    /** The hour quiet hours begin, when Ember suggests winding down. */
    static boolean windDown(int hour, int from) { return hour == from; }

    static String clock(int hour) {
        return (hour % 12 == 0 ? 12 : hour % 12) + (hour < 12 ? " am" : " pm");
    }
}
