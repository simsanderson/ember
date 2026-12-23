package app.ember.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Small line icons drawn in code, so they look the same on every phone (symbol characters don't). */
final class Glyph extends Drawable {
    static final int PIN = 0, DOCK = 1, EDIT = 2, TRASH = 3, INFO = 4, REMOVE = 5, WIDGET = 6, FOLDER = 7,
            PICTURE = 8, SCREENS = 9, GEAR = 10, ADD = 11, LOOK = 12, HOME = 13, CLOUD = 14, SWIPE = 15,
            SEARCH = 16, FOCUS = 17, BACKUP = 18, HELP = 19;

    private final int kind;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);

    Glyph(int kind, int color) {
        this.kind = kind;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeWidth(1.8f);
        line.setColor(color);
    }

    @Override public void draw(Canvas c) {
        float s = Math.min(getBounds().width(), getBounds().height()) / 24f; // drawn on a 24 by 24 grid
        c.save();
        c.translate(getBounds().exactCenterX() - 12 * s, getBounds().exactCenterY() - 12 * s);
        c.scale(s, s);
        Path p = new Path();
        switch (kind) {
            case PIN:
                poly(p, 9, 3, 15, 3, 14, 10, 17, 14, 7, 14, 10, 10); p.close(); poly(p, 12, 14, 12, 21); break;
            case DOCK:
                c.drawRoundRect(new RectF(3, 4, 21, 20), 3, 3, line); poly(p, 3, 15, 21, 15); break;
            case EDIT:
                poly(p, 4, 20, 5, 15, 16, 4, 20, 8, 9, 19); p.close(); poly(p, 14, 6, 18, 10); break;
            case TRASH:
                poly(p, 4, 7, 20, 7); poly(p, 9, 7, 9, 4, 15, 4, 15, 7); poly(p, 6, 7, 7, 20, 17, 20, 18, 7); break;
            case INFO:
                c.drawCircle(12, 12, 9, line); poly(p, 12, 11, 12, 16); poly(p, 12, 8, 12, 8.1f); break;
            case REMOVE:
                c.drawCircle(12, 12, 9, line); poly(p, 8, 12, 16, 12); break;
            case WIDGET:
                box(c, 4, 4); box(c, 4, 14); box(c, 14, 14); poly(p, 17, 4, 17, 10); poly(p, 14, 7, 20, 7); break;
            case FOLDER:
                poly(p, 3, 6, 9, 6, 11, 8, 21, 8, 21, 19, 3, 19); p.close(); break;
            case PICTURE:
                c.drawRoundRect(new RectF(3, 4, 21, 20), 3, 3, line); c.drawCircle(9, 9, 1.6f, line);
                poly(p, 4, 18, 10, 13, 13, 16, 16, 12, 21, 17); break;
            case SCREENS:
                c.drawRoundRect(new RectF(7, 3, 17, 21), 2, 2, line); poly(p, 3, 7, 3, 17); poly(p, 21, 7, 21, 17); break;
            case GEAR:
                c.drawCircle(12, 12, 3, line); c.drawCircle(12, 12, 7, line);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    poly(p, (float) (12 + 7 * Math.cos(a)), (float) (12 + 7 * Math.sin(a)),
                            (float) (12 + 9.5 * Math.cos(a)), (float) (12 + 9.5 * Math.sin(a)));
                }
                break;
            case ADD:
                poly(p, 12, 5, 12, 19); poly(p, 5, 12, 19, 12); break;
            case LOOK:
                c.drawCircle(12, 12, 9, line); poly(p, 12, 3, 12, 21); poly(p, 12, 7, 18, 7); poly(p, 12, 11, 21, 11);
                poly(p, 12, 15, 20, 15); break;
            case HOME:
                poly(p, 3, 11, 12, 4, 21, 11); poly(p, 6, 10, 6, 20, 18, 20, 18, 10); break;
            case CLOUD:
                p.addArc(new RectF(3, 10, 11, 18), 90, 180); p.addArc(new RectF(7, 6, 17, 16), 180, 160);
                p.addArc(new RectF(13, 10, 21, 18), 270, 180); poly(p, 7, 18, 17, 18); break;
            case SWIPE:
                poly(p, 12, 4, 12, 20); poly(p, 7, 15, 12, 20, 17, 15); poly(p, 7, 4, 17, 4); break;
            case SEARCH:
                c.drawCircle(10.5f, 10.5f, 6.5f, line); poly(p, 15.5f, 15.5f, 20, 20); break;
            case FOCUS:
                c.drawCircle(12, 12, 9, line); c.drawCircle(12, 12, 4, line); break;
            case BACKUP:
                p.addArc(new RectF(4, 4, 20, 20), -60, 300); poly(p, 4, 4, 5, 9, 10, 8); break;
            default: // HELP
                c.drawCircle(12, 12, 9, line); p.addArc(new RectF(9, 7, 15, 13), 180, 270);
                poly(p, 12, 13, 12, 14); poly(p, 12, 17, 12, 17.1f); break;
        }
        c.drawPath(p, line);
        c.restore();
    }

    private void box(Canvas c, float x, float y) { c.drawRoundRect(new RectF(x, y, x + 6, y + 6), 1.5f, 1.5f, line); }

    private static void poly(Path p, float... xy) {
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
    }

    @Override public void setAlpha(int alpha) { line.setAlpha(alpha); }

    @Override public void setColorFilter(ColorFilter f) { line.setColorFilter(f); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
