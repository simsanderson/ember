package app.ember.launcher;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Answers typed into search that need no network: coins, dice, random numbers, days to a date, the time elsewhere. Pure Java. */
final class Answers {
    private Answers() { }

    private static final Pattern COIN = Pattern.compile("(?:flip|toss)\\s+(?:a\\s+)?coin|coin\\s+(?:flip|toss)");
    private static final Pattern DICE = Pattern.compile("roll\\s+(?:(?:a|an)\\s+)?(?:(\\d{0,2})d(\\d{1,4})|die|dice)");
    private static final Pattern RANDOM = Pattern.compile("random\\s+(?:number\\s+)?(?:from\\s+|between\\s+)?(\\d{1,9})\\s*(?:to|and|-)\\s*(\\d{1,9})");
    private static final Pattern DAYS = Pattern.compile("days\\s+(until|till|to|since|from)\\s+(.+)");
    private static final Pattern TIME = Pattern.compile("(?:what\\s+)?time\\s+(?:is\\s+it\\s+)?in\\s+(.+)");
    private static final String[] MONTHS = {"jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"};
    private static final String[] FULL = {"january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december"};
    private static final String[][] CITIES = {
        {"tokyo", "Asia/Tokyo"}, {"london", "Europe/London"}, {"paris", "Europe/Paris"}, {"berlin", "Europe/Berlin"}, {"rome", "Europe/Rome"},
        {"madrid", "Europe/Madrid"}, {"moscow", "Europe/Moscow"}, {"istanbul", "Europe/Istanbul"}, {"dubai", "Asia/Dubai"}, {"delhi", "Asia/Kolkata"},
        {"mumbai", "Asia/Kolkata"}, {"beijing", "Asia/Shanghai"}, {"shanghai", "Asia/Shanghai"}, {"hong kong", "Asia/Hong_Kong"}, {"singapore", "Asia/Singapore"},
        {"seoul", "Asia/Seoul"}, {"bangkok", "Asia/Bangkok"}, {"manila", "Asia/Manila"}, {"jerusalem", "Asia/Jerusalem"}, {"sydney", "Australia/Sydney"},
        {"melbourne", "Australia/Melbourne"}, {"auckland", "Pacific/Auckland"}, {"honolulu", "Pacific/Honolulu"}, {"anchorage", "America/Anchorage"},
        {"los angeles", "America/Los_Angeles"}, {"denver", "America/Denver"}, {"phoenix", "America/Phoenix"}, {"chicago", "America/Chicago"},
        {"new york", "America/New_York"}, {"toronto", "America/Toronto"}, {"vancouver", "America/Vancouver"}, {"mexico city", "America/Mexico_City"},
        {"sao paulo", "America/Sao_Paulo"}, {"buenos aires", "America/Argentina/Buenos_Aires"}, {"cairo", "Africa/Cairo"}, {"nairobi", "Africa/Nairobi"},
        {"lagos", "Africa/Lagos"}, {"johannesburg", "Africa/Johannesburg"}, {"utc", "UTC"}, {"gmt", "UTC"},
    };

    /** The answer, or null if this isn't one of these questions. */
    static String solve(String typed, LocalDate today, Instant now, Random random) {
        String q = typed.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").replaceAll("[?.!]+$", "");
        if (COIN.matcher(q).matches()) return random.nextBoolean() ? "Heads" : "Tails";
        Matcher m = DICE.matcher(q);
        if (m.matches()) {
            int count = m.group(2) == null ? 1 : m.group(1).isEmpty() ? 1 : Integer.parseInt(m.group(1));
            int sides = m.group(2) == null ? 6 : Integer.parseInt(m.group(2));
            if (count < 1 || count > 20 || sides < 2 || sides > 1000) return null;
            int total = 0;
            StringBuilder each = new StringBuilder();
            for (int i = 0; i < count; i++) {
                int r = 1 + random.nextInt(sides);
                total += r;
                each.append(i == 0 ? "" : " + ").append(r);
            }
            return count == 1 ? String.valueOf(total) : each + " = " + total;
        }
        m = RANDOM.matcher(q);
        if (m.matches()) {
            long lo = Long.parseLong(m.group(1)), hi = Long.parseLong(m.group(2));
            if (lo > hi) { long t = lo; lo = hi; hi = t; }
            return String.valueOf(lo + (long) (random.nextDouble() * (hi - lo + 1)));
        }
        m = DAYS.matcher(q);
        if (m.matches()) return days(m.group(1).equals("since") || m.group(1).equals("from"), m.group(2).trim(), today);
        m = TIME.matcher(q);
        if (m.matches()) return timeIn(m.group(1).trim(), now);
        return null;
    }

    private static String days(boolean since, String what, LocalDate today) {
        LocalDate date = null;
        String label = null;
        Matcher iso = Pattern.compile("(\\d{4})-(\\d{1,2})-(\\d{1,2})").matcher(what);
        Matcher named = Pattern.compile("([a-z]{3,9})\\.? (\\d{1,2})(?:st|nd|rd|th)?(?:,? (\\d{4}))?").matcher(what);
        try {
            boolean rolling = false;
            if (what.equals("christmas")) { date = LocalDate.of(today.getYear(), 12, 25); label = "Christmas"; rolling = true; }
            else if (what.equals("new year") || what.equals("new years") || what.equals("new year's")) { date = LocalDate.of(today.getYear() + (since ? 0 : 1), 1, 1); label = "New Year"; }
            else if (iso.matches()) {
                date = LocalDate.of(Integer.parseInt(iso.group(1)), Integer.parseInt(iso.group(2)), Integer.parseInt(iso.group(3)));
                label = date.toString();
            } else if (named.matches()) {
                int month = -1;
                for (int i = 0; i < 12; i++) if (named.group(1).length() >= 3 && FULL[i].startsWith(named.group(1))) month = i + 1;
                if (month < 0) return null;
                int day = Integer.parseInt(named.group(2));
                boolean yearGiven = named.group(3) != null;
                date = LocalDate.of(yearGiven ? Integer.parseInt(named.group(3)) : today.getYear(), month, day);
                rolling = !yearGiven;
                label = capital(MONTHS[month - 1]) + " " + day + (yearGiven ? ", " + date.getYear() : "");
            }
            if (date != null && rolling) { // the next one coming, or for "since" the last one gone
                if (!since && date.isBefore(today)) date = date.plusYears(1);
                if (since && date.isAfter(today)) date = date.minusYears(1);
            }
        } catch (java.time.DateTimeException bad) {
            return null;
        }
        if (date == null) return null;
        long n = since ? ChronoUnit.DAYS.between(date, today) : ChronoUnit.DAYS.between(today, date);
        if (n == 0) return "Today";
        if (n < 0) return Math.abs(n) + (Math.abs(n) == 1 ? " day" : " days") + (since ? " from now" : " ago") + " (" + label + ")";
        return n + (n == 1 ? " day " : " days ") + (since ? "since " : "until ") + label;
    }

    /** "Anniversary: 41 days", "Anniversary: today", or "" when no date is set or it has passed. */
    static String countdown(String name, String iso, LocalDate today) {
        if (name == null || name.trim().isEmpty() || iso == null || iso.isEmpty()) return "";
        try {
            long n = ChronoUnit.DAYS.between(today, LocalDate.parse(iso));
            if (n < 0) return "";
            return name.trim() + ": " + (n == 0 ? "today" : n == 1 ? "tomorrow" : n + " days");
        } catch (java.time.DateTimeException bad) {
            return "";
        }
    }

    private static String capital(String s) { return Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    private static String timeIn(String city, Instant now) {
        for (String[] c : CITIES) {
            if (!c[0].equals(city)) continue;
            ZonedDateTime t = now.atZone(ZoneId.of(c[1]));
            String text = t.format(DateTimeFormatter.ofPattern("h:mm a, EEE", Locale.US)).replace('\u202F', ' ').replace("AM", "am").replace("PM", "pm");
            StringBuilder name = new StringBuilder();
            for (String w : city.split(" ")) name.append(name.length() == 0 ? "" : " ").append(city.length() <= 3 ? w.toUpperCase(Locale.ROOT) : capital(w));
            return name + ": " + text;
        }
        return null;
    }
}
