package app.ember.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** A picture of your own behind one screen. Kept inside Ember, never uploaded. */
final class ScreenPics {
    private ScreenPics() { }

    static File file(Context c, String key) { return new File(c.getFilesDir(), "screenpic-" + key + ".jpg"); }

    static boolean has(Context c, String key) { return file(c, key).exists(); }

    static boolean any(Context c) {
        String[] names = c.getFilesDir().list();
        if (names == null) return false;
        for (String n : names) if (n.startsWith("screenpic-") && n.endsWith(".jpg")) return true;
        return false;
    }

    /** Reads the picture the user chose, shrinks it to a screen's size, and keeps it. False if it can't be read. */
    static boolean save(Context c, String key, InputStream in, int width, int height) {
        File tmp = new File(file(c, key).getPath() + ".tmp");
        try {
            java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0 && all.size() < 40 * 1024 * 1024; ) all.write(buf, 0, n);
            byte[] data = all.toByteArray();
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0) return false;
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (b == null) return false;
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                b.compress(Bitmap.CompressFormat.JPEG, 90, out);
            }
            return tmp.renameTo(file(c, key)) || (file(c, key).delete() && tmp.renameTo(file(c, key)));
        } catch (IOException e) {
            return false;
        } finally {
            tmp.delete();
        }
    }

    static Bitmap load(Context c, String key) {
        File f = file(c, key);
        return f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null;
    }

    static void clear(Context c, String key) { file(c, key).delete(); }

    /** Every screen's own picture as text, for a backup: key to base64. */
    static org.json.JSONObject pack(Context c) {
        org.json.JSONObject out = new org.json.JSONObject();
        String[] names = c.getFilesDir().list();
        if (names == null) return out;
        for (String n : names) {
            if (!n.startsWith("screenpic-") || !n.endsWith(".jpg")) continue;
            String key = n.substring("screenpic-".length(), n.length() - 4);
            if (!key.matches("[a-z0-9]{1,8}")) continue;
            try {
                java.io.File f = new java.io.File(c.getFilesDir(), n);
                if (f.length() > 4 << 20) continue;
                byte[] b = new byte[(int) f.length()];
                try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.FileInputStream(f))) { in.readFully(b); }
                out.put(key, android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP));
            } catch (Exception skip) { }
        }
        return out;
    }

    /** Puts back what pack() wrote. The pictures already here are replaced, as the rest of the backup is. */
    static void unpack(Context c, org.json.JSONObject files) {
        String[] names = c.getFilesDir().list();
        if (names != null) for (String n : names) if (n.startsWith("screenpic-") && n.endsWith(".jpg")) new java.io.File(c.getFilesDir(), n).delete();
        if (files == null) return;
        for (java.util.Iterator<String> it = files.keys(); it.hasNext(); ) {
            String key = it.next();
            if (!key.matches("[a-z0-9]{1,8}")) continue;
            try {
                byte[] b = android.util.Base64.decode(files.getString(key), android.util.Base64.DEFAULT);
                if (b.length > 4 << 20) continue;
                try (FileOutputStream out = new FileOutputStream(file(c, key))) { out.write(b); }
            } catch (Exception skip) { }
        }
    }

    static void swap(Context c, String a, String b) {
        File x = file(c, a), y = file(c, b), t = new File(x.getPath() + ".swap");
        boolean hx = x.exists(), hy = y.exists();
        if (hx) x.renameTo(t);
        if (hy) y.renameTo(x);
        if (hx) t.renameTo(y);
    }

    /** A screen was deleted: its picture goes and the later ones of its kind move up. */
    static void drop(Context c, String prefix, int removed, int total) {
        clear(c, prefix + removed);
        for (int i = removed + 1; i < total; i++) {
            File from = file(c, prefix + i);
            if (from.exists()) from.renameTo(file(c, prefix + (i - 1)));
        }
    }
}
