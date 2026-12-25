package app.ember.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.ContactsContract;
import android.telephony.PhoneNumberUtils;
import java.io.InputStream;
import java.util.Locale;

/** What you can do with one contact: call, text, chat, open, or put on the home screen. */
final class ContactSheet {
    private ContactSheet() { }

    private static final String[][] CHAT = {
        {"WhatsApp", "com.whatsapp", "https://wa.me/%s"},
        {"Signal", "org.thoughtcrime.securesms", "https://signal.me/#p/+%s"},
        {"Telegram", "org.telegram.messenger", "https://t.me/+%s"},
    };

    static String numberFor(Context c, String lookup) {
        try {
            Uri contact = ContactsContract.Contacts.lookupContact(c.getContentResolver(), Uri.parse(lookup));
            return contact == null ? null : DrawerView.numberOf(c, String.valueOf(android.content.ContentUris.parseId(contact)));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The number with its country code and no plus sign, or null if it can't be told. */
    static String international(String number) {
        String e = PhoneNumberUtils.formatNumberToE164(number, Locale.getDefault().getCountry());
        return e == null ? null : e.replace("+", "");
    }

    static void show(final Activity a, final String name, final String lookup, final Runnable pin) {
        Sheet s = new Sheet(a, name);
        final String number = numberFor(a, lookup);
        if (number != null) {
            s.item("Call", new Runnable() {
                public void run() { go(a, new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))); }
            });
            s.item("Text", new Runnable() {
                public void run() { go(a, new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))); }
            });
            final String digits = international(number);
            for (final String[] chat : CHAT) {
                if (digits == null || !installed(a, chat[1])) continue;
                s.item(chat[0], new Runnable() {
                    public void run() {
                        go(a, new Intent(Intent.ACTION_VIEW, Uri.parse(String.format(chat[2], digits))).setPackage(chat[1]));
                    }
                });
            }
        }
        s.item("Open contact", new Runnable() {
            public void run() { go(a, new Intent(Intent.ACTION_VIEW, Uri.parse(lookup))); }
        });
        if (pin != null) s.item("Add to home screen", pin);
        s.show();
    }

    private static void go(Activity a, Intent i) {
        try {
            a.startActivity(i);
        } catch (RuntimeException e) {
            android.widget.Toast.makeText(a, "Couldn't open that", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private static boolean installed(Context c, String pkg) {
        try {
            c.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** The contact's round photo, or their first letter on the accent colour. */
    static Drawable photo(Context c, String name, String lookup, int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas can = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Bitmap pic = null;
        try {
            Uri contact = ContactsContract.Contacts.lookupContact(c.getContentResolver(), Uri.parse(lookup));
            InputStream in = contact == null ? null : ContactsContract.Contacts.openContactPhotoInputStream(c.getContentResolver(), contact, false);
            if (in != null) try { pic = BitmapFactory.decodeStream(in); } finally { in.close(); }
        } catch (Exception ignored) { }
        if (pic != null) {
            Bitmap fit = Bitmap.createScaledBitmap(pic, size, size, true);
            paint.setShader(new BitmapShader(fit, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            can.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        } else {
            paint.setColor((Ui.ACCENT & 0x00FFFFFF) | 0xFF000000);
            can.drawCircle(size / 2f, size / 2f, size / 2f, paint);
            paint.setColor(0xFF1B1530);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(size * 0.46f);
            paint.setFakeBoldText(true);
            String letter = name.trim().isEmpty() ? "?" : name.trim().substring(0, 1).toUpperCase(Locale.getDefault());
            can.drawText(letter, size / 2f, size / 2f - (paint.descent() + paint.ascent()) / 2f, paint);
        }
        return new BitmapDrawable(c.getResources(), out);
    }
}
