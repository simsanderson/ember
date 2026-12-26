package app.ember.launcher;

import java.time.LocalDate;
import java.util.Locale;

/** Turns the National Weather Service's words and numbers into what the weather card uses. Pure Java. */
final class Sky {
    private Sky() { }

    /** A forecast's short words ("Mostly Cloudy", "Rain Showers Likely") as a WMO weather code. */
    static int code(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (t.contains("thunder")) return 95;
        boolean snow = t.contains("snow") || t.contains("blizzard") || t.contains("flurr") || t.contains("sleet") || t.contains("ice pellets");
        if (snow) return t.contains("shower") ? 85 : 73;
        if (t.contains("freezing rain") || t.contains("freezing drizzle")) return 67;
        if (t.contains("drizzle")) return 53;
        if (t.contains("shower")) return 81;
        if (t.contains("rain")) return t.contains("light") ? 61 : t.contains("heavy") ? 65 : 63;
        if (t.contains("fog") || t.contains("mist")) return 45;
        if (t.contains("haze") || t.contains("smoke") || t.contains("dust")) return 1;
        if (t.contains("mostly cloudy") || t.contains("overcast") || t.contains("cloudy") && !t.contains("partly")) return 3;
        if (t.contains("partly")) return 2;
        if (t.contains("mostly clear") || t.contains("mostly sunny")) return 1;
        if (t.contains("clear") || t.contains("sunny") || t.contains("fair")) return 0;
        return 3;
    }

    /**
     * For one hour. "Chance of rain" is not rain falling now, so it shows as cloud rather than setting off
     * "raining now"; the chance itself is reported separately.
     */
    static int hour(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (t.contains("chance")) return 3;
        return code(text);
    }

    /** The strongest speed in "10 mph", "5 to 10 mph" or "Calm"; 0 if there is none. */
    static int wind(String text) {
        if (text == null) return 0;
        int best = 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+").matcher(text);
        while (m.find()) best = Math.max(best, Integer.parseInt(m.group()));
        return best;
    }

    /** Wind chill in the cold and heat index in the heat (the NWS formulas), else the air temperature. Degrees F, mph, percent. */
    static int feels(double t, double mph, double humidity) {
        if (t <= 50 && mph > 3) {
            double v = Math.pow(mph, 0.16);
            return (int) Math.round(35.74 + 0.6215 * t - 35.75 * v + 0.4275 * t * v);
        }
        if (t >= 80) {
            double simple = 0.5 * (t + 61 + (t - 68) * 1.2 + humidity * 0.094);
            if ((simple + t) / 2 < 80) return (int) Math.round(simple);
            double r = humidity;
            double hi = -42.379 + 2.04901523 * t + 10.14333127 * r - 0.22475541 * t * r - 0.00683783 * t * t
                    - 0.05481717 * r * r + 0.00122874 * t * t * r + 0.00085282 * t * r * r - 0.00000199 * t * t * r * r;
            if (r < 13 && t <= 112) hi -= ((13 - r) / 4) * Math.sqrt((17 - Math.abs(t - 95)) / 17);
            else if (r > 85 && t <= 87) hi += ((r - 85) / 10) * ((87 - t) / 5);
            return (int) Math.round(hi);
        }
        return (int) Math.round(t);
    }

    /**
     * Sunrise and sunset as local "HH:mm" for a place and day (the NOAA solar formulas, good to a couple of minutes).
     * @param offsetMinutes how far the local clock is from UTC that day
     * @return {rise, set}, or null where the sun doesn't rise or set
     */
    static String[] sun(double lat, double lon, LocalDate date, int offsetMinutes) {
        double g = 2 * Math.PI / 365 * (date.getDayOfYear() - 1);
        double eq = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g)
                - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
        double decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) - 0.006758 * Math.cos(2 * g)
                + 0.000907 * Math.sin(2 * g) - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
        double la = Math.toRadians(lat);
        double c = Math.cos(Math.toRadians(90.833)) / (Math.cos(la) * Math.cos(decl)) - Math.tan(la) * Math.tan(decl);
        if (c < -1 || c > 1) return null;
        double ha = Math.toDegrees(Math.acos(c));
        double rise = 720 - 4 * (lon + ha) - eq + offsetMinutes, set = 720 - 4 * (lon - ha) - eq + offsetMinutes;
        return new String[] {clock(rise), clock(set)};
    }

    private static String clock(double minutes) {
        int m = (int) Math.round(minutes);
        m = ((m % 1440) + 1440) % 1440;
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60);
    }
}
