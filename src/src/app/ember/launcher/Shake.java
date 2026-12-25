package app.ember.launcher;

/** Spots a shake from accelerometer readings: three hard jolts close together. Pure Java. */
final class Shake {
    private long first, last;
    private int jolts;

    /** Feed each reading (m/s² on three axes, in milliseconds). True once when a shake has happened. */
    boolean feed(long now, float x, float y, float z) {
        double g = Math.sqrt(x * x + y * y + z * z) / 9.81;
        if (g < 2.4 || now - last < 120) return false; // not hard enough, or still the same jolt
        last = now;
        if (jolts == 0 || now - first > 900) { first = now; jolts = 1; return false; }
        jolts++;
        if (jolts < 3) return false;
        jolts = 0;
        first = now + 1500; // ignore the aftershocks
        return true;
    }
}
