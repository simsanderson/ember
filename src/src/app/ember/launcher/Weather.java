package app.ember.launcher;

import java.util.Locale;

/** Weather words, symbols and the rain warning. Pure Java. */
final class Weather {
    static boolean wet(int code) { return code >= 51 && code <= 67 || code >= 71 && code <= 86 || code >= 95; }

    /**
     * @param codes and chance, hour by hour from the current hour.
     * @return -2 if it is wet now, the first hour in the next twelve with rain at least even odds, or -1.
     */
    static int soon(int now, int[] codes, int[] chance) {
        if (wet(now)) return -2;
        for (int i = 0; i < Math.min(12, chance.length); i++) if (chance[i] >= 50) return i;
        return -1;
    }

    /** WMO weather codes, as Open-Meteo reports them. */
    static String words(int code) {
        if (code == 0) return "Clear";
        if (code == 1) return "Mostly clear";
        if (code == 2) return "Partly cloudy";
        if (code == 3) return "Cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 57) return "Drizzle";
        if (code >= 61 && code <= 67) return "Rain";
        if (code >= 71 && code <= 77) return "Snow";
        if (code >= 80 && code <= 82) return "Showers";
        if (code == 85 || code == 86) return "Snow showers";
        if (code >= 95) return "Thunderstorm";
        return "Unsettled";
    }

    static String symbol(int code, boolean day) {
        if (code <= 1) return day ? "\u2600" : "\u263E";
        if (code == 2) return day ? "\u26C5" : "\u2601";
        if (code == 3) return "\u2601";
        if (code == 45 || code == 48) return "\u2592";
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return "\u2744";
        if (code >= 95) return "\u26A1";
        return "\u2614";
    }
}
