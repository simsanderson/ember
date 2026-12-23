package app.ember.launcher;

import android.app.Activity;
import android.app.Dialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Full-screen, searchable list for ticking several apps. */
final class Picker {
    interface Done { void picked(List<String> keys); }

    static Dialog show(final Activity a, String title, final List<AppInfo> apps, List<String> ticked, final int max, final Done done) {
        final Dialog d = new Dialog(a, Ui.fullTheme());
        final Set<String> on = new LinkedHashSet<String>(ticked);
        final List<AppInfo> shown = new ArrayList<AppInfo>();

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(Ui.pBg());
        col.setFitsSystemWindows(true);
        int p = Ui.dp(a, 16);
        col.setPadding(p, p, p, p);
        col.addView(Ui.text(a, title, 22, Ui.pInk()));
        final EditText search = new EditText(a);
        search.setHint("Search");
        search.setSingleLine(true);
        search.setTextColor(Ui.pInk());
        search.setHintTextColor(Ui.wash(0x80FFFFFF));
        col.addView(search);

        final BaseAdapter adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                AppInfo app = shown.get(i);
                LinearLayout row = new LinearLayout(a);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
                ImageView icon = new ImageView(a);
                icon.setImageBitmap(app.icon);
                row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40)));
                TextView t = Ui.text(a, app.label, 16, Ui.pInk());
                t.setPadding(Ui.dp(a, 14), 0, 0, 0);
                row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(Ui.text(a, on.contains(app.key) ? "\u2713" : "", 22, Ui.ACCENT));
                return row;
            }
        };
        ListView list = new ListView(a);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View v, int i, long id) {
                String k = shown.get(i).key;
                if (!on.remove(k) && on.size() < max) on.add(k);
                adapter.notifyDataSetChanged();
            }
        });
        col.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        col.addView(Ui.ppill(a, "Done", new View.OnClickListener() {
            public void onClick(View v) {
                d.dismiss();
                done.picked(new ArrayList<String>(on));
            }
        }));

        final Runnable filter = new Runnable() {
            public void run() {
                String q = search.getText().toString().toLowerCase(Locale.getDefault()).trim();
                shown.clear();
                // What is already ticked stays on top.
                for (AppInfo x : apps) if (on.contains(x.key) && x.label.toLowerCase(Locale.getDefault()).contains(q)) shown.add(x);
                for (AppInfo x : apps) if (!on.contains(x.key) && x.label.toLowerCase(Locale.getDefault()).contains(q)) shown.add(x);
                adapter.notifyDataSetChanged();
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
            public void afterTextChanged(Editable e) { }
            public void onTextChanged(CharSequence s, int x, int y, int z) { filter.run(); }
        });
        filter.run();
        d.setContentView(col);
        d.show();
        return d;
    }

    interface Text { void entered(String s); }

    static void ask(Activity a, String title, String start, final Text t) {
        final EditText in = new EditText(a);
        in.setSingleLine(true);
        in.setText(start);
        new android.app.AlertDialog.Builder(a, Ui.alertTheme())
                .setTitle(title).setView(in).setNegativeButton("Cancel", null)
                .setPositiveButton("OK", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        String s = in.getText().toString().trim().replace('\n', ' ');
                        if (!s.isEmpty()) t.entered(s);
                    }
                }).show();
    }
}
