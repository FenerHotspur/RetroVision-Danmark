package dk.sefblood.retrovision;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/**
 * 2.1: one owner for audio focus while the player is in front.
 *
 * Root-cause candidate for "the sound suddenly disappears": VideoView asked for focus on every open() but ignored
 * focus changes. When another app or the TV system took focus (assistant, casting, a TV service) and did not give it
 * back, Android 12+ fades the losing player to silence while its picture keeps running — and nothing asked for focus
 * again. Now: VideoView's own focus handling is switched off, this class holds focus for the whole player session,
 * logs every change to /log ("lyd: …"), and asks again after a permanent loss while the player is still in front.
 */
final class AudioGuard implements AudioManager.OnAudioFocusChangeListener {
    private final AudioManager am;
    private final Handler h = new Handler(Looper.getMainLooper());
    private AudioFocusRequest req;
    private boolean active;
    /** true while YouTube's web player is on screen: Chromium takes focus itself, so a loss then is expected. */
    java.util.function.BooleanSupplier webOwns = () -> false;
    int losses;

    AudioGuard(Context c) { am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); }

    /** Player in front: take focus (again). */
    void acquire(String why) {
        active = true;
        int r;
        if (Build.VERSION.SDK_INT >= 26) {
            if (req == null) req = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                    .setWillPauseWhenDucked(false).setOnAudioFocusChangeListener(this, h).build();
            r = am.requestAudioFocus(req);
        } else {
            r = am.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        }
        Remote.log("lyd: fokus " + (r == AudioManager.AUDIOFOCUS_REQUEST_GRANTED ? "OK" : "AFVIST") + " (" + why + ")");
    }

    /** Player gone (pause/stop/finish): give focus back. */
    void release() {
        active = false;
        h.removeCallbacksAndMessages(null);
        if (Build.VERSION.SDK_INT >= 26) { if (req != null) am.abandonAudioFocusRequest(req); }
        else am.abandonAudioFocus(this);
    }

    @Override public void onAudioFocusChange(int change) {
        switch (change) {
            case AudioManager.AUDIOFOCUS_GAIN: Remote.log("lyd: fokus tilbage"); break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT: Remote.log("lyd: fokus lånt kort af en anden app"); break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK: Remote.log("lyd: dæmpet kort af en anden app"); break;
            case AudioManager.AUDIOFOCUS_LOSS:
                losses++;
                Remote.log("lyd: fokus TABT til en anden app (" + losses + ") — beder om det igen om 1,5 s");
                // still in front and still playing: ask again once the other sound has started/stopped
                if (webOwns.getAsBoolean()) { Remote.log("lyd: YouTube-afspilleren har fokus (forventet)"); break; }
                if (active && losses <= 20) h.postDelayed(() -> { if (active && !webOwns.getAsBoolean()) acquire("igen efter tab"); }, 1500);
                break;
            default: Remote.log("lyd: fokus " + change);
        }
    }
}
