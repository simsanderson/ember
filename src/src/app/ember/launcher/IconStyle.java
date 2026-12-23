package app.ember.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Icon packs and one-colour icons. */
final class IconStyle {
    private final Map<String, String> byComponent = new HashMap<String, String>();
    private String back, mask, upon; // the pack's own tile, cut-out and finish, for icons it has no drawing of
    private float factor = 0.8f;
    private int whitePack = -1;
    private Resources pack;
    private String packName;
    final boolean mono;
    boolean ember; // one-colour icons in Ember's orange instead of white
    boolean clip; // coloured pack icons cut to the chosen icon shape
    boolean tile = true; // marks-only packs (white on nothing) get a dark tile behind each mark

    /** Installed packs in the common (ADW / Nova) format: package to name. */
    static Map<String, String> installed(Context c) {
        Map<String, String> out = new LinkedHashMap<String, String>();
        PackageManager pm = c.getPackageManager();
        for (String action : new String[] {"org.adw.launcher.THEMES", "com.novalauncher.THEME"}) {
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(action), 0)) {
                out.put(r.activityInfo.packageName, String.valueOf(r.loadLabel(pm)));
            }
        }
        return out;
    }

    IconStyle(Context c, String packPackage, boolean oneColour) {
        mono = oneColour;
        if (packPackage.isEmpty()) return;
        try {
            pack = c.getPackageManager().getResourcesForApplication(packPackage);
            packName = packPackage;
            int id = pack.getIdentifier("appfilter", "xml", packPackage);
            if (id != 0) {
                read(pack.getXml(id));
            } else {
                try (InputStream in = pack.getAssets().open("appfilter.xml")) {
                    XmlPullParser p = XmlPullParserFactory.newInstance().newPullParser();
                    p.setInput(in, null);
                    read(p);
                }
            }
        } catch (Exception e) {
            byComponent.clear(); // an unreadable or uninstalled pack just means the usual icons
        }
    }

    void read(XmlPullParser p) throws Exception {
        for (int t = p.next(); t != XmlPullParser.END_DOCUMENT; t = p.next()) {
            if (t == XmlPullParser.START_TAG && !"item".equals(p.getName())) {
                String tag = p.getName(), img = p.getAttributeValue(null, "img1");
                if ("iconback".equals(tag) && img != null && back == null) back = img;
                else if ("iconmask".equals(tag) && img != null) mask = img;
                else if ("iconupon".equals(tag) && img != null) upon = img;
                else if ("scale".equals(tag)) {
                    try { factor = Math.max(0.3f, Math.min(1f, Float.parseFloat(p.getAttributeValue(null, "factor")))); } catch (RuntimeException e) { }
                }
                continue;
            }
            if (t != XmlPullParser.START_TAG) continue;
            String component = p.getAttributeValue(null, "component"), drawable = p.getAttributeValue(null, "drawable");
            if (component != null && drawable != null) byComponent.put(component, drawable);
        }
    }

    /** The pack's icon for an app, or the app's own. */
    Drawable pick(ComponentName app, Drawable own) {
        String name = byComponent.get("ComponentInfo{" + app.getPackageName() + "/" + app.getClassName() + "}");
        if (name == null || pack == null) return own;
        try {
            int id = pack.getIdentifier(name, "drawable", packName);
            return id == 0 ? own : pack.getDrawable(id, null);
        } catch (RuntimeException e) {
            return own;
        }
    }

    boolean hasPack() { return pack != null && !byComponent.isEmpty(); }

    private Bitmap packBitmap(String name, int size) {
        if (name == null) return null;
        try {
            int id = pack.getIdentifier(name, "drawable", packName);
            if (id == 0) return null;
            Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Drawable d = pack.getDrawable(id, null);
            d.setBounds(0, 0, size, size);
            d.draw(new Canvas(b));
            return b;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Whether most of the pack's drawings are white marks, found from a few of them. */
    private boolean whitePack(int size) {
        if (whitePack >= 0) return whitePack == 1;
        int seen = 0, white = 0;
        for (String name : new java.util.HashSet<String>(byComponent.values())) {
            Bitmap b = packBitmap(name, Math.min(size, 96));
            if (b == null) continue;
            seen++;
            if (whiteMarks(b)) white++;
            if (seen >= 8) break;
        }
        whitePack = seen > 0 && white * 2 > seen ? 1 : 0;
        return whitePack == 1;
    }

    /**
     * An app the pack has no drawing for, made to look like it belongs: a pack that gives its icons a tile, cut-out and finish
     * has the app put through the same; a pack of white marks gets the app's one-colour mark.
     */
    Bitmap mimic(Drawable own, int size) {
        if (!hasPack()) return shape(own, size);
        if (whitePack(size)) {
            int big = size * 2;
            Bitmap raw = Bitmap.createBitmap(big, big, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(raw);
            Drawable m = own;
            if (Build.VERSION.SDK_INT >= 33 && own instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) own).getMonochrome() != null) m = ((AdaptiveIconDrawable) own).getMonochrome();
            else if (own instanceof AdaptiveIconDrawable) m = ((AdaptiveIconDrawable) own).getForeground();
            if (m != null) {
                int ext = own instanceof AdaptiveIconDrawable ? big / 4 : 0;
                m.setBounds(-ext, -ext, big + ext, big + ext);
                m.draw(c);
            }
            int[] px = new int[big * big];
            raw.getPixels(px, 0, big, 0, 0, big, big);
            long solid = 0;
            int l = big, t = big, r = -1, bt = -1;
            for (int i = 0; i < px.length; i++) {
                int a = px[i] >>> 24;
                if (a >= 128) {
                    solid++;
                    int x = i % big, y = i / big;
                    if (x < l) l = x;
                    if (x > r) r = x;
                    if (y < t) t = y;
                    if (y > bt) bt = y;
                }
                px[i] = (a << 24) | 0xFFFFFF;
            }
            double box = r < l ? 1 : (double) (r - l + 1) * (bt - t + 1);
            // a real mark, not a filled block (a square or a whole background)
            if (solid > 0 && solid < px.length * 3 / 4 && solid / box < 0.88) {
                raw.setPixels(px, 0, big, 0, 0, big, big);
                return marks(raw, size);
            }
            // no mark to take: the whole icon in the pack's two tones, so it still sits with the rest
            return twoTone(Icons.shape(own, size), mono && ember ? EMBER_PLATE : PLATE, mono && ember ? EMBER : WHITE);
        }
        Bitmap tile = packBitmap(back, size), cut = packBitmap(mask, size), finish = packBitmap(upon, size);
        if (tile == null && cut == null && finish == null) return shape(own, size);
        int inner = Math.round(size * factor);
        Bitmap art = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(art);
        int lo = (size - inner) / 2, hi = lo + inner;
        if (own instanceof AdaptiveIconDrawable) {
            int ext = inner / 4;
            Drawable bg = ((AdaptiveIconDrawable) own).getBackground(), fg = ((AdaptiveIconDrawable) own).getForeground();
            c.save();
            c.clipRect(lo, lo, hi, hi);
            if (bg != null) { bg.setBounds(lo - ext, lo - ext, hi + ext, hi + ext); bg.draw(c); }
            if (fg != null) { fg.setBounds(lo - ext, lo - ext, hi + ext, hi + ext); fg.draw(c); }
            c.restore();
        } else {
            own.setBounds(lo, lo, hi, hi);
            own.draw(c);
        }
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
        if (cut != null) {
            p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT));
            c.drawBitmap(cut, 0, 0, p);
        }
        if (tile != null) {
            p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OVER));
            c.drawBitmap(tile, 0, 0, p);
        }
        if (finish != null) {
            p.setXfermode(null);
            c.drawBitmap(finish, 0, 0, p);
        }
        return mono ? twoTone(art, ember ? EMBER_PLATE : PLATE, ember ? EMBER : WHITE) : art;
    }

    private static final int PLATE = 0xFF232327, WHITE = 0xFFF2F2F4, EMBER = 0xFFFFB38A, EMBER_PLATE = 0xFF2E1D18;

    Bitmap shape(Drawable d, int size) { return shape(d, size, false); }

    /**
     * A pack's own icon keeps the shape the pack drew, and in one-colour mode is recoloured like any other icon. Packs of white
     * marks on nothing (Whicons and its like) go on a dark tile, since they would vanish on a light one.
     */
    Bitmap shape(Drawable d, int size, boolean fromPack) {
        if (fromPack) {
            int big = size * 2; // drawn large, so trimming the pack's empty margin keeps it sharp
            Bitmap raw = Bitmap.createBitmap(big, big, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, big, big);
            d.draw(new Canvas(raw));
            if (!whiteMarks(raw)) { // a coloured pack keeps its own shapes and edges, and takes the colour setting like any other icon
                Bitmap filled = fit(raw, size, clip ? 1.0f : 0.96f);
                if (clip) filled = clipped(filled, size);
                return mono ? twoTone(filled, ember ? EMBER_PLATE : PLATE, ember ? EMBER : WHITE) : filled;
            }
            return marks(raw, size);
        }
        return plain(d, size);
    }

    /** White marks on nothing, on a dark tile or bare, recoloured to the colour setting. */
    private Bitmap marks(Bitmap raw, int size) {
        {
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            if (tile) {
                c.clipPath(Icons.squircle(size));
                c.drawColor(mono && ember ? EMBER_PLATE : PLATE);
            }
            android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
            if (mono) p.setColorFilter(new android.graphics.PorterDuffColorFilter(ember ? EMBER : WHITE, android.graphics.PorterDuff.Mode.SRC_IN));
            c.drawBitmap(fit(raw, size, tile ? 0.7f : 0.88f), 0, 0, p);
            return out;
        }
    }

    private Bitmap plain(Drawable d, int size) {
        if (!mono) return Icons.shape(d, size);
        int plate = ember ? EMBER_PLATE : PLATE, mark = ember ? EMBER : WHITE;
        if (Build.VERSION.SDK_INT >= 33 && d instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) d).getMonochrome() != null) {
            // The app's own one-colour mark, light on a dark tile.
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            c.clipPath(Icons.squircle(size));
            c.drawColor(plate);
            Drawable m = ((AdaptiveIconDrawable) d).getMonochrome().mutate();
            m.setTint(mark);
            m.setBounds(-size / 4, -size / 4, size + size / 4, size + size / 4);
            m.draw(c);
            return out;
        }
        return twoTone(Icons.shape(d, size), plate, mark);
    }

    /** For apps with no one-colour mark: shades between the tile and the mark, always dark behind. */
    static Bitmap twoTone(Bitmap b, int plate, int mark) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        long total = 0, count = 0;
        for (int p : px) {
            if (p >>> 24 < 128) continue;
            total += light(p);
            count++;
        }
        boolean flip = count > 0 && total / count > 140; // a pale icon would come out as a pale tile
        for (int i = 0; i < px.length; i++) {
            int l = flip ? 255 - light(px[i]) : light(px[i]);
            px[i] = px[i] & 0xFF000000 | mix(plate, mark, l, 16) | mix(plate, mark, l, 8) | mix(plate, mark, l, 0);
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }

    private static Bitmap clipped(Bitmap b, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.clipPath(Icons.squircle(size));
        c.drawBitmap(b, 0, 0, null);
        return out;
    }

    /** The picture without its empty margin, centred and scaled up to fill this much of a square of the given size. */
    private static Bitmap fit(Bitmap raw, int size, float fill) {
        int w = raw.getWidth(), h = raw.getHeight();
        int[] px = new int[w * h];
        raw.getPixels(px, 0, w, 0, 0, w, h);
        int l = w, t = h, r = -1, b = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((px[y * w + x] >>> 24) < 24) continue;
                if (x < l) l = x;
                if (x > r) r = x;
                if (y < t) t = y;
                if (y > b) b = y;
            }
        }
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        if (r < l || b < t) return out;
        float bw = r - l + 1, bh = b - t + 1, scale = size * fill / Math.max(bw, bh);
        float dw = bw * scale, dh = bh * scale;
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
        new Canvas(out).drawBitmap(raw, new android.graphics.Rect(l, t, r + 1, b + 1),
                new android.graphics.RectF((size - dw) / 2, (size - dh) / 2, (size + dw) / 2, (size + dh) / 2), p);
        return out;
    }

    /** Mostly empty, and what is there is pale: a white mark meant for a dark tile. */
    private static boolean whiteMarks(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        long total = 0, solid = 0, clear = 0;
        for (int p : px) {
            int a = p >>> 24;
            if (a < 32) clear++;
            else if (a >= 128) { total += light(p); solid++; }
        }
        return solid > 0 && clear > px.length * 35 / 100 && total / solid > 200;
    }

    private static int light(int p) { return (((p >> 16) & 255) * 30 + ((p >> 8) & 255) * 59 + (p & 255) * 11) / 100; }

    private static int mix(int from, int to, int amount, int shift) {
        int a = (from >> shift) & 255, z = (to >> shift) & 255;
        return (a + (z - a) * amount / 255) << shift;
    }
}
