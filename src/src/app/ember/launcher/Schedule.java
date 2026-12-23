package app.ember.launcher;

import java.util.Calendar;

/** When a widget is on show, which is how home can differ between Sunday, work days and evenings. */
final class Schedule {
    static final String[] NAMES = {"Always", "Sundays", "Monday to Friday", "Saturday and Sunday", "Mornings (5 to noon)", "Evenings (5 pm on)"};

    static boolean shows(int when, int dayOfWeek, int hour) {
        boolean weekend = dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY;
        switch (when) {
            case 1: return dayOfWeek == Calendar.SUNDAY;
            case 2: return !weekend;
            case 3: return weekend;
            case 4: return hour >= 5 && hour < 12;
            case 5: return hour >= 17;
            default: return true;
        }
    }
}
