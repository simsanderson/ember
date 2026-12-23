package app.ember.launcher;

import java.io.UnsupportedEncodingException;

/** A look as a line of text that can be sent in any message and pasted back in. Pure Java. */
final class LookCode {
    private LookCode() { }

    static final String PREFIX = "ember-look:";
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    static final int MOST = 12000;

    /** "ember-look:" and the name and settings, made safe to paste anywhere. */
    static String pack(String name, String json) {
        try {
            return PREFIX + encode((name.replace('\n', ' ') + "\n" + json).getBytes("UTF-8"));
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    /** {name, json}, or null for anything that isn't a look code. */
    static String[] unpack(String code) {
        if (code == null) return null;
        String c = code.trim();
        int at = c.indexOf(PREFIX);
        if (at < 0) return null;
        c = c.substring(at + PREFIX.length());
        int end = 0;
        while (end < c.length() && ALPHABET.indexOf(c.charAt(end)) >= 0) end++; // the code is one unbroken run; anything after it is chat
        if (end < c.length() && !Character.isWhitespace(c.charAt(end))) return null;
        c = c.substring(0, end);
        if (c.isEmpty() || c.length() > MOST) return null;
        byte[] raw = decode(c);
        if (raw == null) return null;
        try {
            String text = new String(raw, "UTF-8");
            int nl = text.indexOf('\n');
            if (nl <= 0 || nl > 60) return null;
            String json = text.substring(nl + 1);
            if (!json.startsWith("{") || !json.endsWith("}")) return null;
            return new String[] {text.substring(0, nl).trim(), json};
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    static String encode(byte[] in) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < in.length; i += 3) {
            int b0 = in[i] & 255, b1 = i + 1 < in.length ? in[i + 1] & 255 : 0, b2 = i + 2 < in.length ? in[i + 2] & 255 : 0;
            int n = (b0 << 16) | (b1 << 8) | b2;
            out.append(ALPHABET.charAt((n >> 18) & 63)).append(ALPHABET.charAt((n >> 12) & 63));
            if (i + 1 < in.length) out.append(ALPHABET.charAt((n >> 6) & 63));
            if (i + 2 < in.length) out.append(ALPHABET.charAt(n & 63));
        }
        return out.toString();
    }

    static byte[] decode(String s) {
        int rest = s.length() % 4;
        if (rest == 1) return null;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i += 4) {
            int n = 0, got = 0;
            for (int k = 0; k < 4; k++) {
                n <<= 6;
                if (i + k < s.length()) {
                    int v = ALPHABET.indexOf(s.charAt(i + k));
                    if (v < 0) return null;
                    n |= v;
                    got++;
                }
            }
            out.write((n >> 16) & 255);
            if (got > 2) out.write((n >> 8) & 255);
            if (got > 3) out.write(n & 255);
        }
        return out.toByteArray();
    }
}
