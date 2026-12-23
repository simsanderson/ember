package app.ember.launcher;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Things typed into search that are a job to do: a timer, an alarm, a phone number. Pure Java. */
final class Commands {
    private static final String UNIT = "(hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)";
    private static final String SPAN = "((?:\\d{1,4}\\s*" + UNIT + "?\\s*)+)";
    private static final Pattern TIMER = Pattern.compile("(?:set\\s+)?(?:a\\s+)?timer(?:\\s+for)?\\s+" + SPAN + "|" + SPAN + "\\s*timer");
    private static final Pattern PART = Pattern.compile("(\\d{1,4})\\s*" + UNIT + "?");
    private static final Pattern ALARM = Pattern.compile(
            "(?:set\\s+)?(?:an\\s+)?(?:alarm|wake(?:\\s+me)?(?:\\s+up)?)(?:\\s+for|\\s+at)?\\s+(\\d{1,2})(?::?(\\d{2}))?\\s*(am|pm|a|p)?");

    /** Length in seconds, or 0 if this isn't asking for a timer. A bare number means minutes. */
    static int timer(String typed) {
        Matcher m = TIMER.matcher(typed.trim().toLowerCase(Locale.ROOT));
        if (!m.matches()) return 0;
        Matcher part = PART.matcher(m.group(1) != null ? m.group(1) : m.group(3));
        long total = 0;
        while (part.find()) {
            String unit = part.group(2) == null ? "m" : part.group(2);
            total += Long.parseLong(part.group(1)) * (unit.startsWith("h") ? 3600 : unit.startsWith("s") ? 1 : 60);
        }
        return total > 0 && total <= 86400 ? (int) total : 0; // the clock app's limit is a day
    }

    /** {hour 0-23, minute}, or null. */
    static int[] alarm(String typed) {
        Matcher m = ALARM.matcher(typed.trim().toLowerCase(Locale.ROOT));
        if (!m.matches()) return null;
        int hour = Integer.parseInt(m.group(1)), minute = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        String half = m.group(3);
        if (minute > 59) return null;
        if (half != null) {
            if (hour < 1 || hour > 12) return null;
            hour = hour % 12 + (half.startsWith("p") ? 12 : 0);
        }
        return hour < 24 ? new int[] {hour, minute} : null;
    }

    /** The number to ring, or null if this doesn't look like one. */
    static String phone(String typed) {
        String t = typed.trim();
        if (!t.matches("\\+?[0-9 ().\\-]+")) return null;
        String digits = t.replaceAll("[^0-9]", "");
        if (digits.length() < 7 || digits.length() > 15) return null;
        return (t.startsWith("+") ? "+" : "") + digits;
    }

    static String length(int seconds) {
        int h = seconds / 3600, m = seconds % 3600 / 60, s = seconds % 60;
        return ((h > 0 ? h + " hr " : "") + (m > 0 ? m + " min " : "") + (s > 0 ? s + " sec" : "")).trim();
    }
}
