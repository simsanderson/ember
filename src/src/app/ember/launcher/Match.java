package app.ember.launcher;

import java.util.Locale;

/** How well an app's name answers what has been typed. Pure Java so it can be tested off-device. */
final class Match {
    static final int NONE = -1, START = 0, INITIALS = 1, INSIDE = 2, TYPO = 3, FUZZY = 4;

    /** @param q already lower case */
    static int rank(String label, String q) {
        String l = label.toLowerCase(Locale.getDefault());
        if (l.startsWith(q) || l.contains(" " + q)) return START;
        if (q.length() >= 2 && initials(label).startsWith(q)) return INITIALS;
        if (l.contains(q)) return INSIDE;
        if (q.length() >= 4) { // shorter words are too easily one letter from something else
            for (String word : l.split("[^\\p{L}\\p{N}]+")) if (nearly(word, q)) return TYPO;
        }
        return q.length() >= 3 && scattered(l, q) ? FUZZY : NONE;
    }

    /**
     * The letters typed appear in order, the first at the start of a word and the rest not far apart: "ytm" finds
     * "yt music", "wtsp" finds "whatsapp". The idea is fzf's, the fuzzy finder; this is a plain version of it.
     */
    static boolean scattered(String l, String q) {
        for (int start = 0; start < l.length(); start++) {
            if (l.charAt(start) != q.charAt(0) || start > 0 && Character.isLetterOrDigit(l.charAt(start - 1))) continue;
            int at = start, last = start;
            boolean all = true;
            for (int i = 1; i < q.length() && all; i++) {
                at = l.indexOf(q.charAt(i), at + 1);
                if (at < 0) all = false; else last = at;
            }
            if (all && last - start + 1 <= q.length() * 3 + 2) return true;
        }
        return false;
    }

    /** "Google Maps" gives gm, "YouTube" gives yt. */
    static String initials(String label) {
        StringBuilder out = new StringBuilder();
        char before = ' ';
        for (int i = 0; i < label.length(); i++) {
            char c = label.charAt(i);
            if (Character.isLetterOrDigit(c) && (!Character.isLetterOrDigit(before)
                    || Character.isUpperCase(c) && Character.isLowerCase(before))) out.append(Character.toLowerCase(c));
            before = c;
        }
        return out.toString();
    }

    /** True if q is the start of the word with one letter wrong, missing, extra or swapped. */
    static boolean nearly(String word, String q) {
        for (int len = q.length() - 1; len <= q.length() + 1; len++) {
            if (len <= word.length() && oneEdit(word.substring(0, len), q)) return true;
        }
        return false;
    }

    private static boolean oneEdit(String a, String b) {
        if (a.charAt(0) != b.charAt(0)) return false; // people rarely get the first letter wrong
        int i = 0;
        while (i < a.length() && i < b.length() && a.charAt(i) == b.charAt(i)) i++;
        String x = a.substring(i), y = b.substring(i);
        if (x.equals(y)) return true;
        if (!x.isEmpty() && x.substring(1).equals(y)) return true;
        if (!y.isEmpty() && y.substring(1).equals(x)) return true;
        if (x.isEmpty() || y.isEmpty()) return false;
        if (x.substring(1).equals(y.substring(1))) return true;
        return x.length() >= 2 && y.length() >= 2 && x.charAt(0) == y.charAt(1) && x.charAt(1) == y.charAt(0)
                && x.substring(2).equals(y.substring(2));
    }
}
