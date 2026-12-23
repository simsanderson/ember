package app.ember.launcher;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/**
 * Locks the screen, starts split screen and presses the phone's own quick-settings tiles when asked.
 * It subscribes to no events. It looks at the screen only for the moment it is asked to press a tile.
 */
public final class LockService extends AccessibilityService {
    static LockService running;
    private static final Handler main = new Handler(Looper.getMainLooper());

    interface Result { void done(String problem); }

    @Override protected void onServiceConnected() { running = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(android.content.Intent i) {
        running = null;
        return false;
    }

    static boolean split() {
        return running != null && running.performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN);
    }

    static boolean lock() {
        return android.os.Build.VERSION.SDK_INT >= 28 && running != null
                && running.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    /** One of the phone's own gestures: 4 notifications, 5 quick settings, 6 power menu, 9 screenshot. */
    static boolean global(int action) {
        if (running == null) return false;
        if (action == 9 && android.os.Build.VERSION.SDK_INT < 28) return false;
        return running.performGlobalAction(action);
    }

    /** Opens quick settings, presses the tile with one of these names if it isn't already how you want it, then goes home. */
    static void tile(final String[] names, final int want, final Result r) {
        final LockService s = running;
        if (s == null) { r.done("Turn on Ember's accessibility control first"); return; }
        s.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);
        main.postDelayed(new Runnable() {
            int tries;
            public void run() {
                AccessibilityNodeInfo root = s.getRootInActiveWindow();
                AccessibilityNodeInfo hit = root == null ? null : find(root, names, 0);
                if (hit == null) {
                    if (tries++ == 0) { // a first pull often shows only a few tiles; pull again to open them all
                        s.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);
                        main.postDelayed(this, 800);
                        return;
                    }
                    s.performGlobalAction(GLOBAL_ACTION_HOME);
                    r.done("I couldn't find the " + names[0] + " tile in quick settings. It may be named differently on this phone");
                    return;
                }
                AccessibilityNodeInfo target = hit;
                Boolean now = null;
                for (AccessibilityNodeInfo n = hit; n != null; n = n.getParent()) {
                    if (now == null && n.isCheckable()) now = n.isChecked();
                    if (n.isClickable()) { target = n; break; }
                }
                if (now == null) now = Boolean.valueOf(target.isChecked() || hit.isSelected());
                boolean unknown = !target.isCheckable() && !hit.isCheckable();
                if (unknown || want < 0 || now != (want == 1)) target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                main.postDelayed(new Runnable() {
                    public void run() {
                        s.performGlobalAction(GLOBAL_ACTION_HOME);
                        r.done(null);
                    }
                }, 600);
            }
        }, 900);
    }

    private static AccessibilityNodeInfo find(AccessibilityNodeInfo n, String[] names, int depth) {
        if (n == null || depth > 30) return null;
        CharSequence t = n.getText(), d = n.getContentDescription();
        String have = ((t == null ? "" : t) + " " + (d == null ? "" : d)).toLowerCase(java.util.Locale.ROOT);
        for (String name : names) {
            if (have.contains(name.toLowerCase(java.util.Locale.ROOT))) return n;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo hit = find(n.getChild(i), names, depth + 1);
            if (hit != null) return hit;
        }
        return null;
    }
}
