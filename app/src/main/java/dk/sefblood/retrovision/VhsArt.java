package dk.sefblood.retrovision;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.LruCache;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 2.4: photorealistic tapes. The cassette, the rental case, the home tapes and the wooden shelves are 3D models rendered in Blender
 * (art/vhs, original work); each film's own artwork is printed into them here. The render is one overlay: its alpha carries the light and
 * wear, its colour the gloss and the plastic, so any cover underneath looks like paper behind the case's clear film.
 * Every finished tape is baked once on a worker thread and only copied while the shelves move.
 */
final class VhsArt {
    private VhsArt() { }
    static final ExecutorService EX = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "rv-vhs"); t.setPriority(Thread.MIN_PRIORITY + 1); return t; });
    /** Margin round a baked tape, for its shadow (layout units). */
    static final float M = 12;
    static final LruCache<String, Bitmap> made = new LruCache<String, Bitmap>((int) Math.min(12L << 20, Runtime.getRuntime().maxMemory() / 16)) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    static final LruCache<Integer, Bitmap> raw = new LruCache<Integer, Bitmap>(5 << 20) { @Override protected int sizeOf(Integer k, Bitmap b) { return b.getByteCount(); } };
    static final Set<String> busy = Collections.synchronizedSet(new HashSet<>());
    static final int[] CASE = {R.drawable.vhs_case0, R.drawable.vhs_case1, R.drawable.vhs_case2, R.drawable.vhs_case3},
            STACK = {R.drawable.vhs_stack0, R.drawable.vhs_stack1, R.drawable.vhs_stack2}, EMPTY = {R.drawable.vhs_empty0, R.drawable.vhs_empty1, R.drawable.vhs_empty2};
    // where cover, spine and label lie in the renders (art/vhs/quads.json): TL TR BR BL as parts of the picture
    static final float[] Q_CASE = {/*CASE*/0.0144f, 0.00887f, 0.9856f, 0.00887f, 0.9856f, 0.99113f, 0.0144f, 0.99113f}, Q_COVER = {/*COVER*/0.13579f, 0.07326f, 0.42899f, 0.07099f, 0.43162f, 0.82353f, 0.15011f, 0.87336f}, Q_SPINE = {/*SPINE*/0.1144f, 0.07209f, 0.12919f, 0.07318f, 0.14375f, 0.87162f, 0.12911f, 0.84772f}, Q_LABEL = {/*LABEL*/0.59188f, 0.55585f, 0.77892f, 0.56724f, 0.77448f, 0.74559f, 0.58698f, 0.73034f}, Q_TAPE = {/*TAPE*/0.315f, 0.2802f, 0.685f, 0.2802f, 0.685f, 0.65946f, 0.315f, 0.65946f}, Q_EDGE = {/*EDGE*/0.06418f, 0.00887f, 0.93582f, 0.00887f, 0.93582f, 0.99113f, 0.06418f, 0.99113f};

    static final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);            // worker thread only
    static final Typeface cond = Typeface.create("sans-serif-condensed", Typeface.BOLD), hand = Typeface.create("casual", Typeface.BOLD), med = Typeface.create("sans-serif-condensed", Typeface.NORMAL);

    static Bitmap raw(Resources r, int id) {
        Bitmap b = raw.get(id);
        if (b == null) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false; if ((id == R.drawable.vhs_hero || id == R.drawable.vhs_tape) && r.getDisplayMetrics().widthPixels <= 1920) o.inSampleSize = 2; b = BitmapFactory.decodeResource(r, id, o); if (b != null) raw.put(id, b); }
        return b;
    }

    /** Shrinks in halves first: one big step would leave jagged letters and edges. */
    static Bitmap shrink(Bitmap b, int w, int h) {
        final Bitmap src = b;
        while (b.getWidth() >= w * 2 && b.getHeight() >= h * 2) { Bitmap n = Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true); done(b, src, n); b = n; }
        if (b.getWidth() == w && b.getHeight() == h) return b;
        Bitmap n = Bitmap.createScaledBitmap(b, Math.max(1, w), Math.max(1, h), true); done(b, src, n);
        return n;
    }
    /** 2.5: in-between pictures are given back at once; they waited for the garbage collector and a full shop held tens of MB of them. */
    static void done(Bitmap b, Bitmap... keep) { for (Bitmap k : keep) if (k == b) return; b.recycle(); }
    /** 2.5: the four rental cases at shelf size, shrunk once instead of once per tape (worker thread only). */
    static final java.util.HashMap<String, Bitmap> cases = new java.util.HashMap<>();
    static Bitmap caseAt(Resources r, int i, int w, int h) {
        String k = i + "|" + w + "|" + h; Bitmap b = cases.get(k);
        if (b == null) { if (cases.size() >= 12) cases.clear(); b = shrink(raw(r, CASE[i]), w, h); cases.put(k, b); }
        return b;
    }

    interface Maker { Bitmap make() throws Exception; }
    /** The baked picture, or null while a worker makes it (then the view is drawn again). */
    static Bitmap get(String key, RetroView v, Maker m) {
        Bitmap b = made.get(key);
        if (b != null || !busy.add(key)) return b;
        EX.execute(() -> {
            try { Bitmap n = m.make(); if (n != null) { n.prepareToDraw(); made.put(key, n); } }
            catch (Throwable e) { Health.event(HealthCore.WARNING, Health.APP, "kassette kunne ikke tegnes: " + e); }
            finally { busy.remove(key); v.post(v::invalidate); }
        });
        return null;
    }
    static float scale(RetroView v) { return Math.max(0.5f, v.getWidth() / RetroView.W); }

    /** A shelf object without a title of its own (home tapes, empty rental cases), with its shadow. */
    static Bitmap prop(RetroView v, int id, float w, float h) {
        float s = scale(v);
        return get("p" + id + "|" + (int) w + "|" + s, v, () -> {
            Bitmap o = Bitmap.createBitmap(Math.round((w + 2 * M) * s), Math.round((h + 2 * M) * s), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(o); shadow(c, s, w, h);
            c.drawBitmap(shrink(raw(v.getResources(), id), Math.round(w * s), Math.round(h * s)), M * s, M * s, null);
            return o;
        });
    }

    /** The wooden counter and shelves; 1920 × 520 of the layout. */
    static Bitmap room(RetroView v) { float s = scale(v); return get("room" + s, v, () -> { BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false; return BitmapFactory.decodeResource(v.getResources(), R.drawable.vhs_room, o); }); }

    static void shadow(Canvas c, float s, float w, float h) {
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0xB0000000); p.setMaskFilter(new BlurMaskFilter(6 * s, BlurMaskFilter.Blur.NORMAL));
        c.drawRect((M + 3) * s, (M + 5) * s, (M + w + 4) * s, (M + h - 2) * s, p); p.setMaskFilter(null);
    }

    static boolean poster(Bitmap b) { return b.getWidth() < b.getHeight() * 0.85f; }

    /** YouTube's 4:3 pictures of 16:9 videos carry black bars: only the picture itself is printed. */
    static Rect part(Item it, Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        if (Yvonne.art(it).contains("ytimg.com") && w * 3 > h * 3.9f && w * 3 < h * 4.1f) { int nh = w * 9 / 16; return new Rect(0, (h - nh) / 2, w, (h + nh) / 2); }
        return new Rect(0, 0, w, h);
    }

    /** A dark ink colour from the picture, so the printed parts of a case belong to its film. */
    static int tone(Item it, Bitmap b) {
        int c;
        if (b != null) { Bitmap t = shrink(b, 2, 2); int r = 0, g = 0, bl = 0; for (int i = 0; i < 4; i++) { int q = t.getPixel(i % 2, i / 2); r += q >> 16 & 255; g += q >> 8 & 255; bl += q & 255; } c = 0xFF000000 | r / 4 << 16 | g / 4 << 8 | bl / 4; }
        else c = it.tint != 0 ? it.tint : RetroView.SPINES[Math.abs(it.key().hashCode()) % RetroView.SPINES.length];
        float[] h = new float[3]; android.graphics.Color.colorToHSV(c, h);
        h[1] = Math.min(0.75f, h[1] * 1.35f); h[2] = Math.max(0.13f, Math.min(0.30f, h[2] * 0.6f));
        return android.graphics.Color.HSVToColor(h);
    }

    static List<String> wrap(String t, float w, int max) {
        List<String> l = new ArrayList<>(); String cur = "";
        for (String x : t.split("\\s+")) {
            String n = cur.isEmpty() ? x : cur + " " + x;
            if (cur.isEmpty() || p.measureText(n) <= w) cur = n; else { l.add(cur); cur = x; }
        }
        l.add(cur);
        if (l.size() > max) { l = new ArrayList<>(l.subList(0, max)); l.set(max - 1, l.get(max - 1) + "…"); }
        for (int i = 0; i < l.size(); i++) if (p.measureText(l.get(i)) > w) { int k = p.breakText(l.get(i), true, w - p.measureText("…"), null); l.set(i, l.get(i).substring(0, Math.max(1, k)) + "…"); }
        return l;
    }
    static void centre(Canvas c, List<String> l, float x, float top, float bottom, float size, int col) {
        float lh = size * 1.04f, y = (top + bottom) / 2 - lh * l.size() / 2 + size * 0.80f;
        p.setColor(col); p.setTextAlign(Paint.Align.CENTER); for (String t : l) { c.drawText(t, x, y, p); y += lh; }
        p.setTextAlign(Paint.Align.LEFT);
    }

    /** The printed insert of a case, w × h pixels. A film poster keeps its own shape and fills the width, with the title on the strip below.
     *  A still or a video picture is never stretched up to a poster: it is printed whole on the shop's own sleeve, with the title above it. */
    static void insert(Canvas c, Item it, String name, Bitmap b, float w, float h) {
        p.setShader(null); p.setMaskFilter(null); p.setStyle(Paint.Style.FILL); p.setFilterBitmap(true);
        int tone = tone(it, b), light = 0xFFF4EDDF;
        p.setShader(new LinearGradient(0, 0, 0, h, RetroView.lighten(tone, 0.10f), RetroView.darken(tone, 0.35f), Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p); p.setShader(null);
        String T = name.toUpperCase(RetroView.DA);
        if (b != null && poster(b)) {
            float strip = h * 0.088f, ph = Math.min(h - strip, w * b.getHeight() / b.getWidth()), pw = ph * b.getWidth() / b.getHeight();
            p.setColor(0xFFFFFFFF); Bitmap f = shrink(b, Math.round(Math.min(pw, b.getWidth())), Math.round(Math.min(pw, b.getWidth()) * b.getHeight() / b.getWidth()));
            c.drawBitmap(f, null, new RectF((w - pw) / 2, 0, (w + pw) / 2, ph), p);
            float sz = (h - ph) * 0.62f; sz = Math.min(sz, h * 0.062f); p.setTypeface(cond); p.setTextSize(sz);
            while (p.measureText(T) > w * 0.92f && sz > h * 0.047f) { sz *= 0.95f; p.setTextSize(sz); }
            centre(c, wrap(T, w * 0.94f, 1), w / 2, ph, h, sz, light);
            return;
        }
        float bar = h * 0.062f;
        p.setColor(light); c.drawRect(0, 0, w, bar, p);
        p.setTypeface(cond); p.setTextSize(bar * 0.68f); p.setColor(0xFF1A1512); c.drawText("YVONNES VIDEO", w * 0.05f, bar * 0.76f, p);
        p.setTextAlign(Paint.Align.RIGHT); c.drawText("VHS", w * 0.95f, bar * 0.76f, p); p.setTextAlign(Paint.Align.LEFT);
        Rect src = b == null ? null : part(it, b);
        float ih = src == null ? 0 : w * src.height() / src.width(), iy = h * 0.40f;
        if (ih > h * 0.46f) ih = h * 0.46f;
        float sz = h * 0.105f; p.setTypeface(cond); p.setTextSize(sz); List<String> l = wrap(T, w * 0.90f, 9);
        int most = src == null ? 5 : 3;
        while ((l.size() > most || widest(l) > w * 0.90f) && sz > h * 0.052f) { sz *= 0.93f; p.setTextSize(sz); l = wrap(T, w * 0.90f, 9); }
        centre(c, wrap(T, w * 0.90f, most), w / 2, bar, src == null ? h * 0.78f : iy, sz, light);
        if (src != null) {
            float iw = ih * src.width() / src.height();
            p.setColor(0xFF000000); c.drawRect(0, iy, w, iy + ih, p); p.setColor(0xFFFFFFFF); c.drawBitmap(b, src, new RectF((w - iw) / 2, iy, (w + iw) / 2, iy + ih), p);
        }
        int[] line = {0xFFC8452F, 0xFFE0A03C, 0xFF3E8E8A};
        for (int i = 0; i < 3; i++) { p.setColor(line[i]); float y = h * (0.875f + i * 0.014f); c.drawRect(0, y, w, y + h * 0.009f, p); }
        p.setTypeface(med); p.setTextSize(h * 0.045f);
        String sub = RetroView.tidy(it.sub).split("·")[0].trim(); if (!it.studio.isEmpty() && "yt".equals(it.kind)) sub = it.studio;
        if (!sub.isEmpty()) centre(c, wrap(sub, w * 0.9f, 1), w / 2, h * 0.925f, h * 0.995f, h * 0.045f, 0xFFD9CFBD);
    }
    static float widest(List<String> l) { float m = 0; for (String s : l) m = Math.max(m, p.measureText(s)); return m; }

    /** One finished tape on the shelf (with margin M for the shadow). */
    static Bitmap tape(RetroView v, Item it, String name, float w, float h) {
        float s = scale(v); String url = Yvonne.art(it);
        Bitmap b = Img.get(url, v, w > 100 ? 480 : 240);
        final Bitmap b1 = b == null && w > 100 ? Img.get(url, v, 240) : b;
        boolean rec = Store.isRec(it);
        String key = "t|" + it.key() + "|" + name + "|" + (int) w + "|" + s + (rec ? "R" : "") + (b1 == null ? "" : "|" + url.hashCode() + "|" + b1.getWidth());
        return get(key, v, () -> {
            Bitmap o = Bitmap.createBitmap(Math.round((w + 2 * M) * s), Math.round((h + 2 * M) * s), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(o); shadow(c, s, w, h);
            float W = w * s, H = h * s;
            c.translate(M * s, M * s);
            c.save(); float x0 = Q_CASE[0] * W, y0 = Q_CASE[1] * H, x1 = Q_CASE[2] * W, y1 = Q_CASE[5] * H; c.clipRect(x0, y0, x1, y1); c.translate(x0, y0); insert(c, it, name, b1, x1 - x0, y1 - y0); c.restore();
            Bitmap f = caseAt(v.getResources(), Math.abs(it.key().hashCode() % 4), Math.round(W), Math.round(H));
            p.setColor(0xFFFFFFFF); c.drawBitmap(f, null, new RectF(0, 0, W, H), p);
            if (rec) { p.setColor(0xFFE8261A); c.drawCircle(W - 10 * s, 11 * s, 4.5f * s, p); }
            return o;
        });
    }

    static void warp(Canvas c, Bitmap b, float[] q, float w, float h) {
        float[] d = new float[8]; for (int i = 0; i < 8; i++) d[i] = q[i] * (i % 2 == 0 ? w : h);
        Matrix m = new Matrix(); m.setPolyToPoly(new float[]{0, 0, b.getWidth(), 0, b.getWidth(), b.getHeight(), 0, b.getHeight()}, 0, d, 0, 4);
        p.setShader(null); p.setColor(0xFFFFFFFF); c.drawBitmap(b, m, p);
    }

    /** The chosen film: its case turned a little, and its cassette with a handwritten label beside it. 820 × 520 of the layout. */
    static Bitmap hero(RetroView v, Item it, String name) {
        float s = scale(v); String url = Yvonne.art(it); final Bitmap b = Img.get(url, v, 480); boolean rec = Store.isRec(it);
        return get("h|" + it.key() + "|" + name + "|" + s + (rec ? "R" : "") + (b == null ? "" : "|" + url.hashCode()), v, () -> {
            int W = Math.round(820 * s), H = Math.round(520 * s);
            Bitmap o = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(o);
            int cw = Math.round(330 * s), ch = Math.round(cw * 19.94f / 12.04f);
            Bitmap f = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888); insert(new Canvas(f), it, name, b, cw, ch); warp(c, f, Q_COVER, W, H); f.recycle();
            int sw = Math.round(60 * s), tone = tone(it, b); Bitmap e = Bitmap.createBitmap(sw, ch, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(e);
            k.drawColor(tone); p.setColor(0xFFF4EDDF); k.drawRect(0, 0, sw, ch * 0.075f, p); p.setTypeface(cond); p.setTextSize(sw * 0.38f); p.setColor(0xFF1A1512); p.setTextAlign(Paint.Align.CENTER); k.drawText("VHS", sw / 2f, ch * 0.055f, p); p.setTextAlign(Paint.Align.LEFT);
            k.save(); k.rotate(90, sw / 2f, ch * 0.54f); p.setTextSize(sw * 0.52f); String t = wrap(name.toUpperCase(RetroView.DA), ch * 0.84f, 1).get(0);
            p.setColor(0xFFF4EDDF); p.setTextAlign(Paint.Align.CENTER); k.drawText(t, sw / 2f, ch * 0.54f + sw * 0.18f, p); p.setTextAlign(Paint.Align.LEFT); k.restore();
            warp(c, e, Q_SPINE, W, H); e.recycle();
            Bitmap lb = label(it, name, Math.round(300 * s), Math.round(178 * s), rec); warp(c, lb, Q_LABEL, W, H); lb.recycle();
            Bitmap ov = raw(v.getResources(), R.drawable.vhs_hero); p.setColor(0xFFFFFFFF);
            Bitmap ov2 = shrink(ov, W, H); c.drawBitmap(ov2, 0, 0, null); done(ov2, ov);
            return o;
        });
    }

    /** The paper label on the cassette. */
    static Bitmap label(Item it, String name, int w, int h, boolean rec) {
        Bitmap o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(o);
        c.drawColor(0xFFF1E8D4); p.setShader(null); p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFB23A2C); c.drawRect(0, 0, w, h * 0.17f, p); p.setTypeface(cond); p.setTextSize(h * 0.115f); p.setColor(0xFFF8F0E0); c.drawText("YVONNES VIDEO · VESTERBRO", w * 0.04f, h * 0.128f, p);
        if (rec) { p.setTextAlign(Paint.Align.RIGHT); c.drawText("● REC", w * 0.96f, h * 0.128f, p); p.setTextAlign(Paint.Align.LEFT); }
        p.setColor(0x55806A50); for (int i = 0; i < 3; i++) c.drawRect(w * 0.05f, h * (0.46f + i * 0.21f), w * 0.95f, h * (0.46f + i * 0.21f) + Math.max(1, h * 0.007f), p);
        p.setTypeface(hand); float sz = h * 0.20f; p.setTextSize(sz); List<String> l = wrap(name, w * 0.88f, 3); while (l.size() > 2 && sz > h * 0.13f) { sz *= 0.93f; p.setTextSize(sz); l = wrap(name, w * 0.88f, 3); }
        l = wrap(name, w * 0.88f, 2); p.setColor(0xFF1E2850);
        for (int i = 0; i < l.size(); i++) c.drawText(l.get(i), w * 0.06f, h * (0.43f + i * 0.21f), p);
        p.setTextSize(h * 0.125f); p.setColor(0xFF4A4038); String sub = RetroView.tidy(it.sub).split("·")[0].trim(); if (!sub.isEmpty()) c.drawText(wrap(sub, w * 0.6f, 1).get(0), w * 0.06f, h * 0.85f, p);
        return o;
    }

    static final Paint fp = new Paint(Paint.FILTER_BITMAP_FLAG); static final RectF fr = new RectF();                  // drawing thread
    /** Light, wear and plastic of a real case over a cover that is drawn elsewhere (the VHS tab). */
    static void over(Canvas c, RetroView v, int seed, float x, float y, float w, float h) {
        int i = Math.abs(seed) % 4; float s = scale(v); Bitmap b = get("o" + i + "|" + (int) w + "x" + (int) h + "|" + s, v, () -> shrink(raw(v.getResources(), CASE[i]), Math.round(w * s), Math.round(h * s)));
        if (b != null) { fr.set(x, y, x + w, y + h); c.drawBitmap(b, null, fr, fp); }
    }
    static Bitmap edge(RetroView v) { return get("edge", v, () -> raw(v.getResources(), R.drawable.vhs_edge)); }
    static void warm(RetroView v) { room(v); edge(v); for (int i = 0; i < 3; i++) { prop(v, STACK[i], Yvonne.STACK, Yvonne.CH); prop(v, EMPTY[i], Yvonne.CW, Yvonne.CH); } }
    static void trim() { made.trimToSize(4 << 20); raw.evictAll(); }
}
