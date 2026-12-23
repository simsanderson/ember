package app.ember.launcher;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "20 usd to eur": spotting it, and reading the answer a rates service gives. Pure Java. */
final class Money {
    private Money() { }

    static final String CODES = " USD EUR GBP JPY CAD AUD NZD CHF CNY INR MXN BRL KRW SEK NOK DKK PLN CZK HUF TRY ZAR SGD HKD THB PHP IDR ILS ";
    private static final Pattern ASK = Pattern.compile("\\s*([0-9]+(?:\\.[0-9]+)?)\\s*([a-z]{3})\\s+(?:to|in|into)\\s+([a-z]{3})\\s*");

    /** {amount, FROM, TO}, or null if this isn't asking for a currency change between two known codes. */
    static String[] parse(String typed) {
        Matcher m = ASK.matcher(typed.toLowerCase(Locale.ROOT).replace(",", ""));
        if (!m.matches()) return null;
        String a = m.group(2).toUpperCase(Locale.ROOT), b = m.group(3).toUpperCase(Locale.ROOT);
        if (a.equals(b) || !CODES.contains(" " + a + " ") || !CODES.contains(" " + b + " ")) return null;
        return new String[] {m.group(1), a, b};
    }

    /** The rate to the code in a reply like {"rates":{"EUR":0.92}}, or 0 if it isn't there. */
    static double rate(String json, String to) {
        if (json == null) return 0;
        Matcher m = Pattern.compile("\"" + to + "\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?(?:[eE][-+]?[0-9]+)?)").matcher(json);
        if (!m.find()) return 0;
        try {
            return Double.parseDouble(m.group(1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static final java.util.Map<String, double[]> CACHE = new java.util.HashMap<String, double[]>();

    /** The rate from one currency to another from the European Central Bank's daily figures, kept for an hour. 0 if it can't be had. Slow. */
    static double lookup(String from, String to) {
        double[] c;
        synchronized (CACHE) { c = CACHE.get(from + to); }
        if (c != null && System.currentTimeMillis() - (long) c[1] < 3600000L) return c[0];
        java.net.HttpURLConnection h = null;
        try {
            h = (java.net.HttpURLConnection) new java.net.URL("https://api.frankfurter.app/latest?from=" + from + "&to=" + to).openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(8000);
            if (h.getResponseCode() != 200) return 0;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = h.getInputStream()) {
                byte[] buf = new byte[2048];
                for (int n; (n = in.read(buf)) > 0 && out.size() < 20000; ) out.write(buf, 0, n);
            }
            double r = rate(out.toString("UTF-8"), to);
            if (r > 0) synchronized (CACHE) { CACHE.put(from + to, new double[] {r, System.currentTimeMillis()}); }
            return r;
        } catch (Exception e) {
            return 0;
        } finally {
            if (h != null) h.disconnect();
        }
    }

    static String show(double amount, double rate, String to) {
        double v = amount * rate;
        return String.format(Locale.US, v >= 100 ? "%,.0f %s" : "%,.2f %s", v, to);
    }
}
