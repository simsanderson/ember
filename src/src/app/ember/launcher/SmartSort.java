package app.ember.launcher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Folders chosen by a model, through the user's own OpenRouter key. */
final class SmartSort {
    static String endpoint = "https://openrouter.ai/api/v1/chat/completions";
    static final String DEFAULT_MODEL = "~anthropic/claude-sonnet-latest";
    static volatile boolean running;

    interface Done {
        /** problem is null when it worked. */
        void done(int sorted, String problem);
    }

    /** Android never backs this folder up, and Ember's own backup doesn't read it. */
    private static File keyFile(Context c) { return new File(c.getNoBackupFilesDir(), "openrouter"); }

    static String key(Context c) {
        try {
            FileInputStream in = new FileInputStream(keyFile(c));
            return text(in).trim();
        } catch (IOException e) {
            return "";
        }
    }

    static void setKey(Context c, String key) {
        if (key.trim().isEmpty()) {
            keyFile(c).delete();
            return;
        }
        try {
            FileOutputStream out = new FileOutputStream(keyFile(c));
            out.write(key.trim().getBytes("UTF-8"));
            out.close();
        } catch (IOException e) {
            android.widget.Toast.makeText(c, "The key couldn't be saved", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    /** Sorts every app, or only those no folder has been chosen for yet. */
    static void run(final Context c, final AppRepo repo, final boolean onlyNew, final Done done) {
        if (running) return;
        final String key = key(c);
        final List<AppInfo> apps = new ArrayList<AppInfo>();
        for (AppInfo a : repo.apps) {
            if (!onlyNew || !repo.sorted(a)) apps.add(a);
        }
        if (key.isEmpty() || apps.isEmpty()) return;
        final List<String> lines = new ArrayList<String>();
        for (AppInfo a : apps) lines.add(a.label.replace('|', ' ').replace('\n', ' ') + "|" + a.component.getPackageName());
        final List<String> folders = onlyNew ? repo.aiFolderNames() : new ArrayList<String>();
        final String model = repo.prefs.getString("aiModel", DEFAULT_MODEL);
        final Handler main = new Handler(Looper.getMainLooper());
        running = true;
        new Thread() {
            @Override public void run() {
                Map<Integer, String> found = null;
                String problem = null;
                try {
                    found = AiSort.read(ask(key, model, AiSort.question(lines, folders)), lines.size());
                    // A cut-off or muddled answer must not scramble what is there.
                    if (found.size() < lines.size() * 0.8) problem = "The model's answer was incomplete. Try another model.";
                } catch (IOException e) {
                    problem = e.getMessage();
                } catch (Exception e) {
                    problem = "The reply couldn't be read";
                }
                final Map<Integer, String> result = found;
                final String failed = problem;
                main.post(new Runnable() {
                    public void run() {
                        running = false;
                        if (failed == null) {
                            repo.applySort(apps, result, !onlyNew);
                            done.done(result.size(), null);
                        } else done.done(0, failed);
                    }
                });
            }
        }.start();
    }

    private static String ask(String key, String model, String question) throws Exception {
        return ask(key, model, AiSort.RULES, question, 12000);
    }

    /** One question to the model through the person's own key. Blocks, so never call it on the main thread. */
    static String ask(String key, String model, String rules, String question, int most) throws Exception {
        JSONObject body = new JSONObject().put("model", model).put("max_tokens", most).put("messages", new JSONArray()
                .put(new JSONObject().put("role", "system").put("content", rules))
                .put(new JSONObject().put("role", "user").put("content", question)));
        HttpURLConnection h = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            h.setConnectTimeout(15000);
            h.setReadTimeout(180000);
            h.setRequestMethod("POST");
            h.setDoOutput(true);
            h.setInstanceFollowRedirects(false); // the key goes nowhere else
            h.setRequestProperty("Authorization", "Bearer " + key);
            h.setRequestProperty("Content-Type", "application/json");
            h.setRequestProperty("X-Title", "Ember");
            h.getOutputStream().write(body.toString().getBytes("UTF-8"));
            int code = h.getResponseCode();
            String text = text(code < 400 ? h.getInputStream() : h.getErrorStream());
            if (code != 200) {
                if (code == 401) throw new IOException("OpenRouter didn't accept the key");
                if (code == 402) throw new IOException("Your OpenRouter account is out of credit");
                String said = "";
                try {
                    said = ": " + new JSONObject(text).getJSONObject("error").getString("message");
                } catch (org.json.JSONException ignored) { }
                throw new IOException("OpenRouter error " + code + said);
            }
            return new JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content");
        } finally {
            h.disconnect();
        }
    }

    private static String text(InputStream in) throws IOException {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) > 0 && out.size() < 2000000; ) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }
}
