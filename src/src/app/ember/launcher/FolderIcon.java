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
    private final int cover;
    private final String name;

    FolderIcon(List<AppInfo> apps, String id) {
        for (int i = 0; i < Math.min(4, apps.size()); i++) kids.add(new Dots.Icon(apps.get(i)));
        int fallback = prefs == null ? 0 : prefs.getInt("folderCover", 0);
        cover = prefs == null || id == null ? 0 : prefs.getInt("dirCover:" + id, fallback);
        name = prefs == null || id == null ? "" : prefs.getString("dirName:" + id, "");
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float w = b.width(), r = w * 0.26f;
        if (cover == 3 && !name.isEmpty()) { // a letter on the accent colour
            paint.setColor(Ui.ACCENT);
            c.drawRoundRect(b.left, b.top, b.right, b.bottom, r, r, paint);
            paint.setColor(0xFF1C1830);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            paint.setTextSize(w * 0.55f);
            c.drawText(name.substring(0, 1).toUpperCase(java.util.Locale.getDefault()), b.centerX(), b.centerY() - (paint.ascent() + paint.descent()) / 2, paint);
            paint.setFakeBoldText(false);
            return;
        }
        paint.setColor(0x40FFFFFF);
        c.drawRoundRect(b.left, b.top, b.right, b.bottom, r, r, paint);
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
