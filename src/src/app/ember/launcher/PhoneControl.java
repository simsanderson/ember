package app.ember.launcher;

import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.provider.Settings;

/** Changes the phone's own settings, using only access the person has granted. Each step says plainly what is missing. */
final class PhoneControl {
    private PhoneControl() { }

    static final String SECURE = "android.permission.WRITE_SECURE_SETTINGS";
    static final String SERVICE = "app.ember.launcher/app.ember.launcher.LockService";
    private static final int[] SECONDS = {15, 30, 60, 120, 300, 600};
    private static final int[] FILTERS = {1, 2, 4, 3}; // all, priority, alarms only, none

    static boolean canWrite(Context c) { return Settings.System.canWrite(c); }

    static boolean dnd(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.isNotificationPolicyAccessGranted();
    }

    static boolean secure(Context c) { return c.checkSelfPermission(SECURE) == PackageManager.PERMISSION_GRANTED; }

    static boolean access() { return LockService.running != null; }

    /** Turns Ember's accessibility control on without a trip through Settings. Needs the advanced access. */
    static boolean enableAccess(Context c) {
        if (!secure(c)) return false;
        try {
            String now = Settings.Secure.getString(c.getContentResolver(), "enabled_accessibility_services");
            if (now == null) now = "";
            if (!now.contains("LockService")) now = now.isEmpty() ? SERVICE : now + ":" + SERVICE;
            Settings.Secure.putString(c.getContentResolver(), "enabled_accessibility_services", now);
            Settings.Secure.putInt(c.getContentResolver(), "accessibility_enabled", 1);
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    /** What is missing for this action, or null if it can run. */
    static String missing(Context c, String[] p, int value) {
        String need = p[6];
        if (need.equals("write") && !canWrite(c)) return "Allow \u201CModify system settings\u201D for Ember first (Settings, Phone controls)";
        if ((need.equals("dnd") || (p[0].equals("ringer") && value == 0)) && !dnd(c)) return "Allow Do not disturb access for Ember first (Settings, Phone controls)";
        if (need.equals("secure") && !secure(c)) return "This needs the advanced access (Settings, Phone controls)";
        if (need.equals("access") && !access()) return "Turn on Ember's accessibility control first (Settings, Phone controls)";
        return null;
    }

    private static String[] names(String key) {
        if (key.equals("wifi")) return new String[] {"Wi-Fi", "Wifi"};
        if (key.equals("bluetooth")) return new String[] {"Bluetooth"};
        if (key.equals("mobiledata")) return new String[] {"Mobile data", "Cellular data", "Mobile network"};
        if (key.equals("airplane")) return new String[] {"Airplane mode", "Flight mode"};
        if (key.equals("hotspot")) return new String[] {"Hotspot", "Tethering"};
        if (key.equals("nfc")) return new String[] {"NFC"};
        return new String[] {"Location"};
    }

    /** Does it, then says how it went: null for fine, or a sentence for the person. */
    static void run(Context c, Assist.Act a, LockService.Result r) {
        String[] p = Assist.phone(a.key);
        if (p == null) { r.done("I don't know that setting"); return; }
        String gap = missing(c, p, a.num);
        if (gap != null) { r.done(gap); return; }
        android.content.ContentResolver cr = c.getContentResolver();
        try {
            String k = a.key;
            if (k.equals("brightness")) {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, Math.max(1, a.num * 255 / 100));
            } else if (k.equals("autoBrightness")) {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, a.num);
            } else if (k.equals("autoRotate")) {
                Settings.System.putInt(cr, Settings.System.ACCELEROMETER_ROTATION, a.num);
            } else if (k.equals("screenTimeout")) {
                Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, SECONDS[a.num] * 1000);
            } else if (k.equals("dnd")) {
                ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).setInterruptionFilter(FILTERS[a.num]);
            } else if (k.equals("ringer")) {
                ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).setRingerMode(a.num); // 0 silent, 1 vibrate, 2 normal
            } else if (k.endsWith("Volume")) {
                AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
                int stream = k.equals("mediaVolume") ? AudioManager.STREAM_MUSIC : k.equals("ringVolume") ? AudioManager.STREAM_RING : AudioManager.STREAM_ALARM;
                am.setStreamVolume(stream, Math.round(am.getStreamMaxVolume(stream) * a.num / 100f), 0);
            } else if (k.equals("darkMode")) {
                Settings.Secure.putInt(cr, "ui_night_mode", a.num != 0 ? 2 : 1);
            } else if (k.equals("batterySaver")) {
                Settings.Global.putInt(cr, "low_power", a.num);
            } else if (k.equals("animations")) {
                for (String s : new String[] {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) {
                    Settings.Global.putFloat(cr, s, a.num != 0 ? 1f : 0f);
                }
            } else if (p[1].equals("tile")) {
                LockService.tile(names(k), a.num, r);
                return;
            } else if (k.equals("lock")) {
                if (!LockService.lock()) { r.done("Locking needs Android 9 or later"); return; }
            } else if (k.equals("screenshot")) {
                if (!LockService.global(9)) { r.done("Screenshots need Android 9 or later"); return; }
            } else if (k.equals("shade")) {
                LockService.global(4);
            } else if (k.equals("quickSettings")) {
                LockService.global(5);
            } else if (k.equals("powerMenu")) {
                LockService.global(6);
            }
            r.done(null);
        } catch (SecurityException e) {
            r.done("Android refused that. Check the access in Settings, Phone controls");
        } catch (RuntimeException e) {
            r.done("That didn't work on this phone");
        }
    }
}
