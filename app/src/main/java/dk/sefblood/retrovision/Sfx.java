package dk.sefblood.retrovision;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.Random;

/** Tiny generated sounds: channel-change static and the night-time test tone. */
@SuppressWarnings("deprecation")
public final class Sfx {
    static AudioTrack tone;

    public static void noise(int ms) {
        new Thread(() -> {
            try {
                int sr = 22050, n = sr * ms / 1000;
                short[] b = new short[n];
                Random r = new Random();
                for (int i = 0; i < n; i++) {                       // soft two-note station chime instead of hiss
                    double f = i < n / 2 ? 880 : 1318.5, env = Math.sin(Math.PI * (i % (n / 2)) / (n / 2.0));
                    b[i] = (short) (Math.sin(2 * Math.PI * f * i / sr) * 1800 * env);
                }
                AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, n * 2, AudioTrack.MODE_STATIC);
                t.write(b, 0, n);
                t.play();
                Thread.sleep(ms + 150);
                t.release();
            } catch (Throwable ignored) { }
        }, "rv-noise").start();
    }

    public static synchronized void toneOn() {
        if (tone != null) return;
        try {
            int sr = 22000, n = sr;                       // 1 kHz = exactly 22 samples per cycle
            short[] b = new short[n];
            for (int i = 0; i < n; i++) b[i] = (short) (Math.sin(2 * Math.PI * i / 22.0) * 2200);
            tone = new AudioTrack(AudioManager.STREAM_MUSIC, sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, n * 2, AudioTrack.MODE_STATIC);
            tone.write(b, 0, n);
            tone.setLoopPoints(0, n, -1);
            tone.play();
        } catch (Throwable e) { tone = null; }
    }

    public static synchronized void toneOff() {
        if (tone == null) return;
        try { tone.stop(); } catch (Throwable ignored) { }
        tone.release();
        tone = null;
    }
}
