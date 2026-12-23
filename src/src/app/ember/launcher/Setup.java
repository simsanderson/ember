package app.ember.launcher;

import android.app.Activity;
import android.app.Dialog;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The first-run walk-through. Every step can be skipped. */
final class Setup {
    private final Activity a;
    private final SharedPreferences prefs;
    private final Dialog dialog;
    private final Runnable finished;
    private int step;

    static Dialog show(Activity a, SharedPreferences prefs, Runnable finished) {
        Setup s = new Setup(a, prefs, finished);
        s.draw();
        s.dialog.show();
        return s.dialog;
    }

    private Setup(Activity activity, SharedPreferences p, Runnable done) {
        a = activity;
        prefs = p;
        finished = done;
        dialog = new Dialog(a, Ui.fullTheme()) {
            // Coming back from a system screen shows whether it worked.
            @Override public void onWindowFocusChanged(boolean has) { if (has) draw(); }
        };
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface d) {
                prefs.edit().putBoolean("setupDone", true).apply();
                if (finished != null) finished.run();
            }
        });
    }

    private boolean isHome() {
        if (Build.VERSION.SDK_INT < 29) return false;
        RoleManager r = (RoleManager) a.getSystemService(Context.ROLE_SERVICE);
        return r != null && r.isRoleHeld(RoleManager.ROLE_HOME);
    }

    private void open(Intent i) {
        try {
            a.startActivity(i);
        } catch (RuntimeException ignored) { }
    }

    private void draw() {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(a, 28);
        col.setPadding(p, p, p, p);
        final int steps = 5;
        col.addView(Ui.text(a, (step + 1) + " of " + steps, 13, Ui.ACCENT));
        if (step == 0) {
            head(col, "Make Ember your home", "So the home button brings you here, and apps' own shortcuts show up.");
            act(col, isHome() ? "Ember is your home app \u2713" : "Set as home app", new Runnable() {
                public void run() {
                    if (Build.VERSION.SDK_INT >= 29) {
                        RoleManager r = (RoleManager) a.getSystemService(Context.ROLE_SERVICE);
                        if (r != null && r.isRoleAvailable(RoleManager.ROLE_HOME) && !r.isRoleHeld(RoleManager.ROLE_HOME)) {
                            a.startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_HOME), 3);
                            return;
                        }
                    }
                    open(new Intent(Settings.ACTION_HOME_SETTINGS));
                }
            });
        } else if (step == 1) {
            head(col, "Put your apps first", "Usage access lets Ember rank apps by how you really use them. It stays on this phone.");
            act(col, "Open usage access", new Runnable() {
                public void run() { open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
            });
            act(col, "Switch greyed out? Allow restricted settings", new Runnable() {
                public void run() {
                    open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
                }
            });
        } else if (step == 2) {
            head(col, "Dots and music", "Notification access shows a dot on apps that are waiting, and music controls. "
                    + "Ember reads who posted, not what it says.");
            act(col, Dots.allowed(a) ? "Allowed \u2713" : "Open notification access", new Runnable() {
                public void run() { open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); }
            });
        } else if (step == 3) {
            head(col, "Pick a background", "You can change it any time in Settings, with picture collections and your own photos.");
            final String bg = prefs.getString("bg", "sky");
            act(col, "Living sky" + (bg.equals("sky") ? " \u2713" : ""), new Runnable() {
                public void run() { prefs.edit().putString("bg", "sky").apply(); draw(); }
            });
            act(col, "My phone wallpaper" + (bg.equals("wallpaper") ? " \u2713" : ""), new Runnable() {
                public void run() { prefs.edit().putString("bg", "wallpaper").apply(); draw(); }
            });
        } else {
            head(col, "That's it", "Hold an empty space for widgets, pages and Settings.\nHold an app to move, rename or remove it.\n"
                    + "Swipe up for all apps.\nSettings has its own search box.");
        }
        LinearLayout nav = new LinearLayout(a);
        nav.setPadding(0, Ui.dp(a, 28), 0, 0);
        nav.addView(Ui.ppill(a, step == 0 ? "Skip setup" : "Back", new View.OnClickListener() {
            public void onClick(View v) {
                if (step == 0) dialog.dismiss();
                else { step--; draw(); }
            }
        }), new LinearLayout.LayoutParams(0, -2, 1));
        nav.addView(new View(a), Ui.dp(a, 12), 1);
        nav.addView(Ui.ppill(a, step == steps - 1 ? "Done" : "Next", new View.OnClickListener() {
            public void onClick(View v) {
                if (step == steps - 1) dialog.dismiss();
                else { step++; draw(); }
            }
        }), new LinearLayout.LayoutParams(0, -2, 1));
        col.addView(nav);
        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Ui.pBg());
        scroll.setFitsSystemWindows(true);
        scroll.addView(col);
        dialog.setContentView(scroll);
    }

    private void head(LinearLayout col, String title, String text) {
        TextView t = Ui.text(a, title, 28, Ui.pInk());
        t.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 10));
        col.addView(t);
        TextView s = Ui.text(a, text, 16, Ui.pDim());
        s.setPadding(0, 0, 0, Ui.dp(a, 18));
        col.addView(s);
    }

    private void act(LinearLayout col, String label, final Runnable r) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(a, 8);
        col.addView(Ui.ppill(a, label, new View.OnClickListener() {
            public void onClick(View v) { r.run(); }
        }), lp);
    }
}
