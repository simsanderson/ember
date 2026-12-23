package app.ember.launcher;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.os.UserHandle;

final class AppInfo {
    ComponentName component;
    UserHandle user;
    String label, key;
    Bitmap icon;
    int color, category;
    long installed;
    java.util.List<AppInfo> inside; // set when this stands for a folder
}
