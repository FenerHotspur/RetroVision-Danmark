package dk.sefblood.retrovision;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** The whole home screen, drawn on one canvas with its own focus model (focus can never get lost). */
public class RetroView extends View {

    public interface Host {
        void onActivate(Item it);
        void onDetails(Item it);
        void onButton(String b, Item it);
        void onTab(int tab);
        void onExit();
        Info info(int tab, Item it);
        void onFocusChange(Item it);
    }

    public static class Info {
        public final String title, accent;
        public final List<String> lines = new ArrayList<>();
        public Info(String t, String a) { title = t; accent = a; }
        public Info add(String s) { lines.add(s); return this; }
    }

    public static class Row {
        public final String title;
        public boolean vhs, face, rank;   // rank: numbered like a top chart (cinema layout)      // face: covers turned out, like the new-releases wall in a rental store
        public final List<Item> items = new ArrayList<>();
        int col; float sx;
        public Row(String t) { title = t; }
    }

    public static final String[] TABS = {"NU", "LIVE TV", "VHS-BUTIK", "FILM", "SERIER", "MUSIK", "DOKUMENTAR", "ARKIV", "FAVORITTER", "INDSTILLINGER", "BØRNE-TV", "DK YOUTUBE"};
    public static final int T_NOW = 0, T_LIVE = 1, T_VHS = 2, T_FILM = 3, T_SERIES = 4, T_MUSIC = 5, T_DOC = 6, T_ARCH = 7, T_FAV = 8, T_SET = 9, T_KIDS = 10, T_DKYT = 11;
    public static final int[] ADULT = {0, 1, 2, 3, 4, 11, 10, 5, 6, 7, 8, 9}, KIDS = {T_NOW, T_KIDS, T_FAV};
    static final long SAVER_MS = 5 * 60_000L;
    static final int W = 1920, H = 1080;
    static int GOLD = 0xFFE8B04A, CREAM = 0xFFF3E6C8, TXT = 0xFFE6E0D2, DIM = 0xFF8C94A3, STROKE = 0xFF2B3547;
    static final int HL = 0xFFF3E6C8,      // text on pictures and dark boxes, whatever the theme
            RED = 0xFFE5483B, CYAN = 0xFF36C6E0, GREEN = 0xFF4CAF6A, YELLOW = 0xFFE8C33A, BLUE = 0xFF3D7BE0, BG = 0xFF0A0F18;
    static final int[] BARS = {0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0};
    static final int[] SPINES = {0xFFB8432F, 0xFF2F6DB8, 0xFFD39A2C, 0xFF3E8E5A, 0xFF7A4BB0, 0xFFC0567F, 0xFF2A9AA0};
    static final Locale DA = new Locale("da", "DK");

    final Host host;
    final Yvonne yv = new Yvonne(this);   // 2.3 Yvonnes Video · Vesterbro
    @SuppressWarnings("unchecked")
    final List<Row>[] rows = new List[TABS.length];
    int tab = 0;
    boolean inTabs = false;
    final int[] rowIdx = new int[TABS.length];
    long tabSwitchAt, focusAt, bootAt;
    float scrollY;
    boolean crt = true;
    int[] vis = ADULT;
    /** "Biograf" layout (1.17): full-screen hero + sliding sidebar. The classic layout is untouched when off. */
    public boolean cinema;
    static boolean CINE;
    final Cinema cine = new Cinema(this);
    int rowsClipTop = 655, rowsClipBot = 1034;
    float rowsY0 = 668;

    public void setCinema(boolean on) { cinema = on; CINE = on; inTabs = false; cine.onTab(); invalidate(); }
    boolean ovBack, saver;
    long lastInput;
    Item rwItem; long rwAt;
    Item previewItem, lastFocus;
    boolean ovLocked;
    String digitText = "";
    long offAt;
    final android.graphics.Path hole = new android.graphics.Path();

    Item ov; final List<String> ovBtns = new ArrayList<>(); int ovFocus; String ovNote = "";
    String toast; long toastUntil;

    Bitmap bg;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG), ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final Paint scan = new Paint();
    final Typeface serif = Typeface.create(Typeface.SERIF, Typeface.BOLD);
    final Typeface cond = Typeface.create("sans-serif-condensed", Typeface.NORMAL);
    final Typeface condB = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    final RectF rf = new RectF();
    final Matrix mx = new Matrix();
    final SimpleDateFormat clockF = new SimpleDateFormat("HH:mm", DA), dateF = new SimpleDateFormat("EEEE d. MMM", DA);

    public RetroView(Context c, Host h) {
        super(c);
        host = h;
        for (int i = 0; i < rows.length; i++) rows[i] = new ArrayList<>();
        setFocusable(true);
        setFocusableInTouchMode(true);
        Bitmap sl = Bitmap.createBitmap(1, 4, Bitmap.Config.ARGB_8888);
        sl.setPixel(0, 2, 0x38000000);
        sl.setPixel(0, 3, 0x20000000);
        scan.setShader(new BitmapShader(sl, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        bootAt = SystemClock.uptimeMillis();
        lastInput = bootAt;
        tabSwitchAt = bootAt;
        crt = Store.crt();
        tick();
    }

    void tick() { postDelayed(() -> { invalidate(); tick(); }, 30_000); }

    // ------------------------------------------------------------------ public API
    public void setRows(int t, List<Row> r) {
        rows[t] = r;
        if (rowIdx[t] >= r.size()) rowIdx[t] = Math.max(0, r.size() - 1);
        invalidate();
    }

    public void setTab(int t) {
        if (t == tab) return;
        tab = t;
        scrollY = rowY(t, rowIdx[t]);
        tabSwitchAt = SystemClock.uptimeMillis();
        if (cinema) cine.onTab();
        host.onTab(t);
        invalidate();
    }

    public void setVisible(int[] v) {
        vis = v;
        if (!isVisible(tab)) { tab = v[0]; tabSwitchAt = SystemClock.uptimeMillis(); host.onTab(tab); }
        invalidate();
    }

    public boolean isVisible(int t) { for (int x : vis) if (x == t) return true; return false; }

    int visPos(int t) { for (int i = 0; i < vis.length; i++) if (vis[i] == t) return i; return 0; }

    public void rewind(Item it, Runnable done) {
        rwItem = it; rwAt = SystemClock.uptimeMillis();
        invalidate();
        postDelayed(() -> { rwItem = null; done.run(); invalidate(); }, 1800);
    }

    public void focusRow(int t, int r) { rowIdx[t] = r; inTabs = false; cine.heroFocus = false; focusAt = SystemClock.uptimeMillis(); invalidate(); }

    public Row curRow() { List<Row> l = rows[tab]; return l.isEmpty() ? null : l.get(Math.min(rowIdx[tab], l.size() - 1)); }

    // 2.1 diagnostics: who asks this view to redraw (caller class.method), shown in /perf. Cheap enough: a few per second normally.
    void inv(String kind) {
        if (!Perf.deep) return;
        StackTraceElement[] st = new Throwable().getStackTrace();
        String who = "?";
        for (int i = 2; i < st.length && i < 8; i++) { String cn = st[i].getClassName(); if (!cn.startsWith("android.") && !cn.endsWith("RetroView")) { who = cn.substring(cn.lastIndexOf('.') + 1) + "." + st[i].getMethodName(); break; } if (cn.startsWith("android.")) { who = cn.substring(cn.lastIndexOf('.') + 1) + "." + st[i].getMethodName(); break; } }
        Perf.why(kind + "<" + who, true);
    }
    @Override public void invalidate() { inv("inv"); super.invalidate(); }
    @Override public void postInvalidateOnAnimation() { inv("anim"); super.postInvalidateOnAnimation(); }
    @Override public void postInvalidateDelayed(long d) { inv("delay"); super.postInvalidateDelayed(d); }

    public Item focused() {
        Row r = curRow();
        if (r == null || r.items.isEmpty()) return null;
        return r.items.get(Math.min(r.col, r.items.size() - 1));
    }

    public void openOverlay(Item it, List<String> btns, String note) {
        ov = it; ovBtns.clear(); ovBtns.addAll(btns); ovFocus = 0; ovNote = note == null ? "" : note; ovBack = false;
        invalidate();
    }

    public void closeOverlay() { ov = null; ovLocked = false; invalidate(); }

    /** Live preview: the hero screen is left open so the video playing behind this view shows through; overlays still draw on top. */
    public void setPreview(Item it) { previewItem = it; invalidate(); }

    public void shutdown() { offAt = SystemClock.uptimeMillis(); invalidate(); }
    public boolean overlayOpen() { return ov != null; }

    public void toast(String s) { toast = s; toastUntil = SystemClock.uptimeMillis() + 2800; invalidate(); postDelayed(this::invalidate, 2900); }

    // ------------------------------------------------------------------ keys
    public boolean handleKey(int code) {
        boolean r = handle(code);
        if (r) say();
        return r;
    }

    /** 2.5: TalkBack. The menu is one drawn picture, so nothing could be read aloud; now the thing in focus is spoken as it changes. */
    String said = "";
    void say() {
        android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null || !am.isEnabled()) return;
        String s = spoken();
        if (s.isEmpty() || s.equals(said)) return;
        said = s; setContentDescription(s); announceForAccessibility(s);
    }
    String spoken() {
        if (ov != null) return ov.title + ". " + ovNote + ". " + (ovBtns.isEmpty() ? "" : L.t(ovBtns.get(Math.min(ovFocus, ovBtns.size() - 1))) + ", knap");
        if (yv.open) return yv.spoken();
        if (cinema) { String s = cine.spoken(); if (s != null) return s; } else if (inTabs) return TABS[tab] + ", fane";
        Row r = curRow(); Item f = focused();
        if (r == null || f == null) return "";
        return L.t(f.title) + ". " + L.t(f.sub) + ". " + L.t(r.title) + ", " + (Math.min(r.col, r.items.size() - 1) + 1) + " af " + r.items.size();
    }

    boolean handle(int code) {
        long t0 = SystemClock.uptimeMillis();
        lastInput = t0;
        if (saver) { saver = false; invalidate(); return true; }
        if (rwItem != null) return true;
        focusAt = t0;
        if (yv.open && ov == null && yv.key(code)) return true;
        if (ov != null) {
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT: ovFocus = Math.max(0, ovFocus - 1); break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: ovFocus = Math.min(ovBtns.size() - 1, ovFocus + 1); break;
                case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    if (!ovBtns.isEmpty()) host.onButton(ovBtns.get(ovFocus), ov); break;
                case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_MENU: if (!ovLocked) closeOverlay(); break;
                case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_DOWN: break;
                default: return false;
            }
            invalidate();
            return true;
        }
        if ((code == KeyEvent.KEYCODE_MEDIA_PLAY || code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) && !inTabs) {     // 2.5: the remote's play key plays what is in focus
            Item m = cinema ? cine.heroItem() : focused();
            if (Cinema.media(m)) { host.onActivate(m); return true; }
        }
        if (cinema) return cine.key(code);
        List<Row> l = rows[tab];
        if (inTabs) {
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT: { int i = visPos(tab); if (i > 0) setTab(vis[i - 1]); break; }
                case KeyEvent.KEYCODE_DPAD_RIGHT: { int i = visPos(tab); if (i < vis.length - 1) setTab(vis[i + 1]); break; }
                case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    if (!l.isEmpty()) inTabs = false; break;
                case KeyEvent.KEYCODE_BACK:
                    if (tab != vis[0]) setTab(vis[0]); else host.onExit();
                    break;
                case KeyEvent.KEYCODE_DPAD_UP: break;
                default: return false;
            }
            invalidate();
            return true;
        }
        Row r = curRow();
        if (r == null) { inTabs = true; invalidate(); return code != KeyEvent.KEYCODE_UNKNOWN; }
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: r.col = Math.max(0, r.col - 1); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: r.col = Math.min(r.items.size() - 1, r.col + 1); break;
            case KeyEvent.KEYCODE_DPAD_UP: if (rowIdx[tab] > 0) rowIdx[tab]--; else inTabs = true; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (rowIdx[tab] < l.size() - 1) rowIdx[tab]++; break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                Item f = focused(); if (f != null) host.onActivate(f); break;
            case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_INFO:
                Item g = focused(); if (g != null) host.onDetails(g); break;
            case KeyEvent.KEYCODE_BACK: inTabs = true; break;
            default: return false;
        }
        invalidate();
        return true;
    }

    // ------------------------------------------------------------------ layout helpers
    static int rowH(Row r) { return r.vhs ? 376 : CINE ? 346 : 262; }
    static int cardW(Row r) { return r.vhs ? 156 : CINE ? 384 : 288; }
    static int cardH(Row r) { return r.vhs ? 234 : CINE ? 216 : 162; }

    float rowY(int t, int idx) {
        float y = 0;
        List<Row> l = rows[t];
        for (int i = 0; i < idx && i < l.size(); i++) y += rowH(l.get(i));
        return y;
    }

    // ------------------------------------------------------------------ themes
    Theme th = Theme.ALL[0];

    public void setTheme(int id) {
        if (id < 0 || id >= Theme.ALL.length) id = 0;
        th = Theme.ALL[id];
        palette(false);
        if (getWidth() > 0) buildBg(getWidth(), getHeight());
        invalidate();
    }

    /** Dialogs, toasts and screensavers have dark boxes: give them light text even in a light theme. */
    void palette(boolean modal) {
        Theme t = modal && th.light ? Theme.ALL[0] : th;
        GOLD = th.accent; CREAM = t.cream; TXT = t.txt; DIM = t.dim; STROKE = th.stroke;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w <= 0 || h <= 0) return;
        buildBg(w, h);
    }

    void buildBg(int w, int h) {
        bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bg);
        Paint g = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        g.setShader(new LinearGradient(0, 0, 0, h, th.bgTop, th.bgBot, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, g);
        g.setShader(new RadialGradient(w * 0.25f, h * 0.1f, w * 0.6f, th.glowA, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, g);
        g.setShader(new RadialGradient(w * 0.9f, h * 0.95f, w * 0.5f, th.glowB, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, g);
        g.setShader(null);
        themeBg(c, w, h, g);
        // film grain: drawn once
        g.setShader(null);
        Random rnd = new Random(7);
        for (int i = 0; i < w * h / 90; i++) {
            g.setColor(rnd.nextBoolean() ? 0x0CFFFFFF : 0x10000000);
            c.drawPoint(rnd.nextInt(w), rnd.nextInt(h), g);
        }
        g.setShader(new RadialGradient(w / 2f, h / 2f, w * 0.75f, new int[]{0x00000000, 0x00000000, th.light ? 0x88402510 : 0x99000000}, new float[]{0, 0.6f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, g);
    }

    // ------------------------------------------------------------------ drawing
    @Override protected void onDraw(Canvas c) {
        long t0 = System.nanoTime();
        try { drawAll(c); } finally { Perf.frame(System.nanoTime() - t0); }
    }

    /** Section timer for the frame meter (Perf). */
    long sect(String name, long t) { long n = System.nanoTime(); Perf.add(TABS[tab] + " · " + name, n - t); return n; }

    void drawAll(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (yv.open && ov == null) {
            c.save(); c.scale(getWidth() / (float) W, getHeight() / (float) H);
            yv.draw(c);
            if (toast != null && now < toastUntil) drawToast(c);
            c.restore();
            return;
        }
        boolean anim = false;
        c.save();
        c.scale(getWidth() / (float) W, getHeight() / (float) H);
        Item fNow = focused();
        boolean pv = previewItem != null && previewItem == fNow && ov == null && !saver;
        if (pv) {
            hole.reset();
            rf.set(76, 196, 1224, 624);
            hole.addRoundRect(rf, 26, 26, android.graphics.Path.Direction.CW);
            c.save();
            if (android.os.Build.VERSION.SDK_INT >= 26) c.clipOutPath(hole); else c.clipPath(hole, android.graphics.Region.Op.DIFFERENCE);
        }
        rf.set(0, 0, W, H);
        // 2.2: in the cinema look the backdrop covers the whole screen, so this layer was a wasted full-screen fill
        if (cinema && !pv && !saver) { /* Cinema.drawBackdrop paints every pixel */ }
        else if (bg != null) c.drawBitmap(bg, null, rf, null); else { p.setShader(null); p.setColor(BG); c.drawRect(rf, p); }
        if (pv) c.restore();
        if (fNow != lastFocus) { lastFocus = fNow; final Item ff = fNow; post(() -> host.onFocusChange(ff)); }
        if (!saver && ov == null && rwItem == null && now - lastInput > SAVER_MS) { saver = true; saverAt = now; ambient(); }
        if (saver) {
            palette(true);
            if (!amb.isEmpty()) { long d = drawAmbient(c, now); palette(false); c.restore(); postInvalidateDelayed(d); return; }
            drawSaver(c, now);
            palette(false);
            c.restore();
            postInvalidateDelayed(Q.lite() ? 200 : Q.balanced() ? 100 : 66);
            return;
        }

        float fade = Math.min(1f, (now - tabSwitchAt) / 240f);
        long ts = System.nanoTime();
        if (cinema) anim |= Perf.why("biograf", cine.draw(c, now));
        else {
            rowsClipTop = 655; rowsClipBot = 1034; rowsY0 = 668;
            drawTop(c);
            Item f = focused();
            drawHero(c, f, pv);
            drawInfo(c, f);
            if (th.id != Theme.CLASSIC) themeDeco(c);
            anim |= drawRows(c, now);
            drawFooter(c);
        }
        ts = sect(cinema ? "biograf (alt)" : "klassisk (alt)", ts);
        if (fade < 1f && !cinema) {
            p.setShader(null); p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb((int) (200 * (1 - fade)), 10, 15, 24));
            c.drawRect(0, 160, W, 1035, p);
            anim = true;
        }
        palette(true);
        if (ov != null) { drawOverlay(c); ts = sect("overlay", ts); }
        if (!digitText.isEmpty()) text(c, digitText, 1204, 330, condB, 110, 0xFF4CE07A, Paint.Align.RIGHT);
        if (rwItem != null) { drawRewind(c, now); anim = true; }
        if (toast != null && now < toastUntil) drawToast(c);
        long boot = now - bootAt;
        if (boot < 900 && !Q.still()) { drawBoot(c, boot); anim = true; }
        if (offAt > 0) { drawBoot(c, Math.max(0, 900 - (now - offAt))); anim = true; if (now - offAt > 900) { p.setColor(0xFF000000); c.drawRect(0, 0, W, H, p); } }
        palette(false);
        c.restore();
        if (anim) postInvalidateOnAnimation();
    }

    void text(Canvas c, String s, float x, float y, Typeface tf, float size, int color, Paint.Align a) {
        s = L.t(s);
        tp.setTypeface(tf); tp.setTextSize(size); tp.setColor(color); tp.setTextAlign(a); tp.setShader(null);
        c.drawText(s, x, y, tp);
    }

    /** Display text without stray separators — see {@link Txt#tidy}. */
    static final java.util.HashMap<String, String> TIDY = new java.util.HashMap<>();
    /** 2.2: memoised (regex per card per frame showed up in the Thomson profile); main thread only. */
    static String tidy(String s) {
        if (s == null || s.isEmpty()) return "";
        String t = TIDY.get(s);
        if (t == null) { if (TIDY.size() > 2000) TIDY.clear(); t = Txt.tidy(s); TIDY.put(s, t); }
        return t;
    }


    String ell(String s, float w) {
        if (s == null) return "";
        if (tp.measureText(s) <= w) return s;
        int n = tp.breakText(s, true, w - tp.measureText("…"), null);
        return s.substring(0, Math.max(0, n)).trim() + "…";
    }

    List<String> wrap(String s, float w, int max) {
        List<String> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        if (s.indexOf('\n') >= 0) {                                       // paragraphs: wrap each, keep the breaks
            for (String part : s.split("\n")) { if (out.size() >= max) break; if (part.isEmpty()) continue; out.addAll(wrap(part, w, max - out.size())); }
            return out;
        }
        String[] words = s.split(" ");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            String t = line.length() == 0 ? word : line + " " + word;
            if (tp.measureText(t) > w && line.length() > 0) {
                out.add(line.toString());
                line = new StringBuilder(word);
                if (out.size() == max) break;
            } else line = new StringBuilder(t);
        }
        if (out.size() < max && line.length() > 0) out.add(line.toString());
        if (out.size() == max) out.set(max - 1, ell(out.get(max - 1) + " …", w));
        return out;
    }

    void testCard(Canvas c, float x, float y, float w, float h, float r) {
        c.save();
        rf.set(x, y, x + w, y + h);
        android.graphics.Path path = new android.graphics.Path();
        path.addRoundRect(rf, r, r, android.graphics.Path.Direction.CW);
        c.clipPath(path);
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        float bw = w / 7f;
        for (int i = 0; i < 7; i++) { p.setColor(BARS[i]); c.drawRect(x + i * bw, y, x + (i + 1) * bw + 1, y + h * 0.68f, p); }
        int[] low = {0xFF0000C0, 0xFF131313, 0xFFC000C0, 0xFF131313, 0xFF00C0C0, 0xFF131313, 0xFFC0C0C0};
        for (int i = 0; i < 7; i++) { p.setColor(low[i]); c.drawRect(x + i * bw, y + h * 0.68f, x + (i + 1) * bw + 1, y + h * 0.76f, p); }
        p.setColor(0xFF0B0B10); c.drawRect(x, y + h * 0.76f, x + w, y + h, p);
        c.restore();
        p.setColor(0x66000000); c.drawRoundRect(rf, r, r, p);
    }

    void drawLogo(Canvas c, float x, float y) {
        rf.set(x, y, x + 86, y + 70);
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0xFF1A2232);
        c.drawRoundRect(rf, 16, 16, p);
        float bw = 60 / 7f;
        for (int i = 0; i < 7; i++) { p.setColor(BARS[i]); c.drawRect(x + 13 + i * bw, y + 12, x + 13 + (i + 1) * bw, y + 46, p); }
        p.setColor(0xFF0B0B10); c.drawRect(x + 13, y + 46, x + 73, y + 58, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(CREAM);
        rf.set(x + 9, y + 8, x + 77, y + 62); c.drawRoundRect(rf, 10, 10, p);
        p.setStrokeWidth(2); p.setColor(0x88F3E6C8);
        rf.set(x, y, x + 86, y + 70); c.drawRoundRect(rf, 16, 16, p);
        p.setStyle(Paint.Style.FILL);
    }

    void drawTop(Canvas c) {
        if (th.id == Theme.CLASSIC) drawLogo(c, 60, 38); else themeEmblem(c, 60, 38);
        tp.setTypeface(serif); tp.setTextSize(40);
        boolean classic = th.id == Theme.CLASSIC;
        float tsz = classic ? 40 : Math.min(40, 40 * 470 / Math.max(1f, tp.measureText(th.title)));
        text(c, th.title, 168, 82, serif, tsz, CREAM, Paint.Align.LEFT);
        text(c, th.subtitle, 170, 112, cond, 21, DIM, Paint.Align.LEFT);
        String[] TABS = th.tabs;
        tp.setTypeface(serif); tp.setTextSize(tsz);
        float x0 = Math.max(classic ? 640 : 660, 168 + tp.measureText(th.title) + 36);   // tabs start after the title, never on top of it
        float size = 24, gap = 30, avail = W - 60 - x0;
        tp.setTypeface(condB); tp.setTextSize(size);
        float total = 0;
        for (int t : vis) total += tp.measureText(TABS[t]);
        total += gap * (vis.length - 1);
        if (total > avail) { float k = avail / total; size *= k; gap *= k; }
        tp.setTextSize(size);
        float x = x0;
        for (int i : vis) {
            float tw = tp.measureText(TABS[i]);
            boolean act = i == tab;
            if (act && ov == null) {                                        // the current section sits in a lit pill
                rf.set(x - 14, 58, x + tw + 14, 104);
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0, 58, 0, 104, (GOLD & 0x00FFFFFF) | (inTabs ? 0x55000000 : 0x30000000), (GOLD & 0x00FFFFFF) | 0x10000000, Shader.TileMode.CLAMP));
                c.drawRoundRect(rf, 23, 23, p); p.setShader(null);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(inTabs ? 3 : 1.5f); p.setColor(inTabs ? GOLD : (GOLD & 0x00FFFFFF) | 0x88000000); c.drawRoundRect(rf, 23, 23, p);
                p.setStyle(Paint.Style.FILL);
            }
            text(c, TABS[i], x, 90, condB, size, act ? GOLD : (inTabs ? TXT : th.tabIdle), Paint.Align.LEFT);
            if (act) { p.setColor(GOLD); rf.set(x, 112, x + tw, 117); c.drawRoundRect(rf, 3, 3, p); }
            x += tw + gap;
        }
        p.setColor(th.id == Theme.CLASSIC ? 0xFF1C2433 : th.stroke); c.drawRect(0, 150, W, 152, p);
    }

    void centerCrop(Bitmap b, float x, float y, float w, float h, float r, boolean fit) {
        float s = fit ? Math.min(w / b.getWidth(), h / b.getHeight()) : Math.max(w / b.getWidth(), h / b.getHeight());
        mx.setScale(s, s);
        mx.postTranslate(x + (w - b.getWidth() * s) / 2f, y + (h - b.getHeight() * s) / 2f);
        BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        sh.setLocalMatrix(mx);
        ip.setShader(sh);
        if (fit) {
            rf.set(x + (w - b.getWidth() * s) / 2f, y + (h - b.getHeight() * s) / 2f, x + (w + b.getWidth() * s) / 2f, y + (h + b.getHeight() * s) / 2f);
            ip.setShader(sh);
            c_drawRound(rf, 6);
        } else {
            rf.set(x, y, x + w, y + h);
            c_drawRound(rf, r);
        }
        ip.setShader(null);
    }

    Canvas cur;
    void c_drawRound(RectF r, float rad) { cur.drawRoundRect(r, rad, rad, ip); }

    void drawImage(Canvas c, Item it, float x, float y, float w, float h, float r, boolean hero) {
        cur = c;
        Bitmap b = it == null ? null : hero ? Img.get(!it.art.isEmpty() ? it.art : it.img, this) : Img.get(it.img, this, w > 600 || h > 400 ? 960 : 480);
        rf.set(x, y, x + w, y + h);
        if ("live".equals(it == null ? "" : it.kind)) {
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(x, y, x, y + h, 0xFF1B2638, 0xFF0C121D, Shader.TileMode.CLAMP));
            c.drawRoundRect(rf, r, r, p); p.setShader(null);
            if (b != null) centerCrop(b, x + w * 0.2f, y + h * 0.18f, w * 0.6f, h * 0.6f, 0, true);
            else text(c, initials(it.title), x + w / 2, y + h / 2 + (hero ? 40 : 18), serif, hero ? 120 : 52, 0xFF5D6B82, Paint.Align.CENTER);
        } else if (b != null && (dbgOff & 64) != 0) {
            p.setShader(null); p.setColor(0xFF303030); rf.set(x, y, x + w, y + h); c.drawRoundRect(rf, r, r, p);
        } else if (b != null) {
            centerCrop(b, x, y, w, h, r, false);
        } else if (it != null && ("action".equals(it.kind) || "msg".equals(it.kind))) {
            p.setStyle(Paint.Style.FILL);
            int[] ab = th.id == Theme.POLAR ? new int[]{0xFF21425F, 0xFF122A40} : th.id == Theme.SHIP ? new int[]{0xFF0F2516, 0xFF07140B}
                    : th.id == Theme.XMAS ? new int[]{0xFF1C5234, 0xFF0E2E1C} : th.id == Theme.WEST ? new int[]{0xFFE6CF9E, 0xFFCDAB72} : new int[]{0xFF1C2638, 0xFF111826};
            p.setShader(new LinearGradient(x, y, x + w, y + h, ab[0], ab[1], Shader.TileMode.CLAMP));
            c.drawRoundRect(rf, r, r, p); p.setShader(null);
            if ("action".equals(it.kind)) text(c, it.desc.isEmpty() ? "▶" : it.desc, x + w / 2, y + h / 2 + (hero ? 60 : 24), serif, hero ? 170 : 70, GOLD, Paint.Align.CENTER);
            else {
                tp.setTypeface(condB); tp.setTextSize(hero ? 40 : 23);
                List<String> ls = wrap(it.title, w - 40, 3);
                float ty = y + h / 2 - (ls.size() - 1) * (hero ? 24 : 14) + 8;
                for (String s : ls) { text(c, s, x + w / 2, ty, condB, hero ? 40 : 23, TXT, Paint.Align.CENTER); ty += hero ? 48 : 28; }
            }
        } else if (cinema && !hero) {
            slate(c, it, x, y, w, h, r);
        } else {
            testCard(c, x, y, w, h, r);
        }
    }

    /** 2.2: a card without (or still loading) art in the cinema look: a dark warm "film slate" with the title and a
     *  thin test-card strip at the bottom — the RetroView signature, without a wall of colour bars in a row. */
    void slate(Canvas c, Item it, float x, float y, float w, float h, float r) {
        rf.set(x, y, x + w, y + h);
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0xFF17120F); c.drawRoundRect(rf, r, r, p);
        p.setColor(0xFF221A15); rf.set(x, y, x + w, y + h * 0.55f); c.drawRoundRect(rf, r, r, p); c.drawRect(x, y + r, x + w, y + h * 0.55f, p);
        float sh = Math.max(5, h * 0.035f), bw = (w - 2 * r) / 7f, sy = y + h - sh - r * 0.6f;
        for (int i = 0; i < 7; i++) { p.setColor(BARS[i] & 0xB3FFFFFF); c.drawRect(x + r + i * bw, sy, x + r + (i + 1) * bw, sy + sh, p); }
        String t = it == null ? "" : tidy(it.title);
        if (!t.isEmpty()) {
            float fs = h > 300 ? 34 : 26;
            tp.setTypeface(condB); tp.setTextSize(fs);
            List<String> ls = wrap(t, w - 48, 2);
            float ty = y + h * 0.48f - (ls.size() - 1) * fs * 0.6f;
            for (String l : ls) { text(c, l, x + w / 2, ty, condB, fs, 0xFFF3E6C8, Paint.Align.CENTER); ty += fs * 1.2f; }
        }
    }

    static String initials(String s) {
        if (s == null || s.isEmpty()) return "TV";
        String t = s.replaceAll("[^A-Za-z0-9ÆØÅæøå ]", "").trim();
        if (t.isEmpty()) return "TV";
        String[] w = t.split(" +");
        return (w.length > 1 ? "" + w[0].charAt(0) + w[1].charAt(0) : t.substring(0, Math.min(3, t.length()))).toUpperCase();
    }

    String badge(Item it) {
        switch (it.kind) {
            case "live": return "● LIVE · KANAL " + String.format(Locale.US, "%02d", it.num) + " · " + it.group.toUpperCase(DA);
            case "plex":
                if (it.vhs) return Store.rentLeft(it) > 0 ? "VHS · UDLEJET TIL DIG" : "VHS · LEDIG PÅ HYLDEN";
                return "PLEX · " + it.group.toUpperCase(DA);
            case "rvch": return "● RETROVISION · KANAL RV" + it.num;
            case "pxch": return "● PLEX TV · KANAL " + it.num;
            case "inf": return "∞ RETROVISION · ENDELØS TV · KANAL 499";
            case "ytch": return "● DANISH TV · KANAL " + it.num;
            case "yt": return "DANISH TV · YOUTUBE";
            case "local": return "MINE VIDEOER · USB & LOKAL";
            case "arch":
                if (it.vhs) return Store.rentLeft(it) > 0 ? "VHS · UDLEJET TIL DIG" : "VHS · LEDIG PÅ HYLDEN";
                return "RETRO-ARKIV · " + (it.group.isEmpty() ? "PUBLIC DOMAIN" : it.group.toUpperCase(DA));
            case "action": return "FUNKTION";
            default: return "INFO";
        }
    }

    void drawHero(Canvas c, Item it, boolean pv) {
        float x = 60, y = 180, w = 1180, h = 460;
        if (pv) { c.save(); if (android.os.Build.VERSION.SDK_INT >= 26) c.clipOutPath(hole); else c.clipPath(hole, android.graphics.Region.Op.DIFFERENCE); }
        rf.set(x, y, x + w, y + h);
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(th.heroFrame); c.drawRoundRect(rf, 34, 34, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(STROKE); c.drawRoundRect(rf, 34, 34, p);
        p.setStyle(Paint.Style.FILL);
        float sx = x + 16, sy = y + 16, sw = w - 32, sh = h - 32;
        if (pv) c.restore(); else drawImage(c, it, sx, sy, sw, sh, 26, true);
        rf.set(sx, sy, sx + sw, sy + sh);
        p.setShader(new LinearGradient(0, sy + sh * 0.3f, 0, sy + sh, 0x00000000, 0xF0050810, Shader.TileMode.CLAMP));
        c.drawRoundRect(rf, 26, 26, p);
        p.setShader(new LinearGradient(sx, 0, sx + sw * 0.7f, 0, 0xB0050810, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRoundRect(rf, 26, 26, p);
        p.setShader(null);
        if (crt && !Q.lite()) c.drawRoundRect(rf, 26, 26, scan);
        p.setShader(new LinearGradient(sx, sy, sx + sw * 0.5f, sy + sh * 0.5f, 0x16FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(rf, 26, 26, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0x55000000); c.drawRoundRect(rf, 26, 26, p); p.setStyle(Paint.Style.FILL);

        if (it == null) {
            text(c, th.tabs[tab], sx + 50, sy + sh - 70, serif, 60, HL, Paint.Align.LEFT);
            return;
        }
        String chip = "rvch".equals(it.kind) ? "RV · PAL" : "pxch".equals(it.kind) ? "PLEX TV" : "inf".equals(it.kind) ? "∞ TV" : "ytch".equals(it.kind) ? "DK · TV" : "local".equals(it.kind) ? "LOKAL" : "live".equals(it.kind) ? "HLS/M3U" : "plex".equals(it.kind) && !it.vhs ? "PLEX" : it.vhs ? "VHS · PAL" : "arch".equals(it.kind) ? "PAL-B/G" : "RV OS";
        tp.setTypeface(condB); tp.setTextSize(22);
        float cw = tp.measureText(chip) + 28;
        rf.set(sx + sw - cw - 24, sy + 22, sx + sw - 24, sy + 58);
        p.setColor(th.chipFill); c.drawRoundRect(rf, 8, 8, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(th.chipLine); c.drawRoundRect(rf, 8, 8, p); p.setStyle(Paint.Style.FILL);
        text(c, chip, rf.centerX(), sy + 48, condB, 22, 0xFFDDF3E2, Paint.Align.CENTER);

        String b = badge(it);
        tp.setTypeface(condB); tp.setTextSize(24);
        float bw = Math.min(tp.measureText(b) + 40, sw - 80);
        float by = sy + sh - 210;
        rf.set(sx + 44, by, sx + 44 + bw, by + 42);
        p.setColor(0xB0101826); c.drawRoundRect(rf, 10, 10, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(0x66F3E6C8); c.drawRoundRect(rf, 10, 10, p); p.setStyle(Paint.Style.FILL);
        text(c, ell(b, bw - 30), sx + 62, by + 30, condB, 24, b.startsWith("●") ? 0xFFFFD9D4 : HL, Paint.Align.LEFT);

        tp.setTypeface(serif); tp.setTextSize(52);
        text(c, ell(it.title.toUpperCase(DA), sw - 100), sx + 44, sy + sh - 110, serif, 52, HL, Paint.Align.LEFT);
        tp.setTypeface(cond); tp.setTextSize(26);
        text(c, ell(it.sub, sw - 100), sx + 46, sy + sh - 70, cond, 26, 0xFFC9C3B5, Paint.Align.LEFT);
        tp.setTypeface(cond); tp.setTextSize(23);
        List<String> d = wrap(it.desc, sw - 420, 1);
        if (!d.isEmpty() && !"action".equals(it.kind)) text(c, d.get(0), sx + 46, sy + sh - 34, cond, 23, th.light ? 0xFFB9BFC9 : DIM, Paint.Align.LEFT);

        long pos = Store.resumePos(it), dur = Store.resumeDur(it);
        if ("plex".equals(it.kind) && pos == 0) { pos = it.offset; dur = it.duration; }
        if (pos > 0 && dur > 0) {
            float px = sx + sw - 380, py = sy + sh - 44;
            p.setColor(0x55FFFFFF); rf.set(px, py, px + 330, py + 8); c.drawRoundRect(rf, 4, 4, p);
            p.setColor(GOLD); rf.set(px, py, px + 330 * Math.min(1f, pos / (float) dur), py + 8); c.drawRoundRect(rf, 4, 4, p);
            text(c, "Fortsæt fra " + time(pos), px + 330, py - 14, condB, 22, HL, Paint.Align.RIGHT);
        }
    }

    static String time(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60) : String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    void drawInfo(Canvas c, Item it) {
        float x = 1270, y = 180, w = 590, h = 460;
        rf.set(x, y, x + w, y + h);
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(th.panel); c.drawRoundRect(rf, 24, 24, p);
        if (th.id == Theme.XMAS) { c.save(); c.clipRect(x, y, x + w, y + 104); p.setColor(0xFFB5232B); c.drawRoundRect(rf, 24, 24, p); c.restore(); }
        if (th.id == Theme.POLAR || th.id == Theme.SHIP) {                 // ice glass / cockpit glass
            p.setShader(new LinearGradient(0, y, 0, y + h * 0.45f, th.id == Theme.POLAR ? 0x26FFFFFF : 0x147CFF8A, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(rf, 24, 24, p); p.setShader(null);
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(STROKE); c.drawRoundRect(rf, 24, 24, p); p.setStyle(Paint.Style.FILL);
        Info info = host.info(tab, it);
        Row nr = inTabs ? null : curRow();
        boolean next = nr != null && nr.items.size() > 1 && it != null && it.img != null && !it.img.isEmpty() && ("plex".equals(it.kind) || "arch".equals(it.kind));
        Date now = new Date();
        text(c, clockF.format(now), x + w - 30, y + 52, condB, 34, CREAM, Paint.Align.RIGHT);
        text(c, dateF.format(now).toUpperCase(DA), x + w - 30, y + 82, cond, 20, DIM, Paint.Align.RIGHT);
        text(c, info.title, x + 30, y + 58, condB, 32, CREAM, Paint.Align.LEFT);
        if (info.accent != null) {
            tp.setTypeface(condB); tp.setTextSize(32);
            text(c, info.accent, x + 30 + tp.measureText(info.title + " "), y + 58, condB, 32, th.id == Theme.CLASSIC ? CYAN : th.id == Theme.XMAS ? 0xFFFFD36B : GOLD, Paint.Align.LEFT);
        }
        p.setColor(th.id == Theme.CLASSIC ? 0xFF2B3547 : th.stroke); c.drawRect(x + 30, y + 104, x + w - 30, y + 106, p);
        float ly = y + 152;
        tp.setTypeface(cond); tp.setTextSize(25);
        int maxL = next ? 2 : 6;
        for (int i = 0; i < info.lines.size() && i < maxL; i++) {
            String s = info.lines.get(i);
            text(c, ell(s, w - 60), x + 30, ly, cond, 25, i == 0 ? CREAM : TXT, Paint.Align.LEFT);
            if (i < info.lines.size() - 1 && i < maxL - 1) { p.setColor(th.id == Theme.CLASSIC ? 0x332B3547 : (th.stroke & 0x00FFFFFF) | 0x44000000); c.drawRect(x + 30, ly + 22, x + w - 30, ly + 23, p); }
            ly += 52;
        }
        if (next) {                                                     // up next on this shelf, like a guide
            float ly2 = y + 252;
            text(c, "PÅ HYLDEN NU", x + 30, ly2, condB, 18, DIM, Paint.Align.LEFT);
            ly2 += 14;
            for (int k = 0; k < 3 && nr.col + k < nr.items.size(); k++) {
                Item n = nr.items.get(nr.col + k);
                float ey = ly2 + k * 62;
                if (k == 0) {
                    rf.set(x + 18, ey - 2, x + w - 18, ey + 60);
                    p.setColor((GOLD & 0x00FFFFFF) | 0x22000000); c.drawRoundRect(rf, 12, 12, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(GOLD); c.drawRoundRect(rf, 12, 12, p); p.setStyle(Paint.Style.FILL);
                }
                p.setColor(0xFF0B0B0F); rf.set(x + 30, ey + 2, x + 70, ey + 58); c.drawRoundRect(rf, 5, 5, p);
                Bitmap nb = n.img == null || n.img.isEmpty() ? null : Img.get(n.img, this);
                if (nb != null) centerCrop(nb, x + 30, ey + 2, 40, 56, 5, false);
                tp.setTypeface(condB); tp.setTextSize(23);
                text(c, ell(n.title, w - 130), x + 86, ey + 27, condB, 23, k == 0 ? CREAM : TXT, Paint.Align.LEFT);
                tp.setTypeface(cond); tp.setTextSize(18);
                text(c, ell(n.sub == null ? "" : n.sub, w - 130), x + 86, ey + 51, cond, 18, DIM, Paint.Align.LEFT);
            }
        }
    }

    boolean drawRows(Canvas c, long now) {
        spineNs = 0; coverNs = 0;
        try { return drawRowsInner(c, now); }
        finally { if (spineNs > 0) Perf.add(TABS[tab] + " · bånd-rygge", spineNs); if (coverNs > 0) Perf.add(TABS[tab] + " · bånd-forsider", coverNs); }
    }

    boolean drawRowsInner(Canvas c, long now) {
        boolean anim = false;
        List<Row> l = rows[tab];
        float target = cinema && cine.heroFocus ? 0 : rowY(tab, rowIdx[tab]);
        scrollY += (target - scrollY) * Q.ease(0.28f);
        if (Perf.why("rulning", Math.abs(target - scrollY) > 0.6f)) anim = true; else scrollY = target;
        c.save();
        c.clipRect(0, rowsClipTop, W, rowsClipBot);
        float y = rowsY0 - scrollY;
        Row focusRow = curRow();
        float fa = Q.still() ? 1f : Math.min(1f, (now - focusAt) / 160f);
        if (Perf.why("fokus-fade", fa < 1f)) anim = true;
        for (int i = 0; i < l.size(); i++) {
            Row r = l.get(i);
            int rh = rowH(r);
            if (y > rowsClipBot) break;
            if (y + rh < rowsClipTop) { y += rh; continue; }
            boolean rf0 = r == focusRow && !inTabs && ov == null && !(cinema && cine.heroFocus);
            // 2.1: a row title is drawn whole or not at all (no half-cut labels at the screen edge)
            if (cinema) { if (y + 34 <= rowsClipBot && y - 2 >= rowsClipTop) text(c, r.title, 62, y + 26, cine.bold, 30, rf0 ? 0xFFF7EBD2 : 0xB3F3E6C8, Paint.Align.LEFT); }
            else text(c, r.title.toUpperCase(DA), 62, y + 26, condB, 25, rf0 ? GOLD : th.rowTitle, Paint.Align.LEFT);
            if (r.items.size() > 1 && !cinema) text(c, (r.col + 1) + " / " + r.items.size(), W - 60, y + 26, cond, 21, DIM, Paint.Align.RIGHT);
            if (r.vhs) { anim |= Perf.why("hylde", drawShelf(c, r, y, rf0, rf0 ? fa : 0)); y += rh; continue; }
            int cw = cardW(r), ch = cardH(r), step = cw + 26;
            float tsx = Math.max(0, r.col * step - step);
            r.sx += (tsx - r.sx) * Q.ease(0.3f);
            if (Perf.why("række-glid", Math.abs(tsx - r.sx) > 0.6f)) anim = true; else r.sx = tsx;
            for (int j = 0; j < r.items.size(); j++) {
                float cx = 60 + j * step - r.sx;
                if (cx > W) break;
                if (cx + cw < 0) continue;
                boolean foc = rf0 && j == r.col;
                cardRank = r.rank ? j + 1 : 0;
                drawCard(c, r.items.get(j), cx, y + 44, cw, ch, r.vhs, foc, foc ? fa : 0);
            }
            y += rh;
        }
        c.restore();
        return anim;
    }

    int cardRank;
    /** 2.3 GPU bisect (test scripts only, /t?m=gfx&s=<bits>; never saved): 1 card shadows, 2 amber glow, 4 sheen,
     *  8 CRT lines, 16 backdrop picture, 32 text shadows, 64 card pictures. 0 = everything on (normal). */
    static volatile int dbgOff;

    /** Cinema card (1.18): no frames or gold; the focused card lifts, grows and gets a soft shadow and a thin light rim. */
    void drawCardCine(Canvas c, Item it, float x, float y, float w, float h, boolean foc, float fa) {
        c.save();
        float s = 1f + (foc ? 0.085f * fa : 0);
        c.scale(s, s, x + w / 2, y + h / 2);
        if (foc) {
            p.setShader(null); p.setStyle(Paint.Style.FILL);
            if ((dbgOff & 1) == 0) for (int k = 3; k >= 1; k--) { rf.set(x - k * 4, y + 10 + k * 3, x + w + k * 4, y + h + 14 + k * 6); p.setColor((int) (0x1C * fa) << 24); c.drawRoundRect(rf, 22 + k * 4, 22 + k * 4, p); }
            // 2.2 "Sinema gecesi": a warm projector glow behind the focused card (RetroView amber, no white neon)
            if ((dbgOff & 2) == 0) for (int k = 2; k >= 1; k--) { rf.set(x - k * 7, y - k * 7, x + w + k * 7, y + h + k * 7); p.setColor((int) ((k == 2 ? 0x16 : 0x2A) * fa) << 24 | 0xE8B04A); c.drawRoundRect(rf, 18 + k * 7, 18 + k * 7, p); }
        }
        long pt0 = System.nanoTime();
        drawImage(c, it, x, y, w, h, 18, false);
        long pt1 = System.nanoTime(); Perf.add("kort · billede", pt1 - pt0);
        if (foc) {
            rf.set(x, y, x + w, y + h);
            if ((dbgOff & 4) == 0) { p.setShader(new LinearGradient(x, y, x + w * 0.6f, y + h, 0x2EFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)); c.drawRoundRect(rf, 18, 18, p); p.setShader(null); }   // glass sheen
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor((int) (0xE6 * fa) << 24 | 0xF3D9A0); c.drawRoundRect(rf, 18, 18, p); p.setStyle(Paint.Style.FILL);
        }
        if (cardRank > 0) {                                                // top-chart number, like the big boxes
            if ((dbgOff & 32) == 0) tp.setShadowLayer(14, 0, 3, 0xAA000000);
            text(c, String.valueOf(cardRank), x + 20, y + 74, cine.bold, 72, 0xFFFFFFFF, Paint.Align.LEFT);
            tp.clearShadowLayer();
        }
        if ("live".equals(it.kind) || "rvch".equals(it.kind) || "pxch".equals(it.kind) || "inf".equals(it.kind) || "ytch".equals(it.kind)) {
            boolean rv = "rvch".equals(it.kind);
            String n = rv ? "RV" + it.num : String.format(Locale.US, "%02d", it.num);
            tp.setTypeface(cine.bold); tp.setTextSize(22);
            rf.set(x + 12, y + 12, x + 32 + tp.measureText(n), y + 44); p.setColor(0x99000000); c.drawRoundRect(rf, 16, 16, p);
            text(c, n, rf.centerX(), y + 36, cine.bold, 22, 0xFFFFFFFF, Paint.Align.CENTER);
        }
        if (Store.isFav(it)) {
            p.setColor(0x99000000); c.drawCircle(x + w - 30, y + 30, 18, p);
            text(c, "♥", x + w - 30, y + 39, cine.bold, 22, 0xFFFFFFFF, Paint.Align.CENTER);
        }
        if (it.seen) {                                                     // 2.5: watched, as Plex knows it (the favourite mark is a heart now, as everywhere else)
            float sx = x + w - (Store.isFav(it) ? 76 : 30);
            p.setColor(0xCCE8B04A); c.drawCircle(sx, y + 30, 18, p);
            text(c, "✓", sx, y + 39, cine.bold, 24, 0xFF15100A, Paint.Align.CENTER);
        }
        long pos = Store.resumePos(it), dur = Store.resumeDur(it);
        if (pos > 0 && dur > 0) {
            rf.set(x + 18, y + h - 20, x + w - 18, y + h - 13); p.setColor(0x66FFFFFF); c.drawRoundRect(rf, 4, 4, p);
            rf.right = rf.left + (w - 36) * Math.min(1f, pos / (float) dur); p.setColor(0xFFFFFFFF); c.drawRoundRect(rf, 4, 4, p);
        }
        long pt2 = System.nanoTime(); Perf.add("kort · mærker", pt2 - pt1);
        tp.setTypeface(cine.med); tp.setTextSize(24);
        String t1 = ell(tidy(it.title), w - 4);
        tp.setTypeface(cine.reg); tp.setTextSize(20);
        String t2 = ell(tidy(it.sub), w - 4);
        long pt3 = System.nanoTime(); Perf.add("kort · tekst-forbered", pt3 - pt2);
        text(c, t1, x + 4, y + h + 34, cine.med, 24, foc ? 0xFFFFFFFF : 0xE6FFFFFF, Paint.Align.LEFT);
        text(c, t2, x + 4, y + h + 60, cine.reg, 22, 0xB3FFFFFF, Paint.Align.LEFT);
        Perf.add("kort · tekst-tegn", System.nanoTime() - pt3);
        c.restore();
    }

    void drawCard(Canvas c, Item it, float x, float y, float w, float h, boolean vhs, boolean foc, float fa) {
        if (cinema && !vhs) { drawCardCine(c, it, x, y, w, h, foc, fa); return; }
        c.save();
        if (foc) { float s = 1f + 0.07f * fa; c.scale(s, s, x + w / 2, y + h / 2); }
        if (foc) {
            rf.set(x - 8, y - 8, x + w + 8, y + h + 8);
            p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(14); p.setColor(0x40E8B04A);
            c.drawRoundRect(rf, 20, 20, p); p.setStyle(Paint.Style.FILL);
        }
        if (vhs) drawTape(c, it, x, y, w, h);
        else drawImage(c, it, x, y, w, h, 14, false);
        rf.set(x, y, x + w, y + h);
        p.setShader(null); p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(foc ? 4 : 1.5f); p.setColor(foc ? GOLD : th.id == Theme.CLASSIC ? 0xFF2A3445 : th.stroke);
        c.drawRoundRect(rf, vhs ? 6 : 14, vhs ? 6 : 14, p); p.setStyle(Paint.Style.FILL);
        if ("live".equals(it.kind) || "rvch".equals(it.kind) || "pxch".equals(it.kind) || "inf".equals(it.kind) || "ytch".equals(it.kind)) {
            boolean rv = "rvch".equals(it.kind);
            rf.set(x + 10, y + 10, x + (rv ? 82 : 70), y + 42); p.setColor(rv ? 0xE0B8432F : 0xCC000000); c.drawRoundRect(rf, 6, 6, p);
            text(c, rv ? "RV" + it.num : String.format(Locale.US, "%02d", it.num), rf.centerX(), y + 35, condB, 24, HL, Paint.Align.CENTER);
        }
        if (Store.isFav(it)) text(c, "★", x + w - 14, y + 34, condB, 28, GOLD, Paint.Align.RIGHT);
        long pos = Store.resumePos(it), dur = Store.resumeDur(it);
        if (pos > 0 && dur > 0 && !vhs) {
            p.setColor(0x88000000); c.drawRect(x + 12, y + h - 14, x + w - 12, y + h - 8, p);
            p.setColor(GOLD); c.drawRect(x + 12, y + h - 14, x + 12 + (w - 24) * Math.min(1f, pos / (float) dur), y + h - 8, p);
        }
        if (!vhs) {
            tp.setTypeface(condB); tp.setTextSize(23);
            text(c, ell(it.title, w - 4), x + 2, y + h + 30, condB, 23, foc ? CREAM : TXT, Paint.Align.LEFT);
            tp.setTypeface(cond); tp.setTextSize(20);
            text(c, ell(it.sub, w - 4), x + 2, y + h + 56, cond, 20, DIM, Paint.Align.LEFT);
        } else {
            tp.setTypeface(cond); tp.setTextSize(19);
            text(c, ell(it.sub.isEmpty() ? "VHS" : it.sub, w), x + 2, y + h + 28, cond, 19, DIM, Paint.Align.LEFT);
        }
        c.restore();
    }

    // ------------------------------------------------------------------ VHS store: shelves, spines, boxes
    static final float SP = 58, CV = 168, TH = 300, GAP = 5;
    static final int[] TAPE = {0xFF16161C, 0xFF1D2A4A, 0xFF8E1F1A, 0xFFE9E2CF, 0xFFD8A21E, 0xFF1F5E5A,
            0xFF3A1F4A, 0xFFF2F0EA, 0xFF2D3B2A, 0xFFB7551E, 0xFF0F3B66, 0xFF5B1530};
    static final String[] STUDIO = {"NORDLYS HOME VIDEO", "VALBY VIDEO", "KANAL K VIDEO", "ØRESUND FILM",
            "RETROVISION VIDEO", "ISBJØRN VIDEO", "HAVNEFRONT VIDEO", "STJERNEBIO VIDEO"};
    static final String[] STUDIO_S = {"NHV", "VALBY", "K·VID", "ØF", "RV", "ISBJØRN", "HF", "★BIO"};
    final Paint gloss = new Paint(Paint.ANTI_ALIAS_FLAG), shelfP = new Paint();
    final Matrix gm = new Matrix();
    Shader glossSh, plankSh, aoSh, lightSh, wallSh, coverGl;

    void shelfShaders() {
        if (glossSh != null) return;
        glossSh = new LinearGradient(0, 0, SP, 0, new int[]{0x00FFFFFF, 0x3AFFFFFF, 0x00FFFFFF, 0x26000000}, new float[]{0, 0.18f, 0.5f, 1}, Shader.TileMode.CLAMP);
        coverGl = new LinearGradient(0, 0, CV, TH, new int[]{0x2EFFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x14FFFFFF}, new float[]{0, 0.35f, 0.8f, 1}, Shader.TileMode.CLAMP);
        plankSh = new LinearGradient(0, 0, 0, 26, new int[]{0xFF7A5234, 0xFF5A3A22, 0xFF2E1D10}, new float[]{0, 0.25f, 1}, Shader.TileMode.CLAMP);
        aoSh = new LinearGradient(0, 0, 0, 46, 0x00000000, 0x70000000, Shader.TileMode.CLAMP);
        lightSh = new LinearGradient(0, 0, 0, 150, 0x24FFD9A0, 0x00FFD9A0, Shader.TileMode.CLAMP);
        wallSh = new LinearGradient(0, 0, 0, TH + 20, 0xFF1A130E, 0xFF0C0907, Shader.TileMode.CLAMP);
    }

    void shade(Shader sh, float dx, float dy) { gm.setTranslate(dx, dy); sh.setLocalMatrix(gm); shelfP.setShader(sh); }

    static int ink(int col) {
        int r = (col >> 16) & 255, g = (col >> 8) & 255, b = col & 255;
        return (r * 299 + g * 587 + b * 114) / 1000 > 150 ? 0xFF15120E : 0xFFF4EEDC;
    }

    /** One shelf: spines side by side; the focused tape is pulled out and turned to show its cover. */
    boolean drawShelf(Canvas c, Row r, float y, boolean rowFocus, float fa) {
        shelfShaders();
        boolean anim = false;
        float top = y + 46, bottom = top + TH;
        shade(wallSh, 0, top - 10); c.drawRect(0, top - 10, W, bottom + 2, shelfP);
        Bitmap wood = VhsArt.room(this); float ws = wood == null ? 1 : wood.getWidth() / 1920f;
        if (wood != null) { srcR.set(0, (int) (92 * ws), wood.getWidth(), (int) (240 * ws)); rf.set(0, top - 10, W, bottom); c.drawBitmap(wood, srcR, rf, spineP); }
        float off = 0;
        for (int j = 0; j < r.col && j < r.items.size(); j++) off += (!r.face && (r.items.get(j).tape() || "arch".equals(r.items.get(j).kind)) ? SP : CV) + (r.face ? 22 : GAP);
        float tsx = Math.max(0, off - 560);
        r.sx += (tsx - r.sx) * Q.ease(0.3f);
        if (Math.abs(tsx - r.sx) > 0.6f) anim = true; else r.sx = tsx;
        float x = 60 - r.sx;
        for (int j = 0; j < r.items.size() && x < W; j++) {
            Item it = r.items.get(j);
            boolean tape = it.tape() || "arch".equals(it.kind);
            boolean foc = rowFocus && j == r.col;
            float w = !tape || r.face ? CV : foc ? SP + (CV - SP) * fa : SP;
            if (x + w >= 0) {
                if (r.face && tape) {                                  // covers face out, standing on the shelf
                    float lift = foc ? 8 * fa : 0;
                    p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0x77000000);
                    rf.set(x + 4, bottom - 4, x + w + 8, bottom + 5); c.drawRoundRect(rf, 6, 6, p);
                    long tc = System.nanoTime();
                    drawTape(c, it, x, top - lift, CV, TH);
                    coverNs += System.nanoTime() - tc;
                    if (foc) focusFrame(c, x, top - lift, w, TH);
                } else if (!tape) {
                    drawImage(c, it, x, top, CV, TH, 6, false);
                    if (foc) focusFrame(c, x, top, CV, TH);
                } else if (foc) {
                    float lift = 6 * fa;
                    p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0x66000000);
                    rf.set(x + 6, bottom - 6, x + w + 10, bottom + 4); c.drawRoundRect(rf, 6, 6, p);
                    c.save();
                    c.translate(x, top - lift);
                    c.scale(w / CV, 1f);
                    drawTape(c, it, 0, 0, CV, TH);
                    c.restore();
                    focusFrame(c, x, top - lift, w, TH);
                } else drawSpine(c, it, x, top, SP, TH);
            }
            x += w + (r.face ? 22 : GAP);
        }
        shade(aoSh, 0, bottom - 46); c.drawRect(0, bottom - 46, W, bottom, shelfP);
        shade(lightSh, 0, top - 10); c.drawRect(0, top - 10, W, top + 140, shelfP);
        if (wood != null) { srcR.set(0, (int) (253 * ws), wood.getWidth(), (int) (273 * ws)); rf.set(0, bottom, W, bottom + 24); c.drawBitmap(wood, srcR, rf, spineP); }
        else { shade(plankSh, 0, bottom); c.drawRect(0, bottom, W, bottom + 26, shelfP); shelfP.setShader(null); shelfP.setColor(0x66FFD9A0); c.drawRect(0, bottom, W, bottom + 2, shelfP); }
        return anim;
    }

    static int lighten(int c, float k) { int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255; return 0xFF000000 | ((int) (r + (255 - r) * k)) << 16 | ((int) (g + (255 - g) * k)) << 8 | (int) (b + (255 - b) * k); }
    static int darken(int c, float k) { int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255; return 0xFF000000 | ((int) (r * (1 - k))) << 16 | ((int) (g * (1 - k))) << 8 | (int) (b * (1 - k)); }

    void focusFrame(Canvas c, float x, float y, float w, float h) {
        p.setShader(null); p.setStyle(Paint.Style.STROKE);
        rf.set(x - 14, y - 14, x + w + 14, y + h + 14); p.setStrokeWidth(10); p.setColor((GOLD & 0x00FFFFFF) | 0x18000000); c.drawRoundRect(rf, 16, 16, p);   // soft outer bloom
        rf.set(x - 8, y - 8, x + w + 8, y + h + 8); p.setStrokeWidth(14); p.setColor((GOLD & 0x00FFFFFF) | 0x40000000); c.drawRoundRect(rf, 12, 12, p);
        rf.set(x + 3, y + 3, x + w - 3, y + h - 3); p.setStrokeWidth(1.5f); p.setColor(0x55FFFFFF); c.drawRoundRect(rf, 4, 4, p);                                 // inner glint
        rf.set(x, y, x + w, y + h); p.setStrokeWidth(4); p.setColor(GOLD); c.drawRoundRect(rf, 5, 5, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** A tape seen from the shelf: its own colour, label style, studio mark, title along the spine and a store sticker. */
    /**
     * 1.20: spines are drawn once into a small bitmap at screen resolution and then only copied.
     * Same drawing code, same pixels; before this, a VHS shelf page cost 250–400 ms per frame on the Thomson TV
     * (hundreds of spines, each re-measuring and rotating its title every frame). 16 MB cap.
     */
    final android.util.LruCache<String, Bitmap> spines = new android.util.LruCache<String, Bitmap>(16 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    final Paint spineP = new Paint(Paint.FILTER_BITMAP_FLAG);

    void drawSpine(Canvas c, Item it, float x, float y, float w, float h) {
        long t0 = System.nanoTime();
        float s = getWidth() / (float) W;
        long now = SystemClock.uptimeMillis();
        if (it.spineKey == null || it.tint != it.keyTint || now - it.rentChk > 1000) {             // no string building and no settings read per spine per frame
            boolean rent = Store.rentLeft(it) > 0;
            if (it.spineKey == null || rent != it.rentOn || it.tint != it.keyTint)
                it.spineKey = it.kind + ":" + it.id + "|" + it.title + "|" + it.tint + "|" + it.studio + "|" + it.rating + "|" + it.group + "|" + rent + "|" + Math.round(w * 10) + "x" + Math.round(h * 10) + "@" + s;
            it.rentOn = rent; it.rentChk = now; it.keyTint = it.tint;
        }
        String k = it.spineKey;
        Bitmap b = spines.get(k);
        if (b == null) {
            try {
                b = Bitmap.createBitmap(Math.max(1, (int) Math.ceil(w * s)), Math.max(1, (int) Math.ceil(h * s)), Bitmap.Config.ARGB_8888);
                Canvas bc = new Canvas(b);
                bc.scale(s, s);
                drawSpineRaw(bc, it, 0, 0, w, h);
                Bitmap edge = VhsArt.edge(this);                       // light, wear and plastic of the rendered case
                if (edge != null) { bc.drawBitmap(edge, null, new RectF(0, 0, w, h), spineP); spines.put(k, b); }
            } catch (Throwable t) { drawSpineRaw(c, it, x, y, w, h); return; }   // out of memory: draw directly, as before
        }
        rf.set(x, y, x + w, y + h);
        c.drawBitmap(b, null, rf, spineP);
        spineNs += System.nanoTime() - t0;
    }

    final android.graphics.Rect srcR = new android.graphics.Rect();
    long spineNs, coverNs;                                                  // per-frame totals for the frame meter

    void drawSpineRaw(Canvas c, Item it, float x, float y, float w, float h) {
        int hs = Math.abs(it.id.hashCode());
        boolean px = "plex".equals(it.kind);
        int base = px && it.tint != 0 ? spineTint(it.tint) : TAPE[hs % TAPE.length], accent = SPINES[(hs / 13) % SPINES.length], style = px ? (hs / 7) % 3 : (hs / 7) % 4;
        int txt = ink(base);
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        rf.set(x, y, x + w, y + h); p.setColor(base); c.drawRoundRect(rf, 3, 3, p);
        float tA = y + 50, tB = y + h - 60;                       // title area
        if (style == 1) { p.setColor(accent); c.drawRect(x, y, x + w, y + 40, p); }
        else if (style == 2) { p.setColor(accent); c.drawRect(x, y + 36, x + w, y + 42, p); c.drawRect(x, y + h - 60, x + w, y + h - 55, p); }
        else if (style == 3) { p.setColor(0xFFEDE6D3); rf.set(x + 6, tA - 6, x + w - 6, tB + 6); c.drawRoundRect(rf, 3, 3, p); txt = 0xFF1A1611; }
        String st = px && !it.studio.isEmpty() ? studioMark(it.studio) : STUDIO_S[(hs / 3) % STUDIO_S.length];
        tp.setTypeface(condB); tp.setTextSize(13);
        text(c, ell(st, w - 6), x + w / 2, y + 26, condB, 13, style == 1 ? ink(accent) : txt, Paint.Align.CENTER);
        // title, reading bottom to top like European video shelves
        Typeface tf = (hs & 1) == 0 ? condB : serif;
        String full = it.title.toUpperCase(DA);
        float len = tB - tA, size = tf == serif ? 23 : 26;
        tp.setTypeface(tf); tp.setTextSize(size);
        while (size > 17 && tp.measureText(full) > len) { size -= 1; tp.setTextSize(size); }
        String[] lines;
        if (tp.measureText(full) <= len) lines = new String[]{full};
        else {                                                       // two lines along the spine
            size = tf == serif ? 17 : 19; tp.setTextSize(size);
            int mid = full.length() / 2, cut = -1;
            for (int d = 0; d < mid; d++) {
                if (mid + d < full.length() && full.charAt(mid + d) == ' ') { cut = mid + d; break; }
                if (mid - d > 0 && full.charAt(mid - d) == ' ') { cut = mid - d; break; }
            }
            lines = cut > 0 ? new String[]{ell(full.substring(0, cut).trim(), len), ell(full.substring(cut).trim(), len)} : new String[]{ell(full, len)};
        }
        float cx = x + w / 2, cy = (tA + tB) / 2;
        c.save();
        c.rotate(-90, cx, cy);
        float lh = size * 1.05f, by0 = cy + size * 0.36f - (lines.length - 1) * lh / 2;
        for (int q = 0; q < lines.length; q++) text(c, lines[q], cx, by0 + q * lh, tf, size, txt, Paint.Align.CENTER);
        c.restore();
        // genre sticker from the shop + format mark
        p.setColor(0xFFF3F0E6); rf.set(x + 9, y + h - 52, x + w - 9, y + h - 30); c.drawRoundRect(rf, 3, 3, p);
        p.setColor(SPINES[Math.abs(it.group.hashCode()) % SPINES.length]); c.drawCircle(x + 19, y + h - 41, 6, p);
        text(c, px && !it.rating.isEmpty() ? ell(it.rating, w - 34) : String.valueOf(hs % 900 + 100), x + w - 12, y + h - 35, condB, 12, 0xFF222222, Paint.Align.RIGHT);
        text(c, "VHS", x + w / 2, y + h - 10, condB, 14, txt, Paint.Align.CENTER);
        if (Store.rentLeft(it) > 0) { p.setColor(RED); c.drawRect(x, y, x + w, y + 12, p); }
        // wear and plastic sheen
        p.setColor(0x22FFFFFF);
        for (int k = 0; k < 3; k++) {
            float sy = y + 20 + ((hs >> (k * 5)) & 255) / 255f * (h - 40);
            c.drawRect(x + 3 + k * 9, sy, x + 3 + k * 9 + 1.2f, sy + 6 + (hs >> k & 7), p);
        }
        gm.setTranslate(x, 0); glossSh.setLocalMatrix(gm); gloss.setShader(glossSh);
        rf.set(x, y, x + w, y + h); c.drawRoundRect(rf, 3, 3, gloss);
        p.setColor(0x33FFFFFF); c.drawRect(x + 1, y, x + w - 1, y + 1.5f, p);
    }

    /** Word-wraps without adding "…" unless the text really does not fit. */
    List<String> fitLines(String s, float w, int max) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        String[] words = s.split(" ");
        for (int i = 0; i < words.length; i++) {
            String t = line.length() == 0 ? words[i] : line + " " + words[i];
            if (tp.measureText(t) > w && line.length() > 0) {
                out.add(line.toString());
                line = new StringBuilder(words[i]);
                if (out.size() == max - 1) {
                    StringBuilder rest = new StringBuilder(words[i]);
                    for (int j = i + 1; j < words.length; j++) rest.append(' ').append(words[j]);
                    out.add(ell(rest.toString(), w));
                    return out;
                }
            } else line = new StringBuilder(t);
        }
        if (line.length() > 0) out.add(ell(line.toString(), w));
        return out;
    }

    /** Front of the VHS box: studio band, cover art, retro title block, format strip, sheen and shelf wear. */
    void drawTape(Canvas c, Item it, float x, float y, float w, float h) {
        if ("plex".equals(it.kind) && it.vhs) { drawPosterTape(c, it, x, y, w, h); return; }
        Posters.apply(it, this);
        String wp = Posters.mem.get(it.id);
        if (wp != null && !wp.isEmpty()) { drawPosterTape(c, it, x, y, w, h); return; }   // the film's real poster
        if ("stm".equals(it.kind)) { drawPosterTape(c, it, x, y, w, h); return; }                         // 2.4: catalogue posters whole, not cropped to the box
        if (!"arch".equals(it.kind)) { drawImage(c, it, x, y, w, h, 6, false); return; }
        shelfShaders();
        int hs = Math.abs(it.id.hashCode());
        int base = TAPE[hs % TAPE.length], accent = SPINES[(hs / 13) % SPINES.length];
        float k = w / CV;
        rf.set(x, y, x + w, y + h);
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0xFF0B0B0F); c.drawRoundRect(rf, 5 * k, 5 * k, p);
        float m = 5 * k, band = h * 0.085f, strip = h * 0.075f;
        p.setColor(base); c.drawRect(x + m, y + m, x + w - m, y + m + band, p);
        String studio = STUDIO[(hs / 3) % STUDIO.length];
        tp.setTypeface(condB); tp.setTextSize(Math.max(10, 13 * k));
        text(c, ell(studio, w - 2 * m - 10), x + w / 2, y + m + band * 0.68f, condB, Math.max(10, 13 * k), ink(base), Paint.Align.CENTER);
        cur = c;
        Bitmap b = Img.get(it.img, this, 480);
        float ix = x + m, iy = y + m + band, iw = w - 2 * m, ih = h - 2 * m - band - strip;
        if (b != null) centerCrop(b, ix, iy, iw, ih, 0, false); else testCard(c, ix, iy, iw, ih, 0);
        p.setShader(new LinearGradient(0, iy + ih * 0.45f, 0, iy + ih, 0x00000000, 0xE6000000, Shader.TileMode.CLAMP));
        c.drawRect(ix, iy + ih * 0.45f, ix + iw, iy + ih, p); p.setShader(null);
        float ts = (it.title.length() > 18 ? 19 : 24) * k;
        tp.setTypeface(serif); tp.setTextSize(ts);
        List<String> ls = fitLines(it.title.toUpperCase(DA), iw - 14 * k, 4);
        float ty = iy + ih - 12 * k - (ls.size() - 1) * ts * 1.1f - (it.sub.isEmpty() ? 0 : 20 * k);
        for (String l : ls) {
            text(c, l, x + w / 2 + 1.5f, ty + 1.5f, serif, ts, 0xCC000000, Paint.Align.CENTER);
            text(c, l, x + w / 2, ty, serif, ts, 0xFFFFF4DC, Paint.Align.CENTER);
            ty += ts * 1.1f;
        }
        if (!it.sub.isEmpty()) {
            tp.setTypeface(cond); tp.setTextSize(13 * k);
            text(c, ell(it.sub.split(" · ")[0], iw - 10), x + w / 2, iy + ih - 8 * k, cond, 13 * k, accent, Paint.Align.CENTER);
        }
        p.setColor(0xFF0B0B0F); c.drawRect(x + m, y + h - m - strip, x + w - m, y + h - m, p);
        p.setColor(accent); c.drawRect(x + m, y + h - m - strip, x + w - m, y + h - m - strip + 3 * k, p);
        text(c, "VHS · PAL · HiFi", x + w / 2, y + h - m - strip * 0.32f, condB, 12 * k, 0xDDFFFFFF, Paint.Align.CENTER);
        // shelf wear: scuffed corners and fine scratches, different on every box
        p.setColor(0x26FFFFFF);
        for (int q = 0; q < 4; q++) {
            float sx = x + m + ((hs >> (q * 4)) & 127) / 127f * (iw - 20);
            float sy = iy + ((hs >> (q * 3 + 2)) & 255) / 255f * ih;
            c.drawRect(sx, sy, sx + 10 * k + (q * 3), sy + 1f, p);
        }
        gm.setScale(w / CV, h / TH); gm.postTranslate(x, y); coverGl.setLocalMatrix(gm); gloss.setShader(coverGl);
        VhsArt.over(c, this, hs, x, y, w, h);
        long left = Store.rentLeft(it);
        if (left > 0) {
            c.save(); c.rotate(-12, x + w - 34 * k, y + 40 * k);
            rf.set(x + w - 88 * k, y + 24 * k, x + w + 4 * k, y + 54 * k);
            p.setColor(RED); c.drawRoundRect(rf, 6, 6, p);
            text(c, "UDLEJET", rf.centerX(), y + 45 * k, condB, 16 * k, 0xFFFFFFFF, Paint.Align.CENTER);
            c.restore();
        }
    }

    /** A spine colour from the film's artwork: kept rich, never washed out or pitch black. */
    static int spineTint(int c) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(c, hsv);
        hsv[1] = Math.min(1f, hsv[1] * 1.25f + 0.08f);
        hsv[2] = Math.max(0.16f, Math.min(0.62f, hsv[2]));
        return android.graphics.Color.HSVToColor(hsv);
    }

    /** Short spine mark from the real studio: "Warner Bros. Pictures" -> "WARNER". */
    static String studioMark(String s) {
        String t = s.replaceAll("(?i)\\b(pictures|picture|films?|studios?|entertainment|productions?|corporation|company|inc\\.?|ltd\\.?|home video|distribution)\\b", "").replaceAll("[.,]", " ").trim();
        if (t.isEmpty()) t = s;
        String[] w = t.split(" +");
        String m = w[0].length() <= 2 && w.length > 1 ? w[0] + " " + w[1] : w[0];
        return m.toUpperCase(DA);
    }

    /** Front of a rental box for the user's own films: the original poster in a black slipcase,
     *  the classic white VHS badge, the studio along the bottom strip, age rating and shelf wear. */
    void drawPosterTape(Canvas c, Item it, float x, float y, float w, float h) {
        shelfShaders();
        int hs = Math.abs(it.id.hashCode());
        float k = w / CV, m = 5 * k, strip = h * 0.075f;
        rf.set(x, y, x + w, y + h);
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0xFF0B0B0F); c.drawRoundRect(rf, 5 * k, 5 * k, p);
        float ix = x + m, iy = y + m, iw = w - 2 * m, ih = h - 2 * m - strip;
        cur = c;
        Bitmap b = Img.get(it.img, this, 480);
        if (b != null) {                                              // the whole poster, never cropped or stretched
            String T = it.title.toUpperCase(DA);                        // printed title block below the artwork
            float ts = 15 * k;
            tp.setTypeface(condB); tp.setTextSize(ts);
            while (tp.measureText(T) > iw - 10 * k && ts > 11 * k) { ts -= 0.5f * k; tp.setTextSize(ts); }
            List<String> tl = tp.measureText(T) <= iw - 10 * k ? java.util.Collections.singletonList(T) : fitLines(T, iw - 10 * k, 2);
            float band = (tl.size() == 1 ? 20 : 34) * k;
            float ph = Math.min(ih - band, iw * b.getHeight() / (float) b.getWidth());   // whole poster, never cropped
            float pw = ph * b.getWidth() / (float) b.getHeight();
            float px0 = ix + (iw - pw) / 2, py0 = iy + (ih - band - ph) / 2;
            p.setColor(0xFF0B0B0F); c.drawRect(ix, iy, ix + iw, iy + ih, p);
            c.drawBitmap(b, null, new RectF(px0, py0, px0 + pw, py0 + ph), ip);
            float ty = iy + ih - band / 2 - (tl.size() - 1) * ts / 2 + ts * 0.36f;
            for (String l : tl) { text(c, l, x + w / 2, ty, condB, ts, 0xFFF3E6C8, Paint.Align.CENTER); ty += ts * 1.02f; }
        } else {                                                      // poster still loading: a plain box with the title
            p.setColor(it.tint != 0 ? spineTint(it.tint) : TAPE[hs % TAPE.length]); c.drawRect(ix, iy, ix + iw, iy + ih, p);
            tp.setTypeface(serif); tp.setTextSize(20 * k);
            List<String> ls = fitLines(it.title.toUpperCase(DA), iw - 16 * k, 4);
            float ty = iy + ih / 2 - (ls.size() - 1) * 11 * k;
            for (String l : ls) { text(c, l, x + w / 2, ty, serif, 20 * k, 0xFFFFF4DC, Paint.Align.CENTER); ty += 22 * k; }
        }
        // the white VHS badge in the top corner, as printed on rental sleeves
        float bw = 40 * k, bh = 19 * k, bx = ix + iw - bw - 6 * k, by = iy + 6 * k;
        rf.set(bx, by, bx + bw, by + bh); p.setColor(0xF2FFFFFF); c.drawRoundRect(rf, 2 * k, 2 * k, p);
        p.setColor(0xFF111111); rf.set(bx + 2 * k, by + 2 * k, bx + bw - 2 * k, by + bh - 2 * k);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f * k); c.drawRect(rf, p); p.setStyle(Paint.Style.FILL);
        text(c, "VHS", bx + bw / 2, by + bh * 0.76f, condB, 14 * k, 0xFF111111, Paint.Align.CENTER);
        // bottom strip: studio + format, coloured edge from the film
        int accent = it.tint != 0 ? spineTint(it.tint) : SPINES[(hs / 13) % SPINES.length];
        p.setColor(0xFF0B0B0F); c.drawRect(x + m, y + h - m - strip, x + w - m, y + h - m, p);
        p.setColor(accent); c.drawRect(x + m, y + h - m - strip, x + w - m, y + h - m - strip + 3 * k, p);
        String foot = (it.studio.isEmpty() ? "" : studioMark(it.studio) + " · ") + "VHS · PAL";
        tp.setTypeface(condB); tp.setTextSize(12 * k);
        text(c, ell(foot, iw - (it.rating.isEmpty() ? 8 : 40) * k), x + w / 2, y + h - m - strip * 0.32f, condB, 12 * k, 0xDDFFFFFF, Paint.Align.CENTER);
        if (!it.rating.isEmpty()) {                                    // age rating disc
            float cx = ix + 14 * k, cy = y + h - m - strip - 16 * k;
            p.setColor(0xEEFFFFFF); c.drawCircle(cx, cy, 11 * k, p);
            p.setColor(0xFF111111); c.drawCircle(cx, cy, 9.5f * k, p);
            String r = it.rating.replaceAll("^[A-Za-z]{2}-", "");
            text(c, ell(r, 18 * k), cx, cy + 4 * k, condB, (r.length() > 2 ? 8 : 11) * k, 0xFFFFFFFF, Paint.Align.CENTER);
        }
        // shelf wear and the plastic sleeve
        p.setColor(0x26FFFFFF);
        for (int q = 0; q < 4; q++) {
            float sx = ix + ((hs >> (q * 4)) & 127) / 127f * (iw - 20);
            float sy = iy + ((hs >> (q * 3 + 2)) & 255) / 255f * ih;
            c.drawRect(sx, sy, sx + 10 * k + (q * 3), sy + 1f, p);
        }
        p.setColor(0x14FFFFFF); c.drawRect(ix, iy, ix + 2 * k, iy + ih, p);
        gm.setScale(w / CV, h / TH); gm.postTranslate(x, y); coverGl.setLocalMatrix(gm); gloss.setShader(coverGl);
        VhsArt.over(c, this, hs, x, y, w, h);
        if (Store.rentLeft(it) > 0) {
            c.save(); c.rotate(-12, x + w - 34 * k, y + 52 * k);
            rf.set(x + w - 88 * k, y + 36 * k, x + w + 4 * k, y + 66 * k);
            p.setColor(RED); c.drawRoundRect(rf, 6, 6, p);
            text(c, "UDLEJET", rf.centerX(), y + 57 * k, condB, 16 * k, 0xFFFFFFFF, Paint.Align.CENTER);
            c.restore();
        }
    }

    // ------------------------------------------------------------------ theme artwork (all drawn in code, original to RetroView)
    /** Painted once into the background bitmap. */
    void themeBg(Canvas c, int w, int h, Paint g) {
        Random r = new Random(11 + th.id);
        float k = w / (float) W;
        switch (th.id) {
            case Theme.POLAR:                                        // drifting snow and wind streaks
                for (int i = 0; i < 700; i++) { g.setColor(r.nextInt(3) == 0 ? 0x66FFFFFF : 0x30FFFFFF); c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, (0.6f + r.nextFloat() * 2.2f) * k, g); }
                g.setStrokeWidth(1.2f * k);
                for (int i = 0; i < 40; i++) { float x = r.nextFloat() * w, y = r.nextFloat() * h; g.setColor(0x14FFFFFF); c.drawLine(x, y, x + 120 * k, y + 22 * k, g); }
                break;
            case Theme.SHIP:                                         // deck grid
                g.setStrokeWidth(1);
                g.setColor(0x1244FF77);
                for (float x = 0; x < w; x += 48 * k) c.drawLine(x, 0, x, h, g);
                for (float y = 0; y < h; y += 48 * k) c.drawLine(0, y, w, y, g);
                break;
            case Theme.XMAS:                                         // falling snow and snowflakes
                for (int i = 0; i < 500; i++) { g.setColor(0x40FFFFFF); c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, (0.8f + r.nextFloat() * 2f) * k, g); }
                g.setStrokeWidth(2 * k); g.setColor(0x2EFFFFFF);
                for (int i = 0; i < 26; i++) flake(c, r.nextFloat() * w, r.nextFloat() * h, (10 + r.nextFloat() * 16) * k, g);
                break;
            case Theme.WEST:                                         // old paper: fibres, stains and burnt edges
                for (int i = 0; i < 9000; i++) { g.setColor(r.nextBoolean() ? 0x14583A1E : 0x10FFFFFF); c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, (0.6f + r.nextFloat() * 1.4f) * k, g); }
                for (int i = 0; i < 14; i++) { g.setColor(0x0C6B3A14); c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, (40 + r.nextFloat() * 160) * k, g); }
                g.setStrokeWidth(1); g.setColor(0x16583A1E);
                for (int i = 0; i < 260; i++) { float x = r.nextFloat() * w, y = r.nextFloat() * h; c.drawLine(x, y, x + (8 + r.nextFloat() * 30) * k, y + (r.nextFloat() - 0.5f) * 6 * k, g); }
                break;
        }
    }

    void flake(Canvas c, float x, float y, float r, Paint g) {
        for (int a = 0; a < 6; a++) {
            double t = a * Math.PI / 3;
            float ex = x + (float) Math.cos(t) * r, ey = y + (float) Math.sin(t) * r;
            c.drawLine(x, y, ex, ey, g);
            float mx = x + (float) Math.cos(t) * r * 0.6f, my = y + (float) Math.sin(t) * r * 0.6f;
            c.drawLine(mx, my, mx + (float) Math.cos(t + 0.7) * r * 0.3f, my + (float) Math.sin(t + 0.7) * r * 0.3f, g);
            c.drawLine(mx, my, mx + (float) Math.cos(t - 0.7) * r * 0.3f, my + (float) Math.sin(t - 0.7) * r * 0.3f, g);
        }
    }

    /** The theme's own station emblem in place of the RetroVision test-card logo. */
    void themeEmblem(Canvas c, float x, float y) {
        float cx = x + 43, cy = y + 35;
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        switch (th.id) {
            case Theme.POLAR:
                p.setColor(0xFF12304A); c.drawCircle(cx, cy, 34, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xFFEFF8FF); c.drawCircle(cx, cy, 34, p);
                p.setStrokeWidth(3.2f); flake(c, cx, cy, 22, p);
                break;
            case Theme.SHIP: {
                android.graphics.Path hx = new android.graphics.Path();
                for (int i = 0; i < 6; i++) { double t = Math.PI / 6 + i * Math.PI / 3; float px2 = cx + (float) Math.cos(t) * 36, py2 = cy + (float) Math.sin(t) * 36; if (i == 0) hx.moveTo(px2, py2); else hx.lineTo(px2, py2); }
                hx.close();
                p.setColor(0xFF07130B); c.drawPath(hx, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xFF7CFF8A); c.drawPath(hx, p);
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF7CFF8A); c.drawCircle(cx, cy, 11, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); rf.set(cx - 24, cy - 7, cx + 24, cy + 7); c.drawOval(rf, p);
                break;
            }
            case Theme.XMAS: {
                rf.set(x, y, x + 86, y + 70); p.setColor(0xFFB5232B); c.drawRoundRect(rf, 16, 16, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(0xFFFFD36B); c.drawRoundRect(rf, 16, 16, p); p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF2E8B4E);
                for (int i = 0; i < 3; i++) { android.graphics.Path t = new android.graphics.Path(); float ty = y + 14 + i * 13, hw = 12 + i * 7; t.moveTo(cx, ty); t.lineTo(cx - hw, ty + 20); t.lineTo(cx + hw, ty + 20); t.close(); c.drawPath(t, p); }
                p.setColor(0xFF6B4423); c.drawRect(cx - 4, y + 54, cx + 4, y + 62, p);
                star(c, cx, y + 12, 7, 0xFFFFD36B, 5);
                break;
            }
            case Theme.WEST:
                star(c, cx, cy, 36, 0xFFD9A43A, 6);
                p.setColor(0xFF8A5A1E); c.drawCircle(cx, cy, 13, p);
                p.setColor(0xFFF2D27A); c.drawCircle(cx, cy, 9, p);
                break;
        }
        p.setStyle(Paint.Style.FILL);
    }

    void star(Canvas c, float cx, float cy, float r, int col, int pts) {
        android.graphics.Path s = new android.graphics.Path();
        for (int i = 0; i < pts * 2; i++) {
            double t = -Math.PI / 2 + i * Math.PI / pts;
            float rr = i % 2 == 0 ? r : r * 0.5f;
            float px2 = cx + (float) Math.cos(t) * rr, py2 = cy + (float) Math.sin(t) * rr;
            if (i == 0) s.moveTo(px2, py2); else s.lineTo(px2, py2);
        }
        s.close();
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(col); c.drawPath(s, p);
        if (pts == 6) for (int i = 0; i < 6; i++) { double t = -Math.PI / 2 + i * Math.PI / 3; c.drawCircle(cx + (float) Math.cos(t) * r, cy + (float) Math.sin(t) * r, r * 0.13f, p); }
    }

    /** Frames and ornaments around the header, the big screen and the info panel. */
    void themeDeco(Canvas c) {
        Random r = new Random(5 + th.id);
        float hx = 60, hy = 180, hw = 1180, hh = 460, ix = 1270, iw = 590;
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        switch (th.id) {
            case Theme.POLAR: {
                // icicles under the header and along the top of both panels
                p.setColor(0xB8D8F0FF);
                for (float x = 10; x < W; x += 18 + r.nextInt(22)) icicle(c, x, 152, 6 + r.nextInt(8), 12 + r.nextInt(34));
                for (float x = hx + 30; x < hx + hw - 30; x += 20 + r.nextInt(40)) icicle(c, x, hy, 5 + r.nextInt(6), 8 + r.nextInt(26));
                for (float x = ix + 24; x < ix + iw - 24; x += 22 + r.nextInt(40)) icicle(c, x, hy, 5 + r.nextInt(6), 8 + r.nextInt(22));
                // frosted rims
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(10); p.setColor(0x33DDF2FF); rf.set(hx, hy, hx + hw, hy + hh); c.drawRoundRect(rf, 34, 34, p);
                rf.set(ix, hy, ix + iw, hy + hh); c.drawRoundRect(rf, 24, 24, p);
                p.setStrokeWidth(2.5f); p.setColor(0xCCE6F6FF); rf.set(hx, hy, hx + hw, hy + hh); c.drawRoundRect(rf, 34, 34, p);
                rf.set(ix, hy, ix + iw, hy + hh); c.drawRoundRect(rf, 24, 24, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x88FFFFFF);
                for (int i = 0; i < 160; i++) {                       // rime crystals along the rims
                    boolean top = r.nextBoolean();
                    float x = hx + r.nextFloat() * (ix + iw - hx), y = top ? hy + r.nextFloat() * 10 : hy + hh - r.nextFloat() * 10;
                    c.drawCircle(x, y, 1 + r.nextFloat() * 2, p);
                }
                // red emergency lamps on the big screen's sides
                for (float lx : new float[]{hx - 8, hx + hw - 14}) {
                    rf.set(lx, hy + 150, lx + 22, hy + 200); p.setColor(0x55FF2A2A); c.drawRoundRect(rf, 8, 8, p);
                    rf.set(lx + 3, hy + 154, lx + 19, hy + 196); p.setColor(0xFFE03A3A); c.drawRoundRect(rf, 6, 6, p);
                    p.setColor(0xCCFFFFFF); c.drawRect(lx + 9, hy + 166, lx + 13, hy + 184, p); c.drawRect(lx + 4, hy + 173, lx + 18, hy + 177, p);
                }
                break;
            }
            case Theme.SHIP: {
                hazard(c, W - 420, 6, 360, 26);
                hazard(c, W - 320, 1040, 260, 22);
                hazard(c, hx - 16, hy + 90, 12, 120); hazard(c, hx + hw + 4, hy + 90, 12, 120);
                hazard(c, ix + iw + 4, hy + 260, 12, 120);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0xFF2E6B3A);
                rf.set(hx - 8, hy - 8, hx + hw + 8, hy + hh + 8); c.drawRoundRect(rf, 40, 40, p);
                rf.set(ix - 8, hy - 8, ix + iw + 8, hy + hh + 8); c.drawRoundRect(rf, 30, 30, p);
                p.setStrokeWidth(4); p.setColor(0xFF7CFF8A);
                for (float[] q : new float[][]{{hx, hy, 1, 1}, {hx + hw, hy, -1, 1}, {hx, hy + hh, 1, -1}, {hx + hw, hy + hh, -1, -1}, {ix, hy, 1, 1}, {ix + iw, hy, -1, 1}, {ix, hy + hh, 1, -1}, {ix + iw, hy + hh, -1, -1}}) {
                    c.drawLine(q[0], q[1] + 40 * q[3], q[0], q[1], p); c.drawLine(q[0], q[1], q[0] + 40 * q[2], q[1], p);
                }
                // scanner in the info panel corner
                float rx = ix + iw - 120, ry = hy + hh - 30;
                p.setStrokeWidth(1.5f); p.setColor(0x887CFF8A);
                for (int i = 1; i <= 3; i++) { rf.set(rx - 30 * i, ry - 30 * i, rx + 30 * i, ry + 30 * i); c.drawArc(rf, 200, 140, false, p); }
                c.drawLine(rx, ry, rx - 90, ry, p); c.drawLine(rx, ry, rx + 90, ry, p); c.drawLine(rx, ry, rx, ry - 90, p);
                float sw = (SystemClock.uptimeMillis() % 4000) / 4000f * 140 + 200;
                p.setStyle(Paint.Style.FILL); p.setColor(0x447CFF8A);
                rf.set(rx - 90, ry - 90, rx + 90, ry + 90); c.drawArc(rf, sw - 20, 20, true, p);
                p.setColor(0xFF7CFF8A); c.drawCircle(rx - 36, ry - 52, 4, p); c.drawCircle(rx + 44, ry - 28, 3, p);
                text(c, "SCANNER AKTIV", rx, ry + 22, condB, 16, 0xFF7CFF8A, Paint.Align.CENTER);
                if (!Q.still()) postInvalidateDelayed(Q.balanced() ? 250 : 120);
                break;
            }
            case Theme.XMAS: {
                // a string of lights across the top, sagging between hooks
                int[] bulbs = {0xFFFF3B3B, 0xFFFFD36B, 0xFF3BD16B, 0xFF4AA8FF, 0xFFFF7BD5};
                long tt = SystemClock.uptimeMillis() / 700;
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(0xFF1E3A22);
                android.graphics.Path wire = new android.graphics.Path();
                wire.moveTo(0, 8);
                for (float x = 0; x < W; x += 240) wire.quadTo(x + 120, 46, x + 240, 8);
                c.drawPath(wire, p);
                p.setStyle(Paint.Style.FILL);
                int n = 0;
                for (float x = 20; x < W; x += 40, n++) {
                    float t = ((x % 240) / 240f), y = 8 + 76 * t * (1 - t);
                    int col = bulbs[n % bulbs.length];
                    boolean on = (n + tt) % 3 != 0;
                    p.setColor(on ? (col & 0x00FFFFFF) | 0x55000000 : 0); c.drawCircle(x, y + 10, 12, p);
                    p.setColor(on ? col : (col & 0x00FFFFFF) | 0x66000000); rf.set(x - 5, y + 2, x + 5, y + 18); c.drawOval(rf, p);
                }
                // gold frame and holly
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xFFD4A84A);
                rf.set(hx, hy, hx + hw, hy + hh); c.drawRoundRect(rf, 34, 34, p);
                rf.set(ix, hy, ix + iw, hy + hh); c.drawRoundRect(rf, 24, 24, p);
                p.setStyle(Paint.Style.FILL);
                holly(c, hx + hw - 40, hy + hh - 30); holly(c, ix + 34, hy + hh - 26); holly(c, hx + 40, hy + 22);
                if (!Q.still()) postInvalidateDelayed(Q.balanced() ? 1400 : 700);
                break;
            }
            case Theme.WEST: {
                // wooden frame with nails around the big screen
                p.setShader(new LinearGradient(0, hy - 18, 0, hy + hh + 18, new int[]{0xFF8A5A30, 0xFF6B4423, 0xFF4A2E17}, null, Shader.TileMode.CLAMP));
                rf.set(hx - 18, hy - 18, hx + hw + 18, hy + hh + 18);
                android.graphics.Path fr = new android.graphics.Path();
                fr.addRoundRect(rf, 40, 40, android.graphics.Path.Direction.CW);
                RectF in = new RectF(hx + 2, hy + 2, hx + hw - 2, hy + hh - 2);
                fr.addRoundRect(in, 32, 32, android.graphics.Path.Direction.CCW);
                c.drawPath(fr, p); p.setShader(null);
                p.setStrokeWidth(1); p.setColor(0x33000000);
                for (int i = 0; i < 4; i++) { c.drawLine(hx - 10, hy - 14 + i * 4, hx + hw + 10, hy - 12 + i * 4, p); c.drawLine(hx - 10, hy + hh + 4 + i * 4, hx + hw + 10, hy + hh + 6 + i * 4, p); }
                p.setColor(0xFF2E1D10);
                for (float[] q : new float[][]{{hx - 6, hy - 6}, {hx + hw + 6, hy - 6}, {hx - 6, hy + hh + 6}, {hx + hw + 6, hy + hh + 6}}) c.drawCircle(q[0], q[1], 5, p);
                // the info panel as an old notice: torn edge line and a nail
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xFF6B4423);
                rf.set(ix, hy, ix + iw, hy + hh); c.drawRoundRect(rf, 24, 24, p);
                p.setStrokeWidth(1.5f); rf.set(ix + 8, hy + 8, ix + iw - 8, hy + hh - 8); c.drawRoundRect(rf, 18, 18, p);
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF3B2414); c.drawCircle(ix + iw / 2, hy + 6, 6, p);
                p.setColor(0x55FFFFFF); c.drawCircle(ix + iw / 2 - 2, hy + 4, 2, p);
                break;
            }
        }
        p.setShader(null); p.setStyle(Paint.Style.FILL);
    }

    void icicle(Canvas c, float x, float y, float w, float h) {
        android.graphics.Path t = new android.graphics.Path();
        t.moveTo(x - w / 2, y); t.lineTo(x + w / 2, y); t.lineTo(x, y + h); t.close();
        c.drawPath(t, p);
    }

    void hazard(Canvas c, float x, float y, float w, float h) {
        c.save(); c.clipRect(x, y, x + w, y + h);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF15150F); c.drawRect(x, y, x + w, y + h, p);
        p.setColor(0xFFE8C33A);
        android.graphics.Path s = new android.graphics.Path();
        for (float k = -h - w; k < w + h; k += 28) { s.moveTo(x + k, y + h); s.lineTo(x + k + 14, y + h); s.lineTo(x + k + 14 + h, y); s.lineTo(x + k + h, y); s.close(); }
        c.drawPath(s, p);
        c.restore();
    }

    void holly(Canvas c, float x, float y) {
        p.setColor(0xFF1F7A3E);
        for (int i = 0; i < 3; i++) {
            c.save(); c.rotate(-40 + i * 40, x, y);
            rf.set(x - 30, y - 9, x, y + 9); c.drawOval(rf, p);
            c.restore();
        }
        p.setColor(0xFFD8232B); c.drawCircle(x + 4, y - 4, 6, p); c.drawCircle(x + 12, y + 3, 6, p); c.drawCircle(x + 2, y + 8, 6, p);
        p.setColor(0x88FFFFFF); c.drawCircle(x + 2, y - 6, 2, p);
    }

    void drawFooter(Canvas c) {
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        p.setColor(th.footerBg); c.drawRect(0, 1034, W, H, p);
        if (th.id == Theme.WEST) {                                   // wooden plank
            p.setColor(0x22000000);
            for (int k = 0; k < 5; k++) c.drawRect(0, 1040 + k * 9, W, 1041 + k * 9, p);
        }
        p.setColor(th.id == Theme.CLASSIC ? 0xFF1C2433 : th.stroke); c.drawRect(0, 1034, W, 1036, p);
        int[] cols = {RED, GREEN, YELLOW, BLUE};
        String[] lab = th.foot;
        int fc = th.light ? 0xFFF2E2BE : th.tabIdle;
        float x = 64;
        tp.setTypeface(cond); tp.setTextSize(21);
        for (int i = 0; i < 4; i++) {
            p.setColor(cols[i]); c.drawCircle(x + 9, 1058, 9, p);
            text(c, lab[i], x + 26, 1065, cond, 21, fc, Paint.Align.LEFT);
            x += 26 + tp.measureText(lab[i]) + 34;
        }
        String hint = ov != null ? "[◀ ▶] VÆLG  ·  [OK] BEKRÆFT  ·  [TILBAGE] LUK"
                : inTabs ? "[◀ ▶] SEKTION  ·  [▼] INDHOLD  ·  [TILBAGE] " + (tab == T_NOW ? "AFSLUT" : "TIL NU")
                : "[◀ ▶ ▲ ▼] NAVIGER  ·  [OK] VÆLG  ·  [MENU] DETALJER  ·  [TILBAGE] MENU";
        text(c, hint, W - 64, 1065, cond, 21, fc, Paint.Align.RIGHT);
    }

    void drawOverlay(Canvas c) {
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        p.setColor(0xD905080E); c.drawRect(0, 0, W, H, p);
        float x = 330, y = 190, w = 1260, h = 700;
        rf.set(x, y, x + w, y + h);
        p.setColor(0xFF101826); c.drawRoundRect(rf, 28, 28, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0x88E8B04A); c.drawRoundRect(rf, 28, 28, p); p.setStyle(Paint.Style.FILL);
        Item it = ov;
        boolean tape = it.tape();
        if (tape && ovBack) { drawBackCover(c, it, x + 60, y + 50, w - 120, h - 190); drawButtons(c, x, y, h); return; }
        float iw = tape ? 280 : 520, ih = tape ? 420 : 292;
        if (tape) drawTape(c, it, x + 60, y + 60, iw, ih); else drawImage(c, it, x + 60, y + 60, iw, ih, 16, false);
        float tx = x + 60 + iw + 50, tw = x + w - 60 - tx;
        tp.setTypeface(serif); tp.setTextSize(44);
        float ty = y + 110;
        for (String s : wrap(it.title, tw, 2)) { text(c, s, tx, ty, serif, 44, CREAM, Paint.Align.LEFT); ty += 54; }
        tp.setTypeface(cond); tp.setTextSize(25);
        text(c, ell(it.sub, tw), tx, ty + 4, cond, 25, DIM, Paint.Align.LEFT);
        ty += 56;
        tp.setTypeface(cond); tp.setTextSize(24);
        for (String s : wrap(it.desc.isEmpty() || "action".equals(it.kind) ? "" : it.desc, tw, tape ? 5 : 6)) { text(c, s, tx, ty, cond, 24, TXT, Paint.Align.LEFT); ty += 34; }
        if (!ovNote.isEmpty()) {
            ty += 14;
            tp.setTypeface(condB); tp.setTextSize(28);
            for (String s : wrap(ovNote, tw, 4)) { text(c, s, tx, ty, condB, 28, GOLD, Paint.Align.LEFT); ty += 38; }
        }
        drawButtons(c, x, y, h);
    }

    void drawButtons(Canvas c, float x, float y, float h) {
        float bx = x + 60, by = y + h - 110;
        tp.setTypeface(condB); tp.setTextSize(26);
        float fr = bx;                                                      // 1.19: many buttons slide sideways so the focused one stays inside
        for (int i = 0; i <= ovFocus && i < ovBtns.size(); i++) fr += tp.measureText(L.t(ovBtns.get(i))) + 64 + 20;
        float shift = Math.max(0, fr - 20 - (x + 1260 - 60));
        bx -= shift;
        c.save(); c.clipRect(x + 20, by - 30, x + 1260 - 20, by + 90);
        for (int i = 0; i < ovBtns.size(); i++) {
            String s = L.t(ovBtns.get(i));
            float bw = tp.measureText(s) + 64;
            rf.set(bx, by, bx + bw, by + 64);
            boolean f = i == ovFocus;
            float lift = f ? 3 : 0;                                         // a physical key: shadow, bevel, lift when focused
            rf.offset(0, -lift);
            p.setShader(null);
            if (f) { for (int g = 3; g >= 1; g--) { rf.inset(-g * 4, -g * 4); p.setColor((GOLD & 0x00FFFFFF) | (0x14 << 24)); c.drawRoundRect(rf, 14 + g * 4, 14 + g * 4, p); rf.inset(g * 4, g * 4); } }
            rf.offset(0, 6 + lift); p.setColor(0x88000000); c.drawRoundRect(rf, 14, 14, p); rf.offset(0, -6 - lift);
            int top = f ? lighten(GOLD, 0.28f) : 0xFF26324A, bot = f ? darken(GOLD, 0.22f) : 0xFF101723;
            p.setShader(new LinearGradient(0, rf.top, 0, rf.bottom, top, bot, Shader.TileMode.CLAMP)); c.drawRoundRect(rf, 14, 14, p); p.setShader(null);
            p.setColor(f ? 0x66FFFFFF : 0x22FFFFFF); c.drawRect(rf.left + 14, rf.top + 2, rf.right - 14, rf.top + 4, p);   // top highlight
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(f ? 0xFFFFE7B0 : STROKE); c.drawRoundRect(rf, 14, 14, p); p.setStyle(Paint.Style.FILL);
            text(c, s, rf.centerX(), rf.top + 42, condB, 26, f ? 0xFF15100A : TXT, Paint.Align.CENTER);
            tp.setTypeface(condB); tp.setTextSize(26);
            bx += bw + 20;
        }
        c.restore();
        if (shift > 0) text(c, "‹", x + 34, by + 44, condB, 40, GOLD, Paint.Align.CENTER);
    }

    /** Back of the VHS box: synopsis, specs and a decorative barcode. */
    void drawBackCover(Canvas c, Item it, float x, float y, float w, float h) {
        int spine = it.tint != 0 ? spineTint(it.tint) : SPINES[Math.abs(it.group.hashCode()) % SPINES.length];
        rf.set(x, y, x + w, y + h);
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0xFF0E0E14); c.drawRoundRect(rf, 10, 10, p);
        p.setColor(spine); c.drawRect(x, y, x + w, y + 70, p);
        tp.setTypeface(serif); tp.setTextSize(36);
        text(c, ell(it.title.toUpperCase(DA), w - 60), x + 30, y + 48, serif, 36, 0xFFFFFFFF, Paint.Align.LEFT);
        float colW = w * 0.6f;
        text(c, "OM FILMEN", x + 30, y + 118, condB, 24, GOLD, Paint.Align.LEFT);
        tp.setTypeface(cond); tp.setTextSize(23);
        float ty = y + 156;
        String d = it.desc.isEmpty() ? "Arkivet har ingen beskrivelse af denne titel. Spol frem til titlerne, så finder du selv ud af det." : it.desc;
        boolean still = "plex".equals(it.kind) && !it.art.isEmpty();
        for (String l : wrap(d, colW - 40, still ? 4 : 10)) { text(c, l, x + 30, ty, cond, 23, TXT, Paint.Align.LEFT); ty += 32; }
        if (still) {                                                  // scene photos, like the back of a real box
            cur = c;
            Bitmap sb = Img.get(it.art, this);
            float sw = (colW - 70) / 2f, shh = sw * 9 / 16f, sy0 = y + h - 70 - shh;
            for (int q = 0; q < 2; q++) {
                float sx0 = x + 30 + q * (sw + 10);
                p.setColor(0xFFF3F0E6); c.drawRect(sx0 - 4, sy0 - 4, sx0 + sw + 4, sy0 + shh + 4, p);
                if (sb != null) {
                    int bw = sb.getWidth(), bh = sb.getHeight(), cw = bw / 2, ch = Math.min(bh, cw * 9 / 16);
                    Rect src = new Rect(q * (bw - cw), (bh - ch) / 2, q * (bw - cw) + cw, (bh - ch) / 2 + ch);
                    c.drawBitmap(sb, src, new RectF(sx0, sy0, sx0 + sw, sy0 + shh), ip);
                } else { p.setColor(0xFF22222A); c.drawRect(sx0, sy0, sx0 + sw, sy0 + shh, p); }
            }
        }
        float sx = x + colW + 20;
        text(c, "DATA", sx, y + 118, condB, 24, GOLD, Paint.Align.LEFT);
        boolean px = "plex".equals(it.kind);
        String[] spec = px ? new String[]{
                "Spilletid: " + (it.duration > 0 ? time(it.duration) : "ukendt"),
                "Udgivet: " + (it.sub.isEmpty() ? "ukendt" : it.sub.split(" · ")[0]),
                "Instruktør: " + (it.director.isEmpty() ? "ukendt" : it.director),
                "Genre: " + (it.genre.isEmpty() ? "–" : it.genre),
                "Studie: " + (it.studio.isEmpty() ? "–" : it.studio),
                "Aldersgrænse: " + (it.rating.isEmpty() ? "–" : it.rating),
                "Kilde: din Plex-samling"} : new String[]{
                "Spilletid: " + (it.duration > 0 ? time(it.duration) : "ukendt"),
                "Udgivet: " + (it.sub.isEmpty() ? "ukendt" : it.sub.split(" · ")[0]),
                "Format: VHS · PAL",
                "Hylde: " + it.group,
                "Kilde: Internet Archive",
                "Rettigheder: public domain"};
        float sy = y + 156;
        for (String sp : spec) { tp.setTypeface(cond); tp.setTextSize(23); text(c, ell(sp, w - colW - 60), sx, sy, cond, 23, TXT, Paint.Align.LEFT); sy += spec.length > 6 ? 32 : 36; }
        float bx = sx, by = y + h - 120;
        rf.set(bx, by, bx + 250, by + 90); p.setColor(0xFFF3F0E6); c.drawRect(rf, p);
        long hsh = Math.abs((long) it.id.hashCode()) + 7;
        float bxx = bx + 12;
        p.setColor(0xFF111111);
        for (int i = 0; i < 38 && bxx < bx + 238; i++) {
            float bw = 1.5f + ((hsh >> (i % 30)) & 3);
            if (((hsh >> ((i * 7) % 31)) & 1) == 1 || i % 5 == 0) c.drawRect(bxx, by + 10, bxx + bw, by + 66, p);
            bxx += bw + 2;
        }
        text(c, "RV-" + String.format(Locale.US, "%06d", hsh % 1_000_000), bx + 125, by + 84, cond, 17, 0xFF111111, Paint.Align.CENTER);
        text(c, "HUSK AT SPOLE TILBAGE", x + 30, y + h - 26, condB, 20, 0xFFB9BFC9, Paint.Align.LEFT);
    }

    /** The rewind ritual: a cassette with spinning reels while the tape is "rewound". */
    void drawRewind(Canvas c, long now) {
        float k = Math.min(1f, (now - rwAt) / 1700f);
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        p.setColor(0xE605080E); c.drawRect(0, 0, W, H, p);
        float x = W / 2f - 400, y = 280, sc = 800 / 20f, tw = 800, thh = 464;        // 2.4: the rendered cassette; 20 × 11.6 cm of it are the picture
        Bitmap tb = VhsArt.get("rwt", this, () -> VhsArt.raw(getResources(), R.drawable.vhs_tape)), hub = VhsArt.get("rwh", this, () -> VhsArt.raw(getResources(), R.drawable.vhs_hub));
        if (tb != null) {
            Bitmap lb = VhsArt.get("rwl" + rwItem.key(), this, () -> VhsArt.label(rwItem, rwItem.title, 592, 352, false));
            float[] q = VhsArt.Q_TAPE;
            if (lb != null) { rf.set(x + q[0] * tw, y + q[1] * thh, x + q[2] * tw, y + q[5] * thh); c.drawBitmap(lb, null, rf, ip); }
            rf.set(x, y, x + tw, y + thh); c.drawBitmap(tb, null, rf, ip);
            float cy = y + thh / 2 - 0.35f * sc, a = (now - rwAt) * -0.9f; float[] rad = {1.7f + 2.3f * k, 4.0f - 2.3f * k};
            for (int r = 0; r < 2 && hub != null; r++) {                      // the reels turn behind the two windows
                float cx = W / 2f + (r == 0 ? -4.6f : 4.6f) * sc, wx = W / 2f + (r == 0 ? -6.35f : 6.35f) * sc;
                c.save(); c.clipRect(wx - 1.95f * sc, cy - 2.7f * sc, wx + 1.95f * sc, cy + 2.7f * sc);
                p.setColor(0xFF0B0A0A); c.drawRect(wx - 90, cy - 120, wx + 90, cy + 120, p);
                p.setShader(new RadialGradient(cx - 20, cy - 30, rad[r] * sc, 0xFF3A2A20, 0xFF17100C, Shader.TileMode.CLAMP)); c.drawCircle(cx, cy, rad[r] * sc, p); p.setShader(null);
                c.rotate(a, cx, cy); rf.set(cx - 1.35f * sc, cy - 1.35f * sc, cx + 1.35f * sc, cy + 1.35f * sc); c.drawBitmap(hub, null, rf, ip);
                c.restore();
                p.setShader(new LinearGradient(wx - 80, cy - 110, wx + 40, cy + 110, 0x26FFFFFF, 0x04FFFFFF, Shader.TileMode.CLAMP)); c.drawRect(wx - 1.95f * sc, cy - 2.7f * sc, wx + 1.95f * sc, cy + 2.7f * sc, p); p.setShader(null);
            }
        }
        y = 330;
        text(c, "◀◀  SPOLER TILBAGE", W / 2f, y + 460, serif, 46, CREAM, Paint.Align.CENTER);
        rf.set(W / 2f - 300, y + 500, W / 2f + 300, y + 512); p.setColor(0x44FFFFFF); c.drawRoundRect(rf, 6, 6, p);
        rf.set(W / 2f - 300, y + 500, W / 2f - 300 + 600 * k, y + 512); p.setColor(GOLD); c.drawRoundRect(rf, 6, 6, p);
    }

    long saverAt;
    final List<Item> amb = new ArrayList<>();
    LinearGradient ambG;

    /** 2.3 ambient screensaver: the artwork of what is on the home and film shelves (rated titles only, none rated for adults: nobody chose them). */
    void ambient() {
        amb.clear();
        if (!Store.flag("ambient", true)) return;
        java.util.Set<String> had = new java.util.HashSet<>();
        for (int t : new int[]{T_NOW, T_FILM, T_SERIES}) for (Row r : rows[t]) for (Item it : r.items)
            if ("plex".equals(it.kind) && !it.art.isEmpty() && !it.rating.isEmpty() && had.add(it.art) && !it.rating.toUpperCase(Locale.ROOT).matches(".*(18|\\bR\\b|\\bX\\b|NC-17|TV-MA|UNRATED|NOT RATED|\\bNR\\b).*") && !it.genre.toLowerCase(Locale.ROOT).matches(".*(eroti|adult|voksen).*")) amb.add(it);
        java.util.Collections.shuffle(amb);
        while (amb.size() > 30) amb.remove(amb.size() - 1);
    }

    /** One picture for 14 s, 1.5 s crossfade. Returns ms to the next frame: once a second while a picture stands still. */
    long drawAmbient(Canvas c, long now) {
        long t = now - saverAt; int i = (int) (t / 14_000), n = amb.size();
        float k = Math.min(1f, (t % 14_000) / 1500f);
        Item it = amb.get(i % n);
        if (n > 1 && t % 14_000 > 3000 && Img.get(it.art, this, 1280) == null) {                  // picture missing: drop it, never a black screen
            amb.remove(i % n); saverAt = now - (long) (i % (n - 1)) * 14_000; return 33;
        }
        Bitmap b = Img.get(it.art, this, 1280), a = i > 0 && k < 1 ? Img.get(amb.get((i - 1) % n).art, this, 1280) : null;
        if (t % 14_000 > 6000) Img.get(amb.get((i + 1) % n).art, this, 1280);                    // the next one ready in time
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0xFF000000); c.drawRect(0, 0, W, H, p);
        if (a != null) cover(c, a, 255);
        if (b != null) cover(c, b, (int) (255 * k));
        if (ambG == null) ambG = new LinearGradient(0, H * 0.6f, 0, H, 0x000A0706, 0xE60A0706, Shader.TileMode.CLAMP);
        p.setShader(ambG); c.drawRect(0, H * 0.6f, W, H, p); p.setShader(null);
        boolean left = i % 2 == 0; float dy = i % 3 * 18;                                         // texts move between pictures: no burn-in
        text(c, ell2(it.title), left ? 90 : W - 90, H - 110 - dy, serif, 50, CREAM, left ? Paint.Align.LEFT : Paint.Align.RIGHT);
        text(c, "Plex" + (it.genre.isEmpty() ? "" : " · " + it.genre), left ? 92 : W - 92, H - 70 - dy, cond, 26, 0xFFB9BFC9, left ? Paint.Align.LEFT : Paint.Align.RIGHT);
        text(c, clockF.format(new Date()), left ? W - 90 : 90, H - 80 - dy, condB, 72, CREAM, left ? Paint.Align.RIGHT : Paint.Align.LEFT);
        return k < 1 && !Q.still() ? 33 : 1000;
    }
    String ell2(String s) { tp.setTypeface(serif); tp.setTextSize(50); return ell(s, 1200); }
    void cover(Canvas c, Bitmap b, int alpha) {
        float s = Math.max(W / (float) b.getWidth(), H / (float) b.getHeight()), w = b.getWidth() * s, h = b.getHeight() * s;
        rf.set((W - w) / 2, (H - h) / 2, (W + w) / 2, (H + h) / 2); ip.setAlpha(alpha); c.drawBitmap(b, null, rf, ip); ip.setAlpha(255);
    }

    /** Idle screensaver: drifting logo plus rotating teletext lines. */
    void drawSaver(Canvas c, long now) {
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF04060A); c.drawRect(0, 0, W, H, p);
        float bw = 520, bh = 90;
        float px = tri(now * 0.06f, W - bw), py = tri(now * 0.045f, H - 260 - bh) + 40;
        drawLogo(c, px, py);
        text(c, "RETROVISION", px + 104, py + 46, serif, 40, CREAM, Paint.Align.LEFT);
        text(c, "DANMARK", px + 106, py + 76, condB, 24, GOLD, Paint.Align.LEFT);
        Info in = host.info(T_NOW, null);
        if (!in.lines.isEmpty()) {
            int i = (int) ((now / 6000) % in.lines.size());
            rf.set(0, H - 150, W, H); p.setColor(0xFF000000); c.drawRect(rf, p);
            text(c, "TELETEKST 100", 80, H - 84, condB, 30, CYAN, Paint.Align.LEFT);
            text(c, in.lines.get(i), 380, H - 84, condB, 30, 0xFFE8E400, Paint.Align.LEFT);
            text(c, "Tryk på en knap for at fortsætte", 80, H - 40, cond, 22, DIM, Paint.Align.LEFT);
        }
        text(c, clockF.format(new Date()), W - 80, H - 70, condB, 60, CREAM, Paint.Align.RIGHT);
        if (crt && !Q.lite()) c.drawRect(0, 0, W, H, scan);
    }

    static float tri(float t, float span) { float m = t % (2 * span); return m < span ? m : 2 * span - m; }

    void drawToast(Canvas c) {
        tp.setTypeface(condB); tp.setTextSize(27);
        float w = tp.measureText(toast) + 70;
        rf.set(W / 2f - w / 2, 950, W / 2f + w / 2, 1012);
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0xF01A2333); c.drawRoundRect(rf, 31, 31, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(GOLD); c.drawRoundRect(rf, 31, 31, p); p.setStyle(Paint.Style.FILL);
        text(c, toast, W / 2f, 991, condB, 27, CREAM, Paint.Align.CENTER);
    }

    /** CRT power-on: a bright line opening into the picture. */
    void drawBoot(Canvas c, long t) {
        p.setShader(null); p.setStyle(Paint.Style.FILL);
        float k = t / 900f;
        float open = k < 0.35f ? 0 : Math.min(1f, (k - 0.35f) / 0.5f);
        float half = H / 2f * open;
        p.setColor(0xFF000000);
        c.drawRect(0, 0, W, H / 2f - half, p);
        c.drawRect(0, H / 2f + half, W, H, p);
        float lw = k < 0.35f ? W * (k / 0.35f) : W;
        int a = (int) (255 * (1 - open));
        p.setColor(Color.argb(a, 255, 250, 235));
        c.drawRect(W / 2f - lw / 2, H / 2f - 3 - half, W / 2f + lw / 2, H / 2f + 3 - half, p);
        c.drawRect(W / 2f - lw / 2, H / 2f - 3 + half, W / 2f + lw / 2, H / 2f + 3 + half, p);
    }
}
