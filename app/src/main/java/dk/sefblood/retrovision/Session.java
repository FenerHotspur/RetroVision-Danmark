package dk.sefblood.retrovision;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;

/**
 * 2.5: tells the system what is playing, so "pause" said to the remote, play/pause from the TV's own remote (HDMI-CEC), the Google Home
 * app and headphones reach the player. Before, only keys sent straight to our window worked. Also pauses when headphones drop out.
 */
final class Session {
    interface Player { void play(boolean on); void to(long ms); void step(int d); void close(); }
    private MediaSession ms;
    private final Activity a;
    private final BroadcastReceiver noisy;

    Session(Activity act, Player p) {
        a = act;
        noisy = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { Remote.log("lyd: høretelefoner væk · pause"); p.play(false); } };
        try {
            a.registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
            ms = new MediaSession(a, "RetroVision");
            ms.setCallback(new MediaSession.Callback() {
                @Override public void onPlay() { p.play(true); }
                @Override public void onPause() { p.play(false); }
                @Override public void onStop() { p.close(); }
                @Override public void onSeekTo(long pos) { p.to(pos); }
                @Override public void onSkipToNext() { p.step(1); }
                @Override public void onSkipToPrevious() { p.step(-1); }
                @Override public void onFastForward() { p.to(-2); }
                @Override public void onRewind() { p.to(-1); }
            });
        } catch (Exception e) { Remote.log("session: " + e); ms = null; }
    }

    void state(String title, String sub, long pos, long dur, boolean playing, boolean busy, boolean canSeek) {
        if (ms == null) return;
        try {
            long act = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                    | (canSeek ? PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND : 0);
            ms.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title).putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, sub).putLong(MediaMetadata.METADATA_KEY_DURATION, canSeek ? dur : -1).build());
            ms.setPlaybackState(new PlaybackState.Builder().setActions(act).setState(busy ? PlaybackState.STATE_BUFFERING : playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, pos, playing && !busy ? 1f : 0f).build());
            if (!ms.isActive()) ms.setActive(true);
        } catch (Exception e) { Remote.log("session: " + e); }
    }
    void off() { if (ms != null) try { ms.setActive(false); } catch (Exception ignored) { } }
    void end() { try { a.unregisterReceiver(noisy); } catch (Exception ignored) { } if (ms != null) { ms.release(); ms = null; } }
}
