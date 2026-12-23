package app.ember.launcher;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** A folder opened across the whole screen, growing out of its own icon. */
final class FolderScreen {
    private FolderScreen() { }

    static void show(Activity a, String title, List<AppInfo> apps, View from, final Sheet.Apps on) {
        final Dialog d = new Dialog(a, Ui.dialogTheme());
        FrameLayout root = new FrameLayout(a);
        root.setBackground(new Frost(root, 0, 0xCC100D20));
        root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); }
        });
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(a, 20), Ui.dp(a, 72), Ui.dp(a, 20), Ui.dp(a, 24));
        TextView head = Ui.text(a, title, 30, Ui.INK);
        head.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        head.setGravity(Gravity.CENTER);
        head.setPadding(0, 0, 0, Ui.dp(a, 20));
        col.addView(head);
        ScrollView scroll = new ScrollView(a);
        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(grid);
        col.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        int across = Layouts.open(a) ? 6 : 4;
        LinearLayout line = null;
        final java.util.List<View> cells = new java.util.ArrayList<View>();
        for (int i = 0; i < apps.size(); i++) {
            if (i % across == 0) {
                line = new LinearLayout(a);
                grid.addView(line);
            }
            final AppInfo app = apps.get(i);
            LinearLayout cell = new LinearLayout(a);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10));
            ImageView icon = new ImageView(a);
            icon.setImageDrawable(new Dots.Icon(app));
            cell.addView(icon, new LinearLayout.LayoutParams(Ui.icon(a, 58), Ui.icon(a, 58)));
            TextView name = Ui.named(Ui.text(a, app.label, Ui.label(12), Ui.INK));
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            name.setPadding(Ui.dp(a, 2), Ui.dp(a, 4), Ui.dp(a, 2), 0);
            if (Ui.hideLabels) name.setVisibility(View.GONE);
            cell.addView(name, new LinearLayout.LayoutParams(-1, -2));
            cell.setContentDescription(app.label);
            Ui.springy(cell);
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { d.dismiss(); on.open(app, v); }
            });
            cell.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) { d.dismiss(); on.hold(app, v); return true; }
            });
            line.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
            cells.add(cell);
        }
        if (apps.isEmpty()) {
            TextView none = Ui.text(a, "Nothing in it yet", 15, Ui.DIM);
            none.setGravity(Gravity.CENTER);
            grid.addView(none);
        }
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        d.setContentView(root);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        w.setWindowAnimations(android.R.style.Animation_Toast);
        d.show();
        if (Ui.reduce) return;
        int[] at = new int[2];
        float px = a.getResources().getDisplayMetrics().widthPixels / 2f, py = a.getResources().getDisplayMetrics().heightPixels / 2f;
        if (from != null && from.isAttachedToWindow()) {
            from.getLocationOnScreen(at);
            px = at[0] + from.getWidth() / 2f;
            py = at[1] + from.getHeight() / 2f;
        }
        col.setPivotX(px);
        col.setPivotY(py);
        col.setScaleX(0.25f);
        col.setScaleY(0.25f);
        col.setAlpha(0);
        col.animate().scaleX(1).scaleY(1).alpha(1).setDuration(Ui.ms(320)).setInterpolator(new OvershootInterpolator(0.9f)).start();
        Ui.cascade(cells, Ui.dp(a, 12), 22);
    }
}
