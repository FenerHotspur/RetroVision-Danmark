package dk.sefblood.retrovision;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.view.View;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small async image cache: downsampled, memory-bounded. */
public final class Img {
    static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>((int) Math.min(64L << 20, Runtime.getRuntime().maxMemory() / 4)) {   // smaller on low-memory TVs
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
        @Override protected void entryRemoved(boolean evicted, String k, Bitmap o, Bitmap n) { if (evicted) Perf.imgEvict++; }   // 2.0: counted in /perf
    };
    static final Set<String> pending = Collections.synchronizedSet(new HashSet<>());
    /** 2.3: url → when it failed. Tried again after a minute; before, one failure (Plex PC asleep) left the picture away until restart. */
    static final java.util.Map<String, Long> failed = new java.util.concurrent.ConcurrentHashMap<>();
    static final ExecutorService EX = Executors.newFixedThreadPool(4);
    /** 2.3: downloaded pictures on disk (60 MB), so covers don't come over the network again after a restart or a cache eviction. */
    static volatile java.io.File dir;

    static void disk(java.io.File d) {
        d.mkdirs(); dir = d;
        EX.execute(() -> {
            java.io.File[] fs = d.listFiles();
            if (fs == null) return;
            long sum = 0; for (java.io.File f : fs) sum += f.length();
            if (sum < 60L << 20) return;
            final java.util.Map<java.io.File, Long> age = new java.util.HashMap<>();
            for (java.io.File f : fs) age.put(f, f.lastModified());
            java.util.Arrays.sort(fs, (a, b) -> Long.compare(age.get(a), age.get(b)));
            for (java.io.File f : fs) { if (sum < 40L << 20) break; sum -= f.length(); f.delete(); }
        });
    }

    static byte[] load(String url) throws Exception {
        if (dir == null) return Net.bytes(url, 4_000_000);
        int ph = url.indexOf("/photo/:/");                                  // Plex: the same cover whatever the server's address; the token never matters
        String k = (ph > 0 ? url.substring(ph) : url).replaceAll("[?&]X-Plex-Token=[^&]*", "");
        byte[] h = java.security.MessageDigest.getInstance("SHA-1").digest(k.getBytes("UTF-8"));
        java.io.File f = new java.io.File(dir, String.format("%040x", new java.math.BigInteger(1, h)));
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < 14L * 86_400_000L) {
            try (java.io.FileInputStream in = new java.io.FileInputStream(f)) { byte[] d = Net.read(in, 4_000_000); if (d.length > 0) { Perf.imgDisk++; return d; } } catch (Exception ignored) { }
        }
        byte[] d = Net.bytes(url, 4_000_000);
        java.io.File t = new java.io.File(dir, f.getName() + "." + Thread.currentThread().getId());
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(t)) { o.write(d); } catch (Exception e) { t.delete(); return d; }
        if (!t.renameTo(f)) t.delete();
        return d;
    }

    static volatile long invAt, invSet;
    static volatile boolean invPending;

    /**
     * 1.20: when a screen full of pictures arrives, the menu is redrawn at most every 120 ms instead of once per picture
     * (on the Thomson TV a menu frame costs ~30 ms, so 100 covers meant 100 back-to-back redraws).
     */
    static void inval(View v) {
        if (!(v instanceof RetroView)) { v.postInvalidate(); return; }
        long now = android.os.SystemClock.uptimeMillis();
        Perf.invReq++;
        if (invPending && now - invSet < 1000) return;                     // a stuck request (detached view) expires after 1 s
        invPending = true; invSet = now;
        long wait = Math.max(0, 120 - (android.os.SystemClock.uptimeMillis() - invAt));
        v.postDelayed(() -> { invPending = false; invAt = android.os.SystemClock.uptimeMillis(); Perf.invRun++; v.invalidate(); }, wait);
    }

    /** Full-screen art: decoded to at least 960 px wide. */
    public static Bitmap get(String url, View v) { return get(url, v, 960); }

    /**
     * 1.18: cards ask for a small copy (maxW ≈ 480, RGB_565), so a screen full of rows fits in the cache.
     * Before, every card was decoded as large as hero art; the cache overflowed and pictures kept vanishing and reloading (flashing).
     */
    public static Bitmap get(String url0, View v, int maxW) {
        if (url0 == null || url0.isEmpty()) return null;
        final String url = Plex.fix(url0);
        final String key = maxW >= 960 ? url : url + "#" + maxW;
        Bitmap b = cache.get(key);
        if (b != null) return b;
        Long ft = failed.get(url);
        if (ft != null && System.currentTimeMillis() - ft < 60_000) return null;
        if (!pending.add(key)) return null;
        EX.execute(() -> {
            try {
                if (url.startsWith("content://")) {
                    Bitmap t = null;
                    if (android.os.Build.VERSION.SDK_INT >= 29)
                        t = v.getContext().getContentResolver().loadThumbnail(android.net.Uri.parse(url), new android.util.Size(384, 216), null);
                    if (t != null) cache.put(key, t); else failed.put(url, System.currentTimeMillis());
                    return;
                }
                byte[] d = load(url);
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(d, 0, d.length, o);
                int s = 1;
                while (o.outWidth / (s * 2) >= maxW) s *= 2;                 // hero art stays sharp, cards stay small
                BitmapFactory.Options o2 = new BitmapFactory.Options();
                o2.inSampleSize = s;
                if (maxW < 960) o2.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap bm = BitmapFactory.decodeByteArray(d, 0, d.length, o2);
                if (bm != null && maxW < 960 && bm.getWidth() > maxW * 1.4f) {
                    Bitmap sc = Bitmap.createScaledBitmap(bm, maxW, Math.max(1, maxW * bm.getHeight() / bm.getWidth()), true);
                    if (sc != bm) bm.recycle();
                    bm = sc;
                }
                if (bm != null) { bm.prepareToDraw(); cache.put(key, bm); failed.remove(url); Perf.imgLoads++; }   // GPU upload ahead of the frame that shows it
                else { failed.put(url, System.currentTimeMillis()); Perf.imgFail++; }
            } catch (Throwable e) {
                failed.put(url, System.currentTimeMillis());
            } finally {
                pending.remove(key);
                inval(v);
            }
        });
        return null;
    }
}
