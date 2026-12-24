package app.ember.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

/** The name of the Wi-Fi network the phone is on. Android only tells apps that hold the precise location permission. */
final class Wifi {
    private Wifi() { }

    static final String PERMISSION = "android.permission.ACCESS_FINE_LOCATION";

    static boolean allowed(Context c) { return c.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED; }

    /** The network's name, or "" when not on Wi-Fi or not allowed to know. */
    @SuppressWarnings("deprecation")
    static String current(Context c) {
        if (!allowed(c)) return "";
        try {
            WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            WifiInfo i = w == null ? null : w.getConnectionInfo();
            String s = i == null ? "" : i.getSSID();
            if (s == null || s.equals("<unknown ssid>") || s.equals("0x")) return "";
            if (s.length() > 1 && s.startsWith("\"") && s.endsWith("\"")) s = s.substring(1, s.length() - 1);
            return s;
        } catch (RuntimeException e) {
            return "";
        }
    }
}
