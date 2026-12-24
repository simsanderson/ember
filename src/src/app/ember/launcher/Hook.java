package app.ember.launcher;

/** Where crash reports go if the user chose to send them: their own Discord webhook. Pure Java. */
final class Hook {
    private Hook() { }

    /** Only a real Discord webhook address is accepted, so a report can't be sent anywhere else. */
    static boolean valid(String url) {
        return url != null && url.matches("https://(discord|discordapp)\\.com/api/webhooks/[0-9]{5,25}/[A-Za-z0-9_-]{20,120}");
    }

    /** The message body Discord expects, with the report in a code block, cut to fit its 2000-letter limit. */
    static String body(String report) { return body("Ember crash", report); }

    /** A Discord upload of one text file with a short message, as multipart form data. */
    static String upload(String boundary, String title, String fileName, String text) {
        String t = text == null ? "" : text;
        if (t.length() > 150000) t = t.substring(t.length() - 150000); // the newest part
        String name = fileName.replaceAll("[^A-Za-z0-9._-]", "_");
        return "--" + boundary + "\r\nContent-Disposition: form-data; name=\"payload_json\"\r\nContent-Type: application/json\r\n\r\n"
                + "{\"content\":\"" + title.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"}\r\n"
                + "--" + boundary + "\r\nContent-Disposition: form-data; name=\"files[0]\"; filename=\"" + name + "\"\r\nContent-Type: text/plain; charset=utf-8\r\n\r\n"
                + t + "\r\n--" + boundary + "--\r\n";
    }

    static String body(String title, String report) {
        String r = report == null ? "" : report.replace("```", "'''");
        if (r.length() > 1800) r = r.substring(0, 1800) + "\n\u2026";
        StringBuilder out = new StringBuilder("{\"content\":\"");
        String text = title + "\n```\n" + r + "\n```";
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': break;
                case '\t': out.append("\\t"); break;
                default:
                    if (c < 0x20) out.append(String.format("\\u%04x", (int) c)); else out.append(c);
            }
        }
        return out.append("\"}").toString();
    }
}
