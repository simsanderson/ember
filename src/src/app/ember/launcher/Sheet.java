package app.ember.launcher;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** A rounded panel that rises from the bottom, used for every menu. */
final class Sheet {
    private final Activity a;
    private final Dialog d;
    private final LinearLayout body;

    Sheet(Activity activity, String title) {
        a = activity;
        d = new Dialog(a, Ui.dialogTheme());
        body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(a, 16);
        body.setPadding(p, p, p, p);
        TextView t = Ui.text(a, title, 20, Ui.pInk());
        t.setPadding(Ui.dp(a, 8), 0, 0, Ui.dp(a, 12));
        body.addView(t);
    }

    Sheet item(String label, final Runnable r) { return item(null, label, null, r); }

    Sheet item(Drawable icon, String label, String sub, final Runnable r) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(a, 52));
        row.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
        row.setBackground(Ui.pripple(Ui.round(a, 0, 16)));
        if (icon != null) {
            ImageView i = new ImageView(a);
            i.setImageDrawable(icon);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40));
            ip.rightMargin = Ui.dp(a, 14);
            row.addView(i, ip);
        }
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(a, label, 16, Ui.pInk()));
        if (!TextUtils.isEmpty(sub)) col.addView(Ui.text(a, sub, 13, Ui.pDim()));
        row.addView(col);
        row.setTag((label + " " + (sub == null ? "" : sub)).toLowerCase(java.util.Locale.getDefault()));
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); r.run(); }
        });
        body.addView(row);
        return this;
    }

    private View anchor;
    private boolean underFinger;

    /**
     * For a menu that opens while the finger is still on the icon: it must not take focus, or the
     * window underneath would lose the gesture and couldn't turn it into a drag.
     */
    Sheet underFinger() {
        underFinger = true;
        return this;
    }

    /** The finger has lifted: behave like any other menu from here. */
    void release() {
        if (d.getWindow() != null) d.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
    }

    void dismiss() { d.dismiss(); }

    /** Show as a small card beside an icon instead of a sheet across the bottom. */
    Sheet beside(View v) {
        anchor = v;
        return this;
    }

    /** Replaces the plain title with the app's icon and name, and a button for its system page. */
    Sheet app(Drawable icon, String name, final Runnable info) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(a, 8), 0, 0, Ui.dp(a, 8));
        ImageView i = new ImageView(a);
        i.setImageDrawable(icon);
        row.addView(i, new LinearLayout.LayoutParams(Ui.dp(a, 36), Ui.dp(a, 36)));
        TextView t = Ui.text(a, name, 18, Ui.pInk());
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView about = new ImageView(a);
        about.setImageDrawable(new Glyph(Glyph.INFO, Ui.pDim()));
        about.setPadding(Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12));
        about.setBackground(Ui.pripple(Ui.round(a, 0, 24)));
        about.setContentDescription("App info");
        about.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); info.run(); }
        });
        row.addView(about, new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        body.removeViewAt(0);
        body.addView(row, 0);
        return this;
    }

    /** No title at all, for menus whose buttons speak for themselves. */
    Sheet untitled() {
        body.removeViewAt(0);
        return this;
    }

    private LinearLayout tiles;
    private int tilesInRow, tileTotal;
    private final java.util.List<LinearLayout> tileRows = new java.util.ArrayList<LinearLayout>();
    private static final int PER_ROW = 5;

    /** One icon button with its name under it; consecutive ones share a row, and a full row wraps to the next. */
    Sheet tile(int glyph, String label, final Runnable r) {
        if (tiles == null || body.getChildAt(body.getChildCount() - 1) != tiles || tilesInRow >= PER_ROW) {
            tiles = new LinearLayout(a);
            tiles.setTag("");
            tiles.setPadding(0, Ui.dp(a, 4), 0, 0);
            body.addView(tiles);
            tileRows.add(tiles);
            tilesInRow = 0;
        }
        tilesInRow++;
        tileTotal++;
        LinearLayout cell = new LinearLayout(a);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        cell.setBackground(Ui.pripple(Ui.round(a, 0, 16)));
        ImageView i = new ImageView(a);
        i.setImageDrawable(new Glyph(glyph, Ui.pInk()));
        i.setPadding(Ui.dp(a, 11), Ui.dp(a, 11), Ui.dp(a, 11), Ui.dp(a, 11));
        i.setBackground(Ui.round(a, Ui.wash(0x1FFFFFFF), 23));
        cell.addView(i, new LinearLayout.LayoutParams(Ui.dp(a, 46), Ui.dp(a, 46)));
        TextView t = Ui.text(a, label, 12, Ui.pInk());
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(0, Ui.dp(a, 5), 0, 0);
        cell.addView(t);
        cell.setContentDescription(label);
        cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); r.run(); }
        });
        tiles.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        return this;
    }

    interface Check { boolean toggle(); }

    /** Extra words the search finds the last row by. */
    Sheet keywords(String words) {
        View row = body.getChildAt(body.getChildCount() - 1);
        row.setTag(row.getTag() + " " + words.toLowerCase(java.util.Locale.getDefault()));
        return this;
    }

    /** A row that ticks and unticks without closing the sheet. */
    Sheet check(final String label, String sub, boolean on, final Check c) {
        item((on ? "\u2713  " : "") + label, null);
        final LinearLayout row = (LinearLayout) body.getChildAt(body.getChildCount() - 1);
        final LinearLayout col = (LinearLayout) row.getChildAt(row.getChildCount() - 1);
        final TextView name = (TextView) col.getChildAt(0);
        if (!TextUtils.isEmpty(sub)) col.addView(Ui.text(a, sub, 13, Ui.pDim()));
        row.setTag((label + " " + sub).toLowerCase(java.util.Locale.getDefault()));
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { name.setText((c.toggle() ? "\u2713  " : "") + label); }
        });
        return this;
    }

    Sheet closed(final Runnable r) {
        d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            public void onDismiss(android.content.DialogInterface x) { r.run(); }
        });
        return this;
    }

    interface Apps {
        void open(AppInfo app, View v);
        void hold(AppInfo app, View v);
    }

    /** Icons four across, for looking inside a folder. */
    Sheet apps(java.util.List<AppInfo> list, final Apps on) {
        LinearLayout line = null;
        for (int i = 0; i < list.size(); i++) {
            if (i % 4 == 0) {
                line = new LinearLayout(a);
                body.addView(line);
                line.setTag("");
            }
            final AppInfo app = list.get(i);
            LinearLayout cell = new LinearLayout(a);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            ImageView icon = new ImageView(a);
            icon.setImageDrawable(new Dots.Icon(app));
            cell.addView(icon, new LinearLayout.LayoutParams(Ui.icon(a, 50), Ui.icon(a, 50)));
            TextView name = Ui.text(a, app.label, 11, Ui.pInk());
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            cell.addView(name);
            cell.setContentDescription(app.label);
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { d.dismiss(); on.open(app, v); }
            });
            cell.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) { d.dismiss(); on.hold(app, v); return true; }
            });
            line.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        if (line != null) for (int i = line.getChildCount(); i < 4; i++) line.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        return this;
    }

    /** A section title; hidden while searching. */
    Sheet header(String text) {
        TextView t = Ui.text(a, text, 14, Ui.ACCENT);
        t.setPadding(Ui.dp(a, 8), Ui.dp(a, 14), 0, Ui.dp(a, 4));
        t.setTag("");
        body.addView(t);
        return this;
    }

    /** A large picture of a widget with its name under it. */
    Sheet preview(Drawable picture, String label, String sub, final Runnable r) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 10));
        card.setBackground(Ui.pripple(Ui.pglass(a, 20)));
        ImageView i = new ImageView(a);
        i.setImageDrawable(picture);
        i.setAdjustViewBounds(true);
        i.setMaxHeight(Ui.dp(a, 150));
        card.addView(i, new LinearLayout.LayoutParams(-1, Ui.dp(a, 120)));
        card.addView(Ui.text(a, label, 15, Ui.pInk()));
        card.addView(Ui.text(a, sub, 12, Ui.pDim()));
        card.setTag((label + " " + sub).toLowerCase(java.util.Locale.getDefault()));
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); r.run(); }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = Ui.dp(a, 8);
        body.addView(card, p);
        return this;
    }

    /** A search box that narrows the rows as you type. */
    Sheet searchable(String hint) {
        android.widget.EditText in = new android.widget.EditText(a);
        in.setHint(hint);
        in.setSingleLine(true);
        in.setTextColor(Ui.pInk());
        in.setHintTextColor(Ui.wash(0x80FFFFFF));
        in.setBackground(Ui.pglass(a, 24));
        in.setPadding(Ui.dp(a, 18), Ui.dp(a, 12), Ui.dp(a, 18), Ui.dp(a, 12));
        in.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
            public void afterTextChanged(android.text.Editable e) { }
            public void onTextChanged(CharSequence s, int x, int y, int z) {
                String q = s.toString().trim().toLowerCase(java.util.Locale.getDefault());
                for (int i = 0; i < body.getChildCount(); i++) {
                    View row = body.getChildAt(i);
                    if (row.getTag() != null) {
                        String tag = (String) row.getTag();
                        row.setVisibility((tag.isEmpty() ? q.isEmpty() : tag.contains(q)) ? View.VISIBLE : View.GONE);
                    }
                }
            }
        });
        body.addView(in, 1);
        return this;
    }

    void show() {
        for (LinearLayout row : tileRows) row.setWeightSum(Math.min(PER_ROW, tileTotal)); // a short last row keeps the same cell width
        ScrollView s = new ScrollView(a);
        s.addView(body);
        s.setBackground(Ui.round(a, Ui.pSurface(), 28));
        d.setContentView(s);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setGravity(Gravity.BOTTOM);
        w.setWindowAnimations(anchor != null ? 0 : android.R.style.Animation_InputMethod); // slides up from the bottom, or grows out of its icon
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.width = a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 16);
        lp.y = Ui.dp(a, 8);
        w.setAttributes(lp);
        if (underFinger) w.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        d.show();
        java.util.List<View> rows = new java.util.ArrayList<View>();
        for (int i = 0; i < body.getChildCount(); i++) rows.add(body.getChildAt(i));
        Ui.cascade(rows, Ui.dp(a, 14), 28);
        if (anchor != null && anchor.isAttachedToWindow()) {
            int[] at = new int[2];
            anchor.getLocationOnScreen(at);
            android.util.DisplayMetrics m = a.getResources().getDisplayMetrics();
            int width = Math.min(Ui.dp(a, 290), m.widthPixels - Ui.dp(a, 24));
            boolean above = at[1] > m.heightPixels / 2;
            android.view.WindowManager.LayoutParams p = d.getWindow().getAttributes();
            p.width = width;
            p.gravity = (above ? android.view.Gravity.BOTTOM : android.view.Gravity.TOP) | android.view.Gravity.LEFT;
            p.x = Math.max(Ui.dp(a, 12), Math.min(m.widthPixels - width - Ui.dp(a, 12), at[0] + anchor.getWidth() / 2 - width / 2));
            p.y = above ? m.heightPixels - at[1] + Ui.dp(a, 6) : at[1] + anchor.getHeight() + Ui.dp(a, 6);
            d.getWindow().setAttributes(p);
            if (!Ui.reduce) { // the card grows out of the icon it belongs to
                final float cx = at[0] + anchor.getWidth() / 2f, cy = at[1] + anchor.getHeight() / 2f;
                final android.view.WindowManager.LayoutParams q = p;
                final boolean up = above;
                final android.util.DisplayMetrics fm = m;
                final View card = s;
                card.setAlpha(0);
                card.post(new Runnable() {
                    public void run() {
                        float top = up ? fm.heightPixels - q.y - card.getHeight() : q.y;
                        card.setPivotX(cx - q.x);
                        card.setPivotY(cy - top);
                        card.setScaleX(0.3f);
                        card.setScaleY(0.3f);
                        card.animate().scaleX(1).scaleY(1).alpha(1).setDuration(Ui.ms(240))
                                .setInterpolator(new android.view.animation.OvershootInterpolator(1.1f)).start();
                    }
                });
            }
        }
    }
}
