package app.ember.launcher;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;

public final class EmberApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        CrashLog.install(this);
        final Context app = this;
        if (CrashLog.canSend() && CrashLog.choice(getSharedPreferences("ember", MODE_PRIVATE)) == 1) {
            new Thread() { // "Always send": the last crash goes out in the background
                @Override public void run() { try { CrashLog.report(app); } catch (Throwable ignored) { } }
            }.start();
        }
        new Walls(this, getSharedPreferences("ember", MODE_PRIVATE)).forgetKey();
        final SharedPreferences prefs = getSharedPreferences("ember", MODE_PRIVATE);
        Ui.system(this);
        Ui.load(prefs);
        Ui.ACCENT = Ui.chosen(prefs.getInt("accentChoice", 0));
        if (prefs.getBoolean("accentPic", false) && prefs.contains("accentColor")) Ui.ACCENT = prefs.getInt("accentColor", Ui.DEFAULT_ACCENT);
        if (prefs.getInt("accentChoice", 0) != 0) Ui.ACCENT = Ui.chosen(prefs.getInt("accentChoice", 0));
        // "Each time I unlock": note that the screen went off, and the next time home shows a new picture.
        registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (prefs.getInt("wallEvery", 24) < 0) prefs.edit().putBoolean("wallUnlock", true).apply();
            }
        }, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }
}
