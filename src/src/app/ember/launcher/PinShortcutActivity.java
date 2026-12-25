package app.ember.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.os.Bundle;
import android.widget.Toast;

/**
 * Android asks the home app to confirm when an app wants a shortcut on the home screen, such as
 * Chrome's "Install app" and "Add to Home screen". A home app that does not answer makes those fail.
 * Ember accepts them; the shortcut then turns up in search.
 */
public final class PinShortcutActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            Intent i = getIntent();
            LauncherApps la = (LauncherApps) getSystemService(LAUNCHER_APPS_SERVICE);
            LauncherApps.PinItemRequest r = i == null || la == null ? null : la.getPinItemRequest(i);
            if (r != null && r.getRequestType() == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT
                    && r.isValid() && r.accept()) {
                CharSequence name = r.getShortcutInfo() == null ? null : r.getShortcutInfo().getShortLabel();
                ShortcutIndex.stale();
                android.content.SharedPreferences p = getSharedPreferences("ember", MODE_PRIVATE);
                String label = (name == null ? "Shortcut" : name.toString()).replace('\u0001', ' ').replace('\n', ' ');
                p.edit().putString("newShortcuts", p.getString("newShortcuts", "") + r.getShortcutInfo().getPackage()
                        + "\u0001" + r.getShortcutInfo().getId() + "\u0001" + label + "\n").apply(); // home puts it on a screen
                Toast.makeText(this, (name == null ? "Shortcut" : name) + " added to your first screen", Toast.LENGTH_LONG).show();
            }
        } catch (RuntimeException ignored) { }
        finish();
    }
}
