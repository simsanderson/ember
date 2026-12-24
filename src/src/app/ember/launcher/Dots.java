package app.ember.launcher;

import android.app.Notification;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Waiting notifications: a mark on the icon, and their first lines in its hold menu. Held in memory
 * only; nothing is saved or sent anywhere.
 */
public final class Dots extends NotificationListenerService {
    static volatile Set<String> active = Collections.emptySet();
    static volatile boolean show = true;
    static Runnable changed;
    static volatile boolean counts; // a number instead of a dot
    private static volatile java.util.Map<String, java.util.List<Note>> notes = Collections.emptyMap();
    private static volatile java.util.Map<String, Integer> totals = Collections.emptyMap();
    private static Dots listening;

    static final class Note {
        final String id, title, text;
        final android.app.PendingIntent open;
        final boolean goesWhenOpened;
        final Notification.Action[] actions;
        Note(String id, String title, String text, android.app.PendingIntent open, boolean goes, Notification.Action[] actions) {
            this.id = id; this.title = title; this.text = text; this.open = open; this.goesWhenOpened = goes;
            this.actions = actions == null ? new Notification.Action[0] : actions;
        }
    }

    static java.util.List<Note> notes(AppInfo a) {
        java.util.List<Note> out = notes.get(key(a));
        return out == null ? Collections.<Note>emptyList() : out;
    }

    /** One line for each waiting notification: the app, then what it says. For a digest the person asked for. */
    static java.util.List<String> digestLines(java.util.List<AppInfo> apps, int most) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (AppInfo a : apps) {
            for (Note n : notes(a)) {
                if (out.size() >= most) return out;
                String said = ((n.title == null ? "" : n.title) + ": " + (n.text == null ? "" : n.text)).replace('\n', ' ').trim();
                if (said.length() > 3) out.add(a.label + " - " + (said.length() > 140 ? said.substring(0, 140) : said));
            }
        }
        return out;
    }

    static int count(AppInfo a) {
        Integer n = totals.get(key(a));
        return n == null ? 0 : n;
    }

    /** Does what tapping it in the shade would do. */
    static boolean open(Note n) {
        if (n.open == null) return false;
        try {
            android.os.Bundle how = null;
            if (android.os.Build.VERSION.SDK_INT >= 34) { // Android 14 wants the launcher to say it means it
                android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic();
                o.getClass().getMethod("setPendingIntentBackgroundActivityStartMode", int.class).invoke(o, 1);
                how = o.toBundle();
            }
            n.open.send(null, 0, null, null, null, null, how);
        } catch (Exception e) {
            return false;
        }
        if (n.goesWhenOpened && listening != null) {
            try {
                listening.cancelNotification(n.id);
            } catch (RuntimeException ignored) { }
        }
        return true;
    }

    /** True when this action wants some typed text, such as Reply. */
    static boolean wantsText(Notification.Action a) {
        return a.getRemoteInputs() != null && a.getRemoteInputs().length > 0;
    }

    /** Runs one of a notification's own buttons, such as Mark as read or Reply (with text). */
    static boolean act(Context c, Notification.Action a, String reply) {
        if (a == null || a.actionIntent == null) return false;
        try {
            if (wantsText(a)) {
                if (reply == null || reply.trim().isEmpty()) return false;
                android.app.RemoteInput[] inputs = a.getRemoteInputs();
                android.os.Bundle results = new android.os.Bundle();
                for (android.app.RemoteInput in : inputs) results.putCharSequence(in.getResultKey(), reply.trim());
                Intent fill = new Intent();
                android.app.RemoteInput.addResultsToIntent(inputs, fill, results);
                a.actionIntent.send(c, 0, fill);
            } else {
                a.actionIntent.send();
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Dismisses every waiting notification of an app. Returns how many it asked Android to clear. */
    static int clear(AppInfo a) {
        if (listening == null) return 0;
        int n = 0;
        for (Note note : new java.util.ArrayList<Note>(notes(a))) {
            try {
                listening.cancelNotification(note.id);
                n++;
            } catch (RuntimeException ignored) { }
        }
        return n;
    }

    static boolean allowed(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(c.getPackageName() + "/");
    }

    static String key(AppInfo a) { return a.component.getPackageName() + "/" + a.user.hashCode(); }

    @Override public void onListenerConnected() {
        listening = this;
        recount();
    }
    @Override public void onNotificationPosted(StatusBarNotification n) {
        count(n);
        recount();
    }

    private final java.util.Map<String, Long> counted = new java.util.HashMap<String, Long>();

    /** Adds to the daily digest: one for each notification an app posts, and nothing about what it says. */
    private void count(StatusBarNotification n) {
        try {
            if (!getSharedPreferences("ember", MODE_PRIVATE).getBoolean("digestOn", true)) return;
            int flags = n.getNotification().flags;
            if (n.isOngoing() || (flags & Notification.FLAG_GROUP_SUMMARY) != 0 || n.getPackageName().equals(getPackageName())) return;
            Long was = counted.get(n.getKey());
            if (was != null && was == n.getPostTime()) return;
            counted.put(n.getKey(), n.getPostTime());
            if (counted.size() > 500) counted.clear();
            Digest.shared(new java.io.File(getNoBackupFilesDir(), "digest.txt")).add(Walls.today(), n.getPackageName());
        } catch (RuntimeException ignored) { }
    }
    @Override public void onNotificationRemoved(StatusBarNotification n) { recount(); }
    @Override public void onListenerDisconnected() {
        listening = null;
        try { Digest.shared(new java.io.File(getNoBackupFilesDir(), "digest.txt")).save(); } catch (RuntimeException ignored) { }
        publish(new HashSet<String>(), new java.util.HashMap<String, java.util.List<Note>>(), new java.util.HashMap<String, Integer>());
    }

    private void recount() {
        Set<String> now = new HashSet<String>();
        java.util.Map<String, java.util.List<Note>> found = new java.util.HashMap<String, java.util.List<Note>>();
        java.util.Map<String, Integer> many = new java.util.HashMap<String, Integer>();
        try {
            RankingMap ranking = getCurrentRanking();
            Ranking r = new Ranking();
            for (StatusBarNotification n : getActiveNotifications()) {
                int flags = n.getNotification().flags;
                if (n.isOngoing() || (flags & Notification.FLAG_GROUP_SUMMARY) != 0) continue;
                if (ranking != null && ranking.getRanking(n.getKey(), r) && !r.canShowBadge()) continue;
                String key = n.getPackageName() + "/" + n.getUser().hashCode();
                now.add(key);
                Notification note = n.getNotification();
                Integer had = many.get(key);
                many.put(key, (had == null ? 0 : had) + Math.max(1, note.number));
                if (note.visibility == Notification.VISIBILITY_SECRET || note.extras == null) continue;
                CharSequence title = note.extras.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence text = note.extras.getCharSequence(Notification.EXTRA_TEXT);
                if (title == null && text == null) continue;
                java.util.List<Note> list = found.get(key);
                if (list == null) found.put(key, list = new java.util.ArrayList<Note>());
                list.add(new Note(n.getKey(), line(title, 60), line(text, 120), note.contentIntent,
                        (flags & Notification.FLAG_AUTO_CANCEL) != 0, note.actions));
            }
        } catch (RuntimeException e) {
            return; // the system can revoke access between calls
        }
        publish(now, found, many);
    }

    static String line(CharSequence s, int most) {
        if (s == null) return "";
        String t = s.toString().replace('\n', ' ').trim();
        return t.length() > most ? t.substring(0, most - 1) + "\u2026" : t;
    }

    private static void publish(final Set<String> now, final java.util.Map<String, java.util.List<Note>> found,
            final java.util.Map<String, Integer> many) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() {
                active = now;
                notes = found;
                totals = many;
                if (changed != null) changed.run();
            }
        });
    }

    /** What the newest waiting notification of an app says, or "" when the setting is off or nothing is waiting. */
    static String line(android.content.SharedPreferences prefs, AppInfo a) {
        if (a == null || !prefs.getBoolean("noteLines", false) || !prefs.getBoolean("previews", true)) return "";
        java.util.List<Note> waiting = notes(a);
        if (waiting.isEmpty()) return "";
        Note n = waiting.get(0);
        return ((n.title == null || n.title.isEmpty() ? "" : n.title + ": ") + (n.text == null ? "" : n.text)).replace('\n', ' ').trim();
    }

    /** The small grey line under an icon's name on the home screen. It follows the notifications by itself. */
    static final class NoteLine extends android.widget.TextView {
        private final AppInfo app;
        private final android.content.SharedPreferences prefs;
        NoteLine(Context c, AppInfo a, android.content.SharedPreferences p) {
            super(c);
            app = a;
            prefs = p;
            setTextSize(10);
            setTextColor(Ui.DIM);
            setMaxLines(2);
            setEllipsize(android.text.TextUtils.TruncateAt.END);
            setGravity(android.view.Gravity.CENTER);
            refresh();
        }
        void refresh() {
            String t = line(prefs, app);
            if (!t.contentEquals(getText())) setText(t);
            int want = t.isEmpty() ? GONE : VISIBLE;
            if (getVisibility() != want) setVisibility(want);
        }
    }

    static void redraw(View v) {
        if (v instanceof NoteLine) ((NoteLine) v).refresh();
        v.invalidate();
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) redraw(g.getChildAt(i));
        }
    }

    /** An app icon that grows a dot when something is waiting. */
    static final class Icon extends Drawable {
        private final AppInfo app;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private int alpha = 255;
        Icon(AppInfo a) { app = a; }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(alpha);
            paint.setColorFilter(Ui.iconFilter());
            int live = Ui.live && app.inside == null && app.component != null ? Hands.kind(app.component.getPackageName()) : Hands.NONE;
            if (live != Hands.NONE) drawLive(c, b, live);
            else c.drawBitmap(app.icon, null, b, paint);
            paint.setColorFilter(null);
            boolean dot = app.inside == null && active.contains(key(app));
            if (app.inside != null) for (AppInfo in : app.inside) dot |= active.contains(key(in));
            if (!show || !dot) return;
            int number = 0;
            if (counts) {
                if (app.inside == null) number = count(app);
                else for (AppInfo in : app.inside) number += count(in);
            }
            if (number > 0) {
                float r = b.width() * 0.19f, x = b.right - r * 0.85f, y = b.top + r * 0.85f;
                c.drawCircle(x, y, r * 1.15f, paint);
                paint.setColor(Ui.ACCENT);
                c.drawCircle(x, y, r, paint);
                paint.setColor(0xFF1C1830);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(r * (number > 99 ? 0.95f : 1.25f));
                paint.setFakeBoldText(true);
                c.drawText(number > 99 ? "99+" : String.valueOf(number), x, y - (paint.ascent() + paint.descent()) / 2, paint);
                paint.setFakeBoldText(false);
                return;
            }
            float r = b.width() * 0.13f, x = b.right - r * 1.05f, y = b.top + r * 1.05f;
            c.drawCircle(x, y, r * 1.25f, paint);
            paint.setColor(Ui.ACCENT);
            c.drawCircle(x, y, r, paint);
        }
        /** Today's date on the calendar, or the time on the clock, drawn fresh each time. */
        private void drawLive(Canvas c, Rect b, int kind) {
            float w = b.width(), r = w * 0.24f;
            java.util.Calendar now = java.util.Calendar.getInstance();
            android.graphics.RectF box = new android.graphics.RectF(b.left + w * 0.04f, b.top + w * 0.04f, b.right - w * 0.04f, b.bottom - w * 0.04f);
            if (kind == Hands.CALENDAR) {
                paint.setColor(0xFFF6F3FA);
                c.drawRoundRect(box, r, r, paint);
                c.save();
                c.clipRect(box.left, box.top, box.right, box.top + w * 0.3f);
                paint.setColor(Ui.ACCENT);
                c.drawRoundRect(box, r, r, paint);
                c.restore();
                String day = new java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(now.getTime()).toUpperCase(java.util.Locale.getDefault());
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setFakeBoldText(true);
                paint.setColor(0xFF1C1830);
                paint.setTextSize(w * 0.17f);
                c.drawText(day.length() > 3 ? day.substring(0, 3) : day, b.centerX(), box.top + w * 0.215f, paint);
                paint.setTextSize(w * 0.46f);
                c.drawText(String.valueOf(now.get(java.util.Calendar.DAY_OF_MONTH)), b.centerX(), box.bottom - w * 0.17f, paint);
                paint.setFakeBoldText(false);
            } else {
                paint.setColor(0xFF1C1830);
                c.drawRoundRect(box, r, r, paint);
                float cx = b.centerX(), cy = b.centerY(), face = w * 0.37f;
                paint.setColor(0xFFF6F3FA);
                c.drawCircle(cx, cy, face, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setColor(0xFF1C1830);
                paint.setStrokeWidth(w * 0.025f);
                for (int i = 0; i < 12; i += 3) {
                    double a = Math.toRadians(i * 30);
                    c.drawLine(cx + (float) Math.sin(a) * face * 0.78f, cy - (float) Math.cos(a) * face * 0.78f,
                            cx + (float) Math.sin(a) * face * 0.92f, cy - (float) Math.cos(a) * face * 0.92f, paint);
                }
                hand(c, cx, cy, Hands.hour(now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE)), face * 0.5f, w * 0.055f);
                hand(c, cx, cy, Hands.minute(now.get(java.util.Calendar.MINUTE), now.get(java.util.Calendar.SECOND)), face * 0.78f, w * 0.04f);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Ui.ACCENT);
                c.drawCircle(cx, cy, w * 0.04f, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setStrokeCap(Paint.Cap.BUTT);
            paint.setColor(0xFFFFFFFF);
        }

        private void hand(Canvas c, float cx, float cy, float degrees, float length, float width) {
            double a = Math.toRadians(degrees);
            paint.setStrokeWidth(width);
            paint.setColor(0xFF1C1830);
            c.drawLine(cx, cy, cx + (float) Math.sin(a) * length, cy - (float) Math.cos(a) * length, paint);
        }

        @Override public int getIntrinsicWidth() { return app.icon.getWidth(); }
        @Override public int getIntrinsicHeight() { return app.icon.getHeight(); }
        @Override public void setAlpha(int a) { alpha = a; paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
