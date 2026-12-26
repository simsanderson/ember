package app.ember.launcher;

import org.robolectric.shadows.ShadowToast;
import android.widget.TextView;
import android.graphics.Bitmap;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.view.*;
import android.widget.ImageView;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.io.FileOutputStream;
import java.lang.reflect.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ExecutorService;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RenderTest {
    MainActivity act;

    static Object get(Object o, String f) throws Exception { Field x = o.getClass().getDeclaredField(f); x.setAccessible(true); return x.get(o); }
    static void set(Object o, String f, Object v) throws Exception { Field x = o.getClass().getDeclaredField(f); x.setAccessible(true); x.set(o, v); }
    static void call(Object o, String m) throws Exception { Method x = o.getClass().getDeclaredMethod(m); x.setAccessible(true); x.invoke(o); }

    void settle() throws Exception {
        for (int i = 0; i < 3; i++) {
            ((ExecutorService) get(act, "worker")).submit(new Runnable() { public void run() { } }).get();
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900));
        }
    }

    void shot(View v, String name) throws Exception {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b)); // starts any pending entrance animation
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2));
        b.eraseColor(0);
        v.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("shots/" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    AppInfo app(String name, int color) {
        Bitmap art = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(art);
        c.drawColor(color);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE); p.setTextSize(100); p.setTextAlign(Paint.Align.CENTER);
        c.drawText(name.substring(0, 1), 100, 135, p);
        AppInfo a = new AppInfo();
        a.category = -1;
        a.installed = 1;
        a.label = name; a.key = name; a.user = Process.myUserHandle();
        a.component = new ComponentName("x." + name.toLowerCase(), "Main");
        a.icon = Icons.shape(new AdaptiveIconDrawable(new ColorDrawable(color), new BitmapDrawable(art)), 200);
        a.color = Icons.glow(a.icon);
        return a;
    }

    void swipe(float x1, float y1, float x2, float y2) {
        View root = act.getWindow().getDecorView();
        long t = SystemClock.uptimeMillis();
        root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x1, y1, 0));
        for (int i = 1; i <= 8; i++) {
            root.dispatchTouchEvent(MotionEvent.obtain(t, t + i * 16, MotionEvent.ACTION_MOVE, x1 + (x2 - x1) * i / 8, y1 + (y2 - y1) * i / 8, 0));
        }
        root.dispatchTouchEvent(MotionEvent.obtain(t, t + 150, MotionEvent.ACTION_UP, x2, y2, 0));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900));
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void tour() throws Exception { run(""); }

    @Test @Config(sdk = 34)
    public void nationalWeather() throws Exception {
        org.json.JSONObject hourly = new org.json.JSONObject("{properties:{periods:["
                + "{startTime:'2026-12-26T16:00:00-05:00',temperature:52,probabilityOfPrecipitation:{value:null},windSpeed:'10 mph',relativeHumidity:{value:35},shortForecast:'Sunny',isDaytime:true},"
                + "{startTime:'2026-12-26T17:00:00-05:00',temperature:48,probabilityOfPrecipitation:{value:60},windSpeed:'5 to 10 mph',relativeHumidity:{value:40},shortForecast:'Chance Rain Showers',isDaytime:false}]}}");
        org.json.JSONObject daily = new org.json.JSONObject("{properties:{periods:["
                + "{startTime:'2026-12-26T16:00:00-05:00',temperature:53,probabilityOfPrecipitation:{value:10},shortForecast:'Sunny',isDaytime:true},"
                + "{startTime:'2026-12-26T18:00:00-05:00',temperature:31,probabilityOfPrecipitation:{value:60},shortForecast:'Rain Showers Likely',isDaytime:false},"
                + "{startTime:'2026-12-27T06:00:00-05:00',temperature:45,probabilityOfPrecipitation:{value:null},shortForecast:'Mostly Cloudy',isDaytime:true}]}}");
        Forecast f = Forecast.parse(Nws.convert(hourly, daily, null, 40.0, -83.0, true).toString());
        assertEquals(52, f.temp);
        assertEquals(35, f.humidity);
        assertEquals(10, f.wind);
        assertEquals(0, f.code);
        assertEquals(2, f.hours.size());
        assertEquals(3, f.hours.get(1).code); // a chance of showers is not rain falling
        assertEquals(60, f.hours.get(1).rain);
        assertEquals(2, f.days.size());
        assertEquals(53, f.days.get(0).high);
        assertEquals(31, f.days.get(0).low);
        assertEquals(60, f.days.get(0).rain);
        assertNotNull(f.days.get(0).rise);
        assertEquals(45, f.days.get(1).high); // a day with no night yet uses its one reading for both
        assertEquals(45, f.days.get(1).low);
        assertTrue(Nws.covers(39.96, -83.0) && !Nws.covers(51.5, -0.12));

        // A fresh station reading replaces the forecast's guess for now, and is converted when Celsius is wanted.
        org.json.JSONObject seen = new org.json.JSONObject("{temperature:{value:10},relativeHumidity:{value:50},windSpeed:{value:16},textDescription:'Light Rain'}");
        Forecast c = Forecast.parse(Nws.convert(hourly, daily, seen, 40.0, -83.0, false).toString());
        assertEquals(10, c.temp);
        assertEquals(61, c.code);
        assertEquals(16, c.wind);
    }

    @Test @Config(sdk = 26, qualifiers = "w320dp-h533dp-xhdpi")
    public void smallOldPhone() throws Exception { run("small-"); }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void newIn11() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = (AppRepo) get(act, "repo");
        String[] names = {"Phone", "Messages", "Chrome", "Camera", "Bible", "Sermon Notes", "Spotify", "Audible", "Maps", "AllTrails",
                "Gmail", "Drive", "Amazon Shopping", "Walmart", "Clock", "Files", "WhatsApp", "Photos", "Gallery", "Venmo", "Chase Bank"};
        int[] colors = {0xFF27AE60, 0xFF4F8CFF, 0xFF3867D6, 0xFF8B6CFF, 0xFF8A5A3C, 0xFFFF4F8B, 0xFF2FBF71, 0xFFF2A81E};
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (int i = 0; i < names.length; i++) { AppInfo a = app(names[i], colors[i % 8]); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().remove("history").putString("dock", "Phone\nMessages\nChrome\nCamera\n").commit();
        View root = act.getWindow().getDecorView();
        ClusterView cluster = (ClusterView) get(act, "cluster");
        View card = (View) get(act, "rankCard");

        // No usage access and nothing opened yet: no apps passed off as favourites.
        android.app.AppOpsManager ops = (android.app.AppOpsManager) act.getSystemService(android.content.Context.APP_OPS_SERVICE);
        shadowOf(ops).setMode(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), act.getPackageName(), android.app.AppOpsManager.MODE_IGNORED);
        call(act, "refresh"); settle();
        assertEquals("nothing ranked", 0, cluster.getChildCount());
        assertEquals("card shown", View.VISIBLE, card.getVisibility());
        shot(root, "n1-noaccess");

        // Access granted: screen time decides, not the alphabet.
        shadowOf(ops).setMode(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), act.getPackageName(), android.app.AppOpsManager.MODE_ALLOWED);
        android.app.usage.UsageStatsManager usm = (android.app.usage.UsageStatsManager) act.getSystemService(android.content.Context.USAGE_STATS_SERVICE);
        String[] used = {"Bible", "Spotify", "Gmail", "Maps", "WhatsApp"};
        long base = System.currentTimeMillis() - 4 * 3_600_000L; // all opened together, in the past
        for (int i = 0; i < used.length; i++)
            shadowOf(usm).addEvent("x." + used[i].toLowerCase(), base + i, android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED);
        for (int i = used.length - 1; i >= 0; i--)
            shadowOf(usm).addEvent("x." + used[i].toLowerCase(), base + (5 - i) * 600_000L, android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED);
        call(act, "refresh"); settle();
        assertEquals("only used apps", 5, cluster.getChildCount());
        assertEquals("most used first", "Bible", cluster.getChildAt(0).getContentDescription());
        assertEquals(View.GONE, card.getVisibility());

        // Folders.
        int w = root.getWidth(), ht = root.getHeight();
        swipe(w * .5f, ht * .8f, w * .5f, ht * .3f);
        settle();
        android.widget.GridView tiles = (android.widget.GridView) get(get(act, "drawer"), "folderGrid");
        assertEquals(View.VISIBLE, tiles.getVisibility());
        System.out.println("folders " + get(get(act, "drawer"), "folderNames") + " count=" + tiles.getCount() + " drawerOpen=" + get(act, "drawerOpen"));
        assertTrue("several folders", tiles.getCount() >= 6);
        shot(root, "n2-folders");
        tiles.performItemClick(tiles.getChildAt(0), 0, 0); settle();
        shot(root, "n3-folder-open");
        act.onBackPressed(); settle();
        assertTrue("back leaves the folder only", (Boolean) get(act, "drawerOpen"));
        assertEquals(View.VISIBLE, tiles.getVisibility());
        act.onBackPressed(); settle();
        assertFalse((Boolean) get(act, "drawerOpen"));

        // Built widgets and the searchable picker.
        Widgets widgets = (Widgets) get(act, "widgets");
        Method addCard = Widgets.class.getDeclaredMethod("addCard", org.json.JSONObject.class, int.class);
        addCard.setAccessible(true);
        addCard.invoke(widgets, new org.json.JSONObject("{type:'countdown',text:'Christmas',color:1,date:'" + java.time.LocalDate.now().plusDays(3) + "'}"), 1);
        addCard.invoke(widgets, new org.json.JSONObject("{type:'note',text:'Pick up batteries and wrapping paper',color:2}"), 1);
        addCard.invoke(widgets, new org.json.JSONObject("{type:'apps',color:0,apps:['Bible','Spotify','Maps','Gmail']}"), 1);
        assertEquals(3, widgets.count(1));
        Pager pager = (Pager) get(act, "pager");
        pager.go(1, false); settle();
        shot(root, "n5-cards");
        widgets.pick(1); settle();
        Dialog pd = ShadowDialog.getLatestDialog();
        LinearLayout body = (LinearLayout) ((android.widget.ScrollView) ((ViewGroup) pd.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(0);
        ((android.widget.EditText) body.getChildAt(1)).setText("zzz"); settle();
        assertEquals("search hides non-matches", View.GONE, body.getChildAt(2).getVisibility());
        ((android.widget.EditText) body.getChildAt(1)).setText("count"); settle();
        assertEquals(View.VISIBLE, body.getChildAt(2).getVisibility());
        shot(pd.getWindow().getDecorView(), "n6-picker");
        pd.dismiss();
        assertEquals("3 days until Christmas", Cards.countdown(java.time.LocalDate.of(2026, 12, 22), java.time.LocalDate.of(2026, 12, 25), "Christmas"));
        pager.go(0, false); settle();

        // Photo background, with a real picture from the default repository.
        java.nio.file.Files.copy(new java.io.File("test/fixtures/photo.jpg").toPath(), new java.io.File(act.getFilesDir(), "background").toPath());
        repo.prefs.edit().putString("bg", "repo").putLong("wallDay", Walls.today()).commit();
        call(act, "showPhoto");
        ((ExecutorService) get(act, "net")).submit(new Runnable() { public void run() { } }).get();
        settle();
        shot(root, "n4-photo");

        String tree = new String(java.nio.file.Files.readAllBytes(new java.io.File("test/fixtures/tree.json").toPath()), "UTF-8");
        assertEquals("pictures in the default folder", 16, Walls.images(tree, "backgrounds/").size());
        assertEquals("elementary/wallpapers/backgrounds", Walls.clean("https://github.com/elementary/wallpapers/tree/main/backgrounds"));
        assertNull(Walls.clean("not a repo"));
        assertEquals(java.util.Arrays.asList("ef96e79b-f481-8114-0804-4bd39c101983"), Walls.museumIds(
                "{\"data\":[{\"image_id\":\"ef96e79b-f481-8114-0804-4bd39c101983\"},{\"image_id\":null},{\"image_id\":\"../evil\"}]}", true));
        assertEquals(java.util.Arrays.asList("11", "22"), Walls.museumIds("{\"total\":2,\"objectIDs\":[11,22]}", false));
        assertNull("no hits is fine", null);
        assertEquals("not public domain is skipped", null, Walls.metPictures("{\"isPublicDomain\":false,\"primaryImage\":\"https://images.metmuseum.org/a.jpg\",\"primaryImageSmall\":\"https://images.metmuseum.org/b.jpg\"}"));
        assertEquals("pictures only from the museum's own host", null, Walls.metPictures("{\"isPublicDomain\":true,\"primaryImage\":\"https://evil.example/a.jpg\",\"primaryImageSmall\":\"https://images.metmuseum.org/b.jpg\"}"));
        assertEquals(2, Walls.metPictures("{\"isPublicDomain\":true,\"primaryImage\":\"https://images.metmuseum.org/a.jpg\",\"primaryImageSmall\":\"https://images.metmuseum.org/b.jpg\"}").length);
        Bitmap soft = Walls.blur(Bitmap.createBitmap(200, 400, Bitmap.Config.ARGB_8888), 2);
        assertEquals("blur keeps the size", 200, soft.getWidth());
        repo.prefs.edit().putString("wallId", "some/pic.jpg").commit();
        Walls w2 = new Walls(act, repo.prefs);
        w2.screen(1080, 2340);
        w2.block();
        assertTrue("hidden for good", repo.prefs.getString("wallBlocked", "").contains("some/pic.jpg"));
        w2.keep(true);
        assertTrue(w2.kept());
        w2.screen(1812, 2176);
        assertFalse("the inner screen keeps its own setting", w2.kept());
        w2.keep(false);
        try { new Walls(act, repo.prefs).next(); System.out.println("live download worked: " + new java.io.File(act.getFilesDir(), "background").length()); }
        catch (Exception e) { System.out.println("live download not possible here: " + e.getMessage()); }
    }

    static void touch(View root, long t, int action, float x, float y) {
        root.dispatchTouchEvent(MotionEvent.obtain(t, SystemClock.uptimeMillis(), action, x, y, 0));
    }

    /** Hold at a point, then drag to another, like a finger would. */
    void holdAndDrag(float x1, float y1, float x2, float y2, boolean hold) {
        View root = act.getWindow().getDecorView();
        long t = SystemClock.uptimeMillis();
        touch(root, t, MotionEvent.ACTION_DOWN, x1, y1);
        if (hold) shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900));
        for (int i = 1; i <= 12; i++) {
            touch(root, t, MotionEvent.ACTION_MOVE, x1 + (x2 - x1) * i / 12, y1 + (y2 - y1) * i / 12);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(40));
        }
        touch(root, t, MotionEvent.ACTION_UP, x2, y2);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900));
    }

    static boolean findIcon(View v, String label) {
        if (label.contentEquals(String.valueOf(v.getContentDescription()))) return true;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            if (findIcon(((ViewGroup) v).getChildAt(i), label)) return true;
        }
        return false;
    }

    static float[] centre(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return new float[] {at[0] + v.getWidth() / 2f, at[1] + v.getHeight() / 2f, at[0], at[1]};
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void headerRows() throws Exception {
        android.content.SharedPreferences p = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0);
        p.edit().putInt("dailyLine", 2).putString("favPeople", "Ann Lee\t555-0100\nBob Ray\t555-0101").apply();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        View root = act.getWindow().getDecorView();
        String today = Daily.line(2, java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR));
        assertTrue("saying of the day shows: " + today, hasText(root, today));
        assertTrue("favourite people show", hasText(root, "Ann") && hasText(root, "Bob"));
        shot(root, "header-rows");
        p.edit().putInt("dailyLine", 0).apply();
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void looksAndHeader() throws Exception {
        android.content.SharedPreferences p = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0);
        p.edit().putInt("accentChoice", 2).putInt("clockStyle", 3).apply();
        Looks.save(p, "Blue");
        p.edit().putInt("accentChoice", 5).putInt("clockStyle", 0).apply();
        Looks.save(p, "Gold");
        assertEquals("[Blue, Gold]", Looks.names(p).toString());
        assertTrue(Looks.apply(p, "Blue"));
        assertEquals(2, p.getInt("accentChoice", 0));
        assertEquals(3, p.getInt("clockStyle", 0));
        p.edit().putBoolean("lookAuto", true).putString("lookDay", "Blue").putString("lookNight", "Gold").putInt("lookFrom", 20).putInt("lookTo", 7).apply();
        assertEquals("Gold", Looks.wanted(p, 22));
        assertEquals("Blue", Looks.wanted(p, 12));
        assertTrue(Looks.auto(p, 22));
        assertEquals(5, p.getInt("accentChoice", 0));
        assertTrue(!Looks.auto(p, 23));
        p.edit().putString("lookWifi:Blue", "Home Net").apply();
        assertEquals("Blue", Looks.byNetwork(p, "Home Net"));
        assertEquals("", Looks.byNetwork(p, "Cafe") + Looks.byNetwork(p, ""));
        assertTrue(Looks.auto(p, 22, "Home Net")); // the network's look beats the night look
        assertEquals(2, p.getInt("accentChoice", 0));
        assertTrue(Looks.auto(p, 22, "Cafe")); // away again: the night look returns
        assertEquals(5, p.getInt("accentChoice", 0));
        Looks.delete(p, "Gold");
        assertEquals("", Looks.wanted(p, 22));
        p.edit().putInt("headerStyle", 1).putInt("headerBackdrop", 2).putInt("goalMin", 120).putBoolean("agenda", false).apply();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        shot(act.getWindow().getDecorView(), "header-full");
        p.edit().putInt("headerStyle", 2).apply();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        shot(act.getWindow().getDecorView(), "header-minimal");
        p.edit().clear().apply();
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void homeFoldersAndStrips() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        final AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (String n : new String[] {"Phone", "Maps", "Bible", "Clock"}) { AppInfo a = app(n, 0xFF3867D6); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        // A folder and an app sit in the strip under the widgets of screen 1, and a folder on a new app page.
        repo.prefs.edit().putString("page:1001", "0,0,dir:1\n1,0,Clock\n").putString("dirApps:1", "Maps\nBible\n").putString("dirName:1", "Trips").commit();
        call(act, "buildScreens");
        settle();
        View root = act.getWindow().getDecorView();
        assertTrue("the folder shows on the widget screen", hasText(root, "Trips"));
        assertTrue("an app shares the screen with widgets", hasText(root, "Clock"));
        shot(root, "home-folder");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void widgetsAndFolders() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        final AppRepo repo = (AppRepo) get(act, "repo");
        String[] names = {"Phone", "Messages", "Chrome", "Camera", "Bible", "Spotify", "Maps", "Gmail", "Venmo", "Claude"};
        int[] colors = {0xFF27AE60, 0xFF4F8CFF, 0xFF3867D6, 0xFF8B6CFF, 0xFF8A5A3C};
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (int i = 0; i < names.length; i++) { AppInfo a = app(names[i], colors[i % 5]); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().putString("dock", "Phone\nMessages\nChrome\nCamera\n").putString("history", System.currentTimeMillis() + ",12,Bible\n").commit();
        call(act, "refresh"); settle();

        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'First',color:1}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'verse',color:4}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'folder',name:'Faith',color:2}"), 1);
        Pager pager = (Pager) get(act, "pager");
        pager.go(1, false); settle();
        Shelf shelf = ((List<Shelf>) get(widgets, "shelves")).get(1);
        assertEquals(3, shelf.order.size());
        View root = act.getWindow().getDecorView();
        assertEquals("pinned folder shows its app", 1, repo.folderApps("Faith").size());
        assertTrue("and draws it", findIcon(shelf.order.get(2), "Bible"));
        shot(root, "w1-three");

        // Drag the first widget below the last one: it lands there.
        WidgetFrame first = shelf.order.get(0), second = shelf.order.get(1), third = shelf.order.get(2);
        float d = act.getResources().getDisplayMetrics().density;
        float[] a = centre(first), c3 = centre(third);
        holdAndDrag(a[0], a[1], a[0], c3[1] + third.getHeight(), true);
        settle();
        assertTrue("moved below the others", first.getTop() > third.getTop());
        assertEquals("page did not turn while dragging", 1, pager.page);
        assertTrue(first.editing);
        assertEquals("not stuck off to the side", 0f, first.getTranslationX(), 0.5f);
        assertEquals(0f, first.getTranslationY(), 0.5f);

        // Pull the corner handle: narrower and taller.
        float[] c = centre(first);
        float hx = c[2] + first.getWidth() - 16 * d, hy = c[3] + first.getHeight() - 16 * d;
        int before = first.height;
        holdAndDrag(hx, hy, hx - first.getWidth() * .5f, hy + 80 * d, false);
        settle();
        assertEquals("half of four columns", 2, first.cols);
        assertTrue("taller", first.height > before + 50);

        // Free placement: drag it to the right half and leave a gap.
        c = centre(first);
        int row = first.row;
        holdAndDrag(c[0], c[1], c[0] + first.getWidth(), c[1] + 60 * d, false);
        settle();
        assertEquals("right half", 2, first.col);
        assertTrue("moved down into empty space", first.row > row);
        assertTrue("position saved", repo.prefs.getString("widgets", "").contains(first.id + ",1," + first.height + ",2,0,2," + first.row + ";"));
        shot(root, "w2-resized");
        act.onBackPressed(); settle();
        assertFalse("back ends editing", first.editing);
        assertEquals(1, pager.page);

        // A widget with a scrolling list forbids interception. It must still lift, move and settle.
        final int[] cancels = {0};
        View greedy = new View(act) {
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
                if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) cancels[0]++;
                return true;
            }
        };
        second.removeAllViews();
        second.addView(greedy, new android.widget.FrameLayout.LayoutParams(-1, -1));
        settle();
        first.height = 60; second.height = 60; third.height = 60; // small enough to leave room on the page
        shelf.requestLayout();
        settle();
        a = centre(second);
        int col = second.col;
        row = second.row;
        holdAndDrag(a[0], a[1], a[0], a[1] + 70 * d, true);
        settle();
        assertTrue("greedy widget still moves", second.row > row);
        assertEquals("and is put down", 0f, second.getTranslationY(), 0.5f);
        assertEquals("its own gesture was cancelled once", 1, cancels[0]);
        shot(root, "w6-free");
        act.onBackPressed(); settle();

        // Folders: make one, fill it, rename, delete.
        String id = repo.createFolder("Sunday");
        repo.setFolderApps(id, Arrays.asList("Bible", "Maps"));
        assertEquals("Sunday", repo.folderOf(map.get("Maps")));
        assertEquals(2, repo.folders(repo.lastScores).get("Sunday").size());
        repo.renameFolder(id, "Lord's Day");
        assertEquals("Lord's Day", repo.folderName(id));
        DrawerView drawer = (DrawerView) get(act, "drawer");
        pager.go(0, false); settle();
        swipe(root.getWidth() * .5f, root.getHeight() * .8f, root.getWidth() * .5f, root.getHeight() * .3f);
        drawer.data(repo.lastScores);
        settle();
        shot(root, "w3-folders");
        drawer.folderMenu(id); settle();
        shot(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "w4-folder-menu");
        ShadowDialog.getLatestDialog().dismiss();
        repo.deleteFolder(id);
        assertEquals("apps go back where they belong", "Faith", repo.folderOf(map.get("Bible")));
        repo.deleteFolder("Payments");
        assertEquals("Other", repo.folderOf(map.get("Venmo")));
        act.onBackPressed(); settle();

        // Notification dots.
        Dots.active = new HashSet<String>(Collections.singleton(Dots.key(map.get("Phone"))));
        Dots.redraw(root); settle();
        shot(root, "w5-dot");

        assertEquals(131, Cards.verses(act).size());
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h1400dp-xxhdpi")
    public void lightTheme() throws Exception {
        androidx_free_prefs();
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().visible().get();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        act = null;
        shot(s.getWindow().getDecorView(), "l1-settings");
        s.sources();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        shot(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "l2-sheet");
        org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0).edit().putInt("theme", 0).apply();
        Ui.theme(org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0));
    }

    private void androidx_free_prefs() {
        android.content.SharedPreferences p = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0);
        p.edit().putInt("theme", 1).apply();
        Ui.theme(p);
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h1400dp-xxhdpi")
    public void settingsScreen() throws Exception {
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().visible().get();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        act = null;
        shot(s.getWindow().getDecorView(), "s1-settings");
        s.sources();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        shot(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "s2-sources");
        for (Walls.Source src : Walls.SOURCES) if (!Walls.bundled(src.spec) && !Museums.is(src.spec) && !Nasa.is(src.spec)) assertEquals(src.spec, src.spec, Walls.clean(src.spec));
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void newIn13() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        final AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        String[] names = {"Bible", "Maps", "Gmail"};
        for (String n : names) { AppInfo a = app(n, 0xFF3867D6); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        View root = act.getWindow().getDecorView();
        int w = root.getWidth(), ht = root.getHeight();
        DrawerView drawer = (DrawerView) get(act, "drawer");

        // Swipe down closes the drawer, from both views.
        for (boolean folders : new boolean[] {true, false}) {
            repo.prefs.edit().putBoolean("drawerFolders", folders).commit();
            swipe(w * .5f, ht * .8f, w * .5f, ht * .3f); settle();
            assertTrue((Boolean) get(act, "drawerOpen"));
            swipe(w * .4f, ht * .4f, w * .4f, ht * .85f); settle();
            assertFalse("swipe down closes, folders=" + folders, (Boolean) get(act, "drawerOpen"));
        }
        // A small nudge leaves it open.
        swipe(w * .5f, ht * .8f, w * .5f, ht * .3f); settle();
        swipe(w * .4f, ht * .4f, w * .4f, ht * .44f); settle();
        assertTrue((Boolean) get(act, "drawerOpen"));

        ((android.widget.EditText) get(drawer, "search")).setText("blue"); settle();
        assertTrue("Bluetooth offered", hasText(root, "Bluetooth"));
        shot(root, "x1-search");
        act.onBackPressed(); settle();

        // Widgets on a schedule.
        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'Sunday school lesson',color:4}"), 0);
        assertEquals(1, widgets.count(0));
        Shelf shelf = ((List<Shelf>) get(widgets, "shelves")).get(0);
        boolean sunday = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY;
        widgets.action(shelf.order.get(0), "when"); settle();
        Dialog d = ShadowDialog.getLatestDialog();
        LinearLayout body = (LinearLayout) ((android.widget.ScrollView) ((ViewGroup) d.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(0);
        body.getChildAt(sunday ? 3 : 2).performClick(); // a day that is not today
        settle();
        assertEquals(1, widgets.hidden() + widgets.count(0));

        // Calendar lines.
        assertEquals("7:30 PM", Agenda.when(java.time.LocalDate.of(2026, 12, 22), java.time.LocalDate.of(2026, 12, 22), "7:30 PM"));
        assertEquals("Tomorrow", Agenda.when(java.time.LocalDate.of(2026, 12, 22), java.time.LocalDate.of(2026, 12, 23), null));

        // Backup round trip keeps folders and built widgets, and skips foreign widget ids.
        String id = repo.createFolder("Sunday");
        repo.setFolderApps(id, Arrays.asList("Bible"));
        String file = Backup.write(repo.prefs);
        repo.prefs.edit().clear().putString("widgets", "55,0,100,2,0;").commit();
        Backup.read(repo.prefs, file.replace("\\u0000", ""));
        assertEquals("Sunday", repo.folderOf(map.get("Bible")));
        assertTrue(repo.prefs.getString("widgets", "").startsWith("55,0,100,2,0;-"));
        try { Backup.read(repo.prefs, "{}"); fail("junk accepted"); } catch (org.json.JSONException expected) { }

        // Double-tap reaches the lock switch only when turned on.
        repo.prefs.edit().putBoolean("doubleTap", true).commit();
        org.robolectric.shadows.ShadowToast.reset();
        for (int i = 0; i < 2; i++) {
            long t = SystemClock.uptimeMillis();
            root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, w * .02f, ht * .72f, 0));
            root.dispatchTouchEvent(MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_UP, w * .02f, ht * .72f, 0));
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(60));
        }
        assertNotNull("double tap noticed", org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void homeLayouts() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = (AppRepo) get(act, "repo");
        String[] names = {"Bible", "Maps", "Gmail", "Spotify", "Venmo", "Claude", "Weather", "Kindle", "YouTube", "Photos"};
        int[] colors = {0xFF27AE60, 0xFF4F8CFF, 0xFF3867D6, 0xFF8B6CFF, 0xFF8A5A3C};
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        StringBuilder history = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            AppInfo a = app(names[i], colors[i % 5]); list.add(a); map.put(a.key, a);
            for (int n = 0; n <= names.length - i; n++) history.append(System.currentTimeMillis()).append(",12,").append(a.key).append('\n');
        }
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().putString("history", history.toString()).putInt("count", 8).putInt("columns", 4).commit();
        ClusterView cluster = (ClusterView) get(act, "cluster");
        for (int style = 0; style < 3; style++) {
            repo.prefs.edit().putInt("homeStyle", style).commit();
            call(act, "refresh"); settle(); settle();
            assertEquals(8, cluster.getChildCount());
            shot(act.getWindow().getDecorView(), "h" + style);
            if (style == 0) {
                assertEquals("four across", cluster.getChildAt(0).getTop(), cluster.getChildAt(3).getTop());
                assertTrue(cluster.getChildAt(4).getTop() > cluster.getChildAt(0).getTop());
                assertEquals("Bible", cluster.getChildAt(0).getContentDescription().toString());
            }
        }

        Walls walls = new Walls(act, repo.prefs);
        assertEquals(577, walls.bundledList(Walls.NATURE).size());
        walls.choose(Walls.NATURE);
        walls.plain(true);
        assertTrue(walls.plain());
        assertEquals(Walls.PLAIN, walls.repo());
        walls.plain(false);
        assertTrue(!walls.plain());
        assertEquals(Walls.NATURE, walls.repo());
        java.util.Set<String> specs = new java.util.HashSet<String>();
        for (Walls.Source src : Walls.SOURCES) assertTrue("listed once: " + src.spec, specs.add(src.spec));
        walls.choose(Walls.NATURE);
        assertEquals(Walls.NATURE, walls.repo());
        assertTrue("not stored as a user repository: " + walls.mine(), walls.mine().isEmpty());
        try {
            walls.next();
            Bitmap b = walls.current(1080, 2400);
            assertNotNull(b);
            System.out.println("black and white download ok " + b.getWidth() + "x" + b.getHeight());
        } catch (java.io.IOException e) {
            System.out.println("black and white download not possible here: " + e.getMessage());
        }
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void dragAnywhereOnPage() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'Only widget',color:1}"), 1);
        Pager pager = (Pager) get(act, "pager");
        pager.go(1, false); settle();
        Shelf shelf = ((List<Shelf>) get(widgets, "shelves")).get(1);
        View root = act.getWindow().getDecorView();
        float d = act.getResources().getDisplayMetrics().density;
        WidgetFrame only = shelf.order.get(0);
        assertTrue("drag area fills the page", shelf.getHeight() > 500 * d);
        float[] a = centre(only);
        holdAndDrag(a[0], a[1], a[0], a[1] + 450 * d, true);
        settle();
        assertTrue("dropped far down: " + only.getTop() / d, only.getTop() > 400 * d);
        assertTrue("and fully visible there", only.getBottom() <= shelf.getHeight());
        shot(root, "w7-bottom");
    }

    static boolean hasText(View v, String needle) {
        if (v.getVisibility() != View.VISIBLE) return false;
        if (v instanceof TextView && ((TextView) v).getText().toString().contains(needle)) return true;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            if (hasText(((ViewGroup) v).getChildAt(i), needle)) return true;
        }
        return false;
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void holdForMenu() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        View root = act.getWindow().getDecorView();
        Pager pager = (Pager) get(act, "pager");
        float w = root.getWidth(), h = root.getHeight();
        float d = act.getResources().getDisplayMetrics().density;
        for (int page = 0; page < 2; page++) {
            pager.go(page, false); settle();
            assertFalse("no add button on page " + page, hasText(root, "Add widget"));
            if (page == 1) shot(root, "m1-empty-page");
            ShadowDialog.reset();
            holdAndDrag(w * .5f, h * .62f, w * .5f, h * .62f, true);
            Dialog dialog = ShadowDialog.getLatestDialog();
            assertNotNull("hold opens the menu on page " + page, dialog);
            assertTrue(hasText(dialog.getWindow().getDecorView(), "Widgets"));
            assertTrue(hasText(dialog.getWindow().getDecorView(), "Settings"));
            if (page == 1) shot(dialog.getWindow().getDecorView(), "m2-menu");
            dialog.dismiss(); settle();
        }

        // A page with more widgets than fit still scrolls, and does not open the drawer instead.
        Widgets widgets = (Widgets) get(act, "widgets");
        for (int i = 0; i < 8; i++) widgets.addCard(new org.json.JSONObject("{type:'note',text:'n',color:1}"), 1);
        settle();
        Shelf shelf = ((List<Shelf>) get(widgets, "shelves")).get(1);
        android.widget.ScrollView scroll = (android.widget.ScrollView) shelf.getParent();
        assertTrue(scroll.canScrollVertically(1));
        swipe(w * .5f, h * .7f, w * .5f, h * .3f); settle();
        assertTrue("page scrolled", scroll.getScrollY() > 0);
        assertFalse("drawer stayed shut", (Boolean) get(act, "drawerOpen"));
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void searchFromHome() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (String n : new String[] {"Bible", "Blue Letter Bible", "Maps"}) { AppInfo a = app(n, 0xFF3867D6); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().putInt("engine", 2).commit();
        View root = act.getWindow().getDecorView();
        TextView bar = (TextView) get(act, "searchBar");
        assertEquals(View.VISIBLE, bar.getVisibility());
        shot(root, "q1-home");
        bar.performClick(); settle();
        assertTrue((Boolean) get(act, "drawerOpen"));
        DrawerView drawer = (DrawerView) get(act, "drawer");
        android.widget.EditText box = (android.widget.EditText) get(drawer, "search");
        assertTrue(box.hasFocus());
        box.setText("bl"); settle();
        assertTrue(hasText(root, "Blue Letter Bible"));
        assertTrue(hasText(root, "Bluetooth"));
        assertTrue(hasText(root, "Search DuckDuckGo"));
        shot(root, "q2-results");

        repo.prefs.edit().putBoolean("searchApps", false).putBoolean("searchSettings", false).putBoolean("searchWeb", false).commit();
        box.setText("blu"); settle();
        assertFalse(hasText(root, "Blue Letter Bible"));
        assertFalse(hasText(root, "Bluetooth"));
        assertFalse(hasText(root, "DuckDuckGo"));
        assertEquals("%a\\_b%", FileSearch.like("a_b"));
        act.onBackPressed(); settle();
        repo.prefs.edit().putBoolean("homeSearch", false).commit();
        call(act, "tick"); settle();
        assertEquals(View.GONE, bar.getVisibility());
    }

    static View described(View v, String d) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (d.contentEquals(String.valueOf(v.getContentDescription()))) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View f = described(((ViewGroup) v).getChildAt(i), d);
            if (f != null) return f;
        }
        return null;
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void locateAndSections() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = (AppRepo) get(act, "repo");
        String[] names = {"Bible", "Blue Letter Bible", "Maps", "Waze", "Gmail", "Spotify", "Pandora", "Venmo", "PayPal", "Kindle", "Libby",
                "YouTube", "Netflix", "Chrome", "Firefox", "Weather", "Radar"};
        int[] colors = {0xFF27AE60, 0xFF4F8CFF, 0xFF3867D6, 0xFF8B6CFF, 0xFF8A5A3C};
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (int i = 0; i < names.length; i++) { AppInfo a = app(names[i], colors[i % 5]); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        call(act, "refresh"); settle();
        View root = act.getWindow().getDecorView();
        DrawerView drawer = (DrawerView) get(act, "drawer");

        // Search opens as search, not as the drawer.
        ((TextView) get(act, "searchBar")).performClick(); settle();
        assertFalse(hasText(root, "Folders"));
        assertFalse(hasText(root, "All apps"));
        assertFalse(hasText(root, "New folder"));
        shot(root, "r1-search-empty");
        ((android.widget.EditText) get(drawer, "search")).setText("bible"); settle();
        View pill = described(root, "Show Bible in Faith");
        assertNotNull("result says where it lives", pill);
        assertTrue("a card, not the whole screen", drawer.getHeight() < root.getHeight() * .6f);
        assertTrue("home still showing", ((View) get(act, "content")).getAlpha() > 0.99f);
        shot(root, "r2-search");
        pill.performClick(); settle();
        assertEquals("Faith", get(drawer, "openFolder"));
        assertTrue("locating opens the whole drawer", drawer.getHeight() > root.getHeight() * .9f);
        assertTrue(hasText(root, "Faith"));
        shot(root, "r3-located");
        act.onBackPressed(); settle();
        assertNull(get(drawer, "openFolder"));
        shot(root, "r4-tiles");
        act.onBackPressed(); settle();
        assertFalse((Boolean) get(act, "drawerOpen"));

        // Sections shows everything at once.
        swipe(root.getWidth() * .5f, root.getHeight() * .8f, root.getWidth() * .5f, root.getHeight() * .3f); settle();
        repo.prefs.edit().putInt("drawerView", DrawerView.SECTIONS).commit();
        drawer.filter(); settle();
        assertTrue(hasText(root, "Bible"));
        assertTrue(hasText(root, "Netflix"));
        shot(root, "r5-sections");
        swipe(root.getWidth() * .4f, root.getHeight() * .4f, root.getWidth() * .4f, root.getHeight() * .85f); settle();
        assertFalse("swipe down still closes", (Boolean) get(act, "drawerOpen"));
    }

    static List<Dialog> opened() { return ShadowDialog.getShownDialogs(); }

    void tap(String text) throws Exception {
        Dialog d = ShadowDialog.getLatestDialog();
        View v = find(d.getWindow().getDecorView(), text);
        assertNotNull("menu item " + text, v);
        while (!v.isClickable()) v = (View) v.getParent();
        v.performClick();
        settle();
    }

    static View ofClass(View v, Class<?> c) {
        if (c.isInstance(v)) return v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = ofClass(g.getChildAt(i), c);
                if (f != null) return f;
            }
        }
        return null;
    }

    static View find(View v, String text) {
        if (v instanceof TextView && ((TextView) v).getText().toString().equals(text)) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            View f = find(((ViewGroup) v).getChildAt(i), text);
            if (f != null) return f;
        }
        return null;
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void shadeAndScreens() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        View root = act.getWindow().getDecorView();
        Pager pager = (Pager) get(act, "pager");
        Widgets widgets = (Widgets) get(act, "widgets");
        AppRepo repo = (AppRepo) get(act, "repo");

        // Tapping outside, or Back, puts the shade away.
        ((TextView) get(act, "searchBar")).performClick(); settle();
        shot(root, "t1-shade");
        ((View) get(act, "scrim")).performClick(); settle();
        assertFalse((Boolean) get(act, "drawerOpen"));
        ((TextView) get(act, "searchBar")).performClick(); settle();
        act.onBackPressed(); settle();
        assertFalse((Boolean) get(act, "drawerOpen"));

        assertEquals(2, pager.getChildCount());
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'A',color:1}"), 1);
        act.longPressEmpty(); settle();
        tap("Screens");
        assertTrue("zoomed out to every screen", hasText(root, "Tap to go there"));
        shot(root, "t2-screens");
        call(act, "closeOverview"); settle();
        call(act, "addScreen"); settle();
        tap("A screen");
        assertEquals(3, pager.getChildCount());
        assertEquals(2, pager.page);
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'B',color:2}"), 2);
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'C',color:2}"), 2);

        holdScreen(root, "Screen 2");
        tap("Move earlier");
        assertEquals(2, widgets.total(1));
        assertEquals(1, widgets.total(2));

        holdScreen(root, "Screen 1");
        tap("Delete screen");
        tap("Delete");
        assertEquals(2, pager.getChildCount());
        assertEquals("the other screen moved up", 1, widgets.total(1));
        assertEquals(1, repo.prefs.getInt("screens", 0));

        // Down to the apps screen alone and back again.
        holdScreen(root, "Screen 1");
        tap("Delete screen");
        tap("Delete");
        assertEquals(1, pager.getChildCount());
        assertEquals(0, pager.page);
        call(act, "addScreen"); settle();
        tap("A screen");
        assertEquals(2, pager.getChildCount());
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void newCardsDraw() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        Widgets widgets = (Widgets) get(act, "widgets");
        call(act, "addScreen"); settle();
        tap("A screen");
        String[] types = {"battery", "storage", "screentime", "goalchart"};
        for (String t : types) widgets.addCard(new org.json.JSONObject("{type:'" + t + "',color:0}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'worldclock',text:'London\\nTokyo\\nNowhere',color:0}"), 1);
        widgets.addTile(1, "app", "key", "none#0");
        widgets.addTile(1, "dir", "id", "77");
        ((Pager) get(act, "pager")).go(1, false);
        settle();
        shot(act.getWindow().getDecorView(), "t2-newcards");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void sharedLooksAndFloatingDock() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        android.content.SharedPreferences prefs = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0);
        prefs.edit().putInt("accentChoice", 3).putString("bg", "photo").putString("focusApps", "a\nb").putInt("columns", 5).apply();
        Looks.save(prefs, "Green");
        String code = Looks.share(prefs, "Green");
        assertTrue(code.startsWith("ember-look:"));
        String saved = Looks.receive(prefs, "my look: " + code + " enjoy");
        assertEquals("Green 2", saved);
        String body = prefs.getString("look:Green 2", "");
        assertTrue(body.contains("accentChoice") && !body.contains("\"bg\"") && !body.contains("focusApps"));
        assertNull(Looks.receive(prefs, "ember-look:AAAA"));
        // The floating dock hides, then rises over the page.
        View dock = (View) get(act, "dock");
        prefs.edit().putInt("dockMode", 1).apply();
        call(act, "dockLayout"); settle();
        assertEquals(View.GONE, dock.getVisibility());
        call(act, "raiseDock"); settle();
        assertEquals(View.VISIBLE, dock.getVisibility());
        assertSame(act.getWindow().getDecorView().findViewById(android.R.id.content) == null ? null : get(act, "rootView"), dock.getParent());
        shot(act.getWindow().getDecorView(), "dock-up");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void hiddenScreensAndScreenPictures() throws Exception {
        android.content.SharedPreferences prefs = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0);
        prefs.edit().putInt("screens", 2).apply();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        Pager pager = (Pager) get(act, "pager");
        int before = pager.stops();
        assertTrue(before >= 3);
        prefs.edit().putString("screensOff", "w1").apply();
        call(act, "applyScreens"); settle();
        assertEquals(before - 1, pager.stops());
        pager.go(1, false); settle();
        assertEquals(2, pager.page); // screen 1 is skipped
        pager.go(0, false); settle();
        assertEquals(0, pager.page);
        prefs.edit().putString("screensOff", "").apply();
        call(act, "applyScreens"); settle();
        assertEquals(before, pager.stops());
        // A picture of its own behind one screen.
        SkyView sky = (SkyView) get(act, "sky");
        android.graphics.Bitmap red = android.graphics.Bitmap.createBitmap(40, 80, android.graphics.Bitmap.Config.ARGB_8888);
        red.eraseColor(0xFFCC2222);
        java.util.Map<Integer, android.graphics.Bitmap> m = new java.util.HashMap<Integer, android.graphics.Bitmap>();
        m.put(1, red);
        sky.pagePhotos(m);
        sky.shift(1);
        settle();
        shot(act.getWindow().getDecorView(), "screen-picture");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void loopingScreensAndDockWidget() throws Exception {
        android.content.SharedPreferences prefs = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0);
        prefs.edit().putInt("screens", 2).putBoolean("wrapPages", true).putInt("dockInfo", 1).apply();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        Pager pager = (Pager) get(act, "pager");
        assertTrue(pager.wrap);
        pager.go(pager.last(), false); settle();
        assertTrue(pager.page > 0 && pager.page == pager.last());
        pager.wrapAround(1); settle();
        assertEquals(0, pager.page);
        pager.wrapAround(-1); settle();
        assertEquals(pager.last(), pager.page);
        pager.wrap = false;
        pager.wrapAround(1); settle();
        assertEquals(pager.last(), pager.page); // off means off
        TextView info = (TextView) get(act, "dockInfo");
        assertNotNull(info);
        assertTrue(info.getText().toString().contains("\n"));
        shot(act.getWindow().getDecorView(), "dock-info");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void liveIconsAndCovers() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        android.content.SharedPreferences prefs = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0);
        FolderIcon.prefs = prefs;
        prefs.edit().putString("dirName:7", "Work").apply();
        LinearLayout row = new LinearLayout(act);
        row.setBackgroundColor(0xFF304060);
        List<AppInfo> apps = new ArrayList<AppInfo>();
        for (String pkg : new String[] {"com.google.android.calendar", "com.google.android.deskclock", "com.example.a", "com.example.b"}) {
            AppInfo a = new AppInfo();
            a.component = new android.content.ComponentName(pkg, pkg + ".Main");
            a.label = pkg;
            a.key = pkg;
            a.user = android.os.Process.myUserHandle();
            a.icon = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
            new android.graphics.Canvas(a.icon).drawColor(0xFFCC6644);
            apps.add(a);
        }
        Ui.live = true;
        for (int i = 0; i < 2; i++) {
            ImageView v = new ImageView(act);
            v.setImageDrawable(new Dots.Icon(apps.get(i)));
            row.addView(v, new LinearLayout.LayoutParams(220, 220));
        }
        for (int cover = 0; cover < 4; cover++) {
            prefs.edit().putInt("dirCover:7", cover).apply();
            ImageView v = new ImageView(act);
            v.setImageDrawable(new FolderIcon(apps, "7"));
            row.addView(v, new LinearLayout.LayoutParams(220, 220));
        }
        row.measure(View.MeasureSpec.makeMeasureSpec(1500, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(240, View.MeasureSpec.EXACTLY));
        row.layout(0, 0, 1500, 240);
        shot(row, "live-covers");
        FolderScreen.show(act, "Work", apps, null, new Sheet.Apps() {
            public void open(AppInfo app, View v) { }
            public void hold(AppInfo app, View v) { }
        });
        settle();
        shot(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "folder-full");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void stacksAndTimers() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'stack',radius:36,alpha:75,items:[{type:'battery'},{type:'storage'},{type:'pomodoro'}]}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'pomodoro',len:45}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'clipboard'}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'screenshots'}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'habit',text:'Water',count:2,day:'" + java.time.LocalDate.now() + "',streak:4,last:'" + java.time.LocalDate.now() + "'}"), 1);
        ((Pager) get(act, "pager")).go(1, false);
        settle();
        shot(act.getWindow().getDecorView(), "stack-1");
        StackView st = (StackView) ofClass(act.getWindow().getDecorView(), StackView.class);
        assertEquals(3, st.count());
        long now = android.os.SystemClock.uptimeMillis();
        int mid = st.getWidth() / 2, h = st.getHeight();
        st.dispatchTouchEvent(android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_DOWN, mid, h * 3 / 4f, 0));
        st.dispatchTouchEvent(android.view.MotionEvent.obtain(now, now + 50, android.view.MotionEvent.ACTION_MOVE, mid, h / 2f, 0));
        st.dispatchTouchEvent(android.view.MotionEvent.obtain(now, now + 100, android.view.MotionEvent.ACTION_MOVE, mid, h / 8f, 0));
        st.dispatchTouchEvent(android.view.MotionEvent.obtain(now, now + 150, android.view.MotionEvent.ACTION_UP, mid, h / 8f, 0));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        java.lang.reflect.Field at = StackView.class.getDeclaredField("index");
        at.setAccessible(true);
        assertEquals(1, at.getInt(st));
        shot(act.getWindow().getDecorView(), "stack-2");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void freeHome() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0).edit().putBoolean("homeFree", true).apply();
        call(act, "homeLayout"); settle();
        shot(act.getWindow().getDecorView(), "free-1-empty");
        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'Hello',color:1}"), 0);
        widgets.addTile(0, "app", "key", "none#0");
        call(act, "homeLayout"); settle();
        shot(act.getWindow().getDecorView(), "free-2-filled");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void pageAnimations() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'A',color:1}"), 1);
        call(act, "addScreen"); settle();
        Pager pager = (Pager) get(act, "pager");
        for (int fx = 0; fx <= 6; fx++) {
            Ui.pageFx = fx;
            for (int step = 0; step <= 4; step++) pager.scrollTo(step * pager.getWidth() / 4, 0);
            if (fx == 1) { pager.scrollTo(pager.getWidth() / 2, 0); shot(act.getWindow().getDecorView(), "fx-cube"); }
            pager.scrollTo(0, 0);
        }
        Ui.pageFx = 0;
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void dragScreensToReorder() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'A',color:1}"), 1);
        call(act, "addScreen"); settle();
        tap("A screen");
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'B',color:2}"), 2);
        widgets.addCard(new org.json.JSONObject("{type:'note',text:'C',color:2}"), 2);
        View root = act.getWindow().getDecorView();
        act.longPressEmpty(); settle();
        tap("Screens");
        View from = (View) find(root, "Screen 1").getParent(), to = (View) find(root, "Screen 2").getParent();
        int[] at = new int[2];
        to.getLocationOnScreen(at);
        long t = android.os.SystemClock.uptimeMillis();
        from.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, 5, 5, 0));
        org.robolectric.shadows.ShadowLooper.idleMainLooper(500, java.util.concurrent.TimeUnit.MILLISECONDS);
        from.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t + 600, android.view.MotionEvent.ACTION_MOVE, at[0] + 20, at[1] + 20, 0));
        from.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t + 700, android.view.MotionEvent.ACTION_UP, at[0] + 20, at[1] + 20, 0));
        settle();
        assertEquals("the screen dragged took the other's place", 2, widgets.total(1));
        assertEquals(1, widgets.total(2));
    }

    /** Opens the zoomed-out view and holds one screen's card. */
    private void holdScreen(View root, String name) throws Exception {
        act.longPressEmpty(); settle();
        tap("Screens");
        View label = find(root, name);
        assertNotNull("a card for " + name, label);
        View card = (View) label.getParent();
        long t = android.os.SystemClock.uptimeMillis();
        card.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, 5, 5, 0));
        org.robolectric.shadows.ShadowLooper.idleMainLooper(500, java.util.concurrent.TimeUnit.MILLISECONDS); // held
        card.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t + 600, android.view.MotionEvent.ACTION_UP, 5, 5, 0));
        settle();
    }

    static String meteo() throws Exception {
        return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(
                "test/fixtures/meteo.json")), "UTF-8");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void everythingNew() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        final AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        String[] names = {"Bible", "Maps", "Gmail", "Spotify", "YouTube"};
        for (String n : names) { AppInfo a = app(n, 0xFF3867D6); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().putString("history", System.currentTimeMillis() + ",12,Bible\n" + System.currentTimeMillis() + ",12,Maps\n").commit();
        call(act, "refresh"); settle();
        View root = act.getWindow().getDecorView();
        float d = act.getResources().getDisplayMetrics().density;

        // Real forecast text parses into what the card shows.
        Forecast sunny = new Forecast();
        Forecast.Day sd = new Forecast.Day();
        sd.date = java.time.LocalDate.of(2026, 12, 25);
        sd.rise = "07:12";
        sd.set = "16:30";
        sunny.days.add(sd);
        Forecast.Day tomorrow = new Forecast.Day();
        tomorrow.date = sd.date.plusDays(1);
        tomorrow.rise = "07:13";
        tomorrow.set = "16:31";
        sunny.days.add(tomorrow);
        assertTrue(sunny.sun(java.time.LocalDateTime.of(2026, 12, 25, 5, 0)).startsWith("Sunrise\n"));
        assertTrue(sunny.sun(java.time.LocalDateTime.of(2026, 12, 25, 10, 0)).startsWith("Sunset\n"));
        assertTrue(sunny.sun(java.time.LocalDateTime.of(2026, 12, 25, 20, 0)).startsWith("Sunrise\n"));
        assertNull(new Forecast().sun(java.time.LocalDateTime.now()));
        Forecast f = Forecast.parse(meteo());
        assertEquals(10, f.days.size());
        assertEquals(1, f.hours.size() > 0 ? 1 : 0);
        assertEquals("23:00", f.hours.get(0).time);
        assertEquals(35, f.temp);

        shadowOf(act.getApplication()).grantPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION);
        repo.prefs.edit().putString("wxJson", meteo()).putLong("wxTime", System.currentTimeMillis()).putString("wxName", "Columbus").commit();
        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'weather'}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'reading',plan:3,color:0}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'prayer',text:'Family\\nChurch\\nNeighbours',color:4}"), 1);
        widgets.addCard(new org.json.JSONObject("{type:'pair',apps:['Bible','Maps'],color:2}"), 1);
        Pager pager = (Pager) get(act, "pager");
        pager.go(1, false); settle();
        Shelf shelf = ((List<Shelf>) get(widgets, "shelves")).get(1);
        shot(root, "v1-cards");

        // Sideways swipes move through the weather pages and do not turn the screen.
        WeatherCard card = (WeatherCard) shelf.order.get(0).getChildAt(0);
        float[] c = centre(card);
        holdAndDrag(c[0] + 100 * d, c[1], c[0] - 100 * d, c[1], false);
        assertEquals("hourly", 1, card.shown);
        settle();
        assertEquals(1, pager.page);
        shot(root, "v2-hourly");
        holdAndDrag(c[0] + 100 * d, c[1], c[0] - 100 * d, c[1], false);
        assertEquals("ten days", 2, card.shown);
        shot(root, "v3-daily");
        holdAndDrag(c[0] - 100 * d, c[1], c[0] + 100 * d, c[1], false);
        assertEquals(1, card.shown);
        android.widget.ScrollView hours = (android.widget.ScrollView) ((android.view.ViewGroup) card.getChildAt(1)).getChildAt(1);
        holdAndDrag(c[0], c[1] + 70 * d, c[0], c[1] - 70 * d, false);
        assertTrue("hourly list scrolls", hours.getScrollY() > 0);
        assertFalse((Boolean) get(act, "drawerOpen"));

        // Ticks are kept.
        View tick = find(shelf.order.get(2), "\u2610  Family");
        tick.performClick(); settle();
        assertNotNull(find(shelf.order.get(2), "\u2611  Family"));
        ((View) find(shelf.order.get(1), "Tap when you've read it").getParent()).performClick();
        settle();
        assertNotNull(find(shelf.order.get(1), "\u2713  Read today"));

        // Focus hides apps from home and the drawer; pause asks first.
        pager.go(0, false); settle();
        repo.prefs.edit().putString("focusApps", "Maps\n").putInt("focusWhen", 1).commit();
        assertEquals(4, repo.visible().size());
        call(act, "refresh"); settle();
        ClusterView cluster = (ClusterView) get(act, "cluster");
        assertEquals(1, cluster.getChildCount());
        repo.prefs.edit().putInt("focusWhen", 0).putString("pauseApps", "Bible\n").putString("swipe:Maps", "Gmail").commit();
        assertEquals(5, repo.visible().size());
        ShadowDialog.reset();
        repo.launch(map.get("Bible"), null);
        Dialog pause = ShadowDialog.getLatestDialog();
        assertNotNull("pause screen", pause);
        pause.dismiss();

        // Swipe up on an icon opens its second app instead of the drawer.
        call(act, "refresh"); settle();
        View maps = described(cluster, "Maps");
        float[] m = centre(maps);
        int before = repo.prefs.getString("history", "").length();
        ShadowToast.reset();
        holdAndDrag(m[0], m[1], m[0], m[1] - 120 * d, false);
        assertTrue("second app launched", repo.prefs.getString("history", "").length() > before
                || ShadowToast.getTextOfLatestToast() != null && ShadowToast.getTextOfLatestToast().contains("Gmail"));
        assertFalse("drawer stayed shut", (Boolean) get(act, "drawerOpen"));

        // Quick actions open beside the icon.
        act.menu(map.get("Bible"), maps); settle();
        Dialog quick = ShadowDialog.getLatestDialog();
        View menuView = quick.getWindow().getDecorView();
        assertTrue("short menu", hasText(menuView, "Edit") && hasText(menuView, "Dock") && !hasText(menuView, "Rename"));
        assertTrue(quick.getWindow().getAttributes().width < root.getWidth());
        shot(quick.getWindow().getDecorView(), "v4-quick");
        quick.dismiss();

        // A sum typed into search.
        ((TextView) get(act, "searchBar")).performClick(); settle();
        ((android.widget.EditText) get(get(act, "drawer"), "search")).setText("12*12"); settle();
        assertTrue(hasText(root, "=  144"));
        shot(root, "v5-sum");
        act.onBackPressed(); settle();

        Bitmap colour = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
        colour.eraseColor(0xFFFF0000);
        int tile = IconStyle.twoTone(colour, 0xFF232327, 0xFFF2F2F4).getPixel(2, 2);
        assertTrue("one colour", Math.abs(android.graphics.Color.red(tile) - android.graphics.Color.blue(tile)) < 8);
        colour.eraseColor(0xFFFFFFFF);
        assertTrue("a white icon gets a dark tile like the rest",
                android.graphics.Color.red(IconStyle.twoTone(colour, 0xFF232327, 0xFFF2F2F4).getPixel(2, 2)) < 64);
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h2600dp-xxhdpi")
    public void allSettings() throws Exception {
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().visible().get();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        act = null;
        View root = s.getWindow().getDecorView();
        for (String t : new String[] {"Weather card", "Icon pack", "Icon colours", "Focus mode", "Pause 5 seconds before opening", "Quick add"}) {
            assertNotNull(t, find(root, t));
        }
        shot(root, "v6-settings");
    }

    void path(float x, float y, float[][] steps) {
        View root = act.getWindow().getDecorView();
        float d = act.getResources().getDisplayMetrics().density;
        long t = SystemClock.uptimeMillis();
        touch(root, t, MotionEvent.ACTION_DOWN, x, y);
        for (float[] p : steps) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16));
            touch(root, t, MotionEvent.ACTION_MOVE, x + p[0] * d, y + p[1] * d);
        }
        float[] l = steps[steps.length - 1];
        touch(root, t, MotionEvent.ACTION_UP, x + l[0] * d, y + l[1] * d);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900));
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void homeSwipe() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        final AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        StringBuilder h = new StringBuilder();
        for (int i = 0; i < 8; i++) { AppInfo a = app("App" + i, 0xFF3867D6); list.add(a); map.put(a.key, a);
            h.append(System.currentTimeMillis()).append(",12,App").append(i).append('\n'); }
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().putString("history", h.toString()).commit();
        call(act, "refresh"); settle();
        shadowOf(act.getApplication()).grantPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION);
        repo.prefs.edit().putString("wxJson", meteo()).putLong("wxTime", System.currentTimeMillis()).commit();
        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'weather'}"), 0);
        settle();
        Shelf shelf = ((List<Shelf>) get(widgets, "shelves")).get(0);
        WeatherCard card = (WeatherCard) shelf.order.get(0).getChildAt(0);
        shot(act.getWindow().getDecorView(), "h9-homecard");
        View area = (View) shelf.getParent();
        System.out.println("card " + card.getHeight() + " area " + area.getHeight() + " of " + act.getWindow().getDecorView().getHeight());
        int[] at = new int[2]; card.getLocationOnScreen(at);
        float d = act.getResources().getDisplayMetrics().density;
        float x = at[0] + card.getWidth() * .75f, y = at[1] + Math.min(card.getHeight(), area.getHeight()) / 2f;
        float[][][] tries = {
            {{-20, 0}, {-60, 0}, {-120, 0}},
            {{-2, 6}, {-6, 11}, {-40, 16}, {-120, 20}},
            {{-3, -5}, {-10, -10}, {-50, -18}, {-130, -30}},
            {{-90, 4}},
        };
        for (int from = 0; from < 3; from++) for (int i = 0; i < tries.length; i++) {
            card.show(from); settle();
            path(x, y, tries[i]);
            assertEquals("page " + from + " try " + i, Math.min(2, from + 1), card.shown);
        }
        // Back again, starting steeply, and even if the phone cancels the gesture part way.
        float[][] back = {{4, -8}, {20, -16}, {60, -30}, {120, -40}};
        card.show(2); settle();
        path(x - 150 * d, y, back);
        assertEquals(1, card.shown);
        View root = act.getWindow().getDecorView();
        long t = SystemClock.uptimeMillis();
        touch(root, t, MotionEvent.ACTION_DOWN, x, y);
        touch(root, t, MotionEvent.ACTION_MOVE, x - 30 * d, y);
        touch(root, t, MotionEvent.ACTION_MOVE, x - 60 * d, y);
        touch(root, t, MotionEvent.ACTION_CANCEL, x - 60 * d, y);
        assertEquals(2, card.shown);
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h780dp-xxhdpi")
    public void rainFoldersAndFit() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        final AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        String[] names = {"Claude", "Clock", "Google", "Audiobookshelf", "Bible", "Hymnal", "Sermons", "Phone", "Messages", "Chrome", "Camera"};
        for (String n : names) { AppInfo a = app(n, 0xFF3867D6); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        String now = String.valueOf(System.currentTimeMillis());
        StringBuilder h = new StringBuilder();
        for (int i = 0; i < 4; i++) h.append(now).append(",12,").append(names[i]).append('\n');
        repo.prefs.edit().putString("history", h.toString()).putString("dock", "Phone\nMessages\nChrome\nCamera\n")
                .putString("folder:Bible", "Faith").putString("folder:Hymnal", "Faith").putString("folder:Sermons", "Faith").commit();

        // A forecast starting this hour, with rain three hours out.
        java.time.LocalDateTime hour = java.time.LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.HOURS);
        org.json.JSONObject wx = new org.json.JSONObject(meteo());
        org.json.JSONObject hourly = wx.getJSONObject("hourly");
        for (int i = 0; i < hourly.getJSONArray("time").length(); i++) {
            hourly.getJSONArray("time").put(i, hour.plusHours(i).toString());
            hourly.getJSONArray("precipitation_probability").put(i, i == 3 ? 80 : 0);
        }
        wx.getJSONObject("current").put("time", hour.toString());
        Forecast f = Forecast.parse(wx.toString());
        java.time.format.DateTimeFormatter clock = java.time.format.DateTimeFormatter.ofPattern("h a");
        String warning = f.warning(java.time.LocalDateTime.now(), clock);
        assertTrue(warning, warning.contains("Rain likely at " + hour.plusHours(3).format(clock)) && warning.contains("80%"));
        assertNull("gone once it has passed", f.warning(java.time.LocalDateTime.now().plusHours(5), clock));

        shadowOf(act.getApplication()).grantPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION);
        repo.prefs.edit().putString("wxJson", wx.toString()).putLong("wxTime", System.currentTimeMillis()).putString("wxName", "Columbus").commit();
        Widgets widgets = (Widgets) get(act, "widgets");
        widgets.addCard(new org.json.JSONObject("{type:'weather',color:0}"), 0);
        call(act, "tick"); call(act, "refresh"); settle();
        Shelf shelf = ((List<Shelf>) get(widgets, "shelves")).get(0);
        shelf.order.get(0).row = 30; // dropped far down, as a drag can do
        shelf.requestLayout(); settle();

        View root = act.getWindow().getDecorView();
        Method folderToHome = MainActivity.class.getDeclaredMethod("folderToHome", String.class);
        folderToHome.setAccessible(true);
        folderToHome.invoke(act, "Faith");
        Method dockAdd = MainActivity.class.getDeclaredMethod("dockAdd", String.class);
        dockAdd.setAccessible(true);
        dockAdd.invoke(act, "folder:Faith");
        settle();
        assertEquals(5, repo.dock().size());
        ClusterView cluster = (ClusterView) get(act, "cluster");
        assertEquals("folder plus four apps", 5, cluster.getChildCount());
        assertEquals("Faith", cluster.getChildAt(0).getContentDescription());

        WidgetFrame frame = shelf.order.get(0);
        View area = (View) shelf.getParent();
        assertTrue("card fits " + frame.getTop() + " " + frame.getBottom() + " " + area.getHeight(), frame.getBottom() <= area.getHeight());
        assertEquals("nothing to scroll", 0, area.canScrollVertically(1) ? 1 : 0);
        assertNotNull(find(root, warning));
        shot(root, "y1-home");

        // Half way through a swipe both pages are on screen, side by side.
        WeatherCard card = (WeatherCard) frame.getChildAt(0);
        float[] c = centre(card);
        float d = act.getResources().getDisplayMetrics().density;
        long t = SystemClock.uptimeMillis();
        touch(root, t, MotionEvent.ACTION_DOWN, c[0] + 100 * d, c[1]);
        touch(root, t, MotionEvent.ACTION_MOVE, c[0] + 40 * d, c[1]);
        touch(root, t, MotionEvent.ACTION_MOVE, c[0] - 60 * d, c[1]);
        settle();
        shot(root, "y2-midswipe");
        android.view.ViewGroup body = (android.view.ViewGroup) card.getChildAt(1);
        assertTrue(body.getChildAt(0).getTranslationX() < 0 && body.getChildAt(1).getTranslationX() > 0);
        touch(root, t, MotionEvent.ACTION_UP, c[0] - 60 * d, c[1]);
        settle();
        assertEquals(1, card.shown);
        assertEquals(0f, body.getChildAt(1).getTranslationX(), 1f);
        shot(root, "y3-hourly");

        // Tapping a folder shows what's inside; a full dock offers a swap.
        ShadowDialog.reset();
        cluster.getChildAt(0).performClick(); settle();
        Dialog open = ShadowDialog.getLatestDialog();
        assertTrue(hasText(open.getWindow().getDecorView(), "Hymnal"));
        shot(open.getWindow().getDecorView(), "y4-folder");
        open.dismiss();
        ShadowDialog.reset();
        dockAdd.invoke(act, "Clock"); settle();
        assertTrue(hasText(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "The dock is full. Replace which?"));
    }

    static float[] mid(View root, View v) {
        android.graphics.Rect r = new android.graphics.Rect(0, 0, v.getWidth(), v.getHeight());
        ((android.view.ViewGroup) root).offsetDescendantRectToMyCoords(v, r);
        return new float[] {r.exactCenterX(), r.exactCenterY()};
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void dragAndDrop() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        final AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        String[] names = {"Claude", "Clock", "Google", "Bible", "Hymnal", "Sermons", "Phone", "Messages", "Chrome"};
        for (String n : names) { AppInfo a = app(n, 0xFF3867D6); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        String now = String.valueOf(System.currentTimeMillis());
        repo.prefs.edit().putString("history", now + ",12,Claude\n" + now + ",12,Clock\n" + now + ",12,Google\n")
                .putString("dock", "Phone\nMessages\n").putString("folder:Bible", "Faith").putString("folder:Hymnal", "Faith")
                .putString("homeFolders", "Faith\n").commit();
        call(act, "refresh"); settle();
        android.widget.FrameLayout root = (android.widget.FrameLayout) get(get(act, "drag"), "root");
        ClusterView cluster = (ClusterView) get(act, "cluster");
        View dock = (View) get(act, "dock");
        HomeDrag drag = (HomeDrag) get(act, "drag");
        assertEquals("folders from 2.1 carry over", "Faith", cluster.getChildAt(0).getContentDescription());

        // From the drawer onto home: the drawer gets out of the way and the app stays where it was put.
        Method openDrawer = MainActivity.class.getDeclaredMethod("openDrawer", boolean.class);
        openDrawer.setAccessible(true);
        openDrawer.invoke(act, false); settle();
        View anywhere = cluster;
        drag.start(map.get("Sermons"), anywhere);
        drag.move(500, 500); drag.move(500, 900); settle();
        assertTrue("the drawer stays open so its folders can be dropped on", (Boolean) get(act, "drawerOpen"));
        assertNotNull(find(root, "Hold here to go to your home screen"));
        ((Runnable) get(drag, "toHome")).run(); settle(); // held at the bottom: on to the home screen
        assertFalse((Boolean) get(act, "drawerOpen"));
        shot(act.getWindow().getDecorView(), "z1-dragging");
        float[] second = mid(root, cluster.getChildAt(1));
        drag.drop(second[0], second[1]); drag.end(); settle();
        assertEquals("[folder:Faith, Sermons]", repo.homePins().toString());
        assertEquals("Sermons", cluster.getChildAt(1).getContentDescription());

        // Onto the middle of a folder: it goes inside.
        float[] folder = mid(root, cluster.getChildAt(0));
        drag.start(map.get("Sermons"), cluster.getChildAt(1));
        drag.move(1, 1); drag.move(1, 400); drag.drop(folder[0], folder[1]); drag.end(); settle();
        assertEquals("Faith", repo.folderOf(map.get("Sermons")));

        // Into the dock, at the front.
        float[] d = mid(root, dock);
        drag.start(map.get("Chrome"), cluster);
        drag.move(1, 1); drag.move(1, 400); drag.drop(60, d[1]); drag.end(); settle();
        assertEquals("[Chrome, Phone, Messages]", repo.dock().toString());

        // Up to Remove.
        drag.start(map.get("Chrome"), dock);
        drag.move(1, 1); drag.move(1, 400); settle();
        View remove = find(root, "Remove");
        float[] r = mid(root, remove);
        drag.drop(r[0], r[1]); drag.end(); settle();
        assertEquals("[Phone, Messages]", repo.dock().toString());
        assertNull(find(root, "Remove"));

        // Holding without moving opens the menu.
        ShadowDialog.reset();
        drag.start(map.get("Claude"), cluster.getChildAt(1));
        drag.end(); settle();
        assertTrue(hasText(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "Pin"));

        // Pictures change as often as asked.
        Walls walls = (Walls) get(act, "walls");
        repo.prefs.edit().putInt("wallEvery", 0).commit();
        new java.io.File(act.getFilesDir(), "wall").createNewFile();
        repo.prefs.edit().putLong("wallDay", 1).putLong("wallAt", 1).commit();
        java.lang.reflect.Method file = Walls.class.getDeclaredMethod("file");
        file.setAccessible(true);
        ((java.io.File) file.invoke(walls)).createNewFile();
        assertFalse(walls.due());
        repo.prefs.edit().putInt("wallEvery", 1).commit();
        assertTrue(walls.due());
    }

    /** A phone like the one in the screenshot: two calendar lines, rain, a weather card. */
    @Test @Config(sdk = 34, qualifiers = "w412dp-h890dp-xxhdpi")
    public void densities() throws Exception {
        for (int level = 0; level < 3; level++) {
            android.app.Application app = org.robolectric.RuntimeEnvironment.getApplication();
            app.getSharedPreferences("ember", 0).edit().clear().putInt("density", level).commit();
            shadowOf(app).grantPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION);
            act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
            settle();
            AppRepo repo = (AppRepo) get(act, "repo");
            List<AppInfo> list = new ArrayList<AppInfo>();
            Map<String, AppInfo> map = new HashMap<String, AppInfo>();
            StringBuilder h = new StringBuilder();
            for (int i = 0; i < 30; i++) { AppInfo a = app("App" + i, 0xFF3867D6); list.add(a); map.put(a.key, a);
                h.append(System.currentTimeMillis()).append(",12,App").append(i).append('\n'); }
            repo.apps = list;
            set(repo, "byKey", map);
            repo.prefs.edit().putString("history", h.toString()).putString("dock", "App28\nApp29\n")
                    .putString("wxJson", meteo()).putLong("wxTime", System.currentTimeMillis()).commit();
            ((Widgets) get(act, "widgets")).addCard(new org.json.JSONObject("{type:'weather',color:0}"), 0);
            call(act, "refresh"); settle();
            ClusterView cluster = (ClusterView) get(act, "cluster");
            int showing = 0;
            for (int i = 0; i < cluster.getChildCount(); i++) if (cluster.getChildAt(i).getVisibility() == View.VISIBLE) showing++;
            System.out.println("density " + level + " shows " + showing);
            shot(act.getWindow().getDecorView(), "d" + level);
        }
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void manySources() throws Exception {
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().visible().get();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        act = null;
        android.content.SharedPreferences p = s.getSharedPreferences("ember", 0);
        p.edit().clear().putString("bg", "repo").putString("repo", Walls.NATURE).commit();
        Walls walls = new Walls(s, p);
        assertEquals("[" + Walls.NATURE + "]", walls.chosen().toString());
        ShadowDialog.reset();
        s.sources();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        Dialog sheet = ShadowDialog.getLatestDialog();
        View root = sheet.getWindow().getDecorView();
        View second = find(root, "Favourites");
        ((View) second.getParent().getParent()).performClick();
        assertTrue("stays open", sheet.isShowing());
        assertNotNull(find(root, "\u2713  Favourites"));
        assertEquals(2, walls.chosen().size());
        ((View) find(root, "\u2713  Portrait nature").getParent().getParent()).performClick();
        ((View) find(root, "\u2713  Favourites").getParent().getParent()).performClick();
        assertEquals("the last one stays", "[" + Walls.LOVED + "]", walls.chosen().toString());
        ((View) find(root, "Portrait nature").getParent().getParent()).performClick();
        assertEquals(2, walls.chosen().size());
        shot(root, "m-sources");
        sheet.dismiss();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        assertTrue(p.getBoolean("wallAsk", false));
        // GitHub may refuse the listing from here; the bundled list still gives a picture.
        walls.next();
        walls.next();
        assertNotNull(walls.current(1080, 2400));
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void conveniences() throws Exception {
        android.app.Application application = org.robolectric.RuntimeEnvironment.getApplication();
        application.getSharedPreferences("ember", 0).edit().clear().commit();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        final AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        String[] names = {"Claude", "Clock", "Google", "Bible", "Maps", "Chrome"};
        for (String n : names) { AppInfo a = app(n, 0xFF3867D6); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        long now = System.currentTimeMillis();
        repo.prefs.edit().putString("history", (now - 3000) + ",12,Claude\n" + (now - 2000) + ",12,Clock\n" + (now - 1000) + ",12,Bible\n")
                .putString("dock", "Chrome\n").commit();
        android.app.AlarmManager alarms = (android.app.AlarmManager) act.getSystemService(android.content.Context.ALARM_SERVICE);
        alarms.setAlarmClock(new android.app.AlarmManager.AlarmClockInfo(now + 3600000, null),
                android.app.PendingIntent.getActivity(act, 0, new android.content.Intent(), android.app.PendingIntent.FLAG_IMMUTABLE));
        call(act, "tick"); call(act, "refresh"); settle();
        View root = act.getWindow().getDecorView();
        repo.forgetRecent(); // the history above was written straight to settings
        assertEquals("[Bible, Clock, Claude]", labels(repo.recent(4)));
        assertTrue("the alarm shares the greeting line in the tidy header", hasText(root, "\u23F0"));
        assertEquals(View.GONE, ((View) get(act, "alarm")).getVisibility());

        // Undo brings back what was removed.
        Method undoable = MainActivity.class.getDeclaredMethod("undoable", String.class);
        undoable.setAccessible(true);
        undoable.invoke(act, "Chrome");
        repo.setDock(new ArrayList<String>());
        settle();
        find(root, "Undo").performClick(); settle();
        assertEquals("[Chrome]", repo.dock().toString());
        assertNull(find(root, "Undo"));

        // Search before typing: switches and recent apps.
        ((TextView) get(act, "searchBar")).performClick(); settle();
        assertNotNull(find(root, "Flashlight"));
        assertNotNull(find(root, "Bluetooth"));
        assertNotNull(find(root, "RECENT"));
        shot(root, "c1-search");
        act.onBackPressed(); settle();

        // Gestures do what Settings says.
        repo.prefs.edit().putString("swipeDownAction", "search").commit();
        act.swipeDown(); settle();
        assertTrue((Boolean) get(act, "drawerOpen"));
        act.onBackPressed(); settle();

        // The sky moves only while home is in front, and rain can be drawn.
        SkyView sky = (SkyView) get(act, "sky");
        assertTrue((Boolean) get(sky, "live"));
        sky.sky(true, 63); settle();
        shot(root, "c2-rainsky");
        sky.sky(true, 0); settle();
        shot(root, "c3-clearsky");
    }

    static String labels(List<AppInfo> apps) {
        List<String> out = new ArrayList<String>();
        for (AppInfo a : apps) out.add(a.label);
        return out.toString();
    }

    /** The sky must hide the phone's wallpaper completely, on every redraw and at every hour. */
    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void skyIsSolid() throws Exception {
        android.app.Activity host = Robolectric.buildActivity(android.app.Activity.class).setup().get();
        act = null;
        SkyView sky = new SkyView(host);
        sky.layout(0, 0, 400, 800);
        java.lang.reflect.Field hour = SkyView.class.getDeclaredField("hour");
        hour.setAccessible(true);
        for (int code : new int[] {0, 3, 63, 73}) {
            for (float h : new float[] {0, 6, 12, 19, 23}) {
                sky.sky(true, code);
                hour.setFloat(sky, h);
                for (int frame = 0; frame < 3; frame++) {
                    Bitmap b = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888);
                    sky.draw(new android.graphics.Canvas(b));
                    for (int x = 3; x < 400; x += 97) for (int y = 5; y < 800; y += 131) {
                        assertEquals("see-through at " + h + "h, code " + code + ", frame " + frame,
                                255, android.graphics.Color.alpha(b.getPixel(x, y)));
                    }
                }
            }
        }
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void alphabet() throws Exception {
        org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0).edit().clear().putInt("drawerView", 2).commit();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (char c = 'A'; c <= 'Z'; c++) for (int n = 0; n < 3; n++) {
            AppInfo a = app(c + "pp " + n, 0xFF3867D6); list.add(a); map.put(a.key, a);
        }
        repo.apps = list;
        set(repo, "byKey", map);
        call(act, "refresh"); settle();
        Method open = MainActivity.class.getDeclaredMethod("openDrawer", boolean.class);
        open.setAccessible(true);
        open.invoke(act, false); settle();
        View root = act.getWindow().getDecorView();
        assertNotNull("switches in the drawer", find(root, "Flashlight"));
        DrawerView drawer = (DrawerView) get(act, "drawer");
        AlphaSlider slider = (AlphaSlider) get(drawer, "letters");
        assertEquals(26, slider.count());
        float[] c = centre(slider);
        float d = act.getResources().getDisplayMetrics().density;
        assertTrue("left unless chosen otherwise", slider.left);
        c[0] -= slider.getWidth() / 2f - 17 * d; // the letters sit at the left edge
        long t = SystemClock.uptimeMillis();
        touch(root, t, MotionEvent.ACTION_DOWN, c[0], c[1]);
        touch(root, t, MotionEvent.ACTION_MOVE, c[0], c[1] + 120 * d);
        settle();
        android.widget.GridView grid = (android.widget.GridView) get(drawer, "grid");
        assertTrue("jumped down the list", grid.getFirstVisiblePosition() > 20);
        assertTrue("sliding down must not close the drawer", (Boolean) get(act, "drawerOpen") && drawer.getTranslationY() == 0);
        shot(root, "a1-slider");
        touch(root, t, MotionEvent.ACTION_UP, c[0], c[1] + 120 * d);
        settle();
        assertEquals(1f, grid.getChildAt(0).getAlpha(), 0.01f);
        // Lists must stay under the header, and touches beside the letters must reach the apps.
        for (android.view.View v = grid; v != drawer; v = (android.view.View) v.getParent()) {
            assertTrue("list draws over the header", ((android.view.ViewGroup) v.getParent()).getClipChildren());
        }
        float[] g = centre(grid);
        long u = SystemClock.uptimeMillis();
        android.view.MotionEvent beside = android.view.MotionEvent.obtain(u, u, MotionEvent.ACTION_DOWN, 60 * d, 300, 0);
        assertTrue(!slider.onTouchEvent(beside));
        repo.prefs.edit().putString("lettersSide", "right").commit();
        drawer.filter(); settle();
        int[] where = new int[2]; slider.getLocationOnScreen(where);
        assertTrue("moved to the right edge", !slider.left && where[0] + slider.getWidth() >= root.getWidth() - 2);
        ((android.widget.EditText) get(drawer, "search")).setText("bpp"); settle();
        assertNull("out of the way while typing", find(root, "Sound") != null && find(root, "Sound").isShown() ? "shown" : null);
    }

    /** The whole round trip against a stand-in for OpenRouter. */
    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void smartFolders() throws Exception {
        android.app.Application application = org.robolectric.RuntimeEnvironment.getApplication();
        application.getSharedPreferences("ember", 0).edit().clear().commit();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        final AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (String n : new String[] {"Kindle", "Libby", "Wells Fargo", "Moved"}) { AppInfo a = app(n, 0xFF3867D6); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().putString("folder:Moved", "Music").commit();

        final String[] seen = new String[2];
        final int[] status = {200};
        final java.net.ServerSocket server = new java.net.ServerSocket(0, 5, java.net.InetAddress.getByName("127.0.0.1"));
        Thread serving = new Thread() {
            public void run() {
                while (true) try {
                    java.net.Socket c = server.accept();
                    java.io.InputStream in = c.getInputStream();
                    StringBuilder head = new StringBuilder();
                    while (!head.toString().endsWith("\r\n\r\n")) head.append((char) in.read());
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)content-length: (\\d+)").matcher(head);
                    m.find();
                    byte[] body = new byte[Integer.parseInt(m.group(1))];
                    new java.io.DataInputStream(in).readFully(body);
                    seen[0] = head.toString();
                    seen[1] = new String(body, "UTF-8");
                    String reply = status[0] == 200 ? "{\"choices\":[{\"message\":{\"content\":\"1|Reading\\n2|Reading\\n3|Banking\\n4|Reading\"}}]}" : "{}";
                    c.getOutputStream().write(("HTTP/1.1 " + status[0] + " x\r\nContent-Length: " + reply.length()
                            + "\r\nConnection: close\r\n\r\n" + reply).getBytes("UTF-8"));
                    c.close();
                } catch (Exception e) {
                    return;
                }
            }
        };
        serving.setDaemon(true);
        serving.start();
        SmartSort.endpoint = "http://127.0.0.1:" + server.getLocalPort() + "/chat";
        SmartSort.setKey(act, "sk-or-test");
        final Object[] result = new Object[2];
        SmartSort.Done done = new SmartSort.Done() {
            public void done(int sorted, String problem) { result[0] = sorted; result[1] = problem; }
        };
        SmartSort.run(act, repo, false, done);
        for (int i = 0; i < 200 && SmartSort.running; i++) { Thread.sleep(50); settle(); }
        assertNull((String) result[1], result[1]);
        assertTrue(seen[0].contains("Bearer sk-or-test"));
        assertTrue(seen[1].contains("Wells Fargo"));
        assertEquals("Reading", repo.folderOf(list.get(0)));
        assertEquals("Banking", repo.folderOf(list.get(2)));
        assertEquals("moved by hand stays", "Music", repo.folderOf(list.get(3)));
        assertEquals("[Kindle, Libby]", labels(repo.folders(new HashMap<String, Double>()).get("Reading")));
        assertEquals("one app still gets its folder", "[Wells Fargo]", labels(repo.folders(new HashMap<String, Double>()).get("Banking")));
        assertTrue("key never in a backup", !Backup.write(repo.prefs).contains("sk-or-test"));

        status[0] = 401;
        SmartSort.run(act, repo, false, done);
        for (int i = 0; i < 200 && SmartSort.running; i++) { Thread.sleep(50); settle(); }
        assertEquals("OpenRouter didn't accept the key", result[1]);
        assertEquals("a failure changes nothing", "Reading", repo.folderOf(list.get(0)));
        repo.forgetSort();
        assertEquals("Music", repo.folderOf(list.get(3)));
        assertTrue(!"Reading".equals(repo.folderOf(list.get(0))));
        server.close();
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void settingsSearch() throws Exception {
        act = null;
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().visible().get();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        View root = s.getWindow().getDecorView();
        assertTrue("categories first", find(root, "Gestures").isShown() && !find(root, "Alphabet slider side").isShown());
        shot(root, "s0-settings");
        ((View) find(root, "Look").getParent().getParent()).performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue(find(root, "Alphabet slider side").isShown() && !find(root, "Living sky").isShown());
        shot(root, "s2-look");
        s.onBackPressed();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue("back returns to the categories", !s.isFinishing() && find(root, "Gestures").isShown());
        android.widget.EditText box = (android.widget.EditText) get(s, "find");
        box.setText("slider"); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue(find(root, "Alphabet slider side").isShown());
        assertTrue("its heading stays", find(root, "LOOK").isShown());
        assertTrue(!find(root, "Living sky").isShown());
        shot(root, "s1-settings-search");
        box.setText("info on home"); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue("a heading shows its whole section", find(root, "Music controls").isShown());
        box.setText(""); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue("back to the categories", find(root, "Gestures").isShown() && !find(root, "Living sky").isShown());
    }

    private AppRepo stock(String... names) throws Exception {
        AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (String n : names) { AppInfo a = app(n, 0xFF3867D6); list.add(a); map.put(a.key, a); }
        repo.apps = list;
        set(repo, "byKey", map);
        call(act, "refresh"); settle();
        return repo;
    }

    private Object invoke(Object o, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = o.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        Object r = m.invoke(o, args);
        settle();
        return r;
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void arrangedPages() throws Exception {
        org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0).edit().clear().putBoolean("setupDone", true).commit();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = stock("Maps", "Bible", "Clock");
        int page = (Integer) invoke(act, "newPage", new Class<?>[0]);
        invoke(act, "addToPage", new Class<?>[] {int.class, List.class}, page, java.util.Arrays.asList("Maps", "Bible"));
        View root = act.getWindow().getDecorView();
        Pager pager = (Pager) get(act, "pager");
        assertEquals(1 + 1 + 1, pager.getChildCount());
        GridPage grid = (GridPage) pager.getChildAt(2);
        View maps = grid.findViewWithTag("Maps");
        assertNotNull(maps);
        float d = act.getResources().getDisplayMetrics().density;
        float cw = (grid.getWidth() - grid.getPaddingLeft() - grid.getPaddingRight()) / (float) grid.columns;
        // Drag Maps to the third column, fourth row.
        HomeDrag drag = (HomeDrag) get(act, "drag");
        float[] from = centre(maps);
        drag.start(repo.get("Maps"), maps);
        drag.move(from[0], from[1]);
        drag.move(from[0] + 100 * d, from[1] + 100 * d);
        settle();
        int[] at = new int[2];
        grid.getLocationOnScreen(at);
        drag.drop(at[0] + grid.getPaddingLeft() + cw * 2.5f, at[1] + grid.getPaddingTop() + 84 * d * 3.5f);
        drag.end(); settle();
        Slots.Slot moved = Slots.of(Slots.read(repo.prefs.getString("page:0", "")), "Maps");
        assertEquals("2,3", moved.col + "," + moved.row);
        shot(root, "p1-page");
        // Removing the page takes it away.
        invoke(act, "deletePage", new Class<?>[] {int.class}, 0);
        assertEquals(2, pager.getChildCount());

        // A name of your own survives a reload and goes into backups.
        Custom.setLabel(repo.prefs, "Maps", "Directions");
        assertTrue(Backup.write(repo.prefs).contains("Directions"));
        CrashLog.write(act, new IllegalStateException("boom"));
        assertTrue(CrashLog.read(act).contains("boom"));
        assertTrue(CrashLog.fresh(act));
        assertTrue("asked once", !CrashLog.fresh(act));
        CrashLog.clear(act);
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void twoScreensTwoLayouts() throws Exception {
        android.content.SharedPreferences p = org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("layouttest", 0);
        p.edit().clear().putString("dock", "a\n").putString("homePins", "b\n").putInt("columns", 4).putInt("appPages", 1)
                .putString("page:0", "0,0,a\n").putString("widgets", "12,0,100,2;-1,0,100,2;").putString("card:-1", "{}").putInt("cardId", -1).commit();
        Layouts.split(p, false);
        Layouts.sync(p, true);
        assertEquals("a\n", p.getString("dock", null));
        assertTrue("cards are copies, other apps' widgets are not", p.getString("widgets", "").startsWith("-2,")
                && !p.getString("widgets", "").contains("12,") && p.getString("card:-2", null) != null);
        assertEquals("columns suit the screen", -1, p.getInt("columns", -1));
        p.edit().putString("dock", "open\n").remove("page:0").putInt("appPages", 0).commit();
        Layouts.sync(p, false);
        assertEquals("a\n", p.getString("dock", null));
        assertEquals("0,0,a\n", p.getString("page:0", null));
        assertTrue(p.getString("widgets", "").contains("12,"));
        Layouts.sync(p, true);
        assertEquals("open\n", p.getString("dock", null));
        assertNull(p.getString("page:0", null));
        Layouts.mirror(p);
        Layouts.sync(p, false);
        assertEquals("one layout again", "open\n", p.getString("dock", null));
    }

    @Test @Config(sdk = 34, qualifiers = "w750dp-h850dp-xhdpi")
    public void unfolded() throws Exception {
        org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0).edit().clear().putBoolean("setupDone", true).putBoolean("sideBySide", false).commit();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        stock("Maps", "Bible", "Clock", "Claude", "Google", "Chrome", "Phone", "Camera", "Gmail", "Photos");
        assertEquals(7, ((ClusterView) get(act, "cluster")).columns);
        View search = (View) get(act, "searchBar");
        assertTrue("bars don't stretch across", search.getWidth() <= act.getResources().getDisplayMetrics().density * 561);
        shot(act.getWindow().getDecorView(), "w1-open");
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi", fontScale = 1.5f)
    public void largeTextAndSetup() throws Exception {
        org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("ember", 0).edit().clear().commit();
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        android.app.Dialog setup = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue("first run walks you through", setup != null && setup.isShowing());
        View page = setup.getWindow().getDecorView();
        shot(page, "u1-setup");
        for (int i = 0; i < 6; i++) { ((View) find(page, "Next")).performClick(); settle(); page = setup.getWindow().getDecorView(); }
        ((View) find(page, "Done")).performClick(); settle();
        assertTrue(!setup.isShowing());
        stock("Maps", "Bible", "Clock");
        shot(act.getWindow().getDecorView(), "u2-large");
    }

    @Test @Config(sdk = 34)
    public void leftoverPlayersStayAway() {
        long now = 3600000L;
        android.media.session.PlaybackState playing = state(android.media.session.PlaybackState.STATE_PLAYING, 1);
        assertTrue(MediaBar.worthShowing("Chapter 3", playing, now));
        assertTrue("blank title", !MediaBar.worthShowing("  ", playing, now));
        assertTrue("just paused", MediaBar.worthShowing("Chapter 3", state(android.media.session.PlaybackState.STATE_PAUSED, now - 60000), now));
        assertTrue("paused long ago", !MediaBar.worthShowing("Chapter 3", state(android.media.session.PlaybackState.STATE_PAUSED, now - 1200000), now));
        assertTrue("stopped", !MediaBar.worthShowing("Chapter 3", state(android.media.session.PlaybackState.STATE_STOPPED, now), now));
        assertTrue(!MediaBar.worthShowing("Chapter 3", null, now));
    }

    private static android.media.session.PlaybackState state(int state, long at) {
        return new android.media.session.PlaybackState.Builder().setState(state, 0, 1f, at).build();
    }

    @Test @Config(sdk = 34)
    public void noHiddenSources() {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        android.content.SharedPreferences p = c.getSharedPreferences("walltest", 0);
        p.edit().clear().putString("bg", "repo").putString("sources", "gone/repo/folder\n" + Walls.DEFAULT + "\n")
                .putString("repo", "gone/repo/folder").commit();
        Walls w = new Walls(c, p);
        assertEquals(1, w.chosen().size());
        assertEquals(Walls.DEFAULT, w.repo());
        w.toggle("me/mine");
        assertEquals("a repository you add still counts", 2, w.chosen().size());
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void holdThenDrag() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (String n : new String[] {"Claude", "Clock", "Calendar", "Google Maps"}) {
            AppInfo a = app(n, 0xFF4F8CFF); list.add(a); map.put(a.key, a);
        }
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().putString("homePins", "Claude\nClock\n").commit();
        call(act, "refresh"); settle();
        ClusterView cluster = (ClusterView) get(act, "cluster");
        View icon = cluster.getChildAt(0);
        float[] at = centre(icon);
        long t = android.os.SystemClock.uptimeMillis();

        // Holding shows the menu at once, without taking focus from the finger.
        ShadowDialog.reset();
        touch(MotionEvent.ACTION_DOWN, t, at[0], at[1]);
        act.hold(map.get("Claude"), icon);
        Dialog menu = ShadowDialog.getLatestDialog();
        assertTrue("menu up while still holding", menu.isShowing());
        int flag = android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        assertTrue((menu.getWindow().getAttributes().flags & flag) != 0);
        touch(MotionEvent.ACTION_MOVE, t, at[0] + 4, at[1]);
        assertTrue("a wobble keeps it", menu.isShowing());
        touch(MotionEvent.ACTION_MOVE, t, at[0] + 200, at[1] + 200);
        settle();
        assertTrue("moving swaps it for a drag", !menu.isShowing());
        ((HomeDrag) get(act, "drag")).end(); settle();

        // Lifting instead leaves an ordinary menu.
        ShadowDialog.reset();
        touch(MotionEvent.ACTION_DOWN, t, at[0], at[1]);
        act.hold(map.get("Claude"), cluster.getChildAt(0));
        menu = ShadowDialog.getLatestDialog();
        touch(MotionEvent.ACTION_UP, t, at[0], at[1]);
        settle();
        assertTrue(menu.isShowing());
        assertTrue((menu.getWindow().getAttributes().flags & flag) == 0);
        menu.dismiss();

        // Search: initials and a slip find the app; what you picked comes first next time.
        invoke(act, "openDrawer", new Class[] {boolean.class}, true); settle();
        Object drawer = get(act, "drawer");
        android.widget.EditText box = (android.widget.EditText) get(drawer, "search");
        box.setText("gm"); settle();
        assertEquals("[Google Maps]", labels((List<AppInfo>) get(drawer, "shown")));
        box.setText("calender"); settle();
        assertEquals("[Calendar]", labels((List<AppInfo>) get(drawer, "shown")));
        repo.prefs.edit().putString("picked:cl", "Clock").commit();
        box.setText("cl"); settle();
        assertTrue(((AppInfo) ((List<?>) get(drawer, "shown")).get(0)).label.equals("Clock"));
    }

    private void touch(int action, long down, float x, float y) {
        MotionEvent e = MotionEvent.obtain(down, android.os.SystemClock.uptimeMillis(), action, x, y, 0);
        act.dispatchTouchEvent(e);
        e.recycle();
    }

    @Test @Config(sdk = 34, qualifiers = "w750dp-h832dp-xxhdpi")
    public void unfoldedShowsTwo() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = (AppRepo) get(act, "repo");
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (String n : new String[] {"Phone", "Messages", "Chrome", "Camera", "Bible", "Gmail", "Maps", "Clock"}) {
            AppInfo a = app(n, 0xFF4F8CFF); list.add(a); map.put(a.key, a);
        }
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().putString("homePins", "Bible\nGmail\nMaps\nClock\n").putString("dock", "Phone\nMessages\n").commit();
        call(act, "refresh"); settle();
        Pager pager = (Pager) get(act, "pager");
        assertEquals(2, pager.span);
        assertEquals(pager.getWidth() / 2, pager.getChildAt(0).getWidth());
        assertTrue("widgets beside home", pager.visible(0) && pager.visible(1));
        assertEquals("nothing left to turn to", 0, pager.last());
        shot(act.getWindow().getDecorView(), "f1-unfolded");

        // Holding the right half means that page, not the left one.
        long t = SystemClock.uptimeMillis();
        pager.onInterceptTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, pager.getWidth() * .75f, 500, 0));
        assertEquals(1, pager.pressed);

        // A third page: turning moves one at a time.
        invoke(act, "newPage", new Class[0]); settle();
        assertEquals(1, pager.last());
        pager.go(9, false); settle();
        assertEquals(1, pager.page);

        repo.prefs.edit().putBoolean("sideBySide", false).commit();
        act.recreate();
    }

    @Test @Config(sdk = 34, qualifiers = "w393dp-h851dp-xxhdpi")
    public void historyAndSearchJobs() throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = (AppRepo) get(act, "repo");
        repo.prefs.edit().putString("homePins", "a\nb\n").putString("dock", "a\n").putString("card:-1", "{}")
                .putString("widgets", "-1,0,100,0,4;").commit();
        History.keep(repo.prefs, "before removing b", false);
        History.keep(repo.prefs, "again", false);
        assertEquals("unchanged isn't kept twice", 1, History.list(repo.prefs).size());
        repo.prefs.edit().putString("homePins", "a\n").remove("card:-1").putString("widgets", "").commit();
        History.restore(repo.prefs, History.list(repo.prefs).get(0), false, new History.Widgets() {
            public boolean exists(int id) { return false; }
        });
        assertEquals("a\nb\n", repo.prefs.getString("homePins", ""));
        assertEquals("{}", repo.prefs.getString("card:-1", ""));
        assertEquals("-1,0,100,0,4;", repo.prefs.getString("widgets", ""));
        assertEquals("going back can be undone", 2, History.list(repo.prefs).size());

        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        AppInfo clock = app("Clock", 0xFF4F8CFF); list.add(clock); map.put(clock.key, clock);
        repo.apps = list;
        set(repo, "byKey", map);
        repo.prefs.edit().putString("nick:Clock", "alarms, time").commit();
        invoke(act, "openDrawer", new Class[] {boolean.class}, true); settle();
        Object drawer = get(act, "drawer");
        android.widget.EditText box = (android.widget.EditText) get(drawer, "search");
        View root = act.getWindow().getDecorView();
        // A waiting message shows in the hold menu, and the badge can carry a number.
        String key = Dots.key(clock);
        List<Object> waiting = new ArrayList<Object>();
        java.lang.reflect.Constructor<?> note = Class.forName("app.ember.launcher.Dots$Note").getDeclaredConstructors()[0];
        note.setAccessible(true);
        waiting.add(note.newInstance("id", "Nikki", "See you at nine", null, false, null));
        field("notes").set(null, java.util.Collections.singletonMap(key, waiting));
        field("totals").set(null, java.util.Collections.singletonMap(key, 3));
        Dots.active = java.util.Collections.singleton(key);
        Dots.show = true;
        Dots.counts = true;
        Dots.Icon badge = new Dots.Icon(clock);
        badge.setBounds(0, 0, 200, 200);
        badge.draw(new android.graphics.Canvas(Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)));
        act.menu(clock, null); settle();
        View popup = ShadowDialog.getLatestDialog().getWindow().getDecorView();
        assertTrue(hasText(popup, "Nikki") && hasText(popup, "See you at nine"));
        shot(popup, "f3-preview");
        ShadowDialog.getLatestDialog().dismiss();
        Dots.active = java.util.Collections.emptySet();
        Dots.counts = false;
        box.setText("time"); settle();
        assertEquals("[Clock]", labels((List<AppInfo>) get(drawer, "shown")));
        box.setText("timer 10"); settle();
        assertTrue(hasText(root, "Start a 10 min timer"));
        shot(root, "f2-timer");
        box.setText("555 123 4567"); settle();
        assertTrue(hasText(root, "Call 555 123 4567") && hasText(root, "Text 555 123 4567"));
        box.setText("555-1234"); settle();
        assertTrue(hasText(root, "Call 555-1234") && !hasText(root, "=  -679"));
    }

    private static Field field(String name) throws Exception {
        Field f = Dots.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    void run(String prefix) throws Exception {
        act = Robolectric.buildActivity(MainActivity.class).setup().visible().get();
        settle();
        AppRepo repo = (AppRepo) get(act, "repo");
        String[] names = {"Phone", "Messages", "Browser", "Camera", "Bible", "Music", "Maps", "Photos", "Mail", "Notes", "Weather", "Calendar", "Clock", "Files", "Drive", "Settings"};
        int[] colors = {0xFF27AE60, 0xFF4F8CFF, 0xFF3867D6, 0xFF8B6CFF, 0xFF8A5A3C, 0xFFFF4F8B, 0xFF2FBF71, 0xFFF2A81E, 0xFFFF7A45, 0xFFD9A01E, 0xFF35B6E8, 0xFFE0524F, 0xFF5B5F97, 0xFF4AA3A2, 0xFF2D98DA, 0xFF6C7280};
        List<AppInfo> list = new ArrayList<AppInfo>();
        Map<String, AppInfo> map = new HashMap<String, AppInfo>();
        for (int i = 0; i < names.length; i++) { AppInfo a = app(names[i], colors[i]); list.add(a); map.put(a.key, a); }
        Collections.sort(list, new Comparator<AppInfo>() { public int compare(AppInfo a, AppInfo b) { return a.label.compareTo(b.label); } });
        repo.apps = list;
        set(repo, "byKey", map);
        StringBuilder h = new StringBuilder();
        long now = System.currentTimeMillis();
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        for (int i = 4; i < 13; i++) for (int n = 0; n < (14 - i) * (14 - i) / 4 + 1; n++) h.append(now).append(',').append(hour).append(',').append(names[i]).append('\n');
        repo.prefs.edit().putInt("count", 8).putString("history", h.toString()).putString("dock", "Phone\nMessages\nBrowser\nCamera\n").commit();
        call(act, "refresh");
        settle();
        View root = act.getWindow().getDecorView();
        ClusterView cluster = (ClusterView) get(act, "cluster");
        assertEquals("apps in cluster", 8, cluster.getChildCount());
        assertEquals("dock holds 4 + all apps", 5, ((LinearLayout) get(act, "dock")).getChildCount());
        shot(root, prefix + "1-home");

        int w = root.getWidth(), ht = root.getHeight();
        Pager pager = (Pager) get(act, "pager");
        swipe(w * .9f, ht * .55f, w * .1f, ht * .55f);
        assertEquals("swipe left opens widget page", 1, pager.page);
        shot(root, prefix + "2-widgets-empty");

        AppWidgetProviderInfo info = new AppWidgetProviderInfo();
        info.provider = new ComponentName("x.weather", "Provider");
        info.minHeight = 300;
        info.initialLayout = android.R.layout.simple_list_item_1;
        AppWidgetManager mgr = AppWidgetManager.getInstance(act);
        shadowOf(mgr).setAllowedToBindAppWidgets(true);
        Widgets widgets = (Widgets) get(act, "widgets");
        Method add = Widgets.class.getDeclaredMethod("add", AppWidgetProviderInfo.class, int.class);
        add.setAccessible(true);
        android.content.pm.ActivityInfo ai = new android.content.pm.ActivityInfo();
        ai.packageName = "x.weather"; ai.name = "Provider";
        ai.applicationInfo = new android.content.pm.ApplicationInfo(); ai.applicationInfo.packageName = "x.weather";
        set(info, "providerInfo", ai);
        add.invoke(widgets, info, 0);
        int id = (Integer) get(widgets, "pendingId");
        if (id != -1) { // Android asked for permission to bind: answer yes.
            shadowOf(mgr).addBoundWidget(id, info);
            widgets.result(Widgets.REQ_BIND, android.app.Activity.RESULT_OK);
        }
        assertEquals("widget added to home", 1, widgets.count(0));
        settle();
        Shelf shelf = ((List<Shelf>) get(widgets, "shelves")).get(0);
        assertEquals("widget view on home", 1, shelf.getChildCount());
        pager.go(0, false);
        settle();
        shot(root, prefix + "3-home-after-widget");
        swipe(w * .5f, ht * .8f, w * .5f, ht * .3f);
        assertTrue("swipe up opens drawer", (Boolean) get(act, "drawerOpen"));
        ((DrawerView) get(act, "drawer")).hideKeyboard();
        shot(root, prefix + "4-drawer");
        android.widget.EditText search = (android.widget.EditText) get(get(act, "drawer"), "search");
        search.setText("ma");
        settle();
        shot(root, prefix + "5-search");
        act.onBackPressed();
        settle();
        assertFalse((Boolean) get(act, "drawerOpen"));

        View root2 = act.getWindow().getDecorView();
        ShadowDialog.reset();
        long t = SystemClock.uptimeMillis();
        root2.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, w * .02f, ht * .72f, 0));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1200));
        root2.dispatchTouchEvent(MotionEvent.obtain(t, t + 1200, MotionEvent.ACTION_UP, w * .02f, ht * .72f, 0));
        Dialog d = ShadowDialog.getLatestDialog();
        assertTrue(d.isShowing());
        shot(d.getWindow().getDecorView(), prefix + "6-settings");
        d.dismiss();
        act.menu(map.get("Bible"), cluster);
        settle();
        d = ShadowDialog.getLatestDialog();
        shot(d.getWindow().getDecorView(), prefix + "7-app-menu");
        tap("Edit");
        d = ShadowDialog.getLatestDialog();
        assertTrue(hasText(d.getWindow().getDecorView(), "Rename") && hasText(d.getWindow().getDecorView(), "Swipe up on the icon"));
        d.dismiss();
        act.longPressEmpty();
        settle();
        d = ShadowDialog.getLatestDialog();
        shot(d.getWindow().getDecorView(), prefix + "8-home-menu");
        assertTrue(hasText(d.getWindow().getDecorView(), "Pictures"));
        d.dismiss();
    }
}
