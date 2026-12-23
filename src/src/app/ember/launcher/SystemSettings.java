package app.ember.launcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Phone settings that can be found from the search bar. */
final class SystemSettings {
    // title, extra search words, action
    private static final String[][] ALL = {
        {"Wi-Fi", "wifi internet network", "android.settings.WIFI_SETTINGS"},
        {"Bluetooth", "pair headphones car", "android.settings.BLUETOOTH_SETTINGS"},
        {"Do not disturb", "dnd silence quiet mute", "android.settings.ZEN_MODE_SETTINGS"},
        {"Display", "brightness screen dark mode font", "android.settings.DISPLAY_SETTINGS"},
        {"Sound", "volume ringtone vibrate", "android.settings.SOUND_SETTINGS"},
        {"Battery saver", "power", "android.settings.BATTERY_SAVER_SETTINGS"},
        {"Apps", "uninstall applications", "android.settings.APPLICATION_SETTINGS"},
        {"Storage", "space memory", "android.settings.INTERNAL_STORAGE_SETTINGS"},
        {"Location", "gps", "android.settings.LOCATION_SOURCE_SETTINGS"},
        {"Airplane mode", "flight", "android.settings.AIRPLANE_MODE_SETTINGS"},
        {"Mobile data", "cellular roaming hotspot", "android.settings.DATA_ROAMING_SETTINGS"},
        {"Security", "lock password fingerprint", "android.settings.SECURITY_SETTINGS"},
        {"Date and time", "clock zone", "android.settings.DATE_SETTINGS"},
        {"Accessibility", "talkback text size", "android.settings.ACCESSIBILITY_SETTINGS"},
        {"NFC", "tap to pay", "android.settings.NFC_SETTINGS"},
        {"VPN", "private network", "android.settings.VPN_SETTINGS"},
        {"Language", "keyboard locale", "android.settings.LOCALE_SETTINGS"},
        {"About phone", "version software model", "android.settings.DEVICE_INFO_SETTINGS"},
        {"All settings", "phone settings", "android.settings.SETTINGS"},
    };

    /** The names of every page, for telling a model which ones exist. */
    static List<String> titles() {
        List<String> out = new ArrayList<String>();
        for (String[] s : ALL) out.add(s[0]);
        return out;
    }

    /** {title, action} for a page named the way a person or model would, or null. */
    static String[] find(String name) {
        String n = name.trim().toLowerCase(Locale.ROOT);
        if (n.isEmpty()) return null;
        for (String[] s : ALL) if (s[0].toLowerCase(Locale.ROOT).equals(n)) return new String[] {s[0], s[2]};
        for (String[] s : ALL) if ((" " + s[0].toLowerCase(Locale.ROOT) + " " + s[1]).contains(" " + n)) return new String[] {s[0], s[2]};
        return null;
    }

    /** @return {title, action} pairs whose title or words start with the query. */
    static List<String[]> search(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<String[]> out = new ArrayList<String[]>();
        if (q.length() < 2) return out;
        for (String[] s : ALL) {
            String words = " " + s[0].toLowerCase(Locale.ROOT) + " " + s[1];
            if (words.contains(" " + q) && out.size() < 3) out.add(new String[] {s[0], s[2]});
        }
        return out;
    }
}
