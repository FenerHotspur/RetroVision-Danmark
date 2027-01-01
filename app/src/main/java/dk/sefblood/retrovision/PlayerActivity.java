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
import android.widget.Toast;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.VideoView;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;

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
    // 1.6 endless TV
    boolean inf, ytOn, trans, infPaused, zapping;
    boolean vidOk, watch;            // picture check: sound without picture means the TV cannot decode the video
    long watchT0, watchP0 = -1;
    Endless.Seg seg, nextSeg;
    long segStart, segEnd, lowerAt, transAt;
    // 2.3: the viewer rules the automatic changes — hold (no auto change), previous programme, pause stops the clock
    boolean hold;
    long pausedAt;
    final java.util.ArrayDeque<Endless.Seg> backSegs = new java.util.ArrayDeque<>();
    boolean goingBack;
    int fails;
    int liveRetry; long bufAt;                                          // 2.0: live reconnect (3 tries, 2/4/8 s) and stall watchdog
    WebView yt;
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

    static long startedAt, handId; static List<Item> handList;
    public static void start(Activity a, List<Item> l, int idx) {
        long now = SystemClock.uptimeMillis();
        if (now - startedAt < 700) return;                                  // 2.4: a double press opened two players on top of each other
        startedAt = now;
        // 2.5: a playlist with thousands of channels did not fit in an intent (Android stops at about 1 MB and the app crashed).
        // The whole list is handed over in memory; the intent carries the nearest 60, in case Android restarts the player alone.
        handList = new ArrayList<>(l); handId = now;
        int[] w = Play.window(l.size(), idx, 60);
        JSONArray arr = new JSONArray();
        for (Item x : l.subList(w[0], w[1])) arr.put(x.toJson());
        Intent i = new Intent(a, PlayerActivity.class);
        i.putExtra("items", arr.toString());
        i.putExtra("index", idx - w[0]);
        i.putExtra("hand", now); i.putExtra("at", idx);
        a.startActivity(i);
    }
    final Handler h = new Handler(Looper.getMainLooper());

    // ------------------------------------------------------------------ 2.5: films and episodes keep their place
    /** Last known place in a film, twice a second. Everything that opens the source again (dropped line, HOME and back, other format) starts here. */
    long lastPos, lastDur, dropAt = -1, goodAt;
    boolean played, away, keepPaused;      // played: a picture has been on screen; away: HOME was pressed, the decoder is given back
    int vodTry;
    long want = -1, wantAt; int wantN;     // the place asked for, until it is seen to be right
    void jump(long to) { want = to; wantAt = SystemClock.uptimeMillis(); wantN = 0; lastPos = to; vv.seekTo((int) to); }
    String curUrl = "";
    Session ses;
    Plex.Extra xtra;
    /** Timeline: where it will land (-1 = not moving). The film is only asked to jump once, when the viewer lets go. */
    long scrubTo = -1; int scrubDir; long scrubSeen;
    long nextAt; boolean nextOff;          // the next-episode card
    static final long NEXT_MS = 12_000;
    long lastKey = SystemClock.uptimeMillis();
    String subNow = "";
    final List<Integer> auIdx = new ArrayList<>(); final List<String> auName = new ArrayList<>(), auLang = new ArrayList<>(); int auSel = -1;

    boolean vod() { return cur != null && !live && !rv && !px && !inf; }
    boolean autoNext() { return Store.flag("autonext", true); }
    boolean nextReady() { return vod() && xtra != null && xtra.next != null && autoNext() && !nextOff; }
    boolean introNow() { return vod() && prepared && xtra != null && scrubTo < 0 && Play.inIntro(lastPos, xtra.introA, xtra.introB); }
    /** Three hours without a key: nobody may be watching, so the card waits for OK instead of starting more by itself. */
    boolean asleep() { return SystemClock.uptimeMillis() - lastKey > 3 * 3_600_000L; }

    void sess() {
        if (ses == null || cur == null) return;
        boolean slotted = (rv || px) && slot != null;
        ses.state(slotted ? slot.it.title : inf && seg != null ? seg.it.title : cur.title, slotted || inf ? cur.title : cur.sub, vod() ? lastPos : -1, lastDur, prepared && !paused, !prepared && !osd.error, vod() && lastDur > 0);
    }

    /** A film that stops in the middle (server busy, Wi-Fi gone for a moment): open it again at the same place, three times, before giving up. */
    boolean vodDrop(String why) {
        if (!vod() || !played || vodTry >= 3) return false;
        vodTry++;
        final int n = vodTry; final long tk = token, wait = Play.wait(n);
        Remote.log("film: " + why + " · åbner igen ved " + lastPos / 1000 + " s · forsøg " + n + "/3 om " + wait / 1000 + " s");
        prepared = false; loadStarted = 0; bufAt = 0; startAt = lastPos; want = -1;
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        osd.flash("Forbindelsen røg · fortsætter om lidt (" + n + "/3)");
        osd.buffering = true; osd.invalidate(); sess();
        if (n == 2 && "plex".equals(cur.kind)) Net.PLAY.execute(Plex::relocate);
        h.postDelayed(() -> { if (tk == token && !away && !isFinishing()) open(curUrl.contains("/library/parts/") ? Plex.playUrl(cur) : curUrl); }, wait);
        return true;
    }

    void scrub(int dir, int rep) {
        long dur = vv.getDuration();
        if (live || rv || !prepared || dur <= 0) { osd.show(); return; }
        if (scrubTo < 0) scrubTo = vv.getCurrentPosition();
        scrubDir = dir; scrubTo = Play.scrub(scrubTo, dur, dir, rep); scrubSeen = SystemClock.uptimeMillis();
        h.removeCallbacks(land); h.postDelayed(land, 1200);
        osd.show();
    }
    final Runnable land = this::landNow;
    void landNow() {
        h.removeCallbacks(land);
        if (scrubTo < 0) return;
        long to = scrubTo; scrubTo = -1;
        if (!prepared) return;
        Remote.log("spol til " + to / 1000 + " s");
        jump(to); watchP0 = -1;
        nextAt = 0; nextOff = false;
        osd.show(); sess();
    }

    /** Next episode: this one is done (also for Plex), the next one starts from its own place. */
    void playNext(boolean saved) {
        Item n = xtra == null ? null : xtra.next;
        if (n == null) { finish(); return; }
        if (!saved) save(true);
        flush();
        Remote.log("næste afsnit: " + n.title + " · " + n.sub);
        n.vhs = false;
        list.clear(); list.add(n); idx = 0;
        start();
    }

    void audioTracks(MediaPlayer mp) {
        auIdx.clear(); auName.clear(); auLang.clear(); auSel = -1;
        try {
            MediaPlayer.TrackInfo[] ti = mp.getTrackInfo();
            for (int i = 0; i < ti.length; i++) if (ti[i].getTrackType() == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) {
                String l = ti[i].getLanguage(); auIdx.add(i); auLang.add(l == null ? "und" : l);
                String nm = l == null || l.isEmpty() || "und".equals(l) ? "" : new Locale(l).getDisplayLanguage(new Locale("da"));
                auName.add(nm.isEmpty() ? "Spor " + auIdx.size() : nm.substring(0, 1).toUpperCase(Locale.ROOT) + nm.substring(1));
            }
            if (auIdx.size() < 2) return;
            auSel = Math.max(0, auIdx.indexOf(mp.getSelectedTrack(MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO)));
            int want = auLang.indexOf(Store.s("audlang", ""));
            if (want >= 0 && want != auSel) pickAudio(want, false);
        } catch (Exception ignored) { }
    }
    void pickAudio(int i, boolean byHand) {
        try { mpRef.selectTrack(auIdx.get(i)); auSel = i; Remote.log("lyd: spor " + (i + 1) + "/" + auIdx.size() + " " + auLang.get(i)); if (byHand && !"und".equals(auLang.get(i))) Store.put("audlang", auLang.get(i)); }
        catch (Exception e) { if (byHand) osd.flash("Lydsporet kan ikke skiftes her"); }
    }

    /** Rows in the player's menu; only what this programme has. 0 picture · 1 subtitles · 2 their size · 3 their timing · 4 sound · 5 next episode · 6 sleep timer */
    List<Integer> menuRows() {
        List<Integer> l = new ArrayList<>(java.util.Arrays.asList(0, 1));
        if (subSel >= 0) { l.add(2); l.add(3); }
        if (auIdx.size() > 1) l.add(4);
        if (vod() && "episode".equals(cur.plexType)) l.add(5);
        l.add(6);
        return l;
    }
    long subShift;
    static final int[] SUB_PX = {36, 44, 56, 70}; static final String[] SUB_N = {"Lille", "Normal", "Stor", "Ekstra stor"};
    static int subSize() { return Math.max(0, Math.min(3, Store.i("subsz", 1))); }

    @Override protected void onCreate(Bundle b) {
        Stats.hook();
        super.onCreate(b);
        Store.init(this);
        Stats.guardLooper();
        Stats.onMediaRace = raceHook;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        try {
            boolean dv = false;
            android.view.Display d = getWindowManager().getDefaultDisplay();
            if (android.os.Build.VERSION.SDK_INT >= 24 && d.getHdrCapabilities() != null)
                for (int t : d.getHdrCapabilities().getSupportedHdrTypes()) dv |= t == android.view.Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION;
            Plex.dolbyVisionOk = dv;
        } catch (Exception ignored) { }
        try {
            if (b == null && handList != null && handId == getIntent().getLongExtra("hand", -1)) { for (Item x : handList) list.add(x); getIntent().putExtra("index", getIntent().getIntExtra("at", 0)); }
            else { JSONArray a = new JSONArray(getIntent().getStringExtra("items")); for (int i = 0; i < a.length(); i++) list.add(Item.fromJson(a.getJSONObject(i))); }
            handList = null;
        } catch (Exception e) { finish(); return; }
        if (list.isEmpty()) { finish(); return; }
        idx = Math.max(0, Math.min(list.size() - 1, getIntent().getIntExtra("index", 0)));
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        vv = new VideoView(this);
        ag = new AudioGuard(this);                                       // 2.1: one owner for audio focus
        ag.webOwns = () -> ytOn;
        if (android.os.Build.VERSION.SDK_INT >= 26) vv.setAudioFocusRequest(android.media.AudioManager.AUDIOFOCUS_NONE);
        root.addView(vv, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        osd = new Osd(this);
        ses = new Session(this, new Session.Player() {
            @Override public void play(boolean on) { if (prepared && paused == on && !(inf && seg != null && seg.yt)) togglePause(); }
            @Override public void to(long ms) { if (ms < 0) scrub(ms == -1 ? -1 : 1, 0); else if (prepared && vod()) { scrubTo = ms; landNow(); } }
            @Override public void step(int d) { if (vod()) { if (d > 0 && xtra != null && xtra.next != null) playNext(false); } else zap(d); }
            @Override public void close() { finish(); }
        });
        root.addView(osd, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        vv.setOnPreparedListener(mp -> {
            mpRef = mp;
            int na = 0; String am = "";
            try { for (MediaPlayer.TrackInfo ti : mp.getTrackInfo()) if (ti.getTrackType() == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) { na++; if (am.isEmpty() && ti.getFormat() != null) am = String.valueOf(ti.getFormat().getString(android.media.MediaFormat.KEY_MIME)); } } catch (Exception ignored) { }
            Remote.log("prepared video=" + mp.getVideoWidth() + "x" + mp.getVideoHeight() + " dur=" + mp.getDuration() / 1000 + "s · " + (SystemClock.uptimeMillis() - loadStarted) + " ms · lydspor " + na + (am.isEmpty() ? "" : " " + am));
            if (na == 0 && !inf && !tcOpen && !live) Remote.log("lyd: INGEN lydspor i kilden");   // HLS (Plex transcode, live) lists its tracks late: 0 there means nothing
            prepared = true;
            osd.loading = false; osd.buffering = false; osd.readyAt = SystemClock.uptimeMillis();
            audioTracks(mp);
            if (adMode) { vv.start(); paused = false; osd.invalidate(); return; }
            if (inf) {
                if (seg == null || seg.yt) return;
                int dur = vv.getDuration();
                long at = seg.seek - tcAt;
                if (dur > 0 && at > dur - 30_000) at = (long) (dur * 0.3);
                if (at > 3000) vv.seekTo((int) at);
                vv.start(); paused = false;
                if (segEnd == 0) segStarted(seg.len); else { prepared = true; osd.loading = false; osd.buffering = false; }
                return;
            }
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
            } else if (startAt > 0) { jump(startAt); osd.flash("Fortsætter fra " + RetroView.time(startAt)); Remote.log("fortsætter fra " + startAt / 1000 + " s"); }
            lastDur = vod() ? Math.max(0, vv.getDuration()) : 0;
            if (keepPaused && vod()) { keepPaused = false; paused = true; pausedAt = System.currentTimeMillis(); }
            else { vv.start(); paused = false; }
            if (vod() && "plex".equals(cur.kind)) tell("playing", startAt);
            osd.show(); sess();
        });
        vv.setOnErrorListener((mp, what, extra) -> {
            if (adMode) { adMode = false; try { vv.stopPlayback(); } catch (Exception ignored) { } prepared = false; osd.invalidate(); return true; }
            if (inf) {
                if (seg != null && "plex".equals(seg.src) && !triedTranscode) { triedTranscode = true; tcAt = 0; open(Plex.transcodeUrl(seg.it, true)); return true; }
                if (seg != null && "plex".equals(seg.src)) {                 // rest it only if the server itself is fine (an outage is not the title's fault)
                    final Item bad = seg.it;
                    Net.PLAY.execute(() -> { try { if (!Plex.sections().isEmpty()) Brain.markFailed(bad, "kan ikke afspilles", false); } catch (Exception e) { Brain.log("Plex svarer ikke · intet sat på pause"); } });
                }
                skipSeg();
                return true;
            }
            if (px && slot != null && !triedTranscode) {
                triedTranscode = true; osd.flash("Skifter til Plex-omkodning…");
                tcAt = 0;                                                       // 2.1: no offset; onPrepared seeks (see Plex.transcodeUrl)
                open(Plex.transcodeUrl(slot.it, true));
                return true;
            }
            if (vodDrop("fejl " + what + "/" + extra)) return true;            // it was playing: the line, not the format
            if ("plex".equals(cur.kind) && !triedTranscode) { triedTranscode = true; startAt = Math.max(startAt, lastPos); osd.flash("Skifter til Plex-omkodning…"); open(Plex.transcodeUrl(cur, true)); return true; }
            if (live && reconnect("fejl " + what + "/" + extra)) return true;
            fail("Kilden kunne ikke afspilles (" + what + "/" + extra + ")");
            return true;
        });
        vv.setOnInfoListener((mp, what, extra) -> {
            if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) { Health.ok(live ? Health.LIVE : Health.PLAY); vidOk = true; played = true; Remote.log("picture ok " + mp.getVideoWidth() + "x" + mp.getVideoHeight() + " · " + (SystemClock.uptimeMillis() - loadStarted) + " ms"); if (liveRetry > 0) Remote.log("live genforbundet efter " + liveRetry + " forsøg"); liveRetry = 0; }
            if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) { osd.buffering = true; bufAt = SystemClock.uptimeMillis(); }
            else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END || what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) { osd.buffering = false; bufAt = 0; }
            osd.invalidate();
            return false;
        });
        vv.setOnCompletionListener(mp -> {
            if (rv && adMode) { adMode = false; prepared = false; nextBreakItem(); return; }
            if (inf) { transition(); return; }
            if (rv) { interlude(); return; }
            if (px) { osd.zap(); Sfx.noise(260); tunePx(); return; }
            if (live) { if (!reconnect("strømmen stoppede")) fail("Udsendelsen stoppede"); return; }
            if (Play.early(lastPos, lastDur) && Math.abs(lastPos - dropAt) > 5_000) { dropAt = lastPos; if (vodDrop("sluttede for tidligt")) return; }
            save(true);
            if (nextReady() && !asleep()) playNext(true); else finish();
        });
        start();
    }

    void loop() {
        h.removeCallbacks(tick); h.postDelayed(tick, cues != null ? 250 : 500);
    }
    final Runnable tick = this::beat;
    void beat() {
        {
            if (inf && !infPaused && !trans && !prepared && !osd.error && loadStarted > 0 && SystemClock.uptimeMillis() - loadStarted > (seg != null && "live".equals(seg.src) ? 9_000 : tcOpen ? 40_000 : 20_000)) { Remote.log("start tog for lang tid" + (tcOpen ? " (omkodning)" : "") + " · springer over"); loadStarted = 0; skipSeg(); }
            else if (!inf && !prepared && !osd.error && !offAir && !interlude && loadStarted > 0 && SystemClock.uptimeMillis() - loadStarted > 25_000) { if (!reconnect("tidsudløb") && !vodDrop("tidsudløb")) fail("Ingen forbindelse til kilden (tidsudløb)"); }
            if (inf && prepared && !trans && !hold && !paused && segEnd > 0 && System.currentTimeMillis() >= segEnd) transition();
            if (live && prepared && !paused && bufAt > 0 && SystemClock.uptimeMillis() - bufAt > 15_000) { bufAt = 0; reconnect("buffer hang i 15 s"); }
            if (vod() && prepared && !paused && bufAt > 0 && SystemClock.uptimeMillis() - bufAt > (tcOpen ? 60_000 : 30_000)) { bufAt = 0; vodDrop("buffer hang"); }
            if (vod() && prepared) follow();
            if (watch && prepared && !vidOk && !paused) {
                int pos = vv.getCurrentPosition();
                long tnow = SystemClock.uptimeMillis();
                if (watchP0 < 0 || pos < watchP0 || pos - watchP0 > (tnow - watchT0) + 4000) { watchP0 = pos; watchT0 = tnow; }   // start, or a seek
                else if (tnow - watchT0 > 3500 && pos - watchP0 > 2500) videoFallback();
                else if (tnow - watchT0 > 2500 && pos - watchP0 > 1500 && vv.getWidth() > 0 && watchSizeZero()) videoFallback();
            }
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
            // Android's screen saver may take over when nothing is playing; before, a paused film or an error screen kept the TV lit for ever
            boolean lit = !osd.error && !offAir && !(paused && System.currentTimeMillis() - pausedAt > 5 * 60_000L);
            if (lit != isLit) { isLit = lit; if (lit) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
            // 2.5: nothing on the overlay changes while a film just plays, so it isn't drawn (it was, twice a second, all film long)
            String st = prepared && cues != null ? Subs.at(cues, vv.getCurrentPosition() - subShift) : null;
            if (!vod() || !prepared || osd.busy() || !java.util.Objects.equals(st, subNow)) { subNow = st; osd.invalidate(); }
            loop();
        }
    }
    boolean isLit = true;

    /** Twice a second while a film plays: remember the place, show the next-episode card and the skip button at the right time. */
    void follow() {
        int pos = vv.getCurrentPosition();
        if (want >= 0 && !paused && !osd.buffering) {
            long since = SystemClock.uptimeMillis() - wantAt;
            if (since > 1500 && Play.astray(pos, want, since)) {
                if (wantN++ < 3) { Remote.log("spring til " + want / 1000 + " s blev ikke udført (står ved " + pos / 1000 + " s) · prøver igen"); wantAt = SystemClock.uptimeMillis(); vv.seekTo((int) want); }
                else want = -1;
            } else if (since > 6000) want = -1;
            if (want >= 0) return;                                         // don't store a place that isn't ours
        }
        if (pos > 0 && scrubTo < 0) { if (Math.abs(pos - lastPos) < 5_000 && vodTry > 0) { if (goodAt == 0) goodAt = SystemClock.uptimeMillis(); if (SystemClock.uptimeMillis() - goodAt > 60_000) { vodTry = 0; goodAt = 0; } } lastPos = pos; }
        boolean in = introNow();
        if (in != osd.intro) { osd.intro = in; osd.invalidate(); }
        if (nextReady() && !paused && nextAt == 0 && Play.nextCard(lastPos, lastDur, xtra.credits)) { nextAt = SystemClock.uptimeMillis(); Remote.log("næste afsnit-kort vist ved " + lastPos / 1000 + " s"); osd.invalidate(); }
        if (nextAt > 0 && paused) nextAt += 500;                            // the countdown waits while the film does
        if (nextAt > 0 && nextReady() && !asleep() && SystemClock.uptimeMillis() - nextAt > NEXT_MS) playNext(false);
    }

    void start() {
        cur = list.get(idx);
        live = "live".equals(cur.kind);
        rv = "rvch".equals(cur.kind);
        px = "pxch".equals(cur.kind);
        tcAt = 0;
        boolean wasInf = inf;
        inf = "inf".equals(cur.kind) || "ytch".equals(cur.kind);
        hold = inf && Store.flag("inf_hold", false);           // "bliv her" is remembered until switched back
        if (!inf && wasInf) hideYt();
        trans = false; segEnd = 0; nextSeg = null; fails = 0; liveRetry = 0; bufAt = 0;
        vodTry = 0; played = false; want = -1; lastPos = 0; lastDur = 0; dropAt = -1; goodAt = 0; keepPaused = false; scrubTo = -1; xtra = null; nextAt = 0; nextOff = false; subShift = 0; osd.intro = false;
        h.removeCallbacks(land);
        prepared = false; triedTranscode = false; paused = false; offAir = false; interlude = false; slot = null;
        Sfx.toneOff();
        subSrc.clear(); subSel = -1; cues = null;
        osd.reset();
        token++;
        startAt = 0;
        if (live || rv || px || inf) { osd.zap(); Sfx.noise(320); }
        if (live) Store.pushLive(cur);
        loadStarted = SystemClock.uptimeMillis();
        if (rv) { tuneRv(); return; }
        if (px) { tunePx(); return; }
        if (inf) { nextInf(); return; }
        startAt = Store.resumeOn() ? Store.resumePos(cur) : 0;
        if (startAt == 0 && "plex".equals(cur.kind) && Store.resumeOn()) startAt = cur.offset;
        final long tk = token;
        if ("arch".equals(cur.kind)) {
            Net.PLAY.execute(() -> {
                try {
                    Archive.Res r = Archive.resolve(cur.id);
                    h.post(() -> { if (tk != token) return; subSrc.addAll(r.subs); autoSub(); open(r.url); });
                } catch (Exception e) {
                    h.post(() -> { if (tk == token) fail(e.getMessage() == null ? "Ingen afspilbar fil" : e.getMessage()); });
                }
            });
        } else if ("plex".equals(cur.kind)) {
            if (Plex.needsVideoTranscode(cur)) { triedTranscode = true; open(Plex.transcodeUrl(cur, true)); }
            else if (Plex.needsAudioTranscode(cur)) { triedTranscode = true; Remote.log("lyd: Plex-lyd " + cur.ac + " omkodes til AAC"); open(Plex.audioTranscodeUrl(cur)); }
            else open(Plex.playUrl(cur));
            final Item me = cur;
            Net.PLAY.execute(() -> {
                try { Plex.Extra x = Plex.extra(me); h.post(() -> { if (tk == token) { xtra = x; Remote.log("plex: intro " + x.introA / 1000 + "–" + x.introB / 1000 + " s · rulletekster " + x.credits / 1000 + " s · næste " + (x.next == null ? "–" : x.next.sub)); } }); } catch (Exception e) { Remote.log("plex: ingen ekstra oplysninger · " + e.getMessage()); }
            });
            Net.PLAY.execute(() -> {
                try { List<String[]> l = Plex.subtitles(me.id); h.post(() -> { if (tk == token) { subSrc.addAll(l); autoSub(); } }); } catch (Exception ignored) { }
            });
        } else {
            open(cur.url);
        }
        if (cur.tvg.startsWith("imdb:")) {                                  // 1.19: subtitles from the installed addons (OpenSubtitles v3 …)
            final String[] ip = cur.tvg.split(":");
            if (ip.length == 3) Net.PLAY.execute(() -> {
                List<String[]> l = Addons.subtitles(ip[1], ip[2]);
                Remote.log("undertekster fra addons: " + l.size() + (l.isEmpty() ? "" : " · først: " + l.get(0)[0]));
                h.post(() -> { if (tk == token && !l.isEmpty()) { subSrc.addAll(l); autoSub(); } });
            });
        }
    }

    /** RetroVision channel: find what the schedule says is on now and join it mid-programme. */
    void tuneRv() {
        final long tk = token;
        offAir = false; interlude = false;
        osd.loading = true;
        Net.PLAY.execute(() -> {
            try {
                int ch = Schedule.index(cur.id);
                Schedule.Slot s = Schedule.at(ch, System.currentTimeMillis());
                if (s == null) { h.post(() -> { if (tk == token) closedown(); }); return; }
                final String url;
                final List<String[]> subs = new ArrayList<>();
                if ("arch".equals(s.it.kind)) { Archive.Res r = Archive.resolve(s.it.id); url = r.url; subs.addAll(r.subs); }
                else if ("plex".equals(s.it.kind)) url = Plex.needsAudioTranscode(s.it) ? Plex.audioTranscodeUrl(s.it) : Plex.playUrl(s.it);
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
        Net.PLAY.execute(() -> {
            try {
                Schedule.Slot s = PlexTV.at(cur.id, System.currentTimeMillis());
                if (s == null) throw new Exception("Kanalen har intet program lige nu");
                h.post(() -> {
                    if (tk != token) return;
                    slot = s;
                    subSrc.clear(); subSel = -1; cues = null;
                    if (Plex.needsVideoTranscode(s.it)) { triedTranscode = true; tcAt = 0; open(Plex.transcodeUrl(s.it, true)); }
                    else if (Plex.needsAudioTranscode(s.it)) { triedTranscode = true; tcAt = 0; Remote.log("lyd: Plex-lyd " + s.it.ac + " omkodes til AAC"); open(Plex.audioTranscodeUrl(s.it)); }
                    else open(Plex.playUrl(s.it));
                });
            } catch (Exception e) {
                h.post(() -> { if (tk == token) fail(e.getMessage() == null ? "Kanalen kunne ikke stilles ind" : e.getMessage()); });
            }
        });
    }

    // ------------------------------------------------------------------ endless TV
    String infMode() { return "ytch".equals(cur.kind) ? cur.id : "all"; }

    /** Fetch (or take the pre-picked) next segment and play it. */
    void nextInf() {
        final long tk = ++token;
        prepared = false; triedTranscode = false; tcAt = 0; segEnd = 0;
        osd.loading = true;
        final Endless.Seg ready = nextSeg;
        nextSeg = null;
        Net.PLAY.execute(() -> {
            try {
                Endless.Seg s = ready != null ? ready : Endless.next(this, infMode());
                h.post(() -> { if (tk == token && !isFinishing()) playSeg(s); });
            } catch (Exception e) {
                h.post(() -> { if (tk == token) fail(e.getMessage() == null ? "Intet at sende" : e.getMessage()); });
            }
        });
    }

    void playSeg(Endless.Seg s) {
        if (seg != null && seg != s) {                       // remember where we were, for "previous programme"
            backSegs.remove(s); backSegs.push(seg);
            while (backSegs.size() > 10) backSegs.removeLast();
        }
        goingBack = false;
        seg = s;
        Remote.log("segment " + s.src + " · " + s.it.title + " · codec=" + s.it.vc + " · seek=" + s.seek / 1000 + "s");
        subSrc.clear(); subSel = -1; cues = null;
        loadStarted = SystemClock.uptimeMillis();
        if (s.yt) { tcStop(); playYt(s); }
        else {
            hideYt(); vv.setVisibility(View.VISIBLE);
            if (s.url == null && Plex.needsVideoTranscode(s.it)) { triedTranscode = true; tcAt = 0; open(Plex.transcodeUrl(s.it, true)); }
            else if (s.url == null && Plex.needsAudioTranscode(s.it)) { triedTranscode = true; tcAt = 0; Remote.log("lyd: Plex-lyd " + s.it.ac + " omkodes til AAC"); open(Plex.audioTranscodeUrl(s.it)); }
            else open(s.url != null ? s.url : Plex.playUrl(s.it));
        }
        final long tk = token;
        Net.PLAY.execute(() -> {                         // pick the next one now, so the change is instant
            try { Endless.Seg n = Endless.next(this, infMode()); h.post(() -> { if (tk == token) nextSeg = n; }); } catch (Exception ignored) { }
        });
    }

    void segStarted(long len) {
        if (seg != null) Brain.markOk(seg.it);
        prepared = true; osd.loading = false; osd.buffering = false; osd.error = false;
        fails = 0; zapping = false;
        segStart = System.currentTimeMillis();
        segEnd = segStart + len;
        lowerAt = SystemClock.uptimeMillis();
        osd.shownAt = 0;
        osd.invalidate();
    }

    /** Tell the brain how long the current segment was watched. */
    void endSeg() {
        if (seg != null && prepared && segStart > 0) {
            long w = System.currentTimeMillis() - segStart;
            Brain.watched(seg.it, w);
            if (!seg.yt && seg.url == null) { seg.seek += w; seg.len = Math.max(120_000, seg.len - w); }   // "forrige" resumes where it was left
        }
        segStart = 0;
    }

    /** Between segments: a burst of static and the station ident, then straight on. */
    void transition() {
        if (trans) return;
        endSeg();
        trans = true; prepared = false; segEnd = 0;
        token++;
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        if (ytOn && yt != null) yt.evaluateJavascript("try{P.stopVideo()}catch(e){}", null);
        transAt = SystemClock.uptimeMillis();
        osd.zap(); Sfx.noise(300);
        osd.invalidate();
        final long tk = token;
        h.postDelayed(() -> { if (tk == token && !isFinishing()) { trans = false; nextInf(); } }, 1900);
    }

    /** Channel button on 499: like turning the dial — static, then something completely different. */
    void zapInf() {
        endSeg();
        token++;
        trans = false; prepared = false; segEnd = 0; zapping = true;
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        if (ytOn && yt != null) yt.evaluateJavascript("try{P.stopVideo()}catch(e){}", null);
        osd.zap(); Sfx.noise(320);
        osd.invalidate();
        nextInf();
    }

    void skipSeg() {
        if (++fails > 6) { fail("Flere titler i træk kunne ikke afspilles · OK: prøv igen"); fails = 0; return; }
        transition();
    }

    void playYt(Endless.Seg s) {
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        if (yt == null) {
            yt = new WebView(this);
            WebSettings ws = yt.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setMediaPlaybackRequiresUserGesture(false);
            yt.setBackgroundColor(Color.BLACK);
            yt.setFocusable(false);
            yt.setFocusableInTouchMode(false);
            yt.addJavascriptInterface(new YtBridge(), "RV");
            root.addView(yt, 1, new FrameLayout.LayoutParams(-1, -1));
        }
        ytOn = true;
        yt.setVisibility(View.VISIBLE);
        String html = "<!doctype html><html><head><meta name=viewport content='width=device-width,initial-scale=1'><style>html,body{margin:0;height:100%;background:#000;overflow:hidden}#p{position:absolute;left:0;top:0;width:100%;height:100%}</style></head><body><div id=p></div><script>"
                + "var f=" + s.frac + ",P,go=0;function onYouTubeIframeAPIReady(){P=new YT.Player('p',{videoId:'" + s.it.id.replaceAll("[^A-Za-z0-9_-]", "") + "',width:'100%',height:'100%',"
                + "playerVars:{autoplay:1,controls:0,disablekb:1,fs:0,rel:0,iv_load_policy:3,playsinline:1,cc_load_policy:0,origin:'https://dk.sefblood.retrovision'},"
                + "events:{onReady:function(e){var d=e.target.getDuration();e.target.unMute();e.target.setVolume(100);if(f>0&&d>240)e.target.seekTo(Math.floor(d*f),true);e.target.playVideo();"
                + "setInterval(function(){try{if(P.isMuted()||P.getVolume()<100){P.unMute();P.setVolume(100);RV.muted();}}catch(x){}},3000);},"
                + "onStateChange:function(e){if(e.data==1&&!go){go=1;RV.playing(P.getDuration(),P.getCurrentTime());}if(e.data==0)RV.ended();},"
                + "onError:function(e){RV.error(e.data);}}});}</script><script src='https://www.youtube.com/iframe_api'></script></body></html>";
        yt.loadDataWithBaseURL("https://dk.sefblood.retrovision/", html, "text/html", "utf-8", null);
    }

    void hideYt() {
        if (yt == null || !ytOn) return;
        ytOn = false;
        yt.loadUrl("about:blank");
        yt.setVisibility(View.GONE);
    }

    /** Messages from YouTube's embedded player. */
    class YtBridge {
        @JavascriptInterface public void playing(double dur, double at) {
            h.post(() -> {
                if (!inf || seg == null || !seg.yt || trans) return;
                long left = (long) ((dur - at) * 1000) - 3000;
                segStarted(left > 60_000 ? Math.min(seg.len, left) : Math.max(30_000, left));
            });
        }
        @JavascriptInterface public void muted() { Remote.log("lyd: YouTube-afspilleren var lydløs — slået til igen"); }
        @JavascriptInterface public void ended() { h.post(() -> { if (inf && ytOn && !trans) transition(); }); }
        @JavascriptInterface public void error(int code) { h.post(() -> {
            if (inf && seg != null && (code == 100 || code == 101 || code == 150 || code == 2)) Brain.markFailed(seg.it, "YouTube-fejl " + code, code == 100 || code == 101 || code == 150);   // removed, private or not embeddable
            if (inf && ytOn && !trans) skipSeg();
        }); }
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
        Net.PLAY.execute(() -> {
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
        if (vod() && prepared) checkpoint();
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
        Net.PLAY.execute(() -> {
            try {
                List<Subs.Cue> c = Subs.parse(Net.subtitle(url));
                h.post(() -> { if (subSel == i) { cues = c; osd.flash("Undertekster: " + subSrc.get(i)[0]); } });
            } catch (Exception e) { h.post(() -> osd.flash("Underteksterne kunne ikke hentes")); }
        });
    }

    /** Every half minute: where we are, here and in Plex. A power cut costs 30 seconds now, not the whole film's place. */
    void checkpoint() {
        if (lastDur <= 0 || lastPos <= 20_000 || lastPos > lastDur - 90_000) return;
        Store.setResume(cur, lastPos, lastDur);
        if ("plex".equals(cur.kind)) tell(paused ? "paused" : "playing", lastPos);
    }
    void tell(String state, long pos) { final Item it = cur; final long d = lastDur; if (d > 0) Net.PLAY.execute(() -> Plex.timeline(it, pos, d, state)); }

    void open(String url) {
        curUrl = url;
        Remote.log("open " + (url.contains("/transcode/") ? "PLEX-TRANSCODE" : url.contains("/library/parts/") ? "PLEX-DIRECT" : Redact.text(url).replaceAll("^(.{80}).+", "$1…")));
        if (url.contains("/transcode/")) tcOpen = true; else tcStop();
        prepared = false;
        vidOk = false; watchP0 = -1;
        watch = plexNow() != null && !url.contains("/transcode/");
        loadStarted = SystemClock.uptimeMillis();
        Map<String, String> hd = new HashMap<>();
        hd.put("User-Agent", Net.UA);
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        ag.acquire("afspil");
        vv.setVideoURI(Uri.parse(url), hd);
        vv.requestFocus();
    }

    MediaPlayer mpRef;
    AudioGuard ag;
    /** 2.1: a Plex transcode is running for us; stopped when we leave it (it kept running on the server before). */
    boolean tcOpen;
    final Runnable raceHook = () -> { prepared = false; if (inf) skipSeg(); else if (!vodDrop("VideoView-fejl")) fail("Afspilleren fejlede · prøv igen"); };
    void tcStop() { if (tcOpen) { tcOpen = false; Net.PLAY.execute(Plex::stopTranscode); } }
    boolean watchSizeZero() { try { return mpRef != null && mpRef.getVideoWidth() == 0; } catch (Exception e) { return false; } }

    /** The Plex title that is on screen now (film, channel slot or endless segment), if any. */
    Item plexNow() {
        if (inf) return seg != null && "plex".equals(seg.src) ? seg.it : null;
        if (px) return slot != null ? slot.it : null;
        return "plex".equals(cur.kind) ? cur : null;
    }

    /** Sound but no picture: ask Plex for an H.264 version from the same spot, and remember the format. */
    void videoFallback() {
        Item it = plexNow();
        watch = false;
        if (it == null || triedTranscode) return;
        Store.addBadCodec(it.vc);
        Remote.log("no picture, transcoding: " + it.title + " codec=" + it.vc);
        triedTranscode = true;
        long pos = Math.max(vv.getCurrentPosition(), lastPos);
        // 2.1: Plex's HLS with &offset= starts with ~1 blank segment per skipped second, which MediaPlayer cannot
        // prepare on (measured: Chromecast, offset 971 s, nothing after 20 s). Open from 0 and seek after prepare.
        tcAt = inf && seg != null ? seg.seek - pos : 0;
        startAt = !inf && !px ? pos : 0;
        osd.flash("Billedet omkodes via Plex…");
        open(Plex.transcodeUrl(it, true));
    }

    /** 2.0: a live channel that drops (error, end of stream, long stall) is opened again up to 3 times
     *  with 2/4/8 s pauses before the error screen. Only the same channel; nothing is retried behind the user's back after that. */
    boolean reconnect(String why) {
        if (!live || liveRetry >= 3) return false;
        liveRetry++;
        final int n = liveRetry;
        final long tk = token, wait = 2000L << (n - 1);
        Remote.log("live: " + why + " · genforbinder " + n + "/3 om " + wait / 1000 + " s");
        prepared = false; loadStarted = 0;
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        osd.flash("Genforbinder… (" + n + "/3)");
        osd.buffering = true; osd.invalidate();
        h.postDelayed(() -> { if (tk == token && live && !isFinishing()) open(cur.url); }, wait);
        return true;
    }

    void fail(String why) {
        if (vod() && lastPos > 20_000 && lastDur > 0) Store.setResume(cur, lastPos, lastDur);   // OK tries again from here
        prepared = false; scrubTo = -1;
        Health.bad(live ? Health.LIVE : Health.PLAY, why, false);
        Sfx.toneOff();
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        osd.fail(why); sess();
    }

    void zap(int d) {
        if ("inf".equals(cur.kind)) { zapInf(); return; }
        if (!(live || rv || px || inf) || list.size() < 2) return;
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
        lastKey = SystemClock.uptimeMillis();
        boolean wind = k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT || k == KeyEvent.KEYCODE_MEDIA_REWIND || k == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD;
        if (e.getAction() == KeyEvent.ACTION_UP && wind && scrubTo >= 0) { h.removeCallbacks(land); h.postDelayed(land, 350); return true; }   // let go: jump once
        if (e.getAction() != KeyEvent.ACTION_DOWN) return k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_MENU || super.dispatchKeyEvent(e);
        if (MainActivity.held(e)) return true;
        if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9 && (live || rv || px || inf) && !menu) {
            if (digitBuf.length() < 3) digitBuf += (char) ('0' + k - KeyEvent.KEYCODE_0);
            digitAt = SystemClock.uptimeMillis();
            osd.show();
            return true;
        }
        if (menu) {
            switch (k) {
                case KeyEvent.KEYCODE_DPAD_UP: menuRow = Math.max(0, menuRow - 1); break;
                case KeyEvent.KEYCODE_DPAD_DOWN: menuRow = Math.min(menuRows().size() - 1, menuRow + 1); break;
                case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT:
                    int d = k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1, row = menuRows().get(Math.min(menuRow, menuRows().size() - 1));
                    if (row == 2) Store.putI("subsz", Math.max(0, Math.min(3, subSize() + d)));
                    else if (row == 3) subShift = Math.max(-30_000, Math.min(30_000, subShift + d * 250));
                    else if (row == 4) pickAudio((auSel + d + auIdx.size()) % auIdx.size(), true);
                    else if (row == 5) { Store.setFlag("autonext", !autoNext()); nextAt = 0; }
                    else if (row == 6) { int m = Alerts.cycleSleep(); osd.flash(m == 0 ? "Sov-timer slået fra" : "TV'et slukker om " + m + " min"); }
                    else if (row == 0) { mode43 = !mode43; applyMode(); }
                    else if (!subSrc.isEmpty()) {
                        int n = subSel + (k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                        if (n < -1) n = subSrc.size() - 1;
                        if (n >= subSrc.size()) n = -1;
                        selectSub(n);
                    }
                    break;
                case KeyEvent.KEYCODE_VOLUME_UP: case KeyEvent.KEYCODE_VOLUME_DOWN: case KeyEvent.KEYCODE_VOLUME_MUTE: return super.dispatchKeyEvent(e);
                default: menu = false;
            }
            osd.show();
            return true;
        }
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
        if (scrubTo >= 0) {
            if (k == KeyEvent.KEYCODE_BACK) { h.removeCallbacks(land); scrubTo = -1; osd.show(); return true; }   // changed my mind
            if (ok || k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { landNow(); return true; }
        } else if (nextAt > 0 && nextReady()) {
            if (ok) { playNext(false); return true; }
            if (k == KeyEvent.KEYCODE_BACK) { nextOff = true; nextAt = 0; osd.invalidate(); return true; }
        } else if (ok && !paused && introNow()) {
            Remote.log("intro sprunget over"); scrubTo = xtra.introB; landNow(); return true;
        }
        switch (k) {
            case KeyEvent.KEYCODE_BACK: finish(); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_SPACE:
                if (osd.error) { start(); return true; }
                if (offAir || interlude) { osd.show(); return true; }
                if (!prepared) return true;
                if (inf && !paused && k != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && osd.shownAt > 0 && SystemClock.uptimeMillis() - osd.shownAt < 5000) {
                    hold = !hold;                                   // OK while the info bar is up: hold / release this programme
                    Store.setFlag("inf_hold", hold);
                    Remote.log(hold ? "endeløs: bliv her (automatisk skift pause)" : "endeløs: automatisk skift slået til");
                    Toast.makeText(this, hold ? "Automatisk skift er sat på pause — du bliver her. OK igen slår det til." : "Automatisk skift er slået til igen", Toast.LENGTH_SHORT).show();
                    osd.show(); return true;
                }
                if ((live || rv || px || inf) && !paused && k != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { osd.show(); return true; }
                if (inf && seg != null && seg.yt) { osd.show(); return true; }
                togglePause();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY: if (paused) togglePause(); return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE: if (!paused) togglePause(); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_MEDIA_REWIND:
                if (inf) {                                          // back to the previous programme (again: back and forth, like a TV's "last channel")
                    if (backSegs.isEmpty() || trans) { osd.show(); return true; }
                    nextSeg = backSegs.pop(); goingBack = true;
                    Remote.log("endeløs: forrige program · " + nextSeg.it.title);
                    Toast.makeText(this, "Tilbage til: " + nextSeg.it.title, Toast.LENGTH_SHORT).show();
                    transition(); return true;
                }
                scrub(-1, e.getRepeatCount()); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD: if (inf) { if (!trans) transition(); return true; } scrub(1, e.getRepeatCount()); return true;
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_CHANNEL_UP: if (live || rv || px || inf) zap(1); else osd.show(); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_CHANNEL_DOWN: if (live || rv || px || inf) zap(-1); else osd.show(); return true;
            case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_INFO: case KeyEvent.KEYCODE_CAPTIONS: menu = true; menuRow = 0; osd.show(); return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT: if (vod() && xtra != null && xtra.next != null) playNext(false); else zap(1); return true;
            case KeyEvent.KEYCODE_MEDIA_STOP: finish(); return true;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS: zap(-1); return true;
        }
        return super.dispatchKeyEvent(e);
    }

    void togglePause() {
        if (paused) {
            vv.start(); paused = false;
            if (inf && segEnd > 0 && pausedAt > 0) { long d = System.currentTimeMillis() - pausedAt; segStart += d; segEnd += d; }   // the pause doesn't eat the programme
            pausedAt = 0;
        } else { vv.pause(); paused = true; pausedAt = System.currentTimeMillis(); save(false, "paused"); }
        osd.show(); sess();
    }

    void save(boolean done) { save(done, "stopped"); }
    void save(boolean done, String state) {
        if (live || rv || px || inf || cur == null || !prepared) return;
        long pos = Math.max(vv.getCurrentPosition(), lastPos > 0 && !vv.isPlaying() ? lastPos : 0), dur = Math.max(vv.getDuration(), lastDur);
        if (dur <= 0) return;
        if (done || pos > dur - 90_000) Store.clearResume(cur);
        else if (pos > 20_000) Store.setResume(cur, pos, dur);
        if ("plex".equals(cur.kind)) {
            final Item it = cur; final long p = done ? dur : pos;
            Net.PLAY.execute(() -> Plex.timeline(it, p, dur, state));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        Remote.setTop(this);
        if (offAir) Sfx.toneOn();
        if (autoPaused && !away && prepared && paused && !inf) { ag.acquire("panel lukket"); togglePause(); Remote.log("fortsætter efter panel"); }
        autoPaused = false;
        if (inf && infPaused) { infPaused = false; nextInf(); }
    }

    @Override protected void onPause() {
        super.onPause();
        wasPaused = paused;
        flush();
        Sfx.toneOff();
        save(false);
        ag.release();
        if (inf) { tcStop(); endSeg(); infPaused = true; token++; trans = false; segEnd = 0; hideYt(); drop(); return; }
        if (prepared && !paused) { try { vv.pause(); } catch (Exception ignored) { } paused = true; autoPaused = true; pausedAt = System.currentTimeMillis(); sess(); }
    }
    boolean autoPaused;                    // a panel (settings, assistant) came in front: go on when it closes

    /** Stops and forgets the source. VideoView keeps the old address otherwise and opens it by itself when the window comes back. */
    void drop() { try { vv.stopPlayback(); vv.setVideoURI(null); } catch (Exception ignored) { } prepared = false; }

    /** HOME: give the decoder, the network and the server back. Before, a film came back at the place where it was first started. */
    @Override protected void onStop() {
        super.onStop();
        h.removeCallbacks(tick); h.removeCallbacks(land); scrubTo = -1;
        if (ses != null) ses.off();
        if (isFinishing() || inf) return;
        away = true; autoPaused = false; tcStop(); drop();
        Remote.log("afspiller i baggrunden · " + (vod() ? "plads gemt ved " + lastPos / 1000 + " s" : "kanal slippes"));
    }
    boolean wasPaused;
    @Override protected void onStart() {
        super.onStart();
        loop(); lastTick = 0;
        if (!away) return;
        away = false;
        if (osd.error || offAir) return;
        if (!vod() || curUrl.isEmpty() || !played && lastPos == 0) { start(); return; }
        startAt = lastPos; vodTry = 0; keepPaused = wasPaused; paused = false;
        osd.loading = true; osd.show();
        open(curUrl.contains("/library/parts/") ? Plex.playUrl(cur) : curUrl);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (ses != null) { ses.end(); ses = null; }
        h.removeCallbacksAndMessages(null);
        Sfx.toneOff();
        if (ag != null) ag.release();
        if (Stats.onMediaRace == raceHook) Stats.onMediaRace = null;
        tcStop();
        try { vv.stopPlayback(); } catch (Exception ignored) { }
        if (yt != null) { try { yt.destroy(); } catch (Exception ignored) { } yt = null; }
    }

    /** On-screen display: info bar, progress, channel number, buffering, and an honest "no signal" screen. */
    class Osd extends View {
        boolean loading, buffering, error, intro;
        long readyAt, thumbAt; Bitmap thumb;
        boolean busy() { long n = SystemClock.uptimeMillis(); return loading || buffering || error || paused || menu || intro || nextAt > 0 || scrubTo >= 0 || shutAt > 0 || n - shownAt < 5200 || n - readyAt < 1200 || flashText != null && n - flashAt < 2700 || !digitBuf.isEmpty(); }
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
        void zap() { zapAt = SystemClock.uptimeMillis(); staticUntil = zapAt + 900; }   // colour-bar ident instead of static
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
            boolean vcr = false;
            boolean infIdent = inf && !error && (trans || !prepared);
            boolean bars = !error && !inf && now < staticUntil;
            if (error) { p.setShader(null); p.setColor(0xFF06090F); c.drawRect(0, 0, W, H, p); }
            if (mode43 || Store.crt()) { c.drawRect(0, 0, W, H, scan); if (vig != null) c.drawRect(0, 0, W, H, vig); }
            c.scale(k, k);
            float w = W / k;
            if (infIdent) {
                drawInfIdent(c, w, now);
                anim = true;
            } else if (bars) {
                drawZapBars(c, w, now);
                anim = true;
            } else if (offAir) {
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
            } else if (buffering && inf && now >= staticUntil) {
                text(c, "◌", w - 90, 120, condB, 40, 0x99F3E6C8, Paint.Align.RIGHT);
                anim = true;
            } else if (loading && tape()) {
                drawVcr(c, w, now); vcr = true;
                anim = true;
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
            boolean info = !vcr && (now - shownAt < 4500 || paused || loading || error || menu || scrubTo >= 0);
            if (tape() && !vcr && !error && !Q.still()) anim |= drawTracking(c, w, now);
            String subT = prepared ? Subs.at(cues, vv.getCurrentPosition() - subShift) : null;
            if (subT != null) {
                float sy = nextAt > 0 && nextReady() ? info ? 510 : 720 : info ? 860 : 1000;      // above the next-episode card
                String[] ls = subT.split("\n");
                for (int i = ls.length - 1; i >= 0; i--) {
                    int z = SUB_PX[subSize()];
                    tp.setTypeface(condB); tp.setTextSize(z);
                    float tw = tp.measureText(ls[i]);
                    rf.set(w / 2 - tw / 2 - 18, sy - z - 2, w / 2 + tw / 2 + 18, sy + z * 0.32f);
                    p.setColor(0xB0000000); c.drawRoundRect(rf, 8, 8, p);
                    text(c, ls[i], w / 2, sy, condB, z, 0xFFFFFFFF, Paint.Align.CENTER);
                    sy -= z * 1.45f;
                }
            }
            if (inf && prepared && !trans && !error) {
                if (Store.flag("bug", true)) drawBug(c, w);
                if (now - lowerAt < 7500) { drawLower(c, w, now - lowerAt); anim = true; }
            }
            if (info && inf && prepared && !trans && !error && seg != null) {
                p.setShader(new LinearGradient(0, 760, 0, 1080, 0x00000000, 0xE6000000, Shader.TileMode.CLAMP));
                c.drawRect(0, 760, w, 1080, p); p.setShader(null);
                text(c, "ytch".equals(cur.kind) ? "● " + cur.title.toUpperCase(Locale.ROOT) + " · KANAL " + cur.num : "∞ RETROVISION · ENDELØS TV · KANAL " + cur.num, 80, 90, condB, 28, 0xFFE8B04A, Paint.Align.LEFT);
                text(c, seg.it.title, 80, 930, serif, 56, 0xFFF3E6C8, Paint.Align.LEFT);
                text(c, segLine(seg), 82, 975, cond, 28, 0xFFB9BFC9, Paint.Align.LEFT);
                long tn = System.currentTimeMillis();
                if (segEnd > segStart) {
                    rf.set(80, 1010, w - 80, 1020); p.setColor(0x55FFFFFF); c.drawRoundRect(rf, 5, 5, p);
                    rf.set(80, 1010, 80 + (w - 160) * Math.min(1f, (tn - segStart) / (float) (segEnd - segStart)), 1020); p.setColor(0xFFE5483B); c.drawRoundRect(rf, 5, 5, p);
                }
                text(c, ("inf".equals(cur.kind) ? "[▲ ▼] NYT  ·  [▶] NÆSTE  ·  [◀] FORRIGE  ·  [OK] " : "[▶] NÆSTE  ·  [◀] FORRIGE  ·  [▲ ▼] KANAL  ·  [OK] ") + (hold ? "SKIFT IGEN" : "BLIV HER") + "  ·  [TILBAGE] LUK", w - 80, 990, cond, 22, 0xFF8C94A3, Paint.Align.RIGHT);
                if (hold) text(c, "❚❚ AUTOMATISK SKIFT PÅ PAUSE", w - 80, 140, condB, 26, 0xFFE8B04A, Paint.Align.RIGHT);
                if (nextSeg != null && !hold) text(c, "Om lidt: " + nextSeg.it.title, w - 80, 950, cond, 24, 0xFFB9BFC9, Paint.Align.RIGHT);
                anim = true;
            } else if (info && !error && !offAir && !interlude && !inf) {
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
                boolean film = vod();
                if (scrubTo < 0) text(c, fit(title, serif, 56, film ? w - 160 : w - 620), 80, 930, serif, 56, 0xFFF3E6C8, Paint.Align.LEFT);
                if (scrubTo < 0) text(c, fit(sub, cond, 28, w - 900), 82, 975, cond, 28, 0xFFB9BFC9, Paint.Align.LEFT);
                if ((rv || pxOn()) && slot != null) {
                    long tn = System.currentTimeMillis();
                    rf.set(80, 1010, w - 80, 1020); p.setColor(0x55FFFFFF); c.drawRoundRect(rf, 5, 5, p);
                    rf.set(80, 1010, 80 + (w - 160) * Math.min(1f, (tn - slot.start) / (float) (slot.end - slot.start)), 1020); p.setColor(0xFFE5483B); c.drawRoundRect(rf, 5, 5, p);
                    text(c, "[▲ ▼] SKIFT KANAL  ·  [MENU] BILLEDE & UNDERTEKSTER", w - 80, 990, cond, 22, 0xFF8C94A3, Paint.Align.RIGHT);
                }
                if (film && prepared) {
                    drawTimeline(c, w, hmF);
                } else if (live) {
                    text(c, "[▲ ▼] SKIFT KANAL  ·  [MENU] BILLEDFORMAT  ·  " + (idx + 1) + "/" + list.size(), w - 80, 1010, cond, 24, 0xFFB9BFC9, Paint.Align.RIGHT);
                }
                if (!paused) anim = true;
            }
            if (!error && !menu && nextAt > 0 && nextReady()) { drawNext(c, w, info ? 790 : 1000, now); anim = true; }
            else if (!error && !menu && intro && scrubTo < 0) pill(c, w - 80, info ? 790 : 1000, "SPRING INTRO OVER");
            if (paused && !error && scrubTo < 0) text(c, "❚❚  PAUSE", w / 2, 560, serif, 80, 0xEEF3E6C8, Paint.Align.CENTER);
            if (menu) {
                List<Integer> mr = menuRows();
                float top = 250, bot = top + 150 + mr.size() * 76;
                rf.set(w - 760, top, w - 80, bot);
                p.setColor(0xF0101826); c.drawRoundRect(rf, 22, 22, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0x88E8B04A); c.drawRoundRect(rf, 22, 22, p); p.setStyle(Paint.Style.FILL);
                text(c, "INDSTILLINGER", w - 720, top + 60, condB, 30, 0xFFF3E6C8, Paint.Align.LEFT);
                String[] lab = {"Billede", "Undertekster", "Tekststørrelse", "Tekst-timing", "Lyd", "Næste afsnit", "Sov-timer"};
                for (int i = 0; i < mr.size(); i++) {
                    int id = mr.get(i);
                    String val = id == 0 ? mode43 ? "4:3 CRT" : "16:9" : id == 1 ? subSrc.isEmpty() ? "Ingen tilgængelige" : subSel < 0 ? "Fra" : subSrc.get(subSel)[0] : id == 2 ? SUB_N[subSize()]
                            : id == 3 ? subShift == 0 ? "Passer" : String.format(new Locale("da"), "%+.2f s", subShift / 1000f) : id == 4 ? auName.get(Math.max(0, auSel)) : id == 5 ? autoNext() ? "Starter selv" : "Fra" : Alerts.sleepLabel();
                    float yy = top + 128 + i * 76;
                    boolean on = i == Math.min(menuRow, mr.size() - 1);
                    rf.set(w - 730, yy - 42, w - 110, yy + 22);
                    p.setColor(on ? 0xFFE8B04A : 0xFF18212F); c.drawRoundRect(rf, 12, 12, p);
                    int tc = on ? 0xFF15100A : 0xFFE6E0D2;
                    text(c, lab[id], w - 705, yy, condB, 28, tc, Paint.Align.LEFT);
                    text(c, "◀  " + fit(val, cond, 28, 290) + "  ▶", w - 135, yy, cond, 28, tc, Paint.Align.RIGHT);
                }
                text(c, "[▲ ▼] VÆLG  ·  [◀ ▶] SKIFT  ·  [OK] LUK", w - 420, bot - 22, cond, 20, 0xFF8C94A3, Paint.Align.CENTER);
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
            if (anim) postInvalidateDelayed(bars || infIdent ? 16 : 120);
        }

        String fit(String s, Typeface tf, float size, float max) {
            tp.setTypeface(tf); tp.setTextSize(size);
            if (tp.measureText(s) <= max) return s;
            int n = tp.breakText(s, true, max - tp.measureText("…"), null);
            return s.substring(0, Math.max(0, n)).trim() + "…";
        }

        boolean tape() { return cur != null && cur.vhs && vod(); }

        /** Timeline of a film: gone · left · when it ends. While winding, the place it will land, with Plex's own thumbnail when the server has made them. */
        void drawTimeline(Canvas c, float w, java.text.SimpleDateFormat hm) {
            long dur = lastDur > 0 ? lastDur : vv.getDuration(), real = Math.max(0, vv.getCurrentPosition());
            if (dur <= 0) return;
            boolean wind = scrubTo >= 0;
            long pos = wind ? scrubTo : real;
            float x0 = 80, x1 = w - 80, at = x0 + (x1 - x0) * Math.min(1f, pos / (float) dur), rx = x0 + (x1 - x0) * Math.min(1f, real / (float) dur), t = wind ? 7 : 5, y = 1012;
            rf.set(x0, y - t, x1, y + t); p.setColor(0x4DFFFFFF); c.drawRoundRect(rf, t, t, p);
            if (xtra != null && xtra.introB > 0) { rf.set(x0 + (x1 - x0) * xtra.introA / dur, y - t, x0 + (x1 - x0) * Math.min(1f, xtra.introB / (float) dur), y + t); p.setColor(0x40FFFFFF); c.drawRect(rf, p); }
            rf.set(x0, y - t, wind ? Math.min(at, rx) : at, y + t); p.setColor(0xFFE8B04A); c.drawRoundRect(rf, t, t, p);
            if (wind) { rf.set(Math.min(at, rx), y - t, Math.max(at, rx), y + t); p.setColor(0x80E8B04A); c.drawRect(rf, p); }
            p.setColor(0xFFF3E6C8); c.drawCircle(at, y, wind ? 15 : 10, p);
            text(c, RetroView.time(pos), x0, 1056, condB, 26, 0xFFE6E0D2, Paint.Align.LEFT);
            text(c, "–" + RetroView.time(Math.max(0, dur - pos)) + "  ·  slutter kl. " + hm.format(new java.util.Date(System.currentTimeMillis() + Math.max(0, dur - pos))), x1, 1056, condB, 26, 0xFFE6E0D2, Paint.Align.RIGHT);
            if (!wind) { text(c, "[◀ ▶] SPOL, HOLD NEDE FOR HURTIGT  ·  [OK] PAUSE  ·  [MENU] LYD OG TEKST", x1, 975, cond, 22, 0xFF8C94A3, Paint.Align.RIGHT); return; }
            Bitmap b = null; long tn = SystemClock.uptimeMillis();
            if (xtra != null && !xtra.thumbs.isEmpty() && (tn - thumbAt > 200 || tn - scrubSeen > 120)) { thumbAt = tn; b = Img.get(Plex.thumb(xtra, pos), this, 480); }   // at most five a second while winding
            if (b != null) thumb = b;
            if (xtra == null || xtra.thumbs.isEmpty()) thumb = null;
            float bw = thumb == null ? 190 : 340, bh = thumb == null ? 0 : bw * thumb.getHeight() / thumb.getWidth(), bx = Math.max(x0, Math.min(x1 - bw, at - bw / 2)), by = 870 - bh;
            rf.set(bx - 5, by - 5, bx + bw + 5, 870 + 58); p.setColor(0xF0101826); c.drawRoundRect(rf, 14, 14, p);
            if (thumb != null) { rf.set(bx, by, bx + bw, 870); c.drawBitmap(thumb, null, rf, p); }
            text(c, (scrubDir < 0 ? "◀◀ " : "▶▶ ") + RetroView.time(pos), bx + bw / 2, 912, condB, 34, 0xFFF3E6C8, Paint.Align.CENTER);
        }

        void pill(Canvas c, float right, float y, String s) {
            tp.setTypeface(condB); tp.setTextSize(28);
            float tw = tp.measureText(s) + 120;
            rf.set(right - tw, y - 62, right, y); p.setColor(0xFFF3E6C8); c.drawRoundRect(rf, 31, 31, p);
            p.setColor(0xFF15100A); c.drawCircle(right - tw + 36, y - 31, 20, p);
            text(c, "OK", right - tw + 36, y - 24, condB, 19, 0xFFF3E6C8, Paint.Align.CENTER);
            text(c, s, right - tw + 72, y - 21, condB, 28, 0xFF15100A, Paint.Align.LEFT);
        }

        /** What comes after this episode, with a countdown. OK starts it now, BACK stays for the credits. */
        void drawNext(Canvas c, float w, float bottom, long now) {
            Item n = xtra.next; float x = w - 760, y = bottom - 250;
            rf.set(x, y, w - 80, bottom); p.setColor(0xF0101826); c.drawRoundRect(rf, 22, 22, p);
            Bitmap b = Img.get(n.img, this, 480);
            if (b != null) { float bw = 190, bh = Math.min(200, bw * b.getHeight() / b.getWidth()); rf.set(x + 24, y + 24, x + 24 + bw, y + 24 + bh); c.drawBitmap(b, null, rf, p); }
            float tx = x + 240; boolean ask = asleep();
            text(c, ask ? "SER DU STADIG MED?" : "NÆSTE AFSNIT OM " + Math.max(0, (NEXT_MS - (now - nextAt) + 999) / 1000) + " S", tx, y + 58, condB, 26, 0xFFE8B04A, Paint.Align.LEFT);
            text(c, fit(n.title, serif, 40, 410), tx, y + 108, serif, 40, 0xFFF3E6C8, Paint.Align.LEFT);
            text(c, fit(n.sub, cond, 26, 410), tx, y + 146, cond, 26, 0xFFB9BFC9, Paint.Align.LEFT);
            if (!ask) { rf.set(tx, y + 168, w - 110, y + 174); p.setColor(0x4DFFFFFF); c.drawRoundRect(rf, 3, 3, p); rf.right = tx + (w - 110 - tx) * Math.min(1f, (now - nextAt) / (float) NEXT_MS); p.setColor(0xFFE8B04A); c.drawRoundRect(rf, 3, 3, p); }
            text(c, "[OK] AFSPIL NU  ·  [TILBAGE] BLIV HER", tx, y + 218, cond, 22, 0xFFE6E0D2, Paint.Align.LEFT);
        }

        /** A tape while it loads: the recorder's blue screen, the label and the counter, instead of a spinner. Takes no extra time. */
        void drawVcr(Canvas c, float w, long now) {
            p.setShader(null); p.setColor(0xFF1B2FA8); c.drawRect(0, 0, w, 1080, p);
            long t = now - loadStarted;
            Typeface m = Typeface.MONOSPACE;
            if (Q.still() || now / 500 % 2 == 0) text(c, "PLAY ▶", 120, 170, m, 64, 0xFFFFFFFF, Paint.Align.LEFT);
            else text(c, "PLAY", 120, 170, m, 64, 0xFFFFFFFF, Paint.Align.LEFT);
            text(c, "SP", w - 120, 170, m, 64, 0xFFFFFFFF, Paint.Align.RIGHT);
            long s = loadStarted == 0 ? 0 : Math.max(0, t / 1000);
            text(c, String.format(Locale.US, "%02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60), 120, 980, m, 56, 0xFFFFFFFF, Paint.Align.LEFT);
            text(c, "VHS · PAL", w - 120, 980, m, 56, 0xFFFFFFFF, Paint.Align.RIGHT);
            rf.set(w / 2 - 430, 430, w / 2 + 430, 640); p.setColor(0xFFF1EAD6); c.drawRoundRect(rf, 10, 10, p);
            p.setColor(0xFFE5483B); c.drawRect(w / 2 - 430, 452, w / 2 + 430, 462, p); p.setColor(0xFFE8B04A); c.drawRect(w / 2 - 430, 466, w / 2 + 430, 472, p);
            Typeface hand = Typeface.create("casual", Typeface.BOLD); float z = 54;
            tp.setTypeface(hand); tp.setTextSize(z); while (z > 32 && tp.measureText(cur.title) > 800) { z -= 4; tp.setTextSize(z); }
            text(c, fit(cur.title, hand, z, 800), w / 2, 556, hand, z, 0xFF1B2240, Paint.Align.CENTER);
            text(c, fit(cur.sub, cond, 28, 800), w / 2, 608, cond, 28, 0xFF5A5F73, Paint.Align.CENTER);
            if (!Q.still()) bands(c, w, now, 2, 60);
        }

        /** The picture settles after the tape starts, and tears a little while winding. Off with "Rolige bevægelser". */
        boolean drawTracking(Canvas c, float w, long now) {
            if (scrubTo >= 0) { bands(c, w, now, 4, 90); return true; }
            long t = now - readyAt;
            if (t > 900 || readyAt == 0) return false;
            bands(c, w, now, 3, (int) (120 * (1 - t / 900f)));
            return true;
        }
        void bands(Canvas c, float w, long now, int n, int alpha) {
            if (now - bandAt > 60) { bandAt = now; for (int i = 0; i < px.length; i++) { int g = rnd.nextInt(256); px[i] = (rnd.nextInt(5) == 0 ? 0xE0000000 : 0) | g << 16 | g << 8 | g; } noise.setPixels(px, 0, 192, 0, 0, 192, 108); }
            p.setAlpha(alpha);
            for (int i = 0; i < n; i++) { float y = (now / (4 + i * 3) + i * 397) % 1180 - 60, hh = 26 + i * 12; nr.set(0, i * 20, 192, i * 20 + 6); rf.set(0, y, w, y + hh); c.drawBitmap(noise, nr, rf, p); }
            p.setAlpha(255);
        }
        long bandAt; final Rect nr = new Rect();

        String segLine(Endless.Seg s) {
            if (s.yt) return "YOUTUBE · " + s.it.sub;
            if ("live".equals(s.src)) return "LIVE TV · KANAL " + String.format(Locale.US, "%02d", s.it.num) + (s.it.group.isEmpty() ? "" : "  ·  " + s.it.group);
            if ("rv".equals(s.src)) return "RETROVISION · " + s.it.group + (s.it.sub.isEmpty() ? "" : "  ·  " + s.it.sub);
            String lib = s.it.group.isEmpty() ? "PLEX" : "PLEX · " + s.it.group.toUpperCase(Locale.ROOT);
            return lib + (s.it.sub.isEmpty() ? "" : "  ·  " + s.it.sub);
        }

        /** Endless TV station ident: test-card bars, the RetroVision mark and what is coming up. */
        void drawInfIdent(Canvas c, float w, long now) {
            p.setShader(null); p.setColor(0xFF06090F); c.drawRect(0, 0, w, 1080, p);
            drawBars(c, w / 2, 350, 56, 120, now);
            text(c, "RETROVISION", w / 2, 540, serif, 104, 0xFFF3E6C8, Paint.Align.CENTER);
            boolean ytc = "ytch".equals(cur.kind);
            text(c, ytc ? cur.title.toUpperCase(Locale.ROOT) : "∞   E N D E L Ø S   T V", w / 2, 600, condB, 36, 0xFFE8B04A, Paint.Align.CENTER);
            Endless.Seg n = trans ? nextSeg : seg;
            if (n != null) {
                text(c, trans ? "Om et øjeblik" : "Næste", w / 2, 700, cond, 30, 0xFFB9BFC9, Paint.Align.CENTER);
                tp.setTypeface(serif); tp.setTextSize(48);
                String tt = n.it.title;
                while (tt.length() > 4 && tp.measureText(tt) > w - 300) tt = tt.substring(0, tt.length() - 2);
                if (!tt.equals(n.it.title)) tt += "…";
                text(c, tt, w / 2, 765, serif, 48, 0xFFF3E6C8, Paint.Align.CENTER);
                text(c, segLine(n), w / 2, 815, cond, 26, 0xFF8C94A3, Paint.Align.CENTER);
                if (n.why != null && !n.why.isEmpty()) text(c, "◆ " + n.why, w / 2, 858, cond, 24, 0xFFE8B04A, Paint.Align.CENTER);
            }
            text(c, new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date()), w / 2, 950, condB, 44, 0xFF4CE07A, Paint.Align.CENTER);
        }

        final int[] BARS = {0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0};

        /** The seven test-card bars: they rise in one after another, then breathe, with a light sweeping across. */
        void drawBars(Canvas c, float cx, float cy, float bw, float bh, long now) {
            long t0 = now - Math.max(zapAt, transAt);
            float t = (now % 3000) / 3000f, x0 = cx - bw * 3.5f;
            for (int i = 0; i < 7; i++) {
                float e = Math.max(0, Math.min(1, (t0 - i * 55) / 280f));
                e = 1 - (1 - e) * (1 - e) * (1 - e);                          // ease out
                float a = (float) (0.62 + 0.38 * Math.sin((t + i / 7f) * Math.PI * 2));
                float hh = bh * e;
                p.setColor(BARS[i]); p.setAlpha((int) (255 * a * e));
                c.drawRect(x0 + i * bw, cy - hh / 2, x0 + (i + 1) * bw - 5, cy + hh / 2, p);
            }
            float sx = x0 - 60 + ((now % 2200) / 2200f) * (bw * 7 + 120);       // soft light sweep
            p.setShader(new LinearGradient(sx - 40, 0, sx + 40, 0, new int[]{0x00FFFFFF, 0x55FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            p.setAlpha(255); c.drawRect(Math.max(x0, sx - 40), cy - bh / 2, Math.min(x0 + bw * 7 - 5, sx + 40), cy + bh / 2, p);
            p.setShader(null); p.setAlpha(255);
        }

        /** Channel change: the colour bars and the station name instead of static. */
        void drawZapBars(Canvas c, float w, long now) {
            float a = Math.min(1f, (staticUntil - now) / 220f);
            p.setShader(null); p.setColor(0xFF06090F); p.setAlpha((int) (255 * Math.max(0.0f, a))); c.drawRect(0, 0, w, 1080, p); p.setAlpha(255);
            drawBars(c, w / 2, 430, 64, 140, now);
            text(c, "RETROVISION", w / 2, 610, serif, 92, 0xFFF3E6C8, Paint.Align.CENTER);
            String ch = (cur.num > 0 ? cur.num + "  ·  " : "") + cur.title.toUpperCase(Locale.ROOT);
            text(c, ch, w / 2, 670, condB, 34, 0xFFE8B04A, Paint.Align.CENTER);
        }

        /** VHS-style programme identification, bottom left, for the first seconds of every segment. */
        void drawLower(Canvas c, float w, long t) {
            float a = t < 400 ? t / 400f : t > 6900 ? Math.max(0, (7500 - t) / 600f) : 1f;
            int al = (int) (255 * a);
            float x = 70, y = 820;
            tp.setTypeface(serif); tp.setTextSize(46);
            float tw = Math.max(520, Math.min(w - 200, tp.measureText(seg.it.title) + 140));
            rf.set(x, y, x + tw, y + 150);
            p.setShader(null); p.setColor(0xE0080C14); p.setAlpha((int) (0xE0 * a)); c.drawRoundRect(rf, 14, 14, p);
            p.setColor(seg.yt ? 0xFFE5483B : 0xFFE8B04A); p.setAlpha(al); c.drawRect(x, y, x + 10, y + 150, p);
            String tag = seg.yt ? "DANISH TV" : "live".equals(seg.src) ? "LIVE TV" : "rv".equals(seg.src) ? "RETROVISION" : "∞ RV";
            text(c, tag, x + 34, y + 44, condB, 24, (seg.yt ? 0x00E5483B : 0x00E8B04A) | (al << 24), Paint.Align.LEFT);
            text(c, "▶ " + new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date()), x + tw - 24, y + 44, condB, 24, 0x00B9BFC9 | (al << 24), Paint.Align.RIGHT);
            String tt = seg.it.title;
            tp.setTypeface(serif); tp.setTextSize(46);
            while (tt.length() > 4 && tp.measureText(tt) > tw - 60) tt = tt.substring(0, tt.length() - 2);
            text(c, tt.equals(seg.it.title) ? tt : tt + "…", x + 34, y + 98, serif, 46, 0x00F3E6C8 | (al << 24), Paint.Align.LEFT);
            tp.setTypeface(cond); tp.setTextSize(24);
            String sl = segLine(seg);
            while (sl.length() > 4 && tp.measureText(sl) > tw - 60) sl = sl.substring(0, sl.length() - 2);
            text(c, sl, x + 34, y + 134, cond, 24, 0x00B9BFC9 | (al << 24), Paint.Align.LEFT);
        }

        /** The channel's corner logo, as stations used to burn into the picture. */
        void drawBug(Canvas c, float w) {
            boolean ytc = "ytch".equals(cur.kind) || (seg != null && seg.yt);
            text(c, ytc ? "DK·TV" : "RV", w - 150, 92, serif, 40, 0x66F3E6C8, Paint.Align.RIGHT);
            text(c, ytc ? "" : "∞", w - 84, 96, condB, 50, 0x66E8B04A, Paint.Align.RIGHT);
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
