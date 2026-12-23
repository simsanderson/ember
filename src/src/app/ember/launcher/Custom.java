package app.ember.launcher;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import java.io.ByteArrayOutputStream;

/** Names and icons you gave apps yourself. Kept with the settings, so backups carry them. */
final class Custom {
    static String label(SharedPreferences p, String key) { return p.getString("label:" + key, null); }

    static void setLabel(SharedPreferences p, String key, String name) {
        if (name == null || name.trim().isEmpty()) p.edit().remove("label:" + key).apply();
        else p.edit().putString("label:" + key, name.trim()).apply();
    }

    static Bitmap icon(SharedPreferences p, String key) {
        String s = p.getString("icon:" + key, null);
        if (s == null) return null;
        try {
            byte[] b = Base64.decode(s, Base64.NO_WRAP);
            return BitmapFactory.decodeByteArray(b, 0, b.length);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static void setIcon(SharedPreferences p, String key, Bitmap icon) {
        if (icon == null) {
            p.edit().remove("icon:" + key).apply();
            return;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        icon.compress(Bitmap.CompressFormat.PNG, 100, out);
        p.edit().putString("icon:" + key, Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)).apply();
    }
}
