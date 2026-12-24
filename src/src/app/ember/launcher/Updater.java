package app.ember.launcher;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** Finds the newest Ember in a private GitHub repository's releases and installs it over this one. */
final class Updater {
    private Updater() { }

    interface Checked {
        /** found is null when problem is null too: nothing newer. Runs on the main thread. */
        void got(GitUpdate.Found found, String problem);
    }

    interface Done {
        /** problem is null once Android's install prompt is on its way. Runs on the main thread. */
        void done(String problem);
    }

    private static final Handler main = new Handler(Looper.getMainLooper());
    static volatile boolean busy;

    /** Kept where Android never backs it up, and Ember's own backup never reads. */
    private static File tokenFile(Context c) { return new File(c.getNoBackupFilesDir(), "github-token"); }

    /** Ember's releases are public, so no key is used. An old saved one from an earlier version is wiped. */
    static String token(Context c) {
        tokenFile(c).delete();
        return "";
    }

    static String repo(SharedPreferences p) {
        return GitUpdate.DEFAULT_REPO;
    }

    static String versionName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    private static HttpURLConnection open(String url, String token, String accept) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(60000);
        h.setInstanceFollowRedirects(false); // the token goes to GitHub's API and nowhere else
        h.setRequestProperty("User-Agent", "EmberLauncher");
        h.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        if (accept != null) h.setRequestProperty("Accept", accept);
        if (token != null) h.setRequestProperty("Authorization", "Bearer " + token);
        return h;
    }

    private static byte[] read(InputStream in, int most) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) > 0 && out.size() <= most; ) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    /** Looks at the latest release. */
    static void check(final Context c, final SharedPreferences p, final Checked cb) {
        final String stored = token(c), repo = repo(p), have = versionName(c);
        final String token = stored.isEmpty() ? null : stored; // a public repository needs none
        new Thread() {
            @Override public void run() {
                GitUpdate.Found found = null;
                String problem = null;
                try {
                    // The web address first: GitHub's API only allows about 60 questions an hour from one network.
                    String web = latestFromWeb(repo);
                    if (!web.isEmpty()) {
                        if (Update.newer(have, web)) {
                            found = GitUpdate.fromWeb(repo, web);
                            found.notes = notesFromWeb(repo, web);
                        }
                        final GitUpdate.Found easy = found;
                        main.post(new Runnable() { public void run() { cb.got(easy, null); } });
                        return;
                    }
                    HttpURLConnection h = open(GitUpdate.latestUrl(repo), token, "application/vnd.github+json");
                    try {
                        int code = h.getResponseCode();
                        if (code == 401) problem = "GitHub didn't accept the request";
                        else if (code == 403 || code == 429) problem = "GitHub is limiting requests from your network. Try again in an hour";
                        else if (code == 404) problem = "No release found";
                        else if (code != 200) problem = "GitHub error " + code;
                        else {
                            GitUpdate.Found f = GitUpdate.parse(new String(read(h.getInputStream(), 400000), "UTF-8"), repo);
                            if (f == null) problem = "The newest release has no Ember file I can use";
                            else if (Update.newer(have, f.version)) found = f;
                        }
                    } finally {
                        h.disconnect();
                    }
                } catch (IOException e) {
                    problem = "Couldn't reach GitHub";
                } catch (RuntimeException e) {
                    problem = "The answer couldn't be read";
                }
                final GitUpdate.Found f = found;
                final String bad = problem;
                main.post(new Runnable() { public void run() { cb.got(f, bad); } });
            }
        }.start();
    }

    /** The newest version, from where github.com sends "latest", or "" if that didn't work. */
    private static String latestFromWeb(String repo) {
        try {
            HttpURLConnection h = open(GitUpdate.webLatest(repo), null, null);
            try {
                int code = h.getResponseCode();
                return code >= 300 && code < 400 ? GitUpdate.versionFromRedirect(h.getHeaderField("Location"), repo) : "";
            } finally {
                h.disconnect();
            }
        } catch (IOException e) {
            return "";
        }
    }

    private static String notesFromWeb(String repo, String version) {
        try {
            byte[][] into = new byte[1][];
            fetch(GitUpdate.assetUrl(repo, version, "notes.txt"), null, null, into);
            String t = new String(into[0], "UTF-8");
            return t.length() > 800 ? t.substring(0, 800) : t;
        } catch (Exception e) {
            return "";
        }
    }

    /** Streams an asset to a file (or memory when file is null) and returns its SHA-256. */
    private static String fetch(String url, String token, File file, byte[][] into) throws Exception {
        HttpURLConnection h = open(url, token, "application/octet-stream");
        try {
            int code = h.getResponseCode();
            if (code >= 300 && code < 400) { // GitHub hands over a short-lived address on its storage host, which gets no token
                String to = h.getHeaderField("Location");
                if (to == null || !to.startsWith("https://")) throw new IOException("Unexpected answer from GitHub");
                h.disconnect();
                h = open(to, null, null);
                code = h.getResponseCode();
            }
            if (code != 200) throw new IOException("GitHub error " + code);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            InputStream in = h.getInputStream();
            OutputStream out = file == null ? new ByteArrayOutputStream() : new FileOutputStream(file);
            byte[] buf = new byte[65536];
            long total = 0;
            for (int n; (n = in.read(buf)) > 0; ) {
                total += n;
                if (total > 300L * 1024 * 1024) throw new IOException("The file is too large");
                md.update(buf, 0, n);
                out.write(buf, 0, n);
            }
            out.close();
            in.close();
            if (file == null) into[0] = ((ByteArrayOutputStream) out).toByteArray();
            StringBuilder hex = new StringBuilder();
            for (byte b : md.digest()) hex.append(String.format("%02x", b));
            return hex.toString();
        } finally {
            h.disconnect();
        }
    }

    /** Downloads the release, checks it is this app at the promised version, and hands it to Android to install. */
    static void install(final Context c, final SharedPreferences p, final GitUpdate.Found f, final Done cb) {
        if (busy) return;
        if (!c.getPackageManager().canRequestPackageInstalls()) {
            try {
                c.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + c.getPackageName()))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException ignored) { }
            cb.done("Allow Ember to install apps on the screen that just opened, then try again");
            return;
        }
        busy = true;
        final String stored = token(c), token = stored.isEmpty() ? null : stored;
        new Thread() {
            @Override public void run() {
                String problem = null;
                File dir = new File(c.getCacheDir(), "update"), apk = new File(dir, "ember-" + f.version + ".apk");
                try {
                    dir.mkdirs();
                    File[] old = dir.listFiles();
                    if (old != null) for (File o : old) o.delete();
                    String got = fetch(f.apkUrl, token, apk, null);
                    String want = f.digest;
                    if (want.isEmpty() && !f.shaUrl.isEmpty()) {
                        byte[][] sha = new byte[1][];
                        fetch(f.shaUrl, token, null, sha);
                        want = GitUpdate.hashIn(new String(sha[0], "UTF-8"));
                    }
                    if (!want.isEmpty() && !want.equals(got)) throw new IOException("The download was damaged. Try again");
                    PackageInfo info = c.getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
                    if (info == null || !c.getPackageName().equals(info.packageName) || !f.version.equals(info.versionName)) {
                        throw new IOException("That file isn't Ember " + f.version);
                    }
                    commit(c, apk);
                } catch (IOException e) {
                    problem = e.getMessage() == null ? "The download failed" : e.getMessage();
                } catch (Exception e) {
                    problem = "The update couldn't be installed";
                }
                final String bad = problem;
                busy = false;
                main.post(new Runnable() { public void run() { cb.done(bad); } });
            }
        }.start();
    }

    private static void commit(Context c, File apk) throws IOException {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(c.getPackageName());
        if (android.os.Build.VERSION.SDK_INT >= 31) { // after Ember has updated itself once, Android can skip its own confirmation
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        }
        int id = pi.createSession(params);
        PackageInstaller.Session s = pi.openSession(id);
        try {
            OutputStream out = s.openWrite("ember", 0, apk.length());
            InputStream in = new FileInputStream(apk);
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            in.close();
            s.fsync(out);
            out.close();
            Intent back = new Intent(c, InstallReceiver.class).setAction("app.ember.launcher.INSTALLED").setPackage(c.getPackageName());
            PendingIntent pending = PendingIntent.getBroadcast(c, id, back, PendingIntent.FLAG_UPDATE_CURRENT | 0x02000000); // mutable: Android adds the result
            s.commit(pending.getIntentSender());
        } catch (IOException e) {
            s.abandon();
            throw e;
        } finally {
            s.close();
        }
    }
}
