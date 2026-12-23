package dk.sefblood.retrovision;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 70s-style programme grid: RetroVision's own channels plus every M3U channel with XMLTV data. */
public class GuideActivity extends Activity {
    public static volatile List<Item> live = new ArrayList<>();

    static class P { String title = "", desc = ""; long start, end; }
    static class GRow { Item ch; final List<P> progs = new ArrayList<>(); }

    static final long SPAN = 3 * 3_600_000L, STEP = 1_800_000L;
    final List<GRow> rows = new ArrayList<>();
    final List<Item> rvList = new ArrayList<>(), pxList = new ArrayList<>();
    final Handler h = new Handler(Looper.getMainLooper());
    int r, pi;
    long winStart;
    int noGuide;                                                        // 2.4: live channels whose guide data we don't have
    String status = "Indlæser programoversigten…", flash;
    long flashAt;
    GView gv;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        gv = new GView(this);
        setContentView(gv);
        long now = System.currentTimeMillis();
        winStart = now - now % STEP;
        build();
    }

    @Override protected void onResume() { super.onResume(); Remote.setTop(this); }

    void build() {
        Net.IO.execute(() -> {
            List<GRow> out = new ArrayList<>();
            List<Item> rvs = new ArrayList<>();
            long from = winStart - 2 * 3_600_000L, to = winStart + 24 * 3_600_000L;
            for (int i = 0; i < Schedule.IDS.length; i++) {
                if (Store.kid() && i != 2) continue;
                GRow g = new GRow();
                if (i == 3 && Store.favs().isEmpty()) continue;
                g.ch = Schedule.channel(i);
                rvs.add(g.ch);
                try {
                    for (Schedule.Slot s : Schedule.range(i, from, to)) { P p = new P(); p.title = s.it.title; p.desc = s.it.desc; p.start = s.start; p.end = s.end; g.progs.add(p); }
                } catch (Exception ignored) { }
                if (g.progs.isEmpty()) { P p = new P(); p.title = "Ingen forbindelse til programarkivet"; p.start = from; p.end = to; g.progs.add(p); }
                out.add(g);
            }
            List<Item> pxs = new ArrayList<>();
            if (!Store.kid() && Plex.configured()) {
                List<Item> chs = PlexTV.known();
                if (chs.isEmpty()) try { chs = PlexTV.channels(); } catch (Exception ignored) { }
                for (Item ch : chs) {
                    GRow g = new GRow();
                    g.ch = ch;
                    try {
                        for (Schedule.Slot s : PlexTV.range(ch.id, from, to)) { P p = new P(); p.title = s.it.title; p.desc = s.it.sub.isEmpty() ? s.it.desc : s.it.sub + " · " + s.it.desc; p.start = s.start; p.end = s.end; g.progs.add(p); }
                    } catch (Exception ignored) { }
                    if (g.progs.isEmpty()) continue;
                    pxs.add(ch);
                    out.add(g);
                }
            }
            int none = 0;
            if (!Store.kid()) {
                for (Item ch : live) {
                    String k = Epg.keyFor(ch);
                    if (k == null) none++;
                    if (k == null || out.size() > 200) continue;
                    GRow g = new GRow();
                    g.ch = ch;
                    for (Epg.Prog e : Epg.map.get(k)) { P p = new P(); p.title = e.title; p.desc = e.desc; p.start = e.start; p.end = e.end; g.progs.add(p); }
                    if (!g.progs.isEmpty()) out.add(g);
                }
            }
            final int without = none;
            h.post(() -> {
                rows.clear(); rows.addAll(out);
                rvList.clear(); rvList.addAll(rvs);
                pxList.clear(); pxList.addAll(pxs);
                status = rows.size() <= 3 && !Store.kid() ? "Tilføj en XMLTV-guide under LIVE TV → Guide & kilde for at se M3U-kanalernes programmer" : "";
                noGuide = without;
                r = 0;
                pi = indexAt(System.currentTimeMillis());
                gv.invalidate();
            });
        });
    }

    int indexAt(long t) {
        if (rows.isEmpty()) return 0;
        List<P> l = rows.get(r).progs;
        for (int i = 0; i < l.size(); i++) if (l.get(i).end > t) return i;
        return Math.max(0, l.size() - 1);
    }

    P cur() {
        if (rows.isEmpty()) return null;
        List<P> l = rows.get(r).progs;
        return l.isEmpty() ? null : l.get(Math.min(pi, l.size() - 1));
    }

    void ensureVisible() {
        P p = cur();
        if (p == null) return;
        if (p.start < winStart && p.end <= winStart + STEP) winStart = Math.max(p.start - p.start % STEP, System.currentTimeMillis() - 2 * 3_600_000L);
        if (p.start >= winStart + SPAN - STEP) winStart = p.start - p.start % STEP - STEP;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (e.getAction() != KeyEvent.ACTION_DOWN) return k == KeyEvent.KEYCODE_BACK || super.dispatchKeyEvent(e);
        if (MainActivity.held(e)) return true;
        if (rows.isEmpty()) { if (k == KeyEvent.KEYCODE_BACK) finish(); return true; }
        P p = cur();
        long focusT = p == null ? System.currentTimeMillis() : Math.max(p.start, Math.max(winStart, System.currentTimeMillis()));
        switch (k) {
            case KeyEvent.KEYCODE_BACK: finish(); return true;
            case KeyEvent.KEYCODE_DPAD_UP: if (r > 0) { r--; pi = indexAt(focusT); } break;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (r < rows.size() - 1) { r++; pi = indexAt(focusT); } break;
            case KeyEvent.KEYCODE_DPAD_LEFT: if (pi > 0) pi--; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: if (pi < rows.get(r).progs.size() - 1) pi++; break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: {
                long now = System.currentTimeMillis();
                if (p != null && p.start <= now && now < p.end) play();
                else if (p != null && p.start > now) {
                    boolean on = Store.toggleReminder(rows.get(r).ch, p.title, p.start);
                    flash = on ? "⏰ Påmindelse sat · kl. " + hm(p.start) : "Påmindelse fjernet";
                    flashAt = SystemClock.uptimeMillis();
                }
                break;
            }
            default: return super.dispatchKeyEvent(e);
        }
        ensureVisible();
        gv.invalidate();
        return true;
    }

    void play() {
        Item ch = rows.get(r).ch;
        if ("rvch".equals(ch.kind)) { PlayerActivity.start(this, rvList, Math.max(0, rvList.indexOf(ch))); return; }
        if ("pxch".equals(ch.kind)) { PlayerActivity.start(this, pxList, Math.max(0, pxList.indexOf(ch))); return; }
        List<Item> l = new ArrayList<>(live);
        int i = l.indexOf(ch);
        PlayerActivity.start(this, l, Math.max(0, i));
    }

    static String hm(long t) { return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(t)); }

    class GView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Typeface serif = Typeface.create(Typeface.SERIF, Typeface.BOLD), cond = Typeface.create("sans-serif-condensed", Typeface.NORMAL), condB = Typeface.create("sans-serif-condensed", Typeface.BOLD);
        final RectF rf = new RectF();

        GView(Context c) { super(c); setFocusable(true); postTick(); }

        void postTick() { postDelayed(() -> { invalidate(); postTick(); }, 30_000); }

        void text(Canvas c, String s, float x, float y, Typeface tf, float size, int col, Paint.Align a) {
            tp.setTypeface(tf); tp.setTextSize(size); tp.setColor(col); tp.setTextAlign(a); c.drawText(s, x, y, tp);
        }

        String ell(String s, float w) {
            if (s == null) return "";
            if (tp.measureText(s) <= w) return s;
            int n = tp.breakText(s, true, Math.max(0, w - tp.measureText("…")), null);
            return n <= 0 ? "" : s.substring(0, n).trim() + "…";
        }

        @Override protected void onDraw(Canvas c) {
            c.drawColor(0xFF0A0F18);
            c.save();
            c.scale(getWidth() / 1920f, getHeight() / 1080f);
            long now = System.currentTimeMillis();
            text(c, "TV-GUIDE", 60, 92, serif, 52, 0xFFF3E6C8, Paint.Align.LEFT);
            text(c, new SimpleDateFormat("EEEE d. MMM", new Locale("da", "DK")).format(new Date(winStart)) + (noGuide > 0 ? "  ·  " + noGuide + " live-kanaler uden programdata vises ikke" : ""), 350, 92, condB, 24, 0xFFE8B04A, Paint.Align.LEFT);
            text(c, hm(now), 1860, 92, condB, 44, 0xFFF3E6C8, Paint.Align.RIGHT);
            P f = cur();
            rf.set(60, 120, 1860, 290);
            p.setColor(0xD9111A28); c.drawRoundRect(rf, 20, 20, p);
            if (f != null && !rows.isEmpty()) {
                Item ch = rows.get(r).ch;
                tp.setTypeface(serif); tp.setTextSize(40);
                text(c, ell(f.title, 1700), 90, 180, serif, 40, 0xFFF3E6C8, Paint.Align.LEFT);
                String when = hm(f.start) + "–" + hm(f.end) + "  ·  " + ("rvch".equals(ch.kind) ? "RV" + ch.num : String.format(Locale.US, "%02d", ch.num)) + " " + ch.title + "  ·  " + ("rvch".equals(ch.kind) ? "RetroVisions egen plan" : "pxch".equals(ch.kind) ? "Egen plan af dit Plex-bibliotek" : "Sendeplan fra XMLTV-guiden");
                boolean on = f.start <= now && now < f.end;
                text(c, when + (on ? "  ·  SENDES NU" : ""), 92, 222, condB, 26, on ? 0xFFFF8A7E : 0xFFB9BFC9, Paint.Align.LEFT);
                tp.setTypeface(cond); tp.setTextSize(24);
                text(c, ell(f.desc, 1700), 92, 262, cond, 24, 0xFF8C94A3, Paint.Align.LEFT);
            } else {
                text(c, status, 90, 215, cond, 28, 0xFFB9BFC9, Paint.Align.LEFT);
            }
            float x0 = 380, x1 = 1860, k = (x1 - x0) / SPAN, top = 330;
            for (long t = winStart; t <= winStart + SPAN - STEP; t += STEP) {
                float x = x0 + (t - winStart) * k;
                text(c, hm(t), x + 8, top + 6, condB, 24, 0xFFB9BFC9, Paint.Align.LEFT);
                p.setColor(0xFF1C2433); c.drawRect(x, top + 16, x + 2, 1020, p);
            }
            int rh = 82, first = Math.max(0, Math.min(r - 3, rows.size() - 8));
            float y = top + 30;
            for (int i = first; i < rows.size() && y < 1010; i++, y += rh) {
                GRow g = rows.get(i);
                boolean rowF = i == r;
                rf.set(60, y, 360, y + rh - 8);
                p.setColor(rowF ? 0xFF1E2A3D : 0xFF121A28); c.drawRoundRect(rf, 10, 10, p);
                boolean rv = "rvch".equals(g.ch.kind);
                text(c, rv ? "RV" + g.ch.num : String.format(Locale.US, "%02d", g.ch.num), 80, y + 48, condB, 26, rv ? 0xFFE5483B : 0xFFE8B04A, Paint.Align.LEFT);
                tp.setTypeface(cond); tp.setTextSize(24);
                text(c, ell(g.ch.title, 200), 150, y + 48, cond, 24, 0xFFE6E0D2, Paint.Align.LEFT);
                for (int j = 0; j < g.progs.size(); j++) {
                    P pr = g.progs.get(j);
                    float a = Math.max(x0, x0 + (pr.start - winStart) * k), b = Math.min(x1, x0 + (pr.end - winStart) * k);
                    if (b <= x0 + 2 || a >= x1) continue;
                    boolean foc = rowF && j == pi;
                    boolean on = pr.start <= now && now < pr.end;
                    rf.set(a + 3, y, b - 3, y + rh - 8);
                    p.setColor(foc ? 0xFFE8B04A : on ? 0xFF22304A : 0xFF151D2C);
                    c.drawRoundRect(rf, 8, 8, p);
                    tp.setTypeface(condB); tp.setTextSize(23);
                    boolean rem = pr.start > now && Store.hasReminder(g.ch.key(), pr.start);
                    text(c, ell((rem ? "⏰ " : "") + pr.title, b - a - 26), a + 14, y + 34, condB, 23, foc ? 0xFF15100A : 0xFFF3E6C8, Paint.Align.LEFT);
                    tp.setTypeface(cond); tp.setTextSize(19);
                    if (b - a > 90) text(c, hm(pr.start), a + 14, y + 62, cond, 19, foc ? 0xFF3A2A10 : 0xFF8C94A3, Paint.Align.LEFT);
                }
            }
            if (now >= winStart && now < winStart + SPAN) {
                float nx = x0 + (now - winStart) * k;
                p.setColor(0xFFE5483B); c.drawRect(nx - 1.5f, top + 16, nx + 1.5f, 1020, p);
            }
            p.setColor(0xF2070B12); c.drawRect(0, 1034, 1920, 1080, p);
            String hint = !status.isEmpty() && !rows.isEmpty() ? status : "[▲ ▼] KANAL  ·  [◀ ▶] PROGRAM  ·  [OK] SE NU / SÆT PÅMINDELSE  ·  [TILBAGE] LUK";
            tp.setTypeface(cond); tp.setTextSize(21);
            text(c, ell(hint, 1800), 60, 1065, cond, 21, 0xFFB9BFC9, Paint.Align.LEFT);
            if (flash != null && SystemClock.uptimeMillis() - flashAt < 2500) {
                tp.setTypeface(condB); tp.setTextSize(28);
                float fw = tp.measureText(flash) + 60;
                rf.set(960 - fw / 2, 950, 960 + fw / 2, 1010);
                p.setColor(0xF01A2333); c.drawRoundRect(rf, 30, 30, p);
                text(c, flash, 960, 990, condB, 28, 0xFFF3E6C8, Paint.Align.CENTER);
                postInvalidateDelayed(2600);
            }
            c.restore();
        }
    }
}
