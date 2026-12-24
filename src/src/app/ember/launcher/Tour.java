package app.ember.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;

/** A short walk through the gestures, a card at a time. The full list is in How to use Ember. */
final class Tour {
    private Tour() { }

    private static final String[][] CARDS = {
        {"Welcome to Ember", "A quick look at what your fingers can do. It takes under a minute, and it's always in Settings, Help and privacy."},
        {"Apps", "Swipe up from home, or tap the dots in the dock, for all your apps.\n\nType there to search. Apps, contacts, settings and sums all turn up in the same box."},
        {"Hold an app", "Hold any icon for its menu: shortcuts, the latest message, Edit, Uninstall.\n\nKeep your finger down and move, and it becomes a drag so you can place it where you like."},
        {"Hold empty space", "Hold a bare spot on home to add widgets, apps or folders, change the picture, or open Settings."},
        {"Screens", "Swipe sideways for your other screens. Hold empty space, then Screens, to name them or hide the ones you don't want.\n\nOn a folding phone, each screen can have its own picture."},
        {"Make it yours", "Settings has the look, the dock, the gestures and the AI helpers. Ask Ember in search can change settings for you when you add an OpenRouter key."},
    };

    static void show(final Activity a, final SharedPreferences prefs) {
        prefs.edit().putBoolean("tourDone", true).apply();
        page(a, 0);
    }

    private static void page(final Activity a, final int i) {
        if (a.isDestroyed()) return;
        AlertDialog.Builder b = new AlertDialog.Builder(a, Ui.alertTheme()).setTitle(CARDS[i][0]).setMessage(CARDS[i][1] + "\n\n" + (i + 1) + " of " + CARDS.length);
        if (i + 1 < CARDS.length) {
            b.setPositiveButton("Next", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { page(a, i + 1); }
            });
            b.setNegativeButton("Skip", null);
        } else {
            b.setPositiveButton("Done", null);
            b.setNegativeButton("Back", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { page(a, i - 1); }
            });
        }
        if (i > 0 && i + 1 < CARDS.length) {
            b.setNeutralButton("Back", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { page(a, i - 1); }
            });
        }
        b.show();
    }
}
