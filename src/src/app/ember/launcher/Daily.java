package app.ember.launcher;

/** A line for the day: a short verse (King James, public domain) or a short saying. Pure Java. */
final class Daily {
    private Daily() { }

    static final String[] VERSES = {
        "The Lord is my shepherd; I shall not want. \u2014 Psalm 23:1",
        "Be still, and know that I am God. \u2014 Psalm 46:10",
        "Trust in the Lord with all thine heart. \u2014 Proverbs 3:5",
        "This is the day which the Lord hath made; we will rejoice and be glad in it. \u2014 Psalm 118:24",
        "Casting all your care upon him; for he careth for you. \u2014 1 Peter 5:7",
        "The Lord is my light and my salvation; whom shall I fear? \u2014 Psalm 27:1",
        "I can do all things through Christ which strengtheneth me. \u2014 Philippians 4:13",
        "Be strong and of a good courage; be not afraid. \u2014 Joshua 1:9",
        "A soft answer turneth away wrath. \u2014 Proverbs 15:1",
        "Thy word is a lamp unto my feet, and a light unto my path. \u2014 Psalm 119:105",
        "Come unto me, all ye that labour and are heavy laden, and I will give you rest. \u2014 Matthew 11:28",
        "The joy of the Lord is your strength. \u2014 Nehemiah 8:10",
        "Be ye kind one to another, tenderhearted, forgiving one another. \u2014 Ephesians 4:32",
        "Great is thy faithfulness. \u2014 Lamentations 3:23",
        "Rejoice in the Lord alway: and again I say, Rejoice. \u2014 Philippians 4:4",
        "God is our refuge and strength, a very present help in trouble. \u2014 Psalm 46:1",
    };

    static final String[] SAYINGS = {
        "Start small. Start now.",
        "Done is better than perfect.",
        "One thing at a time.",
        "Be kind. Everyone is carrying something.",
        "Slow is smooth, and smooth is fast.",
        "What you do every day matters more than what you do once.",
        "Rest is part of the work.",
        "Look up from the screen for a moment.",
        "Say thank you to someone today.",
        "A short walk fixes more than you would think.",
        "Finish what is in front of you.",
        "Be early, be calm, be kind.",
        "Drink some water.",
        "Write it down, then let it go.",
        "Small steps still move you forward.",
        "Listen first.",
    };

    /** Well-known passages for the online verse of the day. Short ones, so each fits under the date. */
    static final String[] REFS = {
        "John 3:16",
        "Psalm 23:1-3",
        "Psalm 46:1",
        "Psalm 27:1",
        "Psalm 121:1-2",
        "Psalm 118:24",
        "Psalm 119:105",
        "Psalm 139:23-24",
        "Psalm 34:8",
        "Psalm 37:4-5",
        "Psalm 51:10",
        "Psalm 90:12",
        "Psalm 100:4-5",
        "Proverbs 3:5-6",
        "Proverbs 15:1",
        "Proverbs 16:3",
        "Proverbs 18:10",
        "Proverbs 22:6",
        "Proverbs 27:17",
        "Isaiah 40:31",
        "Isaiah 41:10",
        "Isaiah 26:3",
        "Isaiah 53:5",
        "Jeremiah 29:11",
        "Jeremiah 33:3",
        "Lamentations 3:22-23",
        "Micah 6:8",
        "Joshua 1:9",
        "Deuteronomy 31:6",
        "Nehemiah 8:10",
        "Matthew 5:16",
        "Matthew 6:33",
        "Matthew 11:28-30",
        "Matthew 28:19-20",
        "Mark 12:30-31",
        "Luke 6:31",
        "John 1:1-3",
        "John 8:32",
        "John 10:10",
        "John 14:6",
        "John 14:27",
        "John 15:5",
        "Romans 5:8",
        "Romans 8:28",
        "Romans 8:38-39",
        "Romans 12:1-2",
        "1 Corinthians 13:4-7",
        "1 Corinthians 15:58",
        "2 Corinthians 5:17",
        "Galatians 2:20",
        "Galatians 5:22-23",
        "Ephesians 2:8-9",
        "Ephesians 4:32",
        "Philippians 4:4-7",
        "Philippians 4:13",
        "Colossians 3:23",
        "1 Thessalonians 5:16-18",
        "2 Timothy 1:7",
        "Hebrews 11:1",
        "Hebrews 12:1-2",
        "James 1:5",
        "James 4:8",
        "1 Peter 5:7",
        "1 John 4:19",
        "Revelation 21:4"
    };

    static String ref(int dayOfYear) { return REFS[Math.floorMod(dayOfYear, REFS.length)]; }

    /** Reads the JSON string that starts right after the quote at index, undoing the escapes. */
    static String jsonString(String s, int index) {
        StringBuilder out = new StringBuilder();
        for (int i = index; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') return out.toString();
            if (c != '\\') { out.append(c); continue; }
            if (++i >= s.length()) break;
            char e = s.charAt(i);
            if (e == 'n' || e == 't' || e == 'r') out.append(' ');
            else if (e == 'u' && i + 4 < s.length()) {
                try {
                    out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                    i += 4;
                } catch (NumberFormatException bad) { return ""; }
            } else out.append(e);
        }
        return "";
    }

    private static String field(String json, String key, boolean last, int before) {
        String needle = "\"" + key + "\":\"";
        int at = last ? json.lastIndexOf(needle, before) : json.indexOf(needle);
        return at < 0 ? "" : jsonString(json, at + needle.length());
    }

    private static String tidy(String s) { return s.replaceAll("\\s+", " ").replace("\u00B6", "").trim(); }

    /** bible-api.com answers with the whole passage as the last "text" before the translation. "" if it can't be read or is too long. */
    static String verse(String json) {
        if (json == null) return "";
        int tr = json.indexOf("\"translation_id\"");
        if (tr < 0) return "";
        String text = tidy(field(json, "text", true, tr)), ref = tidy(field(json, "reference", false, 0));
        if (text.isEmpty() || ref.isEmpty() || text.length() > 260) return "";
        return text + " \u2014 " + ref;
    }

    /** ZenQuotes' answer is a list with one {"q":quote,"a":author}. "" if it can't be read. */
    static String zen(String json) {
        if (json == null) return "";
        String q = tidy(field(json, "q", false, 0)), a = tidy(field(json, "a", false, 0));
        if (q.isEmpty() || q.length() > 240 || q.startsWith("Too many requests")) return "";
        return "\u201C" + q + "\u201D" + (a.isEmpty() ? "" : " \u2014 " + a);
    }

    /** One line per day from the text of the user's own list: blank lines and lines starting with # are skipped. */
    static String fromList(String text, int dayOfYear) {
        if (text == null) return "";
        java.util.List<String> lines = new java.util.ArrayList<String>();
        for (String l : text.split("\n")) {
            String t = l.trim();
            if (!t.isEmpty() && !t.startsWith("#") && t.length() <= 240) lines.add(t);
        }
        return lines.isEmpty() ? "" : lines.get(Math.floorMod(dayOfYear, lines.size()));
    }

    /** Downloads a small text page, or null. Slow: call off the main thread. */
    static String fetch(String address, int maxBytes) {
        java.net.HttpURLConnection h = null;
        try {
            h = (java.net.HttpURLConnection) new java.net.URL(address).openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(8000);
            h.setRequestProperty("User-Agent", "Ember-launcher");
            if (h.getResponseCode() != 200) return null;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = h.getInputStream()) {
                byte[] buf = new byte[4096];
                for (int n; (n = in.read(buf)) > 0 && out.size() < maxBytes; ) out.write(buf, 0, n);
            }
            return out.toString("UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            if (h != null) h.disconnect();
        }
    }

    /** kind 1 is a verse, 2 a saying, anything else nothing. The same line all day. */
    static String line(int kind, int dayOfYear) {
        String[] from = kind == 1 ? VERSES : kind == 2 ? SAYINGS : null;
        return from == null ? "" : from[Math.floorMod(dayOfYear, from.length)];
    }
}
