package app.ember.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** What's playing, with its controls. Needs the same notification access as the dots. */
final class MediaBar extends LinearLayout {
    private final Activity a;
    private final TextView title, play;
    private MediaController now;
    private boolean listening;
    boolean wanted = true;

    private final MediaController.Callback changes = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { draw(); }
        @Override public void onMetadataChanged(MediaMetadata m) { draw(); }
        @Override public void onSessionDestroyed() { use(null); }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener sessions =
            new MediaSessionManager.OnActiveSessionsChangedListener() {
        public void onActiveSessionsChanged(List<MediaController> list) { pick(list); }
    };

    MediaBar(Activity activity) {
        super(activity);
        a = activity;
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 6), 0);
        setBackground(Ui.glass(a, 22));
        title = Ui.text(a, "", 13, Ui.INK);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                if (now == null) return;
                android.content.Intent open = a.getPackageManager().getLaunchIntentForPackage(now.getPackageName());
                if (open != null) a.startActivity(open);
            }
        });
        addView(title, new LayoutParams(0, -2, 1));
        button("\u23EE", "Previous").setOnClickListener(new OnClickListener() {
            public void onClick(View v) { if (now != null) now.getTransportControls().skipToPrevious(); }
        });
        play = button("\u23EF", "Play or pause");
        play.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                if (now == null) return;
                if (playing()) now.getTransportControls().pause(); else now.getTransportControls().play();
            }
        });
        button("\u23ED", "Next").setOnClickListener(new OnClickListener() {
            public void onClick(View v) { if (now != null) now.getTransportControls().skipToNext(); }
        });
        setVisibility(GONE);
    }

    private TextView button(String glyph, String label) {
        TextView t = Ui.text(a, glyph, 18, Ui.INK);
        t.setGravity(Gravity.CENTER);
        t.setContentDescription(label);
        addView(t, new LayoutParams(Ui.dp(a, 42), -1));
        return t;
    }

    void start() {
        if (!wanted || !Dots.allowed(a)) {
            use(null);
            return;
        }
        MediaSessionManager m = (MediaSessionManager) a.getSystemService(Context.MEDIA_SESSION_SERVICE);
        ComponentName me = new ComponentName(a, Dots.class);
        try {
            if (!listening) m.addOnActiveSessionsChangedListener(sessions, me);
            listening = true;
            pick(m.getActiveSessions(me));
        } catch (SecurityException e) {
            use(null); // access was just taken away
        }
    }

    void stop() {
        if (listening) {
            ((MediaSessionManager) a.getSystemService(Context.MEDIA_SESSION_SERVICE)).removeOnActiveSessionsChangedListener(sessions);
            listening = false;
        }
        if (now != null) now.unregisterCallback(changes);
        now = null;
    }

    private void pick(List<MediaController> list) {
        MediaController best = null;
        for (MediaController c : list) {
            PlaybackState s = c.getPlaybackState();
            if (s != null && s.getState() == PlaybackState.STATE_PLAYING) {
                best = c;
                break;
            }
            if (best == null && c.getMetadata() != null) best = c;
        }
        use(best);
    }

    private void use(MediaController c) {
        if (now != null) now.unregisterCallback(changes);
        now = c;
        if (now != null) now.registerCallback(changes);
        draw();
    }

    private boolean playing() {
        return now != null && now.getPlaybackState() != null && now.getPlaybackState().getState() == PlaybackState.STATE_PLAYING;
    }

    /**
     * Players leave sessions behind long after you've finished with them, sometimes with nothing in them.
     * Show one only while it plays, or for a few minutes after it stops so it can be resumed.
     */
    static boolean worthShowing(String title, PlaybackState s, long nowElapsed) {
        if (title == null || title.trim().isEmpty() || s == null) return false;
        int state = s.getState();
        if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) return true;
        return state == PlaybackState.STATE_PAUSED && s.getLastPositionUpdateTime() > 0
                && nowElapsed - s.getLastPositionUpdateTime() < LINGER;
    }

    static final long LINGER = 5 * 60000L;

    void draw() {
        MediaMetadata m = now == null ? null : now.getMetadata();
        String name = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_TITLE);
        boolean show = wanted && worthShowing(name, now == null ? null : now.getPlaybackState(), android.os.SystemClock.elapsedRealtime());
        setVisibility(show ? VISIBLE : GONE);
        if (!show) return;
        String by = m.getString(MediaMetadata.METADATA_KEY_ARTIST);
        title.setText(by == null || by.trim().isEmpty() ? name : name + "  \u00B7  " + by);
        play.setText(playing() ? "\u23F8" : "\u25B6");
    }
}
