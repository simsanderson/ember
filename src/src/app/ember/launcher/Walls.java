package app.ember.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Daily background pictures from public GitHub repositories and museums. The only part of Ember that goes online for pictures. */
final class Walls {
    /** 16 photos, each free to use: see debian/copyright in that repository. */
    static final String DEFAULT = "elementary/wallpapers/backgrounds";

    /** Not a repository: a bundled list of pictures whose pixels were checked to be black and white. */
    static final String BLACK_AND_WHITE = "builtin:blackandwhite";
    /** Not a repository either: scenery picked by eye from a collection that also holds character art. */
    static final String ANIME_SCENERY = "builtin:animescenery";

    /** Also a bundled list: drawn portraits picked by eye from the same collection. */
    static final String ANIME_PORTRAITS = "builtin:animeportraits";

    /** A short bundled list of paintings, prints and moody art, picked by eye. */
    static final String ARTWORK = "builtin:artwork";

    /** The pictures the user saved from the Pictures menu, kept on the phone. */
    static final String LOVED = "builtin:loved";

    static boolean bundled(String spec) {
        return spec.equals(BLACK_AND_WHITE) || spec.equals(ANIME_SCENERY) || spec.equals(ANIME_PORTRAITS) || spec.equals(ARTWORK) || spec.equals(LOVED);
    }

    List<String> bundledList(String spec) {
        List<String> out = new ArrayList<String>();
        int res = spec.equals(ANIME_SCENERY) ? R.raw.animescenery
                : spec.equals(ANIME_PORTRAITS) ? R.raw.animegirls : spec.equals(ARTWORK) ? R.raw.artwork : R.raw.blackwhite;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(ctx.getResources().openRawResource(res), "UTF-8"))) {
            for (String line; (line = in.readLine()) != null; ) if (line.startsWith("https://")) out.add(line);
        } catch (IOException e) {
            out.clear();
        }
        return out;
    }

    List<String> blackAndWhite() { return bundledList(BLACK_AND_WHITE); }

    static final class Source {
        final String group, spec, title, note;
        Source(String group, String spec, String title, String note) {
            this.group = group; this.spec = spec; this.title = title; this.note = note;
        }
    }

    /** By subject, then by name. Folders that were present and held pictures when this version was built. */
    static final Source[] SOURCES = {
        new Source("Black and white", BLACK_AND_WHITE,
                "Black and white mix", "Checked pixel by pixel \u00B7 128 \u00B7 several repos"),
        new Source("Black and white", "dharmx/walls/monochrome",
                "Misty hills and surf", "Moody black and white photos \u00B7 51 \u00B7 dharmx, no licence stated"),
        new Source("Black and white", "FrenzyExists/wallpapers/Monochrome",
                "Moons, cats and line art", "Dark drawings and photos \u00B7 44 \u00B7 FrenzyExists, MIT"),
        new Source("Black and white", "qvuv/walls/monochrome",
                "Mountains and lighthouses", "Black and white scenery \u00B7 34 \u00B7 qvuv, no licence stated"),
        new Source("Black and white", "vyrx-dev/Wallpapers/monochrome",
                "Quiet and dark", "Fog, piers, street lamps, some artwork \u00B7 30 \u00B7 vyrx-dev, no licence stated"),
        new Source("Landscapes and nature", "l3ct3r/wallpapers/Nature",
                "Big nature mix", "Waterfalls, forests, rivers \u00B7 272 \u00B7 l3ct3r, public domain"),
        new Source("Landscapes and nature", "makccr/wallpapers/wallpapers/landscape",
                "Bright landscapes", "Lakes, fjords, green valleys \u00B7 27 \u00B7 makccr, no licence stated"),
        new Source("Landscapes and nature", "dharmx/walls/nature",
                "Dark leaves and coasts", "Deep green, moody photos \u00B7 65 \u00B7 dharmx, no licence stated"),
        new Source("Landscapes and nature", DEFAULT,
                "elementary OS favourites", "Canyons, peaks, aurora, flowers \u00B7 16 \u00B7 each free to use"),
        new Source("Landscapes and nature", "dharmx/walls/mountain",
                "Mountain peaks", "Snow, dusk and misty summits \u00B7 47 \u00B7 dharmx, no licence stated"),
        new Source("Landscapes and nature", "decaycs/wallpapers/landscapes",
                "Poster-style landscapes", "Flat coral and teal skies \u00B7 118 \u00B7 decaycs, no licence stated"),
        new Source("Landscapes and nature", "rose-pine/wallpapers/photography",
                "Seashore and twilight", "Waves, meadows, evening skies \u00B7 18 \u00B7 Ros\u00E9 Pine, CC0"),
        new Source("Landscapes and nature", "joelazar/wallpapers/unsplash",
                "Winter roads and night skies", "Unsplash scenery \u00B7 35 \u00B7 joelazar"),
        new Source("Flowers and animals", "FrenzyExists/wallpapers/Flowers",
                "Flowers on dark tables", "Roses, peonies, succulents \u00B7 34 \u00B7 FrenzyExists, MIT"),
        new Source("Flowers and animals", "dharmx/walls/flowers",
                "Flowers, soft and dark", "Blossoms and bouquets \u00B7 99 \u00B7 dharmx, no licence stated"),
        new Source("Flowers and animals", "dharmx/walls/fauna",
                "Imaginary creatures", "Drawn fantasy animals in square frames \u00B7 18 \u00B7 dharmx, no licence stated"),
        new Source("Flowers and animals", "makccr/wallpapers/wallpapers/animals",
                "Wildlife photos", "Tigers, stags, turtles, dolphins \u00B7 62 \u00B7 makccr, no licence stated"),
        new Source("Space", "pop-os/wallpapers/original",
                "Pop!_OS space and canyons", "Star trails, Earth, cartoon spaceships \u00B7 38 \u00B7 no licence file"),
        new Source("Space", "decaycs/wallpapers/space",
                "Space drawings", "UFOs, black holes, planets \u00B7 18 \u00B7 decaycs, no licence stated"),
        new Source("Space", "makccr/wallpapers/wallpapers/space",
                "Space photos", "Eclipses, nebulae, rockets, the moon \u00B7 27 \u00B7 makccr, no licence stated"),
        new Source("Buildings, cities and cars", "dharmx/walls/architecture",
                "City architecture", "Castles, towers, skylines \u00B7 67 \u00B7 dharmx, no licence stated"),
        new Source("Buildings, cities and cars", "makccr/wallpapers/wallpapers/architecture",
                "Famous landmarks", "Stonehenge, Parthenon, cathedrals \u00B7 41 \u00B7 makccr, no licence stated"),
        new Source("Buildings, cities and cars", "michaelScopic/Wallpapers/japanese",
                "Japan themes", "Temples, great waves, blossom \u00B7 14 \u00B7 michaelScopic, no licence stated"),
        new Source("Buildings, cities and cars", "michaelScopic/Wallpapers/cars",
                "Sports cars", "Cars and illustrations \u00B7 13 \u00B7 michaelScopic, no licence stated"),
        new Source("People", "makccr/wallpapers/wallpapers/people",
                "Portraits of well-known people", "Presidents, writers, actors \u00B7 17 \u00B7 makccr, no licence stated"),
        new Source("People", "dharmx/walls/girl",
                "Soft tones", "Quiet, muted photos \u00B7 8 \u00B7 dharmx, no licence stated"),
        new Source("Cartoons and illustration", ANIME_SCENERY,
                "Anime scenery", "Hand-picked skies, streets and forests \u00B7 117 \u00B7 dharmx, no licence stated"),
        new Source("Cartoons and illustration", ANIME_PORTRAITS,
                "Illustrated portraits", "Hand-picked, all calm and tasteful \u00B7 144 \u00B7 dharmx, FrenzyExists (MIT), AbegAshford"),
        new Source("Cartoons and illustration", "repparw/wallpapers/wallpapers/illustration",
                "Cosy cartoons", "Calvin and Hobbes, cats, coffee cups \u00B7 19 \u00B7 no licence granted"),
        new Source("Cartoons and illustration", "lordofhunger/wallpapers/wallpapers/0-anime/05-doraemon",
                "Doraemon", "Bright kids\u2019 cartoon \u00B7 17 \u00B7 studio copyright"),
        new Source("Cartoons and illustration", "dharmx/walls/digital",
                "Painted skies", "Vivid digital clouds and deserts \u00B7 53 \u00B7 dharmx, no licence stated"),
        new Source("Cartoons and illustration", "AngelJumbo/gruvbox-wallpapers/wallpapers/pixelart",
                "Pixel art", "Game-like towns and forests \u00B7 24 \u00B7 no licence stated"),
        new Source("Cartoons and illustration", "lordofhunger/wallpapers/wallpapers/0-anime/08-studio-ghibli",
                "Studio Ghibli stills", "Totoro, Kiki and more \u00B7 130 \u00B7 film stills, studio copyright"),
        new Source("Web: Space", Nasa.SPEC, "NASA picture of the day", "Random space pictures from NASA's archive, only ones with no copyright notice"),
        new Source("Web: Museums", Museums.ARTIC + "impressionism",
                "Impressionist paintings", "Monet, Seurat and company \u00B7 Art Institute of Chicago, public domain"),
        new Source("Web: Museums", Museums.ARTIC + "japanese woodblock print",
                "Japanese woodblock prints", "Waves, bridges and blossom \u00B7 Art Institute of Chicago, public domain"),
        new Source("Web: Museums", Museums.MET + "landscape",
                "Landscape paintings", "Skies, rivers and fields \u00B7 The Met, public domain"),
        new Source("Web: Museums", Museums.MET + "still life",
                "Still life", "Flowers, fruit and glass \u00B7 The Met, public domain"),
        new Source("Paintings", ARTWORK,
                "Paintings and moody art", "Gardens, still life, striking figures \u00B7 15 \u00B7 dharmx, no licence stated"),
        new Source("Paintings", "AngelJumbo/gruvbox-wallpapers/wallpapers/painting",
                "Old countryside paintings", "Meadows, animals, still life \u00B7 22 \u00B7 no licence stated"),
        new Source("Mine", LOVED, "Favourites", "Pictures you saved from the Pictures menu"),
        new Source("Minimal", "dharmx/walls/minimal",
                "Calm gradients", "Soft horizons and tiny doodles \u00B7 49 \u00B7 dharmx, no licence stated"),
        new Source("Minimal", "l3ct3r/wallpapers/Minimal",
                "Flat colour scenes", "Simple hills, planets, animals \u00B7 54 \u00B7 l3ct3r, public domain"),
        new Source("Minimal", "dharmx/walls/retro",
                "Retro logo badges", "Atari, NASA, Tokyo \u00B7 27 \u00B7 dharmx, no licence stated"),
        new Source("Minimal", "DenverCoder1/minimalistic-wallpaper-collection/images",
                "Sunsets and synthwave", "Glowing illustrated horizons \u00B7 395 \u00B7 DenverCoder1, MIT"),
        new Source("Mixed collections", "D3Ext/aesthetic-wallpapers/images",
                "Aesthetic grab bag", "Art, code, anime, neon rooms \u00B7 378 \u00B7 D3Ext, MIT"),
        new Source("Mixed collections", "AngelJumbo/gruvbox-wallpapers/wallpapers/photography",
                "Warm-toned photos", "Objects, buildings, textures \u00B7 186 \u00B7 no licence stated"),
    };

    /** The user's own additions, one per line. */
    List<String> mine() {
        List<String> out = new ArrayList<String>();
        for (String r : prefs.getString("repos", "").split("\n")) if (!r.isEmpty() && !r.startsWith("wallhaven")) out.add(r); // that source is gone
        return out;
    }

    /** The sources pictures are taken from, in turn. */
    List<String> chosen() {
        List<String> out = new ArrayList<String>();
        // Anything saved that the list can't show (and so can't be unticked) is ignored.
        for (String r : prefs.getString("sources", "").split("\n")) if (listed(r) && !out.contains(r)) out.add(r);
        if (out.isEmpty()) {
            String one = prefs.getString("repo", DEFAULT);
            out.add(listed(one) ? one : DEFAULT);
        }
        return out;
    }

    private boolean listed(String spec) {
        if (mine().contains(spec)) return true;
        for (Source s : SOURCES) if (s.spec.equals(spec)) return true;
        return false;
    }

    private void remember(String spec) {
        if (!listed(spec)) prefs.edit().putString("repos", prefs.getString("repos", "") + spec + "\n").apply();
    }

    private void use(List<String> specs) {
        StringBuilder all = new StringBuilder();
        for (String s : specs) all.append(s).append('\n');
        prefs.edit().putString("sources", all.toString()).putString("repo", specs.get(0)).putString("bg", "repo")
                .putLong("wallDay", 0).remove("plainFrom").apply();
    }

    /** Ticks every listed source, or leaves just the default one. */
    void all(boolean on) {
        List<String> now = new ArrayList<String>();
        if (on) {
            now.addAll(mine());
            for (Source s : SOURCES) if (!now.contains(s.spec)) now.add(s.spec);
        } else {
            now.add(DEFAULT);
        }
        use(now);
    }

    /** Makes one source the only one in use. */
    void only(String spec) {
        remember(spec);
        List<String> one = new ArrayList<String>();
        one.add(spec);
        use(one);
    }

    /** Saved sets of sources: one per line, the name, then each source, all separated by tabs. */
    List<String> presetNames() {
        List<String> out = new ArrayList<String>();
        for (String l : prefs.getString("srcPresets", "").split("\n")) if (l.contains("\t")) out.add(l.substring(0, l.indexOf('\t')));
        return out;
    }

    /** Remembers what is ticked now under a name, replacing a set with that name. */
    void savePreset(String name) {
        name = name.replace('\t', ' ').replace('\n', ' ').trim();
        if (name.isEmpty()) return;
        StringBuilder line = new StringBuilder(name);
        for (String s : chosen()) line.append('\t').append(s);
        StringBuilder all = new StringBuilder();
        for (String l : prefs.getString("srcPresets", "").split("\n")) {
            if (l.contains("\t") && !l.substring(0, l.indexOf('\t')).equals(name)) all.append(l).append('\n');
        }
        prefs.edit().putString("srcPresets", all.append(line).append('\n').toString()).apply();
    }

    boolean usePreset(String name) {
        for (String l : prefs.getString("srcPresets", "").split("\n")) {
            String[] p = l.split("\t");
            if (p.length < 2 || !p[0].equals(name)) continue;
            List<String> now = new ArrayList<String>();
            for (int i = 1; i < p.length; i++) if (listed(p[i]) && !now.contains(p[i])) now.add(p[i]);
            if (now.isEmpty()) return false;
            use(now);
            return true;
        }
        return false;
    }

    void deletePreset(String name) {
        StringBuilder all = new StringBuilder();
        for (String l : prefs.getString("srcPresets", "").split("\n")) {
            if (l.contains("\t") && !l.substring(0, l.indexOf('\t')).equals(name)) all.append(l).append('\n');
        }
        prefs.edit().putString("srcPresets", all.toString()).apply();
    }

    /** Ordinary space photos, for the one-tap plain backdrop. */
    static final String PLAIN = "makccr/wallpapers/wallpapers/space";

    /** Whether the plain backdrop is standing in for the user's own choice. */
    boolean plain() { return prefs.contains("plainFrom"); }

    /** Swaps to the plain backdrop, or back to what was chosen before. The pictures on show are dropped so nothing lingers. */
    void plain(boolean on) {
        if (on == plain()) return;
        if (on) {
            String was = prefs.getString("sources", "") + "\u0001" + prefs.getString("repo", DEFAULT);
            choose(PLAIN); // which forgets any earlier note, so the note is made after
            prefs.edit().putString("plainFrom", was).putBoolean("wallKeep", false).putBoolean("wallKeep:w", false).apply();
        } else {
            String[] was = prefs.getString("plainFrom", "\u0001" + DEFAULT).split("\u0001", 2);
            prefs.edit().remove("plainFrom").putString("sources", was[0]).putString("repo", was.length > 1 ? was[1] : DEFAULT)
                    .putString("bg", "repo").putLong("wallDay", 0).apply();
        }
        file(false).delete();
        file(true).delete();
        stash(false).delete();
        stash(true).delete();
        prev(false).delete();
        prev(true).delete();
    }

    /** Just this one. */
    void choose(String spec) {
        remember(spec);
        List<String> one = new ArrayList<String>();
        one.add(spec);
        use(one);
    }

    /** Adds or removes a source. The last one can't be removed. @return whether it is now in. */
    boolean toggle(String spec) {
        List<String> now = prefs.getString("bg", "").equals("repo") ? chosen() : new ArrayList<String>();
        if (now.contains(spec)) {
            if (now.size() == 1) return true;
            now.remove(spec);
        } else {
            remember(spec);
            now.add(spec);
        }
        use(now);
        return now.contains(spec);
    }

    private final Context ctx;
    private final SharedPreferences prefs;

    Walls(Context c, SharedPreferences p) { ctx = c; prefs = p; }

    String repo() { return chosen().get(0); }

    /** Accepts owner/repo[/folder] or a github.com link. Returns null if it isn't one. */
    static String clean(String s) {
        s = s.trim().replaceFirst("^(https?://)?(www\\.)?github\\.com/", "").replaceFirst("/tree/[^/]+", "");
        s = s.replaceAll("/+$", "").replaceFirst("\\.git$", "");
        return s.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+(/[^?#]+)?") && !s.contains("..") ? s : null;
    }

    /** The Fold's inner screen is nearly square, the cover screen and ordinary phones are tall. Each gets its own picture. */
    private boolean wide;

    static boolean isWide(int width, int height) { return Screens.wide(width, height); }

    void screen(int width, int height) { wide = isWide(width, height); }

    private static String k(boolean wide, String key) { return wide ? key + ":w" : key; }

    private File file() { return file(wide); }

    private File file(boolean w) { return new File(ctx.getFilesDir(), w ? "background.wide" : "background"); }

    /** Holds this screen's picture still, so it stops changing until released. */
    boolean kept() { return prefs.getBoolean(k(wide, "wallKeep"), false); }

    void keep(boolean on) { prefs.edit().putBoolean(k(wide, "wallKeep"), on).apply(); }

    private List<String> blocked() {
        List<String> out = new ArrayList<String>();
        for (String b : prefs.getString("wallBlocked", "").split("\n")) if (!b.isEmpty()) out.add(b);
        return out;
    }

    /** Never shows the picture now on this screen again. */
    void block() {
        String id = prefs.getString(k(wide, "wallId"), "");
        if (id.isEmpty()) return;
        List<String> b = blocked();
        if (!b.contains(id)) b.add(id);
        while (b.size() > 500) b.remove(0);
        StringBuilder all = new StringBuilder();
        for (String x : b) all.append(x).append('\n');
        prefs.edit().putString("wallBlocked", all.toString()).putBoolean(k(wide, "wallKeep"), false).apply();
    }

    /** Changes whenever this screen's picture does, so the home screen knows to redraw. */
    String stamp() { return prefs.getLong(k(wide, "wallDay"), 0) + ":" + prefs.getLong(k(wide, "wallAt"), 0) + ":" + kept(); }

    /** Earlier versions kept a Wallhaven key and a range choice. That source is gone, and so are they. */
    void forgetKey() {
        new File(ctx.getNoBackupFilesDir(), "wallhaven").delete();
        if (prefs.contains("whKey") || prefs.contains("whPurity")) prefs.edit().remove("whKey").remove("whPurity").apply();
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        return out.toByteArray();
    }

    /** The day number where the user is, so "each morning" turns over at local midnight. */
    static long today() {
        long now = System.currentTimeMillis();
        return (now + java.util.TimeZone.getDefault().getOffset(now)) / Ranker.DAY;
    }

    boolean due() {
        if (!file().exists()) return true;
        if (kept()) return false;
        int hours = prefs.getInt("wallEvery", 24); // 0 means only when asked, -1 each time the phone is unlocked
        if (hours < 0) return prefs.getBoolean("wallUnlock", false) && System.currentTimeMillis() - prefs.getLong(k(wide, "wallAt"), 0) >= 60000;
        if (hours == 24) return prefs.getLong(k(wide, "wallDay"), 0) != today(); // a new one each morning
        return hours > 0 && System.currentTimeMillis() - prefs.getLong(k(wide, "wallAt"), 0) >= hours * 3600000L;
    }

    File pickedFile() { return new File(ctx.getFilesDir(), "picked"); }

    Bitmap picked(int width, int height) { return decode(pickedFile(), width, height); }

    Bitmap current(int width, int height) { return decode(file(), width, height); }

    private static Bitmap decode(File file, int width, int height) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), o);
        if (o.outWidth <= 0) return null;
        o.inSampleSize = 1;
        while (o.outHeight / (o.inSampleSize * 2) >= height && o.outWidth / (o.inSampleSize * 2) >= width) o.inSampleSize *= 2;
        // A wide picture on a tall screen is never shrunk by the test above, so also keep it to a few screens' worth of pixels.
        while ((long) (o.outWidth / o.inSampleSize) * (o.outHeight / o.inSampleSize) > 4L * width * height) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        try {
            return BitmapFactory.decodeFile(file.getPath(), o);
        } catch (OutOfMemoryError tooBig) {
            return null;
        }
    }

    /** Shows the picture fetched ahead of time if there is one, otherwise gets one now. Slow; call off the main thread. */
    void next() throws Exception {
        final boolean w = wide; // the screen may change while this runs
        if (!promote(w)) {
            fill(w);
            if (!promote(w)) throw new IOException("Couldn't save the picture");
        }
    }

    /** Whether pictures should wait: the user asked for Wi-Fi only, and the phone is on a metered connection. */
    boolean holdBack() {
        if (!prefs.getBoolean("wallWifi", false)) return false;
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            return cm == null || cm.isActiveNetworkMetered();
        } catch (RuntimeException e) {
            return true;
        }
    }

    /** Gets the picture after this one now, so the next change is instant. Failures don't matter. */
    void prefetch() {
        final boolean w = wide;
        if (!prefs.getBoolean("wallAhead", true) || kept() || holdBack()) return;
        if (stash(w).exists() && prefs.getString(k(w, "wallNext"), "").endsWith("\t" + sig())) return;
        try { fill(w); } catch (Throwable e) { /* it will be fetched when wanted */ }
    }

    private File stash(boolean w) { return new File(ctx.getFilesDir(), w ? "background.wide.next" : "background.next"); }

    /** What a waiting picture was chosen under; it is dropped if any of this changes. */
    private String sig() {
        StringBuilder all = new StringBuilder();
        for (String c : chosen()) all.append(c).append('|');
        return all.append('|').append(toneMode()).toString();
    }

    /** Makes the waiting picture the one on show. @return false if none is waiting, or it no longer suits the settings. */
    private boolean promote(boolean w) {
        String meta = prefs.getString(k(w, "wallNext"), "");
        File s = stash(w);
        if (!s.exists() || !meta.endsWith("\t" + sig())) return false;
        if (file(w).exists()) { // the picture being replaced stays one step back
            prev(w).delete();
            if (file(w).renameTo(prev(w))) prefs.edit().putString(k(w, "wallPrevId"), prefs.getString(k(w, "wallId"), "")).apply();
        }
        if (!s.renameTo(file(w))) return false;
        prefs.edit().putString(k(w, "wallId"), meta.substring(0, meta.indexOf('\t'))).remove(k(w, "wallNext"))
                .putLong(k(w, "wallDay"), today()).putLong(k(w, "wallAt"), System.currentTimeMillis()).putBoolean("wallUnlock", false).apply();
        return true;
    }

    /** The tone to keep to now. Choice 3 is dark pictures in the evening and night, anything by day. */
    private int toneMode() {
        int m = prefs.getInt("wallTone", Tone.ANY);
        if (prefs.getBoolean("quietOn", false) && prefs.getBoolean("quietDark", true)
                && Quiet.active(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), prefs.getInt("quietFrom", 22), prefs.getInt("quietTo", 7))) return Tone.DARK;
        if (m != 3) return m;
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return hour >= 19 || hour < 7 ? Tone.DARK : Tone.ANY;
    }

    /** Thrown when a picture is the wrong tone; the next try moves on to another. */
    private static final class Mismatch extends IOException { }

    /** Downloads the next photo for this screen into the waiting place, taking the chosen sources in turn. */
    private void fill(boolean w) throws Exception {
        List<String> specs = chosen();
        int turn = prefs.getInt(k(w, "wallTurn"), -1);
        Exception first = null;
        for (int tries = 0; tries < specs.size(); tries++) {
            turn = (turn + 1) % specs.size();
            try {
                for (int again = 0; ; again++) {
                    try {
                        from(specs.get(turn), w);
                        break;
                    } catch (Mismatch m) {
                        if (again >= 4) throw new IOException("No " + (toneMode() == Tone.DARK ? "dark" : "light")
                                + " picture turned up. Try again, or set the tone to Any");
                    }
                }
                prefs.edit().putInt(k(w, "wallTurn"), turn).apply();
                return;
            } catch (Exception e) { // one bad source shouldn't stop the others
                if (first == null) first = e;
            }
        }
        throw first;
    }

    /** Average brightness of encoded picture data, or -1 if it can't be read. */
    private static int brightness(byte[] data) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (o.outWidth <= 0) return -1;
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= 64) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (b == null) return -1;
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return Tone.mean(px);
    }

    /** The first entry from here on that hasn't been blocked, or -1. */
    private static int unblocked(List<String> ids, int from, List<String> blocked) {
        for (int i = 0; i < ids.size(); i++) {
            int n = (from + i) % ids.size();
            if (!blocked.contains(ids.get(n))) return n;
        }
        return -1;
    }

    /** Kept out of Android's own app backup, which has room for about 25 MB. */
    private File loved() { return new File(ctx.getNoBackupFilesDir(), "loved"); }

    boolean isLoved() { return prefs.getString(k(wide, "wallId"), "").startsWith("loved:"); }

    /** Takes the picture on show out of the favourites. It stays on screen until the next change. */
    boolean unlove() {
        String id = prefs.getString(k(wide, "wallId"), "");
        return id.startsWith("loved:") && new File(loved(), id.substring(6)).delete();
    }

    /** Keeps a copy of the picture on show among the favourites. */
    boolean love() {
        String id = prefs.getString(k(wide, "wallId"), "");
        File now = file();
        if (id.isEmpty() || !now.exists()) return false;
        if (id.startsWith("loved:")) return true; // already one of them
        File dir = loved();
        if (!dir.exists() && !dir.mkdirs()) return false;
        File[] have = dir.listFiles();
        if (have != null && have.length >= 300) return false;
        File to = new File(dir, Integer.toHexString(id.hashCode()) + ".img");
        try (InputStream in = new java.io.FileInputStream(now); OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return true;
        } catch (IOException e) {
            to.delete();
            return false;
        }
    }

    private void favourite(String spec, int last, List<String> blocked, boolean w) throws Exception {
        File[] have = loved().listFiles();
        if (have == null || have.length == 0) throw new IOException("No favourites saved yet");
        java.util.Arrays.sort(have);
        List<String> ids = new ArrayList<String>();
        for (File f : have) ids.add("loved:" + f.getName());
        int n = unblocked(ids, last + 1, blocked);
        if (n < 0) throw new IOException("Every picture here has been hidden");
        byte[] data;
        try (InputStream in = new java.io.FileInputStream(have[n])) { data = readAll(in); }
        save(data, spec, n, ids.get(n), w);
    }

    private File prev(boolean w) { return new File(file(w).getPath() + ".prev"); }

    /** Whether the picture before this one is still there to go back to. */
    boolean canBack() { return prev(wide).exists(); }

    /** Swaps this screen's picture with the one before it. Pressing it again goes forward again. */
    boolean back() {
        final boolean w = wide;
        File now = file(w), old = prev(w), swap = new File(now.getPath() + ".swap");
        if (!old.exists() || !now.renameTo(swap)) return false;
        if (!old.renameTo(now)) { swap.renameTo(now); return false; }
        swap.renameTo(old);
        String was = prefs.getString(k(w, "wallId"), ""), before = prefs.getString(k(w, "wallPrevId"), "");
        prefs.edit().putString(k(w, "wallId"), before).putString(k(w, "wallPrevId"), was)
                .putLong(k(w, "wallAt"), System.currentTimeMillis()).putLong(k(w, "wallDay"), today()).apply();
        return true;
    }

    private void from(String spec, boolean w) throws Exception {
        int last = prefs.getInt(k(w, "wallIndex:" + spec), -1);
        List<String> blocked = blocked();
        if (LOVED.equals(spec)) {
            favourite(spec, last, blocked, w);
            return;
        }
        if (bundled(spec)) {
            List<String> all = bundledList(spec);
            if (all.isEmpty()) throw new IOException("No pictures found");
            int n = unblocked(all, last + 1, blocked);
            if (n < 0) throw new IOException("Every picture here has been hidden");
            save(read(all.get(n), 25 << 20, null), spec, n, all.get(n), w);
            return;
        }
        if (Feeds.is(spec)) {
            String address = Feeds.url(spec);
            List<String> found = new ArrayList<String>();
            if (Feeds.image(address)) found.add(address);
            else found = Feeds.pictures(new String(read(address, 4 << 20, null), "UTF-8"));
            if (found.isEmpty()) throw new IOException("No pictures found at that address");
            int n = unblocked(found, last + 1, blocked);
            if (n < 0) throw new IOException("Every picture here has been hidden");
            save(read(found.get(n), 25 << 20, null), spec, n, found.get(n), w);
            return;
        }
        if (Museums.is(spec)) {
            museum(spec, last, blocked, w);
            return;
        }
        if (Nasa.is(spec)) {
            JSONArray days = new JSONArray(new String(read(Nasa.API, 1 << 20, null), "UTF-8"));
            List<String> found = new ArrayList<String>();
            for (int i = 0; i < days.length(); i++) {
                JSONObject o = days.optJSONObject(i);
                if (o == null || !"image".equals(o.optString("media_type")) || o.has("copyright")) continue; // a copyright notice means not free to use
                String u = o.optString("url");
                if (Nasa.trusted(u)) found.add(u);
            }
            if (found.isEmpty()) throw new IOException("NASA had no free picture just now. Try again");
            int n = unblocked(found, 0, blocked);
            if (n < 0) throw new IOException("Every picture here has been hidden");
            save(read(found.get(n), 25 << 20, null), spec, n, found.get(n), w);
            return;
        }
        String[] p = spec.split("/", 3);
        String base = p[0] + "/" + p[1];
        String folder = p.length > 2 ? p[2] + "/" : "";
        List<String> images = tree(base, folder);
        if (images.isEmpty()) throw new IOException("No pictures found there");
        List<String> ids = new ArrayList<String>();
        for (String i : images) ids.add(base + "/" + i);
        int index = unblocked(ids, last + 1, blocked);
        if (index < 0) throw new IOException("Every picture here has been hidden");
        byte[] data = read("https://raw.githubusercontent.com/" + base + "/HEAD/"
                + Uri.encode(images.get(index), "/"), 25 << 20, null);
        save(data, spec, index, ids.get(index), w);
    }

    private void museum(String spec, int last, List<String> blocked, boolean w) throws Exception {
        String url = Museums.url(spec, today());
        if (url == null) throw new IOException("That search isn't valid");
        boolean artic = Museums.artic(spec);
        List<String> ids = museumIds(new String(read(url, 4 << 20, null), "UTF-8"), artic);
        if (ids.isEmpty()) { // a later page can run out; the first never does
            ids = museumIds(new String(read(Museums.first(spec), 4 << 20, null), "UTF-8"), artic);
        }
        if (ids.isEmpty()) throw new IOException("The museum had nothing for that search");
        List<String> shown = new ArrayList<String>();
        for (String id : ids) shown.add((artic ? "artic:" : "met:") + id);
        int n = (last + 1) % ids.size();
        for (int tries = 0; tries < Math.min(8, ids.size()); tries++, n = (n + 1) % ids.size()) {
            if (blocked.contains(shown.get(n))) continue;
            byte[] data = null;
            if (artic) {
                data = read(Museums.articImage(ids.get(n)), 25 << 20, null);
            } else {
                String[] pics = metPictures(new String(read(Museums.metObject(ids.get(n)), 1 << 20, null), "UTF-8"));
                if (pics == null) continue; // not in the public domain, or no picture
                try { data = read(pics[0], 25 << 20, null); } catch (IOException tooBig) { data = read(pics[1], 25 << 20, null); }
            }
            save(data, spec, n, shown.get(n), w);
            return;
        }
        throw new IOException("Every picture here has been hidden");
    }

    /** Art Institute image ids, or Met object ids, from a search result. */
    static List<String> museumIds(String json, boolean artic) throws org.json.JSONException {
        List<String> out = new ArrayList<String>();
        JSONObject all = new JSONObject(json);
        if (artic) {
            JSONArray data = all.getJSONArray("data");
            for (int i = 0; i < data.length(); i++) {
                String id = data.getJSONObject(i).optString("image_id", "");
                if (Museums.articImage(id) != null) out.add(id);
            }
        } else {
            JSONArray ids = all.optJSONArray("objectIDs");
            for (int i = 0; ids != null && i < ids.length(); i++) out.add(String.valueOf(ids.getInt(i)));
        }
        return out;
    }

    /** {full size, smaller} addresses for a Met object, or null if it isn't public domain or has no picture. */
    static String[] metPictures(String json) throws org.json.JSONException {
        JSONObject o = new JSONObject(json);
        String big = o.optString("primaryImage"), small = o.optString("primaryImageSmall");
        if (!o.optBoolean("isPublicDomain") || !Museums.trusted(big) || !Museums.trusted(small)) return null;
        return new String[] {big, small};
    }

    private void save(byte[] data, String spec, int index, String id, boolean w) throws IOException {
        prefs.edit().putInt(k(w, "wallIndex:" + spec), index).apply(); // either way, the next try moves on
        if (!Tone.fits(toneMode(), brightness(data))) throw new Mismatch();
        File tmp = new File(ctx.getFilesDir(), "background.tmp");
        try (OutputStream out = new FileOutputStream(tmp)) { out.write(data); }
        if (!tmp.renameTo(stash(w))) throw new IOException("Couldn't save the picture");
        prefs.edit().putString(k(w, "wallNext"), id + "\t" + sig()).apply();
    }

    /** A soft-focus copy for text to sit on. Level 0 is the picture itself. */
    static Bitmap blur(Bitmap b, int level) {
        if (b == null || level <= 0) return b;
        int div = level == 1 ? 6 : level == 2 ? 14 : 28;
        try {
            Bitmap small = Bitmap.createScaledBitmap(b, Math.max(8, b.getWidth() / div), Math.max(8, b.getHeight() / div), true);
            return Bitmap.createScaledBitmap(small, b.getWidth(), b.getHeight(), true);
        } catch (OutOfMemoryError tooBig) {
            return b; // unblurred is better than a crash
        }
    }

    /** What to call a source in a list. */
    static String label(String spec) {
        String w = Museums.label(spec);
        if (w == null) w = Feeds.label(spec);
        return w != null ? w : spec;
    }

    /** Picture paths inside a folder, from GitHub's file listing. */
    static List<String> images(String json, String folder) throws org.json.JSONException {
        JSONArray all = new JSONObject(json).getJSONArray("tree");
        List<String> images = new ArrayList<String>();
        for (int i = 0; i < all.length(); i++) {
            JSONObject f = all.getJSONObject(i);
            String path = f.getString("path"), low = path.toLowerCase(Locale.ROOT);
            if (path.startsWith(folder) && f.optLong("size") < 25_000_000
                    && (low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".png") || low.endsWith(".webp"))) {
                images.add(path);
            }
        }
        return images;
    }

    /**
     * A repository folder's pictures. The list is kept for a week, because asking GitHub's API each time runs into its
     * hourly limit; an old list is used rather than none when GitHub says no.
     */
    private List<String> tree(String base, String folder) throws Exception {
        File saved = new File(ctx.getFilesDir(), "tree-" + Integer.toHexString((base + "|" + folder).hashCode()));
        List<String> old = null;
        long when = 0;
        if (saved.exists()) {
            try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(saved), "UTF-8"))) {
                when = Long.parseLong(r.readLine().trim());
                old = new ArrayList<String>();
                for (String l; (l = r.readLine()) != null; ) if (!l.isEmpty()) old.add(l);
            } catch (Exception unreadable) {
                old = null;
            }
        }
        if (old != null && !old.isEmpty() && System.currentTimeMillis() - when < 7 * 86400000L) return old;
        try {
            List<String> fresh = images(new String(read("https://api.github.com/repos/" + base
                    + "/git/trees/HEAD?recursive=1", 24 << 20, null), "UTF-8"), folder);
            if (!fresh.isEmpty()) {
                StringBuilder sb = new StringBuilder().append(System.currentTimeMillis()).append('\n');
                for (String s : fresh) sb.append(s).append('\n');
                try (OutputStream out = new FileOutputStream(saved)) { out.write(sb.toString().getBytes("UTF-8")); } catch (IOException ignored) { }
            }
            return fresh;
        } catch (IOException e) {
            if (old != null && !old.isEmpty()) return old;
            throw e;
        }
    }

    private static byte[] read(String url, int limit, String key) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "Ember-launcher");
        if (key != null && !key.isEmpty()) c.setRequestProperty("X-API-Key", key); // in a header, never in the address
        try {
            if (c.getResponseCode() != 200) {
                int code = c.getResponseCode();
                String who = url.contains("artic.edu") ? "The Art Institute" : url.contains("metmuseum.org") ? "The Met" : url.contains("nasa.gov") ? "NASA" : url.contains("github") ? "GitHub" : "That site";
                throw new IOException(code == 404 ? (who.equals("GitHub") ? "Repository not found" : "Picture not found")
                        : code == 429 || (code == 403 && who.equals("GitHub")) ? who + " is limiting requests from your network; try again in an hour"
                        : who + " said " + code);
            }
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    if (out.size() > limit) throw new IOException("File too large");
                }
                return out.toByteArray();
            }
        } finally {
            c.disconnect();
        }
    }
}
