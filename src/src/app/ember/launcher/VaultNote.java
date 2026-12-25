package app.ember.launcher;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** What a note looks like as a Markdown file in a notes vault such as Obsidian. Pure Java. */
final class VaultNote {
    private VaultNote() { }

    /** "2026-12-25 1346 Buy milk and eggs.md": the time, then the first few words with anything a file name dislikes taken out. */
    static String fileName(LocalDateTime t, String text) {
        String words = text.trim().replaceAll("[\\\\/:*?\"<>|#^\\[\\]\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
        if (words.length() > 40) {
            int cut = words.lastIndexOf(' ', 40);
            words = words.substring(0, cut > 15 ? cut : 40).trim();
        }
        words = words.replaceAll("^[.\\s]+", "").replaceAll("[.\\s]+$", "");
        String stamp = t.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HHmm", Locale.US));
        return stamp + (words.isEmpty() ? "" : " " + words) + ".md";
    }

    /** The file's text: a short header Obsidian reads as properties, then the note. */
    static String content(LocalDateTime t, String text, String tag) {
        return "---\ncreated: " + t.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm", Locale.US))
                + "\nsource: Ember\ntags: [" + tag + "]\n---\n\n" + text.trim() + "\n";
    }
}
