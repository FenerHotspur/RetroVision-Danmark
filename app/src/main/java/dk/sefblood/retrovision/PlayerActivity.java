package dk.sefblood.retrovision;

import android.app.Activity;
import android.content.Intent;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.VideoView;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** Full-screen playback: archive films, live channels (with zapping) and Plex, with resume and a CRT OSD. */
public class PlayerActivity extends Activity implements Alerts.Shutdown {
    VideoView vv;
    Osd osd;
    FrameLayout root;
    final List<Item> list = new ArrayList<>();
    int idx;
    Item cur;
    boolean live, prepared, triedTranscode, paused;
    boolean mode43;
    long startAt, loadStarted, token;
    boolean rv, px, offAir, interlude;
    long tcAt;
    boolean pxOn() { return px; }
    Schedule.Slot slot;
    final List<String[]> subSrc = new ArrayList<>();
    int subSel = -1;
    List<Subs.Cue> cues;
    boolean menu;
    int menuRow;
    boolean adMode, ident;
    String digitBuf = "";
    long digitAt, lastTick, acc;

    public static void start(Activity a, List<Item> l, int idx) {
        JSONArray arr = new JSONArray();
        for (Item x : l) arr.put(x.toJson());
        Intent i = new Intent(a, PlayerActivity.class);
        i.putExtra("items", arr.toString());
        i.putExtra("index", idx);
        a.startActivity(i);
    }
    final Handler h = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try {
            JSONArray a = new JSONArray(getIntent().getStringExtra("items"));
            for (int i = 0; i < a.length(); i++) list.add(Item.fromJson(a.getJSONObject(i)));
        } catch (Exception e) { finish(); return; }
        if (list.isEmpty()) { finish(); return; }
        idx = Math.max(0, Math.min(list.size() - 1, getIntent().getIntExtra("index", 0)));
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        vv = new VideoView(this);
        root.addView(vv, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        osd = new Osd(this);
        root.addView(osd, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        vv.setOnPreparedListener(mp -> {
            prepared = true;
            osd.loading = false; osd.buffering = false;
            if (adMode) { vv.start(); paused = false; osd.invalidate(); return; }
            if (px && slot != null) {
                long off = System.currentTimeMillis() - slot.start + slot.seek - tcAt;
                int dur = vv.getDuration();
                if (dur > 0 && off > dur - 5000) { tunePx(); return; }
                if (off > 3000) vv.seekTo((int) off);
            } else if (rv && slot != null) {
                long off = System.currentTimeMillis() - slot.start;
                int dur = vv.getDuration();
                if (dur > 0 && off > dur - 5000) { interlude(); return; }
                if (off > 3000) vv.seekTo((int) off);
            } else if (startAt > 0) { vv.seekTo((int) startAt); osd.flash("Fortsætter fra " + RetroView.time(startAt)); }
            vv.start();
            paused = false;
            osd.show();
        });
        vv.setOnErrorListener((mp, what, extra) -> {
            if (adMode) { adMode = false; try { vv.stopPlayback(); } catch (Exception ignored) { } prepared = false; osd.invalidate(); return true; }
            if (px && slot != null && !triedTranscode) {
                triedTranscode = true; osd.flash("Skifter til Plex-omkodning…");
                tcAt = Math.max(0, System.currentTimeMillis() - slot.start + slot.seek);
                open(Plex.transcodeUrl(slot.it) + "&offset=" + tcAt / 1000);
                return true;
            }
            if ("plex".equals(cur.kind) && !triedTranscode) { triedTranscode = true; osd.flash("Skifter til Plex-omkodning…"); open(Plex.transcodeUrl(cur)); return true; }
            fail("Kilden kunne ikke afspilles (" + what + "/" + extra + ")");
            return true;
        });
        vv.setOnInfoListener((mp, what, extra) -> {
            if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) osd.buffering = true;
            else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END || what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) osd.buffering = false;
            osd.invalidate();
            return false;
        });
        vv.setOnCompletionListener(mp -> {
            if (rv && adMode) { adMode = false; prepared = false; nextBreakItem(); return; }
            if (rv) { interlude(); return; }
            if (px) { osd.zap(); Sfx.noise(260); tunePx(); return; }
            if (live) { fail("Udsendelsen stoppede"); return; }
            save(true);
            finish();
        });
        start();
        loop();
    }

    void loop() {
        h.postDelayed(() -> {
            if (!prepared && !osd.error && !offAir && !interlude && loadStarted > 0 && SystemClock.uptimeMillis() - loadStarted > 25_000) fail("Ingen forbindelse til kilden (tidsudløb)");
            long t = SystemClock.uptimeMillis();
            if (lastTick > 0 && prepared && !paused) acc += t - lastTick;
            lastTick = t;
            if (acc >= 30_000) flush();
            if (px && prepared && slot != null && System.currentTimeMillis() >= slot.end) {   // next title on the Plex channel
                prepared = false; osd.zap(); Sfx.noise(260); tunePx();
            }
            if (adMode && slot != null && slot.end - System.currentTimeMillis() < 8_000) {   // wrap up the break with the channel ident
                adMode = false; prepared = false; ident = true;
                try { vv.stopPlayback(); } catch (Exception ignored) { }
            }
            if (!digitBuf.isEmpty() && t - digitAt > 1500) commitDigits();
            osd.invalidate();
            loop();
        }, cues != null ? 250 : 500);
    }

    void start() {
        cur = list.get(idx);
        live = "live".equals(cur.kind);
        rv = "rvch".equals(cur.kind);
        px = "pxch".equals(cur.kind);
        tcAt = 0;
        prepared = false; triedTranscode = false; paused = false; offAir = false; interlude = false; slot = null;
        Sfx.toneOff();
        subSrc.clear(); subSel = -1; cues = null;
        osd.reset();
        token++;
        startAt = 0;
        if (live || rv || px) { osd.zap(); Sfx.noise(320); }
        if (live) Store.pushLive(cur);
        loadStarted = SystemClock.uptimeMillis();
        if (rv) { tuneRv(); return; }
        if (px) { tunePx(); return; }
        startAt = Store.resumePos(cur);
        if (startAt == 0 && "plex".equals(cur.kind)) startAt = cur.offset;
        final long tk = token;
        if ("arch".equals(cur.kind)) {
            Net.IO.execute(() -> {
                try {
                    Archive.Res r = Archive.resolve(cur.id);
                    h.post(() -> { if (tk != token) return; subSrc.addAll(r.subs); autoSub(); open(r.url); });
                } catch (Exception e) {
                    h.post(() -> { if (tk == token) fail(e.getMessage() == null ? "Ingen afspilbar fil" : e.getMessage()); });
                }
            });
        } else if ("plex".equals(cur.kind)) {
            open(Plex.playUrl(cur));
            Net.IO.execute(() -> {
                try { List<String[]> l = Plex.subtitles(cur.id); h.post(() -> { if (tk == token) { subSrc.addAll(l); autoSub(); } }); } catch (Exception ignored) { }
            });
        } else {
            open(cur.url);
        }
    }

    /** RetroVision channel: find what the schedule says is on now and join it mid-programme. */
    void tuneRv() {
        final long tk = token;
        offAir = false; interlude = false;
        osd.loading = true;
        Net.IO.execute(() -> {
            try {
                int ch = Schedule.index(cur.id);
                Schedule.Slot s = Schedule.at(ch, System.currentTimeMillis());
                if (s == null) { h.post(() -> { if (tk == token) closedown(); }); return; }
                final String url;
                final List<String[]> subs = new ArrayList<>();
                if ("arch".equals(s.it.kind)) { Archive.Res r = Archive.resolve(s.it.id); url = r.url; subs.addAll(r.subs); }
                else if ("plex".equals(s.it.kind)) url = Plex.playUrl(s.it);
                else url = s.it.url;
                h.post(() -> {
                    if (tk != token) return;
                    slot = s;
                    subSrc.clear(); subSrc.addAll(subs); subSel = -1; cues = null; autoSub();
                    open(url);
                });
            } catch (Exception e) {
                h.post(() -> { if (tk == token) fail(e.getMessage() == null ? "Kanalen kunne ikke stilles ind" : e.getMessage()); });
            }
        });
    }

    /** Plex channel: join whatever the channel's programme says is on now, mid-film. */
    void tunePx() {
        final long tk = ++token;
        prepared = false; triedTranscode = false; tcAt = 0;
        osd.loading = true;
        Net.IO.execute(() -> {
            try {
                Schedule.Slot s = PlexTV.at(cur.id, System.currentTimeMillis());
                if (s == null) throw new Exception("Kanalen har intet program lige nu");
                h.post(() -> {
                    if (tk != token) return;
                    slot = s;
                    subSrc.clear(); subSel = -1; cues = null;
                    open(Plex.playUrl(s.it));
                });
            } catch (Exception e) {
                h.post(() -> { if (tk == token) fail(e.getMessage() == null ? "Kanalen kunne ikke stilles ind" : e.getMessage()); });
            }
        });
    }

    void closedown() {
        offAir = true; prepared = false; osd.loading = false; osd.buffering = false;
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        Sfx.toneOn();
        final long tk = token;
        long now = System.currentTimeMillis();
        h.postDelayed(() -> { if (tk == token && offAir && !isFinishing()) { Sfx.toneOff(); start(); } }, Schedule.nextOpen(now) - now + 1000);
        osd.show();
    }

    /** Between programmes (or when a film ends before its slot): a classic pause card until the next one. */
    void interlude() {
        interlude = true; adMode = false; ident = false; prepared = false; osd.loading = false; osd.buffering = false;
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        final long tk = token;
        long wait = slot == null ? 0 : slot.end - System.currentTimeMillis();
        nextBreakItem();
        h.postDelayed(() -> { if (tk == token && interlude && !isFinishing()) { interlude = false; adMode = false; ident = false; osd.zap(); Sfx.noise(320); tuneRv(); } }, Math.max(500, wait + 500));
        osd.show();
    }

    /** Fills the break: real vintage TV commercials from the archive, then the RetroVision ident just before the next programme. */
    void nextBreakItem() {
        long left = slot == null ? 0 : slot.end - System.currentTimeMillis();
        if (left < 25_000) { ident = left > 2_500; osd.invalidate(); return; }
        final long tk = token;
        Net.IO.execute(() -> {
            try {
                List<Item> ads = Archive.search("collection:classic_tv_commercials", "downloads desc", 150, "Reklame", false);
                if (ads.isEmpty()) return;
                Archive.Res r = Archive.resolve(ads.get((int) (Math.random() * ads.size())).id);
                h.post(() -> {
                    if (tk != token || !interlude || isFinishing()) return;
                    if (slot.end - System.currentTimeMillis() < 20_000) { ident = true; return; }
                    adMode = true;
                    open(r.url);
                });
            } catch (Exception ignored) { }   // no ads available: the pause card stays
        });
    }

    void commitDigits() {
        int n;
        try { n = Integer.parseInt(digitBuf); } catch (Exception e) { n = -1; }
        digitBuf = "";
        for (int i = 0; i < list.size(); i++) if (list.get(i).num == n) { idx = i; start(); return; }
        osd.flash("Kanal " + n + " findes ikke her");
    }

    void flush() {
        if (acc <= 0) return;
        Store.addWatch(cur, acc);
        if (Store.kid()) Store.addKidUsed(acc);
        acc = 0;
        if (Store.kidOver()) finish();
    }

    @Override public void shutdown(Runnable after) {
        try { vv.pause(); } catch (Exception ignored) { }
        Sfx.toneOff();
        osd.shutAt = SystemClock.uptimeMillis();
        osd.invalidate();
        h.postDelayed(after, 950);
    }

    void autoSub() {
        if (subSel >= 0) return;
        for (int i = 0; i < subSrc.size(); i++) if ("da".equals(subSrc.get(i)[2])) { selectSub(i); return; }
    }

    void selectSub(int i) {
        subSel = i;
        cues = null;
        if (i < 0 || i >= subSrc.size()) { subSel = -1; return; }
        final String url = subSrc.get(i)[1];
        Net.IO.execute(() -> {
            try {
                List<Subs.Cue> c = Subs.parse(Net.text(url, null));
                h.post(() -> { if (subSel == i) { cues = c; osd.flash("Undertekster: " + subSrc.get(i)[0]); } });
            } catch (Exception e) { h.post(() -> osd.flash("Underteksterne kunne ikke hentes")); }
        });
    }

    void open(String url) {
        prepared = false;
        loadStarted = SystemClock.uptimeMillis();
        Map<String, String> hd = new HashMap<>();
        hd.put("User-Agent", Net.UA);
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        vv.setVideoURI(Uri.parse(url), hd);
        vv.requestFocus();
    }

    void fail(String why) {
        prepared = false;
        Sfx.toneOff();
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        osd.fail(why);
    }

    void zap(int d) {
        if (!(live || rv || px) || list.size() < 2) return;
        idx = (idx + d + list.size()) % list.size();
        start();
    }

    void applyMode() {
        int hgt = root.getHeight();
        FrameLayout.LayoutParams lp = mode43 && hgt > 0
                ? new FrameLayout.LayoutParams(hgt * 4 / 3, -1, Gravity.CENTER)
                : new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
        vv.setLayoutParams(lp);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (e.getAction() != KeyEvent.ACTION_DOWN) return k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_MENU || super.dispatchKeyEvent(e);
        if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9 && (live || rv || px) && !menu) {
            if (digitBuf.length() < 3) digitBuf += (char) ('0' + k - KeyEvent.KEYCODE_0);
            digitAt = SystemClock.uptimeMillis();
            osd.show();
            return true;
        }
        if (menu) {
            switch (k) {
                case KeyEvent.KEYCODE_DPAD_UP: menuRow = Math.max(0, menuRow - 1); break;
                case KeyEvent.KEYCODE_DPAD_DOWN: menuRow = Math.min(2, menuRow + 1); break;
                case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (menuRow == 2) { int m = Alerts.cycleSleep(); osd.flash(m == 0 ? "Sov-timer slået fra" : "TV'et slukker om " + m + " min"); }
                    else if (menuRow == 0) { mode43 = !mode43; applyMode(); }
                    else if (!subSrc.isEmpty()) {
                        int n = subSel + (k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                        if (n < -1) n = subSrc.size() - 1;
                        if (n >= subSrc.size()) n = -1;
                        selectSub(n);
                    }
                    break;
                default: menu = false;
            }
            osd.show();
            return true;
        }
        switch (k) {
            case KeyEvent.KEYCODE_BACK: finish(); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_SPACE:
                if (osd.error) { start(); return true; }
                if (offAir || interlude) { osd.show(); return true; }
                if (!prepared) return true;
                if ((live || rv || px) && !paused && k != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { osd.show(); return true; }
                togglePause();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY: if (paused) togglePause(); return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE: if (!paused) togglePause(); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_MEDIA_REWIND: seek(-15_000); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: seek(30_000); return true;
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_CHANNEL_UP: if (live || rv || px) zap(1); else osd.show(); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_CHANNEL_DOWN: if (live || rv || px) zap(-1); else osd.show(); return true;
            case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_INFO: case KeyEvent.KEYCODE_CAPTIONS: menu = true; menuRow = 0; osd.show(); return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT: zap(1); return true;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS: zap(-1); return true;
        }
        return super.dispatchKeyEvent(e);
    }

    void togglePause() {
        if (paused) { vv.start(); paused = false; } else { vv.pause(); paused = true; save(false); }
        osd.show();
    }

    void seek(int d) {
        if (live || rv || !prepared) { osd.show(); return; }
        int dur = vv.getDuration();
        int pos = Math.max(0, vv.getCurrentPosition() + d);
        if (dur > 0) pos = Math.min(dur - 2000, pos);
        vv.seekTo(pos);
        osd.flash((d > 0 ? "+" : "") + d / 1000 + " s");
        osd.show();
    }

    void save(boolean done) {
        if (live || rv || cur == null || !prepared) return;
        long pos = vv.getCurrentPosition(), dur = vv.getDuration();
        if (dur <= 0) return;
        if (done || pos > dur - 90_000) Store.clearResume(cur);
        else if (pos > 20_000) Store.setResume(cur, pos, dur);
        if ("plex".equals(cur.kind)) {
            final Item it = cur; final long p = done ? dur : pos;
            Net.IO.execute(() -> Plex.timeline(it, p, dur, "stopped"));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        Remote.setTop(this);
        if (offAir) Sfx.toneOn();
    }

    @Override protected void onPause() {
        super.onPause();
        flush();
        Sfx.toneOff();
        save(false);
        if (prepared && !paused) { try { vv.pause(); } catch (Exception ignored) { } paused = true; }
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        h.removeCallbacksAndMessages(null);
        Sfx.toneOff();
        try { vv.stopPlayback(); } catch (Exception ignored) { }
    }

    /** On-screen display: info bar, progress, channel number, buffering, and an honest "no signal" screen. */
    class Osd extends View {
        boolean loading, buffering, error;
        String errText = "", flashText;
        long shownAt, flashAt, zapAt, staticUntil, shutAt;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG), scan = new Paint();
        final Typeface serif = Typeface.create(Typeface.SERIF, Typeface.BOLD), cond = Typeface.create("sans-serif-condensed", Typeface.NORMAL), condB = Typeface.create("sans-serif-condensed", Typeface.BOLD);
        final Bitmap noise = Bitmap.createBitmap(192, 108, Bitmap.Config.ARGB_8888);
        final int[] px = new int[192 * 108];
        final Random rnd = new Random();
        final RectF rf = new RectF();
        final Rect dst = new Rect();
        Paint vig;

        Osd(Context c) {
            super(c);
            Bitmap sl = Bitmap.createBitmap(1, 4, Bitmap.Config.ARGB_8888);
            sl.setPixel(0, 2, 0x40000000); sl.setPixel(0, 3, 0x24000000);
            scan.setShader(new BitmapShader(sl, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }

        void reset() { loading = true; buffering = false; error = false; errText = ""; show(); }
        void show() { shownAt = SystemClock.uptimeMillis(); invalidate(); }
        void zap() { zapAt = SystemClock.uptimeMillis(); staticUntil = zapAt + 350; }
        void flash(String s) { flashText = s; flashAt = SystemClock.uptimeMillis(); invalidate(); }
        void fail(String why) { error = true; loading = false; buffering = false; errText = why; show(); }

        void text(Canvas c, String s, float x, float y, Typeface tf, float size, int col, Paint.Align a) {
            tp.setTypeface(tf); tp.setTextSize(size); tp.setColor(col); tp.setTextAlign(a); c.drawText(s, x, y, tp);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            vig = new Paint();
            vig.setShader(new RadialGradient(w / 2f, h / 2f, Math.max(w, h) * 0.7f, new int[]{0, 0, 0xAA000000}, new float[]{0, 0.65f, 1}, Shader.TileMode.CLAMP));
        }

        @Override protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            boolean anim = false;
            float W = getWidth(), H = getHeight(), k = H / 1080f;
            c.save();
            if (offAir) drawTestCard(c, W, H);
            else if (interlude && !adMode) { p.setColor(0xFF0A0F18); c.drawRect(0, 0, W, H, p); }
            if (error || now < staticUntil) {
                for (int i = 0; i < px.length; i++) { int g = rnd.nextInt(200); px[i] = 0xFF000000 | g << 16 | g << 8 | g; }
                noise.setPixels(px, 0, 192, 0, 0, 192, 108);
                dst.set(0, 0, (int) W, (int) H);
                c.drawBitmap(noise, null, dst, null);
                anim = true;
            }
            if (mode43 || Store.crt()) { c.drawRect(0, 0, W, H, scan); if (vig != null) c.drawRect(0, 0, W, H, vig); }
            c.scale(k, k);
            float w = W / k;
            if (offAir) {
                rf.set(w / 2 - 470, 700, w / 2 + 470, 960);
                p.setColor(0xF0080C14); c.drawRoundRect(rf, 20, 20, p);
                text(c, "RETROVISION DANMARK", w / 2, 765, serif, 44, 0xFFF3E6C8, Paint.Align.CENTER);
                text(c, "Udsendelsen er slut for i dag · Godnat ☾", w / 2, 820, condB, 32, 0xFFE8B04A, Paint.Align.CENTER);
                text(c, "Vi er tilbage kl. 06:00  ·  klokken er " + new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date()), w / 2, 868, cond, 28, 0xFFE6E0D2, Paint.Align.CENTER);
                text(c, "[▲ ▼] SKIFT KANAL  ·  [TILBAGE] LUK", w / 2, 920, cond, 22, 0xFF8C94A3, Paint.Align.CENTER);
                anim = true;
            } else if (interlude && adMode) {
                rf.set(70, 60, 330, 116); p.setColor(0xD0101826); c.drawRoundRect(rf, 12, 12, p);
                text(c, "REKLAME", 200, 100, condB, 30, 0xFFE8B04A, Paint.Align.CENTER);
                if (slot != null) text(c, cur.title + " fortsætter kl. " + new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date(slot.end)), w - 80, 100, cond, 26, 0xDDF3E6C8, Paint.Align.RIGHT);
            } else if (interlude && ident) {
                drawIdent(c, w, now);
                anim = true;
            } else if (interlude) {
                List<Schedule.Slot> nx = Schedule.peek(Schedule.index(cur.id), System.currentTimeMillis() + 1000, 2);
                Schedule.Slot n = nx.isEmpty() ? null : (slot != null && nx.get(0).start <= System.currentTimeMillis() && nx.size() > 1 ? nx.get(1) : nx.get(0));
                text(c, "PAUSE", w / 2, 380, serif, 120, 0xFFF3E6C8, Paint.Align.CENTER);
                text(c, cur.title.toUpperCase(Locale.ROOT), w / 2, 450, condB, 34, 0xFFE8B04A, Paint.Align.CENTER);
                if (n != null) {
                    text(c, "Om lidt, kl. " + new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date(n.start)) + ":", w / 2, 560, cond, 32, 0xFFB9BFC9, Paint.Align.CENTER);
                    text(c, n.it.title, w / 2, 625, serif, 52, 0xFFF3E6C8, Paint.Align.CENTER);
                }
                text(c, new java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(new java.util.Date()), w / 2, 800, condB, 90, 0xFF4CE07A, Paint.Align.CENTER);
                anim = true;
            } else if (error) {
                rf.set(w / 2 - 520, 380, w / 2 + 520, 700);
                p.setColor(0xF0080C14); c.drawRoundRect(rf, 24, 24, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xFFE5483B); c.drawRoundRect(rf, 24, 24, p); p.setStyle(Paint.Style.FILL);
                text(c, "SIGNAL MANGLER", w / 2, 470, serif, 64, 0xFFF3E6C8, Paint.Align.CENTER);
                text(c, cur.title, w / 2, 530, condB, 30, 0xFFE8B04A, Paint.Align.CENTER);
                text(c, errText, w / 2, 580, cond, 26, 0xFFB9BFC9, Paint.Align.CENTER);
                text(c, live && list.size() > 1 ? "[OK] PRØV IGEN  ·  [▲ ▼] SKIFT KANAL  ·  [TILBAGE] LUK" : "[OK] PRØV IGEN  ·  [TILBAGE] LUK", w / 2, 650, condB, 24, 0xFFE6E0D2, Paint.Align.CENTER);
            } else if ((loading || buffering) && now >= staticUntil) {
                float t = (now % 1200) / 1200f;
                for (int i = 0; i < 7; i++) {
                    float a = (float) Math.abs(Math.sin((t + i / 7f) * Math.PI));
                    p.setColor(Color.argb((int) (80 + 175 * a), 232, 176, 74));
                    c.drawRect(w / 2 - 105 + i * 30, 500 - 30 * a, w / 2 - 85 + i * 30, 540, p);
                }
                text(c, loading ? "SØGER SIGNAL…" : "BUFFERER…", w / 2, 600, condB, 30, 0xFFF3E6C8, Paint.Align.CENTER);
                anim = true;
            }
            boolean info = now - shownAt < 4500 || paused || loading || error || menu;
            String subT = prepared ? Subs.at(cues, vv.getCurrentPosition()) : null;
            if (subT != null) {
                float sy = info ? 860 : 1000;
                String[] ls = subT.split("\n");
                for (int i = ls.length - 1; i >= 0; i--) {
                    tp.setTypeface(condB); tp.setTextSize(44);
                    float tw = tp.measureText(ls[i]);
                    rf.set(w / 2 - tw / 2 - 18, sy - 46, w / 2 + tw / 2 + 18, sy + 14);
                    p.setColor(0xB0000000); c.drawRoundRect(rf, 8, 8, p);
                    text(c, ls[i], w / 2, sy, condB, 44, 0xFFFFFFFF, Paint.Align.CENTER);
                    sy -= 64;
                }
            }
            if (info && !error && !offAir && !interlude) {
                p.setShader(new LinearGradient(0, 760, 0, 1080, 0x00000000, 0xE6000000, Shader.TileMode.CLAMP));
                c.drawRect(0, 760, w, 1080, p); p.setShader(null);
                p.setShader(new LinearGradient(0, 0, 0, 200, 0xCC000000, 0x00000000, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, 200, p); p.setShader(null);
                String badge = pxOn() ? "● PLEX TV · KANAL " + cur.num : rv ? "● RETROVISION · KANAL RV" + cur.num : live ? "● LIVE · KANAL " + String.format(Locale.US, "%02d", cur.num) : "plex".equals(cur.kind) ? "PLEX" : cur.vhs ? "VHS · PAL" : "RETRO-ARKIV";
                text(c, badge, 80, 90, condB, 28, live ? 0xFFFF8A7E : 0xFFE8B04A, Paint.Align.LEFT);
                text(c, "RETROVISION DANMARK", w - 80, 90, serif, 30, 0xCCF3E6C8, Paint.Align.RIGHT);
                java.text.SimpleDateFormat hmF = new java.text.SimpleDateFormat("HH:mm", Locale.US);
                String title = (rv || pxOn()) && slot != null ? slot.it.title : cur.title;
                String sub = pxOn() && slot != null ? cur.title + "  ·  " + (slot.it.sub.isEmpty() ? "" : slot.it.sub + "  ·  ") + hmF.format(new java.util.Date(slot.start)) + "–" + hmF.format(new java.util.Date(slot.end))
                        : rv && slot != null ? cur.title + "  ·  " + hmF.format(new java.util.Date(slot.start)) + "–" + hmF.format(new java.util.Date(slot.end)) : cur.sub;
                if (live) { Epg.Prog pn = Epg.now(cur, System.currentTimeMillis()); if (pn != null) sub = "NU " + hmF.format(new java.util.Date(pn.start)) + "–" + hmF.format(new java.util.Date(pn.end)) + " · " + pn.title; }
                text(c, title, 80, 930, serif, 56, 0xFFF3E6C8, Paint.Align.LEFT);
                text(c, sub, 82, 975, cond, 28, 0xFFB9BFC9, Paint.Align.LEFT);
                if ((rv || pxOn()) && slot != null) {
                    long tn = System.currentTimeMillis();
                    rf.set(80, 1010, w - 80, 1020); p.setColor(0x55FFFFFF); c.drawRoundRect(rf, 5, 5, p);
                    rf.set(80, 1010, 80 + (w - 160) * Math.min(1f, (tn - slot.start) / (float) (slot.end - slot.start)), 1020); p.setColor(0xFFE5483B); c.drawRoundRect(rf, 5, 5, p);
                    text(c, "[▲ ▼] SKIFT KANAL  ·  [MENU] BILLEDE & UNDERTEKSTER", w - 80, 990, cond, 22, 0xFF8C94A3, Paint.Align.RIGHT);
                }
                if (!live && prepared) {
                    long pos = vv.getCurrentPosition(), dur = vv.getDuration();
                    if (dur > 0) {
                        rf.set(80, 1010, w - 80, 1020); p.setColor(0x55FFFFFF); c.drawRoundRect(rf, 5, 5, p);
                        rf.set(80, 1010, 80 + (w - 160) * Math.min(1f, pos / (float) dur), 1020); p.setColor(0xFFE8B04A); c.drawRoundRect(rf, 5, 5, p);
                        text(c, RetroView.time(pos) + " / " + RetroView.time(dur), w - 80, 990, condB, 26, 0xFFE6E0D2, Paint.Align.RIGHT);
                    }
                    text(c, "[◀ ▶] SPOL  ·  [OK] PAUSE  ·  [MENU] BILLEDE & UNDERTEKSTER", w - 80, 960, cond, 22, 0xFF8C94A3, Paint.Align.RIGHT);
                } else if (live) {
                    text(c, "[▲ ▼] SKIFT KANAL  ·  [MENU] BILLEDFORMAT  ·  " + (idx + 1) + "/" + list.size(), w - 80, 1010, cond, 24, 0xFFB9BFC9, Paint.Align.RIGHT);
                }
                if (!paused) anim = true;
            }
            if (paused && !error) text(c, "❚❚  PAUSE", w / 2, 560, serif, 80, 0xEEF3E6C8, Paint.Align.CENTER);
            if (menu) {
                rf.set(w - 700, 260, w - 80, 640);
                p.setColor(0xF0101826); c.drawRoundRect(rf, 22, 22, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0x88E8B04A); c.drawRoundRect(rf, 22, 22, p); p.setStyle(Paint.Style.FILL);
                text(c, "INDSTILLINGER", w - 660, 320, condB, 30, 0xFFF3E6C8, Paint.Align.LEFT);
                String[] lab = {"Billede", "Undertekster", "Sov-timer"};
                String[] val = {mode43 ? "4:3 CRT" : "16:9", subSrc.isEmpty() ? "Ingen tilgængelige" : subSel < 0 ? "Fra" : subSrc.get(subSel)[0], Alerts.sleepLabel()};
                for (int i = 0; i < 3; i++) {
                    float yy = 390 + i * 80;
                    rf.set(w - 670, yy - 42, w - 110, yy + 22);
                    p.setColor(i == menuRow ? 0xFFE8B04A : 0xFF18212F); c.drawRoundRect(rf, 12, 12, p);
                    int tc = i == menuRow ? 0xFF15100A : 0xFFE6E0D2;
                    text(c, lab[i], w - 645, yy, condB, 28, tc, Paint.Align.LEFT);
                    text(c, "◀  " + val[i] + "  ▶", w - 135, yy, cond, 28, tc, Paint.Align.RIGHT);
                }
                text(c, "[▲ ▼] VÆLG  ·  [◀ ▶] SKIFT  ·  [OK] LUK", w - 390, 620, cond, 20, 0xFF8C94A3, Paint.Align.CENTER);
            }
            if (!digitBuf.isEmpty()) {
                text(c, digitBuf + (digitBuf.length() < 3 ? "–" : ""), w - 90, 200, condB, 110, 0xFF4CE07A, Paint.Align.RIGHT);
                anim = true;
            } else if ((live || rv || pxOn()) && now - zapAt < 3000 && !error) {
                text(c, rv ? "RV" + cur.num : String.format(Locale.US, "%02d", cur.num), w - 90, 200, condB, 110, 0xFF4CE07A, Paint.Align.RIGHT);
                anim = true;
            }
            if (flashText != null && now - flashAt < 2200) {
                tp.setTypeface(condB); tp.setTextSize(30);
                float fw = tp.measureText(flashText) + 60;
                rf.set(w / 2 - fw / 2, 150, w / 2 + fw / 2, 210);
                p.setColor(0xE0101826); c.drawRoundRect(rf, 30, 30, p);
                text(c, flashText, w / 2, 191, condB, 30, 0xFFF3E6C8, Paint.Align.CENTER);
                anim = true;
            }
            if (shutAt > 0) drawOff(c, w, now);
            c.restore();
            if (shutAt > 0) { postInvalidateOnAnimation(); return; }
            if (anim) postInvalidateDelayed(error || now < staticUntil ? 66 : 120);
        }

        /** RetroVision station ident between programmes. */
        void drawIdent(Canvas c, float w, long now) {
            p.setShader(null); p.setColor(0xFF06090F); c.drawRect(0, 0, w, 1080, p);
            int[] bars = {0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0};
            float t = (now % 4000) / 4000f, bw = 70;
            for (int i = 0; i < 7; i++) {
                float a = (float) (0.55 + 0.45 * Math.sin((t + i / 7f) * Math.PI * 2));
                p.setColor(bars[i]); p.setAlpha((int) (255 * a));
                c.drawRect(w / 2 - 245 + i * bw, 250, w / 2 - 245 + (i + 1) * bw - 6, 420, p);
            }
            p.setAlpha(255);
            text(c, "RETROVISION", w / 2, 560, serif, 120, 0xFFF3E6C8, Paint.Align.CENTER);
            text(c, "D A N M A R K", w / 2, 625, condB, 40, 0xFFE8B04A, Paint.Align.CENTER);
            text(c, "RV" + cur.num + " · " + cur.title, w / 2, 720, cond, 32, 0xFFB9BFC9, Paint.Align.CENTER);
            List<Schedule.Slot> nx = Schedule.peek(Schedule.index(cur.id), System.currentTimeMillis() + 15_000, 1);
            if (!nx.isEmpty()) text(c, "Om lidt: " + nx.get(0).it.title, w / 2, 790, serif, 44, 0xFFF3E6C8, Paint.Align.CENTER);
        }

        /** Sleep timer: the picture collapses to a line and a dot, like an old set switching off. */
        void drawOff(Canvas c, float w, long now) {
            float k = Math.min(1f, (now - shutAt) / 900f);
            p.setShader(null); p.setColor(0xFF000000);
            float half = 540 * Math.min(1f, k / 0.5f);
            c.drawRect(0, 0, w, half, p); c.drawRect(0, 1080 - half, w, 1080, p);
            if (k > 0.5f) { float lw = w * (1 - (k - 0.5f) / 0.5f); c.drawRect(0, 537, w / 2 - lw / 2, 543, p); c.drawRect(w / 2 + lw / 2, 537, w, 543, p); }
        }

        void drawTestCard(Canvas c, float W, float H) {
            int[] bars = {0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0};
            int[] low = {0xFF0000C0, 0xFF131313, 0xFFC000C0, 0xFF131313, 0xFF00C0C0, 0xFF131313, 0xFFC0C0C0};
            float bw = W / 7f;
            for (int i = 0; i < 7; i++) {
                p.setColor(bars[i]); c.drawRect(i * bw, 0, (i + 1) * bw + 1, H * 0.67f, p);
                p.setColor(low[i]); c.drawRect(i * bw, H * 0.67f, (i + 1) * bw + 1, H * 0.75f, p);
            }
            p.setColor(0xFF0B0B10); c.drawRect(0, H * 0.75f, W, H, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * H / 1080f); p.setColor(0xCCFFFFFF);
            c.drawCircle(W / 2, H * 0.36f, H * 0.28f, p);
            p.setStyle(Paint.Style.FILL);
        }
    }
}
