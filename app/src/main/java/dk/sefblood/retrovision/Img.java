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
    static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>((int) Math.min(40L << 20, Runtime.getRuntime().maxMemory() / 6)) {   // smaller on low-memory TVs
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    static final Set<String> pending = Collections.synchronizedSet(new HashSet<>());
    static final Set<String> failed = Collections.synchronizedSet(new HashSet<>());
    static final ExecutorService EX = Executors.newFixedThreadPool(3);

    public static Bitmap get(String url, View v) {
        if (url == null || url.isEmpty()) return null;
        Bitmap b = cache.get(url);
        if (b != null) return b;
        if (failed.contains(url) || !pending.add(url)) return null;
        EX.execute(() -> {
            try {
                if (url.startsWith("content://")) {
                    Bitmap t = null;
                    if (android.os.Build.VERSION.SDK_INT >= 29)
                        t = v.getContext().getContentResolver().loadThumbnail(android.net.Uri.parse(url), new android.util.Size(384, 216), null);
                    if (t != null) cache.put(url, t); else failed.add(url);
                    return;
                }
                byte[] d = Net.bytes(url, 4_000_000);
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(d, 0, d.length, o);
                int s = 1;
                while (o.outWidth / (s * 2) >= 960) s *= 2;                  // keep hero art sharp on big screens
                BitmapFactory.Options o2 = new BitmapFactory.Options();
                o2.inSampleSize = s;
                Bitmap bm = BitmapFactory.decodeByteArray(d, 0, d.length, o2);
                if (bm != null) cache.put(url, bm); else failed.add(url);
            } catch (Throwable e) {
                failed.add(url);
            } finally {
                pending.remove(url);
                v.postInvalidate();
            }
        });
        return null;
    }
}
