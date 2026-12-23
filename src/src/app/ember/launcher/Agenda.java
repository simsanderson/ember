package app.ember.launcher;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.text.format.DateFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** The next couple of calendar events, for the lines under the clock. */
final class Agenda {
    static final class Event {
        long id, begin, end;
        boolean allDay;
        String text;
    }

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    static String when(LocalDate today, LocalDate day, String time) {
        String date = day.equals(today) || day.isBefore(today) ? "" : day.equals(today.plusDays(1)) ? "Tomorrow" :
                day.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault());
        if (time == null) return date.isEmpty() ? "Today" : date;
        return date.isEmpty() ? time : date + " " + time;
    }

    /** Events in the next three months whose title has these words. */
    static List<Event> search(Context c, String words, int max) {
        List<Event> out = new ArrayList<Event>();
        if (!allowed(c) || words.trim().length() < 2) return out;
        long now = System.currentTimeMillis();
        Uri.Builder b = CalendarContract.Instances.CONTENT_SEARCH_URI.buildUpon();
        ContentUris.appendId(b, now - Ranker.DAY);
        ContentUris.appendId(b, now + 90 * Ranker.DAY);
        b.appendPath(words.trim());
        String[] cols = {CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.TITLE};
        LocalDate today = LocalDate.now();
        try (Cursor q = c.getContentResolver().query(b.build(), cols, CalendarContract.Instances.VISIBLE + "=1", null,
                CalendarContract.Instances.BEGIN + " ASC")) {
            while (q != null && q.moveToNext() && out.size() < max) {
                Event e = new Event();
                e.id = q.getLong(0);
                e.begin = q.getLong(1);
                e.end = q.getLong(2);
                e.allDay = q.getInt(3) == 1;
                ZoneId zone = e.allDay ? ZoneOffset.UTC : ZoneId.systemDefault();
                LocalDate day = Instant.ofEpochMilli(e.begin).atZone(zone).toLocalDate();
                String time = e.allDay ? null : DateFormat.getTimeFormat(c).format(new Date(e.begin));
                String title = q.getString(4);
                String date = day.equals(today) ? "Today" : day.equals(today.plusDays(1)) ? "Tomorrow"
                        : day.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
                        + " " + day.getDayOfMonth() + " " + day.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault());
                e.text = date + (time == null ? "" : " " + time) + "  \u00B7  " + (title == null || title.isEmpty() ? "(no title)" : title);
                out.add(e);
            }
        } catch (RuntimeException ignored) {
            // No calendar provider or a refused search just means no lines.
        }
        return out;
    }

    static List<Event> upcoming(Context c, int max) {
        List<Event> out = new ArrayList<Event>();
        if (!allowed(c)) return out;
        long now = System.currentTimeMillis();
        Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(b, now - Ranker.DAY);
        ContentUris.appendId(b, now + 3 * Ranker.DAY);
        String[] cols = {CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.TITLE};
        LocalDate today = LocalDate.now();
        try (Cursor q = c.getContentResolver().query(b.build(), cols, CalendarContract.Instances.VISIBLE + "=1", null,
                CalendarContract.Instances.BEGIN + " ASC")) {
            while (q != null && q.moveToNext() && out.size() < max) {
                Event e = new Event();
                e.id = q.getLong(0);
                e.begin = q.getLong(1);
                e.end = q.getLong(2);
                e.allDay = q.getInt(3) == 1;
                // All-day events are stored at UTC midnight, so compare their dates in UTC.
                ZoneId zone = e.allDay ? ZoneOffset.UTC : ZoneId.systemDefault();
                LocalDate day = Instant.ofEpochMilli(e.begin).atZone(zone).toLocalDate();
                if (e.allDay ? !Instant.ofEpochMilli(e.end).atZone(zone).toLocalDate().isAfter(today) : e.end <= now) continue;
                String time = e.allDay ? null : DateFormat.getTimeFormat(c).format(new Date(e.begin));
                String title = q.getString(4);
                e.text = when(today, day, time) + "  \u00B7  " + (title == null || title.isEmpty() ? "(no title)" : title);
                out.add(e);
            }
        } catch (RuntimeException ignored) {
            // A missing or broken calendar provider just means no lines under the clock.
        }
        return out;
    }
}
