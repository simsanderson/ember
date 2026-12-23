package app.ember.launcher;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What we ask the model, and how its answer is read. Pure Java. */
final class AiSort {
    static final String RULES =
        "You organise the apps on one person's Android phone into folders.\n"
        + "You get one app per line as number|name|package.\n"
        + "Give every app exactly one folder. Group by what a person would be doing when they reach for the app, "
        + "so that each folder is obviously about one thing. Prefer specific folders (Reading, Banking, Credit reports, "
        + "Devices, Files, Faith) over broad ones (Work, Tools, Lifestyle). Put an app in Work only if it is plainly for a job. "
        + "Companion apps for hardware go with devices or smart home. Never use a folder called Other or Misc: find a real home. "
        + "Aim for 2 to 16 apps in a folder. Folder names are short, at most 18 characters.\n"
        + "Reply with one line per app as number|Folder, and nothing else.";

    static String question(List<String> apps, List<String> folders) {
        StringBuilder q = new StringBuilder();
        if (!folders.isEmpty()) {
            q.append("Folders already in use, reuse one wherever it fits:");
            for (String f : folders) q.append(' ').append(f).append(';');
            q.append("\n\n");
        }
        for (int i = 0; i < apps.size(); i++) q.append(i + 1).append('|').append(apps.get(i)).append('\n');
        return q.toString();
    }

    /** App index (from 0) to folder name. Lines that aren't an answer are ignored. */
    static Map<Integer, String> read(String reply, int apps) {
        Map<Integer, String> out = new LinkedHashMap<Integer, String>();
        for (String line : reply.split("\n")) {
            String[] part = line.replace("*", "").replace("`", "").split("\\|");
            if (part.length < 2) continue;
            int n;
            try {
                n = Integer.parseInt(part[0].trim()) - 1;
            } catch (NumberFormatException e) {
                continue;
            }
            String folder = part[part.length - 1].trim();
            if (folder.length() > 24) folder = folder.substring(0, 24).trim();
            if (n >= 0 && n < apps && !folder.isEmpty()) out.put(n, folder);
        }
        return out;
    }
}
