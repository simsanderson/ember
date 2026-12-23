package app.ember.launcher;

/** Bible reading plans, worked out from chapter counts. Pure Java. */
final class Plans {
    static final String[] NAMES = {"Proverbs, by day of the month", "Psalms and Proverbs", "New Testament, a chapter a day", "Whole Bible in a year"};

    private static final String[] BOOKS = {"Genesis", "Exodus", "Leviticus", "Numbers", "Deuteronomy", "Joshua", "Judges", "Ruth",
        "1 Samuel", "2 Samuel", "1 Kings", "2 Kings", "1 Chronicles", "2 Chronicles", "Ezra", "Nehemiah", "Esther", "Job", "Psalm",
        "Proverbs", "Ecclesiastes", "Song of Solomon", "Isaiah", "Jeremiah", "Lamentations", "Ezekiel", "Daniel", "Hosea", "Joel",
        "Amos", "Obadiah", "Jonah", "Micah", "Nahum", "Habakkuk", "Zephaniah", "Haggai", "Zechariah", "Malachi",
        "Matthew", "Mark", "Luke", "John", "Acts", "Romans", "1 Corinthians", "2 Corinthians", "Galatians", "Ephesians",
        "Philippians", "Colossians", "1 Thessalonians", "2 Thessalonians", "1 Timothy", "2 Timothy", "Titus", "Philemon",
        "Hebrews", "James", "1 Peter", "2 Peter", "1 John", "2 John", "3 John", "Jude", "Revelation"};
    private static final int[] CHAPTERS = {50, 40, 27, 36, 34, 24, 21, 4, 31, 24, 22, 25, 29, 36, 10, 13, 10, 42, 150, 31, 12, 8,
        66, 52, 5, 48, 12, 14, 3, 9, 1, 4, 7, 3, 3, 3, 2, 14, 4, 28, 16, 24, 21, 28, 16, 16, 13, 6, 6, 4, 4, 5, 3, 6, 4, 3, 1,
        13, 5, 5, 3, 5, 1, 1, 1, 22};
    private static final int NEW_TESTAMENT = 39; // index of Matthew

    static int total() {
        int n = 0;
        for (int c : CHAPTERS) n += c;
        return n;
    }

    /** The chapter at a zero-based position counting from the start of the given book. */
    private static String chapter(int firstBook, int index) {
        for (int b = firstBook; b < BOOKS.length; b++) {
            if (index < CHAPTERS[b]) return BOOKS[b] + (CHAPTERS[b] == 1 ? "" : " " + (index + 1));
            index -= CHAPTERS[b];
        }
        return null;
    }

    private static int count(int firstBook) {
        int n = 0;
        for (int b = firstBook; b < BOOKS.length; b++) n += CHAPTERS[b];
        return n;
    }

    /** @param step readings already finished; plans start again after the end. */
    static String reading(int plan, int step, int dayOfMonth) {
        if (plan == 0) return "Proverbs " + dayOfMonth;
        if (plan == 1) return "Psalm " + (step % 150 + 1) + " and Proverbs " + (step % 31 + 1);
        if (plan == 2) return chapter(NEW_TESTAMENT, step % count(NEW_TESTAMENT));
        int all = total(), day = step % 365;
        int from = day * all / 365, to = (day + 1) * all / 365 - 1;
        String a = chapter(0, from), b = chapter(0, to);
        return from == to ? a : a + " to " + b;
    }
}
