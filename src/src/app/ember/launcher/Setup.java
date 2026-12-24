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
    private final AppRepo repo;
    private int step;
    private String aiNote = "";
    private boolean aiBusy;

    static Dialog show(Activity a, SharedPreferences prefs, AppRepo repo, Runnable finished) {
        Setup s = new Setup(a, prefs, repo, finished);
        s.draw();
        s.dialog.show();
        return s.dialog;
    }

    private Setup(Activity activity, SharedPreferences p, AppRepo r, Runnable done) {
        a = activity;
        prefs = p;
        repo = r;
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
        final int steps = 7;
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
            head(col, "Recommended settings", "Tap to switch each on or off. Every one of these is in Settings later.");
            flag(col, "Latest message under app names", "noteLines", false);
            flag(col, "Find app shortcuts when searching", "searchShortcuts", true);
            flag(col, "Loop around the home screens", "wrapPages", false);
            flag(col, "Show the latest notification previews", "previews", true);
            flag(col, "Tag new apps with AI (needs the AI step)", "aiTagAuto", true);
        } else if (step == 4) {
            head(col, "Pick pictures", "Choose one to start with. Settings, Background has many more collections and lets you add your own web address.");
            final String bg = prefs.getString("bg", "sky");
            act(col, "Living sky" + (bg.equals("sky") ? " \u2713" : ""), new Runnable() {
                public void run() { prefs.edit().putString("bg", "sky").apply(); draw(); }
            });
            act(col, "My phone wallpaper" + (bg.equals("wallpaper") ? " \u2713" : ""), new Runnable() {
                public void run() { prefs.edit().putString("bg", "wallpaper").apply(); draw(); }
            });
            collection(col, "Nature photos", Walls.DEFAULT);
            collection(col, "Black and white", Walls.BLACK_AND_WHITE);
            collection(col, "Paintings from a museum", Museums.ARTIC + "impressionism");
        } else if (step == 5) {
            head(col, "Folders and tags with AI", "Ember can sort your apps into folders and tag them so search finds them by what they do. "
                    + "It sends app names and package ids to OpenRouter, nothing else. Skip this if you would rather not.");
            if (!Brain.ready(a)) {
                act(col, "Enter my OpenRouter key", new Runnable() {
                    public void run() {
                        Picker.ask(a, "OpenRouter key (from openrouter.ai/keys)", "", new Picker.Text() {
                            public void entered(String text) { SmartSort.setKey(a, text.trim()); draw(); }
                        });
                    }
                });
            } else {
                act(col, aiBusy ? "Working\u2026" : "Sort my apps and tag them", new Runnable() {
                    public void run() { sortAndTag(); }
                });
            }
            if (!aiNote.isEmpty()) {
                TextView n = Ui.text(a, aiNote, 14, Ui.pDim());
                n.setPadding(0, Ui.dp(a, 12), 0, 0);
                col.addView(n);
            }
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

    private void flag(LinearLayout col, String label, final String key, final boolean fallback) {
        act(col, (prefs.getBoolean(key, fallback) ? "\u2713  " : "") + label, new Runnable() {
            public void run() { prefs.edit().putBoolean(key, !prefs.getBoolean(key, fallback)).apply(); draw(); }
        });
    }

    private void collection(LinearLayout col, String label, final String spec) {
        Walls w = new Walls(a, prefs);
        boolean on = prefs.getString("bg", "").equals("repo") && w.chosen().size() == 1 && w.chosen().get(0).equals(spec);
        act(col, label + (on ? " \u2713" : ""), new Runnable() {
            public void run() { new Walls(a, prefs).only(spec); prefs.edit().putBoolean("wallAsk", true).apply(); draw(); }
        });
    }

    private void sortAndTag() {
        if (aiBusy || repo == null) return;
        aiBusy = true;
        aiNote = "Sorting your apps\u2026";
        draw();
        repo.load();
        SmartSort.run(a, repo, false, new SmartSort.Done() {
            public void done(final int sorted, String problem) {
                if (problem != null) { finishAi(problem); return; }
                aiNote = sorted + " apps sorted. Tagging\u2026";
                if (dialog.isShowing()) draw();
                java.util.List<AppInfo> todo = AutoTag.untagged(repo);
                if (todo.isEmpty()) { finishAi(sorted + " apps sorted"); return; }
                AutoTag.run(a, prefs, todo, Integer.MAX_VALUE, new AutoTag.Done() {
                    public void done(int tagged, String err) {
                        finishAi(err == null ? sorted + " apps sorted and " + tagged + " tagged" : err);
                    }
                });
            }
        });
    }

    private void finishAi(String note) {
        aiBusy = false;
        aiNote = note;
        if (dialog.isShowing()) draw();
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
