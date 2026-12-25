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

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9-]{1,63}(?:\\.[A-Za-z0-9-]{1,63}){1,4}");
    private static final Pattern SITE = Pattern.compile("(?:https?://)?((?:[a-z0-9-]{1,63}\\.){1,4}(?:com|org|net|io|app|dev|co|uk|de|fr|es|it|nl|ca|au|nz|in|jp|edu|gov|me|tv|ai|xyz|info|us|eu|ch|se|no|fi|dk|be|at|pl|br|mx)(?:/[^\\s]*)?)");
    private static final Pattern PLACE = Pattern.compile("(?:maps?|near|nearby|directions? to|navigate to)\\s+(\\S.{1,60})");

    /** The address if the typed text is an email address, else null. */
    static String email(String typed) {
        String t = typed.trim();
        return EMAIL.matcher(t).matches() ? t : null;
    }

    /** A web address to open for typed text such as example.com or https://example.org/page, else null. */
    static String site(String typed) {
        String t = typed.trim();
        Matcher m = SITE.matcher(t.toLowerCase(Locale.ROOT));
        if (t.contains("@") || !m.matches()) return null;
        return (t.toLowerCase(Locale.ROOT).startsWith("http") ? "" : "https://") + t;
    }

    /** What to look for on a map from "map coffee" or "directions to the station", else null. */
    static String place(String typed) {
        Matcher m = PLACE.matcher(typed.trim().toLowerCase(Locale.ROOT));
        return m.matches() ? m.group(1).trim() : null;
    }

    /** The number to ring, or null if this doesn't look like one. */
    static String phone(String typed) {
        String t = typed.trim();
        if (!t.matches("\\+?[0-9 ().\\-]+")) return null;
        String digits = t.replaceAll("[^0-9]", "");
        if (digits.length() < 7 || digits.length() > 15) return null;
        return (t.startsWith("+") ? "+" : "") + digits;
    }

    /** True for "stopwatch" or "stop watch". */
    static boolean stopwatch(String typed) { return typed.trim().toLowerCase(Locale.ROOT).matches("(?:a\\s+)?stop\\s?watch"); }

    /** True for asking to scan a QR code: "qr", "qr code", "scan qr", "scan". */
    static boolean scan(String typed) { return typed.trim().toLowerCase(Locale.ROOT).matches("(?:scan\\s+)?(?:a\\s+)?(?:qr(?:\\s?code)?|barcode|scan(?:ner)?)(?:\\s+code)?"); }

    static String length(int seconds) {
        int h = seconds / 3600, m = seconds % 3600 / 60, s = seconds % 60;
        return ((h > 0 ? h + " hr " : "") + (m > 0 ? m + " min " : "") + (s > 0 ? s + " sec" : "")).trim();
    }
}
