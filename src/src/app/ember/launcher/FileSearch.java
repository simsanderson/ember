package app.ember.launcher;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;

/** Finds files on the phone by name, using Android's own index. Nothing leaves the phone. */
final class FileSearch {
    static final class Found {
        String name, type;
        Uri uri;
    }

    static boolean allowed(Context c) {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                return Environment.isExternalStorageManager();
            } catch (RuntimeException e) {
                return false; // no shared storage at all
            }
        }
        return c.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    /** Typed % and _ are ordinary characters, not wildcards. */
    static String like(String q) {
        return "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    /** The newest files on the phone, without hidden folders and app caches. */
    static List<Found> recent(Context c, int max) {
        List<Found> out = new ArrayList<Found>();
        Uri base = MediaStore.Files.getContentUri("external");
        String[] cols = {"_id", "_display_name", "mime_type"};
        try (Cursor r = c.getContentResolver().query(base, cols,
                "mime_type IS NOT NULL AND _size > 0 AND _data NOT LIKE '%/.%' AND _data NOT LIKE '%/Android/%' AND _data NOT LIKE '%/thumbnails/%'",
                null, "date_modified DESC")) {
            while (r != null && r.moveToNext() && out.size() < max) {
                Found f = new Found();
                f.uri = ContentUris.withAppendedId(base, r.getLong(0));
                f.name = r.getString(1);
                f.type = r.getString(2);
                if (f.name != null) out.add(f);
            }
        } catch (RuntimeException ignored) {
            // No index, or access was withdrawn: just no file results.
        }
        return out;
    }

    static List<Found> find(Context c, String q, int max) {
        List<Found> out = new ArrayList<Found>();
        Uri base = MediaStore.Files.getContentUri("external");
        String[] cols = {"_id", "_display_name", "mime_type"};
        try (Cursor r = c.getContentResolver().query(base, cols, "_display_name LIKE ? ESCAPE '\\' AND mime_type IS NOT NULL",
                new String[] {like(q)}, "date_modified DESC")) {
            while (r != null && r.moveToNext() && out.size() < max) {
                Found f = new Found();
                f.uri = ContentUris.withAppendedId(base, r.getLong(0));
                f.name = r.getString(1);
                f.type = r.getString(2);
                if (f.name != null) out.add(f);
            }
        } catch (RuntimeException ignored) {
            // No index, or access was withdrawn: just no file results.
        }
        return out;
    }
}
