package app.ember.launcher;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "20 usd to eur": spotting it, and reading the answer a rates service gives. Pure Java. */
final class Money {
    private Money() { }

    static final String CODES = " USD EUR GBP JPY CAD AUD NZD CHF CNY INR MXN BRL KRW SEK NOK DKK PLN CZK HUF TRY ZAR SGD HKD THB PHP IDR ILS BGN ISK MYR RON ";
    private static final Pattern ASK = Pattern.compile("\\s*([0-9]+(?:\\.[0-9]+)?)\\s*([a-z]{3,8})\\s+(?:to|in|into)\\s+([a-z]{3,8})\\s*");
    private static final Pattern SYMBOL = Pattern.compile("\\s*([$\u20AC\u00A3\u00A5])\\s*([0-9]+(?:\\.[0-9]+)?)\\s*(.*)");
    private static final String[][] NAMES = {{"dollar", "USD"}, {"dollars", "USD"}, {"bucks", "USD"}, {"euro", "EUR"}, {"euros", "EUR"},
        {"pound", "GBP"}, {"pounds", "GBP"}, {"quid", "GBP"}, {"yen", "JPY"}, {"franc", "CHF"}, {"francs", "CHF"}, {"yuan", "CNY"},
        {"rupee", "INR"}, {"rupees", "INR"}, {"won", "KRW"}, {"baht", "THB"}, {"rand", "ZAR"}, {"krona", "SEK"}, {"kroner", "NOK"}, {"zloty", "PLN"}};

    private static String code(String word) {
        for (String[] n : NAMES) if (n[0].equals(word)) return n[1];
        return word.length() == 3 ? word.toUpperCase(Locale.ROOT) : "";
    }

    /** {amount, FROM, TO}, or null if this isn't asking for a currency change between two known codes. */
    static String[] parse(String typed) {
        String q = typed.toLowerCase(Locale.ROOT).replace(",", "");
        Matcher s = SYMBOL.matcher(q); // "$50 to eur" reads as "50 usd to eur"
        if (s.matches()) {
            String sym = s.group(1), cc = sym.equals("$") ? "usd" : sym.equals("\u20AC") ? "eur" : sym.equals("\u00A3") ? "gbp" : "jpy";
            q = s.group(2) + " " + cc + " " + s.group(3);
        }
        Matcher m = ASK.matcher(q);
        if (!m.matches()) return null;
        String a = code(m.group(2)), b = code(m.group(3));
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
