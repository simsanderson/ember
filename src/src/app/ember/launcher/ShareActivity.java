package app.ember.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Toast;

/** Appears in other apps' Share lists. Keeps the shared text; home turns it into a note. */
public final class ShareActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent i = getIntent();
        CharSequence text = i == null ? null : i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (text != null && text.toString().trim().length() > 0) {
            String t = text.toString().trim();
            if (t.length() > 2000) t = t.substring(0, 2000);
            SharedPreferences p = getSharedPreferences("ember", MODE_PRIVATE);
            String old = p.getString("sharedNotes", "");
            String all = (old.isEmpty() ? "" : old + "\u0001") + t.replace("\u0001", " ");
            String[] parts = all.split("\u0001"); // keep the last 20, and no more than about 40 KB
            StringBuilder keep = new StringBuilder();
            for (int n = Math.max(0, parts.length - 20); n < parts.length; n++) {
                if (keep.length() + parts[n].length() > 40000) { keep.setLength(0); }
                keep.append(keep.length() == 0 ? "" : "\u0001").append(parts[n]);
            }
            p.edit().putString("sharedNotes", keep.toString()).apply();
            Toast.makeText(this, "Saved to Ember. It's on your first screen", Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
