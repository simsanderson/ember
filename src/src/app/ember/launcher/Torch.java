package app.ember.launcher;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/** The flashlight. Turning it on needs no camera permission. */
final class Torch {
    private static boolean on, watching;

    static void toggle(Context c) {
        CameraManager m = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
        try {
            watch(m);
            for (String id : m.getCameraIdList()) {
                Boolean flash = m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (flash != null && flash) {
                    m.setTorchMode(id, !on);
                    on = !on;
                    return;
                }
            }
            Toast.makeText(c, "This phone has no flashlight", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(c, "The flashlight is in use", Toast.LENGTH_SHORT).show();
        }
    }

    /** Stays right when the flashlight is switched elsewhere. */
    private static void watch(CameraManager m) {
        if (watching) return;
        watching = true;
        m.registerTorchCallback(new CameraManager.TorchCallback() {
            @Override public void onTorchModeChanged(String id, boolean enabled) { on = enabled; }
        }, new Handler(Looper.getMainLooper()));
    }
}
