package app.ember.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** One page that explains every gesture, menu and search trick. */
final class Guide {
    private Guide() { }

    private static final String[][] PAGES = {
        {"Home", "Swipe up from the home screen, or tap the All apps button in the dock, for the drawer.\n"
                + "Swipe sideways for your screens. Back returns to the first page.\n"
                + "Tap the clock for your alarms, the date for your calendar, and the alarm line to open the app that set it.\n"
                + "Swipe down on home and double-tap on home each do something you choose: notifications, quick settings, search, flashlight, lock the screen, an app, or nothing. Settings, Gestures."},
        {"Holding an app", "Hold an app and a menu opens. If you move your finger instead of lifting it, the menu becomes a drag, so you can move the app.\n"
                + "The menu offers Remove from home or Pin, Edit and Uninstall, plus the latest messages when the app has some.\n"
                + "Edit has Rename, Change icon, Search nicknames, Daily time limit, Folder, Put on a screen, Swipe up on the icon, and Select several apps.\n"
                + "Swipe up on an icon to open the second app you chose for it. Settings turn the dots, count badges and message previews on or off."},
        {"Holding empty space", "Hold any empty spot for: Widgets, Add apps, App folder, Folder (a card), Pictures, Screens and Settings. Apps and folders can sit under the widgets on any screen.\n"
                + "Below those: Plain backdrop swaps to ordinary space photos and back, and Hide picture swaps the picture for the sky and back.\n"
                + "Pictures has Next, Back, Keep (stop it changing), Hide (never this one again), Save (to Favourites) and Choose.\n"
                + "Screens lists all your screens. Open one to go to it, name it, move it earlier or later, or delete it."},
        {"Search", "Type in the drawer or the search bar. It finds apps (by name, by nickname, or by letters you often pick), phone settings, and contacts and files if you turned those on. Private apps show up once you've typed three letters.\n"
                + "Timers: \u201Ctimer 10 min\u201D, \u201C90 sec timer\u201D, \u201Ctimer 1h 30m\u201D.\n"
                + "Alarms: \u201Calarm 7am\u201D, \u201Calarm 6:45\u201D, \u201Cwake me up at 5:30 pm\u201D.\n"
                + "Calls and texts: type a phone number to get Call and Text buttons.\n"
                + "Sums: \u201C12*8\u201D, \u201C(4+6)/2\u201D, \u201C2^10\u201D. Tap the answer to copy it.\n"
                + "Conversions: \u201C5 kg to lb\u201D, \u201C70 f in c\u201D, \u201C2 cups to ml\u201D.\n"
                + "Web shortcuts: \u201Cw tokyo\u201D (Wikipedia), \u201Cyt jazz\u201D (YouTube), \u201Cm cafes\u201D (Maps), \u201Cimg cats\u201D, \u201Ctr bonjour\u201D, \u201Cgh ember\u201D. Add your own in Settings, Search.\n"
                + "Dates and the world: \u201Cdays until dec 25\u201D, \u201Ctime in tokyo\u201D. Games: \u201Cflip a coin\u201D, \u201Croll 2d6\u201D, \u201Crandom 1 to 100\u201D.\n"
                + "Voice: tap Voice in the row under the search box and speak.\n"
                + "Email, websites and maps: type an email address to write to it, a site such as example.com to open it, or \u201Cmap coffee\u201D to search maps.\n"
                + "App shortcuts: things apps offer, such as Compose or New event, appear as results. Tags: hold an app, Edit, Tags, and search finds it by what it is for. Settings, Folders can tag every app with AI.\n"
                + "Quick add saves what you typed as a note on your first screen or sends it to a to-do app."},
        {"Pictures", "Settings, Background chooses a living sky, your phone wallpaper, a photo of yours, or picture collections. Tick as many collections as you like and they take turns. Add your own with a web address that is one picture, or a page, JSON or RSS feed holding picture addresses, and save sets of collections as presets.\n"
                + "Change picture sets how often: on each unlock, hourly, every 6 hours, daily, weekly, or only when you ask. Tone keeps to dark or light pictures, or dark at night. Dim and Blur help text stand out. The next picture is fetched ahead so changes are instant; Only on Wi-Fi holds downloads for Wi-Fi.\n"
                + "On a folding phone each screen has its own picture."},
        {"Folding phone", "Two pages side by side, and separate layouts for folded and open, are in Settings, Home screen. With separate layouts each screen keeps its own home, dock, pages and widgets."},
        {"Focus and limits", "Focus mode hides the apps you choose on a schedule. Pause makes you wait 5 seconds before opening chosen apps. Private apps vanish from the drawer and home. A daily time limit, set in an app's Edit sheet, asks before opening once you've passed it. Limits need usage access."},
        {"Backup", "Settings, Backup saves your layout to a file and restores it. Automatic backup keeps a daily copy in a folder you pick, which can be a Google Drive folder. Layout history lets you go back to how home looked before a change."},
        {"Keyboard", "Ember has no keyboard shortcuts or key codes. Back is the only key it responds to: it closes the drawer or a menu, stops editing, then returns to the first page. Typing in the drawer works with any keyboard, and Enter opens the top result."},
    };

    /** Fills the page with every line that has all the typed words, or whole sections whose title does. */
    private static void fill(Activity a, LinearLayout col, String query) {
        col.removeAllViews();
        String[] words = query.trim().toLowerCase(java.util.Locale.getDefault()).split("\\s+");
        boolean any = false;
        for (String[] page : PAGES) {
            boolean whole = has(page[0], words);
            StringBuilder keep = new StringBuilder();
            for (String line : page[1].split("\n")) {
                if (query.trim().isEmpty() || whole || has(line, words)) keep.append(keep.length() == 0 ? "" : "\n").append(line);
            }
            if (keep.length() == 0) continue;
            any = true;
            TextView head = Ui.text(a, page[0], 17, Ui.ACCENT);
            head.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 4));
            col.addView(head);
            col.addView(Ui.text(a, keep.toString(), 14, Ui.pInk()));
        }
        if (!any) col.addView(Ui.text(a, "Nothing in the guide mentions that.", 14, Ui.pDim()));
    }

    private static boolean has(String text, String[] words) {
        String t = text.toLowerCase(java.util.Locale.getDefault());
        for (String w : words) if (!t.contains(w)) return false;
        return true;
    }

    static void show(final Activity a) {
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(a, 20);
        root.setPadding(p, Ui.dp(a, 8), p, Ui.dp(a, 4));
        final android.widget.EditText find = new android.widget.EditText(a);
        find.setHint("Search the guide");
        find.setSingleLine(true);
        find.setTextColor(Ui.pInk());
        find.setHintTextColor(Ui.wash(0x80FFFFFF));
        root.addView(find, new LinearLayout.LayoutParams(-1, -2));
        ScrollView scroll = new ScrollView(a);
        final LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(col);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, a.getResources().getDisplayMetrics().heightPixels * 55 / 100));
        fill(a, col, "");
        find.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) { }
            public void onTextChanged(CharSequence s, int x, int y, int z) { }
            public void afterTextChanged(android.text.Editable e) { fill(a, col, e.toString()); }
        });
        new AlertDialog.Builder(a, Ui.alertTheme())
                .setTitle("How to use Ember").setView(root).setPositiveButton("Done", null).show();
    }
}
