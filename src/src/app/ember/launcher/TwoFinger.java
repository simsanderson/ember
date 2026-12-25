package app.ember.launcher;

/** Tells a two-finger swipe up or down from a pinch or a rotation. Pure Java. */
final class TwoFinger {
    private TwoFinger() { }

    /** -1 for up, 1 for down, 0 for neither. Moves are the average of both fingers; spread is how far apart they ended against how far at the start. */
    static int swipe(float dx, float dy, float spread, float minimum) {
        if (Math.abs(dy) < minimum || Math.abs(dy) < Math.abs(dx) * 1.6f) return 0;
        if (spread < 0.8f || spread > 1.25f) return 0; // the fingers moved together, not apart
        return dy < 0 ? -1 : 1;
    }
}
