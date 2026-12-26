package app.ember.launcher;

import java.util.*;

public class CoreTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); System.out.println("ok  " + what); }

    private static boolean near(String clock, int minutes) {
        int m = Integer.parseInt(clock.substring(0, 2)) * 60 + Integer.parseInt(clock.substring(3));
        return Math.abs(m - minutes) <= 3;
    }

    public static void main(String[] args) {
        long now = 100 * Ranker.DAY;
        List<Ranker.Event> e = new ArrayList<Ranker.Event>();
        e.add(new Ranker.Event("morning", now - Ranker.DAY, 8));
        e.add(new Ranker.Event("evening", now - Ranker.DAY, 20));
        check(Ranker.top(Ranker.score(e, now, 8, 3), 1).get(0).equals("morning"), "morning app leads in the morning");
        check(Ranker.top(Ranker.score(e, now, 20, 3), 1).get(0).equals("evening"), "evening app leads in the evening");
        e.clear();
        e.add(new Ranker.Event("old", now - 9 * Ranker.DAY, 8));
        e.add(new Ranker.Event("new", now, 8));
        check(Ranker.top(Ranker.score(e, now, 8, 3), 2).get(0).equals("new"), "recent use outranks old use");
        check(Ranker.score(Collections.singletonList(new Ranker.Event("a", now, 23)), now, 0, 3).get("a") > 2, "midnight wraps");

        e.clear();
        for (int i = 0; i < 20; i++) e.add(new Ranker.Event("habit", now - 5 * Ranker.DAY, 8));
        for (int i = 0; i < 4; i++) e.add(new Ranker.Event("files", now - 3_600_000L, 8));
        check(Ranker.top(Ranker.score(e, now, 8, 1), 1).get(0).equals("files"), "today's use beats last week's habit");
        check(Ranker.top(Ranker.score(e, now, 8, 5), 1).get(0).equals("habit"), "the long view keeps the habit");

        check(Match.rank("Google Maps", "gm") == Match.INITIALS && Match.rank("YouTube", "yt") == Match.INITIALS, "initials");
        check(Match.rank("Calendar", "calender") == Match.TYPO && Match.rank("Chrome", "chrmoe") == Match.TYPO, "one slip");
        check(Match.rank("Camera", "cam") == Match.START && Match.rank("Bible", "xyz") == Match.NONE, "plain matches");
        check(Match.rank("Maps", "mail") == Match.NONE && Match.rank("Gmail", "mail") == Match.INSIDE, "no wild guesses");

        check(Commands.timer("timer 10") == 600 && Commands.timer("1h 30m timer") == 5400, "timers");
        check(Commands.timer("set a timer for 90 seconds") == 90 && Commands.timer("timer") == 0 && Commands.timer("10") == 0, "timer wording");
        check(Commands.alarm("alarm 7:30")[0] == 7 && Commands.alarm("alarm 730pm")[0] == 19 && Commands.alarm("wake me at 12am")[0] == 0, "alarms");
        check(Commands.alarm("alarm 25") == null && Commands.alarm("alarm clock") == null, "not alarms");
        check("+15551234567".equals(Commands.phone("+1 (555) 123-4567")) && Commands.phone("12+30") == null && Commands.phone("2026") == null, "numbers");

        check(Folders.of("com.sirma.mobile.bible.android", "Bible", -1).equals("Faith"), "Bible goes in Faith");
        check(Folders.of("com.amazon.mShop.android.shopping", "Amazon Shopping", -1).equals("Shopping"), "Amazon goes in Shopping");
        check(Folders.of("com.alltrails.alltrails", "AllTrails", -1).equals("Travel"), "AllTrails goes in Travel");
        check(Folders.of("com.adobe.scan.android", "Adobe Scan", -1).equals("Documents"), "Adobe Scan goes in Documents");
        check(Folders.of("com.proximabeta.aoe", "Age of Empires Mobile", 0).equals("Games"), "games use Android's category");
        check(Folders.of("com.android.vending", "Play Store", -1).equals("Google"), "Play Store is not Money");
        check(Folders.of("com.anthropic.claude", "Claude", 7).equals("AI"), "Claude is not just Work");
        check(Folders.of("com.google.android.googlequicksearchbox", "Google", 7).equals("Google"), "Google app");
        check(Folders.of("com.google.android.calendar", "Calendar", 7).equals("Calendar"), "calendar");
        check(Folders.of("com.sec.android.app.voicenote", "Voice Recorder", 7).equals("Notes & lists"), "recorder");
        check(Folders.of("com.findmeglutenfree", "Find Me Gluten Free", -1).equals("Food"), "gluten free finder is Food");
        check(Folders.of("com.bethhaven.app", "Beth Haven Baptist Church", -1).equals("Faith"), "church app is Faith");
        check(Folders.of("ak.alizandro.smartaudiobookplayer", "Smart AudioBook Player", 1).equals("Audiobooks"), "audiobooks");
        check(Folders.of("com.chickfila.cfaflagship", "Chick-fil-A", -1).equals("Food"), "Chick-fil-A is Food");
        check(Folders.of("com.etrade.mobilepro.activity", "E*TRADE", 7).equals("Investing"), "E*TRADE is Investing");
        check(Folders.of("com.wf.wellsfargomobile", "Wells Fargo", 7).equals("Banking"), "Wells Fargo is Banking");
        check(Folders.of("com.citi.citimobile", "Citi Mobile", 7).equals("Banking"), "Citi Mobile is Banking");
        check(Folders.of("org.example.cu", "CUTXMOBILE", 7).equals("Banking"), "CUTXMOBILE is Banking");
        check(Folders.of("com.myfico.mobile", "myFICO", 7).equals("Banking"), "myFICO is Banking");
        check(Folders.of("com.experian.android", "Experian", 7).equals("Banking"), "Experian is Banking");
        check(Folders.of("com.equifax.myequifax", "myEquifax", 7).equals("Banking"), "myEquifax is Banking");
        check(Folders.of("com.quicken.simplifi", "Quicken", 7).equals("Banking"), "Quicken is Banking");
        check(Folders.of("com.transunion.tu", "TransUnion", 7).equals("Banking"), "TransUnion is Banking");
        check(Folders.of("com.ratta.supernote", "Supernote Partner", 7).equals("Devices"), "Supernote Partner is Devices");
        check(Folders.of("cc.seeed.seeedash", "Seeedash", 7).equals("Devices"), "Seeedash is Devices");
        check(Folders.of("com.govee.home", "Govee Home", 7).equals("Smart home"), "Govee Home is Smart home");
        check(Folders.of("com.verisign.mvip.main", "VIP Access", 7).equals("Passwords & security"), "VIP Access is Passwords & security");
        check(Folders.of("com.pcloud.pcloud", "pCloud", 7).equals("Files"), "pCloud is Cloud storage");
        check(Folders.of("com.purplebrain.anylist", "AnyList", 7).equals("Grocery"), "AnyList is Grocery");
        check(Folders.of("org.localsend.localsend_app", "LocalSend", 7).equals("Files"), "LocalSend is Files");
        check(Folders.of("com.example.thing", "Thing", 7).equals("Other"), "Thing is Other");
        check(Folders.of("com.sec.android.app.myfiles", "My Files", 7).equals("Files"), "the file manager is Files");
        java.util.List<Slots.Slot> page = Slots.read("0,0,a\n1,0,b\n");
        check(Slots.put(page, "a", 1, 0, 4, 5) && Slots.of(page, "b").col == 0, "icons swap places");
        check(Slots.put(page, "c", 1, 0, 4, 5) && Slots.of(page, "a").col == 2, "a newcomer pushes the other to a gap");
        check(!Slots.put(Slots.read("0,0,a\n"), "z", 0, 0, 1, 1), "a full page takes no more");
        java.util.Map<Integer, String> ai = AiSort.read("Here you go:\n1|Reading\n**2|Banking**\n3|Kindle|Reading\n9|Nope\nx|y", 3);
        check(ai.size() == 3 && ai.get(0).equals("Reading") && ai.get(1).equals("Banking") && ai.get(2).equals("Reading"),
                "the model's lines are read and noise ignored");
        check(Folders.of("com.example.zzz", "Zzz", -1).equals("Other"), "unknown apps go in Other");

        Map<String, Double> opens = new HashMap<String, Double>(), time = new HashMap<String, Double>();
        time.put("reader", 3_600_000d * 20);
        time.put("blip", 5_000d);
        opens.put("chat", 30d);
        Map<String, Double> mix = Ranker.blend(opens, time);
        check(mix.containsKey("reader") && !mix.containsKey("blip"), "screen time counts, seconds-long blips do not");

        check(Schedule.shows(1, Calendar.SUNDAY, 9) && !Schedule.shows(1, Calendar.MONDAY, 9), "Sunday widgets");
        check(Schedule.shows(2, Calendar.FRIDAY, 9) && !Schedule.shows(2, Calendar.SATURDAY, 9), "work day widgets");
        check(Schedule.shows(5, Calendar.MONDAY, 19) && !Schedule.shows(5, Calendar.MONDAY, 9), "evening widgets");
        check(SystemSettings.search("blue").get(0)[0].equals("Bluetooth"), "search finds Bluetooth");
        check(SystemSettings.search("bright").get(0)[0].equals("Display"), "brightness finds Display");
        check(SystemSettings.search("b").isEmpty(), "one letter shows no settings");

        List<Grid.Box> g = new ArrayList<Grid.Box>();
        Grid.Box top = new Grid.Box(0, 0, 4, 5), low = new Grid.Box(0, 12, 2, 5), fresh = new Grid.Box(0, -1, 4, 3);
        g.add(top); g.add(low); g.add(fresh);
        Grid.settle(g, null);
        check(low.row == 12, "gaps left by the user stay");
        check(fresh.row == 17, "new widgets go to the bottom");
        Grid.Box drop = new Grid.Box(0, 10, 2, 5);
        g.add(drop);
        Grid.settle(g, drop);
        check(drop.row == 10 && low.row == 15 && !fresh.hits(low), "a drop pushes what it covers");

        check(SearchEngines.url(2, "", "a b&c").equals("https://duckduckgo.com/?q=a+b%26c"), "engine address is encoded");
        check(SearchEngines.url(0, "", "x") == null, "default engine is the phone's");
        check(SearchEngines.url(6, "https://kagi.com/search?q=%s", "x").equals("https://kagi.com/search?q=x"), "own engine");
        check(!SearchEngines.valid("javascript:%s") && !SearchEngines.valid("https://x.com"), "bad engine addresses refused");


        check("14".equals(Calc.solve("2+3*4")), "sums follow precedence");
        check("20".equals(Calc.solve("(2+3) x 4")), "brackets and x");
        check("7.5".equals(Calc.solve("15% * 50")), "percent");
        check("21.1111 c".equals(Calc.solve("70 f to c")), "temperature");
        check("8.0467 km".equals(Calc.solve("5 mi in km")), "distance");
        check(Calc.solve("5 kg in miles") == null && Calc.solve("bible") == null && Calc.solve("911") == null
                && Calc.solve("1/0") == null && Calc.solve("((((") == null, "not everything is a sum");
        check(Plans.total() == 1189, "1189 chapters");
        check(Plans.reading(0, 9, 21).equals("Proverbs 21"), "Proverbs follows the date");
        check(Plans.reading(2, 0, 1).equals("Matthew 1") && Plans.reading(2, 259, 1).equals("Revelation 22"), "New Testament");
        check(Plans.reading(3, 0, 1).startsWith("Genesis 1 to") && Plans.reading(3, 364, 1).endsWith("Revelation 22"), "Bible in a year");
        check(Weather.words(61).equals("Rain") && Weather.words(0).equals("Clear"), "weather words");
        int[] dry = {0, 3, 3}, wetLater = {0, 10, 70}, chance = {20, 30, 80};
        check(Weather.soon(3, dry, new int[] {0, 10, 20}) == -1, "no warning on a dry day");
        check(Weather.soon(3, wetLater, chance) == 2, "warns for the first likely hour");
        check(Weather.soon(63, dry, chance) == -2, "already raining");

        float[][] boxes = {{1000, 1400}, {1000, 500}, {600, 1400}, {2000, 700}};
        for (float[] box : boxes) for (int n : new int[] {1, 5, 9, 12}) {
            float[] r = new float[n];
            for (int i = 0; i < n; i++) r[i] = 160 - i * 6;
            float[][] p = Pack.pack(r, box[0], box[1], 8, 1.15f);
            for (int i = 0; i < n; i++) {
                if (p[i][0] - p[i][2] < -0.5 || p[i][0] + p[i][2] > box[0] + 0.5
                        || p[i][1] - p[i][2] < -0.5 || p[i][1] + p[i][2] > box[1] + 0.5) check(false, "inside box");
                for (int j = 0; j < i; j++) {
                    if (Math.hypot(p[i][0] - p[j][0], p[i][1] - p[j][1]) < p[i][2] + p[j][2] - 0.5) check(false, "no overlap");
                }
            }
        }
        check(true, "circles stay inside the box without overlapping");

        check(Screens.wide(1812, 2176) && !Screens.wide(904, 2316) && !Screens.wide(1080, 2340), "inner screen is wide, cover and phones are tall");
        check(Museums.url(Museums.MET + "still life", 3).contains("v1.1/search?q=still+life") && Museums.url(Museums.MET + "still life", 3).contains("offset=120"), "the Met search is the current one and pages by day");
        check(Museums.url(Museums.ARTIC + "impressionism", 16).contains("page=2") && Museums.url(Museums.ARTIC + "impressionism", 0).contains("is_public_domain"), "Art Institute search is public domain only");
        check(SearchEngines.shortcut("w tokyo tower", "")[1].equals("https://en.wikipedia.org/w/index.php?search=tokyo+tower") && SearchEngines.shortcut("w", "") == null
                && SearchEngines.shortcut("zzz hi", "") == null && SearchEngines.shortcut("x hi there", "x=https://example.com/?q=%s")[1].equals("https://example.com/?q=hi+there")
                && SearchEngines.shortcut("w a", "w=not-a-web-address")[0].equals("Wikipedia"), "web shortcuts");
        String hookUrl = "https://discord.com/api/webhooks/123456789012345678/abcdefghijklmnopqrstuvwxyz0123456789";
        check(Hook.valid(hookUrl) && !Hook.valid("https://evil.example/api/webhooks/123456789012345678/abcdefghijklmnopqrstuvwxyz") && !Hook.valid(null)
                && !Hook.valid(hookUrl + "?x=1") && !Hook.valid("http://discord.com/api/webhooks/123456789012345678/abcdefghijklmnopqrstuvwxyz"), "only Discord webhooks accepted");
        check(Hook.body("a \"b\"\nc\\d").equals("{\"content\":\"Ember crash\\n```\\na \\\"b\\\"\\nc\\\\d\\n```\"}") && Hook.body(new String(new char[5000]).replace('\0', 'x')).length() < 2000, "report body is valid JSON and fits");
        check(Recent.add("a b\nc d", "C D ", 5).equals("C D\na b") && Recent.add("x", "y", 5).equals("x") && Recent.add("1 2\n3 4\n5 6", "7 8", 2).equals("7 8\n1 2")
                && Recent.remove("a b\nc d", "a b").equals("c d") && Recent.list(null).isEmpty(), "recent lists");
        check(Quiet.active(23, 22, 7) && Quiet.active(3, 22, 7) && !Quiet.active(12, 22, 7) && Quiet.active(9, 8, 17) && !Quiet.active(17, 8, 17) && !Quiet.active(5, 5, 5)
                && Quiet.clock(0).equals("12 am") && Quiet.clock(13).equals("1 pm"), "quiet hours");
        check(Daily.line(1, 0).contains("Psalm") && Daily.line(2, 17).equals(Daily.line(2, 17 + Daily.SAYINGS.length)) && Daily.line(0, 3).isEmpty() && !Daily.line(1, -5).isEmpty(), "line of the day");
        String[] mo = Money.parse("20 USD to eur");
        String[] sy = Money.parse("$50 to eur"), nm = Money.parse("20 dollars in pounds");
        check(sy != null && sy[0].equals("50") && sy[1].equals("USD") && sy[2].equals("EUR") && nm != null && nm[1].equals("USD") && nm[2].equals("GBP")
                && Money.parse("5 dollars to dollars") == null && Money.parse("5 foo to bar") == null && Money.parse("5 miles to km") == null, "currency symbols and names");
        check(mo != null && mo[0].equals("20") && mo[1].equals("USD") && mo[2].equals("EUR") && Money.parse("5 kg to lb") == null && Money.parse("5 usd to usd") == null
                && Money.parse("1,500 jpy in gbp")[0].equals("1500") && Math.abs(Money.rate("{\"amount\":1.0,\"rates\":{\"EUR\":0.9215}}", "EUR") - 0.9215) < 1e-9 && Money.rate("{}", "EUR") == 0
                && Money.show(20, 0.92, "EUR").equals("18.40 EUR"), "currency");
        java.util.List<Slots.Slot> pg = new java.util.ArrayList<Slots.Slot>();
        for (String k : new String[] {"a", "b", "c", "d"}) pg.add(new Slots.Slot(k, pg.size(), 0)); // a b c d in a row, then a gap
        pg.add(new Slots.Slot("f", 0, 1));
        check(Slots.reflow(pg, "x", 1, 0, 5, 3) && Slots.at(pg, 1, 0).key.equals("x") && Slots.at(pg, 2, 0).key.equals("b")
                && Slots.at(pg, 4, 0).key.equals("d") && Slots.at(pg, 0, 0).key.equals("a") && Slots.at(pg, 0, 1).key.equals("f"), "a new icon pushes the run along");
        check(Slots.reflow(pg, "a", 3, 0, 5, 3) && Slots.at(pg, 3, 0).key.equals("a") && Slots.at(pg, 0, 0).key.equals("x")
                && Slots.at(pg, 1, 0).key.equals("b") && Slots.at(pg, 2, 0).key.equals("c") && pg.size() == 6, "dragging forward closes the gap it left");
        java.util.List<Slots.Slot> full = new java.util.ArrayList<Slots.Slot>();
        for (int i = 0; i < 6; i++) full.add(new Slots.Slot("k" + i, i % 3, i / 3));
        check(!Slots.reflow(full, "new", 0, 0, 3, 2) && full.size() == 6 && Slots.at(full, 0, 0).key.equals("k0"), "a full page is left alone");
        check(Match.rank("YT Music", "ytm") == Match.FUZZY && Match.rank("WhatsApp", "wtsp") == Match.FUZZY
                && Match.rank("Calendar", "xyz") == Match.NONE && Match.rank("Calculator", "cxz") == Match.NONE && Match.rank("Maps", "ma") == Match.START
                && Match.rank("YT Music", "tm") == Match.NONE, "fuzzy matching finds scattered letters, not stray ones");
        Object[] ev = Commands.event("Dinner with Sam friday 7pm", java.time.LocalDate.of(2026, 12, 25)); // a Friday
        Object[] ev2 = Commands.event("call mum tomorrow 9:30", java.time.LocalDate.of(2026, 12, 25));
        check(ev != null && ev[0].equals("Dinner with Sam") && ev[1].equals(java.time.LocalDateTime.of(2027, 1, 1, 19, 0))
                && ev2 != null && ev2[1].equals(java.time.LocalDateTime.of(2026, 12, 26, 9, 30))
                && Commands.event("meet friday 7", java.time.LocalDate.of(2026, 12, 25)) == null && Commands.event("weather tomorrow", java.time.LocalDate.of(2026, 12, 25)) == null, "typed events");
        check(Suggest.parse("[\"rain\",[\"rain today\",\"rain radar\",\"rain\"]]", "rain", 5).size() == 2
                && Suggest.parse("nonsense", "x", 5).isEmpty(), "suggestions are read");
        String ql = Places.query("Joe's Cafe", 30.2672, -97.7431, 8000);
        check(ql != null && ql.contains("30.27,-97.74") && ql.contains("Joe.s Cafe") && Places.query("a;b", 1, 1, 1) == null && Places.query("ab", 1, 1, 1) == null, "places query is safe");
        java.util.List<Places.Place> nearby = Places.parse("{\"elements\":[{\"type\":\"node\",\"lat\":30.30,\"lon\":-97.74,\"tags\":{\"name\":\"Far\",\"amenity\":\"cafe\"}},"
                + "{\"type\":\"way\",\"center\":{\"lat\":30.268,\"lon\":-97.743},\"tags\":{\"name\":\"Near\",\"shop\":\"books\"}}]}", 30.2672, -97.7431, 5);
        check(nearby.size() == 2 && nearby.get(0).name.equals("Near") && nearby.get(0).meters < 200 && Places.far(350, false).equals("350 m") && Places.far(1200, false).equals("1.2 km")
                && Places.far(1609, true).equals("1.0 mi"), "places are read and sorted by distance");
        check(TwoFinger.swipe(4, -150, 1.0f, 100) == -1 && TwoFinger.swipe(0, 150, 1.1f, 100) == 1 && TwoFinger.swipe(0, 60, 1, 100) == 0
                && TwoFinger.swipe(100, 120, 1, 100) == 0 && TwoFinger.swipe(0, 200, 0.5f, 100) == 0 && TwoFinger.swipe(0, 200, 1.6f, 100) == 0, "two-finger swipes are not pinches");
        java.time.LocalDateTime when2 = java.time.LocalDateTime.of(2026, 12, 25, 13, 46);
        check(VaultNote.fileName(when2, "Buy milk: eggs/bread?").equals("2026-12-25 1346 Buy milk eggs bread.md")
                && VaultNote.fileName(when2, "   ").equals("2026-12-25 1346.md") && VaultNote.fileName(when2, "a very long thought that keeps going on and on without any end at all").length() < 60
                && VaultNote.content(when2, "Hello ", "voice").equals("---\ncreated: 2026-12-25T13:46\nsource: Ember\ntags: [voice]\n---\n\nHello\n"), "vault notes are named and written");
        java.util.List<Grid.Box> pair = new java.util.ArrayList<Grid.Box>();
        pair.add(new Grid.Box(0, 10, 4, 6)); // a full-width widget lower down
        Grid.Box lifted = new Grid.Box(0, 11, 4, 5); // the one from the top, dropped on it
        check(Grid.swap(pair, lifted, 0, 0, 4) == 0 && pair.get(0).row == 0 && pair.get(0).col == 0, "two widgets trade places");
        java.util.List<Grid.Box> crowd = new java.util.ArrayList<Grid.Box>();
        crowd.add(new Grid.Box(0, 10, 2, 6));
        crowd.add(new Grid.Box(2, 10, 2, 6));
        check(Grid.swap(crowd, new Grid.Box(0, 10, 4, 5), 0, 0, 4) == -1, "no trade when it lands on two");
        java.util.List<Slots.Slot> sw = new java.util.ArrayList<Slots.Slot>();
        sw.add(new Slots.Slot("a", 0, 0));
        sw.add(new Slots.Slot("b", 1, 0));
        check(Slots.room(sw, "a", 1, 0, 4, 2, Slots.SWAP, 1, 0) && Slots.at(sw, 1, 0).key.equals("a") && Slots.at(sw, 0, 0).key.equals("b"), "swap trades places");
        java.util.List<Slots.Slot> pu = new java.util.ArrayList<Slots.Slot>();
        for (String k : new String[] {"a", "b", "c"}) pu.add(new Slots.Slot(k, pu.size(), 1)); // a b c across the middle row of 4x3
        check(Slots.push(pu, "x", 1, 1, 4, 3, 1, 0) && Slots.at(pu, 1, 1).key.equals("x") && Slots.at(pu, 2, 1).key.equals("b")
                && Slots.at(pu, 3, 1).key.equals("c") && Slots.at(pu, 0, 1).key.equals("a"), "pushing sends a line on ahead");
        java.util.List<Slots.Slot> wall = new java.util.ArrayList<Slots.Slot>();
        for (String k : new String[] {"a", "b", "c", "d"}) wall.add(new Slots.Slot(k, wall.size(), 0)); // a full top row
        check(Slots.push(wall, "x", 3, 0, 4, 2, 1, 0) && Slots.at(wall, 3, 0).key.equals("x") && Slots.at(wall, 2, 0).key.equals("c")
                && Slots.at(wall, 1, 0).key.equals("b") && Slots.at(wall, 0, 0).key.equals("a") && Slots.at(wall, 3, 1) != null
                && Slots.at(wall, 3, 1).key.equals("d"), "pushing into a wall goes the other way or down");
        java.util.List<Grid.Box> room = new java.util.ArrayList<Grid.Box>();
        room.add(new Grid.Box(0, 0, 4, 13)); // a tall full-width widget at the top
        Grid.Box under = new Grid.Box(0, 10, 4, 10); // dropped partly on top of it
        Grid.yield(room, under, 25);
        Grid.Box clear = new Grid.Box(0, 20, 4, 10);
        Grid.yield(room, clear, 25);
        check(under.row == 13 && clear.row == 20 && room.get(0).row == 0, "a dragged widget gives way instead of shoving");
        Shake sh = new Shake();
        boolean shook = false;
        for (int i = 0; i < 6; i++) shook |= sh.feed(1000 + i * 200L, 0, 0, 30); // six hard jolts, 200 ms apart
        Shake gentle = new Shake();
        boolean walked = false;
        for (int i = 0; i < 40; i++) walked |= gentle.feed(1000 + i * 200L, 0, 0, 14); // about 1.4 g: just walking
        check(shook && !walked, "shaking is told from walking");
        check(Commands.stopwatch("stopwatch") && Commands.stopwatch("Stop watch") && !Commands.stopwatch("stop")
                && Commands.scan("qr code") && Commands.scan("scan qr") && Commands.scan("QR") && !Commands.scan("qrs and more"), "stopwatch and scan commands");
        String lc = LookCode.pack("Night \u2615", "{\"accentChoice\":{\"t\":\"i\",\"v\":2}}");
        String[] lk = LookCode.unpack("here you go\n" + lc + "\nthanks");
        check(lc.startsWith("ember-look:") && lk != null && lk[0].equals("Night \u2615") && lk[1].equals("{\"accentChoice\":{\"t\":\"i\",\"v\":2}}")
                && LookCode.unpack("hello") == null && LookCode.unpack("ember-look:!!!") == null && LookCode.unpack("ember-look:") == null
                && new String(LookCode.decode(LookCode.encode("abcd".getBytes())), java.nio.charset.StandardCharsets.UTF_8).equals("abcd")
                && new String(LookCode.decode(LookCode.encode("ab".getBytes())), java.nio.charset.StandardCharsets.UTF_8).equals("ab")
                && LookCode.unpack(LookCode.PREFIX + new String(new char[LookCode.MOST + 1]).replace('\0', 'A')) == null, "share a look");
        check(Screens.key(0, 2).equals("h") && Screens.key(2, 2).equals("w2") && Screens.key(3, 2).equals("a0") && Screens.key(5, 2).equals("a2")
                && Screens.place("w2", 2) == 2 && Screens.place("a1", 2) == 4 && Screens.place("w3", 2) == -1 && Screens.place("zz", 2) == -1 && Screens.place("", 2) == -1
                && Screens.swap("w1,a0", "w1", "w2").equals("w2,a0") && Screens.drop("w1,w3,a2", "w", 2).equals("w1,w2,a2") && Screens.drop("w1,w2", "w", 2).equals("w1")
                && Screens.split(" w1 , ,a0").size() == 2 && Screens.join(Screens.split("w1,a0")).equals("w1,a0"), "screen names");
        java.util.List<String> lks = java.util.Arrays.asList("Night", "Work");
        java.util.Set<String> lkeys = new java.util.HashSet<String>(java.util.Arrays.asList("accentChoice", "theme", "pageFx"));
        Assist.Plan pl = Assist.parse("Sure!\n```json\n{\"say\":\"Done, calmer.\",\"do\":[{\"a\":\"set\",\"key\":\"theme\",\"value\":1},{\"a\":\"set\",\"key\":\"theme\",\"value\":9},"
                + "{\"a\":\"set\",\"key\":\"password\",\"value\":1},{\"a\":\"open\",\"app\":\"Camera\"},{\"a\":\"look\",\"name\":\"night\"},{\"a\":\"look\",\"name\":\"Zzz\"},"
                + "{\"a\":\"system\",\"page\":\"wifi\"},{\"a\":\"system\",\"page\":\"root\"},{\"a\":\"timer\",\"minutes\":0},{\"a\":\"delete\"}]}\n```", lks, lkeys);
        check(pl.say.equals("Done, calmer.") && pl.acts.size() == 4 && pl.acts.get(0).describe().equals("Theme: Light") && pl.acts.get(1).kind.equals("open")
                && pl.acts.get(2).text.equals("Night") && pl.acts.get(3).text.equals("Wi-Fi"), "assistant keeps only allowed actions");
        Assist.Plan nl = Assist.parse("{\"say\":\"ok\",\"do\":[{\"a\":\"newlook\",\"name\":\"Forest\",\"set\":{\"accentChoice\":3,\"theme\":0,\"frost\":1,\"pageFx\":99}},"
                + "{\"a\":\"card\",\"type\":\"countdown\",\"text\":\"Trip\",\"date\":\"2027-02-30\"},{\"a\":\"card\",\"type\":\"countdown\",\"text\":\"Trip\",\"date\":\"2027-03-02\"},"
                + "{\"a\":\"card\",\"type\":\"script\",\"text\":\"x\"}]}", lks, lkeys);
        check(nl.acts.size() == 2 && nl.acts.get(0).set.size() == 2 && !nl.acts.get(0).set.containsKey("frost") && nl.acts.get(1).key.equals("2027-03-02"), "assistant checks looks and cards");
        check(Assist.parse("I think you want blue.", lks, lkeys).acts.isEmpty() && Assist.parse("I think you want blue.", lks, lkeys).say.startsWith("I think")
                && Assist.parse("{\"say\":\"x\",\"do\":[", lks, lkeys).acts.isEmpty() && Assist.parse(null, lks, lkeys).say.isEmpty()
                && MiniJson.parse("{\"a\":[1,2,{\"b\":\"\\u0041\"}]}") != null && MiniJson.parse("{\"a\":") == null && MiniJson.parse("[[[[[[[[[[1]]]]]]]]]]") == null, "assistant reads replies strictly");
        check(Assist.names("{\"apps\":[\"Maps\",\"Mail, Work\",\"Notes\",3]}", 4).toString().equals("[Maps, Notes]") && Assist.rules(lks).contains("accentChoice") && !Assist.rules(lks).contains("password")
                && SystemSettings.find("do not disturb") != null && SystemSettings.find("bluetooth")[0].equals("Bluetooth"), "assistant rules and names");
        Assist.Plan ph = Assist.parse("{\"say\":\"ok\",\"do\":[{\"a\":\"phone\",\"key\":\"brightness\",\"value\":30},{\"a\":\"phone\",\"key\":\"brightness\",\"value\":0},"
                + "{\"a\":\"phone\",\"key\":\"wifi\",\"value\":0},{\"a\":\"phone\",\"key\":\"lock\"},{\"a\":\"phone\",\"key\":\"dnd\",\"value\":4},{\"a\":\"phone\",\"key\":\"format\",\"value\":1},"
                + "{\"a\":\"phone\",\"key\":\"screenTimeout\",\"value\":4}]}", lks, lkeys);
        check(ph.acts.size() == 4 && ph.acts.get(0).describe().equals("Screen brightness to 30%") && ph.acts.get(1).describe().equals("Turn wi-fi off")
                && ph.acts.get(2).describe().equals("Lock the screen") && ph.acts.get(3).describe().equals("Screen timeout: 5 minutes")
                && Assist.rules(lks).contains("mediaVolume") && Assist.rules(lks).contains("0 Off, 1 Priority only"), "assistant phone controls");
        check(Update.code("4.0.0") == 40000 && Update.code("4.12.3") == 41203 && Update.code("3.61") == -1 && Update.code("4.100.0") == -1 && Update.code("4.0.0.1") == -1 && Update.code("x") == -1
                && Update.code("4.0.1") > Update.code("4.0.0") && Update.code("4.1.0") > Update.code("4.0.99") && Update.code("5.0.0") > Update.code("4.99.99")
                && Update.newer("3.61", "4.0.0") && Update.newer("4.0.9", "4.0.10") && !Update.newer("4.1.0", "4.0.10"), "version numbers");
        String rel = "{\"tag_name\":\"v4.1.0\",\"draft\":false,\"prerelease\":false,\"body\":\"Notes\",\"assets\":[{\"name\":\"ember-4.1.0.apk\",\"url\":\"https://api.github.com/repos/o/r/releases/assets/11\",\"size\":5000000,"
                + "\"digest\":\"sha256:" + "ab".repeat(32) + "\"},{\"name\":\"ember-4.1.0.apk.sha256\",\"url\":\"https://api.github.com/repos/o/r/releases/assets/12\",\"size\":90},"
                + "{\"name\":\"other.apk\",\"url\":\"https://evil.example/x\",\"size\":1}]}";
        GitUpdate.Found gf = GitUpdate.parse(rel, "o/r");
        check(gf != null && gf.version.equals("4.1.0") && gf.apkUrl.endsWith("/11") && gf.shaUrl.endsWith("/12") && gf.size == 5000000 && gf.digest.equals("ab".repeat(32)) && gf.notes.equals("Notes")
                && GitUpdate.parse(rel, "x/y") == null && GitUpdate.parse(rel.replace("\"draft\":false", "\"draft\":true"), "o/r") == null
                && GitUpdate.parse(rel.replace("v4.1.0", "latest"), "o/r") == null && GitUpdate.parse(rel.replace("assets/11", "assets/11/../../x"), "o/r") == null
                && GitUpdate.parse(rel.replace("ember-4.1.0.apk\"", "ember-4.2.0.apk\""), "o/r") == null && GitUpdate.parse("not json", "o/r") == null
                && GitUpdate.validRepo("simsanderson/ember") && !GitUpdate.validRepo("a/b/c") && !GitUpdate.validRepo("../x") && !GitUpdate.validRepo("a b/c")
                && GitUpdate.hashIn("ABCDEF" + "0".repeat(58) + "  ember.apk").equals("abcdef" + "0".repeat(58)) && GitUpdate.hashIn("short").isEmpty()
                && GitUpdate.latestUrl("o/r").equals("https://api.github.com/repos/o/r/releases/latest"), "github updates are checked strictly");
        check("a.b@c.com".equals(Commands.email(" a.b@c.com ")) && Commands.email("hello@") == null && Commands.email("a@b") == null && Commands.email("two words@x.com") == null
                && "https://example.com".equals(Commands.site("example.com")) && "https://a.b.co.uk/p?x=1".equals(Commands.site("a.b.co.uk/p?x=1")) && "https://example.org".equals(Commands.site("https://example.org"))
                && Commands.site("file.txt") == null && Commands.site("hello world.com") == null && Commands.site("me@example.com") == null && Commands.site("3.14") == null
                && "coffee".equals(Commands.place("map coffee")) && "the station".equals(Commands.place("directions to the station")) && Commands.place("map") == null && Commands.place("mapping out") == null, "email, website and map in search");
        check(Hook.upload("BB", "Ember \"4\"", "my logs!.txt", "line1\nline2").contains("filename=\"my_logs_.txt\"")
                && Hook.upload("BB", "t", "a.txt", "x").endsWith("--BB--\r\n") && Hook.upload("BB", "Ember \"4\"", "a.txt", "x").contains("{\"content\":\"Ember \\\"4\\\"\"}")
                && Hook.upload("BB", "t", "a.txt", new String(new char[200000]).replace('\0', 'z')).length() < 151000, "log upload is built safely");
        check(Tags.parse("Banking, MONEY; banking, a,  pay   bills ,one,two,three,four").toString().equals("[banking, money, pay bills, one, two, three]")
                && Tags.parse(null).isEmpty() && Tags.parse("<script>alert(1)</script>").toString().equals("[scriptalert1script]"), "tags are tidied and capped");
        check(Tags.rank("banking, money", "bank") != Match.NONE && Tags.rank("banking, money", "zzz") == Match.NONE && Tags.rank("", "bank") == Match.NONE, "tags are searched");
        check(Tags.read("1|banking, money\n2|**photos**\nnot an answer\n9|late\n1|dup\n3|", 3).toString().equals("{0=[banking, money], 1=[photos]}"), "tag answers are read");
        java.util.List<String[]> tagRows = new java.util.ArrayList<String[]>();
        tagRows.add(new String[] {"Bank|One", "banking, money"});
        tagRows.add(new String[] {"Camera", ""});
        tagRows.add(new String[] {"Maps", "Travel, maps,travel"});
        String exported = Tags.export(tagRows);
        check(exported.equals("Bank One | banking, money\nMaps | travel, maps\n") && Tags.importText(exported).toString().equals("{bank one=banking, money, maps=travel, maps}")
                && Tags.importText("no bar here\n| x\nA |  \nB | ok").toString().equals("{b=ok}") && Tags.importText(null).isEmpty(), "tags export and import");
        check("feed:https://example.com/a.jpg".equals(Feeds.clean(" https://example.com/a.jpg ")) && Feeds.clean("http://example.com/a.jpg") == null
                && Feeds.clean("https://localhost/a.jpg") == null && Feeds.clean("https://192.168.1.5/a.jpg") == null && Feeds.clean("https://u@example.com/a") == null
                && Feeds.clean("example.com/a") == null, "own picture address rules");
        check(Feeds.image("https://x.org/p.JPG?size=big") && !Feeds.image("https://x.org/feed.xml"), "picture address by extension");
        {
            java.util.List<String> got = Feeds.pictures("<rss><item><enclosure url=\"https://a.org/1?id=2&amp;x=1\" type=\"image/jpeg\"/></item>"
                    + "<media:content url=\"https://a.org/2.png\" medium=\"image\"/><enclosure url=\"https://a.org/clip.mp3\" type=\"audio/mpeg\"/></rss>"
                    + " {\"u\":\"https:\\/\\/b.org\\/3.webp\"} https://a.org/2.png see http://insecure.org/4.jpg");
            check(got.size() == 3 && got.get(0).equals("https://a.org/1?id=2&x=1") && got.get(1).equals("https://a.org/2.png") && got.get(2).equals("https://b.org/3.webp"), "pictures found in a feed");
        }
        check(Feeds.is("feed:https://a.org/x") && "a.org/x".equals(Feeds.label("feed:https://www.a.org/x")), "feed label");
        check("4.11.3".equals(GitUpdate.versionFromRedirect("https://github.com/simsanderson/ember/releases/tag/v4.11.3", "simsanderson/ember"))
                && GitUpdate.versionFromRedirect("https://github.com/other/ember/releases/tag/v4.11.3", "simsanderson/ember").isEmpty()
                && GitUpdate.versionFromRedirect("https://evil.com/simsanderson/ember/releases/tag/v1.0.0", "simsanderson/ember").isEmpty()
                && GitUpdate.versionFromRedirect("https://github.com/simsanderson/ember/releases/tag/nightly", "simsanderson/ember").isEmpty(), "update version from the web redirect");
        check("https://github.com/simsanderson/ember/releases/download/v4.11.3/ember-4.11.3.apk".equals(GitUpdate.fromWeb("simsanderson/ember", "4.11.3").apkUrl), "web update address");
        check(Hands.kind("com.google.android.calendar") == Hands.CALENDAR && Hands.kind("com.sec.android.app.clockpackage") == Hands.CLOCK && Hands.kind("com.example.notes") == Hands.NONE
                && Hands.kind(null) == Hands.NONE && Hands.hour(3, 0) == 90f && Hands.hour(12, 30) == 15f && Hands.minute(15, 0) == 90f && Hands.minute(0, 30) == 3f, "live icons");
        check(Goal.nextStreak("", "2026-12-23", 0) == 1 && Goal.nextStreak("2026-12-22", "2026-12-23", 4) == 5 && Goal.nextStreak("2026-12-23", "2026-12-23", 4) == 4
                && Goal.nextStreak("2026-12-20", "2026-12-23", 9) == 1 && Goal.liveStreak("2026-12-22", "2026-12-23", 4) == 4 && Goal.liveStreak("2026-12-21", "2026-12-23", 4) == 0
                && Goal.liveStreak("", "2026-12-23", 3) == 0 && Goal.nextStreak("2025-12-31", "2026-01-01", 2) == 3, "habit streaks");
        String wikiJson = "{\"query\":{\"pages\":{\"1\":{\"pageid\":1,\"title\":\"Mount Fuji\",\"extract\":\"Mount Fuji is Japan\\u2019s tallest.\\nIt is a volcano.\",\"fullurl\":\"https://en.wikipedia.org/wiki/Mount_Fuji\"}}}}";
        String[] wk = Wiki.parse(wikiJson);
        check(wk != null && wk[0].equals("Mount Fuji") && wk[1].equals("Mount Fuji is Japan\u2019s tallest. It is a volcano.") && wk[2].endsWith("Mount_Fuji") && Wiki.parse("{}") == null
                && Wiki.parse(wikiJson.replace("https://en.wikipedia.org/", "https://evil.example/")) == null
                && Wiki.about("Mount Fuji", "mount fuji") && Wiki.about("Mount Fuji", "mount fuji height") && !Wiki.about("Mount Fuji", "does 3rd gen tacoma have ifs")
                && Wiki.url("a b&c").contains("gsrsearch=a+b%26c"), "wikipedia answers");
        String bibleJson = "{\"reference\":\"John 3:16\",\"verses\":[{\"text\":\"wrong one\"}],\"text\":\"For God so loved the world,\\nthat he gave\\u2019s \\\"Son\\\".\\n\",\"translation_id\":\"kjv\"}";
        check(Daily.verse(bibleJson).equals("For God so loved the world, that he gave\u2019s \"Son\". \u2014 John 3:16") && Daily.verse("{}").isEmpty() && Daily.verse(null).isEmpty(), "online verse parsing");
        check(Daily.zen("[{\"q\":\"Facts are fine.\",\"a\":\"A. Person\",\"h\":\"x\"}]").equals("\u201CFacts are fine.\u201D \u2014 A. Person") && Daily.zen("[{\"q\":\"Too many requests. Obtain an auth key\",\"a\":\"zenquotes.io\"}]").isEmpty() && Daily.zen("[]").isEmpty(), "zenquotes parsing");
        check(Daily.fromList("# mine\n\nOne\nTwo \nThree", 4).equals("Two") && Daily.fromList("# only\n", 1).isEmpty() && Daily.fromList(null, 1).isEmpty() && Daily.ref(-3).length() > 3, "own list of lines");
        java.time.LocalDate d0 = java.time.LocalDate.of(2026, 12, 22);
        java.time.Instant t0 = java.time.Instant.parse("2026-12-22T00:00:00Z");
        java.util.Random r0 = new java.util.Random(7);
        check(Answers.solve("days until dec 25", d0, t0, r0).equals("3 days until Dec 25") && Answers.solve("Days until Dec 22", d0, t0, r0).equals("Today")
                && Answers.solve("days since dec 20", d0, t0, r0).equals("2 days since Dec 20") && Answers.solve("days until jan 1", d0, t0, r0).equals("10 days until Jan 1")
                && Answers.solve("days since dec 30", d0, t0, r0).equals("357 days since Dec 30") && Answers.solve("days until feb 30", d0, t0, r0) == null
                && Answers.solve("days until 2027-01-01", d0, t0, r0).equals("10 days until 2027-01-01") && Answers.solve("days until christmas", d0, t0, r0).equals("3 days until Christmas"), "days to a date");
        check(Answers.solve("time in tokyo", d0, t0, r0).equals("Tokyo: 9:00 am, Tue") && Answers.solve("what time is it in new york?", d0, t0, r0).equals("New York: 7:00 pm, Mon")
                && Answers.solve("time in nowhereville", d0, t0, r0) == null, "time elsewhere");
        String coin = Answers.solve("flip a coin", d0, t0, r0), dice = Answers.solve("roll 2d6", d0, t0, r0), rnd = Answers.solve("random 5 to 5", d0, t0, r0);
        check((coin.equals("Heads") || coin.equals("Tails")) && dice.matches("[1-6] \\+ [1-6] = ([2-9]|1[0-2])") && rnd.equals("5") && Answers.solve("roll d1", d0, t0, r0) == null
                && Answers.solve("roll a die", d0, t0, r0).matches("[1-6]") && Answers.solve("hello", d0, t0, r0) == null, "coins, dice, random");
        check(Update.newer("3.9", "3.31") && !Update.newer("3.31", "3.31") && !Update.newer("3.31", "3.9") && !Update.newer("x", "3.1") && Update.parse("3.31\nhttps://example.com/e.apk")[1].startsWith("https://")
                && Update.parse("3.31\nhttp://x/e.apk") == null && Update.parse("oops") == null, "update file");
        check(Nasa.is("nasa:apod") && Nasa.trusted("https://apod.nasa.gov/apod/image/a.jpg") && !Nasa.trusted("https://evil.example/apod.nasa.gov/") && !Nasa.trusted(null) && Quiet.windDown(22, 22) && !Quiet.windDown(23, 22), "nasa and wind-down");
        check(Answers.solve("days until christmas", java.time.LocalDate.of(2026, 12, 26), t0, r0).equals("364 days until Christmas") && Answers.solve("days until marathon 5", d0, t0, r0) == null
                && Answers.solve("days until mar 5", d0, t0, r0).equals("73 days until Mar 5"), "dates roll to the next year");
        check(Goal.weekDay(20444L) == 0 && Goal.weekDay(20450L) == 6, "weeks run from Monday");
        java.util.Map<Long, Integer> run = new java.util.HashMap<Long, Integer>();
        run.put(99L, 80); run.put(98L, 100); run.put(97L, 130); run.put(96L, 50);
        check(Goal.streak(run, 100, 100) == 2 && Goal.streak(run, 100, 0) == 0 && Goal.streak(run, 100, 140) == 4, "streak of days under goal");
        check(Goal.csv(run).startsWith("date,counted_minutes\n1970-04-07,50\n"), "export is dated and in order");
        check("12.7 mph to kph".length() > 0 && Calc.solve("60 mph to kph").startsWith("96.56") && Calc.solve("0 c to k").equals("273.15 k") && Calc.solve("2 hrs to min").equals("120 min"), "more units");
        check(Calc.zone("London").equals("Europe/London") && Calc.zone("new york").equals("America/New_York") && Calc.zone("Nowheresville") == null, "cities find their time zones");
        check(Goal.allowance(120, 0, 0) == 120 && Goal.allowance(120, 300, 3) == 135 && Goal.allowance(60, 500, 5) == 0, "allowance shares the week");
        check(Goal.left(125, 0).equals("2 h 5 min left") && Goal.left(60, 61).equals("1 min over"), "left and over");
        check(Goal.suggest(100) == 90 && Goal.suggest(0) == 0, "suggested goal");
        check(Goal.average(Goal.parse("5:60;6:120;9:30"), 4, 7) == 90 && Goal.average(Goal.parse("1:1"), 4, 7) == -1, "average of recorded days");
        try {
            java.io.File f = java.io.File.createTempFile("digest", ".txt");
            Digest d = new Digest(f);
            d.add(10, "a.b"); d.add(10, "a.b"); d.add(9, "c.d");
            d.save();
            Digest again = new Digest(f);
            check(Digest.sum(again.totals(10, 10)) == 2 && Digest.sum(again.totals(9, 10)) == 3 && Digest.top(again.totals(9, 10), 1).get(0).getKey().equals("a.b"), "digest counts and keeps");
            f.delete();
        } catch (java.io.IOException bad) { throw new AssertionError(bad); }
        check(Answers.countdown("Trip", "2026-12-31", d0).equals("Trip: 9 days") && Answers.countdown("Trip", "2026-12-23", d0).equals("Trip: tomorrow") && Answers.countdown("Trip", "2026-12-22", d0).equals("Trip: today")
                && Answers.countdown("Trip", "2026-12-01", d0).isEmpty() && Answers.countdown("", "2026-12-31", d0).isEmpty() && Answers.countdown("Trip", "junk", d0).isEmpty(), "countdown line");
        check(Weekly.span(30000).equals("under a minute") && Weekly.span(90 * 60000L).equals("1 h 30 min") && Weekly.change(120 * 60000L, 100 * 60000L).equals("up 20% on the week before")
                && Weekly.change(80 * 60000L, 100 * 60000L).equals("down 20% on the week before") && Weekly.change(101 * 60000L, 100 * 60000L).startsWith("about") && Weekly.change(60000L, 0).isEmpty()
                && Weekly.due(1, 18, "", "2026-52") && !Weekly.due(1, 17, "", "2026-52") && !Weekly.due(2, 20, "", "2026-52") && !Weekly.due(1, 20, "2026-52", "2026-52"), "weekly summary");
        check(Tone.mean(new int[] {0xFF000000, 0xFF101010}) < 100 && Tone.mean(new int[] {0xFFFFFFFF, 0xFFE0E0E0}) > 200 && Tone.mean(new int[0]) == -1, "tone averages brightness");
        check(Tone.fits(Tone.DARK, 40) && !Tone.fits(Tone.DARK, 120) && Tone.fits(Tone.LIGHT, 200) && !Tone.fits(Tone.LIGHT, 120) && Tone.fits(Tone.ANY, 120) && Tone.fits(Tone.DARK, -1), "tone filter keeps the middle out of both");
        check(Museums.url("museum:louvre:x", 1) == null && Museums.url(Museums.MET + "<x>", 1) == null, "unknown museums and odd words refused");
        check(Museums.clean("Met: Water Lilies").equals("museum:met:water lilies") && Museums.clean("artic sunflowers").equals("museum:artic:sunflowers") && Museums.clean("owner/repo") == null, "typed museum searches");
        check(Museums.articImage("ef96e79b-f481-8114-0804-4bd39c101983").endsWith("/full/1686,/0/default.jpg") && Museums.articImage("../x") == null && Museums.metObject("436535") != null && Museums.metObject("1/../2") == null, "picture addresses are built only from clean ids");
        check(Sky.code("Mostly Cloudy") == 3 && Sky.code("Partly Sunny") == 2 && Sky.code("Mostly Sunny") == 1 && Sky.code("Sunny") == 0 && Sky.code("Clear") == 0
                && Sky.code("Rain Showers Likely") == 81 && Sky.code("Light Rain") == 61 && Sky.code("Chance Snow Showers") == 85 && Sky.code("Snow") == 73
                && Sky.code("Slight Chance Thunderstorms") == 95 && Sky.code("Patchy Fog") == 45 && Sky.code("Freezing Rain") == 67 && Sky.code("Drizzle") == 53
                && Sky.hour("Chance Rain Showers") == 3 && Sky.hour("Rain") == 63 && Sky.hour("Sunny") == 0, "forecast words become weather codes");
        check(Sky.wind("10 mph") == 10 && Sky.wind("5 to 15 mph") == 15 && Sky.wind("Calm") == 0 && Sky.wind(null) == 0 && Sky.wind("16 km/h") == 16, "wind is read from the words");
        check(Sky.feels(20, 15, 50) == 6 && Sky.feels(60, 10, 50) == 60 && Math.abs(Sky.feels(90, 0, 70) - 105) <= 1 && Sky.feels(85, 0, 10) <= 85, "wind chill and heat index");
        String[] nyc = Sky.sun(40.7128, -74.0060, java.time.LocalDate.of(2026, 12, 21), -300), nyc2 = Sky.sun(40.7128, -74.0060, java.time.LocalDate.of(2026, 6, 21), -240);
        check(near(nyc[0], 7 * 60 + 17) && near(nyc[1], 16 * 60 + 32) && near(nyc2[0], 5 * 60 + 25) && near(nyc2[1], 20 * 60 + 31)
                && Sky.sun(80, 0, java.time.LocalDate.of(2026, 6, 21), 0) == null, "sunrise and sunset");
        check(Museums.trusted("https://images.metmuseum.org/CRDImages/a.jpg") && !Museums.trusted("https://images.metmuseum.org.evil.example/a.jpg"), "only the museums' own hosts");
    }
}
