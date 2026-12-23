package app.ember.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

/**
 * Six weeks of days as bars, each week's average as a line, the goal dashed, and this week shaded. Minutes per day.
 * s is {used, allowance, six weekly averages}, and daily maps a day number to its minutes.
 */
final class GoalChart extends View {
    private final int goal;
    private int[] s;
    private Map<Long, Integer> daily;
    boolean panel; // on a light dialog the whites turn dark
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int w(int c) { return panel ? Ui.wash(c) : c; }

    GoalChart(Context c, int goal) {
        super(c);
        this.goal = goal;
    }

    void set(int[] stats, Map<Long, Integer> days) {
        s = stats;
        daily = days;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        Context ctx = getContext();
        int labelH = Ui.dp(ctx, 18), left = Ui.dp(ctx, 30);
        int w = getWidth() - left, h = getHeight() - labelH;
        if (w <= 0 || h <= 0) return;
        long today = Walls.today();
        int idx = Goal.weekDay(today);
        int top = Math.max(goal, 60);
        if (daily != null) for (int v : daily.values()) top = Math.max(top, v);
        top = (int) Math.ceil(top * 1.1 / 30.0) * 30;
        float slot = w / 6f, bar = slot / 7f * 0.62f;
        paint.setTextSize(Ui.dp(ctx, 10));
        paint.setStyle(Paint.Style.FILL);
        // this week, shaded
        paint.setColor(w(0x14FFFFFF));
        c.drawRect(left + slot * 5, 0, getWidth(), h, paint);
        // guides and the scale
        paint.setTextAlign(Paint.Align.RIGHT);
        for (int g = 0; g <= 2; g++) {
            float y = h - h * (top * g / 2) / (float) top;
            paint.setColor(w(0x1AFFFFFF));
            paint.setStrokeWidth(1);
            c.drawLine(left, y, getWidth(), y, paint);
            paint.setColor(w(0x99FFFFFF));
            c.drawText(String.valueOf(top * g / 2), left - Ui.dp(ctx, 5), y + Ui.dp(ctx, 3) - (g == 2 ? Ui.dp(ctx, 3) : 0), paint);
        }
        SimpleDateFormat f = new SimpleDateFormat("MMM d", Locale.getDefault());
        paint.setTextAlign(Paint.Align.CENTER);
        for (int k = 0; k < 6; k++) {
            long start = today - idx - 7L * (5 - k);
            float x0 = left + slot * k;
            for (int j = 0; j < 7; j++) {
                long day = start + j;
                if (day > today) break;
                Integer v = daily == null ? null : daily.get(day);
                if (v == null || v <= 0) continue;
                float x = x0 + slot / 7f * j + (slot / 7f - bar) / 2;
                float y = h - h * Math.min(v, top) / (float) top;
                boolean now = day == today;
                paint.setStyle(now ? Paint.Style.STROKE : Paint.Style.FILL);
                paint.setStrokeWidth(Ui.dp(ctx, 1.5f));
                paint.setColor(now ? Ui.ACCENT : (k == 5 ? w(0xAAFFFFFF) : w(0x55FFFFFF)));
                c.drawRect(x, y, x + bar, h, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(w(0x99FFFFFF));
            c.drawText(f.format(new Date((start * 86400000L) + 43200000L)), x0 + slot / 2, getHeight() - Ui.dp(ctx, 3), paint);
            int avg = s == null ? -1 : s[2 + k];
            if (avg > 0) { // the week's average
                float y = h - h * Math.min(avg, top) / (float) top;
                paint.setColor(Ui.ACCENT);
                paint.setStrokeWidth(Ui.dp(ctx, 2));
                c.drawLine(x0, y, x0 + slot, y, paint);
            }
        }
        if (goal > 0) {
            paint.setColor(w(0xFFFFFFFF));
            paint.setStrokeWidth(Ui.dp(ctx, 1));
            float y = h - h * Math.min(goal, top) / (float) top;
            Path p = new Path();
            for (float x = left; x < getWidth(); x += Ui.dp(ctx, 9)) { p.moveTo(x, y); p.lineTo(x + Ui.dp(ctx, 5), y); }
            paint.setStyle(Paint.Style.STROKE);
            c.drawPath(p, paint);
        }
    }
}
