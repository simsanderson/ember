package app.ember.launcher;

/** The tiny "latest version" file the user may point Ember at. Pure Java. */
final class Update {
    private Update() { }

    /** True if other is a higher dotted version than cur, such as 3.31 over 3.9. */
    static boolean newer(String cur, String other) {
        int[] a = parts(cur), b = parts(other);
        if (a == null || b == null) return false;
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? a[i] : 0, y = i < b.length ? b[i] : 0;
            if (x != y) return y > x;
        }
        return false;
    }

    /** The number Android compares: 4.12.3 becomes 41203. -1 unless it is exactly major.minor.patch with minor and patch under 100. */
    static int code(String v) {
        if (v == null || !v.trim().matches("[0-9]{1,3}\\.[0-9]{1,2}\\.[0-9]{1,2}")) return -1;
        int[] p = parts(v);
        return p[0] * 10000 + p[1] * 100 + p[2];
    }

    private static int[] parts(String v) {
        if (v == null || !v.trim().matches("[0-9]+(\\.[0-9]+){0,3}")) return null;
        String[] s = v.trim().split("\\.");
        int[] out = new int[s.length];
        for (int i = 0; i < s.length; i++) out[i] = Integer.parseInt(s[i]);
        return out;
    }

    /** {version, address} from "3.31" on the first line and an https address on the second, or null. */
    static String[] parse(String text) {
        if (text == null) return null;
        String[] lines = text.trim().split("\\s*\\n\\s*");
        if (lines.length < 2 || parts(lines[0]) == null || !lines[1].trim().startsWith("https://") || lines[1].contains(" ")) return null;
        return new String[] {lines[0].trim(), lines[1].trim()};
    }
}
