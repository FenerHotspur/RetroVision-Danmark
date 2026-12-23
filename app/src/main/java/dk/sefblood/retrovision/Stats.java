package dk.sefblood.retrovision;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Real, measured numbers only: minutes watched per source, segments, quick zaps, YouTube API units
 * (by YouTube's published costs: search 100, everything else 1) and failures, crashes, memory.
 * Stored per day under "stats" (30 days kept). Nothing here is estimated or simulated.
 */
public final class Stats {
    static final long BOOT = System.currentTimeMillis();
    static JSONObject cache;

    static String day(long t) { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(t)); }

    static synchronized JSONObject all() { if (cache == null) cache = Store.obj("stats"); return cache; }

    static synchronized JSONObject today() {
        JSONObject a = all();
        String d = day(System.currentTimeMillis());
        JSONObject o = a.optJSONObject(d);
        if (o == null) {
            o = new JSONObject();
            try { a.put(d, o); } catch (Exception ignored) { }
            List<String> ks = new ArrayList<>();
            for (Iterator<String> k = a.keys(); k.hasNext(); ) ks.add(k.next());
            Collections.sort(ks);
            while (ks.size() > 30) a.remove(ks.remove(0));
        }
        return o;
    }

    static void add(JSONObject o, String k, double v) { try { o.put(k, o.optDouble(k, 0) + v); } catch (Exception ignored) { } }

    static synchronized void flush() { Store.put("stats", all()); }

    public static synchronized void watched(Item it, long ms, boolean skip) {
        JSONObject o = today();
        String src = "yt".equals(it.kind) ? "yt" : "plex".equals(it.kind) ? "plex" : "live".equals(it.kind) ? "live" : "rv";
        add(o, "m_" + src, ms / 60_000.0);
        add(o, "seg", 1);
        if (skip) add(o, "skip", 1);
        if ("yt".equals(it.kind) && !it.studio.isEmpty()) {             // per-channel minutes, for "most watched"
            JSONObject ch = o.optJSONObject("ch");
            if (ch == null) { ch = new JSONObject(); try { o.put("ch", ch); } catch (Exception ignored) { } }
            add(ch, it.studio, ms / 60_000.0);
        }
        flush();
    }

    public static synchronized void api(int units, boolean ok) {
        JSONObject o = today();
        add(o, "api", units);
        if (!ok) add(o, "apierr", 1);
        if (ok) Health.ok(Health.YT); else Health.bad(Health.YT, YtApi.quotaBlocked() ? "dagens kvote er brugt" : "svarede med fejl", true);
        if (Math.random() < 0.2 || !ok) flush();                          // written often enough, not on every call
    }

    public static synchronized int apiToday() { return today().optInt("api"); }

    // ---------------------------------------------------------------- crashes
    static boolean hooked;

    /** Remember the last crash (stack top) so it shows in Diagnostik and /brain, then let Android handle it as usual. */
    public static synchronized void hook() {
        if (hooked) return;
        hooked = true;
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                StringBuilder sb = new StringBuilder(new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date())).append("  ").append(e);
                StackTraceElement[] st = e.getStackTrace();
                for (int i = 0; i < st.length && i < 4; i++) sb.append("\n   at ").append(st[i]);
                Store.putNow("crash_last", sb.toString());
                Health.crashed();
                Store.putNow("crash_n", String.valueOf(Integer.parseInt(Store.s("crash_n", "0")) + 1));
            } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    // ---------------------------------------------------------------- 2.1: one known framework race
    /** Set by PlayerActivity: what to do after a caught VideoView race (skip to the next segment). */
    public static volatile Runnable onMediaRace;
    static boolean looperGuard;

    /** True only for the Android VideoView race seen on the Chromecast (2026-12-17 00:55, two segments 5 s apart):
     *  VideoView's own onPrepared calls getVideoWidth() on a MediaPlayer that was already reset, and the native
     *  call throws IllegalStateException on the main thread. Nothing else is caught. */
    static boolean mediaRace(Throwable e) {
        if (!(e instanceof IllegalStateException)) return false;
        StackTraceElement[] st = e.getStackTrace();
        boolean mp = false, vv = false;
        for (int i = 0; i < st.length && i < 4; i++) {
            if (st[i].getClassName().equals("android.media.MediaPlayer")) mp = true;
            if (st[i].getClassName().startsWith("android.widget.VideoView")) vv = true;
        }
        return mp && vv;
    }

    /** Runs the main looper inside a catch for {@link #mediaRace} only; every other exception crashes as before. */
    public static synchronized void guardLooper() {
        if (looperGuard) return;
        looperGuard = true;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            while (true) {
                try { android.os.Looper.loop(); return; }
                catch (Throwable e) {
                    if (!mediaRace(e)) { if (e instanceof RuntimeException) throw (RuntimeException) e; if (e instanceof Error) throw (Error) e; throw new RuntimeException(e); }
                    Remote.log("afspiller-fejl i Android (VideoView) fanget · springer videre");
                    try { Store.putNow("race_n", String.valueOf(Integer.parseInt(Store.s("race_n", "0")) + 1)); } catch (Throwable ignored) { }
                    Runnable r = onMediaRace;
                    if (r != null) try { r.run(); } catch (Throwable ignored) { }
                }
            }
        });
    }

    // ---------------------------------------------------------------- text
    static long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long n = 0;
        File[] l = f.listFiles();
        if (l != null) for (File x : l) n += dirSize(x);
        return n;
    }

    public static synchronized String text(Context c) {
        JSONObject a = all();
        String td = day(System.currentTimeMillis());
        double[] t = new double[6], w = new double[6];
        TreeMap<String, Double> chans = new TreeMap<>();
        for (Iterator<String> k = a.keys(); k.hasNext(); ) {
            String d = k.next();
            JSONObject o = a.optJSONObject(d);
            if (o == null) continue;
            boolean week = System.currentTimeMillis() - parse(d) < 7L * 86_400_000L, now = td.equals(d);
            double[] v = {o.optDouble("m_plex", 0), o.optDouble("m_yt", 0), o.optDouble("m_live", 0) + o.optDouble("m_rv", 0), o.optDouble("seg", 0), o.optDouble("skip", 0), o.optDouble("api", 0)};
            for (int i = 0; i < 6; i++) { if (now) t[i] += v[i]; if (week) w[i] += v[i]; }
            JSONObject ch = o.optJSONObject("ch");
            if (week && ch != null) for (Iterator<String> n = ch.keys(); n.hasNext(); ) { String s = n.next(); chans.put(s, chans.containsKey(s) ? chans.get(s) + ch.optDouble(s, 0) : ch.optDouble(s, 0)); }
        }
        StringBuilder b = new StringBuilder();
        b.append("I DAG: ").append(Math.round(t[0] + t[1] + t[2])).append(" min (Plex ").append(Math.round(t[0])).append(" · YouTube ").append(Math.round(t[1])).append(" · TV ").append(Math.round(t[2]))
                .append(") · ").append((int) t[3]).append(" udsendelser · ").append((int) t[4]).append(" zappet væk\n");
        b.append("7 DAGE: ").append(Math.round(w[0] + w[1] + w[2])).append(" min (Plex ").append(Math.round(w[0])).append(" · YouTube ").append(Math.round(w[1])).append(" · TV ").append(Math.round(w[2]))
                .append(") · ").append((int) w[3]).append(" udsendelser · ").append((int) w[4]).append(" zappet væk\n");
        if (!chans.isEmpty()) {
            List<Map.Entry<String, Double>> l = new ArrayList<>(chans.entrySet());
            Collections.sort(l, (x, y) -> Double.compare(y.getValue(), x.getValue()));
            b.append("MEST SETE KANALER (7 dage): ");
            for (int i = 0; i < l.size() && i < 5; i++) b.append(i == 0 ? "" : ", ").append(l.get(i).getKey()).append(" ").append(Math.round(l.get(i).getValue())).append(" min");
            b.append('\n');
        }
        b.append("YOUTUBE API I DAG: ").append((int) t[5]).append(" af 10.000 enheder (gratis kvote) · 7 dage: ").append((int) w[5]).append('\n');
        Runtime r = Runtime.getRuntime();
        b.append("HUKOMMELSE: ").append((r.totalMemory() - r.freeMemory()) >> 20).append(" / ").append(r.maxMemory() >> 20).append(" MB · billedcache ").append(Img.cache.size() >> 20).append(" MB · diskcache ")
                .append(dirSize(c.getCacheDir()) >> 20).append(" MB\n");
        b.append("OPPE SIDEN: ").append(new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(BOOT))).append(" · nedbrud i alt: ").append(Store.s("crash_n", "0")).append('\n');
        String cl = Store.s("crash_last", "");
        if (!cl.isEmpty()) b.append("SIDSTE NEDBRUD: ").append(cl).append('\n');
        return b.toString();
    }

    static long parse(String d) { try { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(d).getTime(); } catch (Exception e) { return 0; } }
}
