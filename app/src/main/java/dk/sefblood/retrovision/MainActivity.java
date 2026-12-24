package dk.sefblood.retrovision;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.KeyEvent;
import android.widget.EditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import static dk.sefblood.retrovision.RetroView.*;

public class MainActivity extends Activity implements RetroView.Host, Alerts.Shutdown {
    RetroView v;
    final Handler h = new Handler(Looper.getMainLooper());
    @SuppressWarnings("unchecked")
    final List<Row>[] data = new List[TABS.length];
    final boolean[] loaded = new boolean[TABS.length];
    List<Item> channels = new ArrayList<>();
    String liveState = "indlæses…";
    Row searchRow;
    long pinSession;
    android.view.TextureView pvView;
    android.media.MediaPlayer pm;
    android.view.Surface pvSurface;
    long pvTok;
    Runnable pvStart, digitRun;
    String digits = "";

    static final String Q_FILM = "collection:feature_films";

    @Override protected void onCreate(Bundle b) { final Thread mt=Thread.currentThread(); new Thread(() -> { java.util.HashMap<String,Integer> n=new java.util.HashMap<>(); for(int i=0;i<200;i++){ StackTraceElement[] st=mt.getStackTrace(); StringBuilder sb=new StringBuilder(); int k=0; for(StackTraceElement e:st){ if(k<3||e.getClassName().startsWith("dk.sefblood")){ sb.append(e.getClassName().replaceAll(".*\\.","")).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber()).append(" < "); k++; } if(k>9) break; } n.merge(sb.toString(),1,Integer::sum); try{Thread.sleep(20);}catch(Exception x){} } n.entrySet().stream().sorted((x,y)->y.getValue()-x.getValue()).limit(9).forEach(e->android.util.Log.i("RVBOOT","STACK "+e.getValue()+" "+e.getKey())); }).start(); final long[] q0={android.os.SystemClock.uptimeMillis()}; android.util.Log.i("RVBOOT","proc->onCreate "+(q0[0]-android.os.Process.getStartUptimeMillis()));
        super.onCreate(b);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","super onCreate b  "+(q-q0[0])); q0[0]=q; }
        Store.init(this);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Store init this  "+(q-q0[0])); q0[0]=q; }
        Health.start(this);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Health start this  "+(q-q0[0])); q0[0]=q; }
        YtApi.dir = getCacheDir();
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","YtApi dir getCacheDir  "+(q-q0[0])); q0[0]=q; }
        Img.disk(new java.io.File(getCacheDir(), "img"));
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Img disk new java io File ge "+(q-q0[0])); q0[0]=q; }
        Pages.dir = new java.io.File(getCacheDir(), "plex");
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Pages dir new java io File g "+(q-q0[0])); q0[0]=q; }
        Q.readCalm(this);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Q readCalm this  "+(q-q0[0])); q0[0]=q; }
        Plex.onChange = () -> h.post(() -> { for (int t : new int[]{T_FILM, T_SERIES}) if (v.tab != t && !v.yv.open) loaded[t] = false; });   // the new list shows on the next visit
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Plex onChange h post for int "+(q-q0[0])); q0[0]=q; }
        Plex.onStale = () -> h.post(() -> { if (!staleSaid) { staleSaid = true; v.toast("Plex svarer ikke · viser den gemte liste"); } });
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Plex onStale h post if stale "+(q-q0[0])); q0[0]=q; }
        L.en = Store.flag("en", false);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","L en Store flag en false  "+(q-q0[0])); q0[0]=q; }
        NightJob.schedule(this, false);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","NightJob schedule this false "+(q-q0[0])); q0[0]=q; }
        Stats.hook();
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Stats hook  "+(q-q0[0])); q0[0]=q; }
        Remote.appCtx = getApplicationContext();
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Remote appCtx getApplication "+(q-q0[0])); q0[0]=q; }
        Backup.migrate(this);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Backup migrate this  "+(q-q0[0])); q0[0]=q; }
        if (!Health.safe) h.postDelayed(dailyCheck, 20_000);
        for (int i = 0; i < data.length; i++) data[i] = new ArrayList<>();
        v = new RetroView(this, this);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","v new RetroView this this  "+(q-q0[0])); q0[0]=q; }
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","android widget FrameLayout r "+(q-q0[0])); q0[0]=q; }
        root.setBackgroundColor(0xFF000000);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","root setBackgroundColor 0xFF "+(q-q0[0])); q0[0]=q; }
        pvView = new android.view.TextureView(this);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","pvView new android view Text "+(q-q0[0])); q0[0]=q; }
        root.addView(pvView, new android.widget.FrameLayout.LayoutParams(1, 1));
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","root addView pvView new andr "+(q-q0[0])); q0[0]=q; }
        root.addView(v, new android.widget.FrameLayout.LayoutParams(-1, -1));
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","root addView v new android w "+(q-q0[0])); q0[0]=q; }
        final Ticker tick = Health.safe ? new Ticker(this, v) { @Override void poll() { } } : new Ticker(this, v);                          // 2.3: its own small layer above the menu
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","final Ticker tick Health saf "+(q-q0[0])); q0[0]=q; }
        root.addView(tick, new android.widget.FrameLayout.LayoutParams(-1, 40));
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","root addView tick new androi "+(q-q0[0])); q0[0]=q; }
        root.addOnLayoutChangeListener((vw, l, tp, r, bt, ol, ot, or, ob) -> {
            float kx = (r - l) / 1920f, ky = (bt - tp) / 1080f;
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(Math.round(1148 * kx), Math.round(428 * ky));
            lp.leftMargin = Math.round(76 * kx); lp.topMargin = Math.round(196 * ky);
            int th = Math.round(40 * ky);
            if (tick.getLayoutParams().height != th) tick.post(() -> tick.setLayoutParams(new android.widget.FrameLayout.LayoutParams(-1, th)));
            if (pvView.getWidth() != lp.width || pvView.getHeight() != lp.height) pvView.post(() -> pvView.setLayoutParams(lp));
        });
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","  "+(q-q0[0])); q0[0]=q; }
        setContentView(root);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","setContentView root  "+(q-q0[0])); q0[0]=q; }
        getWindow().setBackgroundDrawable(null);   // 2.2: RetroView paints every pixel; the black window background was one more full-screen fill per frame
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","getWindow setBackgroundDrawa "+(q-q0[0])); q0[0]=q; }
        v.requestFocus();
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","v requestFocus  "+(q-q0[0])); q0[0]=q; }
        Alerts.start();
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Alerts start  "+(q-q0[0])); q0[0]=q; }
        v.setVisible(Store.kid() ? KIDS : ADULT);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","v setVisible Store kid KIDS  "+(q-q0[0])); q0[0]=q; }
        v.setTheme(Store.theme());
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","v setTheme Store theme  "+(q-q0[0])); q0[0]=q; }
        v.setCinema(Store.flag("cinema", true));
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","v setCinema Store flag cinem "+(q-q0[0])); q0[0]=q; }
        load(T_NOW);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","load T_NOW  "+(q-q0[0])); q0[0]=q; }
        if (!Store.kid()) load(T_LIVE);
        int lt = Store.lastTab();                                       // reopen where the viewer left off
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","int lt Store lastTab  "+(q-q0[0])); q0[0]=q; }
        if (!Health.safe && !Store.kid() && lt > 0 && lt != T_SET && v.isVisible(lt)) { v.rowIdx[lt] = Store.lastRow(); v.setTab(lt); }
        Remote.start(this::remoteText);
        { long q=android.os.SystemClock.uptimeMillis(); if(q-q0[0]>8) android.util.Log.i("RVBOOT","Remote start this remoteText "+(q-q0[0])); q0[0]=q; }
        if (Store.profiles().length() > 1) h.postDelayed(this::pickProfile, 950);
        else if (Health.safe) h.postDelayed(() -> v.openOverlay(info("RetroVision er startet i sikker tilstand", "SYSTEMSTATUS", "Appen lukkede ned to gange lige efter start. Ekstra ting er slået fra, og billedlageret er tømt. Dine favoritter, kassetter og indstillinger er urørte."), Arrays.asList("PRØV NORMALT IGEN", "SYSTEMSTATUS"), ""), 900);
        else if (b == null && Store.flag("auto_endless", false) && !Store.kid() && getIntent().getStringExtra("play") == null)
            h.postDelayed(() -> play(endlessList(), 0), 1400);         // "turn it on and lean back"
        handlePlayIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); handlePlayIntent(i); }

    /** Opened from the Android TV home screen: play the chosen channel or title straight away. */
    void handlePlayIntent(Intent i) {
        if (i == null || i.getStringExtra("play") == null) return;
        try {
            Item it = Item.fromJson(new JSONObject(i.getStringExtra("play")));
            i.removeExtra("play");
            if ("rvch".equals(it.kind)) {
                List<Item> l = new ArrayList<>();
                for (int k = 0; k < Schedule.IDS.length; k++) l.add(Schedule.channel(k));
                h.postDelayed(() -> play(l, Schedule.index(it.id)), 400);
            } else h.postDelayed(() -> play(single(it), 0), 400);
        } catch (Exception ignored) { }
    }

    @Override protected void onPause() {
        super.onPause(); front = false;
        stopPreview();
        if (!Store.kid()) Store.setNav(v.tab, v.rowIdx[v.tab]);
    }

    @Override public void shutdown(Runnable after) { stopPreview(); v.shutdown(); h.postDelayed(after, 950); }

    // ------------------------------------------------------------------ live preview in the hero screen
    @Override public void onFocusChange(Item it) {
        if (it != null && "stm".equals(it.kind)) moreCatalog();
        stopPreview();
        if (v.cinema) return;                                               // the cinema layout uses the full-screen artwork instead
        if (!Store.preview() || it == null || v.overlayOpen() || isFinishing()) return;
        if (!"rvch".equals(it.kind) && !"live".equals(it.kind) && !"pxch".equals(it.kind)) return;
        final long tk = pvTok;
        pvStart = () -> startPreview(it, tk);
        h.postDelayed(pvStart, 1500);
    }

    void startPreview(Item it, long tk) {
        Net.IO.execute(() -> {
            try {
                String url;
                long seek = 0;
                if ("rvch".equals(it.kind)) {
                    Schedule.Slot s = Schedule.at(Schedule.index(it.id), System.currentTimeMillis());
                    if (s == null) return;
                    if ("arch".equals(s.it.kind)) url = Archive.resolve(s.it.id).url;
                    else if ("plex".equals(s.it.kind)) url = Plex.playUrl(s.it);
                    else url = s.it.url;
                    seek = System.currentTimeMillis() - s.start;
                } else if ("pxch".equals(it.kind)) {
                    Schedule.Slot s = PlexTV.at(it.id, System.currentTimeMillis());
                    if (s == null) return;
                    url = Plex.playUrl(s.it);
                    seek = System.currentTimeMillis() - s.start + s.seek;
                } else url = it.url;
                final String u = url;
                final long sk = seek;
                h.post(() -> playPreview(it, u, sk, tk));
            } catch (Exception ignored) { }
        });
    }

    void playPreview(Item it, String url, long seek, long tk) {
        if (tk != pvTok || !pvView.isAvailable() || isFinishing()) return;
        try {
            pm = new android.media.MediaPlayer();
            pvSurface = new android.view.Surface(pvView.getSurfaceTexture());
            pm.setSurface(pvSurface);
            pm.setVolume(0f, 0f);
            Map<String, String> hd = new java.util.HashMap<>();
            hd.put("User-Agent", Net.UA);
            pm.setDataSource(this, Uri.parse(url), hd);
            final android.media.MediaPlayer mp0 = pm;
            pm.setOnPreparedListener(mp -> {
                if (tk != pvTok || mp != pm) return;
                if (seek > 3000 && mp.getDuration() > seek) mp.seekTo((int) seek);
                mp.start();
                fitPreview(mp.getVideoWidth(), mp.getVideoHeight());
                v.setPreview(it);
            });
            pm.setOnVideoSizeChangedListener((mp, w, hh) -> fitPreview(w, hh));
            pm.setOnErrorListener((mp, a, b) -> { if (mp == pm) stopPreview(); return true; });
            pm.setOnCompletionListener(mp -> { if (mp == pm) stopPreview(); });
            pm.prepareAsync();
        } catch (Exception e) { stopPreview(); }
    }

    void fitPreview(int vw, int vh) {
        int w = pvView.getWidth(), hh = pvView.getHeight();
        if (vw <= 0 || vh <= 0 || w <= 0 || hh <= 0) return;
        float s = Math.max(w / (float) vw, hh / (float) vh);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(s * vw / w, s * vh / hh, w / 2f, hh / 2f);
        pvView.setTransform(m);
    }

    void stopPreview() {
        pvTok++;
        if (pvStart != null) h.removeCallbacks(pvStart);
        if (pm != null) { try { pm.stop(); } catch (Exception ignored) { } try { pm.release(); } catch (Exception ignored) { } pm = null; }
        if (pvSurface != null) { pvSurface.release(); pvSurface = null; }
        if (v.previewItem != null) v.setPreview(null);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        Remote.stop();
    }

    /** 2.3: the player (or another app) is in front: keep only the newest pictures; the rest come back from disk. */
    @Override protected void onStop() { super.onStop(); Img.cache.trimToSize(20 << 20); if (v.yv.open) v.yv.room = null; }
    @Override public void onTrimMemory(int level) { super.onTrimMemory(level); if (level >= TRIM_MEMORY_RUNNING_LOW) { Img.cache.trimToSize(level == TRIM_MEMORY_UI_HIDDEN ? 20 << 20 : 12 << 20); VhsArt.trim(); } }

    @Override protected void onResume() {
        super.onResume(); front = true;
        Remote.setTop(this); Q.readCalm(this);
        checkKidLock();
        Net.IO.execute(() -> { try { List<Item> rv = rvChannels(); List<Item> res = Store.resumeList(); TvHome.update(this, rv, res); } catch (Exception ignored) { } });
        int t = v.tab;
        if (loaded[T_NOW]) { if (android.os.SystemClock.uptimeMillis() - homeAt < 4000) { /* just built in onCreate: once is enough */ } else if (t == T_NOW) load(T_NOW); else loaded[T_NOW] = false; }
        loaded[T_FAV] = false;
        if (t == T_FAV) load(T_FAV);
        if (t == T_VHS && loaded[T_VHS]) refreshRentals();
        v.invalidate();
    }

    // ------------------------------------------------------------------ keys
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (held(e)) return true;
            if (!v.overlayOpen()) {
                if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) { digit((char) ('0' + k - KeyEvent.KEYCODE_0)); return true; }
                if (k == KeyEvent.KEYCODE_TV_TELETEXT) { openTeletext(100); return true; }
                switch (k) {
                    case KeyEvent.KEYCODE_PROG_RED: jump(T_FAV); return true;
                    case KeyEvent.KEYCODE_PROG_GREEN: jump(T_LIVE); return true;
                    case KeyEvent.KEYCODE_PROG_YELLOW: jump(T_VHS); return true;
                    case KeyEvent.KEYCODE_PROG_BLUE: jump(T_SET); return true;
                }
            }
            if (v.handleKey(k)) return true;
        } else if (e.getAction() == KeyEvent.ACTION_UP && (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_MENU)) {
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** Number keys: type a channel number like on an old set (RV1–RV4 or an M3U channel). */
    void digit(char c) {
        if (digits.length() >= 3) digits = "";
        digits += c;
        v.digitText = digits + (digits.length() < 3 ? "–" : "");
        v.invalidate();
        if (digitRun != null) h.removeCallbacks(digitRun);
        digitRun = () -> {
            int n = Integer.parseInt(digits);
            digits = ""; v.digitText = ""; v.invalidate();
            boolean liveFirst = v.tab == T_LIVE;
            if (liveFirst && openLive(n)) return;
            if (n >= 1 && n <= Schedule.IDS.length && (!Store.kid() || n == 3)) {
                List<Item> l = new ArrayList<>();
                for (int k = 0; k < Schedule.IDS.length; k++) if (!Store.kid() || k == 2) l.add(Schedule.channel(k));
                int idx = 0;
                for (int k = 0; k < l.size(); k++) if (l.get(k).num == n) idx = k;
                play(l, idx);
                return;
            }
            if (!Store.kid() && openLive(n)) return;
            if (!Store.kid() && n == 499) { play(endlessList(), 0); return; }
            if (!Store.kid() && n >= 490 && n < 490 + Brain.THEMES.length) { List<Item> el = endlessList(); for (int i = 0; i < el.size(); i++) if (el.get(i).num == n) { play(el, i); return; } }
            if (!Store.kid()) {
                List<Item> px = PlexTV.known();
                for (int k = 0; k < px.size(); k++) if (px.get(k).num == n) { play(px, k); return; }
            }
            v.toast("Kanal " + n + " findes ikke");
        };
        h.postDelayed(digitRun, 1500);
    }

    boolean openLive(int n) {
        for (int i = 0; i < channels.size(); i++) if (channels.get(i).num == n) { play(channels, i); return true; }
        return false;
    }

    void openTeletext(int page) { startActivity(new Intent(this, TeletextActivity.class).putExtra("page", page)); }

    void checkKidLock() {
        if (!Store.kidOver()) return;
        v.openOverlay(info("Godnat! ☾", "Skærmtiden er brugt for i dag", "Kom tilbage i morgen. En voksen kan skifte profil med børnelåsens PIN."), Arrays.asList("SKIFT PROFIL"), "");
        v.ovLocked = true;
    }

    static List<String> weekLines() {
        JSONObject w = Store.week();
        List<String> out = new ArrayList<>();
        long total = w.optLong("total");
        out.add("Set i alt: " + (total / 3_600_000L) + " t " + (total / 60_000L) % 60 + " min");
        JSONObject items = w.optJSONObject("items");
        String bestT = null, bestCh = null; long best = 0, bestc = 0; int films = 0;
        if (items != null) for (java.util.Iterator<String> it = items.keys(); it.hasNext(); ) {
            JSONObject e = items.optJSONObject(it.next());
            long ms = e.optLong("ms");
            boolean ch = "rvch".equals(e.optString("k")) || "live".equals(e.optString("k")) || "pxch".equals(e.optString("k")) || "inf".equals(e.optString("k")) || "ytch".equals(e.optString("k"));
            if (ch && ms > bestc) { bestc = ms; bestCh = e.optString("t"); }
            if (!ch) { films++; if (ms > best) { best = ms; bestT = e.optString("t"); } }
        }
        out.add("Mest sete kanal: " + (bestCh == null ? "–" : bestCh));
        out.add("Mest sete titel: " + (bestT == null ? "–" : bestT));
        out.add("Titler set: " + films);
        out.add("VHS-bånd lejet: " + w.optInt("rents"));
        return out;
    }

    void jump(int t) { if (!v.isVisible(t)) return; v.setTab(t); v.inTabs = false; v.invalidate(); }

    /** 2.4: Voksen 18+. The owner's own Plex films only; asks for the PIN every time, and there is none in a child profile. */
    void openAdult() {
        if (Store.kid()) return;
        if (Store.pin().isEmpty()) {
            input("Voksen 18+ · vælg en PIN", "4 cifre · samme PIN som børnelåsen", "", u -> {
                if (!u.matches("\\d{4}")) { v.toast("PIN skal være 4 cifre"); return; }
                Store.setPin(u); loaded[T_SET] = false; loadAdult();
            });
        } else input("Voksen 18+ · indtast PIN", "4 cifre", "", u -> { if (u.equals(Store.pin())) loadAdult(); else v.toast("Forkert PIN"); });
    }
    void loadAdult() {
        v.toast("Henter hylden…");
        Net.IO.execute(() -> {
            try {
                Map<String, List<Item>> m = Plex.adult(); int n = 0; for (List<Item> l : m.values()) n += l.size();
                Remote.log("18+: " + m.size() + " hylder · " + n + " film");
                h.post(() -> { if (m.isEmpty()) v.openOverlay(info("Ingen film på 18+-hylden endnu", "VOKSEN 18+", "Hylden viser film fra din egen Plex med genren Erotic eller Adult. Du kan også lave en samling i Plex, der hedder 18+, og lægge filmene i den."), Arrays.asList("OK"), ""); else v.yv.showAdult(m); });
            } catch (Exception e) { h.post(() -> v.toast("Plex svarer ikke · prøv igen om lidt")); }
        });
    }

    boolean staleSaid;
    @Override public void onExit() { v.openOverlay(info("Vil du lukke RetroVision?", "Tilbage = bliv her", "Dine kassetter, favoritter og steder i filmene er gemt."), Arrays.asList("LUK RETROVISION", "BLIV HER"), ""); }

    /** 2.4: holding OK or Back sends the key again and again; only the first press counts. */
    static boolean held(KeyEvent e) {
        int k = e.getKeyCode();
        return e.getRepeatCount() > 0 && (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BACK);
    }

    @Override public void onTab(int tab) { if (!loaded[tab]) load(tab); }

    // ------------------------------------------------------------------ rows
    void publish(int t) { v.setRows(t, new ArrayList<>(data[t])); renav(t); if (v.yv.open) v.yv.refillSoon(); }   // 2.3: refill keeps the place; fill() threw the viewer back to the first tape
    /** 2.3: Yvonnes Video fills its shelves from these tabs. */
    void ensureLoaded(int t) { if (!loaded[t] && v.isVisible(t)) load(t); }

    // 1.19: a sidebar jump to a row keeps its target while slower shelves above it are still loading
    int navT = -1, navSet = -1; String navKey = ""; long navUntil;

    void renav(int t) {
        if (t != navT || System.currentTimeMillis() > navUntil || v.tab != t) return;
        if (navSet >= 0 && v.rowIdx[t] != navSet) { navT = -1; return; }      // the viewer moved on: leave them alone
        List<Row> l = data[t];
        for (int i = 0; i < l.size(); i++) if (l.get(i).title.contains(navKey)) { if (v.rowIdx[t] != i) v.focusRow(t, i); navSet = i; return; }
    }

    Row row(String title, List<Item> items, String empty) {
        Row r = new Row(title);
        if (items.isEmpty()) r.items.add(Item.msg(empty, "", "")); else r.items.addAll(items);
        return r;
    }

    /** 2.3: home shelves from last time. The home screen is rebuilt on every return from the player; before, each return emptied
     *  every shelf ("Indlæser…") and asked Plex and YouTube for all of it again. */
    final Map<String, Object[]> homeMemo = new java.util.HashMap<>();
    static boolean slow(String title) { return !title.startsWith("Fortsæt") && !title.contains("kanaler") && !title.contains("Kanaler"); }

    Row async(int t, String title, boolean vhs, Callable<List<Item>> job, String empty) {
        Row r = new Row(title);
        r.vhs = vhs;
        final String mk = t == T_NOW ? Store.profile() + "|" + Store.plexBase() + "|" + title : null;
        Object[] old = mk == null ? null : homeMemo.get(mk);
        if (old != null) {
            r.items.addAll((List<Item>) old[1]);
            if (slow(title) && System.currentTimeMillis() - (Long) old[0] < 5 * 60_000L) return r;
        } else
        r.items.add(Item.msg("Indlæser…", "Henter fra kilden", ""));
        run(t, r, title, vhs, job, empty, mk, old != null, 0);
        return r;
    }

    boolean front;
    static final long[] AGAIN = {15_000, 30_000, 60_000, 180_000, 300_000};

    /** Fetches one shelf. 2.4: a shelf whose source is away tries again by itself while the menu is in front (15 s to 5 min, five times). */
    void run(int t, Row r, String title, boolean vhs, Callable<List<Item>> job, String empty, String mk, boolean had, int turn) {
        Net.IO.execute(() -> {
            List<Item> res = null; String err = "";
            try { res = job.call(); } catch (Throwable e) { err = String.valueOf(e.getMessage()); }
            if (res == null) {                                              // 2.3: one quiet retry (server just found again, Wi-Fi waking)
                try { Thread.sleep(2500); res = job.call(); } catch (Throwable ignored) { }
            }
            final List<Item> fr0 = res;
            final boolean login = Plex.loginBad && err.contains("401");
            h.post(() -> {
                int i = data[t].indexOf(r);
                final List<Item> fr = i < 0 ? fr0 : once(t, i, fr0);
                if (mk != null && fr != null && !fr.isEmpty()) homeMemo.put(mk, new Object[]{System.currentTimeMillis(), new ArrayList<>(fr)});
                if (mk != null && fr != null && fr.isEmpty()) homeMemo.remove(mk);
                if (i < 0) return;
                if (fr == null && had) return;                       // the source is away for a moment: keep what we have
                Row n = new Row(title);
                n.vhs = vhs && fr != null && !fr.isEmpty();
                n.rank = r.rank;
                if (fr == null) {
                    if (turn > 0) n = r;                                        // same message: nothing to redraw
                    else n.items.add(login ? Item.msg("Plex-login er udløbet", "OK: log ind igen", "plex_login") : Item.msg("Ingen forbindelse til kilden", "OK: prøv igen", "retry:" + t));
                    final Row w = n;
                    if (turn < AGAIN.length && !login) h.postDelayed(() -> { if (front && data[t].contains(w)) run(t, w, title, vhs, job, empty, mk, false, turn + 1); }, AGAIN[turn]);
                }
                else if (fr.isEmpty()) n.items.add(Item.msg(empty, "", ""));
                else n.items.addAll(fr);
                data[t].set(i, n);
                if (n != r) publish(t);
            });
        });
    }

    /** 2.4: a YouTube video stands on one shelf per screen, not on several. */
    List<Item> once(int t, int row, List<Item> l) {
        if (l == null || l.isEmpty() || !"yt".equals(l.get(0).kind)) return l;
        java.util.Set<String> on = new java.util.HashSet<>();
        for (int i = 0; i < data[t].size(); i++) if (i != row) for (Item x : data[t].get(i).items) if ("yt".equals(x.kind)) on.add(x.id);
        List<String> ids = new ArrayList<>(); for (Item x : l) ids.add(x.id);
        List<Item> out = new ArrayList<>(); for (int i : Variety.fresh(ids, on, 5)) out.add(l.get(i));
        return out;
    }

    Row asyncRows(int t, String title, Callable<List<Row>> job) {
        Row r = new Row(title);
        r.items.add(Item.msg("Indlæser…", "Henter fra kilden", ""));
        Net.IO.execute(() -> {
            List<Row> res = null;
            try { res = job.call(); } catch (Throwable ignored) { }
            final List<Row> fr = res;
            h.post(() -> {
                int i = data[t].indexOf(r);
                if (i < 0) return;
                data[t].remove(i);
                if (fr == null) {
                    Row e = new Row(title);
                    e.items.add(Item.msg("Ingen forbindelse", "OK: prøv igen", "retry:" + t));
                    data[t].add(i, e);
                } else data[t].addAll(i, fr);
                publish(t);
            });
        });
        return r;
    }

    Callable<List<Item>> arch(String q, String sort, int n, String group, boolean vhs) {
        return () -> Archive.search(q, sort, n, group, vhs);
    }

    long homeAt = -10_000;
    void load(int t) {
        if (t == T_NOW) homeAt = android.os.SystemClock.uptimeMillis();
        loaded[t] = true;
        List<Row> l = data[t];
        l.clear();
        switch (t) {
            case T_NOW:
                if (v.cinema && !Store.kid()) { cinemaHome(t, l); break; }
                l.add(async(t, "RetroVision-kanaler · døgnet rundt", false, this::rvChannels, "Kanalerne kunne ikke planlægges"));
                if (Store.kid()) {
                    l.add(row("Fortsæt hvor du slap", Store.resumeList(), "Intet i gang endnu"));
                    l.add(profileRow());
                    break;
                }
                l.add(row("Fortsæt hvor du slap", Store.resumeList(), "Intet i gang endnu — start en film, så husker vi hvor du slap"));
                {
                    Row sv = new Row("Tekst-TV & tjenester");
                    sv.items.add(Item.action("teletext", "Tekst-TV", "Vejr · nyheder · sport", "T"));
                    sv.items.add(Item.action("guide", "TV-guide", "Programoversigt & påmindelser", "▦"));
                    sv.items.add(Item.action("summary", "Ugens TV", "Din uge i tal", "★"));
                    sv.items.add(Item.action("sleep", "Sov-timer: " + Alerts.sleepLabel(), "TV'et slukker selv", "☾"));
                    l.add(sv);
                }
                l.add(row("Senest sete kanaler", Store.liveHistory(), "Ingen kanaler set endnu — prøv LIVE TV"));
                l.add(async(t, "Aftenens bio · dagens udvalg", false, () -> Archive.daily(Archive.search(Q_FILM, "downloads desc", 120, "Aftenens bio", false), 14), "Ingen film i dag"));
                if (Plex.configured()) {
                    l.add(async(t, "Plex · Fortsæt", false, () -> Plex.items("/library/onDeck", "Fortsæt"), "Intet i gang på Plex"));
                    l.add(async(t, "Plex · Nyligt tilføjet", false, () -> Plex.items("/library/recentlyAdded?X-Plex-Container-Start=0&X-Plex-Container-Size=30", "Nyligt tilføjet"), "Intet nyt på Plex"));
                } else {
                    Row r = new Row("Dit eget bibliotek");
                    r.items.add(Item.action("plex_login", "Forbind Plex", "Log ind med kode", "P"));
                    l.add(r);
                }
                break;
            case T_LIVE:
                l.add(async(t, "RetroVision-kanaler", false, this::rvChannels, "Kanalerne kunne ikke planlægges"));
                if (!Store.kid()) l.add(endlessRow());
                if (Plex.configured() && !Store.kid()) l.add(async(t, "Plex TV · dine film og serier døgnet rundt", false, PlexTV::channels, "Ingen film- eller TV-biblioteker på din Plex"));
                if (!Store.kid() && Store.flag("dktv", true)) l.add(async(t, "DANISH TV · danske YouTube-kanaler døgnet rundt", false, () -> { List<Item> ch = DanishTV.channels(); if (YtApi.on()) ch.addAll(YtApi.channels()); return ch; }, "DANISH TV kunne ikke hentes fra YouTube lige nu"));
                l.add(asyncRows(t, "Kanaler", this::liveRows));
                Row src = new Row("Guide & kilde");
                src.items.add(Item.action("guide", "TV-guide", "Programoversigt", "▦"));
                src.items.add(Item.action("set_epg", "XMLTV-guide", Store.epg().isEmpty() ? (M3U.headerEpg.isEmpty() ? "Ikke sat" : "Fra playlisten") : host(Store.epg()), "⌚"));
                src.items.add(Item.action("set_m3u", "Skift M3U-playliste", host(Store.m3u()), "≡"));
                src.items.add(Item.action("reload_live", "Genindlæs kanaler", "Hent listen igen", "↻"));
                l.add(src);
                break;
            case T_VHS: {
                if (Plex.configured() && !Store.kid()) l.add(asyncRows(t, "Fra din Plex", this::plexShelves));
                Row shop = new Row("Butikken");
                shop.items.add(Item.action("search_vhs", "Søg i butikken", "Find en titel", "⌕"));
                shop.items.add(Item.action("about_vhs", "Sådan lejer du", "Gratis · 48 timer", "?"));
                l.add(shop);
                if (!Store.kid()) l.add(asyncRows(t, "Katalog · indlæser filmkataloget", this::catalogRows));
                l.add(async(t, "Personalets anbefaling · uge " + week(), true, this::weekly, "Ingen anbefaling i denne uge"));
                if (searchRow != null) l.add(searchRow);
                Row rent = row("Mine lejede bånd", Store.rentals(), "Ingen bånd lejet — find et på hylderne herunder");
                List<String> gone = Store.takeExpired();
                if (!gone.isEmpty()) v.toast("'" + gone.get(0) + "' blev afleveret efter 48 t · bøde: 0 kr. (vi er flinke)");
                rent.vhs = !Store.rentals().isEmpty();
                l.add(rent);
                l.add(async(t, "Gys & science fiction", true, arch("collection:SciFi_Horror", "downloads desc", 40, "Gys & Sci-Fi", true), "Hylden er tom"));
                l.add(async(t, "Film noir", true, arch("collection:Film_Noir", "downloads desc", 40, "Film noir", true), "Hylden er tom"));
                l.add(async(t, "Komedie", true, arch("collection:Comedy_Films", "downloads desc", 40, "Komedie", true), "Hylden er tom"));
                l.add(async(t, "Western", true, arch(Q_FILM + " AND subject:western", "downloads desc", 40, "Western", true), "Hylden er tom"));
                l.add(async(t, "Eventyr & action", true, arch(Q_FILM + " AND subject:(adventure OR action)", "downloads desc", 40, "Eventyr", true), "Hylden er tom"));
                l.add(async(t, "Tegnefilm", true, arch("collection:classic_cartoons", "downloads desc", 40, "Tegnefilm", true), "Hylden er tom"));
                break;
            }
            case T_FILM:
                l.add(async(t, "Mest sete klassikere", false, arch(Q_FILM, "downloads desc", 40, "Klassikere", false), "Ingen film"));
                l.add(async(t, "1930'erne", false, arch(Q_FILM + " AND year:[1930 TO 1939]", "downloads desc", 30, "1930'erne", false), "Ingen film"));
                l.add(async(t, "1940'erne", false, arch(Q_FILM + " AND year:[1940 TO 1949]", "downloads desc", 30, "1940'erne", false), "Ingen film"));
                l.add(async(t, "1950'erne", false, arch(Q_FILM + " AND year:[1950 TO 1959]", "downloads desc", 30, "1950'erne", false), "Ingen film"));
                l.add(async(t, "Nyt i arkivet", false, arch(Q_FILM, "addeddate desc", 30, "Nyt i arkivet", false), "Ingen film"));
                if (Plex.configured()) l.add(asyncRows(t, "Plex", () -> plexRows("movie")));
                l.add(localRow());
                break;
            case T_SERIES:
                if (Plex.configured()) l.add(asyncRows(t, "Plex", () -> plexRows("show")));
                l.add(async(t, "Klassisk TV", false, arch("collection:classic_tv", "downloads desc", 40, "Klassisk TV", false), "Ingen serier"));
                l.add(async(t, "Krimi & mysterier", false, arch("collection:classic_tv AND subject:(detective OR mystery OR crime)", "downloads desc", 30, "Krimi", false), "Ingen serier"));
                l.add(async(t, "Western-serier", false, arch("collection:classic_tv AND subject:western", "downloads desc", 30, "Western", false), "Ingen serier"));
                break;
            case T_MUSIC:
                l.add(async(t, "Musikvideoer", false, arch("subject:\"music video\"", "downloads desc", 40, "Musikvideoer", false), "Ingen musikvideoer fundet"));
                l.add(async(t, "Koncerter", false, arch("subject:concert AND collection:feature_films", "downloads desc", 30, "Koncerter", false), "Ingen koncerter fundet"));
                l.add(async(t, "Jazz & swing på film", false, arch("subject:(jazz OR swing) AND collection:(prelinger OR feature_films)", "downloads desc", 30, "Jazz", false), "Intet fundet"));
                break;
            case T_DOC:
                l.add(async(t, "Prelinger-arkivet", false, arch("collection:prelinger", "downloads desc", 40, "Prelinger", false), "Intet fundet"));
                l.add(async(t, "Dokumentarfilm", false, arch(Q_FILM + " AND subject:documentary", "downloads desc", 30, "Dokumentar", false), "Intet fundet"));
                l.add(async(t, "Rummet & videnskab", false, arch("collection:prelinger AND subject:(science OR space)", "downloads desc", 30, "Videnskab", false), "Intet fundet"));
                break;
            case T_ARCH:
                l.add(async(t, "TV-reklamer", false, arch("collection:classic_tv_commercials", "downloads desc", 40, "Reklamer", false), "Intet fundet"));
                l.add(async(t, "Ugerevyer & nyheder", false, arch("collection:prelinger AND subject:(newsreel OR news)", "downloads desc", 30, "Ugerevy", false), "Intet fundet"));
                l.add(async(t, "Retro-tegnefilm", false, arch("collection:classic_cartoons", "addeddate desc", 30, "Tegnefilm", false), "Intet fundet"));
                Row yt = new Row("Danske kanaler på YouTube · åbner YouTube-appen");
                yt.items.add(Item.action("yt:https://www.youtube.com/@sjourneydk", "Global Journeys", "København på gaden", "▶"));
                yt.items.add(Item.action("yt:https://www.youtube.com/@3405kmtilHolte", "BA. Dågæn", "Nordisk hverdagshumor", "▶"));
                yt.items.add(Item.action("yt:https://www.youtube.com/results?search_query=DR+arkiv", "DR-arkivet", "Søgning på YouTube", "⌕"));
                yt.items.add(Item.action("yt:https://www.youtube.com/results?search_query=TV+2+retro+danmark", "TV 2 retro", "Søgning på YouTube", "⌕"));
                yt.items.add(Item.action("yt:https://www.youtube.com/results?search_query=dansk+80er+musik", "Dansk 80'er-musik", "Søgning på YouTube", "♫"));
                l.add(yt);
                break;
            case T_DKYT: {
                Row top = new Row(YtApi.on() ? "DK YOUTUBE · endeløse kanaler" : "DK YOUTUBE · automatisk opdagelse");
                if (YtApi.on()) top.items.addAll(YtApi.channels());
                top.items.add(Item.action("yt_key", YtApi.on() ? "YouTube-nøgle: aktiv" : "Tilføj YouTube-nøgle", YtApi.on() ? "Skift eller fjern nøglen" : "Gratis · låser op for Trending DK og 10 kategorier", "▶"));
                top.items.add(Item.action("yt_add", "Tilføj dansk kanal", Store.found().size() + " kanaler opdaget · " + Store.ytUser().size() + " egne", "+"));
                top.items.add(Item.action("t100_search", "Søg i TOP 100", dkQuery.isEmpty() ? "Find en dansk kanal" : "Søgning: " + dkQuery, "⌕"));
                l.add(top);
                if (!dkQuery.isEmpty()) {
                    final String q = dkQuery.toLowerCase(Locale.ROOT);
                    l.add(async(t, "Søgning i TOP 100 · " + dkQuery, false, () -> { List<Item> r = new ArrayList<>(); for (Item c : Top100.get()) if ((c.title + " " + c.desc + " " + c.group).toLowerCase(Locale.ROOT).contains(q)) r.add(c); return r; }, "Ingen kanaler matcher \"" + dkQuery + "\""));
                }
                List<Item> rc = Store.recentChannels();
                if (!rc.isEmpty()) l.add(row("Senest sete kanaler", rc, ""));
                if (YtApi.on() || !Top100.cached().isEmpty()) {
                    l.add(async(t, "TOP 100 DANSK · flest abonnenter", false, Top100::get, "TOP 100 bygges · prøv igen om et minut"));
                    for (String[] c : Top100.CATS) {
                        final String cid = c[0];
                        l.add(async(t, "TOP 100 · " + c[1], false, () -> { List<Item> r = new ArrayList<>(); for (Item x : Top100.get()) if (cid.equals(x.genre)) r.add(x); return r; }, "Ingen kanaler i denne kategori endnu"));
                    }
                }
                if (YtApi.on()) {
                    for (String[] c : YtApi.CATS) { final String id = c[0]; l.add(async(t, c[1], false, () -> YtApi.list(id), "Intet fundet lige nu")); }
                    l.add(async(t, "Nye danske stemmer · mindre kanaler", false, () -> YtApi.list("rising"), "Ingen nye kanaler endnu"));
                }
                for (String th : DanishTV.THEMES) {
                    final String x = th;
                    l.add(async(t, th + " · danske kanaler", false, () -> { List<Item> p = DanishTV.pool(x); Collections.shuffle(p); return p; }, "Ingen videoer her endnu"));
                }
                break;
            }
            case T_KIDS:
                if (Plex.configured()) l.add(asyncRows(t, "Børn · fra din Plex", Plex::kidsShelves));
                l.add(async(t, "Tegnefilm", false, arch("collection:classic_cartoons", "downloads desc", 40, "Tegnefilm", false), "Ingen tegnefilm"));
                l.add(async(t, "Popeye & venner", false, arch("collection:classic_cartoons AND title:(popeye OR superman OR felix)", "downloads desc", 30, "Popeye", false), "Intet fundet"));
                l.add(async(t, "Børne-tv", false, arch("collection:classic_tv AND subject:(children OR kids OR puppet)", "downloads desc", 30, "Børne-tv", false), "Intet fundet"));
                break;
            case T_FAV: {
                List<List<Item>> later = Extras.later();                     // 2.3: favourites + REC tapes, sorted by where they stand
                for (int i : new int[]{1, 0, 2}) if (!later.get(i).isEmpty()) l.add(row("Se senere · " + Extras.STATUS[i], later.get(i), ""));
                List<Item> all = Store.favs();
                Map<String, List<Item>> by = new LinkedHashMap<>();
                for (Item it : all) {
                    String g = "live".equals(it.kind) ? "Kanaler" : "ytc".equals(it.kind) ? "YouTube-kanaler" : "plex".equals(it.kind) ? "Fra Plex" : it.vhs ? "Ønskeliste · VHS" : "Film & arkiv";
                    if (!by.containsKey(g)) by.put(g, new ArrayList<>());
                    by.get(g).add(it);
                }
                if (by.isEmpty()) l.add(row("Favoritter · " + Store.profileName(), new ArrayList<>(), "Tryk MENU på en titel og vælg ♥ for at gemme den her"));
                for (Map.Entry<String, List<Item>> e : by.entrySet()) {
                    Row r = row(e.getKey(), e.getValue(), "");
                    r.vhs = e.getKey().startsWith("Ønskeliste");
                    l.add(r);
                }
                {                                  // 1.18: real watch history (45 s or more), then channels
                    l.add(row("Historik · senest sete", Store.history(), "Historikken fyldes, når du har set noget i mindst 45 sekunder"));
                    if (!Store.liveHistory().isEmpty()) l.add(row("Historik · kanaler", Store.liveHistory(), ""));
                    if (!Store.recentChannels().isEmpty()) l.add(row("Historik · YouTube-kanaler", Store.recentChannels(), ""));
                }
                break;
            }
            case T_SET: {
                Row ai = new Row("AI-kontrolrum · RetroVisions hjerne");
                ai.items.add(Item.action("brain_brief", "Dagens briefing", "Nyt på Plex · Trending DK · din smag", "☀"));
                ai.items.add(Item.action("brain_plan", "Programoversigt", "Hvad Endeløs TV sender de næste timer", "▦"));
                ai.items.add(Item.action("brain_health", "Diagnostik & statistik", "Målte tal · API · hukommelse · nedbrud", "♥"));
                ai.items.add(Item.action("night_report", "Natkontrol", "Prøver alle kilder hver nat · se rapporten", "☾"));
                ai.items.add(Item.action("brain_insight", "Indsigt", Brain.tasteText(2), "◆"));
                ai.items.add(Item.action("brain_found", "Opdagelser", Store.foundCount() + " danske kanaler fundet", "✦"));
                ai.items.add(Item.action("brain_log", "Aktivitetslog", "Hvad hjernen har gjort", "≡"));
                ai.items.add(Item.action("brain_run", "Kør opdagelse nu", "Plex + Trending DK + TOP 100", "↻"));
                ai.items.add(Item.action("brain_unpin", "Fastgjorte: " + Brain.count(Brain.PIN), "OK = fjern alle", "★"));
                ai.items.add(Item.action("brain_unblock", "Blokerede: " + Brain.count(Brain.BLOCK), "OK = fjern alle blokeringer", "⊘"));
                ai.items.add(Item.action("brain_undead", "Hvilende kilder: " + Brain.count(Brain.DEAD), "Kommer selv tilbage · OK = nu", "✕"));
                ai.items.add(Item.action("brain_backup", "Tag backup nu", "Indstillinger, historik og læring", "⇩"));
                ai.items.add(Item.action("brain_restore", "Gendan backup", Backup.latest(this) == null ? "Ingen backup endnu" : Backup.latest(this).getName(), "⇧"));
                ai.items.add(Item.action("brain_reset", "Nulstil læring", "Glem din smag og start forfra", "⌫"));
                l.add(ai);
                Row a = new Row("Kilder");
                a.items.add(Item.action("set_m3u", "M3U-playliste", host(Store.m3u()), "≡"));
                a.items.add(Item.action("reload_live", "Genindlæs Live TV", liveState, "↻"));
                l.add(a);
                Row ad = new Row("Tilføjelser · addons (Stremio/Nuvio-protokollen)");
                List<String> au = Addons.urls();
                for (int i = 0; i < au.size(); i++) {
                    Addons.Addon ax = Addons.mem.get(au.get(i));
                    ad.items.add(Item.action("addon:" + i, ax == null ? host(au.get(i)) : ax.name, ax == null ? "OK = test eller fjern" : ax.resources(), "⧉"));
                }
                ad.items.add(Item.action("addon_add", "Tilføj addon", "Manifest-URL (…/manifest.json)", "+"));
                ad.items.add(Item.action("addon_test", "Test alle", au.size() + " installeret", "✓"));
                ad.items.add(Item.action("addon_reset", "Standard-addons", "Cinemeta + OpenSubtitles", "↺"));
                ad.items.add(Item.action("tmdb_key", Tmdb.on() ? "TMDB-nøgle: aktiv" : "TMDB-nøgle", Tmdb.on() ? "Skift eller fjern" : "Valgfri · gratis konto på themoviedb.org", "T"));
                l.add(ad);
                Row p = new Row("Plex Media Server");
                p.items.add(Item.action("plex_login", Plex.configured() ? "Log ind igen" : "Log ind med kode", "plex.tv/link", "P"));
                p.items.add(Item.action("plex_discover", "Find server", "På dit netværk", "⌖"));
                p.items.add(Item.action("plex_manual", "Manuel adresse", Store.plexBase().isEmpty() ? "Ikke sat" : host(Store.plexBase()), "✎"));
                if (Plex.configured()) p.items.add(Item.action("plex_logout", "Log ud af Plex", Store.plexName(), "⏻"));
                l.add(p);
                Row s = new Row("Billede & system");
                s.items.add(Item.action("toggle_crt", "CRT-scanlinjer: " + (Store.crt() ? "TIL" : "FRA"), "Analogt billedfilter", "▤"));
                s.items.add(Item.action("quality", "Ydelse: " + Q.name().toUpperCase(), "Fuld · Balanceret · Let (svage TV: Let)", "⚡"));
                s.items.add(Item.action("clear_history", "Ryd 'Fortsæt'", "Glem afspilningspositioner", "⌫"));
                s.items.add(Item.action("clear_rentals", "Aflever alle bånd", "Nulstil VHS-lån", "⏏"));
                s.items.add(Item.action("toggle_prev", "Live-forhåndsvisning: " + (Store.preview() ? "TIL" : "FRA"), "Kanalen spiller i den store skærm", "▶"));
                s.items.add(Item.action("sleep", "Sov-timer: " + Alerts.sleepLabel(), "TV'et slukker selv", "☾"));
                s.items.add(Item.action("tvhome", "Android TV-hjem", TvHome.status, "⌂"));
                s.items.add(Item.action("about", "Om RetroVision", "Version 2.4.0", "i"));
                l.add(s);
                Row tr = new Row("Tema · udseende");
                String[] glyph = {"RV", "❄", "⬡", "✦", "★"};
                String[] what = {"Det originale RetroVision-look", "Is, frost og nødlys", "Grøn skærm og advarselsstriber", "Julelys, kristtorn og sne", "Pergament, træ og sheriffstjerne"};
                for (int i = 0; i < Theme.ALL.length; i++)
                    tr.items.add(Item.action("theme:" + i, (Store.theme() == i ? "✓ " : "") + Theme.ALL[i].name, what[i], glyph[i]));
                tr.items.add(0, Item.action("tg:cinema", "Biograf-layout: " + (Store.flag("cinema", true) ? "TIL" : "FRA"), "Fuldskærm + sidemenu · FRA = klassisk menu", "▣"));
                tr.items.add(1, Item.action("tg:ticker", "Infobånd: " + (Store.flag("ticker", true) ? "TIL" : "FRA"), "Vejr og gode nyheder øverst på Hjem", "≋"));
                tr.items.add(2, Item.action("tg:ambient", "Pauseskærm med billeder: " + (Store.flag("ambient", true) ? "TIL" : "FRA"), "Filmbilleder når TV'et står stille", "▨"));
                tr.items.add(3, Item.action("tg:en", "Language: " + (Store.flag("en", false) ? "English" : "Dansk"), "Menu, hylder og knapper", "EN"));
                tr.items.add(4, Item.action("tg:calm", "Rolige bevægelser: " + (Store.flag("calm", false) ? "TIL" : "FRA"), "Menuen skifter uden glid og overgange", "◦"));
                tr.items.add(1, Item.action("toggle_crt", "VHS/CRT-linjer: " + (Store.crt() ? "TIL" : "FRA"), "Scanlinjer over billedet", "≡"));
                l.add(tr);
                Row en = new Row("Endeløs TV & DANISH TV");
                en.items.add(Item.action("tg:auto_endless", "Tænd i Endeløs TV: " + (Store.flag("auto_endless", false) ? "TIL" : "FRA"), "Appen starter direkte på kanal 499", "∞"));
                en.items.add(Item.action("tg:yt_mix", "DANISH TV i Endeløs TV: " + (Store.flag("yt_mix", true) ? "TIL" : "FRA"), "Bland YouTube-videoer ind", "▶"));
                en.items.add(Item.action("tg:tv_mix", "Live TV & RV i Endeløs TV: " + (Store.flag("tv_mix", true) ? "TIL" : "FRA"), "M3U-kanaler og RV1–RV3", "TV"));
                en.items.add(Item.action("tg:dktv", "DANISH TV-kanaler: " + (Store.flag("dktv", true) ? "VIS" : "SKJUL"), "Under LIVE TV", "DK"));
                en.items.add(Item.action("tg:bug", "Kanallogo i hjørnet: " + (Store.flag("bug", true) ? "TIL" : "FRA"), "Som på gammelt TV", "RV"));
                en.items.add(Item.action("tg:resume", "Fortsæt hvor du slap: " + (Store.resumeOn() ? "TIL" : "FRA"), "Film, Plex og arkiv", "⏯"));
                en.items.add(Item.action("yt_add", "Tilføj YouTube-kanal", Store.ytUser().size() + " egne kanaler", "+"));
                if (!Store.ytUser().isEmpty()) en.items.add(Item.action("yt_clear", "Fjern egne YouTube-kanaler", "Behold de indbyggede", "⌫"));
                en.items.add(Item.action("endless_reset", "Nulstil Endeløs TV", "Glem historik og scan Plex igen", "↻"));
                l.add(en);
                l.add(profileRow());
                Row r2 = new Row("Fjernbetjening & guide");
                r2.items.add(Item.action("remote_info", "Telefon-fjernbetjening", Remote.url().isEmpty() ? "Starter…" : Remote.url(), "☎"));
                r2.items.add(Item.action("set_epg", "XMLTV-guide", Epg.status, "⌚"));
                r2.items.add(Item.action("set_pin", "Børnelås-PIN", Store.pin().isEmpty() ? "Ikke sat" : "Sat · 4 cifre", "🔒"));
                r2.items.add(Item.action("kid_limit", "Børnetid pr. dag: " + (Store.kidLimit() == 0 ? "Fri" : Store.kidLimit() + " min"), "Gælder børneprofiler", "⏱"));
                l.add(r2);
                break;
            }
        }
        publish(t);
    }

    static String host(String url) {
        try { return new java.net.URL(url).getHost(); } catch (Exception e) { return url; }
    }

    List<Row> liveRows() throws Exception {
        List<Item> ch;
        try { ch = M3U.load(Store.m3u()); } catch (Exception e) {
            h.post(() -> liveState = "fejl: " + e.getMessage());
            throw e;
        }
        final List<Item> fch = ch;
        h.post(() -> { channels = fch; GuideActivity.live = fch; liveState = fch.size() + " kanaler" + (M3U.fromCache ? " (gemt kopi · offline)" : ""); v.invalidate(); loadEpg(false); });
        Map<String, List<Item>> by = new LinkedHashMap<>();
        for (Item it : ch) { if (!by.containsKey(it.group)) by.put(it.group, new ArrayList<>()); by.get(it.group).add(it); }
        List<Map.Entry<String, List<Item>>> groups = new ArrayList<>(by.entrySet());
        groups.sort((a, b) -> b.getValue().size() - a.getValue().size());
        List<Row> rows = new ArrayList<>();
        Row all = new Row("Alle kanaler · " + ch.size());
        all.items.addAll(ch.subList(0, Math.min(250, ch.size())));
        if (ch.isEmpty()) all.items.add(Item.msg("Playlisten er tom", "", ""));
        rows.add(all);
        for (int i = 0; i < groups.size() && i < 10 && groups.size() > 1; i++) {
            Row r = new Row(groups.get(i).getKey());
            r.items.addAll(groups.get(i).getValue().subList(0, Math.min(120, groups.get(i).getValue().size())));
            rows.add(r);
        }
        return rows;
    }

    /** The user's own Plex films as tapes: one shelf with the newest, then the whole collection A–Å. */
    /** Plex in the video store: newest films and series face-out on the top shelf, then each library A–Å on spines. */
    List<Row> plexShelves() throws Exception {
        List<Row> out = new ArrayList<>(), libs = new ArrayList<>();
        List<List<Item>> fresh = new ArrayList<>();
        int n = 0;
        for (String[] s : Plex.sections()) {
            boolean show = "show".equals(s[2]);
            if ((!"movie".equals(s[2]) && !show) || n++ >= 4) continue;
            String base = "/library/sections/" + s[0] + "/all?type=" + (show ? 2 : 1) + "&X-Plex-Container-Start=0&X-Plex-Container-Size=";
            List<Item> nw = Plex.items(base + "24&sort=addedAt:desc", "Plex · " + s[1], true);
            if (nw.isEmpty()) continue;
            fresh.add(nw);
            List<Item> all = Plex.items(base + "200&sort=titleSort", "Plex · " + s[1], true);
            if (!all.isEmpty()) { Row a = new Row(s[1] + " A–Å (Plex)"); a.vhs = true; a.items.addAll(all); libs.add(a); }
        }
        Row top = new Row("Nyt i videobutikken · fra din Plex");
        top.vhs = true; top.face = true;
        for (int i = 0; top.items.size() < 40; i++) {                     // films and series taking turns
            boolean any = false;
            for (List<Item> l : fresh) if (i < l.size()) { top.items.add(l.get(i)); any = true; }
            if (!any) break;
        }
        if (!top.items.isEmpty()) out.add(top);
        out.addAll(libs);
        if (out.isEmpty()) { Row e = new Row("Fra din Plex"); e.items.add(Item.msg("Ingen film eller serier på din Plex-server", "", "")); out.add(e); }
        return out;
    }

    List<Row> plexRows(String type) throws Exception {
        List<Row> out = new ArrayList<>();
        int n = 0;
        for (String[] s : Plex.sections()) {
            if (!type.equals(s[2]) || n++ >= 4) continue;
            Row r = new Row("Plex · " + s[1]);
            List<Item> it = Plex.items("/library/sections/" + s[0] + "/all?sort=addedAt:desc&X-Plex-Container-Start=0&X-Plex-Container-Size=80", s[1]);
            if (it.isEmpty()) r.items.add(Item.msg("Biblioteket er tomt", "", "")); else r.items.addAll(it);
            out.add(r);
        }
        return out;
    }

    void refreshRentals() {
        for (int i = 0; i < data[T_VHS].size(); i++) {
            if (data[T_VHS].get(i).title.equals("Mine lejede bånd")) {
                Row r = row("Mine lejede bånd", Store.rentals(), "Ingen bånd lejet — find et på hylderne herunder");
                r.vhs = !Store.rentals().isEmpty();
                data[T_VHS].set(i, r);
                publish(T_VHS);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ actions
    @Override public void onActivate(Item it) {
        switch (it.kind) {
            case "msg":
                if (it.action.startsWith("retry:")) { int t = Integer.parseInt(it.action.substring(6)); Plex.gate.ok(); load(t); v.toast("Prøver igen…"); }
                else if (!it.action.isEmpty()) doAction(it.action);
                break;
            case "action": doAction(it.action); break;
            case "stm": stmDetails(it); break;
            case "ytc": {                                                  // a TOP 100 channel: its videos, whole, as a TV channel
                Store.pushRecentChannel(it);
                Endless.once = null;
                Item ch = DanishTV.chan("yt:c:" + it.id, it.title, it.num > 0 ? 700 + it.num : 700, it.sub, it.img);
                play(single(ch), 0);
                break;
            }
            case "yt": {                                                   // one Danish video; its channel carries on with more like it
                Endless.once = it;
                String mode = it.url.startsWith("yt:") ? it.url : "yt:" + it.group;
                Item ch = DanishTV.chan(mode, "DK YOUTUBE · " + it.group, 619, it.studio, it.img);
                play(single(ch), 0);
                break;
            }
            case "local": play(single(it), 0); break;
            case "rvch": {
                Row r = v.curRow();
                List<Item> list = new ArrayList<>();
                int idx = 0;
                if (r != null) for (Item x : r.items) { if ("rvch".equals(x.kind)) { if (x == it) idx = list.size(); list.add(x); } }
                if (list.isEmpty()) list.add(it);
                play(list, idx);
                break;
            }
            case "inf": case "ytch": {
                Row r = v.curRow();
                List<Item> list = new ArrayList<>();
                int idx = 0;
                if (r != null) for (Item x : r.items) { if ("inf".equals(x.kind) || "ytch".equals(x.kind)) { if (x == it) idx = list.size(); list.add(x); } }
                if (list.isEmpty()) list.add(it);
                play(list, idx);
                break;
            }
            case "pxch": {
                Row r = v.curRow();
                List<Item> list = new ArrayList<>();
                int idx = 0;
                if (r != null) for (Item x : r.items) { if ("pxch".equals(x.kind)) { if (x == it) idx = list.size(); list.add(x); } }
                if (list.isEmpty()) list.add(it);
                play(list, idx);
                break;
            }
            case "live": {
                Row r = v.curRow();
                List<Item> list = new ArrayList<>();
                int idx = 0;
                if (r != null) for (Item x : r.items) { if ("live".equals(x.kind)) { if (x == it) idx = list.size(); list.add(x); } }
                if (list.isEmpty()) list.add(it);
                play(list, idx);
                break;
            }
            case "arch":
                if (it.vhs && Store.rentLeft(it) <= 0) onDetails(it);
                else play(single(it), 0);
                break;
            case "plex":
                if (it.vhs && Store.rentLeft(it) <= 0) onDetails(it);
                else if ("show".equals(it.plexType)) episodes(it);
                else play(single(it), 0);
                break;
        }
    }

    static List<Item> single(Item it) { List<Item> l = new ArrayList<>(); l.add(it); return l; }

    void play(List<Item> list, int idx) { PlayerActivity.start(this, list, idx); }

    void episodes(Item show) {
        int t = v.tab;
        Row r = async(t, "Episoder · " + show.title, false, () -> Plex.items("/library/metadata/" + show.id + "/allLeaves", show.title), "Ingen episoder");
        data[t].add(0, r);
        publish(t);
        v.focusRow(t, 0);
    }

    @Override public void onDetails(Item it) {
        if ("msg".equals(it.kind) || "action".equals(it.kind)) { onActivate(it); return; }
        if ("stm".equals(it.kind)) { stmDetails(it); return; }
        List<String> b = new ArrayList<>();
        String note = "";
        String fav = Store.isFav(it) ? "FJERN FAVORIT" : it.vhs ? "♥ ØNSKELISTE" : "♥ FAVORIT";
        if (it.tape()) {
            long left = Store.rentLeft(it);
            if (left > 0) {
                b.add("AFSPIL"); b.add("SPOL TILBAGE & AFLEVER");
                note = "Udlejet til dig · " + Math.max(1, left / 3_600_000L) + " timer tilbage";
            } else {
                b.add("LEJ BÅNDET");
                note = "Ledig på hylden · gratis leje i 48 timer";
            }
            b.add("VEND KASSETTEN");
            if ("Ugens film".equals(it.group)) note = staffNote() + "  ·  " + note;
        } else if ("rvch".equals(it.kind)) {
            b.add("SE KANAL"); b.add("TV-GUIDE"); b.add("LUK");
            v.openOverlay(it, b, rvNote(it));
            return;
        } else if ("inf".equals(it.kind) || "ytch".equals(it.kind)) {
            b.add("SE KANAL"); b.add("LUK");
            v.openOverlay(it, b, "inf".equals(it.kind) ? "Plex, DANISH TV, live TV og RetroVision — et tilfældigt sted · [▲ ▼ / CH] nyt indhold · [▶] næste" : "Offentlige videoer fra officielle danske YouTube-kanaler · afspilles med YouTubes egen afspiller");
            return;
        } else if ("pxch".equals(it.kind)) {
            b.add("SE KANAL"); b.add("TV-GUIDE"); b.add("LUK");
            List<Schedule.Slot> nx = PlexTV.peek(it.id, System.currentTimeMillis(), 2);
            v.openOverlay(it, b, nx.isEmpty() ? "Kanal " + it.num + " · Plex · døgnet rundt" : "Nu: " + nx.get(0).it.title + (nx.size() > 1 ? "  ·  Kl. " + hm(nx.get(1).start) + ": " + nx.get(1).it.title : ""));
            return;
        } else if ("live".equals(it.kind)) {
            b.add("SE KANAL");
            if (Epg.keyFor(it) != null) b.add("TV-GUIDE");
            note = "Kanal " + it.num + " · " + it.group + " · " + host(it.url);
        } else if ("plex".equals(it.kind) && "show".equals(it.plexType)) {
            b.add("EPISODER");
        } else {
            b.add("AFSPIL");
            long pos = Store.resumePos(it);
            if (pos == 0 && "plex".equals(it.kind)) pos = it.offset;
            if (pos > 0) { b.add("START FORFRA"); note = "Fortsætter fra " + RetroView.time(pos); }
        }
        if (!it.tape() && ("yt".equals(it.kind) || "ytc".equals(it.kind) || "plex".equals(it.kind) || "arch".equals(it.kind))) {
            b.add(Brain.pinned(it) ? "LØSN" : "FASTGØR");
            b.add(Brain.blocked(it) ? "FJERN BLOKERING" : "BLOKÉR");
        }
        b.add(fav);
        b.add("LUK");
        v.openOverlay(it, b, note);
    }

    @Override public void onButton(String b, Item it) {
        if ("KØR KONTROL NU".equals(b)) { v.closeOverlay(); doAction("night_run"); return; }
        if (stmSrc.containsKey(b)) {
            Item src = stmSrc.get(b);
            v.closeOverlay();
            if ("plex".equals(src.kind) && "show".equals(src.plexType)) episodes(src);
            else if ("yt".equals(src.kind)) { Endless.once = src; play(single(DanishTV.chan(YtApi.on() ? "yt:@trend" : "yt:all", src.title, 619, "", src.img)), 0); }
            else play(single(src), 0);
            return;
        }
        if (it != null && it.action.startsWith("addon:")) {
            int i = Integer.parseInt(it.action.substring(6));
            List<String> us = Addons.urls();
            if (i >= us.size()) { v.closeOverlay(); return; }
            final String url = us.get(i);
            if ("TEST FORBINDELSE".equals(b)) { v.toast("Tester " + host(url) + "…"); Net.IO.execute(() -> { String r = Addons.test(url); h.post(() -> v.openOverlay(it, Arrays.asList("TEST FORBINDELSE", "FJERN ADDON", "LUK"), r)); }); return; }
            if ("FJERN ADDON".equals(b)) { Addons.remove(url); v.closeOverlay(); v.toast("Addon fjernet"); loaded[T_VHS] = false; load(T_SET); return; }
        }
        switch (b) {
            case "LUK": v.closeOverlay(); break;
            case "GENDAN NU": {
                v.closeOverlay();
                java.io.File f = Backup.latest(this);
                if (f != null) try { int n = Backup.restore(this, f); v.toast("Gendannet: " + n + " indstillinger · genstarter"); h.postDelayed(this::recreate, 1500); } catch (Exception e) { v.toast("Gendannelse fejlede: " + e.getMessage()); }
                break;
            }
            case "FASTGØR": case "LØSN":
                v.toast(Brain.toggle(Brain.PIN, it) ? "Fastgjort · vises oftere i Endeløs TV" : "Ikke længere fastgjort");
                v.closeOverlay(); break;
            case "BLOKÉR": case "FJERN BLOKERING":
                v.toast(Brain.toggle(Brain.BLOCK, it) ? "Blokeret · vises aldrig i Endeløs TV" : "Blokering fjernet");
                v.closeOverlay(); break;
            case "AFSPIL": case "SE KANAL": v.closeOverlay(); if (it.vhs && "show".equals(it.plexType)) episodes(it); else if (it.vhs) play(single(it), 0); else onActivate(it); break;
            case "START FORFRA": v.closeOverlay(); Store.clearResume(it); it.offset = 0; play(single(it), 0); break;
            case "EPISODER": v.closeOverlay(); episodes(it); break;
            case "LEJ BÅNDET":
                Store.rent(it); refreshRentals(); v.toast("Båndet er dit i 48 timer · god fornøjelse"); onDetails(it); break;
            case "SPOL TILBAGE & AFLEVER":
                v.closeOverlay();
                v.rewind(it, () -> { Store.returnTape(it); Store.clearResume(it); refreshRentals(); v.toast("Spolet tilbage og afleveret · tak!"); });
                break;
            case "VEND KASSETTEN": v.ovBack = !v.ovBack; v.invalidate(); break;
            case "TV-GUIDE": v.closeOverlay(); openGuide(); break;
            case "♥ FAVORIT": case "♥ ØNSKELISTE": case "FJERN FAVORIT": {
                boolean now = Store.toggleFav(it);
                loaded[T_FAV] = false;
                v.toast(now ? "Gemt i favoritter" : "Fjernet fra favoritter");
                int keep = v.ovFocus;
                onDetails(it);
                v.ovFocus = keep;
                break;
            }
            case "OK": v.closeOverlay(); break;
            case "LUK RETROVISION": finish(); break;
            case "PRØV NORMALT IGEN": Health.normal(); v.closeOverlay(); recreate(); break;
            case "SYSTEMSTATUS": v.closeOverlay(); doAction("health"); break;
            case "BLIV HER": v.closeOverlay(); break;
            case "SKIFT PROFIL": v.ovLocked = false; v.closeOverlay(); pickProfile(); break;
            case "SLET PROFIL": v.closeOverlay(); Store.removeProfile(it.id.substring(5)); applyProfile("Profil slettet"); break;
            default:
                if ("profiles".equals(it.id)) {
                    org.json.JSONObject pr = Store.profiles().optJSONObject(v.ovFocus);
                    v.closeOverlay();
                    if (pr != null) switchProfile(pr.optString("id"));
                }
                break;
        }
    }

    void doAction(String a) {
        if (a.startsWith("nav:")) { String[] p = a.split(":", 3); navTo(Integer.parseInt(p[1]), p.length > 2 ? p[2] : ""); return; }
        switch (a) {
            case "set_m3u":
                input("M3U-playliste", "https://…/playlist.m3u", Store.m3u(), s -> {
                    if (s.isEmpty()) s = Store.DEF_M3U;
                    Store.setM3u(s); load(T_LIVE); if (loaded[T_SET]) load(T_SET); v.toast("Playliste gemt · indlæser kanaler");
                });
                break;
            case "reload_live": load(T_LIVE); v.toast("Indlæser kanaler…"); break;
            case "guide": openGuide(); break;
            case "teletext": openTeletext(100); break;
            case "summary": {
                StringBuilder b = new StringBuilder();
                for (String x : weekLines()) b.append(x).append(" · ");
                v.openOverlay(info("Ugens TV", "Uge " + week() + " · " + Store.profileName(), b.toString()), Arrays.asList("OK"), "");
                break;
            }
            case "sleep": { int m = Alerts.cycleSleep(); v.toast(m == 0 ? "Sov-timer slået fra" : "TV'et slukker om " + m + " min"); load(v.tab); break; }
            case "toggle_prev": Store.setPreview(!Store.preview()); if (!Store.preview()) stopPreview(); load(T_SET); break;
            case "tg:cinema": {
                boolean on = !Store.flag("cinema", true);
                Store.setFlag("cinema", on);
                v.setCinema(on);
                v.toast(on ? "Biograf-layout · VENSTRE åbner menuen" : "Klassisk RetroVision-menu");
                load(T_SET);
                break;
            }
            case "endless": play(endlessList(), 0); break;
            case "yvonne": case "yvonne:0": case "yvonne:1": case "yvonne:2": case "yvonne:3": case "yvonne:4": case "yvonne:5":
                v.yv.tab = v.yv.cur = a.length() > 7 ? a.charAt(7) - '0' : 0; v.yv.query = ""; v.yv.show(); break;
            case "brain_open": v.setTab(T_SET); load(T_SET); v.focusRow(T_SET, 0); break;
            case "adult": openAdult(); break;
            case "health": startActivity(new Intent(this, HealthActivity.class)); break;
            case "search_all":
                searchBox("Søg i RetroVision", "Film, serie, kanal eller emne · tom = ryd søgning", homeQuery, val -> {
                    homeQuery = val.trim();
                    loaded[T_NOW] = false;
                    v.setTab(T_NOW); load(T_NOW);
                    if (!homeQuery.isEmpty()) v.focusRow(T_NOW, 0);
                });
                break;
            case "tg:auto_endless": case "tg:yt_mix": case "tg:tv_mix": case "tg:dktv": case "tg:bug": case "tg:resume": case "tg:ticker": case "tg:ambient": case "tg:en": case "tg:calm": {
                String k = a.substring(3);
                boolean def = !"auto_endless".equals(k) && !"en".equals(k) && !"calm".equals(k);
                Store.setFlag(k, !Store.flag(k, def));
                L.en = Store.flag("en", false); Q.readCalm(this);
                loaded[T_LIVE] = false;
                load(T_SET);
                break;
            }
            case "yt_add":
                input("Tilføj YouTube-kanal", "Kanal-ID (UC…) eller youtube.com/channel/UC…", "", val -> {
                    String id = DanishTV.parseId(val);
                    if (id == null) { v.toast("Det ligner ikke et kanal-ID · find det under Del → Kopiér kanal-ID på YouTube"); return; }
                    Net.IO.execute(() -> {
                        String msg;
                        try {
                            List<Item> f = DanishTV.feed(id, "Mine kanaler");
                            Store.addYt(id);
                            msg = "Tilføjet: " + DanishTV.names.get(id) + " · " + f.size() + " videoer";
                        } catch (Exception e) { msg = "Kanalen svarer ikke · tjek ID'et"; }
                        final String m = msg;
                        h.post(() -> { v.toast(m); loaded[T_LIVE] = false; load(T_SET); });
                    });
                });
                break;
            case "theme:0": case "theme:1": case "theme:2": case "theme:3": case "theme:4": {
                int id = a.charAt(6) - '0';
                Store.setTheme(id);
                v.setTheme(id);
                load(T_SET);
                v.toast("Tema: " + Theme.ALL[id].name);
                break;
            }
            case "brain_brief": {
                String b0 = Store.s("brain_brief", "");
                v.openOverlay(info("Dagens briefing", "AI-KONTROLRUM", b0.isEmpty() ? "Briefingen skrives ved den daglige kørsel · vælg 'Kør opdagelse nu'" : b0), Arrays.asList("OK"), "");
                break;
            }
            case "brain_health": Net.IO.execute(() -> { String hs = Hunter.health(this); h.post(() -> v.openOverlay(info("Diagnostik & statistik", "AI-KONTROLRUM", hs), Arrays.asList("OK"), "")); }); break;
            case "night_report": {
                String nr = Store.s("night_report", "");
                v.openOverlay(info("Natkontrol", "AI-KONTROLRUM", nr.isEmpty() ? "Der er ingen rapport endnu. Kontrollen kører hver nat fra kl. 03.30, når TV'et har strøm og net." : nr), Arrays.asList("KØR KONTROL NU", "LUK"), "");
                break;
            }
            case "saver_now": v.saver = true; v.saverAt = android.os.SystemClock.uptimeMillis(); v.ambient(); v.invalidate(); break;   // test hook
            case "extras_log": Net.IO.execute(() -> {                         // test hook: what the day/evening shelves hold right now
                try {
                    StringBuilder x = new StringBuilder("opdagelser:"); for (Item i : Extras.daily(this)) x.append(" [").append(i.kind).append("] ").append(i.title).append(";");
                    Remote.log(x.toString());
                    x = new StringBuilder("i aften:"); for (Item i : Extras.tonight(this)) x.append(" ").append(i.title).append(";");
                    Remote.log(x.toString());
                    List<List<Item>> q = Extras.later(); Remote.log("se senere: ikke startet " + q.get(0).size() + " · i gang " + q.get(1).size() + " · åbnet før " + q.get(2).size());
                } catch (Exception e) { Remote.log("extras: " + e); } }); break;
            case "night_run":
                v.toast("Prøver kilderne… det tager op til et par minutter");
                new Thread(() -> { String nr = NightJob.run(getApplicationContext()); h.post(() -> { if (!isFinishing()) v.openOverlay(info("Natkontrol", "AI-KONTROLRUM", nr), Arrays.asList("LUK"), ""); }); }).start();
                break;
            case "brain_insight":
                v.openOverlay(info("Indsigt", "AI-KONTROLRUM", "DIN SMAG: " + Brain.tasteText(6) + "\n\nEFTER TID PÅ DØGNET:\n" + Brain.daypartText()
                        + "\nHVILENDE KILDER (kommer selv tilbage):\n" + Brain.restingText(6)), Arrays.asList("OK"), "");
                break;
            case "brain_found":
                v.openOverlay(info("Opdagelser", "AI-KONTROLRUM", "SIDSTE 24 TIMER: " + Hunter.discoveries(8, 86_400_000L) + "\n\nSIDSTE 7 DAGE: " + Hunter.discoveries(12, 7L * 86_400_000L)
                        + "\n\nI ALT: " + Store.foundCount() + " danske kanaler opdaget · " + Top100.status), Arrays.asList("OK"), "");
                break;
            case "brain_plan": {
                v.toast("Lægger programmet…");
                Net.IO.execute(() -> { String pt = planText(); h.post(() -> v.openOverlay(info("Programoversigt", "ENDELØS TV · DET SENDES", pt), Arrays.asList("OK"), "")); });
                break;
            }
            case "brain_backup": Net.IO.execute(() -> { java.io.File f = Backup.write(this, "manuel"); h.post(() -> v.toast(f == null ? "Backup fejlede" : "Backup gemt: " + f.getName())); }); break;
            case "brain_restore": {
                java.io.File f = Backup.latest(this);
                if (f == null) { v.toast("Ingen backup fundet"); break; }
                Item r = info("Gendan backup", "AI-KONTROLRUM", "Gendan indstillinger, favoritter, historik og læring fra " + f.getName() + "? Nuværende Plex-login og YouTube-nøgle bevares.");
                v.openOverlay(r, Arrays.asList("GENDAN NU", "LUK"), "");
                break;
            }
            case "brain_taste": v.openOverlay(info("Din smag", "AI-KONTROLRUM", "Hjernen lærer af hvad du ser: minutter tæller op, at zappe væk inden 45 sekunder tæller ned, og alt glemmes langsomt (3 % om dagen).\n\n" + Brain.tasteText(8)), Arrays.asList("OK"), ""); break;
            case "brain_log": v.openOverlay(info("Aktivitetslog", "AI-KONTROLRUM", Brain.logText(12)), Arrays.asList("OK"), ""); break;
            case "brain_run": Hunter.runNow(this); v.toast("Opdagelse kører i baggrunden · se Aktivitetslog"); break;
            case "brain_unpin": Brain.clear(Brain.PIN); v.toast("Alle fastgørelser fjernet"); load(T_SET); break;
            case "brain_unblock": Brain.clear(Brain.BLOCK); v.toast("Alle blokeringer fjernet"); load(T_SET); break;
            case "brain_undead": Brain.clear(Brain.DEAD); v.toast("Fjernede kilder får en chance til"); load(T_SET); break;
            case "brain_reset": Brain.clear(Brain.TASTE); v.toast("Læringen er nulstillet"); load(T_SET); break;
            case "t100_search":
                input("Søg i TOP 100 DANSK", "Navn, emne eller kategori · tom = ryd søgning", dkQuery, val -> {
                    dkQuery = val.trim(); loaded[T_DKYT] = false; load(T_DKYT);
                    if (!dkQuery.isEmpty()) v.focusRow(T_DKYT, 1);
                });
                break;
            case "yt_key":
                input("YouTube API-nøgle", "Gratis nøgle fra console.cloud.google.com (YouTube Data API v3) · tom = fjern", "", val -> {
                    String k = val.trim();
                    if (!k.isEmpty() && !k.startsWith("AIza")) { v.toast("Det ligner ikke en YouTube API-nøgle (begynder med AIza…)"); return; }
                    Store.setYtKey(k); YtApi.mem.clear();
                    loaded[T_DKYT] = false; loaded[T_LIVE] = false; load(T_DKYT);
                    v.toast(k.isEmpty() ? "YouTube-nøgle fjernet" : "Nøgle gemt · henter dansk YouTube…");
                });
                break;
            case "yt_clear": Store.clearYtUser(); loaded[T_LIVE] = false; v.toast("Egne YouTube-kanaler fjernet"); load(T_SET); break;
            case "endless_reset": Store.clearRecent(); Store.clearBadCodecs(); Endless.forget(this); v.toast("Endeløs TV nulstillet · Plex scannes ved næste start"); break;
            case "tvhome": TvHome.lastRun = 0; Net.IO.execute(() -> { try { TvHome.update(this, rvChannels(), Store.resumeList()); } catch (Exception ignored) { } h.post(() -> { v.toast("Android TV-hjem: " + TvHome.status); load(T_SET); }); }); break;
            case "kid_limit": {
                int[] steps = {0, 30, 60, 90, 120};
                int cur = Store.kidLimit(), next = 0;
                for (int st : steps) if (st > cur) { next = st; break; }
                Store.setKidLimit(next);
                load(T_SET);
                v.toast(next == 0 ? "Børnetid: fri" : "Børnetid: " + next + " min om dagen");
                break;
            }
            case "set_epg":
                input("XMLTV-guide (.xml eller .xml.gz)", "https://…/guide.xml.gz", Store.epg(), u -> { Store.setEpg(u); loadEpg(true); if (loaded[T_SET]) load(T_SET); });
                break;
            case "set_pin":
                input("Børnelås-PIN (4 cifre, tom = ingen lås)", "1234", "", u -> {
                    if (!u.isEmpty() && !u.matches("\\d{4}")) { v.toast("PIN skal være 4 cifre"); return; }
                    Store.setPin(u); load(T_SET); v.toast(u.isEmpty() ? "Børnelås slået fra" : "Børnelås-PIN gemt");
                });
                break;
            case "new_profile": case "new_kid": {
                boolean kid = a.equals("new_kid");
                input(kid ? "Navn på børneprofil" : "Navn på ny profil", kid ? "fx Emma" : "fx Gæst", "", n -> {
                    if (n.isEmpty()) return;
                    Store.addProfile(n, kid); load(T_SET); v.toast("Profil oprettet: " + n);
                });
                break;
            }
            case "remote_info":
                v.openOverlay(info("Telefon-fjernbetjening", Remote.url(),
                        "Åbn adressen i browseren på din telefon (samme Wi-Fi). Du får piletaster, OK, tilbage, kanal op/ned, farveknapper og et tekstfelt, så du kan skrive søgninger og adresser fra telefonen. Den virker kun mens RetroVision er åben."), Arrays.asList("OK"), Remote.url());
                break;
            case "perm_video":
                if (Build.VERSION.SDK_INT >= 23) requestPermissions(new String[]{videoPerm()}, 7);
                break;
            case "plex_login": plexPin(); break;
            case "plex_discover": discover(); break;
            case "addon_add":
                input("Tilføj addon", "Manifest-URL, fx https://…/manifest.json · kun lovlige kilder", "", val -> {
                    if (val.trim().isEmpty()) return;
                    v.toast("Henter manifest…");
                    Net.IO.execute(() -> {
                        String msg;
                        try { Addons.Addon ax = Addons.install(val); msg = "Installeret: " + ax.name + " · " + ax.resources(); }
                        catch (Exception e) { msg = "Kunne ikke installere: " + (e.getMessage() == null ? "ukendt fejl" : e.getMessage()); }
                        final String m = msg;
                        h.post(() -> { v.toast(m); loaded[T_VHS] = false; load(T_SET); });
                    });
                });
                break;
            case "addon_test":
                v.toast("Tester alle addons…");
                Net.IO.execute(() -> {
                    StringBuilder sb = new StringBuilder();
                    for (String u : Addons.urls()) sb.append(host(u)).append(": ").append(Addons.test(u)).append("\n\n");
                    String r = sb.toString();
                    h.post(() -> { v.openOverlay(info("Test af addons", "TILFØJELSER", r), Arrays.asList("OK"), ""); load(T_SET); });
                });
                break;
            case "addon_reset": Store.put("addons", ""); Addons.mem.clear(); loaded[T_VHS] = false; load(T_SET); v.toast("Standard-addons gendannet"); break;
            case "tmdb_key":
                input("TMDB-nøgle", "API-nøgle (v3) eller læse-token (v4) fra themoviedb.org · tom = fjern", "", val -> {
                    Store.put("tmdbkey", val.trim()); loaded[T_VHS] = false; load(T_SET);
                    v.toast(val.trim().isEmpty() ? "TMDB slået fra" : "TMDB-nøgle gemt · hylder i VHS-butikken");
                });
                break;
            case "plex_manual":
                input("Plex-serveradresse", "http://192.168.1.10:32400", Store.plexBase(), s -> {
                    Store.setPlexBase(s);
                    input("Plex-token (valgfri hvis du logger ind med kode)", "X-Plex-Token", Store.plexToken(), tok -> {
                        if (!tok.isEmpty()) Store.setPlexToken(tok);
                        plexChanged("Plex-adresse gemt");
                    });
                });
                break;
            case "plex_logout":
                Store.setPlexToken(""); Store.setPlexBase(""); Store.setPlexName(""); plexChanged("Logget ud af Plex"); break;
            case "quality": {
                int m = (Q.mode() + 1) % 3; Q.set(m); load(T_SET);
                v.toast("Ydelse: " + Q.name() + (m == Q.LITE ? " · ingen glideanimationer, ingen menu-scanlinjer" : m == Q.BALANCED ? " · roligere animationer" : " · alt slået til"));
                Brain.log("Ydelse sat til " + Q.name()); break;
            }
            case "toggle_crt":
                Store.setCrt(!Store.crt()); v.crt = Store.crt(); load(T_SET); v.toast("CRT-scanlinjer " + (Store.crt() ? "til" : "fra")); break;
            case "clear_history": Store.clearAllResume(); loaded[T_NOW] = false; v.toast("'Fortsæt' er ryddet"); break;
            case "clear_rentals": Store.clearRentals(); loaded[T_VHS] = false; v.toast("Alle bånd er afleveret"); break;
            case "search_vhs":
                input("Søg i VHS-butikken", "fx Nosferatu, Chaplin, noir…", "", q -> {
                    if (q.isEmpty()) return;
                    String esc = q.replace("\"", "");
                    searchRow = async(T_VHS, "Søgeresultater · " + q, true,
                            arch("title:(" + esc + ") AND collection:(feature_films OR SciFi_Horror OR Film_Noir OR Comedy_Films OR classic_cartoons)", "downloads desc", 40, "Søgning", true),
                            "Ingen bånd matcher \"" + q + "\"");
                    load(T_VHS);
                    v.focusRow(T_VHS, 2);
                });
                break;
            default:
                if (a.startsWith("yt:")) openYoutube(a.substring(3));
                else if (a.startsWith("profile:")) switchProfile(a.substring(8));
                else if (a.startsWith("delprofile:")) {
                    Item d = info("Slet profil?", "", "Favoritter, historik og lån for profilen bliver liggende, men profilen forsvinder fra listen.");
                    d.id = "prof:" + a.substring(11);
                    v.openOverlay(d, Arrays.asList("SLET PROFIL", "LUK"), "");
                }
                break;
            case "about_vhs":
                v.openOverlay(info("Sådan lejer du", "VHS-BUTIKKEN",
                        "Alle bånd er public domain-film fra Internet Archive. Leje er gratis og varer 48 timer. Lejede bånd ligger under 'Mine lejede bånd', og du kan fortsætte hvor du slap. Aflever når du er færdig — og husk at spole tilbage."), Arrays.asList("OK"), "");
                break;
            case "about":
                v.openOverlay(info("RetroVision Danmark", "Version 1.0",
                        "Version 1.1: egne døgnkanaler med natlukning, TV-guide (XMLTV), undertekster, profiler med børnelås, telefon-fjernbetjening, lokale videoer og pauseskærm. Live TV fra din egen M3U-playliste (standard: iptv-org's offentlige liste for Danmark, eller en Xtream-M3U du har adgang til). Film, serier og arkiv fra Internet Archive (public domain). Dit eget bibliotek via Plex. Ingen kanaler er opfundet: hvad kilden ikke leverer, vises ikke."), Arrays.asList("OK"), "");
                break;
        }
    }

    static Item info(String title, String sub, String desc) {
        Item i = new Item(); i.kind = "action"; i.id = "info"; i.title = title; i.sub = sub; i.desc = desc;
        Item shown = i.copy(); shown.kind = "msg"; return shown;
    }

    void plexChanged(String msg) {
        Plex.forget(); staleSaid = false;
        loaded[T_NOW] = loaded[T_FILM] = loaded[T_SERIES] = false;
        load(T_SET);
        if (v.tab != T_SET) load(v.tab);
        v.toast(msg);
    }

    void plexPin() {
        final long session = ++pinSession;
        v.openOverlay(info("Plex-login", "Henter kode…", ""), Arrays.asList("LUK"), "");
        Net.IO.execute(() -> {
            try {
                JSONObject pin = Plex.pinCreate();
                long id = pin.getLong("id");
                String code = pin.getString("code");
                h.post(() -> {
                    if (session != pinSession || !v.overlayOpen()) return;
                    v.openOverlay(info("Plex-login", "Kode: " + code,
                            "Gå til plex.tv/link på din telefon eller computer, log ind, og indtast koden. Denne skærm opdaterer sig selv, når du er godkendt."), Arrays.asList("LUK"), "KODE:  " + code);
                });
                for (int i = 0; i < 100; i++) {
                    Thread.sleep(3000);
                    if (session != pinSession) return;
                    String tok = Plex.pinCheck(id);
                    if (!tok.isEmpty()) {
                        Store.setPlexToken(tok);
                        String[] srv = Plex.findServer(tok);
                        h.post(() -> {
                            v.closeOverlay();
                            if (srv != null) { Store.setPlexBase(srv[1]); Store.setPlexName(srv[0]); plexChanged("Forbundet til " + srv[0]); }
                            else plexChanged("Logget ind, men ingen server svarede · prøv 'Find server'");
                        });
                        return;
                    }
                }
                h.post(() -> v.toast("Koden er udløbet · prøv igen"));
            } catch (Exception e) {
                h.post(() -> { v.closeOverlay(); v.toast("Plex svarer ikke: " + e.getMessage()); });
            }
        });
    }

    void discover() {
        v.toast("Søger efter Plex på netværket…");
        Net.IO.execute(() -> {
            List<String[]> found = Plex.discover();
            h.post(() -> {
                if (found.isEmpty()) { v.toast("Ingen Plex-server fundet · prøv 'Manuel adresse'"); return; }
                String[] names = new String[found.size()];
                for (int i = 0; i < names.length; i++) names[i] = found.get(i)[0] + "  (" + host(found.get(i)[1]) + ")";
                new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Vælg Plex-server")
                        .setItems(names, (d, w) -> {
                            Store.setPlexBase(found.get(w)[1]);
                            Store.setPlexName(found.get(w)[0]);
                            if (Store.plexToken().isEmpty()) { plexChanged("Server valgt · log nu ind med kode"); plexPin(); }
                            else plexChanged("Forbundet til " + found.get(w)[0]);
                        }).show();
            });
        });
    }

    /** 2.4: earlier searches first, so a search can be repeated without the on-screen keyboard. */
    void searchBox(String title, String hint, String now, Consumer<String> run) {
        Consumer<String> ok = q -> { if (!q.trim().isEmpty()) Store.addSearch(q.trim()); run.accept(q.trim()); };
        List<String> old = Store.searches();
        if (old.isEmpty()) { input(title, hint, now, ok); return; }
        List<String> l = new ArrayList<>(); l.add("⌕  Ny søgning…"); l.addAll(old);
        final int show = now.isEmpty() ? -1 : l.size(); if (show > 0) l.add("✕  Vis alt igen");
        final int wipe = l.size(); l.add("⌫  Glem tidligere søgninger");
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(title).setItems(l.toArray(new String[0]), (d, w) -> {
            if (w == 0) input(title, hint, now, ok);
            else if (w == show) run.accept("");
            else if (w == wipe) { Store.clearSearches(); v.toast("Tidligere søgninger er glemt"); }
            else ok.accept(old.get(w - 1));
        }).show();
    }

    void input(String title, String hint, String value, Consumer<String> ok) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setText(value);
        e.setSelectAllOnFocus(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(title)
                .setView(e)
                .setPositiveButton("OK", (d, w) -> ok.accept(e.getText().toString().trim()))
                .setNegativeButton("Annuller", null)
                .show();
    }

    // ------------------------------------------------------------------ 1.1 features
    static final String[] STAFF = {
            "«Perfekt til en regnvejrsaften — tag tæppet frem.» – Bjarne bag disken",
            "«Jeg har set den elleve gange. Den bliver bedre hver gang.» – Lise",
            "«Lav popcorn først. Du kommer til at takke mig.» – Bjarne",
            "«En glemt perle. Spol ikke frem i starten!» – Lise",
            "«Søndagsfilm som i gamle dage.» – personalet",
            "«Lejer du kun én film i denne uge, så tag denne.» – Bjarne"};

    static int week() { Calendar c = Calendar.getInstance(); return c.get(Calendar.WEEK_OF_YEAR); }
    static String staffNote() { return STAFF[(week() + Calendar.getInstance().get(Calendar.YEAR)) % STAFF.length]; }

    List<Item> weekly() throws Exception {
        List<Item> all = Archive.search(Q_FILM, "downloads desc", 120, "Ugens film", true);
        List<Item> out = new ArrayList<>();
        if (all.isEmpty()) return out;
        long wk = System.currentTimeMillis() / 604_800_000L;
        Item pick = all.get((int) ((wk * 37) % all.size()));
        pick.group = "Ugens film";
        out.add(pick);
        return out;
    }

    List<Item> rvChannels() throws Exception {
        List<Item> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (int i = 0; i < Schedule.IDS.length; i++) {
            if (Store.kid() && i != 2) continue;
            Item ch = Schedule.channel(i);
            try {
                Schedule.Slot s = Schedule.at(i, now);
                if (s == null) ch.sub = "Godnat · tilbage kl. 06:00";
                else { ch.sub = "Nu: " + s.it.title; ch.img = s.it.img; ch.desc = s.it.desc; }
            } catch (Exception e) {
                if (i != 3) throw e;
                ch.sub = "Gem favoritter for at fylde kanalen";
            }
            out.add(ch);
        }
        return out;
    }

    String rvNote(Item ch) {
        List<Schedule.Slot> l = Schedule.peek(Schedule.index(ch.id), System.currentTimeMillis(), 2);
        if (l.isEmpty()) return "Sender 06:00–01:00 · om natten: testbillede";
        String n = "NU " + hm(l.get(0).start) + "–" + hm(l.get(0).end) + " · " + l.get(0).it.title;
        if (l.size() > 1) n += "  ·  NÆSTE " + hm(l.get(1).start) + " · " + l.get(1).it.title;
        return n;
    }

    static String hm(long t) { return new java.text.SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date(t)); }

    Row profileRow() {
        Row r = new Row("Profiler · aktiv: " + Store.profileName());
        JSONArray a = Store.profiles();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            boolean act = o.optString("id").equals(Store.profile());
            r.items.add(Item.action("profile:" + o.optString("id"), o.optString("name") + (act ? " ✓" : ""), o.optBoolean("kid") ? "Børneprofil" : "Profil", o.optBoolean("kid") ? "☺" : "●"));
        }
        if (!Store.kid()) {
            r.items.add(Item.action("new_profile", "Ny profil", "Egen historik & favoritter", "+"));
            r.items.add(Item.action("new_kid", "Ny børneprofil", "Kun tegnefilm & børne-tv", "+"));
            for (int i = 1; i < a.length(); i++)
                r.items.add(Item.action("delprofile:" + a.optJSONObject(i).optString("id"), "Slet " + a.optJSONObject(i).optString("name"), "Fjern profilen", "×"));
        }
        return r;
    }

    void pickProfile() {
        JSONArray a = Store.profiles();
        List<String> names = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) names.add(a.optJSONObject(i).optString("name").toUpperCase(Locale.ROOT));
        Item it = info("Hvem ser med?", "Vælg profil", "Hver profil har sin egen historik, favoritter og VHS-lån.");
        it.id = "profiles";
        v.openOverlay(it, names, "");
        v.ovLocked = Store.kidOver();
        for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i).optString("id").equals(Store.profile())) v.ovFocus = i;
    }

    void switchProfile(String id) {
        if (id.equals(Store.profile())) { v.toast("Du er allerede på " + Store.profileName()); return; }
        if (Store.kid() && !Store.isKid(id) && !Store.pin().isEmpty()) {
            input("Børnelås · indtast PIN", "4 cifre", "", pin -> {
                if (pin.equals(Store.pin())) { Store.setProfile(id); applyProfile("Skiftet til " + Store.profileName()); }
                else { v.toast("Forkert PIN"); checkKidLock(); }
            });
            return;
        }
        Store.setProfile(id);
        applyProfile("Skiftet til " + Store.profileName());
    }

    void applyProfile(String msg) {
        Arrays.fill(loaded, false);
        for (List<Row> l : data) l.clear();
        v.setVisible(Store.kid() ? KIDS : ADULT);
        v.setTab(Store.kid() ? T_NOW : v.tab);
        load(v.tab);
        if (!Store.kid() && v.tab != T_LIVE) load(T_LIVE);
        v.toast(msg);
    }

    String videoPerm() { return Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_VIDEO" : "android.permission.READ_EXTERNAL_STORAGE"; }

    boolean hasVideoPerm() { return Build.VERSION.SDK_INT < 23 || checkSelfPermission(videoPerm()) == PackageManager.PERMISSION_GRANTED; }

    @Override public void onRequestPermissionsResult(int rc, String[] p, int[] g) {
        super.onRequestPermissionsResult(rc, p, g);
        if (rc == 7) { load(T_FILM); v.toast(hasVideoPerm() ? "Adgang givet · dine videoer vises under FILM" : "Ingen adgang til videoer"); }
    }

    /** Channel 499: endless TV from Plex and/or DANISH TV. */
    Row endlessRow() {
        Row r = new Row("RetroVision ∞ · tænd og læn dig tilbage");
        r.items.addAll(endlessList());
        return r;
    }

    List<Item> endlessList() {
        List<Item> l = new ArrayList<>();
        Item e = Endless.channel();
        if (!Plex.configured()) e.sub = Store.flag("yt_mix", true) ? "DANISH TV døgnet rundt · log ind på Plex for film" : "Log ind på Plex for at sende";
        l.add(e);
        if (Plex.configured() || YtApi.on()) l.addAll(Brain.themeChannels());      // themed channels 490–496
        return l;
    }

    Row localRow() {
        String title = "Mine videoer · USB & lokal";
        if (!hasVideoPerm()) {
            Row r = new Row(title);
            r.items.add(Item.action("perm_video", "Vis mine videoer", "Kræver adgang til videoer", "▣"));
            return r;
        }
        return async(T_FILM, title, false, this::localVideos, "Ingen videoer fundet på TV'et eller USB");
    }

    List<Item> localVideos() {
        List<Item> l = new ArrayList<>();
        Uri base = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] proj = {"_id", "title", "_display_name", "duration", "_size"};
        try (Cursor c = getContentResolver().query(base, proj, null, null, "date_added DESC")) {
            while (c != null && c.moveToNext() && l.size() < 200) {
                Item it = new Item();
                it.kind = "local";
                long id = c.getLong(0);
                it.id = String.valueOf(id);
                it.title = c.getString(1) == null || c.getString(1).isEmpty() ? c.getString(2) : c.getString(1);
                it.duration = c.getLong(3);
                it.url = ContentUris.withAppendedId(base, id).toString();
                it.img = it.url;
                it.group = "Mine videoer";
                it.sub = (it.duration > 0 ? RetroView.time(it.duration) + " · " : "") + (c.getLong(4) / 1_048_576L) + " MB";
                l.add(it);
            }
        }
        return l;
    }

    void openYoutube(String url) {
        Uri u = Uri.parse(url);
        for (String pkg : new String[]{"com.google.android.youtube.tv", "com.google.android.youtube", null}) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, u);
                if (pkg != null) i.setPackage(pkg);
                startActivity(i);
                return;
            } catch (Exception ignored) { }
        }
        v.toast("YouTube-appen findes ikke på dette TV");
    }

    void openGuide() {
        GuideActivity.live = channels;
        startActivity(new Intent(this, GuideActivity.class));
    }

    void loadEpg(boolean announce) {
        String url = !Store.epg().isEmpty() ? Store.epg() : M3U.headerEpg;
        if (url.isEmpty() || channels.isEmpty()) { if (announce) v.toast("Guiden indlæses når kanalerne er hentet"); return; }
        if (announce) v.toast("Indlæser TV-guide…");
        Epg.status = "indlæses…";
        final List<Item> ch = channels;
        Net.IO.execute(() -> {
            try {
                int n = Epg.load(url, ch);
                h.post(() -> { if (announce || n > 0) v.toast("TV-guide: " + n + " kanaler med programmer"); v.invalidate(); });
            } catch (Throwable e) {
                Epg.status = "fejl: " + e.getMessage();
                h.post(() -> { if (announce) v.toast("TV-guiden kunne ikke hentes"); });
            }
        });
    }

    String dkQuery = "", homeQuery = "";

    /** Home in the cinema layout: the rows the big screen is built from (all real sources, nothing invented). */
    void cinemaHome(int t, List<Row> l) {
        if (!homeQuery.isEmpty()) {
            final String q = homeQuery, ql = homeQuery.toLowerCase(Locale.ROOT);
            if (Plex.configured()) l.add(async(t, "Søgning på Plex · " + q, false, () -> Plex.items("/search?query=" + Net.enc(q), "Søgning"), "Intet på Plex matcher \"" + q + "\""));
            if (YtApi.on()) l.add(async(t, "Søgning på dansk YouTube · " + q, false, () -> {
                org.json.JSONArray a = YtApi.get("search?part=id&type=video&maxResults=25&regionCode=DK&relevanceLanguage=da&videoEmbeddable=true&q=" + Net.enc(q)).optJSONArray("items");
                List<String> ids = new ArrayList<>();
                if (a != null) for (int i = 0; i < a.length(); i++) { org.json.JSONObject id = a.getJSONObject(i).optJSONObject("id"); if (id != null && !id.optString("videoId").isEmpty()) ids.add(id.optString("videoId")); }
                return ids.isEmpty() ? new ArrayList<>() : YtApi.details(ids, "trend", false);
            }, "Intet på YouTube matcher \"" + q + "\""));
            l.add(async(t, "Søgning i filmkataloget · " + q, false, () -> { List<Item> r = Addons.search(q, "movie"); r.addAll(Addons.search(q, "series")); Remote.log("KATALOG søgning '" + q + "': " + r.size() + (r.isEmpty() ? "" : " OK")); return r; }, "Intet i filmkataloget matcher \"" + q + "\""));
            l.add(async(t, "Søgning i TOP 100 · " + q, false, () -> { List<Item> r = new ArrayList<>(); for (Item c : Top100.get()) if ((c.title + " " + c.group).toLowerCase(Locale.ROOT).contains(ql)) r.add(c); return r; }, "Ingen kanaler matcher"));
            l.add(async(t, "Søgning i VHS & arkiv · " + q, false, arch("title:(" + q.replace("\"", "") + ")", "downloads desc", 30, "Søgning", false), "Intet i arkivet matcher"));
        }
        if (Plex.configured()) l.add(async(t, "Fortsæt med at se", false, () -> Plex.items("/library/onDeck", "Fortsæt"), "Intet i gang på Plex"));
        if (!Store.resumeList().isEmpty()) l.add(row("Fortsæt hvor du slap", Store.resumeList(), ""));
        if (Extras.evening() && Plex.configured()) l.add(async(t, "I aften · udvalgt til dig", false, () -> Extras.tonight(this), "Ingen film fundet til i aften"));
        l.add(async(t, "Dagens 5 opdagelser", false, () -> Extras.daily(this), "Dagens opdagelser er ikke klar endnu"));
        l.add(async(t, "Anbefalet til dig", false, this::recommended, "Hjernen lærer stadig · se lidt TV først"));
        if (Plex.configured()) l.add(async(t, "Nyligt tilføjet", false, () -> Plex.items("/library/recentlyAdded?X-Plex-Container-Start=0&X-Plex-Container-Size=30", "Nyligt tilføjet"), "Intet nyt på Plex"));
        if (YtApi.on()) {
            Row tr = async(t, "Trending i Danmark", false, () -> YtApi.list("trend"), "Trending DK svarer ikke lige nu");
            tr.rank = true; l.add(tr);
            l.add(async(t, "Dansk YouTube · nyt i dag", false, () -> YtApi.list("new"), "Intet nyt i dag endnu"));
        }
        l.add(async(t, "Dansk kultur · film og historier", false, Extras::danish, "Dansk kultur kunne ikke hentes lige nu"));
        l.add(row("Endeløs TV · kanaler", endlessList(), ""));
        l.add(async(t, "RetroVision-kanaler · døgnet rundt", false, this::rvChannels, "Kanalerne kunne ikke planlægges"));
        l.add(async(t, "Aftenens bio · dagens udvalg", false, () -> Archive.daily(Archive.search(Q_FILM, "downloads desc", 120, "Aftenens bio", false), 14), "Ingen film i dag"));
        l.add(row("Senest sete kanaler", Store.liveHistory(), "Ingen kanaler set endnu"));
        Row sv = new Row("Tekst-TV & tjenester");
        sv.items.add(Item.action("teletext", "Tekst-TV", "Vejr · nyheder · sport", "T"));
        sv.items.add(Item.action("guide", "TV-guide", "Programoversigt & påmindelser", "▦"));
        sv.items.add(Item.action("sleep", "Sov-timer: " + Alerts.sleepLabel(), "TV'et slukker selv", "☾"));
        if (!Plex.configured()) sv.items.add(Item.action("plex_login", "Forbind Plex", "Log ind med kode", "P"));
        l.add(sv);
    }

    // ------------------------------------------------------------------ 1.19 film catalog (addons + TMDB) as VHS shelves
    final Map<String, String[]> paging = new java.util.HashMap<>();          // row title → {source, type, catalog, extra}
    final java.util.Set<String> pagingBusy = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    final Map<String, Item> stmSrc = new LinkedHashMap<>();                  // button label → playable source of the open tape
    Item stmItem;

    static final String[][] GENRES = {{"Horror", "Gys"}, {"Comedy", "Komedie"}, {"Sci-Fi", "Science fiction"}, {"Action", "Action"}, {"Animation", "Animation"}, {"Crime", "Krimi"}};

    static String catName(String name, String type) {
        boolean s = "series".equals(type);
        switch (name) {
            case "Popular": return s ? "Populære serier" : "Populære film";
            case "New": return s ? "Nye serier" : "Nye film";
            case "Featured": return s ? "Bedst bedømte serier" : "Bedst bedømte film";
            default: return name + (s ? " · serier" : " · film");
        }
    }

    /** Every catalog of every installed addon (movies and series) plus a few genre shelves, then TMDB when a key is set. */
    List<Row> catalogRows() throws Exception {
        List<Row> out = new ArrayList<>();
        for (String type : new String[]{"movie", "series"}) {
            for (Addons.Addon a : Addons.all()) {
                JSONArray cs = a.m.optJSONArray("catalogs");
                if (cs == null) continue;
                for (int i = 0; i < cs.length() && out.size() < 14; i++) {
                    JSONObject c = cs.optJSONObject(i);
                    if (c == null || !type.equals(c.optString("type"))) continue;
                    String kv = "", label = catName(c.optString("name", c.optString("id")), type);
                    if (Addons.required(c)) {
                        List<String> o = Addons.options(c, "genre");
                        if (o.isEmpty() || !Addons.supports(c, "genre")) continue;
                        kv = "genre=" + o.get(0); label += " · " + o.get(0);
                    }
                    addShelf(out, a, type, c.optString("id"), kv, "Katalog · " + label);
                    if ("movie".equals(type) && kv.isEmpty() && Addons.supports(c, "genre") && "top".equals(c.optString("id"))) {
                        List<String> o = Addons.options(c, "genre");
                        for (String[] g : GENRES) if (o.contains(g[0])) addShelf(out, a, type, c.optString("id"), "genre=" + g[0], "Katalog · " + g[1]);
                    }
                }
            }
        }
        if (Tmdb.on()) for (String[] k : new String[][]{{"trending/movie/week", "TMDB · trending film denne uge"}, {"trending/tv/week", "TMDB · trending serier denne uge"}, {"movie/top_rated", "TMDB · bedst bedømte film"}}) {
            try {
                List<Item> it = Tmdb.list(k[0], 1, k[1]);
                if (it.isEmpty()) continue;
                Row r = new Row("Katalog · " + k[1]); r.vhs = true; r.items.addAll(it);
                paging.put(r.title, new String[]{"tmdb", k[0], "", ""});
                out.add(r);
            } catch (Exception ignored) { }
        }
        if (out.isEmpty()) { Row e = new Row("Katalog"); e.items.add(Item.msg("Filmkataloget svarer ikke lige nu", "Tjek Indstillinger → Tilføjelser", "")); out.add(e); }
        return out;
    }

    void addShelf(List<Row> out, Addons.Addon a, String type, String id, String kv, String title) {
        try {
            List<Item> it = Addons.catalog(a, type, id, kv, 0, title.substring(10));
            if (it.isEmpty()) return;
            Row r = new Row(title); r.vhs = true; r.items.addAll(it);
            if (out.isEmpty()) r.face = true;                                // the first shelf faces out, like the new-releases wall
            paging.put(title, new String[]{a.url, type, id, kv});
            out.add(r);
        } catch (Exception ignored) { }
    }

    /** Endless shelves: when the focus is 8 tapes from the end, the next page is fetched (cached for 6 hours). */
    void moreCatalog() {
        final Row r = v.curRow();
        if (r == null || !paging.containsKey(r.title) || r.col < r.items.size() - 8 || !pagingBusy.add(r.title)) return;
        final String[] p = paging.get(r.title);
        final int have = r.items.size();
        Net.IO.execute(() -> {
            List<Item> more = new ArrayList<>();
            try {
                if ("tmdb".equals(p[0])) more = Tmdb.list(p[1], have / 20 + 1, r.title.substring(10));
                else more = Addons.catalog(Addons.load(p[0], false), p[1], p[2], p[3], have, r.title.substring(10));
            } catch (Exception ignored) { }
            final List<Item> fm = more;
            h.post(() -> {
                java.util.Set<String> ids = new java.util.HashSet<>();
                for (Item x : r.items) ids.add(x.id);
                int added = 0;
                for (Item x : fm) if (ids.add(x.id)) { r.items.add(x); added++; }
                if (added == 0) paging.remove(r.title);                      // end of the catalog
                Remote.log("KATALOG side: " + r.title + " +" + added + " = " + r.items.size());
                pagingBusy.remove(r.title);
                v.invalidate();
            });
        });
    }

    static String normT(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9æøåäöüéè]", ""); }

    /**
     * A catalog tape opened: full details from the addons, then only legitimate ways to watch it —
     * the user's own Plex, a public-domain copy on archive.org, the official trailer on YouTube, and direct
     * http(s) streams from addons the user installed. Torrent results are never used.
     */
    void stmDetails(Item it) {
        stmItem = it; stmSrc.clear();
        v.openOverlay(it, Arrays.asList("VEND KASSETTEN", "LUK"), "Henter detaljer og kilder…");
        Net.IO.execute(() -> {
            Map<String, Item> src = new LinkedHashMap<>();
            String note;
            String type = it.plexType.isEmpty() ? "movie" : it.plexType;
            try {
                String imdb = it.id.startsWith("tmdb:") ? Tmdb.imdb(it.id) : it.id;
                String tag = "imdb:" + type + ":" + imdb;
                JSONObject m = Addons.meta(type, imdb);
                Addons.enrich(it, m);
                String yr = Addons.year(it), nt = normT(it.title);
                List<String> found = new ArrayList<>();
                if (Plex.configured()) try {
                    for (Item p : Plex.items("/search?query=" + Net.enc(it.title), "Søgning")) {
                        boolean typeOk = "series".equals(type) ? "show".equals(p.plexType) : "movie".equals(p.plexType);
                        if (typeOk && normT(p.title).equals(nt) && (yr.isEmpty() || "series".equals(type) || p.sub.contains(yr))) { p.tvg = tag; src.put("▶ SE PÅ PLEX", p); found.add("din Plex"); break; }
                    }
                } catch (Exception ignored) { }
                if ("movie".equals(type)) try {
                    String q = it.title.replaceAll("[\"()\\[\\]:]", " ").trim();
                    for (Item a : Archive.search(Q_FILM + " AND title:(" + q + ")", "downloads desc", 6, "Arkiv", false)) {
                        if (normT(a.title).startsWith(nt) && (yr.isEmpty() || (a.sub + " " + a.title).contains(yr))) { a.tvg = tag; src.put("▶ GRATIS · ARKIV.ORG", a); found.add("archive.org (fri film)"); break; }
                    }
                } catch (Exception ignored) { }
                Addons.Streams st = "movie".equals(type) ? Addons.streams(type, imdb) : new Addons.Streams();
                int n = 0;
                for (String[] s : st.ok) {
                    if (n >= 3) break;
                    Item x = new Item();
                    x.title = it.title; x.img = it.img; x.art = it.art; x.desc = it.desc; x.tvg = tag;
                    if ("yt".equals(s[2])) { x.kind = "yt"; x.id = s[1]; } else { x.kind = "web"; x.id = "web:" + Integer.toHexString(s[1].hashCode()); x.url = s[1]; }
                    String lab = "▶ " + (++n) + " · " + (s[0].length() > 34 ? s[0].substring(0, 34) + "…" : s[0]);
                    src.put(lab, x);
                }
                if (n > 0) found.add(n + " addon-kilde" + (n > 1 ? "r" : ""));
                String yt = Addons.trailer(m);
                if (!yt.isEmpty()) { Item y = new Item(); y.kind = "yt"; y.id = yt; y.title = "Trailer · " + it.title; y.img = it.img; y.art = it.art; src.put("▶ TRAILER", y); }
                note = it.sub + (it.director.isEmpty() ? "" : " · Instruktør: " + it.director) + "\n"
                        + (found.isEmpty() ? "Ingen lovlig kilde fundet til hele filmen" + (yt.isEmpty() ? "" : " · traileren kan ses") : "Kan ses via " + String.join(", ", found))
                        + (st.torrents > 0 ? " · " + st.torrents + " torrent-resultater bruges ikke" : "");
            } catch (Exception e) {
                note = "Detaljer kunne ikke hentes: " + (e.getMessage() == null ? "ingen forbindelse" : e.getMessage());
            }
            final String fn = note;
            Remote.log("KATALOG " + it.title + " · " + it.id + " · knapper: " + src.keySet() + " · " + note.replace('\n', ' '));
            h.post(() -> {
                if (stmItem != it || !v.overlayOpen()) return;
                stmSrc.clear(); stmSrc.putAll(src);
                List<String> b = new ArrayList<>(src.keySet());
                b.add("VEND KASSETTEN");
                b.add(Store.isFav(it) ? "FJERN FAVORIT" : "♥ ØNSKELISTE");
                b.add("LUK");
                v.openOverlay(it, b, fn);
            });
        });
    }

    /** Sidebar (1.18): open a tab, then the first row whose title contains key (empty key = the hero at the top). */
    void navTo(int t, String key) {
        if (!v.isVisible(t)) return;
        if (!loaded[t]) load(t);
        if (v.tab != t) v.setTab(t); else v.cine.onTab();
        if (key.isEmpty()) { v.invalidate(); return; }
        navT = t; navKey = key; navUntil = System.currentTimeMillis() + 20_000; navSet = -1;
        List<Row> l = data[t];
        for (int i = 0; i < l.size(); i++) if (l.get(i).title.contains(key)) { v.focusRow(t, i); navSet = i; return; }
    }

    /** "Recommended for you": the brain's weighting over Plex and Danish YouTube, nothing recently watched, one per show/channel. */
    List<Item> recommended() {
        List<Item> pool = new ArrayList<>();
        try { pool.addAll(Endless.plexIndex(this)); } catch (Exception ignored) { }
        pool.addAll(YtApi.cachedAll());
        java.util.Set<String> seen = new java.util.HashSet<>(Store.recent());
        List<Item> c = new ArrayList<>();
        for (Item it : pool) if (!seen.contains(it.key()) && (!it.img.isEmpty() || !it.art.isEmpty())) c.add(it);
        Collections.shuffle(c);
        if (c.size() > 500) c = new ArrayList<>(c.subList(0, 500));
        final java.util.Map<Item, Double> sc = new java.util.HashMap<>();
        java.util.Random R = new java.util.Random();
        for (Item it : c) sc.put(it, Brain.weight(it) * (0.6 + R.nextDouble() * 0.8));
        Collections.sort(c, (a, b) -> Double.compare(sc.get(b), sc.get(a)));
        List<Item> out = new ArrayList<>();
        java.util.Set<String> series = new java.util.HashSet<>();
        for (Item it : c) { if (sc.get(it) <= 0) break; if (series.add(Brain.series(it))) out.add(it.copy()); if (out.size() >= 24) break; }
        return out;
    }

    /** The real plan: the next segments of channel 499 and the first of each themed channel, with estimated times. */
    String planText() {
        StringBuilder b = new StringBuilder();
        java.text.SimpleDateFormat hmF = new java.text.SimpleDateFormat("HH:mm", Locale.US);
        long t = System.currentTimeMillis();
        b.append("KANAL 499 · RETROVISION ∞\n");
        for (Endless.Seg s : Endless.preview(this, "all", 8)) {
            b.append("ca. ").append(hmF.format(new java.util.Date(t))).append("  ").append(s.it.title).append("  · ").append(s.yt ? "YouTube" : "plex".equals(s.src) ? "Plex" : "live".equals(s.src) ? "Live TV" : "RetroVision")
                    .append(s.why.isEmpty() ? "" : " · " + s.why).append('\n');
            t += s.len > 0 && s.len < 3 * 3_600_000L ? s.len : 20 * 60_000L;
        }
        for (Item ch : Brain.themeChannels()) {
            List<Endless.Seg> p = Endless.preview(this, ch.id, 2);
            if (p.isEmpty()) continue;
            b.append('\n').append(ch.num).append(" ").append(ch.title).append(": ").append(p.get(0).it.title);
            if (p.size() > 1) b.append(" → ").append(p.get(1).it.title);
        }
        return b.toString();
    }

    /** The brain's daily run: checked 20 s after start and every 3 hours while the app is open. */
    final Runnable dailyCheck = new Runnable() { @Override public void run() { Hunter.maybeDaily(MainActivity.this); h.postDelayed(this, 3 * 3_600_000L); } };

    void remoteText(String mode, String val) {
        switch (mode) {
            case "search":
                if (Store.kid()) return;
                v.setTab(T_VHS);
                searchRow = async(T_VHS, "Søgeresultater · " + val, true,
                        arch("title:(" + val.replace("\"", "") + ") AND collection:(feature_films OR SciFi_Horror OR Film_Noir OR Comedy_Films OR classic_cartoons)", "downloads desc", 40, "Søgning", true),
                        "Ingen bånd matcher \"" + val + "\"");
                load(T_VHS);
                v.focusRow(T_VHS, 2);
                break;
            case "m3u":
                if (Store.kid()) return;
                Store.setM3u(val); load(T_LIVE); v.toast("Playliste fra telefonen gemt");
                break;
            case "ytkey":
                if (Store.kid()) return;
                Store.setYtKey(val); YtApi.mem.clear(); loaded[T_DKYT] = false; loaded[T_LIVE] = false;
                v.setTab(T_DKYT); load(T_DKYT); v.toast("YouTube-nøgle fra telefonen gemt");
                break;
            case "epg":
                if (Store.kid()) return;
                Store.setEpg(val); loadEpg(true);
                break;
            case "find":                                                    // 1.19: everything, catalog included, from the phone
                if (Store.kid()) return;
                homeQuery = val.trim(); loaded[T_NOW] = false;
                v.setTab(T_NOW); load(T_NOW);
                if (!homeQuery.isEmpty()) v.focusRow(T_NOW, Plex.configured() ? 2 : 1);
                break;
            case "addon":
                if (Store.kid()) return;
                Net.IO.execute(() -> {
                    String msg;
                    try { Addons.Addon ax = Addons.install(val); msg = "Addon installeret: " + ax.name + " · " + ax.resources(); }
                    catch (Exception e) { msg = "Addon kunne ikke installeres: " + (e.getMessage() == null ? "ukendt fejl" : e.getMessage()); }
                    Remote.log(msg);
                    final String m = msg;
                    h.post(() -> { v.toast(m); loaded[T_VHS] = false; load(T_SET); });
                });
                break;
            case "tmdbkey":
                if (Store.kid()) return;
                Store.put("tmdbkey", val.trim()); loaded[T_VHS] = false; load(T_SET);
                v.toast(val.trim().isEmpty() ? "TMDB slået fra" : "TMDB-nøgle fra telefonen gemt");
                break;
            case "plexplay":                                               // 2.1: /t?m=plexplay&s=<ratingKey>:<seconds> (test scripts: one exact Plex title)
                if (Store.kid() || !Plex.configured()) return;
                Net.IO.execute(() -> {
                    try {
                        String[] pa = val.trim().split(":");
                        JSONArray md = Plex.get("/library/metadata/" + pa[0].replaceAll("[^0-9]", "")).optJSONArray("Metadata");
                        if (md == null || md.length() == 0) { Remote.log("plexplay: ukendt id " + pa[0]); return; }
                        Item it = Plex.toItem(md.getJSONObject(0), "Test");
                        if (pa.length > 1) it.offset = Long.parseLong(pa[1].replaceAll("[^0-9]", "")) * 1000L;
                        Remote.log("plexplay: " + it.title + " fra " + it.offset / 1000 + " s · lyd=" + it.ac + " · video=" + it.vc);
                        h.post(() -> PlayerActivity.start(this, java.util.Collections.singletonList(it), 0));
                    } catch (Exception e) { Remote.log("plexplay fejl: " + e); }
                });
                break;
            case "act":                                                    // 2.3: run a sidebar action (test scripts), e.g. yvonne
                doAction(val.trim()); break;
            case "gfx":                                                    // 2.3: GPU bisect, test scripts only, not saved
                try { RetroView.dbgOff = Integer.parseInt(val.trim()); v.cine.bakes.clear(); v.invalidate(); Remote.log("gfx off=" + RetroView.dbgOff); } catch (Exception ignored) { }
                break;
            case "quality":                                                // 2.0: /t?m=quality&s=0|1|2 (test scripts)
                try { int m = Integer.parseInt(val.trim()); if (m >= 0 && m <= 2) { Q.set(m); load(T_SET); v.toast("Ydelse: " + Q.name()); v.invalidate(); } } catch (Exception ignored) { }
                break;
        }
    }

    // ------------------------------------------------------------------ info panel
    boolean online() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) { return true; }
    }

    @Override public Info info(int tab, Item it) {
        long now = System.currentTimeMillis();
        if (it != null && "rvch".equals(it.kind)) {
            Info i = new Info("NU & NÆSTE", "RV" + it.num);
            List<Schedule.Slot> l = Schedule.peek(Schedule.index(it.id), now, 3);
            if (l.isEmpty()) return i.add(Schedule.dayStart(now) < 0 ? "Godnat — udsendelsen er slut for i dag" : "Programmet planlægges…").add("Vi sender igen kl. 06:00").add("Om natten: testbillede og tone");
            String[] lab = {"NU ", "NÆSTE ", "DEREFTER "};
            for (int k = 0; k < l.size(); k++) {
                i.add(lab[k] + hm(l.get(k).start) + "–" + hm(l.get(k).end));
                i.add(l.get(k).it.title);
            }
            return i;
        }
        if (it != null && ("inf".equals(it.kind) || "ytch".equals(it.kind))) {
            Info i = new Info("inf".equals(it.kind) ? "ENDELØS TV" : "DANISH TV", String.valueOf(it.num));
            if ("inf".equals(it.kind)) {
                i.add("Tilfældig film eller afsnit — midt i det hele").add("Kilder: " + (Plex.configured() ? "Plex · " + Store.plexName() : "ingen Plex") + (Store.flag("yt_mix", true) ? " + DANISH TV" : ""));
                i.add("Husker de seneste " + Math.min(300, Store.recent().size()) + " titler").add("[▶] i afspilleren: næste");
            } else i.add(it.sub).add("YouTube · offentlige videoer").add("[▶] i afspilleren: næste");
            return i;
        }
        if (it != null && "pxch".equals(it.kind)) {
            Info i = new Info("NU & NÆSTE", String.valueOf(it.num));
            List<Schedule.Slot> l = PlexTV.peek(it.id, now, 3);
            if (l.isEmpty()) return i.add("Programmet planlægges…").add("Kilde: din Plex · " + Store.plexName());
            String[] lab = {"NU ", "NÆSTE ", "DEREFTER "};
            for (int k = 0; k < l.size(); k++) { i.add(lab[k] + hm(l.get(k).start) + "–" + hm(l.get(k).end)); i.add(l.get(k).it.title); }
            return i;
        }
        if (it != null && "live".equals(it.kind)) {
            Epg.Prog pn = Epg.now(it, now), nx = Epg.next(it, now);
            Info i = new Info(pn != null ? "NU & NÆSTE" : "KANAL", String.format(Locale.US, "%02d", it.num));
            if (pn != null) {
                i.add("NU " + hm(pn.start) + "–" + hm(pn.end) + " · " + pn.title);
                if (nx != null) i.add("NÆSTE " + hm(nx.start) + " · " + nx.title);
                return i.add(it.title).add("Gruppe: " + it.group).add("▲▼ i afspilleren skifter kanal");
            }
            return i.add(it.title).add("Gruppe: " + it.group).add("Kilde: " + host(it.url))
                    .add("Programinfo: ingen guide for kanalen").add("I afspilleren: ▲▼ skifter kanal");
        }
        if (it != null && "arch".equals(it.kind) && "Ugens film".equals(it.group)) {
            String note = staffNote();
            int cut = note.lastIndexOf('–');
            return new Info("UGENS FILM", "UGE " + week()).add(it.title).add(cut > 0 ? note.substring(0, cut).trim() : note)
                    .add(cut > 0 ? note.substring(cut).trim() : "").add(Store.rentLeft(it) > 0 ? "Udlejet til dig" : "Ledig · gratis leje i 48 timer");
        }
        if (it != null && "local".equals(it.kind)) {
            return new Info("MINE VIDEOER", null).add(it.title).add(it.sub).add("Kilde: TV'ets lager eller USB").add("OK: afspil · fortsæt hvor du slap");
        }
        if (it != null && "plex".equals(it.kind) && !it.vhs) {
            Info i = new Info("PLEX", Store.plexName()).add(it.title).add(it.sub);
            if (it.duration > 0) i.add("Længde: " + RetroView.time(it.duration));
            if (it.offset > 0) i.add("Fortsæt fra " + RetroView.time(it.offset));
            return i.add("Bibliotek: " + it.group);
        }
        if (it != null && "stm".equals(it.kind)) {
            Info i = new Info("FILMKATALOG", null).add(it.title).add(it.sub);
            if (!it.genre.isEmpty()) i.add(it.genre);
            return i.add("Kilde: " + (it.id.startsWith("tmdb:") ? "TMDB" : "addon-katalog") + " · " + it.group).add("OK = detaljer og lovlige måder at se den på");
        }
        if (it != null && it.tape()) {
            long left = Store.rentLeft(it);
            boolean px = "plex".equals(it.kind);
            if (px) return new Info("VHS-BUTIKKEN", null)
                    .add(left > 0 ? "Dette bånd: udlejet · " + Math.max(1, left / 3_600_000L) + " t tilbage" : "Dette bånd: ledigt på hylden")
                    .add(it.studio.isEmpty() ? it.sub : it.studio + " · " + it.sub.split(" · ")[0])
                    .add(it.genre.isEmpty() ? "Fra din egen samling" : it.genre)
                    .add("Kilde: din Plex · " + Store.plexName()).add("Husk at spole tilbage ;)");
            return new Info("VHS-BUTIKKEN", null)
                    .add(left > 0 ? "Dette bånd: udlejet · " + Math.max(1, left / 3_600_000L) + " t tilbage" : "Dette bånd: ledigt på hylden")
                    .add("Udlejet nu: " + Store.rentals().size() + " bånd").add("Lejeperiode: 48 timer · gratis")
                    .add("Kilde: Internet Archive · public domain").add("Husk at spole tilbage ;)");
        }
        switch (tab) {
            case T_KIDS:
                return new Info("BØRNE-TV", null).add("Profil: " + Store.profileName()).add("Tegnefilm og børne-tv fra arkivet").add("God fornøjelse!");
            case T_NOW:
                if (Store.kid()) return new Info("HEJ " + Store.profileName().toUpperCase(Locale.ROOT), null).add("Tegnefilm på RV3 hele dagen").add("Se mere under BØRNE-TV");
                return new Info("TELETEKST", "100")
                        .add("Side 101 · Live TV: " + liveState)
                        .add("Side 200 · Plex: " + (Plex.configured() ? Store.plexName().isEmpty() ? "forbundet" : Store.plexName() : "ikke forbundet"))
                        .add("Side 300 · VHS: " + Store.rentals().size() + " bånd udlejet")
                        .add("Side 400 · Fortsæt: " + Store.resumeList().size() + " titler i gang")
                        .add("Side 500 · Netværk: " + (online() ? "online" : "OFFLINE"))
                        .add("Side 600 · Profil: " + Store.profileName() + " · TV-guide: " + Epg.status);
            case T_LIVE:
                return new Info("LIVE TV", null).add("Kanaler: " + liveState).add("Kilde: " + host(Store.m3u()))
                        .add("Skift kilde under 'Kilde' herunder").add("Grøn knap: hop hertil fra alle sider");
            case T_SET:
                return new Info("INDSTILLINGER", null).add("M3U: " + host(Store.m3u()))
                        .add("Plex: " + (Plex.configured() ? Store.plexName() + " · " + host(Store.plexBase()) : "ikke forbundet"))
                        .add("CRT-scanlinjer: " + (Store.crt() ? "til" : "fra")).add("Ydelse: " + Q.name()).add("Netværk: " + (online() ? "online" : "OFFLINE"))
                        .add("RetroVision Danmark 1.0");
            case T_FAV:
                return new Info("FAVORITTER", String.valueOf(Store.favs().size())).add("MENU på en titel → ♥ for at gemme").add("Rød knap: hop hertil fra alle sider");
        }
        if (it != null && "arch".equals(it.kind)) {
            Info i = new Info("OM TITLEN", null).add(it.title);
            if (!it.sub.isEmpty()) i.add(it.sub);
            return i.add("Kilde: Internet Archive · public domain").add("ID: " + it.id).add("OK: afspil · MENU: detaljer");
        }
        return new Info(TABS[tab], null).add(it == null ? "Indlæser…" : it.title).add(it == null ? "" : it.sub);
    }
}
