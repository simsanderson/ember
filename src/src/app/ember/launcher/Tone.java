package app.ember.launcher;

/** Whether a picture is dark or light overall, so the home screen can keep to one or the other. */
final class Tone {
    private Tone() { }

    static final int ANY = 0, DARK = 1, LIGHT = 2;

    /** Average brightness, 0 (black) to 255 (white), of a list of ARGB pixels. */
    static int mean(int[] argb) {
        if (argb == null || argb.length == 0) return -1;
        long sum = 0;
        for (int p : argb) sum += (299 * ((p >> 16) & 255) + 587 * ((p >> 8) & 255) + 114 * (p & 255)) / 1000;
        return (int) (sum / argb.length);
    }

    /** Pictures in the middle suit neither choice. An unreadable picture (-1) is let through. */
    static boolean fits(int mode, int mean) {
        if (mode == ANY || mean < 0) return true;
        return mode == DARK ? mean < 100 : mean >= 125;
    }
}
