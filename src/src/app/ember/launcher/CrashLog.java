package app.ember.launcher;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Keeps the last crash on the phone. It is sent to the developer only if the user says so. */
final class CrashLog {
    private static File file(Context c) { return new File(c.getFilesDir(), "crash.txt"); }
    private static File seen(Context c) { return new File(c.getFilesDir(), "crash.seen"); }

    static void install(final Context c) {
        final Thread.UncaughtExceptionHandler next = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    write(c, e);
                } catch (Throwable ignored) { } // never get in the way of the crash itself
                if (next != null) next.uncaughtException(t, e);
            }
        });
    }

    static void write(Context c, Throwable e) throws java.io.IOException {
        StringWriter s = new StringWriter();
        String version = "?";
        try {
            version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        s.write("Ember " + version + ", Android " + Build.VERSION.RELEASE + ", " + Build.MANUFACTURER + " " + Build.MODEL
                + "\n" + new java.util.Date() + "\n\n");
        e.printStackTrace(new PrintWriter(s));
        FileOutputStream out = new FileOutputStream(file(c));
        out.write(s.toString().getBytes("UTF-8"));
        out.close();
        seen(c).delete();
    }

    static String read(Context c) {
        try {
            byte[] all = new byte[(int) Math.min(file(c).length(), 60000)];
            java.io.DataInputStream in = new java.io.DataInputStream(new FileInputStream(file(c)));
            in.readFully(all);
            in.close();
            return new String(all, "UTF-8");
        } catch (java.io.IOException e) {
            return "";
        }
    }

    /** True once after each crash. */
    static boolean fresh(Context c) {
        if (!file(c).exists() || seen(c).exists()) return false;
        try {
            seen(c).createNewFile();
        } catch (java.io.IOException ignored) { }
        return true;
    }

    private static File sent(Context c) { return new File(c.getFilesDir(), "crash.sent"); }

    /** Where reports go: an address put in at build time, or empty if this build has none. */
    static String hook() { return Secrets.CRASH_HOOK; }

    /** Whether this build can send crash reports at all. */
    static boolean canSend() { return Hook.valid(hook()); }

    /** Sends the last crash once. Slow; call off the main thread. Only the crash text, version and phone model go. */
    static void report(Context c) {
        String url = hook();
        File crash = file(c);
        if (!Hook.valid(url) || !crash.exists()) return;
        String stamp = String.valueOf(crash.lastModified());
        try (FileInputStream in = new FileInputStream(sent(c))) {
            byte[] b = new byte[40];
            int n = in.read(b);
            if (n > 0 && new String(b, 0, n, "UTF-8").trim().equals(stamp)) return; // already sent
        } catch (java.io.IOException notYet) { }
        java.net.HttpURLConnection h = null;
        try {
            h = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(10000);
            h.setRequestMethod("POST");
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            h.setRequestProperty("User-Agent", "Ember-launcher");
            try (java.io.OutputStream out = h.getOutputStream()) { out.write(Hook.body(read(c)).getBytes("UTF-8")); }
            int code = h.getResponseCode();
            if (code >= 200 && code < 300) {
                try (FileOutputStream out = new FileOutputStream(sent(c))) { out.write(stamp.getBytes("UTF-8")); }
            }
        } catch (Exception e) {
            // no signal: try again at the next start
        } finally {
            if (h != null) h.disconnect();
        }
    }

    /** Sends a short test message so the developer can see the link works. @return whether Discord accepted it */
    static boolean sendTest(Context c) {
        String url = hook();
        if (!Hook.valid(url)) return false;
        String version = "?";
        try {
            version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        java.net.HttpURLConnection h = null;
        try {
            h = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(10000);
            h.setRequestMethod("POST");
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            h.setRequestProperty("User-Agent", "Ember-launcher");
            String text = "Ember " + version + " on " + Build.MANUFACTURER + " " + Build.MODEL + ": the link works.";
            try (java.io.OutputStream out = h.getOutputStream()) { out.write(Hook.body("Ember test", text).getBytes("UTF-8")); }
            int code = h.getResponseCode();
            return code >= 200 && code < 300;
        } catch (Exception e) {
            return false;
        } finally {
            if (h != null) h.disconnect();
        }
    }

    /** The user's choice: 0 ask after a crash, 1 always send, 2 never. */
    static int choice(android.content.SharedPreferences p) { return p.getInt("crashShare", 0); }

    static void clear(Context c) {
        file(c).delete();
        seen(c).delete();
        sent(c).delete();
    }

    static void copy(Context c) {
        ((android.content.ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE))
                .setPrimaryClip(android.content.ClipData.newPlainText("Ember crash", read(c)));
        android.widget.Toast.makeText(c, "Crash report copied", android.widget.Toast.LENGTH_SHORT).show();
    }
}
