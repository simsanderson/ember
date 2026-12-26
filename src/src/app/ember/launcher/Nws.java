package app.ember.launcher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The US National Weather Service (api.weather.gov: free, no account). Its answers are turned into the same
 * shape Open-Meteo gives, so the rest of the weather card doesn't care which one it came from.
 * Only a rounded position is sent.
 */
final class Nws {
    private Nws() { }

    private static final String HOST = "https://api.weather.gov/";

    /** Roughly the United States, Alaska, Hawaii and Puerto Rico: anywhere else isn't worth asking. */
    static boolean covers(double lat, double lon) {
        return lat >= 17 && lat <= 72 && lon >= -180 && lon <= -64;
    }

    /** The forecast for a place as Open-Meteo-shaped JSON. Throws if the service has none (outside the US, or down). */
    static String fetch(double lat, double lon, boolean fahrenheit) throws IOException, JSONException {
        String units = fahrenheit ? "" : "?units=si";
        JSONObject point = get(String.format(Locale.US, HOST + "points/%.2f,%.2f", lat, lon)).getJSONObject("properties");
        JSONObject hourly = get(own(point.getString("forecastHourly")) + units);
        JSONObject daily = get(own(point.getString("forecast")) + units);
        JSONObject obs = null;
        try { // the nearest station's latest reading, when there is a fresh one
            JSONArray near = get(own(point.getString("observationStations"))).getJSONArray("features");
            for (int i = 0; i < Math.min(2, near.length()) && obs == null; i++) {
                String id = near.getJSONObject(i).getJSONObject("properties").getString("stationIdentifier");
                JSONObject one = get(HOST + "stations/" + java.net.URLEncoder.encode(id, "UTF-8") + "/observations/latest").getJSONObject("properties");
                if (fresh(one)) obs = one;
            }
        } catch (Exception ignored) { /* the hourly forecast covers "now" */ }
        return convert(hourly, daily, obs, lat, lon, fahrenheit).toString();
    }

    /** Only addresses on the weather service itself are followed, whatever an answer says. */
    private static String own(String url) throws IOException {
        if (!url.startsWith(HOST)) throw new IOException("Unexpected address");
        return url;
    }

    private static JSONObject get(String url) throws IOException, JSONException {
        return new JSONObject(Forecast.download(url));
    }

    private static boolean fresh(JSONObject o) {
        try {
            if (o.isNull("temperature") || o.getJSONObject("temperature").isNull("value")) return false;
            OffsetDateTime at = OffsetDateTime.parse(o.getString("timestamp"));
            return Duration.between(at, OffsetDateTime.now()).abs().toMinutes() < 90;
        } catch (Exception e) {
            return false;
        }
    }

    private static double number(JSONObject parent, String key, double none) {
        JSONObject o = parent == null ? null : parent.optJSONObject(key);
        if (o == null || o.isNull("value")) return none;
        return o.optDouble("value", none);
    }

    private static double toF(double t, boolean fahrenheit) { return fahrenheit ? t : t * 9 / 5 + 32; }
    private static int fromF(double f, boolean fahrenheit) { return (int) Math.round(fahrenheit ? f : (f - 32) * 5 / 9); }

    /** The two forecasts and the latest reading (or null), laid out the way Open-Meteo does. */
    static JSONObject convert(JSONObject hourly, JSONObject daily, JSONObject obs, double lat, double lon, boolean f) throws JSONException {
        JSONArray hours = hourly.getJSONObject("properties").getJSONArray("periods");
        if (hours.length() == 0) throw new JSONException("No hours");
        JSONArray time = new JSONArray(), temp = new JSONArray(), rain = new JSONArray(), code = new JSONArray(), isDay = new JSONArray();
        for (int i = 0; i < Math.min(48, hours.length()); i++) {
            JSONObject p = hours.getJSONObject(i);
            time.put(p.getString("startTime").substring(0, 16));
            temp.put(p.getDouble("temperature"));
            rain.put((int) number(p, "probabilityOfPrecipitation", 0));
            code.put(Sky.hour(p.optString("shortForecast")));
            isDay.put(p.optBoolean("isDaytime", true) ? 1 : 0);
        }
        JSONObject first = hours.getJSONObject(0);
        String now = first.getString("startTime").substring(0, 16);

        double tF, mph, rh;
        int words;
        boolean day = first.optBoolean("isDaytime", true);
        if (obs != null) {
            tF = toF(number(obs, "temperature", 0), false);
            mph = number(obs, "windSpeed", 0) * 0.621371;
            rh = number(obs, "relativeHumidity", number(first, "relativeHumidity", 50));
            String said = obs.optString("textDescription");
            words = said.isEmpty() ? Sky.hour(first.optString("shortForecast")) : Sky.code(said);
        } else {
            tF = f ? first.getDouble("temperature") : toF(first.getDouble("temperature"), false);
            double speed = Sky.wind(first.optString("windSpeed"));
            mph = f ? speed : speed * 0.621371;
            rh = number(first, "relativeHumidity", 50);
            words = Sky.hour(first.optString("shortForecast"));
        }
        JSONObject current = new JSONObject();
        current.put("time", now);
        current.put("temperature_2m", fromF(tF, f));
        current.put("apparent_temperature", fromF(Sky.feels(tF, mph, rh), f));
        current.put("relative_humidity_2m", Math.round(rh));
        current.put("weather_code", words);
        current.put("wind_speed_10m", Math.round(f ? mph : mph / 0.621371));
        current.put("is_day", day ? 1 : 0);

        // Days: the service gives a daytime and a night period for each, seven days or so.
        JSONArray periods = daily.getJSONObject("properties").getJSONArray("periods");
        Map<String, int[]> days = new LinkedHashMap<String, int[]>(); // high, low, rain, code(day), code(night), offset minutes
        for (int i = 0; i < periods.length(); i++) {
            JSONObject p = periods.getJSONObject(i);
            String start = p.getString("startTime"), date = start.substring(0, 10);
            int[] d = days.get(date);
            if (d == null) {
                d = new int[] {Integer.MIN_VALUE, Integer.MAX_VALUE, 0, -1, -1, OffsetDateTime.parse(start).getOffset().getTotalSeconds() / 60};
                days.put(date, d);
            }
            int t = (int) Math.round(p.getDouble("temperature"));
            boolean sunny = p.optBoolean("isDaytime", true);
            if (sunny) d[0] = Math.max(d[0], t); else d[1] = Math.min(d[1], t);
            d[2] = Math.max(d[2], (int) number(p, "probabilityOfPrecipitation", 0));
            d[sunny ? 3 : 4] = Sky.code(p.optString("shortForecast"));
        }
        int today = fromF(tF, f);
        String todayDate = now.substring(0, 10);
        JSONArray dates = new JSONArray(), highs = new JSONArray(), lows = new JSONArray(), codes = new JSONArray(),
                chances = new JSONArray(), rises = new JSONArray(), sets = new JSONArray();
        for (Map.Entry<String, int[]> e : days.entrySet()) {
            int[] d = e.getValue();
            int high = d[0] == Integer.MIN_VALUE ? d[1] : d[0], low = d[1] == Integer.MAX_VALUE ? d[0] : d[1];
            if (e.getKey().equals(todayDate)) { // the day's range always takes in the temperature right now
                high = Math.max(high, today);
                low = Math.min(low, today);
            }
            dates.put(e.getKey());
            highs.put(high);
            lows.put(low);
            chances.put(d[2]);
            codes.put(d[3] >= 0 ? d[3] : d[4]);
            String[] sun = Sky.sun(lat, lon, LocalDate.parse(e.getKey()), d[5]);
            rises.put(sun == null ? JSONObject.NULL : e.getKey() + "T" + sun[0]);
            sets.put(sun == null ? JSONObject.NULL : e.getKey() + "T" + sun[1]);
        }
        JSONObject out = new JSONObject();
        out.put("current", current);
        out.put("hourly", new JSONObject().put("time", time).put("temperature_2m", temp).put("precipitation_probability", rain)
                .put("weather_code", code).put("is_day", isDay));
        out.put("daily", new JSONObject().put("time", dates).put("weather_code", codes).put("temperature_2m_max", highs)
                .put("temperature_2m_min", lows).put("precipitation_probability_max", chances).put("sunrise", rises).put("sunset", sets));
        return out;
    }
}
