package app.ember.launcher;

/** Which apps get a live icon, and where the clock's hands point. Pure Java. */
final class Hands {
    private Hands() { }

    static final int NONE = 0, CALENDAR = 1, CLOCK = 2;

    private static final String[] CALENDARS = {"com.google.android.calendar", "com.samsung.android.calendar", "com.android.calendar",
        "org.fossify.calendar", "com.simplemobiletools.calendar.pro", "ws.xsoh.etar", "com.microsoft.office.outlook.calendar"};
    private static final String[] CLOCKS = {"com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
        "org.fossify.clock", "com.simplemobiletools.clock", "com.oneplus.deskclock", "com.huawei.deskclock"};

    static int kind(String packageName) {
        if (packageName == null) return NONE;
        for (String p : CALENDARS) if (p.equals(packageName)) return CALENDAR;
        for (String p : CLOCKS) if (p.equals(packageName)) return CLOCK;
        return NONE;
    }

    /** Degrees clockwise from twelve o'clock. */
    static float hour(int hour, int minute) { return (hour % 12) * 30f + minute * 0.5f; }

    static float minute(int minute, int second) { return minute * 6f + second * 0.1f; }
}
