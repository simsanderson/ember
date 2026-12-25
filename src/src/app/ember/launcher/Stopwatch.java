package app.ember.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A stopwatch with laps, in a small window over whatever you were doing. Keeps counting while the window is open. */
final class Stopwatch {
    private Stopwatch() { }

    /** 1:02.34 or 1:02:03.40 for the hour and over. */
    static String format(long ms) {
        long cs = ms / 10 % 100, s = ms / 1000 % 60, m = ms / 60000 % 60, h = ms / 3600000;
        return (h > 0 ? h + ":" + two(m) : String.valueOf(m)) + ":" + two(s) + "." + two(cs);
    }

    private static String two(long n) { return n < 10 ? "0" + n : String.valueOf(n); }

    private static long before, startedAt;
    private static boolean running;
    private static final StringBuilder laps = new StringBuilder();
    private static int lapCount;

    private static long elapsed() { return before + (running ? SystemClock.elapsedRealtime() - startedAt : 0); }

    static void show(Context c) {
        final Handler h = new Handler(Looper.getMainLooper());
        final TextView time = Ui.text(c, format(elapsed()), 44, Ui.INK);
        time.setGravity(Gravity.CENTER);
        time.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        final TextView list = Ui.text(c, laps.toString(), 14, Ui.DIM);
        list.setGravity(Gravity.CENTER);
        final TextView go = Ui.pill(c, running ? "Stop" : "Start", null);
        final TextView lap = Ui.pill(c, "Lap", null);
        final TextView reset = Ui.pill(c, "Reset", null);
        final Runnable tick = new Runnable() {
            public void run() {
                time.setText(format(elapsed()));
                go.setText(running ? "Stop" : "Start");
                if (running) h.postDelayed(this, 40);
            }
        };
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (running) { before = elapsed(); running = false; }
                else { startedAt = SystemClock.elapsedRealtime(); running = true; }
                h.removeCallbacksAndMessages(null);
                tick.run();
            }
        });
        lap.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (elapsed() == 0) return;
                lapCount++;
                laps.insert(0, "Lap " + lapCount + "   " + format(elapsed()) + "\n");
                list.setText(laps.toString());
            }
        });
        reset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                running = false;
                before = 0;
                lapCount = 0;
                laps.setLength(0);
                list.setText("");
                h.removeCallbacksAndMessages(null);
                tick.run();
            }
        });
        LinearLayout buttons = new LinearLayout(c);
        buttons.setGravity(Gravity.CENTER);
        for (TextView b : new TextView[] {reset, lap, go}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1);
            p.setMargins(Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 12));
            buttons.addView(b, p);
        }
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(c, 20), Ui.dp(c, 20), Ui.dp(c, 20), Ui.dp(c, 8));
        col.addView(time);
        col.addView(buttons);
        col.addView(list);
        AlertDialog d = new AlertDialog.Builder(c, Ui.alertTheme()).setView(col).create();
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            public void onDismiss(DialogInterface x) { h.removeCallbacksAndMessages(null); }
        });
        d.show();
        tick.run();
    }
}
