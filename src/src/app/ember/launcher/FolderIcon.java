package app.ember.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.List;

/** A folder on home: a frosted square with the first four apps inside it. */
final class FolderIcon extends Drawable {
    private final List<Dots.Icon> kids = new ArrayList<Dots.Icon>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Where the cover choices are kept: a folder's own, else the default for all. */
    static android.content.SharedPreferences prefs;
    static final String[] COVERS = {"Four apps", "One big app", "A fan of apps", "A letter"};
    private final int cover, tint;
    private final String name, emoji;

    static final String[] COLOUR_NAMES = {"None", "Red", "Orange", "Yellow", "Green", "Teal", "Blue", "Purple", "Pink"};
    static final int[] COLOURS = {0, 0xFFE5484D, 0xFFF08A24, 0xFFE9C46A, 0xFF4CB782, 0xFF2BB5B0, 0xFF4A8FE7, 0xFF8E6BE8, 0xFFE06BAA};

    static int colourOf(android.content.SharedPreferences p, String id) {
        return p == null || id == null ? 0 : p.getInt("dirColor:" + id, 0);
    }

    static String emojiOf(android.content.SharedPreferences p, String id) {
        return p == null || id == null ? "" : p.getString("dirEmoji:" + id, "");
    }

    /** The colour and emoji choices for one folder. */
    static void style(final android.app.Activity a, final android.content.SharedPreferences p, final String id, final Runnable changed) {
        final Sheet s = new Sheet(a, "Colour and emoji");
        int now = colourOf(p, id);
        String colourName = "None";
        for (int i = 0; i < COLOURS.length; i++) if (COLOURS[i] == now) colourName = COLOUR_NAMES[i];
        s.item(null, "Colour", colourName, new Runnable() {
            public void run() {
                Sheet c = new Sheet(a, "Folder colour");
                for (int i = 0; i < COLOURS.length; i++) {
                    final int pick = COLOURS[i];
                    c.item(COLOUR_NAMES[i], new Runnable() {
                        public void run() {
                            if (pick == 0) p.edit().remove("dirColor:" + id).apply(); else p.edit().putInt("dirColor:" + id, pick).apply();
                            changed.run();
                        }
                    });
                }
                c.show();
            }
        });
        String e = emojiOf(p, id);
        s.item(null, "Emoji", e.isEmpty() ? "None" : e, new Runnable() {
            public void run() {
                Picker.ask(a, "One emoji (leave empty to remove)", emojiOf(p, id), new Picker.Text() {
                    public void entered(String text) {
                        String t = text.trim();
                        if (t.length() > 8) t = t.substring(0, 8);
                        if (t.isEmpty()) p.edit().remove("dirEmoji:" + id).apply(); else p.edit().putString("dirEmoji:" + id, t).apply();
                        changed.run();
                    }
                });
            }
        });
        s.show();
    }

    FolderIcon(List<AppInfo> apps, String id) {
        for (int i = 0; i < Math.min(4, apps.size()); i++) kids.add(new Dots.Icon(apps.get(i)));
        int fallback = prefs == null ? 0 : prefs.getInt("folderCover", 0);
        cover = prefs == null || id == null ? 0 : prefs.getInt("dirCover:" + id, fallback);
        name = prefs == null || id == null ? "" : prefs.getString("dirName:" + id, "");
        tint = colourOf(prefs, id);
        emoji = emojiOf(prefs, id);
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float w = b.width(), r = w * 0.26f;
        if (cover == 3 && !name.isEmpty()) { // a letter on the accent colour
            paint.setColor(tint != 0 ? tint : Ui.ACCENT);
            c.drawRoundRect(b.left, b.top, b.right, b.bottom, r, r, paint);
            paint.setColor(0xFF1C1830);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            paint.setTextSize(w * 0.55f);
            c.drawText(name.substring(0, 1).toUpperCase(java.util.Locale.getDefault()), b.centerX(), b.centerY() - (paint.ascent() + paint.descent()) / 2, paint);
            paint.setFakeBoldText(false);
            return;
        }
        paint.setColor(tint != 0 ? (tint & 0xFFFFFF) | 0x99000000 : 0x40FFFFFF);
        c.drawRoundRect(b.left, b.top, b.right, b.bottom, r, r, paint);
        if (!emoji.isEmpty()) {
            paint.setColor(0xFFFFFFFF);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(w * 0.5f);
            c.drawText(emoji, b.centerX(), b.centerY() - (paint.ascent() + paint.descent()) / 2, paint);
            return;
        }
        if (cover == 1 && !kids.isEmpty()) {
            float pad = w * 0.16f;
            Dots.Icon k = kids.get(0);
            k.setBounds(Math.round(b.left + pad), Math.round(b.top + pad), Math.round(b.right - pad), Math.round(b.bottom - pad));
            k.draw(c);
            return;
        }
        if (cover == 2 && !kids.isEmpty()) {
            float size = w * 0.6f;
            for (int i = Math.min(3, kids.size()) - 1; i >= 0; i--) {
                c.save();
                c.rotate((i - 1) * 14f, b.centerX(), b.bottom - w * 0.1f);
                float x = b.centerX() - size / 2 + (i - 1) * w * 0.07f, y = b.top + w * 0.14f + i * w * 0.02f;
                Dots.Icon k = kids.get(i);
                k.setBounds(Math.round(x), Math.round(y), Math.round(x + size), Math.round(y + size));
                k.draw(c);
                c.restore();
            }
            return;
        }
        float pad = w * 0.1f, cell = (w - 2 * pad) / 2, gap = cell * 0.08f;
        for (int i = 0; i < kids.size(); i++) {
            float x = b.left + pad + (i % 2) * cell + gap, y = b.top + pad + (i / 2) * cell + gap;
            Dots.Icon k = kids.get(i);
            k.setBounds(Math.round(x), Math.round(y), Math.round(x + cell - 2 * gap), Math.round(y + cell - 2 * gap));
            k.draw(c);
        }
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }

    @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
