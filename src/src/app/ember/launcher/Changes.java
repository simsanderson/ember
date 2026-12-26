package app.ember.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** What changed in each version, shown once after an update. */
final class Changes {
    private Changes() { }

    /** Newest first. */
    static final String[][] LOG = {
        {"4.24.0", "Weather now comes from the US National Weather Service when you are in the US: the official forecast, and the latest reading from the nearest weather station for the temperature right now, with wind chill and heat index for Feels like. Sunrise and sunset are worked out on the phone. The days tab shows the week the service covers. Outside the US, or if the service is down, Open-Meteo is used as before. Settings, Weather data, can switch to Open-Meteo only."},
        {"4.23.5", "Search no longer jumps around as you type. The list used to be cleared on every letter and then filled in again as contacts, shortcuts and files were found. Now the new list is put together first and swapped in once, so what you were looking at stays put until the next one is ready."},
        {"4.23.4", "Widget sizes no longer get reset. Home used to shrink a widget it thought was too tall for the screen, for example after coming back from an app or folding the phone, and kept the smaller size. Now only you resize a widget."},
        {"4.23.3", "The dock widget now has the same rounded shape and spacing as the All apps button, and a little more room. New switch in Settings, Dock: All apps button on the left, which swaps sides with the widget."},
        {"4.23.2", "The \u201cThis screen is empty\u201d text is gone from blank screens."},
        {"4.23.1", "Dragging an app in the drawer no longer throws you to the home screen. The drawer stays open: hold over Folders to bring up the folder list, then drop the app on a folder, or on the last tile to make a new one. To take it to home instead, carry it to the bottom of the screen and hold until home appears, then drop it on a screen, a home folder, the dock or a target."},
        {"4.23.0", "A new All apps button on the dock. Hold an app and tap Folder to move it to another folder or make a new one, and dragging an app has a Folder target too. Contacts: tap a name in search for Call, Text, WhatsApp, Signal, Telegram or Add to home screen, and a contact can sit on your home screen as a round photo. Speak a note from search, the idle search page or a gesture: it becomes a note card and, if you pick a vault folder in Settings, Search, a Markdown file there. Typed notes go to the vault too. New gestures: swipe in from the screen edge, and two fingers swipe up or down. Optional: buttons for a link, number or email you just copied. Hold a recent search to forget just that one."},
        {"4.22.0", "Search learns more. Typed letters now match in order, so ytm finds YT Music and wtsp finds WhatsApp. Type a name, number or email address that is not in your contacts and an Add button opens the new-contact page filled in. Type something like dinner with Sam friday 7pm for an Add to calendar button. Contacts show Call and Text on the same line as the name. Two optional switches in Settings, Search: web suggestions as you type (from duckduckgo.com) and places near you (from OpenStreetMap), both off until you turn them on. Gestures can open the phone's assistant or the camera."},
        {"4.21.1", "Widgets swap places: drag one onto exactly one other and they trade, the other going to where yours started, if it fits there. Over two at once, or when it would not fit, the one you are dragging still gives way as before."},
        {"4.21.0", "Three changes to arranging. Dropping an icon on another now swaps them by default, and the other one slides to your icon's place as you hover. Settings, Home screen, Dropping an icon on another, also offers Pushes it away (Android's own way: the icon and the line behind it move on ahead of your finger) and Shifts the row along. Widgets can no longer be pushed below the bottom of their screen, and any that already were are pulled back up."},
        {"4.20.1", "Rearranging icons, tuned against the way Android's own launcher does it: when you hold an icon over another, the ones that will move lean a little way first, and only if you stay for a moment do they make room. Passing across the edge of a cell moves nothing."},
        {"4.20.0", "Rearranging icons works like other launchers now. Carry an icon across a screen and the icons slide out of the way to make room, with the landing cell marked; drop it and it stays where the gap opened. Dragging forward closes the gap behind it. A folder under your finger doesn't move aside, as the icon would go inside. Over the apps on home, the icons slide along as well. A full screen is left alone."},
        {"4.19.4", "Smoother widget dragging: the page only rearranges when your finger moves into a different cell, instead of on every touch, and the other widgets slide to their new places rather than jumping."},
        {"4.19.3", "Moving widgets, refined: a widget you drag only gives way in the direction you are moving it, and if there is no free place it pushes the others as before. Replaces 4.19.2, which could snap a widget back to where it started."},
        {"4.19.2", "Moving widgets: the one you are dragging now gives way to the one it lands on, instead of pushing the others down the page. Drop a widget just under another and it sits right under it."},
        {"4.19.1", "Fold starter layout moved to the top of Settings, Home screen, Folding phone, where it is easy to find."},
        {"4.19.0", "Several additions. Shortcuts that apps ask to put on home, such as a website installed from Chrome, now appear as tiles on your first screen. Settings, Folding phone, Fold starter layout: a ready-made home for the open phone with two pages side by side, a taskbar and a first screen of weather, digest, focus timer and battery, kept apart from the folded home. Hold an apps-only screen for Icons across, to give that screen its own number of columns. Gestures has Shake the phone. Dock widget has Sunrise and sunset. In search, type stopwatch for a stopwatch with laps, or qr to open the camera for a QR code."},
        {"4.18.1", "Fixes installing from Chrome while Ember is your home app. Chrome's Install app and Add to Home screen ask the home app to confirm a shortcut, and Ember never answered, so the install failed until you switched back to One UI. Ember now accepts them, and the shortcut can be found by searching."},
        {"4.18.0", "Dock widget has a new choice, Weather here: the temperature and conditions where you are, in the tile at the left of the dock. Tap it once to allow approximate location (Ember only uses it to ask for the forecast), and tap it again for the full forecast."},
        {"4.17.1", "Currency conversion in search is now on by default and understands more ways of asking: \u201C20 usd to eur\u201D, \u201C$50 in pounds\u201D, \u201C100 euros to yen\u201D. It looks up the European Central Bank's daily rates only when you type such a question, and you can turn it off in Settings, Search."},
        {"4.17.0", "Two additions. Settings, Look, Icon style: eight ready-made icon looks that set shape and colours together, such as Round, Mono and Ember. And when file search is on, the search box shows your four newest files before you type anything (switch it off in Settings, Files)."},
        {"4.16.2", "New setting, Home screen, Glow behind icons: turn off the coloured halo behind the icons in the bubbles layout."},
        {"4.16.1", "The search box in the drawer now shows the Google icon too: tap it to search Google for what you typed. The what\u2019s new card on home is gone."},
        {"4.16.0", "The search bar on home now shows the Google icon. Tap the icon to search Google, or tap the rest of the bar to search your apps."},
        {"4.15.1", "After an update Ember now comes back to the front by itself instead of leaving you on the stock launcher. Portrait nature now picks pictures at random instead of going through the list in order."},
        {"4.15.0", "Portrait nature grew from 541 to 577 pictures: 36 black and white photographs of mountains, the moon, clouds, misty forests, towers and a bridge in the snow."},
        {"4.14.0", "Portrait nature grew from 355 to 541 pictures. The new ones are real photographs: mountains, lakes, forests, coasts, city streets, bridges and towers, plus a few in black and white. Real black and white portrait photos are scarce, so there are only a handful so far."},
        {"4.13.0", "Portrait nature grew from 160 to 355 pictures: tall mountains, rivers, lakes, forests and coasts, many of them cinematic. Pinning an app from one of your home screens now moves it to the home cluster, so pinned and most used apps sit together there."},
        {"4.12.2", "Pinning an app to home is easier to find: hold an app and tap Pin (it was called Keep). Pinned apps come first on home, then your most used. Selecting several apps in the drawer offers Pin to home too."},
        {"4.12.1", "The NASA and museum collections are gone too, so Portrait nature is the only collection besides your Favourites and anything you add yourself. It is ticked for you after this update."},
        {"4.12.0", "Pictures now fit a phone: the old repository collections (mostly wide landscapes) are gone, and a new Portrait nature collection of 160 tall pictures is the default. Museum and NASA pictures and your own sources stay. Black and white pictures is gone from Settings, Background."},
        {"4.11.4", "Picture sources: removed Sports cars, Portraits of well-known people, Soft tones, both flower sources, Imaginary creatures, Illustrated portraits and Doraemon. Wildlife photos stays."},
        {"4.11.3", "Fixes the GitHub rate limit and 403 errors: update checks now use GitHub\u2019s web address, not its limited API, and picture lists from repositories are kept for a week."},
        {"4.11.2", "You can now make a new folder from the home screen: hold empty space, New folder, then + New folder to name it and choose its apps. It appears on home and in the drawer."},
        {"4.11.1", "Home fills in sooner after Ember starts or an app is installed: the app list and icons are now prepared on several threads at once."},
        {"4.11.0", "Setup is longer and more useful: after the home app and access steps it offers recommended settings, a starting set of pictures, and AI sorting and tagging of your apps. Folders can have a colour and an emoji (hold a folder, Colour and emoji)."},
        {"4.10.0", "Add your own picture source: a web address (https) that is one picture, or a text, JSON or RSS page that lists picture addresses. Picture sources can be saved as presets and switched in one tap. Hold a folder in the drawer to pin it to the top. Typing while a folder is open searches only that folder (turn off in Settings, Folders). New gesture action Recent apps shows the last apps you opened from Ember."},
        {"4.9.0", "Picture sources has Select all and Select none. Settings, Folders has Folder order: A to Z (the default) or most used first."},
        {"4.8.1", "Folders in the drawer are now sorted A to Z, with New at the top and Other at the bottom, instead of by how much you use them."},
        {"4.8.0", "Tags grow up: a Tags tab in the drawer lists them and tapping one searches it, new apps are tagged for you after the first AI tagging, a home card can show every app with a tag (hold empty space, Folder card, pick a #tag), and Copy my tags and Paste tags let you edit them all as text. Hold an app with waiting messages for the notification's own buttons, such as Reply or Mark as read. A look can switch on when you join a chosen Wi-Fi network (Settings, Look, the look, Use it on a Wi-Fi network). Unused apps in Settings, Folders lists apps you installed and haven't opened in 60 days to remove, hide or keep, with an optional monthly reminder. After an update, What's new appears as a card on home. Hold empty space has Take a screenshot."},
        {"4.7.0", "App tags: hold an app, Edit, Tags, and search finds it by what it is for (banking, photos). With an OpenRouter key, Suggest with AI fills them in for one app, and Settings, Folders, Tag my apps with AI does all of them. Test the controls in Settings, Phone controls tries each control and says which worked. Backups now include the pictures you set for single screens. A gesture tour runs after setup and any time from Help and privacy. Hold an app with waiting messages to clear them. The Wallhaven picture source is gone."},
        {"4.6.0", "Bug reports: if Ember crashes, the crash text now goes to the developer by itself the next time it opens (Settings, Help and privacy, Send crash reports lets you ask first or turn it off). New Send logs to the developer row sends a text file with the version, your phone model, the last crash and Ember's recent log lines. The test report row is gone."},
        {"4.5.4", "Updates need no setup at all: the GitHub address and access token options are gone, and Ember just checks for new versions itself."},
        {"4.5.3", "Removed the old Update address option. Updates come from GitHub only."},
        {"4.5.2", "Help and privacy is tidier: What's new, Check for updates, How to use Ember, Privacy and crash reports stay on top. The update source, GitHub token, Restart home, Run setup again and Send a test report moved under More options."},
        {"4.5.1", "The latest message line under app names now shows on the home screen too, not only in the app drawer."},
        {"4.5.0", "Three things other launchers do: swipe past the last screen to loop round to the first (Settings, Home screen, Loop around the screens), a small widget at the left of the dock showing the time and date, the battery or your next event (Settings, Look, Dock widget), and a line of the latest waiting message under app names in the drawer (Settings, Info on home, Latest message under app names)."},
        {"4.4.0", "Search does more: type an email address to write to it, a website such as example.com to open it, or \u201Cmap coffee\u201D to search maps. App shortcuts (Compose, New event and so on) now show up as results. The dock can be frosted, have no background or be solid, with square, soft or round corners (Settings, Look)."},
        {"4.3.0", "Update prompts are friendlier: \u201CRemind me in 3 days\u201D or \u201CSkip this version\u201D. Ember also asks Android to install its own updates without a confirmation screen, which Android allows only once Ember has installed an update itself and only on Android 12 or later; otherwise you still see the normal prompt."},
        {"4.2.0", "Updates from GitHub now need no token, because the releases are public. Ember checks about once a day, shows what changed, and installs after Android asks you to confirm. A token is only needed if you point it at a private repository."},
        {"4.1.0", "Updates from GitHub: add a read-only token for your private releases repository in Settings, Help and privacy, and Ember checks the newest release about once a day, shows what changed, and installs it after Android asks you to confirm. The download is checked against its fingerprint and must be Ember at the promised version, signed with the same key."},
        {"4.0.1", "The hold menu on home no longer crowds: icon buttons wrap onto a second row after five, and names can use two lines instead of being cut off."},
        {"4.0.0", "Version numbers now follow the standard major.minor.patch pattern: a patch (4.0.1) is only fixes, a minor (4.1.0) adds features, a major (5.0.0) is a big change. Nothing else is different from 3.61."},
        {"3.61", "Phone controls (Settings): with the access you grant, Ask Ember can set brightness, screen timeout, rotation, do not disturb, ringer and volumes, lock or screenshot, and flip Wi-Fi, Bluetooth, mobile data, airplane mode, hotspot and NFC. With one adb command it can also change battery saver, the phone\u2019s dark mode and animations. Every action is shown first, and each grant can be taken back."},
        {"3.60", "Ask Ember (Settings, Folders, AI): type what you want in search, such as \u201Cmake it calm and green\u201D or \u201Ctimer for 10 minutes\u201D, and Ember shows what it plans to do before it does it. It can open apps, change Ember\u2019s settings, save looks, add cards, open the phone\u2019s settings pages, and answer questions. Also a notification digest card (on tap only) and hourly suggested apps."},
        {"3.59", "A picture of your own behind any single screen (hold empty space, This screen), and screens a profile can leave out: Settings, Home screen, Screens shown, then save the look. Swiping skips the hidden screens."},
        {"3.58", "Share a look: Settings, Look, pick one, Share it, and Import a look on the other phone (colours, icons and layout only, never pictures or apps). The dock can hide until you swipe up from the bottom edge, or become a bigger taskbar when unfolded."},
        {"3.57", "Live calendar and clock icons, folder covers (four apps, one big app, a fan, a letter), folders that open across the whole screen and grow out of their icon, and cards that grow out of the icon you pressed. Looks now work as profiles: give each its own days and hours, include focus apps, and switch from a gesture."},
        {"3.56", "Widget stacks (swipe up or down through several widgets in one slot), per-widget corners and see-through, a focus timer card, clipboard and screenshots cards, habit streaks, haptic feedback setting, and a gentle wiggle and bounce when you arrange widgets."},
        {"3.55", "Arrange my home myself (Settings, Home screen): the automatic apps step aside and you place apps, folders and widgets anywhere on the main home, side by side. Search: calendar events and Wikipedia summaries (both off until you turn them on in Settings, Search). The drawer can put its search box at the bottom, within thumb reach."},
        {"3.54", "More life: sheet rows and widget cards float in, the dock hops when you change screen, and the page dot stretches. Turn it off with Arrival animations in Look."},
        {"3.53", "More motion and more of yours: pick how pages animate (Fade, Cube, Stack, Tilt, Zoom, Flip, Plain slide), how bouncy icons are, and the font of app names. A quick panel of favourite apps can go on any gesture. Private apps can ask for your phone's lock."},
        {"3.52", "Searching the web now goes straight to the results. No more typing it again in Google's own box."},
        {"3.51", "A light theme: Settings, Look, Theme gives Dark, Light, or Follow the phone. Settings, sheets, pickers and dialogs turn light; home stays light text over your picture."},
        {"3.50", "Apps and folders can sit right on a widget screen's grid, beside widgets, in any cell: hold empty space on a widget screen, then Add apps or App folder, and drag them like widgets. Widgets can already sit side by side: hold one and drag its corner to make it narrower."},
        {"3.49", "Screen time now matches Phone Sense: allowance and bar with an over or within chip, a day-by-day view with ticks for what counts, six-week bars with weekly averages and goal, and Today and six-week widgets with a streak of days under goal. Type in a missed day, export the history, and get a warning when usage access is off. Folders can be dragged to a new spot, and holding one shows what is inside. Coloured pack icons can be clipped to your icon shape. New Battery, Storage and World clock widgets, and more units in search."},
        {"3.48", "A Screen time widget (Build a widget, Screen time): today's total, what is left of your goal, and the top three apps."},
        {"3.47", "Screen time has one home: hold an empty spot on home, then Screen time (also in Settings, Focus). It holds the week, how you're doing against your goal, the goal itself and the apps that don't count. Apps missing from a white-mark icon pack now always match it: their own mark in white, or the whole icon in the pack's two tones."},
        {"3.46", "Rebuilt the screens view so dragging is solid: every card sits on one board at a fixed place, so none can be cut off or lost while you drag."},
        {"3.45", "Fixed screens vanishing while one is dragged: they were cut off at the edge of their row."},
        {"3.44", "Screens slide aside as you drag one. Apps an icon pack has no picture for are dressed to match it: the pack's own tile and finish, or a white mark for packs of marks."},
        {"3.43", "Icon packs of white marks, like Whicons, can go bare, without a tile (Settings, Look, Marks on a tile). Marks and bubbles are a little bigger."},
        {"3.42", "The screens view shows four at a time. Hold a screen and drag it onto another to reorder, or let go without moving for its menu: you stay in the view. Squeezing to open it no longer pulls down the notification shade."},
        {"3.41", "Icon packs keep the shapes their makers drew. Colourful ones like Delta follow your icon colour setting (original or Ember) without a second tile behind them, and white ones like Whicons sit on a dark tile. Pack icons are trimmed of their empty margin, so they fill the space and grow or shrink with Icon size."},
        {"3.40", "Screens are just called screens now: no more widget screens and app pages. Pinch in, or hold empty space and tap Screens, to zoom out and see every screen as a small picture. Tap to go there, hold to rename, move or delete."},
        {"3.39", "Folders on home: hold empty space on an app page or a widget screen, App folder. Apps can now sit under the widgets on any widget screen, and dropping an app on a folder puts it inside. Bubbles are smaller, and Icon size has a Tiny setting."},
        {"3.38", "A tidier, easier-to-read home header (Settings, Look: Home header and Header backdrop). Looks you can save and switch by day and night. A screen-time goal with today's allowance on home and a six-week chart. A notification digest. Every swipe, tap and hold on home can be set in Gestures. Starter layouts, and Edit several apps."},
        {"3.37", "A Support Ember link in Settings, Help and privacy, when the build has one."},
        {"3.36", "Tilt works in landscape. Pairs respect the pause and daily limits. Search and the unused apps list no longer stall while they read your usage."},
        {"3.35", "Fixes from a code review: private apps stay hidden everywhere, shared layouts leave out your private details, favourites can be removed, daily lines retry when offline, dates roll to next year, and smoother scrolling in search."},
        {"3.34", "Habit counter widget card. Weekly summary on Sunday evening. Around now: apps you open at this hour. Do Not Disturb during focus. Dock options. Restart home button."},
        {"3.33", "The tilt effect is stronger, with a Tilt strength setting (Gentle, Medium, Strong)."},
        {"3.32", "Unused apps list. A Voice button in search. Share text to Ember to save it as a note. A countdown and a habit counter under the date.\n"
                + "Icon colour, app name size, reduce motion, and tilt the picture. Open counts in an app's menu."},
        {"3.31", "Search answers without a network: \u201Cdays until dec 25\u201D, \u201Ctime in tokyo\u201D, \u201Cflip a coin\u201D, \u201Croll 2d6\u201D, \u201Crandom 1 to 100\u201D.\n"
                + "A NASA picture source (space pictures with no copyright notice).\n"
                + "Bright pictures are darkened a little so the clock stays readable (Settings, Background).\n"
                + "Pinch in on home to see all your screens.\n"
                + "A wind-down line when quiet hours start.\n"
                + "An optional update check, and this list."},
        {"3.30", "The verse and the saying of the day can come online: bible-api.com, ZenQuotes.io, or a list of your own."},
        {"3.29", "Your chosen accent colour now wins over the picture's. Starred contacts can fill the favourite people row."},
        {"3.28", "Test crash report, recent searches, screen time, quiet hours, line of the day, favourite people, accent colours, currency in search, sharing your layout."},
        {"3.27", "Crash reports can go to the developer, only if you say so."},
        {"3.26", "Search inside the guide."},
        {"3.25", "A guide to every gesture and search trick (Settings, Help and privacy)."},
        {"3.24", "Favourites and Back for pictures, Dark at night, private apps, daily app limits, clock styles, web shortcuts."},
    };

    /** Entries newer than the version given, or just the newest if none is given. */
    /** What the newest version changed, as one block of text. */
    static String latest() { return LOG[0][1]; }

    static String since(String seen) {
        StringBuilder out = new StringBuilder();
        int shown = 0;
        for (String[] e : LOG) {
            if (seen.isEmpty() ? shown >= 1 : !Update.newer(seen, e[0])) break;
            if (shown >= 6) break;
            out.append(shown == 0 ? "" : "\n\n").append("Version ").append(e[0]).append('\n').append(e[1]);
            shown++;
        }
        return out.toString();
    }

    static void show(Activity a, String seen) {
        String text = since(seen);
        if (text.isEmpty()) text = since("");
        ScrollView scroll = new ScrollView(a);
        LinearLayout col = new LinearLayout(a);
        int p = Ui.dp(a, 20);
        col.setPadding(p, Ui.dp(a, 8), p, Ui.dp(a, 8));
        TextView t = Ui.text(a, text, 14, Ui.INK);
        t.setLineSpacing(0, 1.15f);
        col.addView(t);
        scroll.addView(col);
        new AlertDialog.Builder(a, Ui.alertTheme())
                .setTitle("What's new in Ember").setView(scroll).setPositiveButton("Done", null).show();
    }
}
