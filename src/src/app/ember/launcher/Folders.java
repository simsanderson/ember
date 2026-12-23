package app.ember.launcher;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** First guess at which folder an app belongs in. The user can override all of it. Pure Java. */
final class Folders {
    static final String[] NAMES = {
        "Faith", "Messages", "Social", "Phone & contacts", "Email", "Calendar", "Notes & lists", "Documents", "Files",
        "Work", "AI", "Books", "Audiobooks", "Podcasts", "Music", "Video", "Games", "Photos", "Camera", "News", "Sports",
        "Learning", "Kids", "Banking", "Payments", "Investing", "Shopping", "Food", "Grocery", "Maps", "Travel", "Weather",
        "Health", "Fitness", "Smart home", "Devices", "Car", "Browsers", "Passwords & security", "Utilities", "Google", "Samsung", "Other"};

    // Order matters: the first rule that matches wins. Words of 5+ letters also match inside longer words.
    private static final String[][] RULES = {
        {"Faith", "bible church baptist chapel sermon gospel hymn hymnal devotion youversion logos olivetree prayer scripture ministry verses verse tithe tithely subsplash"},
        // Apps that exist to run a gadget of yours.
        {"Devices", "supernote seeed seeedash boox remarkable garmin zepp"},
        {"AI", "wispr llm claude anthropic chatgpt openai gemini bard copilot perplexity grok"},
        {"Audiobooks", "audible audiobook audiobooks audiobookshelf librofm chirp"},
        {"Podcasts", "podcast podcasts pocketcasts podcastaddict overcast castbox"},
        {"Car", "wireless aawireless auto automotive ford toyota honda chevrolet nissan hyundai subaru jeep vehicle carplay gasbuddy obd"},
        {"Smart home", "govee ubox uboxpro alta openpath smartthings wear wearable watch alexa ring nest thermostat hue roomba tuya kasa wyze printer garage eufy tile chromecast"},
        {"Grocery", "anylist kroger aldi instacart publix heb meijer safeway grocery samsclub costco"},
        {"Food", "food restaurant recipe recipes doordash grubhub ubereats starbucks mcdonald mcdonalds chickfila pizza dominos kitchen gluten findmeglutenfree dining yelp chick wendys taco subway sonic panera dunkin culvers zaxbys"},
        {"Investing", "etrade invest investing fidelity robinhood vanguard schwab crypto coinbase stocks"},
        {"Payments", "pay paypal venmo wallet cash cashapp zelle"},
        {"Banking", "wellsfargo fargo citi citibank citimobile cutx cutxmobile fico myfico experian equifax transunion quicken usbank pnc truist bank banking finance budget credit capitalone chase insurance tax creditunion amex discover sofi ally usaa navyfederal mortgage loan mint"},
        {"Shopping", "shop shopping mshop walmart target ebay etsy lowes homedepot marketplace"},
        {"Weather", "weather radar"},
        {"Maps", "maps waze transit navigation"},
        {"Travel", "uber lyft trail trails alltrails airline airlines flight hotel airbnb travel parking expedia"},
        {"Fitness", "fitness fitbit workout strava gym steps"},
        {"Health", "health medical pharmacy mychart sleep walgreens cvs doctor"},
        {"Email", "mail gmail email outlook gm inbox"},
        {"Calendar", "calendar planner reminder reminders"},
        {"Notes & lists", "linkwarden notes keep note todoist todo tasks clickup notion plaud recorder voicenote checklist obsidian evernote onenote"},
        {"Files", "localsend files file myfiles filemanager explorer solidexplorer zarchiver unzip rar zip syncthing wetransfer ftp pcloud drive onedrive dropbox box backup icloud"},
        {"Documents", "docs sheets slides office word excel powerpoint scan acrobat adobe pdf"},
        {"Messages", "messages messaging messenger whatsapp telegram signal discord groupme"},
        {"Phone & contacts", "dialer contacts phone meet zoom duo voice"},
        {"Work", "github slack teams workday adp gusto indeed"},
        {"Social", "facebook instagram snapchat reddit twitter tiktok linkedin pinterest nextdoor threads bluesky"},
        {"Sports", "sports espn nfl nba mlb scores fantasy"},
        {"Learning", "duolingo learn learning classroom course school khan study quizlet canvas"},
        {"Kids", "kids toddler abcmouse"},
        {"Books", "kindle reader books libby hoopla goodreads library bookshelf storytel scribd everand"},
        {"Music", "music spotify pandora radio soundcloud"},
        {"Video", "video youtube netflix hulu disney plex roku vudu tubi tv vlc player"},
        {"Camera", "camera"},
        {"Photos", "photo photos gallery lightroom snapseed"},
        {"News", "news feed rss"},
        {"Browsers", "browser chrome firefox brave sbrowser duckduckgo"},
        {"Passwords & security", "verisign cloaked vpn authenticator password manager security bitwarden lastpass antivirus"},
        {"Utilities", "settings amaze clock calculator flashlight find scanner qr remote speedtest printer1 wifi installer translate keyboard launcher cleaner"},
    };

    /** androidCategory is ApplicationInfo.category: 0 game, 1 audio, 2 video, 3 image, 4 social, 5 news, 6 maps, 7 productivity, -1 none. */
    static String of(String pkg, String label, int androidCategory) {
        if (androidCategory == 0) return "Games";
        String p = pkg.toLowerCase(Locale.ROOT);
        if (p.equals("com.android.vending") || p.equals("com.google.android.googlequicksearchbox")) return "Google";
        String name = label.toLowerCase(Locale.ROOT);
        Set<String> words = new HashSet<String>(Arrays.asList((p + " " + name).split("[^a-z]+")));
        words.removeAll(Arrays.asList("com", "org", "net", "app", "apps", "android", "google", "samsung", "sec", "mobile"));
        if (name.contains("audiobook")) return "Audiobooks";
        for (String[] rule : RULES) {
            for (String k : rule[1].split(" ")) {
                for (String w : words) {
                    if (w.equals(k) || (k.length() >= 5 && w.contains(k))) return rule[0];
                }
            }
        }
        String[] byCategory = {null, "Music", "Video", "Photos", "Social", "News", "Maps"};
        if (androidCategory > 0 && androidCategory < byCategory.length) return byCategory[androidCategory];
        if (p.startsWith("com.google.")) return "Google";
        if (p.startsWith("com.samsung.") || p.startsWith("com.sec.") || p.startsWith("com.osp.")) return "Samsung";
        if (p.startsWith("com.microsoft.")) return "Work";
        if (p.startsWith("com.android.")) return "Utilities";
        // Plenty of banks and gadgets call themselves "productivity", so that alone says nothing about work.
        return "Other";
    }
}
