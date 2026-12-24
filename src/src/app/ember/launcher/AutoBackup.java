package app.ember.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A dated copy of the settings in a folder you chose, once a day, keeping the newest few. */
final class AutoBackup {
    static final int KEEP = 5;
    private static final String PREFIX = "ember-auto-";

    static boolean due(SharedPreferences p) {
        return p.getString("autoBackupTree", null) != null
                && System.currentTimeMillis() - p.getLong("autoBackupAt", 0) > 20 * 3600000L;
    }

    /** Returns null, or what went wrong. Slow; call off the main thread. */
    static String run(Context c, SharedPreferences p) {
        try {
            Uri tree = Uri.parse(p.getString("autoBackupTree", ""));
            String root = DocumentsContract.getTreeDocumentId(tree);
            String name = PREFIX + java.time.LocalDate.now() + ".json";
            List<String[]> old = new ArrayList<String[]>(); // name, id
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, root);
            Cursor q = c.getContentResolver().query(children,
                    new String[] {Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID}, null, null, null);
            if (q != null) {
                try {
                    while (q.moveToNext()) {
                        String n = q.getString(0);
                        if (n != null && n.startsWith(PREFIX) && n.endsWith(".json")) old.add(new String[] {n, q.getString(1)});
                    }
                } finally {
                    q.close();
                }
            }
            Uri target = null;
            for (String[] o : old) if (o[0].equals(name)) target = DocumentsContract.buildDocumentUriUsingTree(tree, o[1]);
            if (target == null) {
                target = DocumentsContract.createDocument(c.getContentResolver(),
                        DocumentsContract.buildDocumentUriUsingTree(tree, root), "application/json", name);
            }
            byte[] bytes = Backup.write(p, ScreenPics.pack(c)).getBytes("UTF-8"); // built first, so a failure can't leave an empty file
            OutputStream out = c.getContentResolver().openOutputStream(target, "wt");
            try { out.write(bytes); } finally { out.close(); }
            p.edit().putLong("autoBackupAt", System.currentTimeMillis()).apply();
            // Dated names sort oldest first; only our own files are ever removed.
            Collections.sort(old, new java.util.Comparator<String[]>() {
                public int compare(String[] a, String[] b) { return b[0].compareTo(a[0]); }
            });
            int kept = 1;
            for (String[] o : old) {
                if (o[0].equals(name)) continue;
                if (++kept > KEEP) DocumentsContract.deleteDocument(c.getContentResolver(),
                        DocumentsContract.buildDocumentUriUsingTree(tree, o[1]));
            }
            return null;
        } catch (Exception e) {
            return "The backup folder can't be written. Choose it again.";
        }
    }
}
