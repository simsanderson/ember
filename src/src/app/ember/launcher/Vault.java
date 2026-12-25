package app.ember.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;

/** Notes saved as Markdown files in a folder the user picked, such as the Inbox folder of an Obsidian vault. */
final class Vault {
    private Vault() { }

    static boolean ready(SharedPreferences p) { return !p.getString("vaultUri", "").isEmpty(); }

    static String name(Context c, SharedPreferences p) {
        try {
            Uri tree = Uri.parse(p.getString("vaultUri", ""));
            Uri dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
            try (android.database.Cursor r = c.getContentResolver().query(dir,
                    new String[] {DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                if (r != null && r.moveToFirst()) return r.getString(0);
            }
        } catch (RuntimeException ignored) { }
        return "chosen folder";
    }

    /** Writes the note as a new .md file. False if the folder is gone or refuses. Call off the main thread if the folder is slow. */
    static boolean save(Context c, SharedPreferences p, String text, String tag) {
        if (!ready(p) || text == null || text.trim().isEmpty()) return false;
        try {
            LocalDateTime now = LocalDateTime.now();
            Uri tree = Uri.parse(p.getString("vaultUri", ""));
            Uri dir = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
            // a generic type keeps the name exactly as given, instead of a provider adding its own ending
            Uri file = DocumentsContract.createDocument(c.getContentResolver(), dir, "application/octet-stream", VaultNote.fileName(now, text));
            if (file == null) return false;
            try (OutputStream out = c.getContentResolver().openOutputStream(file, "w")) {
                if (out == null) return false;
                out.write(VaultNote.content(now, text, tag).getBytes("UTF-8"));
            }
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
