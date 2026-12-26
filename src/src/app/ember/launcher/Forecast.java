package app.ember.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A forecast from open-meteo.com (free, no account). Only a rounded position is sent. */
final class Forecast {
    static final class Hour { String at, time; int temp, code, rain; boolean day; }
    static final class Day { LocalDate date; int high, low, code, rain; String rise, set; }

    int temp, feels, humidity, wind, code;
    boolean day;
    final List<Hour> hours = new ArrayList<Hour>();
    final List<Day> days = new ArrayList<Day>();

    static String url(double lat, double lon, boolean fahrenheit) {
        return String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f", lat, lon)
                + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,is_day"
                + "&hourly=temperature_2m,precipitation_probability,weather_code,is_day"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset"
                + "&forecast_days=10&timezone=auto"
                + (fahrenheit ? "&temperature_unit=fahrenheit&wind_speed_unit=mph" : "");
    }

    /** "Rain likely at 3 PM", or null if nothing is coming. Hours already past are ignored. */
    String warning(java.time.LocalDateTime now, java.time.format.DateTimeFormatter clock) {
        String thisHour = now.truncatedTo(java.time.temporal.ChronoUnit.HOURS).toString().substring(0, 13);
        List<Hour> ahead = new ArrayList<Hour>();
        for (Hour h : hours) if (h.at.substring(0, 13).compareTo(thisHour) >= 0) ahead.add(h);
        if (ahead.isEmpty()) return null;
        int[] codes = new int[ahead.size()], chance = new int[ahead.size()];
        for (int i = 0; i < codes.length; i++) { codes[i] = ahead.get(i).code; chance[i] = ahead.get(i).rain; }
        boolean fresh = ahead.get(0) == hours.get(0);
        int at = Weather.soon(fresh ? code : codes[0], codes, chance);
        if (at == -1) return null;
        int what = at == -2 ? (fresh ? code : codes[0]) : codes[at];
        String kind = what >= 71 && what <= 77 || what == 85 || what == 86 ? "Snow" : what >= 95 ? "Storms" : "Rain";
        if (at == -2) return "\u2614  " + kind + (kind.equals("Storms") ? " now" : "ing now");
        String when = at == 0 ? "this hour" : "at " + java.time.LocalDateTime.parse(ahead.get(at).at).format(clock);
        return "\u2614  " + kind + " likely " + when + "  (" + chance[at] + "%)";
    }

    static Forecast parse(String json) throws JSONException {
        JSONObject all = new JSONObject(json), now = all.getJSONObject("current");
        Forecast f = new Forecast();
        f.temp = round(now, "temperature_2m");
        f.feels = round(now, "apparent_temperature");
        f.humidity = round(now, "relative_humidity_2m");
        f.wind = round(now, "wind_speed_10m");
        f.code = now.getInt("weather_code");
        f.day = now.optInt("is_day", 1) == 1;
        JSONObject h = all.getJSONObject("hourly");
        JSONArray times = h.getJSONArray("time");
        String from = now.getString("time").substring(0, 13); // this hour
        for (int i = 0; i < times.length() && f.hours.size() < 24; i++) {
            if (times.getString(i).substring(0, 13).compareTo(from) < 0) continue;
            Hour x = new Hour();
            x.at = times.getString(i);
            x.time = x.at.substring(11, 16);
            x.temp = (int) Math.round(h.getJSONArray("temperature_2m").optDouble(i, 0));
            x.code = h.getJSONArray("weather_code").optInt(i);
            x.rain = h.getJSONArray("precipitation_probability").optInt(i);
            x.day = h.optJSONArray("is_day") == null || h.getJSONArray("is_day").optInt(i, 1) == 1;
            f.hours.add(x);
        }
        JSONObject d = all.getJSONObject("daily");
        JSONArray dates = d.getJSONArray("time");
        for (int i = 0; i < dates.length() && i < 10; i++) {
            Day x = new Day();
            x.date = LocalDate.parse(dates.getString(i));
            x.high = (int) Math.round(d.getJSONArray("temperature_2m_max").optDouble(i, 0));
            x.low = (int) Math.round(d.getJSONArray("temperature_2m_min").optDouble(i, 0));
            x.code = d.getJSONArray("weather_code").optInt(i);
            x.rain = d.getJSONArray("precipitation_probability_max").optInt(i);
            JSONArray up = d.optJSONArray("sunrise"), down = d.optJSONArray("sunset");
            if (up != null && down != null && up.optString(i).length() >= 16 && down.optString(i).length() >= 16) {
                x.rise = up.optString(i).substring(11, 16);
                x.set = down.optString(i).substring(11, 16);
            }
            f.days.add(x);
        }
        return f;
    }

    /** The next sunrise or sunset as two lines ("Sunset" over the time), or null if the forecast has none. */
    String sun(java.time.LocalDateTime now) {
        java.time.format.DateTimeFormatter clock = java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT);
        for (Day d : days) {
            if (d.rise == null || d.date.isBefore(now.toLocalDate())) continue;
            java.time.LocalTime rise = java.time.LocalTime.parse(d.rise), set = java.time.LocalTime.parse(d.set);
            boolean today = d.date.equals(now.toLocalDate());
            if (today && now.toLocalTime().isBefore(rise) || !today) return "Sunrise\n" + rise.format(clock);
            if (now.toLocalTime().isBefore(set)) return "Sunset\n" + set.format(clock);
        }
        return null;
    }

    private static int round(JSONObject o, String k) throws JSONException { return (int) Math.round(o.getDouble(k)); }

    static String download(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Ember launcher (Android)"); // the National Weather Service asks for one
        c.setRequestProperty("Accept", "application/geo+json, application/json");
        try {
            if (c.getResponseCode() != 200) throw new IOException("Weather service said " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    if (out.size() > 1 << 20) throw new IOException("Too large");
                }
                return out.toString("UTF-8");
            }
        } finally {
            c.disconnect();
        }
    }
}
