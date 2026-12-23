package app.ember.launcher;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sums and unit conversions typed into search. Pure Java. */
final class Calc {
    private static final Pattern CONVERT = Pattern.compile("\\s*(-?[0-9]*\\.?[0-9]+)\\s*([a-z\u00B0]+)\\s+(?:in|to)\\s+([a-z\u00B0]+)\\s*");
    // name, kind, size in the kind's base unit
    private static final Object[][] UNITS = {
        {"mm", "length", .001}, {"cm", "length", .01}, {"m", "length", 1.0}, {"km", "length", 1000.0}, {"in", "length", .0254},
        {"inch", "length", .0254}, {"inches", "length", .0254}, {"ft", "length", .3048}, {"feet", "length", .3048},
        {"yd", "length", .9144}, {"yards", "length", .9144}, {"mi", "length", 1609.344}, {"miles", "length", 1609.344},
        {"g", "weight", 1.0}, {"kg", "weight", 1000.0}, {"oz", "weight", 28.349523125}, {"lb", "weight", 453.59237},
        {"lbs", "weight", 453.59237}, {"pounds", "weight", 453.59237},
        {"ml", "volume", 1.0}, {"l", "volume", 1000.0}, {"tsp", "volume", 4.92892159}, {"tbsp", "volume", 14.7867648},
        {"cup", "volume", 236.5882365}, {"cups", "volume", 236.5882365}, {"pt", "volume", 473.176473},
        {"qt", "volume", 946.352946}, {"gal", "volume", 3785.411784}, {"gallons", "volume", 3785.411784},
        {"mph", "speed", 0.44704}, {"kph", "speed", 0.277778}, {"kmh", "speed", 0.277778}, {"knots", "speed", 0.514444}, {"mps", "speed", 1.0},
        {"sqft", "area", 0.09290304}, {"sqm", "area", 1.0}, {"acre", "area", 4046.8564224}, {"acres", "area", 4046.8564224}, {"ha", "area", 10000.0},
        {"b", "data", 1.0}, {"kb", "data", 1024.0}, {"mb", "data", 1048576.0}, {"gb", "data", 1073741824.0}, {"tb", "data", 1099511627776.0},
        {"sec", "time", 1.0}, {"s", "time", 1.0}, {"min", "time", 60.0}, {"mins", "time", 60.0}, {"hr", "time", 3600.0}, {"hrs", "time", 3600.0},
        {"h", "time", 3600.0}, {"day", "time", 86400.0}, {"days", "time", 86400.0}, {"week", "time", 604800.0}, {"weeks", "time", 604800.0},
    };

    /** @return the answer, or null if this isn't a sum or a conversion. */
    static String solve(String typed) {
        String q = typed.toLowerCase(Locale.ROOT).replace(",", "");
        Matcher m = CONVERT.matcher(q);
        if (m.matches()) {
            Double v = convert(Double.parseDouble(m.group(1)), m.group(2), m.group(3));
            return v == null ? null : number(v) + " " + m.group(3);
        }
        if (!q.matches("[0-9.+\\-*/x\u00D7\u00F7^%() ]+") || !q.matches(".*[0-9].*[+\\-*/x\u00D7\u00F7^%].*")) return null;
        try {
            Parser p = new Parser(q.replace('x', '*').replace('\u00D7', '*').replace('\u00F7', '/').replace(" ", ""));
            double v = p.sum();
            if (p.at != p.s.length() || Double.isNaN(v) || Double.isInfinite(v)) return null;
            return number(v);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The time zone for a city typed in, or null when it matches none. */
    static String zone(String city) {
        String want = city.trim().toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
        if (want.isEmpty()) return null;
        for (String id : java.util.TimeZone.getAvailableIDs()) {
            String tail = id.substring(id.lastIndexOf('/') + 1).toLowerCase(java.util.Locale.ROOT);
            if (tail.equals(want) || id.toLowerCase(java.util.Locale.ROOT).equals(want)) return id;
        }
        return null;
    }

    private static Double convert(double v, String from, String to) {
        String a = from.replace("\u00B0", ""), b = to.replace("\u00B0", "");
        if (a.equals("f") && b.equals("c")) return (v - 32) * 5 / 9;
        if (a.equals("c") && b.equals("f")) return v * 9 / 5 + 32;
        if (a.equals("c") && b.equals("k")) return v + 273.15;
        if (a.equals("k") && b.equals("c")) return v - 273.15;
        if (a.equals("f") && b.equals("k")) return (v - 32) * 5 / 9 + 273.15;
        if (a.equals("k") && b.equals("f")) return (v - 273.15) * 9 / 5 + 32;
        Object[] x = unit(a), y = unit(b);
        return x == null || y == null || !x[1].equals(y[1]) ? null : v * (Double) x[2] / (Double) y[2];
    }

    private static Object[] unit(String name) {
        for (Object[] u : UNITS) if (u[0].equals(name)) return u;
        return null;
    }

    private static String number(double v) {
        return new DecimalFormat("#,##0.####", DecimalFormatSymbols.getInstance(Locale.US)).format(v);
    }

    private static final class Parser {
        final String s;
        int at, depth;
        Parser(String s) { this.s = s; }

        double sum() {
            double v = product();
            while (at < s.length() && (s.charAt(at) == '+' || s.charAt(at) == '-')) {
                if (s.charAt(at++) == '+') v += product(); else v -= product();
            }
            return v;
        }

        double product() {
            double v = power();
            while (at < s.length() && (s.charAt(at) == '*' || s.charAt(at) == '/')) {
                if (s.charAt(at++) == '*') v *= power(); else v /= power();
            }
            return v;
        }

        double power() {
            double v = value();
            if (at < s.length() && s.charAt(at) == '^') { at++; v = Math.pow(v, power()); }
            return v;
        }

        double value() {
            if (++depth > 200) throw new IllegalArgumentException("too deep");
            double v;
            if (s.charAt(at) == '-') { at++; v = -value(); }
            else if (s.charAt(at) == '(') {
                at++;
                v = sum();
                if (s.charAt(at++) != ')') throw new IllegalArgumentException("bracket");
            } else {
                int from = at;
                while (at < s.length() && (Character.isDigit(s.charAt(at)) || s.charAt(at) == '.')) at++;
                v = Double.parseDouble(s.substring(from, at));
            }
            if (at < s.length() && s.charAt(at) == '%') { at++; v /= 100; }
            depth--;
            return v;
        }
    }
}
