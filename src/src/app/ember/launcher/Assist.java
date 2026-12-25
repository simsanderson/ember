package app.ember.launcher;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** What a model may ask Ember to do. It answers in JSON; only the actions below are read, each checked, and none runs until you agree. */
final class Assist {
    private Assist() { }

    /** key, type (i or b), lowest, highest, what it is, the names of the choices from the lowest up. */
    static final String[][] SETTINGS = {
        {"accentChoice", "i", "0", "5", "Accent colour", "Ember,Rose,Sky,Green,Violet,Gold"},
        {"theme", "i", "0", "2", "Theme", "Dark,Light,Follow the phone"},
        {"iconShape", "i", "0", "3", "Icon shape", "Squircle,Circle,Rounded square,Square"},
        {"iconTint", "i", "0", "2", "Icon colour", "Original,Accent,Grey"},
        {"labelSize", "i", "0", "3", "App name size", "Small,Normal,Large,Hidden"},
        {"textSize", "i", "0", "2", "Text size", "Small,Medium,Large"},
        {"labelFont", "i", "0", "5", "App name font", "Normal,Medium,Light,Serif,Typewriter,Casual"},
        {"clockStyle", "i", "0", "3", "Clock weight", "Thin,Light,Regular,Bold"},
        {"clockFormat", "i", "0", "2", "Clock format", "Follow phone,12-hour,24-hour"},
        {"headerStyle", "i", "0", "2", "Home header", "Tidy,Full,Minimal"},
        {"headerBackdrop", "i", "0", "2", "Header backdrop", "Off,Soft,Strong"},
        {"pageFx", "i", "0", "6", "Page animation", "Fade,Cube,Stack,Tilt,Zoom,Flip,Plain slide"},
        {"bounce", "i", "0", "2", "Icon bounce", "None,Soft,Springy"},
        {"haptics", "i", "0", "2", "Haptic feedback", "Off,Light,Strong"},
        {"folderCover", "i", "0", "3", "Folder cover", "Four apps,One big app,A fan of apps,A letter"},
        {"folderOpen", "i", "0", "1", "Folders open as", "A card,The whole screen"},
        {"dockMode", "i", "0", "2", "Dock", "Always there,Hidden until a swipe up from the bottom,A taskbar when unfolded"},
        {"dockMax", "i", "3", "6", "Most dock icons", "3,4,5,6"},
        {"dockStyle", "i", "0", "2", "Dock style", "Frosted glass,No background,Solid"},
        {"dockCorners", "i", "0", "2", "Dock corners", "Square,Soft,Round"},
        {"dockInfo", "i", "0", "5", "Dock widget", "None,Time and date,Battery,Next event,Weather here,Sunrise and sunset"},
        {"wrapPages", "b", "0", "1", "Loop around the screens", "Off,On"},
        {"noteLines", "b", "0", "1", "Latest message under app names", "Off,On"},
        {"wallBlur", "i", "0", "3", "Blur the picture", "Off,Soft,Medium,Strong"},
        {"wallTone", "i", "0", "3", "Picture tone", "Any,Dark only,Light only,Dark at night"},
        {"focusWhen", "i", "0", "6", "Focus mode", "Off,On,Sundays,Mon to Fri,Weekends,Mornings,Evenings"},
        {"dockShow", "b", "0", "1", "Show the dock", "Off,On"},
        {"arrive", "b", "0", "1", "Arrival animations", "Off,On"},
        {"liveIcons", "b", "0", "1", "Live calendar and clock icons", "Off,On"},
        {"reduceMotion", "b", "0", "1", "Reduce motion", "Off,On"},
        {"frost", "b", "0", "1", "Frosted glass", "Off,On"},
        {"tilt", "b", "0", "1", "Tilt the picture", "Off,On"},
        {"skyMotion", "b", "0", "1", "Moving sky", "Off,On"},
        {"homeSearch", "b", "0", "1", "Search bar on home", "Off,On"},
        {"homeFree", "b", "0", "1", "Arrange my home myself", "Off,On"},
        {"drawerBottom", "b", "0", "1", "Search at the bottom of the drawer", "Off,On"},
        {"quietOn", "b", "0", "1", "Quiet hours", "Off,On"},
        {"quietGray", "b", "0", "1", "Grey at night", "Off,On"},
        {"aroundNow", "b", "0", "1", "Around now suggestions", "Off,On"},
        {"showAlarm", "b", "0", "1", "Next alarm under the date", "Off,On"},
        {"badgeCounts", "b", "0", "1", "Count on the badge", "Off,On"},
        {"packClip", "b", "0", "1", "Clip pack icons to my shape", "Off,On"},
    };

    /** key, type (range, bool, list, tile or action), lowest, highest, what it is, choices, and the access it needs. */
    static final String[][] PHONE = {
        {"brightness", "range", "1", "100", "Screen brightness", "", "write"},
        {"autoBrightness", "bool", "0", "1", "Automatic brightness", "Off,On", "write"},
        {"autoRotate", "bool", "0", "1", "Auto-rotate", "Off,On", "write"},
        {"screenTimeout", "list", "0", "5", "Screen timeout", "15 seconds,30 seconds,1 minute,2 minutes,5 minutes,10 minutes", "write"},
        {"dnd", "list", "0", "3", "Do not disturb", "Off,Priority only,Alarms only,Total silence", "dnd"},
        {"ringer", "list", "0", "2", "Ringer", "Silent,Vibrate,Normal", "none"},
        {"mediaVolume", "range", "0", "100", "Media volume", "", "none"},
        {"ringVolume", "range", "0", "100", "Ring volume", "", "none"},
        {"alarmVolume", "range", "0", "100", "Alarm volume", "", "none"},
        {"darkMode", "bool", "0", "1", "The phone's dark mode", "Off,On", "secure"},
        {"batterySaver", "bool", "0", "1", "Battery saver", "Off,On", "secure"},
        {"animations", "bool", "0", "1", "System animations", "Off,On", "secure"},
        {"wifi", "tile", "0", "1", "Wi-Fi", "Off,On", "access"},
        {"bluetooth", "tile", "0", "1", "Bluetooth", "Off,On", "access"},
        {"mobiledata", "tile", "0", "1", "Mobile data", "Off,On", "access"},
        {"airplane", "tile", "0", "1", "Airplane mode", "Off,On", "access"},
        {"hotspot", "tile", "0", "1", "Hotspot", "Off,On", "access"},
        {"nfc", "tile", "0", "1", "NFC", "Off,On", "access"},
        {"locationTile", "tile", "0", "1", "Location", "Off,On", "access"},
        {"lock", "action", "0", "0", "Lock the screen", "", "access"},
        {"screenshot", "action", "0", "0", "Take a screenshot", "", "access"},
        {"shade", "action", "0", "0", "Pull down notifications", "", "access"},
        {"quickSettings", "action", "0", "0", "Open quick settings", "", "access"},
        {"powerMenu", "action", "0", "0", "Open the power menu", "", "access"},
    };

    static String[] phone(String key) {
        for (String[] s : PHONE) if (s[0].equals(key)) return s;
        return null;
    }

    static String[] setting(String key) {
        for (String[] s : SETTINGS) if (s[0].equals(key)) return s;
        return null;
    }

    static boolean isBool(String key) {
        String[] s = setting(key);
        return s != null && s[1].equals("b");
    }

    static String valueName(String[] s, int value) {
        String[] names = s[5].split(",");
        int at = value - Integer.parseInt(s[2]);
        return at >= 0 && at < names.length ? names[at] : String.valueOf(value);
    }

    /** One thing to do. Only the fields of its kind are filled in. */
    static final class Act {
        String kind = "", text = "", key = "", extra = "";
        int num;
        boolean on;
        Map<String, Integer> set = new LinkedHashMap<String, Integer>();

        /** What to show before it runs. */
        String describe() {
            if (kind.equals("phone")) {
                String[] p = phone(key);
                if (p[1].equals("action")) return p[4];
                if (p[1].equals("range")) return p[4] + " to " + num + "%";
                if (p[1].equals("list")) return p[4] + ": " + valueName(p, num);
                return "Turn " + p[4].toLowerCase(Locale.ROOT) + (num != 0 ? " on" : " off");
            }
            if (kind.equals("open")) return "Open " + text;
            if (kind.equals("set")) {
                String[] s = setting(key);
                return s[4] + ": " + valueName(s, num);
            }
            if (kind.equals("system")) return "Open the phone's " + text + " settings";
            if (kind.equals("torch")) return "Turn the torch " + (on ? "on" : "off");
            if (kind.equals("timer")) return "Start a " + num + " minute timer";
            if (kind.equals("web")) return "Search the web for \u201C" + text + "\u201D";
            if (kind.equals("look")) return "Use the look \u201C" + text + "\u201D";
            if (kind.equals("newlook")) {
                StringBuilder b = new StringBuilder("Save a look \u201C" + text + "\u201D with ");
                boolean first = true;
                for (Map.Entry<String, Integer> e : set.entrySet()) {
                    String[] s = setting(e.getKey());
                    b.append(first ? "" : ", ").append(s[4].toLowerCase(Locale.ROOT)).append(" ").append(valueName(s, e.getValue()).toLowerCase(Locale.ROOT));
                    first = false;
                }
                return b.toString();
            }
            if (kind.equals("card")) return "Add " + (extra.equals("countdown") ? "a countdown" : extra.equals("habit") ? "a habit counter" : "a note")
                    + " \u201C" + text + "\u201D to your widgets";
            if (kind.equals("nextpicture")) return "Show the next picture";
            return kind;
        }
    }

    static final class Plan {
        String say = "";
        final List<Act> acts = new ArrayList<Act>();
    }

    /** The rules the model is given. */
    static String rules(List<String> looks) {
        StringBuilder b = new StringBuilder();
        b.append("You are the assistant inside Ember, an Android home screen launcher. Reply with ONLY one JSON object, no other text: ")
                .append("{\"say\":\"one or two short, plain sentences to the person\",\"do\":[actions]}.\n")
                .append("Actions (at most 5), each an object with \"a\":\n")
                .append("- {\"a\":\"open\",\"app\":\"app name as people say it\"}\n")
                .append("- {\"a\":\"set\",\"key\":\"<setting key>\",\"value\":<number>} (booleans are 0 or 1)\n")
                .append("- {\"a\":\"system\",\"page\":\"Wi-Fi\"} opens a page of the phone's own settings. Pages: ");
        for (String p : SystemSettings.titles()) b.append(p).append(", ");
        b.append("\n- {\"a\":\"phone\",\"key\":\"<phone key>\",\"value\":<number>} changes the phone itself; leave out value for the actions. Phone keys:\n")
                .append(phoneKeys())
                .append("- {\"a\":\"torch\",\"on\":true}\n- {\"a\":\"timer\",\"minutes\":10}\n- {\"a\":\"web\",\"q\":\"search words\"}\n")
                .append("- {\"a\":\"look\",\"name\":\"<one of the saved looks>\"}; saved looks: ");
        b.append(looks.isEmpty() ? "none" : join(looks)).append("\n")
                .append("- {\"a\":\"newlook\",\"name\":\"a short name\",\"set\":{\"<setting key>\":<number>}} saves a new look from a few visual settings (colours, icons, fonts, animation, theme)\n")
                .append("- {\"a\":\"card\",\"type\":\"note\"|\"countdown\"|\"habit\",\"text\":\"words on the card\",\"date\":\"YYYY-MM-DD\" (countdown only)}\n")
                .append("- {\"a\":\"nextpicture\"} shows the next background picture\n")
                .append("Rules: use only these actions and only the setting keys below. If the person asks a question, answer it in \"say\" and use no actions. ")
                .append("Prefer a \"phone\" action over opening a settings page; use \"system\" only for things no phone key covers. Some phone keys need access the person may not have granted yet; Ember tells them. ")
                .append("For a mood or taste (calm, bright, cosy) pick settings that fit it. Never ask a question back; make your best choice. Keep \"say\" under 200 characters.\n")
                .append("Setting keys, with their values from the lowest:\n");
        for (String[] s : SETTINGS) {
            b.append(s[0]).append(" (").append(s[4]).append("): ");
            String[] names = s[5].split(",");
            for (int k = 0; k < names.length; k++) b.append(Integer.parseInt(s[2]) + k).append(" ").append(names[k]).append(k + 1 < names.length ? ", " : "");
            b.append("\n");
        }
        return b.toString();
    }

    static final String NOW_RULES = "You choose which apps a person will most likely want right now. You are given the time and a list of app names they use. "
            + "Reply with ONLY JSON like {\"apps\":[\"Name\",\"Name\"]}: at most 4 names, copied exactly from the list, most likely first.";

    static final String DIGEST_RULES = "You summarise a person's waiting phone notifications. Write at most three short plain lines, most important first "
            + "(people and anything time-sensitive before promotions and updates). No markdown, no greeting, no preamble.";

    /** The app names in a reply like {"apps":["A","B"]}, at most max. */
    @SuppressWarnings("unchecked")
    static List<String> names(String reply, int max) {
        List<String> out = new ArrayList<String>();
        String json = extract(reply);
        Object top = json == null ? null : MiniJson.parse(json);
        if (!(top instanceof Map)) return out;
        Object l = ((Map<String, Object>) top).get("apps");
        if (!(l instanceof List)) return out;
        for (Object o : (List<Object>) l) {
            if (o instanceof String && !((String) o).trim().isEmpty() && out.size() < max && !((String) o).contains(",")) out.add(((String) o).trim());
        }
        return out;
    }

    private static String phoneKeys() {
        StringBuilder b = new StringBuilder();
        for (String[] p : PHONE) {
            b.append("  ").append(p[0]).append(" (").append(p[4]).append("): ");
            if (p[1].equals("range")) b.append(p[2]).append(" to ").append(p[3]).append(" percent");
            else if (p[1].equals("action")) b.append("no value");
            else {
                String[] names = p[5].split(",");
                for (int k = 0; k < names.length; k++) b.append(Integer.parseInt(p[2]) + k).append(" ").append(names[k]).append(k + 1 < names.length ? ", " : "");
            }
            b.append("\n");
        }
        return b.toString();
    }

    static String join(List<String> l) { return join(l, ", "); }

    static String join(List<String> l, String with) {
        StringBuilder b = new StringBuilder();
        for (String s : l) b.append(b.length() == 0 ? "" : with).append(s);
        return b.toString();
    }

    /** What the person typed, and when. Nothing else about them is sent. */
    static String question(String typed, String now) { return "Now: " + now + "\nThe person said: " + typed; }

    /** The first {...} in the reply, since models sometimes wrap it in words or a code block. */
    static String extract(String reply) {
        if (reply == null) return null;
        int a = reply.indexOf('{'), z = reply.lastIndexOf('}');
        return a >= 0 && z > a ? reply.substring(a, z + 1) : null;
    }

    @SuppressWarnings("unchecked")
    static Plan parse(String reply, List<String> looks, Set<String> lookKeys) {
        Plan plan = new Plan();
        String json = extract(reply);
        Object top = json == null ? null : MiniJson.parse(json);
        if (!(top instanceof Map)) {
            plan.say = reply == null ? "" : clip(reply.trim(), 300);
            return plan;
        }
        Map<String, Object> m = (Map<String, Object>) top;
        plan.say = clip(str(m.get("say")), 300);
        Object list = m.get("do");
        if (!(list instanceof List)) return plan;
        for (Object o : (List<Object>) list) {
            if (plan.acts.size() >= 5 || !(o instanceof Map)) continue;
            Act a = act((Map<String, Object>) o, looks, lookKeys);
            if (a != null) plan.acts.add(a);
        }
        return plan;
    }

    private static String clip(String s, int n) { return s.length() > n ? s.substring(0, n) : s; }

    private static String str(Object o) { return o instanceof String ? ((String) o).trim() : ""; }

    private static Integer number(Object o) {
        if (o instanceof Boolean) return (Boolean) o ? 1 : 0;
        if (!(o instanceof Double)) return null;
        double d = (Double) o;
        return d == Math.rint(d) && Math.abs(d) < 100000 ? Integer.valueOf((int) d) : null;
    }

    /** A setting value the person could really pick, or null. */
    private static Integer allowed(String key, Object v) {
        String[] s = setting(key);
        Integer n = number(v);
        if (s == null || n == null) return null;
        return n >= Integer.parseInt(s[2]) && n <= Integer.parseInt(s[3]) ? n : null;
    }

    @SuppressWarnings("unchecked")
    private static Act act(Map<String, Object> m, List<String> looks, Set<String> lookKeys) {
        String kind = str(m.get("a"));
        Act a = new Act();
        a.kind = kind;
        if (kind.equals("open")) {
            a.text = clip(str(m.get("app")), 40);
            return a.text.isEmpty() ? null : a;
        }
        if (kind.equals("phone")) {
            String[] p = phone(str(m.get("key")));
            if (p == null) return null;
            a.key = p[0];
            if (p[1].equals("action")) return a;
            Integer n = number(m.get("value"));
            if (n == null || n < Integer.parseInt(p[2]) || n > Integer.parseInt(p[3])) return null;
            a.num = n;
            return a;
        }
        if (kind.equals("set")) {
            Integer v = allowed(str(m.get("key")), m.get("value"));
            if (v == null) return null;
            a.key = str(m.get("key"));
            a.num = v;
            return a;
        }
        if (kind.equals("system")) {
            String[] page = SystemSettings.find(str(m.get("page")));
            if (page == null) return null;
            a.text = page[0];
            a.extra = page[1];
            return a;
        }
        if (kind.equals("torch")) {
            a.on = !Boolean.FALSE.equals(m.get("on")) && !Integer.valueOf(0).equals(number(m.get("on")));
            return a;
        }
        if (kind.equals("timer")) {
            Integer n = number(m.get("minutes"));
            if (n == null || n < 1 || n > 600) return null;
            a.num = n;
            return a;
        }
        if (kind.equals("web")) {
            a.text = clip(str(m.get("q")), 120);
            return a.text.isEmpty() ? null : a;
        }
        if (kind.equals("look")) {
            String want = str(m.get("name"));
            for (String l : looks) if (l.equalsIgnoreCase(want)) { a.text = l; return a; }
            return null;
        }
        if (kind.equals("newlook")) {
            a.text = clip(str(m.get("name")), 30);
            Object set = m.get("set");
            if (a.text.isEmpty() || !(set instanceof Map)) return null;
            for (Map.Entry<String, Object> e : ((Map<String, Object>) set).entrySet()) {
                Integer v = allowed(e.getKey(), e.getValue());
                if (v != null && lookKeys.contains(e.getKey()) && a.set.size() < 12) a.set.put(e.getKey(), v);
            }
            return a.set.isEmpty() ? null : a;
        }
        if (kind.equals("card")) {
            String type = str(m.get("type"));
            if (!(type.equals("note") || type.equals("countdown") || type.equals("habit"))) return null;
            a.extra = type;
            a.text = clip(str(m.get("text")), 120);
            if (a.text.isEmpty()) return null;
            if (type.equals("countdown")) {
                try {
                    a.key = LocalDate.parse(str(m.get("date"))).toString();
                } catch (RuntimeException e) {
                    return null;
                }
            }
            return a;
        }
        if (kind.equals("nextpicture")) return a;
        return null;
    }
}
