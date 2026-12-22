package dk.sefblood.retrovision;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 1.20 — built-in frame meter. Measures how long the menu's onDraw takes on the real TV (the part this app controls),
 * in total and per section, per tab. Read at http://<tv>:8765/perf, reset with /perf?reset.
 * Costs two clock reads per section; nothing is drawn or stored.
 */
final class Perf {
    static final int N = 600;
    static final long[] ring = new long[N];
    static int n;
    static long frames, since = System.currentTimeMillis();
    static final Map<String, long[]> sec = new LinkedHashMap<>();             // name → {sum ns, count, max ns}

    static synchronized void frame(long ns) { ring[n++ % N] = ns; frames++; }

    static synchronized void add(String name, long ns) {
        long[] a = sec.get(name);
        if (a == null) { a = new long[3]; sec.put(name, a); }
        a[0] += ns; a[1]++; if (ns > a[2]) a[2] = ns;
    }

    // 2.0: why does the menu redraw? counters since the last reset
    static volatile long imgLoads, imgEvict, imgFail, invReq, invRun;
    static volatile int imgDisk;   // 2.3: pictures served from disk
    static volatile boolean deep;   // /perf?deep: also record which code asked RetroView to redraw (costs a stack trace each)
    static final java.util.LinkedHashMap<String, int[]> why = new java.util.LinkedHashMap<>();
    /** 2.0: which code asked for the next frame (counted per frame while it is true) */
    static synchronized boolean why(String k, boolean on) { if (on) { int[] a = why.get(k); if (a == null) why.put(k, a = new int[1]); a[0]++; } return on; }
    static synchronized void reset() { n = 0; frames = 0; sec.clear(); since = System.currentTimeMillis(); imgDisk = 0; imgLoads = imgEvict = imgFail = invReq = invRun = 0; why.clear(); }

    static synchronized String text() {
        int m = (int) Math.min(n, N);
        StringBuilder b = new StringBuilder("Ydelse: " + Q.name() + "\nRetroView onDraw · " + frames + " frames siden " + (System.currentTimeMillis() - since) / 1000 + " s\n");
        if (m == 0) return b.append("(ingen frames endnu)\n").toString();
        long[] s = Arrays.copyOf(ring, m);
        if (n > N) s = ring.clone();
        Arrays.sort(s);
        b.append(String.format(Locale.US, "ms  p50 %.1f · p90 %.1f · p99 %.1f · max %.1f  (seneste %d)\n",
                s[m / 2] / 1e6, s[(int) (m * 0.9)] / 1e6, s[Math.min(m - 1, (int) (m * 0.99))] / 1e6, s[m - 1] / 1e6, m));
        b.append("BUDGET p90 <= 50 ms: ").append(s[(int) (m * 0.9)] <= 50_000_000L ? "OK" : "OVER").append('\n');
        for (Map.Entry<String, long[]> e : sec.entrySet()) {
            long[] a = e.getValue();
            b.append(String.format(Locale.US, "  %-22s avg %6.2f ms · max %6.2f ms · %d gange\n", e.getKey(), a[0] / 1e6 / Math.max(1, a[1]), a[2] / 1e6, a[1]));
        }
        b.append(String.format(Locale.US, "billeder: %d hentet (%d fra disk) · %d smidt ud af cachen · %d fejl · cache %d/%d KB · %d poster\n",
                imgLoads, imgDisk, imgEvict, imgFail, Img.cache.size() / 1024, Img.cache.maxSize() / 1024, Img.cache.snapshot().size()));
        b.append(String.format(Locale.US, "gentegn: %d billed-anmodninger · %d udført\n", invReq, invRun));
        b.append("næste billede bedt om af:");
        for (java.util.Map.Entry<String, int[]> e : why.entrySet()) b.append(" ").append(e.getKey()).append("=").append(e.getValue()[0]);
        b.append("\n");
        return b.toString();
    }
}
