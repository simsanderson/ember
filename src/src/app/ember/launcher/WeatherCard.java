package app.ember.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** The weather card: swipe between now, the next 24 hours and ten days. */
final class WeatherCard extends LinearLayout {
    static final int REQ_LOCATION = 3;
    private static final String[] TABS = {"Now", "Hourly", "10 days"};
    private static final long FRESH = 30 * 60000L;
    private static boolean fetching;

    private final Activity a;
    private final SharedPreferences prefs;
    private final TextView place;
    private final TextView[] tabs = new TextView[3];
    private final FrameLayout body;
    int shown;
    private float downX, downY;
    private int axis; // 0 undecided, 1 sideways, 2 up and down
    private float position; // which page is in view, fractions while swiping
    private final View[] pages = new View[3];
    private android.animation.ValueAnimator slide;
    private static final List<WeatherCard> live = new java.util.ArrayList<WeatherCard>();
    /** Tells home that a new forecast is in. */
    static Runnable arrived;

    WeatherCard(Activity activity, SharedPreferences p) {
        super(activity);
        a = activity;
        prefs = p;
        setOrientation(VERTICAL);
        setPadding(Ui.dp(a, 16), Ui.dp(a, 2), Ui.dp(a, 12), Ui.dp(a, 8));
        LinearLayout top = new LinearLayout(a);
        place = Ui.text(a, "Weather", 13, Ui.DIM);
        place.setSingleLine(true);
        top.addView(place, new LayoutParams(0, -2, 1));
        for (int i = 0; i < 3; i++) {
            final int n = i;
            tabs[i] = Ui.text(a, TABS[i], 13, Ui.INK);
            tabs[i].setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 10));
            tabs[i].setOnClickListener(new OnClickListener() {
                public void onClick(View v) { show(n); }
            });
            top.addView(tabs[i]);
        }
        addView(top);
        body = new FrameLayout(a);
        addView(body, new LayoutParams(-1, 0, 1));
        body.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                body.setClipBounds(new android.graphics.Rect(0, 0, r - l, b - t));
                place();
            }
        });
        setClickable(true);
        show(0);
        if (System.currentTimeMillis() - prefs.getLong("wxTime", 0) > FRESH) update();
    }

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean fahrenheit(SharedPreferences p) {
        return p.getBoolean("wxF", "US".equals(Locale.getDefault().getCountry()));
    }

    void show(int page) {
        shown = Math.max(0, Math.min(2, page));
        for (int i = 0; i < 3; i++) tabs[i].setAlpha(i == shown ? 1 : 0.45f);
        if (slide != null) slide.cancel();
        if (body.getWidth() == 0 || !isAttachedToWindow()) {
            position = shown;
            place();
            return;
        }
        slide = android.animation.ValueAnimator.ofFloat(position, shown);
        slide.setDuration(Ui.ms(220));
        slide.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
        slide.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(android.animation.ValueAnimator v) {
                position = (Float) v.getAnimatedValue();
                place();
            }
        });
        slide.start();
    }

    /** The three pages sit side by side. */
    private void place() {
        for (int i = 0; i < 3; i++) {
            if (pages[i] == null) continue;
            float off = i - position;
            pages[i].setTranslationX(off * body.getWidth());
            pages[i].setVisibility(Math.abs(off) < 1 ? VISIBLE : INVISIBLE);
        }
    }

    private void draw() {
        place.setText(prefs.getString("wxName", "Weather"));
        body.removeAllViews();
        Forecast f = forecast(prefs);
        for (int i = 0; i < 3; i++) {
            if (!allowed(a)) {
                pages[i] = message("Tap to use your location for the forecast", new Runnable() {
                    public void run() { a.requestPermissions(new String[] {Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION); }
                });
            } else if (f == null) {
                pages[i] = message(TABS[i] + "\n" + prefs.getString("wxError", "Getting the forecast\u2026"), new Runnable() {
                    public void run() { update(); }
                });
            } else {
                pages[i] = i == 0 ? now(f) : i == 1 ? hourly(f) : daily(f);
            }
            body.addView(pages[i], new FrameLayout.LayoutParams(-1, -1));
        }
        int ahead = 0;
        if (f != null) for (Forecast.Day d : f.days) if (!d.date.isBefore(LocalDate.now())) ahead++;
        tabs[2].setText(ahead > 0 ? ahead + " days" : TABS[2]); // the National Weather Service looks about a week ahead
        for (int i = 0; i < 3; i++) tabs[i].setAlpha(i == shown ? 1 : 0.45f);
        place();
    }

    static Forecast forecast(SharedPreferences p) {
        try {
            String json = p.getString("wxJson", null);
            return json == null ? null : Forecast.parse(json);
        } catch (org.json.JSONException e) {
            return null;
        }
    }

    /** Fetches if the saved forecast is old, whether or not a card is on screen. */
    static void refresh(Activity a, SharedPreferences p) {
        if (allowed(a) && !fetching && System.currentTimeMillis() - p.getLong("wxTime", 0) > FRESH) new WeatherCard(a, p);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        live.add(this);
        draw();
    }

    @Override protected void onDetachedFromWindow() {
        live.remove(this);
        super.onDetachedFromWindow();
    }

    private static void everywhere() {
        for (WeatherCard c : live) c.draw();
        if (arrived != null) arrived.run();
    }

    private View message(String text, final Runnable tap) {
        TextView t = Ui.text(a, text, 15, Ui.INK);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { tap.run(); }
        });
        return t;
    }

    private View now(Forecast f) {
        // Shows as many lines as the card is tall enough for, never half of one.
        LinearLayout col = new LinearLayout(a) {
            @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                for (int i = 1; i < getChildCount(); i++) {
                    getChildAt(i).setVisibility(getChildAt(i).getBottom() > b - t ? INVISIBLE : VISIBLE);
                }
            }
        };
        col.setOrientation(VERTICAL);
        LinearLayout big = new LinearLayout(a);
        big.setGravity(Gravity.CENTER_VERTICAL);
        TextView temp = Ui.text(a, f.temp + "\u00B0", 46, Ui.INK);
        temp.setIncludeFontPadding(false);
        temp.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        big.addView(temp);
        TextView what = Ui.text(a, Weather.words(f.code) + "\nFeels like " + f.feels + "\u00B0", 15, Ui.INK);
        what.setPadding(Ui.dp(a, 14), 0, 0, 0);
        big.addView(what, new LayoutParams(0, -2, 1));
        big.addView(Ui.text(a, Weather.symbol(f.code, f.day), 40, Ui.ACCENT));
        col.addView(big);
        Forecast.Day d = null;
        for (Forecast.Day x : f.days) if (d == null && !x.date.isBefore(LocalDate.now())) d = x;
        if (d != null) {
            col.addView(Ui.text(a, "High " + d.high + "\u00B0   Low " + d.low + "\u00B0   Rain " + d.rain + "%", 14, Ui.INK));
        }
        col.addView(Ui.text(a, "Wind " + f.wind + (fahrenheit(prefs) ? " mph" : " km/h") + "   Humidity " + f.humidity + "%", 13, Ui.DIM));
        col.addView(Ui.text(a, "Updated " + DateFormat.getTimeFormat(a).format(new Date(prefs.getLong("wxTime", 0)))
                + "  \u00B7  " + prefs.getString("wxSource", "Open-Meteo.com"), 11, Ui.DIM));
        col.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { update(); }
        });
        return col;
    }

    private View hourly(Forecast f) {
        LinearLayout list = list();
        java.text.DateFormat clock = DateFormat.getTimeFormat(a);
        clock.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        for (Forecast.Hour h : f.hours) {
            long ms = java.time.LocalTime.parse(h.time).toSecondOfDay() * 1000L;
            row(list, clock.format(new Date(ms)), Weather.symbol(h.code, h.day), h.rain > 0 ? h.rain + "%" : "", h.temp + "\u00B0");
        }
        return (View) list.getParent();
    }

    private View daily(Forecast f) {
        LinearLayout list = list();
        for (Forecast.Day d : f.days) {
            if (d.date.isBefore(LocalDate.now())) continue; // an old forecast
            String name = d.date.equals(LocalDate.now()) ? "Today"
                    : d.date.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()) + " " + d.date.getDayOfMonth();
            row(list, name, Weather.symbol(d.code, true), d.rain > 0 ? d.rain + "%" : "", d.high + "\u00B0 / " + d.low + "\u00B0");
        }
        return (View) list.getParent();
    }

    private LinearLayout list() {
        ScrollView s = new ScrollView(a);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(VERTICAL);
        s.addView(list);
        return list;
    }

    private void row(LinearLayout list, String left, String symbol, String rain, String right) {
        LinearLayout r = new LinearLayout(a);
        r.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 3));
        r.addView(Ui.text(a, left, 14, Ui.INK), new LayoutParams(0, -2, 1.3f));
        r.addView(Ui.text(a, symbol, 14, Ui.ACCENT), new LayoutParams(0, -2, .5f));
        r.addView(Ui.text(a, rain, 13, Ui.DIM), new LayoutParams(0, -2, .8f));
        TextView t = Ui.text(a, right, 14, Ui.INK);
        t.setGravity(Gravity.END);
        r.addView(t, new LayoutParams(0, -2, 1.2f));
        list.addView(r);
    }

    /**
     * The swipe is read here, where every touch event passes whether or not a list inside takes it.
     * The pages follow the finger and settle when it lifts.
     */
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
        if (action == MotionEvent.ACTION_DOWN) {
            downX = e.getRawX();
            downY = e.getRawY();
            axis = 0;
            if (slide != null) slide.cancel();
            position = shown;
            place();
            getParent().requestDisallowInterceptTouchEvent(true);
            super.dispatchTouchEvent(e);
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE && axis == 0
                && Math.hypot(dx, dy) > ViewConfiguration.get(a).getScaledTouchSlop()) {
            // A thumb swipes in an arc, so anything flatter than about 50 degrees counts as sideways.
            if (Math.abs(dx) > Math.abs(dy) * 0.85f) {
                axis = 1;
                MotionEvent stop = MotionEvent.obtain(e);
                stop.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(stop); // no tap or list scroll from this gesture
                stop.recycle();
            } else {
                axis = 2;
                View v = pages[shown];
                if (!(v instanceof ScrollView) || !v.canScrollVertically(dy < 0 ? 1 : -1)) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }
            }
        }
        if (axis != 1) return super.dispatchTouchEvent(e);
        if (action == MotionEvent.ACTION_MOVE) {
            float to = shown - dx / Math.max(1, body.getWidth());
            if (to < 0) to *= 0.25f; // gives a little at either end
            if (to > 2) to = 2 + (to - 2) * 0.25f;
            position = to;
            place();
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            float speed = Math.abs(dx) / Math.max(1, e.getEventTime() - e.getDownTime());
            boolean turn = Math.abs(dx) > body.getWidth() * 0.22f || Math.abs(dx) > Ui.dp(a, 20) && speed > Ui.dp(a, 1) * 0.3f;
            show(turn ? shown + (dx < 0 ? 1 : -1) : shown);
        }
        return true;
    }

    /** Finds where the phone is, then asks for the forecast. */
    void update() {
        if (!allowed(a) || fetching) return;
        final LocationManager lm = (LocationManager) a.getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        for (String p : lm.getProviders(true)) {
            Location l;
            try {
                l = lm.getLastKnownLocation(p);
            } catch (SecurityException e) {
                continue;
            }
            if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
        }
        if (best != null && System.currentTimeMillis() - best.getTime() < 2 * 3600000L) {
            fetch(best.getLatitude(), best.getLongitude());
            return;
        }
        final Location old = best;
        String provider = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER : null;
        try {
            if (provider != null && Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(provider, null, a.getMainExecutor(), new java.util.function.Consumer<Location>() {
                    public void accept(Location l) { found(l != null ? l : old); }
                });
            } else if (provider != null) {
                lm.requestSingleUpdate(provider, new LocationListener() {
                    public void onLocationChanged(Location l) { found(l); }
                    public void onStatusChanged(String p, int s, Bundle b) { }
                    public void onProviderEnabled(String p) { }
                    public void onProviderDisabled(String p) { }
                }, Looper.getMainLooper());
            } else {
                found(old);
            }
        } catch (SecurityException e) {
            found(old);
        }
    }

    private void found(Location l) {
        if (l != null) {
            fetch(l.getLatitude(), l.getLongitude());
        } else {
            prefs.edit().putString("wxError", "Can't find where you are. Turn on Location, then tap.").apply();
            everywhere();
        }
    }

    private void fetch(double exactLat, double exactLon) {
        // About a kilometre is plenty for weather; nothing more precise leaves this method.
        final double lat = Math.round(exactLat * 100) / 100.0, lon = Math.round(exactLon * 100) / 100.0;
        fetching = true;
        final boolean f = fahrenheit(prefs);
        new Thread(new Runnable() {
            public void run() {
                String json = null, name = null, source = "Open-Meteo.com";
                if (prefs.getInt("wxProvider", 0) == 0 && Nws.covers(lat, lon)) { // in the US, the National Weather Service first
                    try {
                        json = Nws.fetch(lat, lon, f);
                        Forecast.parse(json);
                        source = "National Weather Service";
                    } catch (Exception e) {
                        json = null;
                    }
                }
                if (json == null) {
                    try {
                        json = Forecast.download(Forecast.url(lat, lon, f));
                        Forecast.parse(json);
                    } catch (Exception e) {
                        json = null;
                    }
                }
                if (json != null) {
                    prefs.edit().putString("wxJson", json).putString("wxSource", source).putLong("wxTime", System.currentTimeMillis()).remove("wxError").apply();
                    a.runOnUiThread(new Runnable() {
                        public void run() { everywhere(); }
                    });
                }
                try {
                    List<Address> at = new Geocoder(a).getFromLocation(lat, lon, 1);
                    if (at != null && !at.isEmpty()) name = at.get(0).getLocality();
                } catch (Exception ignored) { }
                SharedPreferences.Editor out = prefs.edit();
                if (json != null) {
                    out.putString("wxName", name == null ? "Here" : name);
                } else {
                    out.putString("wxError", "Couldn't get the forecast. Tap to try again.");
                }
                out.apply();
                fetching = false;
                a.runOnUiThread(new Runnable() {
                    public void run() { everywhere(); }
                });
            }
        }).start();
    }
}
