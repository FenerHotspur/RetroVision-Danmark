package dk.sefblood.retrovision;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * "Biograf" layout (1.17): a full-screen cinematic home screen and a sliding glass sidebar on the left,
 * in the spirit of the big streaming boxes, drawn in RetroView's 1920×1080 design units.
 * Only drawing and remote navigation live here; rows, data, playback and the brain are RetroView's / MainActivity's,
 * so switching layout (Indstillinger → Biograf-layout) changes nothing else.
 *
 * Remote: LEFT at the start of a row or on the first hero button opens the sidebar · UP/DOWN rows ·
 * UP from the first row back to the hero buttons · OK opens · BACK: top of the page, then the sidebar.
 */
final class Cinema {
    final RetroView v;
    final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD), med = Typeface.create("sans-serif-medium", Typeface.NORMAL), reg = Typeface.create("sans-serif", Typeface.NORMAL);
    final Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final Path path = new Path();
    final Rect src = new Rect();
    final RectF dst = new RectF();

    boolean heroFocus = true;
    int heroBtn, featIdx, sideSel = 1;
    long featAt, sideAt, heroAt, expandAt;
    boolean wasSide, wasExpanded;
    String heroUrl = "";
    Bitmap heroBmp, prevBmp;

    Cinema(RetroView v) { this.v = v; }

    // ---------------------------------------------------------------- sidebar: four categories (1.18)
    static final class Entry {
        final String label, key, action; final int tab;
        Entry(String l, int t, String k, String a) { label = l; tab = t; key = k; action = a; }
        String act() { return action != null ? action : "nav:" + tab + ":" + key; }
    }

    static final class Cat {
        final String label, icon; final List<Entry> subs = new ArrayList<>();
        Cat(String l, String i) { label = l; icon = i; }
    }

    void nav(Cat c, String l, int tab, String key) { if (v.isVisible(tab)) c.subs.add(new Entry(l, tab, key, null)); }
    void act(Cat c, String l, String action) { c.subs.add(new Entry(l, -1, "", action)); }

    /** Everything the app can do, in four places. Rows are found by title, so nothing here duplicates a screen. */
    List<Cat> cats() {
        List<Cat> out = new ArrayList<>();
        boolean kid = Store.kid();
        Cat d = new Cat("Opdag", "discover");
        nav(d, "Hjem", RetroView.T_NOW, "");
        if (!kid && YtApi.on()) nav(d, "Trending", RetroView.T_NOW, "Trending");
        if (!kid) nav(d, "Anbefalet", RetroView.T_NOW, "Anbefalet");
        nav(d, "Dansk opdagelse", RetroView.T_DKYT, "TOP 100 DANSK");
        if (!kid) nav(d, "Filmkatalog", RetroView.T_VHS, "Katalog");
        Cat w = new Cat("Se", "watch");
        if (v.isVisible(RetroView.T_LIVE)) act(w, "Endeløs TV", "endless");
        nav(w, "Film", RetroView.T_FILM, "");
        nav(w, "Serier", RetroView.T_SERIES, "");
        nav(w, "YouTube", RetroView.T_DKYT, "");
        nav(w, "Live TV", RetroView.T_LIVE, "");
        nav(w, "Børn", RetroView.T_KIDS, "");
        nav(w, "Musik", RetroView.T_MUSIC, "");
        nav(w, "Dokumentar", RetroView.T_DOC, "");
        Cat l = new Cat("Mit bibliotek", "library");
        if (v.isVisible(RetroView.T_FILM)) { if (Plex.configured()) nav(l, "Plex-bibliotek", RetroView.T_FILM, "Plex"); else act(l, "Plex-bibliotek", "plex_login"); }
        if (!kid) act(l, "Yvonnes Video", "yvonne");          // 2.3: the VHS boutique room (Vesterbro)
        if (!kid && Plex.configured()) act(l, "Voksen 18+", "adult");            // 2.4: behind the PIN, never in a child profile
        nav(l, "VHS-butik", RetroView.T_VHS, "");
        nav(l, "Ønskeliste", RetroView.T_FAV, "");
        nav(l, "Fortsæt med at se", RetroView.T_NOW, "Fortsæt");
        nav(l, "Historik", RetroView.T_FAV, "Historik");
        nav(l, "Arkiv", RetroView.T_ARCH, "");
        Cat m = new Cat("Mit RetroVision", "me");
        if (v.isVisible(RetroView.T_SET)) {
            nav(m, "AI-hjernen", RetroView.T_SET, "AI-kontrolrum");
            nav(m, "Personalisering", RetroView.T_SET, "Tema");
            act(m, "Dagens briefing", "brain_brief");
            act(m, "Systemstatus", "health");
            nav(m, "Tilføjelser", RetroView.T_SET, "Tilføjelser");
            nav(m, "Indstillinger", RetroView.T_SET, "Kilder");
        }
        for (Cat c : new Cat[]{d, w, l, m}) if (!c.subs.isEmpty()) out.add(c);
        return out;
    }

    // focus inside the sidebar: 0 profile · 1 search · 2 a category · 3 one of its entries
    int fk = 3, fc, fs;
    String cur = "Opdag/Hjem";                                            // the entry whose screen is showing
    int expC = -1, prevC = -1; long expAt;

    int curCat(List<Cat> cs) {
        for (int i = 0; i < cs.size(); i++) for (Entry e : cs.get(i).subs) if ((cs.get(i).label + "/" + e.label).equals(cur) && (e.tab < 0 || e.tab == v.tab)) return i;
        for (int i = 0; i < cs.size(); i++) for (Entry e : cs.get(i).subs) if (e.tab == v.tab && e.key.isEmpty()) return i;
        return 0;
    }

    int openCat(List<Cat> cs) { return fk >= 2 ? fc : curCat(cs); }

    void openSide() {
        v.inTabs = true; sideAt = SystemClock.uptimeMillis();
        List<Cat> cs = cats();
        fk = 2; fc = 0; fs = 0;
        int c0 = curCat(cs);
        if (c0 < cs.size()) {
            List<Entry> sub = cs.get(c0).subs;
            for (int j = 0; j < sub.size(); j++) if ((cs.get(c0).label + "/" + sub.get(j).label).equals(cur)) { fk = 3; fc = c0; fs = j; }
            if (fk == 2) for (int j = 0; j < sub.size(); j++) if (sub.get(j).tab == v.tab && sub.get(j).key.isEmpty()) { fk = 3; fc = c0; fs = j; break; }
        }
        expC = openCat(cs); prevC = -1; expAt = 0;
    }

    void activate(List<Cat> cs) {
        v.inTabs = false; sideAt = SystemClock.uptimeMillis();
        if (fk == 0) { v.host.onActivate(Item.action("nav:" + RetroView.T_SET + ":Profiler", "Profil", "", "")); return; }
        if (fk == 1) { v.host.onActivate(Item.action("search_all", "Søg", "", "")); return; }
        Cat c = cs.get(fc);
        Entry e = c.subs.get(fk == 2 ? 0 : fs);
        cur = c.label + "/" + e.label;
        v.host.onActivate(Item.action(e.act(), e.label, "", ""));
    }

    void onTab() { heroFocus = true; heroBtn = 0; featIdx = 0; featAt = SystemClock.uptimeMillis(); }

    // ---------------------------------------------------------------- what the hero shows
    List<Item> featured() {
        List<Item> out = new ArrayList<>();
        for (RetroView.Row r : v.rows[v.tab]) {
            for (Item it : r.items) if (media(it) && (!it.art.isEmpty() || !it.img.isEmpty())) { out.add(it); if (out.size() >= 8) break; }
            if (!out.isEmpty()) break;
        }
        return out;
    }

    static boolean media(Item it) { return it != null && !"action".equals(it.kind) && !"msg".equals(it.kind); }

    /** For TalkBack; null when a card on a shelf is in focus. */
    String spoken() {
        if (v.inTabs) {
            List<Cat> cs = cats(); if (cs.isEmpty()) return "";
            Cat c = cs.get(Math.max(0, Math.min(cs.size() - 1, fc)));
            if (fk == 3 && !c.subs.isEmpty()) return L.t(c.subs.get(Math.max(0, Math.min(c.subs.size() - 1, fs))).label) + ", " + L.t(c.label);
            return fk == 2 ? L.t(c.label) + ", menu" : fk == 1 ? L.t("Søg") : "Profil";
        }
        if (!heroFocus) return null;
        Item it = heroItem();
        return it == null ? "" : it.title + ". " + it.sub + ". " + (heroBtn == 0 ? "Afspil" : heroBtn == 1 ? "Mere info" : heroBtn == 2 ? "Favorit" : "Næste forslag") + ", knap";
    }

    Item heroItem() {
        if (heroFocus) { List<Item> f = featured(); if (!f.isEmpty()) return f.get(featIdx % f.size()); }
        return v.focused();
    }

    // ---------------------------------------------------------------- keys
    boolean key(int code) {
        List<RetroView.Row> l = v.rows[v.tab];
        if (v.inTabs) {
            List<Cat> cs = cats();
            if (cs.isEmpty()) { v.inTabs = false; return true; }
            fc = Math.max(0, Math.min(cs.size() - 1, fc));
            int n = cs.get(fc).subs.size();
            fs = Math.max(0, Math.min(n - 1, fs));
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_UP:
                    if (fk == 3) { if (fs > 0) fs--; else fk = 2; }
                    else if (fk == 2) { if (fc > 0) fc--; else fk = 1; }
                    break;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (fk <= 1) { fk = 2; fc = 0; }
                    else if (fk == 2) { fk = 3; fs = 0; }
                    else if (fs < n - 1) fs++;
                    else if (fc < cs.size() - 1) { fc++; fk = 2; }
                    break;
                case KeyEvent.KEYCODE_DPAD_LEFT: if (fk == 1) fk = 0; else if (fk == 3) fk = 2; break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: if (fk == 0) fk = 1; else activate(cs); break;
                case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: activate(cs); break;
                case KeyEvent.KEYCODE_BACK:
                    if (v.tab != v.vis[0]) { cur = "Opdag/Hjem"; v.setTab(v.vis[0]); openSide(); } else v.host.onExit();
                    break;
                default: return false;
            }
            v.invalidate();
            return true;
        }
        if (heroFocus || l.isEmpty()) {
            Item it = heroItem();
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT: if (heroBtn > 0) heroBtn--; else openSide(); break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: heroBtn = Math.min(3, heroBtn + 1); break;
                case KeyEvent.KEYCODE_DPAD_DOWN: if (!l.isEmpty()) { heroFocus = false; v.rowIdx[v.tab] = 0; } break;
                case KeyEvent.KEYCODE_DPAD_UP: break;
                case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                    if (heroBtn == 3) { featIdx++; featAt = SystemClock.uptimeMillis(); break; }
                    if (it == null) break;
                    if (heroBtn == 0) v.host.onActivate(it);
                    else if (heroBtn == 1) v.host.onDetails(it);
                    else v.host.onButton(Store.isFav(it) ? "FJERN FAVORIT" : it.vhs ? "♥ ØNSKELISTE" : "♥ FAVORIT", it);
                    break;
                case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_INFO: if (it != null) v.host.onDetails(it); break;
                case KeyEvent.KEYCODE_BACK: openSide(); break;
                default: return false;
            }
            v.invalidate();
            return true;
        }
        RetroView.Row r = v.curRow();
        if (r == null) { heroFocus = true; v.invalidate(); return true; }
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: if (r.col == 0) openSide(); else r.col--; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: r.col = Math.min(r.items.size() - 1, r.col + 1); break;
            case KeyEvent.KEYCODE_DPAD_UP: if (v.rowIdx[v.tab] > 0) v.rowIdx[v.tab]--; else { heroFocus = true; heroBtn = 0; } break;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (v.rowIdx[v.tab] < l.size() - 1) v.rowIdx[v.tab]++; break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: { Item f = v.focused(); if (f != null) v.host.onActivate(f); break; }
            case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_INFO: { Item g = v.focused(); if (g != null) v.host.onDetails(g); break; }
            case KeyEvent.KEYCODE_BACK: if (v.rowIdx[v.tab] > 0) v.rowIdx[v.tab] = 0; else { heroFocus = true; heroBtn = 0; } break;
            default: return false;
        }
        v.invalidate();
        return true;
    }

    // ---------------------------------------------------------------- drawing
    static float ease(float t) { t = Math.max(0, Math.min(1, t)); return 1 - (1 - t) * (1 - t) * (1 - t); }

    /** Returns true while something animates. */
    boolean draw(Canvas c, long now) {
        boolean anim = false;
        final float W = RetroView.W, H = RetroView.H;
        boolean expanded = !heroFocus && v.rowIdx[v.tab] >= 1 && !v.rows[v.tab].isEmpty();
        if (expanded != wasExpanded) { wasExpanded = expanded; expandAt = now; }
        float ex = Q.still() ? 1f : ease((now - expandAt) / 280f); if (Perf.why("c-udvid", ex < 1)) anim = true;
        float e = expanded ? ex : 1 - ex;                                  // 0 = hero, 1 = rows fill the screen

        if (heroFocus && !v.inTabs && now - v.lastInput > 9000 && now - featAt > 9000) { featIdx++; featAt = now; }   // gentle carousel
        Item it = heroItem();
        long t = System.nanoTime();
        dimE = e;
        anim |= Perf.why("c-baggrund", drawBackdrop(c, it, now, W, H));
        t = v.sect("baggrund", t);

        // readable text: dark from the left and from the bottom
        // 2.2 "Sinema gecesi": warm cinema dark from the left and bottom, a soft top vignette; shaders made once
        if (!baked) {                                  // 2.2: normally baked into the backdrop picture (see bake)
            if (scrimL == null) {
                scrimL = new LinearGradient(0, 0, W * 0.66f, 0, 0xEB0A0706, 0x000A0706, Shader.TileMode.CLAMP);
                scrimB = new LinearGradient(0, H * 0.48f, 0, H, 0x000A0706, 0xF50A0706, Shader.TileMode.CLAMP);
                scrimT = new LinearGradient(0, 0, 0, H * 0.2f, 0x990A0706, 0x000A0706, Shader.TileMode.CLAMP);
            }
            bp.setShader(scrimL); c.drawRect(0, 0, W * 0.66f, H, bp);
            bp.setShader(scrimB); c.drawRect(0, H * 0.48f, W, H, bp);
            bp.setShader(scrimT); c.drawRect(0, 0, W, H * 0.2f, bp);
            bp.setShader(null);
        }
        if (e > 0 && !dimDone) { bp.setColor(((int) (0xC0 * e) << 24) | 0x0A0706); c.drawRect(0, 0, W, H, bp); }

        if (e < 1) drawInfo(c, it, 1 - e, now);

        // rows: peeking under the hero, or filling the screen when browsing further down
        v.rowsClipTop = (int) (700 - 560 * e);
        v.rowsClipBot = (int) H;
        v.rowsY0 = 722 - 360 * e;
        t = System.nanoTime();
        anim |= v.drawRows(c, now);
        t = v.sect("rækker", t);

        anim |= Perf.why("c-sidemenu", drawSidebar(c, now));
        if (v.inTabs || wasSide) v.sect("sidemenu", t);
        // 2.1 fix: this used to post a new 1-s tick on EVERY frame, so each frame scheduled another one a second
        // later and the hero kept redrawing at whatever rate it once had (~27 fps idle on the TV). One tick at a time now.
        if (heroFocus && !Q.lite() && now >= tickAt) { tickAt = now + 1000; v.postInvalidateDelayed(1000); }
        return anim;
    }

    long tickAt;
    static final int XFADE = 450;   // 220 ms was tried on the Chromecast: janky 7.5 -> 10.3 %, no gain, reverted
    boolean baked, dimDone;
    float dimE;
    int dimA = -1;
    android.graphics.ColorFilter dimF;
    volatile boolean baking;
    final java.util.LinkedHashMap<Bitmap, Bitmap> bakes = new java.util.LinkedHashMap<>();
    boolean bakedScan;
    final java.util.Set<Bitmap> bakeFail = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    static final java.util.concurrent.ExecutorService BAKER = java.util.concurrent.Executors.newSingleThreadExecutor();

    /** The backdrop of one hero picture with CRT lines and scrims drawn in, made off the main thread; null until ready. */
    Bitmap bake(Bitmap raw, boolean scanOn, float W, float H) {
        if (scanOn != bakedScan) { bakes.clear(); bakedScan = scanOn; }
        Bitmap b = bakes.get(raw);
        if (b != null || baking || bakeFail.contains(raw)) return b;
        baking = true;
        final Paint scanP = scanOn ? new Paint(v.scan) : null;
        BAKER.execute(() -> {
            Bitmap out = null;
            try {
                out = Bitmap.createBitmap((int) W, (int) H, Bitmap.Config.ARGB_8888);
                Canvas k = new Canvas(out);
                k.drawColor(0xFF0A0706);
                Paint q = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                float ar = raw.getWidth() / (float) raw.getHeight();
                if (ar >= 1.2f) fillTo(k, raw, 0, 0, W, H, q);
                else {
                    q.setAlpha(70); fillTo(k, raw, 0, 0, W, H, q); q.setAlpha(255);
                    float ph = H, pw = ph * ar, x = W - pw - 40;
                    k.drawBitmap(raw, null, new RectF(x, 0, x + pw, ph), q);
                    q.setShader(new LinearGradient(x, 0, x + pw * 0.35f, 0, 0xFF050608, 0x00050608, Shader.TileMode.CLAMP));
                    k.drawRect(x - 1, 0, x + pw * 0.35f, ph, q); q.setShader(null);
                }
                if (scanP != null) k.drawRect(0, 0, W, H, scanP);
                q.setShader(new LinearGradient(0, 0, W * 0.66f, 0, 0xEB0A0706, 0x000A0706, Shader.TileMode.CLAMP)); k.drawRect(0, 0, W * 0.66f, H, q);
                q.setShader(new LinearGradient(0, H * 0.48f, 0, H, 0x000A0706, 0xF50A0706, Shader.TileMode.CLAMP)); k.drawRect(0, H * 0.48f, W, H, q);
                q.setShader(new LinearGradient(0, 0, 0, H * 0.2f, 0x990A0706, 0x000A0706, Shader.TileMode.CLAMP)); k.drawRect(0, 0, W, H * 0.2f, q);
            } catch (Throwable e) { out = null; }
            final Bitmap fo = out;
            v.post(() -> {
                baking = false;
                if (fo == null) bakeFail.add(raw);
                if (fo != null) { bakes.put(raw, fo); while (bakes.size() > 2) bakes.remove(bakes.keySet().iterator().next()); }
                v.invalidate();
            });
        });
        return null;
    }

    static void fillTo(Canvas k, Bitmap b, float x, float y, float w, float h, Paint q) {
        float s = Math.max(w / b.getWidth(), h / b.getHeight());
        float sw = w / s, sh = h / s;
        int sx = (int) ((b.getWidth() - sw) / 2), sy = (int) Math.max(0, (b.getHeight() - sh) * 0.3f);
        k.drawBitmap(b, new Rect(sx, sy, (int) (sx + sw), (int) (sy + sh)), new RectF(x, y, x + w, y + h), q);
    }
    Shader scrimL, scrimB, scrimT;

    boolean drawBackdrop(Canvas c, Item it, long now, float W, float H) {
        String url = it == null ? "" : !it.art.isEmpty() ? it.art : it.img;
        Bitmap b = url.isEmpty() ? null : Img.get(url, v);
        dimDone = false;
        if (!url.isEmpty() && !url.equals(heroUrl) && b != null) {
            prevBmp = heroBmp; heroBmp = b; heroUrl = url;
            // 2.3 (Chromecast GPU bisect: the backdrop crossfade was the largest single cost, GPU p90 25 → 17 ms
            // without it). Behind the rows the picture is 75 % dimmed, so there it changes at once; the full
            // crossfade (220 ms since 2.3: half the two-picture GPU frames on the Chromecast) stays on the hero screen, where it is seen.
            heroAt = dimE >= 1f ? now - XFADE : now;
        }
        float a = Q.still() ? 1f : Math.min(1f, (now - heroAt) / (float) XFADE);
        // 2.2 Chromecast profile: the GPU (Mali-G31) was the limit, not the CPU — every frame filled the screen
        // 5–6 times (clear, picture, CRT lines, three scrims). The same layers are now drawn once into one picture
        // per hero (background thread) and each frame draws only that picture. Same pixels; live path until ready.
        boolean scanOn = v.crt && !Q.lite() && (RetroView.dbgOff & 8) == 0;
        if ((RetroView.dbgOff & 16) != 0) { c.drawColor(0xFF0A0706); baked = false; return false; }
        Bitmap ch = heroBmp == null ? null : bake(heroBmp, scanOn, W, H);
        Bitmap cp = prevBmp == null || a >= 1 ? null : bake(prevBmp, scanOn, W, H);
        baked = ch != null && (prevBmp == null || a >= 1 || cp != null);
        if (baked) {
            dst.set(0, 0, W, H); bp.setShader(null);
            // 2.2: the rows' dimming (0xC0 of cinema black over everything) as a colour filter on the same draw:
            // src*(1-α) + black*α — identical result, one full-screen fill instead of two (Chromecast GPU)
            dimDone = dimE > 0 && cp == null && a >= 1;
            if (dimDone) {
                int ai = (int) (0xC0 * dimE), m = 255 - ai;
                if (ai != dimA) { dimA = ai; dimF = new android.graphics.LightingColorFilter(0xFF000000 | m << 16 | m << 8 | m, 0xFF000000 | (10 * ai / 255) << 16 | (7 * ai / 255) << 8 | (6 * ai / 255)); }
                bp.setColorFilter(dimF);
            }
            if (cp != null) { bp.setAlpha(255); c.drawBitmap(cp, null, dst, bp); }
            bp.setAlpha((int) (255 * a)); c.drawBitmap(ch, null, dst, bp); bp.setAlpha(255);
            bp.setColorFilter(null);
            return a < 1;                       // 2.3: no redraw loop while a bake runs; its finish calls invalidate()
        }
        c.drawColor(0xFF0A0706);
        if (prevBmp != null && a < 1) cover(c, prevBmp, 255, W, H);
        if (heroBmp != null) cover(c, heroBmp, (int) (255 * a), W, H);
        else if (v.bg != null) c.drawBitmap(v.bg, null, new RectF(0, 0, W, H), null);
        if (v.crt && !Q.lite()) c.drawRect(0, 0, W, H, v.scan);                        // the VHS/CRT lines, if switched on
        return a < 1;
    }

    /** Wide art fills the screen; a portrait poster stands on the right over a dim, enlarged copy of itself. */
    void cover(Canvas c, Bitmap b, int alpha, float W, float H) {
        float ar = b.getWidth() / (float) b.getHeight();
        bp.setShader(null); bp.setAlpha(alpha);
        if (ar >= 1.2f) {
            fill(c, b, 0, 0, W, H);
        } else {
            bp.setAlpha(alpha * 70 / 255); fill(c, b, 0, 0, W, H);
            bp.setAlpha(alpha);
            float ph = H, pw = ph * ar, x = W - pw - 40;
            dst.set(x, 0, x + pw, ph);
            c.drawBitmap(b, null, dst, bp);
            bp.setShader(new LinearGradient(x, 0, x + pw * 0.35f, 0, 0xFF050608, 0x00050608, Shader.TileMode.CLAMP));
            bp.setAlpha(alpha); c.drawRect(x - 1, 0, x + pw * 0.35f, ph, bp); bp.setShader(null);
        }
        bp.setAlpha(255);
    }

    void fill(Canvas c, Bitmap b, float x, float y, float w, float h) {
        float s = Math.max(w / b.getWidth(), h / b.getHeight());
        float sw = w / s, sh = h / s;
        int sx = (int) ((b.getWidth() - sw) / 2), sy = (int) Math.max(0, (b.getHeight() - sh) * 0.3f);   // keep faces (upper part)
        src.set(sx, sy, (int) (sx + sw), (int) (sy + sh));
        dst.set(x, y, x + w, y + h);
        c.drawBitmap(b, src, dst, bp);
    }

    void drawInfo(Canvas c, Item it, float alpha, long now) {
        int A = (int) (255 * alpha);
        float x = 150;
        if (it == null) {
            v.text(c, tabName(), x, 470, bold, 104, (A << 24) | 0xFFFFFF, Paint.Align.LEFT);
            return;
        }
        // title (two lines at most, shrinks when long)
        float size = 112;
        v.tp.setTypeface(bold); v.tp.setTextSize(size);
        while (size > 64 && v.tp.measureText(it.title) > 1700) { size -= 6; v.tp.setTextSize(size); }
        List<String> tl = v.wrap(it.title, 880, 2);
        if (tl.size() > 1) { size = Math.min(size, 86); v.tp.setTextSize(size); tl = v.wrap(it.title, 880, 2); }
        float ty = 452 - (tl.size() - 1) * size * 0.95f;
        for (String s : tl) { shadowText(c, s, x, ty, bold, size, A); ty += size * 0.95f; }

        // meta line: source badge · kind · genre · year, rating
        float my = 512;      // 2.5: a little higher, the description touched the buttons
        String badge = "yt".equals(it.kind) || "ytc".equals(it.kind) || "ytch".equals(it.kind) ? "▶" : "plex".equals(it.kind) || "pxch".equals(it.kind) ? "P" : "RV";
        bp.setColor((A * 0xCC / 255) << 24 | 0x111316); c.drawCircle(x + 22, my - 10, 22, bp);
        v.text(c, badge, x + 22, my - 1, bold, badge.length() > 1 ? 17 : 22, (A << 24) | 0xFFFFFF, Paint.Align.CENTER);
        String meta = meta(it);
        v.tp.setTypeface(med); v.tp.setTextSize(30);
        meta = v.ell(meta, 900);
        v.text(c, meta, x + 58, my, med, 30, (A * 0xEE / 255) << 24 | 0xFFFFFF, Paint.Align.LEFT);
        String rating = "plex".equals(it.kind) ? it.rating : "";
        if (!rating.isEmpty()) {
            float rx = x + 58 + v.tp.measureText(meta) + 18;
            v.tp.setTypeface(bold); v.tp.setTextSize(20);
            float rw = v.tp.measureText(rating) + 16;
            dst.set(rx, my - 26, rx + rw, my + 2);
            bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(2); bp.setColor((A * 0xCC / 255) << 24 | 0xFFFFFF); c.drawRoundRect(dst, 6, 6, bp); bp.setStyle(Paint.Style.FILL);
            v.text(c, rating, rx + rw / 2, my - 5, bold, 20, (A << 24) | 0xFFFFFF, Paint.Align.CENTER);
        }

        // short description
        // 2.1: no description → nothing (the sub line is already in the meta line above; it used to repeat as "· 125 min")
        String d = RetroView.tidy("action".equals(it.kind) ? it.sub : it.desc);
        v.tp.setTypeface(med); v.tp.setTextSize(31);
        float dy = 566;
        for (String s : v.wrap(d.replace('\n', ' '), 860, 2)) { v.text(c, s, x, dy, med, 31, (A * 0xE6 / 255) << 24 | 0xFFFFFF, Paint.Align.LEFT); dy += 40; }

        // buttons (1.18): Play · More info · Watchlist · Next. Focused = white, the rest dark glass, like the big boxes.
        boolean on = heroFocus && !v.inTabs;
        float by = 670, bx = x;
        String[] pills = {L.t(playLabel(it)), L.t("Mere info")};
        for (int i = 0; i < 2; i++) {
            boolean f = on && heroBtn == i;
            v.tp.setTypeface(med); v.tp.setTextSize(30);
            float pw = v.tp.measureText(pills[i]) + 112, s0 = f ? 1.06f : 1f;
            dst.set(bx, by - 35, bx + pw, by + 35); scale(dst, s0);
            pill(c, dst, f, A);
            int fg = f ? (A << 24) | 0x15171C : (A << 24) | 0xFFFFFF;
            if (i == 0) triangle(c, dst.left + 46, dst.centerY(), 15, fg);
            else infoGlyph(c, dst.left + 46, dst.centerY(), 15, fg);
            v.text(c, pills[i], dst.left + 76, dst.centerY() + 10, med, 30, fg, Paint.Align.LEFT);
            bx = dst.right + 22;
        }
        for (int i = 2; i < 4; i++) {
            boolean f = on && heroBtn == i;
            float r = f ? 38 : 35, cx = bx + 35;
            dst.set(cx - r, by - r, cx + r, by + r);
            pill(c, dst, f, A);
            int fg = f ? (A << 24) | 0x15171C : (A << 24) | 0xFFFFFF;
            if (i == 2) recIcon(c, cx, by, Store.isFav(it), f, A, now);
            else chevron(c, cx + 3, by, 11, fg);
            bx += 92;
        }

        // credits on the right, when Plex knows them
        if ("plex".equals(it.kind) && !it.director.isEmpty()) {
            v.tp.setTypeface(med); v.tp.setTextSize(26);
            v.text(c, v.ell("Instruktør  " + it.director, 620), RetroView.W - 110, 690, med, 26, (A * 0xD0 / 255) << 24 | 0xFFFFFF, Paint.Align.RIGHT);
        }

        // carousel position
        List<Item> fe = featured();
        if (heroFocus && fe.size() > 1) {
            int n = fe.size(), cur = featIdx % n;
            float tw = n * 22 + 28, dx = RetroView.W * 0.56f - tw / 2, dy2 = 672;
            dst.set(dx - 14, dy2 - 16, dx + tw + 6, dy2 + 16);
            bp.setColor((A * 0x55 / 255) << 24 | 0x1A1C20); c.drawRoundRect(dst, 16, 16, bp);
            for (int i = 0; i < n; i++) {
                bp.setColor(i == cur ? (A << 24) | 0xFFFFFF : (A * 0x99 / 255) << 24 | 0xFFFFFF);
                if (i == cur) { dst.set(dx, dy2 - 6, dx + 34, dy2 + 6); c.drawRoundRect(dst, 6, 6, bp); dx += 46; }
                else { c.drawCircle(dx + 5, dy2, 5, bp); dx += 22; }
            }
        }
    }

    void shadowText(Canvas c, String s, float x, float y, Typeface tf, float size, int A) {
        if ((RetroView.dbgOff & 32) == 0) v.tp.setShadowLayer(18, 0, 4, (A * 0x99 / 255) << 24);
        v.text(c, s, x, y, tf, size, (A << 24) | 0xFFFFFF, Paint.Align.LEFT);
        v.tp.clearShadowLayer();
    }

    /** One hero button: white when focused, otherwise a dark translucent glass with a faint rim. */
    void pill(Canvas c, RectF r, boolean f, int A) {
        float rad = r.height() / 2;
        bp.setShader(null);
        if (f) {
            bp.setColor((A * 0x55 / 255) << 24); RectF sh = new RectF(r); sh.offset(0, 8); c.drawRoundRect(sh, rad, rad, bp);
            RectF g = new RectF(r); g.inset(-6, -6); bp.setColor((A * 0x40 / 255) << 24 | 0xE8B04A); c.drawRoundRect(g, rad + 6, rad + 6, bp);   // 2.3: amber halo
        }
        bp.setColor(f ? (A << 24) | 0xF7EBD2 : (A * 0x8C / 255) << 24 | 0x23262D); c.drawRoundRect(r, rad, rad, bp);
        if (!f) { bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(1.5f); bp.setColor((A * 0x40 / 255) << 24 | 0xFFFFFF); c.drawRoundRect(r, rad, rad, bp); bp.setStyle(Paint.Style.FILL); }
    }

    /** 2.3 RetroVision REC / save-to-cassette mark (vector, sharp at any size): a small VHS cassette with two reels
     *  and the red record lamp. Not saved: hollow lamp ring. Saved: lit lamp. It never says it records video — it is a
     *  bookmark ("Gem på kassette"); the lamp only breathes softly while this button has focus. */
    void recIcon(Canvas c, float cx, float cy, boolean saved, boolean focus, int A, long now) {
        int ink = focus ? (A << 24) | 0x15171C : (A << 24) | 0xFFFFFF;
        float w = 34, h = 22, x = cx - w / 2, y = cy - h / 2 + 2;
        bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(2.6f); bp.setColor(ink);
        dst.set(x, y, x + w, y + h); c.drawRoundRect(dst, 4, 4, bp);
        c.drawCircle(x + 10, y + h * 0.48f, 3.6f, bp); c.drawCircle(x + w - 10, y + h * 0.48f, 3.6f, bp);
        c.drawLine(x + 7, y + h - 5, x + w - 7, y + h - 5, bp);
        float lx = cx + w / 2 - 1, ly = y - 3, lr = 6.5f;
        float pulse = focus ? 1f : 0.8f;     // static (no redraw loop on the Chromecast); brighter when focused
        bp.setStyle(Paint.Style.FILL);
        bp.setColor((A << 24) | (focus ? 0xF7EBD2 : 0x1A1412)); c.drawCircle(lx, ly, lr + 2.5f, bp);   // lamp bezel
        if (saved) {
            bp.setColor(((int) (A * 0x55 / 255 * pulse)) << 24 | 0xFF2A1E); c.drawCircle(lx, ly, lr + 5, bp);
            bp.setColor((A << 24) | 0xE8261A); c.drawCircle(lx, ly, lr, bp);
            bp.setColor((A * 0xCC / 255) << 24 | 0xFFB3A6); c.drawCircle(lx - 2, ly - 2, 1.8f, bp);       // glint
        } else {
            bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(2.4f); bp.setColor((A << 24) | 0xE8261A); c.drawCircle(lx, ly, lr - 1, bp);
            bp.setStyle(Paint.Style.FILL);
        }
        if (focus) {                                                   // label under the button while focused
            String lab = saved ? "GEMT PÅ KASSETTE" : "GEM PÅ KASSETTE";
            v.tp.setLetterSpacing(0.12f);
            v.text(c, lab, cx, cy + 68, bold, 18, (A * 0xE6 / 255) << 24 | 0xF3D9A0, Paint.Align.CENTER);
            v.tp.setLetterSpacing(0f);
        }
    }

    void infoGlyph(Canvas c, float cx, float cy, float r, int color) {
        bp.setColor(color); bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(2.6f); c.drawCircle(cx, cy, r, bp); bp.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy - r * 0.45f, 2.4f, bp);
        bp.setStrokeWidth(3f); bp.setStyle(Paint.Style.STROKE); bp.setStrokeCap(Paint.Cap.ROUND); c.drawLine(cx, cy - r * 0.05f, cx, cy + r * 0.5f, bp);
        bp.setStyle(Paint.Style.FILL); bp.setStrokeCap(Paint.Cap.BUTT);
    }

    void chevron(Canvas c, float cx, float cy, float s, int color) {
        bp.setColor(color); bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(4f); bp.setStrokeCap(Paint.Cap.ROUND); bp.setStrokeJoin(Paint.Join.ROUND);
        path.reset(); path.moveTo(cx - s * 0.5f, cy - s); path.lineTo(cx + s * 0.5f, cy); path.lineTo(cx - s * 0.5f, cy + s); c.drawPath(path, bp);
        bp.setStyle(Paint.Style.FILL); bp.setStrokeCap(Paint.Cap.BUTT);
    }

    static void scale(RectF r, float s) { float cx = r.centerX(), cy = r.centerY(), w = r.width() * s / 2, h = r.height() * s / 2; r.set(cx - w, cy - h, cx + w, cy + h); }

    void triangle(Canvas c, float cx, float cy, float s, int color) {
        path.reset(); path.moveTo(cx - s * 0.6f, cy - s); path.lineTo(cx + s, cy); path.lineTo(cx - s * 0.6f, cy + s); path.close();
        bp.setColor(color); c.drawPath(path, bp);
    }

    String playLabel(Item it) {
        if ("action".equals(it.kind) || "msg".equals(it.kind)) return "Åbn";
        if ("live".equals(it.kind) || "rvch".equals(it.kind) || "pxch".equals(it.kind) || "inf".equals(it.kind) || "ytch".equals(it.kind) || "ytc".equals(it.kind)) return "Se kanal";
        if ("plex".equals(it.kind) && "show".equals(it.plexType)) return "Se afsnit";
        if (it.tape() && Store.rentLeft(it) <= 0) return "Lej båndet";
        long pos = Store.resumePos(it);
        if (pos == 0 && "plex".equals(it.kind)) pos = it.offset;
        return pos > 0 ? "Fortsæt" : "Afspil";
    }

    String meta(Item it) {
        List<String> m = new ArrayList<>();
        switch (it.kind) {
            case "plex": m.add("show".equals(it.plexType) ? "Serie" : "episode".equals(it.plexType) ? "Afsnit" : "Film"); break;
            case "yt": m.add("YouTube"); if (!it.studio.isEmpty()) m.add(it.studio); break;
            case "ytc": m.add("YouTube-kanal"); break;
            case "arch": m.add(it.vhs ? "VHS" : "Arkivfilm"); break;
            case "live": case "rvch": case "pxch": case "inf": case "ytch": m.add(it.num > 0 ? "Kanal " + it.num : "Kanal"); break;
            case "action": return "RetroVision";
            default: break;
        }
        if (!it.genre.isEmpty() && !"yt".equals(it.kind) && !"ytc".equals(it.kind)) m.add(it.genre.split(",")[0].trim());
        if (!it.sub.isEmpty()) for (String s : RetroView.tidy(it.sub).split(" · ")) if (m.size() < 4 && !s.isEmpty() && !m.contains(s) && s.length() < 34) m.add(s);
        return RetroView.tidy(String.join(" · ", m));
    }

    String tabName() {
        for (Cat c : cats()) for (Entry e : c.subs) if (e.tab == v.tab && e.key.isEmpty()) return e.label;
        return "RetroVision";
    }

    // ---------------------------------------------------------------- the glass sidebar (1.18)
    Bitmap blurSrc, blurBmp;
    final Path clip = new Path();
    static final float CAT_H = 74, SUB_H = 52;

    /** A soft copy of the backdrop for the glass: scaled far down and back up (bilinear), made once per picture. */
    Bitmap blur() {
        if (heroBmp == null) return null;
        if (heroBmp != blurSrc) {
            try {
                Bitmap s1 = Bitmap.createScaledBitmap(heroBmp, 96, Math.max(1, 96 * heroBmp.getHeight() / heroBmp.getWidth()), true);
                Bitmap s2 = Bitmap.createScaledBitmap(s1, 24, Math.max(1, 24 * heroBmp.getHeight() / heroBmp.getWidth()), true);
                blurBmp = Bitmap.createScaledBitmap(s2, 192, Math.max(1, 192 * heroBmp.getHeight() / heroBmp.getWidth()), true);
            } catch (Throwable t) { blurBmp = null; }
            blurSrc = heroBmp;
        }
        return blurBmp;
    }

    boolean drawSidebar(Canvas c, long now) {
        boolean open = v.inTabs && v.ov == null;
        if (open != wasSide) { wasSide = open; sideAt = now; }
        float t = Q.still() ? 1f : ease((now - sideAt) / 260f);
        float k = open ? t : 1 - t;
        if (k <= 0.001f) return false;
        boolean anim = t < 1;
        final float H = RetroView.H;
        bp.setShader(null); bp.setColor(((int) (0xA8 * k) << 24)); c.drawRect(0, 0, RetroView.W, H, bp);   // dim the screen behind (2.1: 0x70 -> 0xA8, the hero text no longer competes with the menu)
        float w = 470, x = 36 - (w + 70) * (1 - k), y = 36, h = H - 72, R = 44;
        dst.set(x, y, x + w, y + h);
        for (int i = 3; i >= 1; i--) { RectF sh = new RectF(dst); sh.inset(-i * 3, -i * 3); sh.offset(0, 10 + i * 4); bp.setColor(0x18000000); c.drawRoundRect(sh, R + i * 3, R + i * 3, bp); }

        // the glass: blurred backdrop, a deep-blue tint, a faint light from the top, a thin rim
        c.save();
        clip.reset(); clip.addRoundRect(new RectF(dst), R, R, Path.Direction.CW); c.clipPath(clip);
        Bitmap bl = blur();
        if (bl != null) { bp.setAlpha(255); fill(c, bl, 0, 0, RetroView.W, H); }
        bp.setColor(0xFF000000);
        bp.setShader(new LinearGradient(0, y, 0, y + h, 0xB8203450, 0xD00D1626, Shader.TileMode.CLAMP)); c.drawRect(dst, bp);
        bp.setShader(new LinearGradient(0, y, 0, y + 260, 0x1CFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)); c.drawRect(dst, bp);
        bp.setShader(null);
        c.restore();
        bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(1.5f); bp.setColor(0x3DFFFFFF); c.drawRoundRect(dst, R, R, bp); bp.setStyle(Paint.Style.FILL);

        int LIGHT = 0xFFF2F0EC, DARK = 0xFF161A24;
        // header: profile (avatar, name, clock) and a search button
        String name = Store.profileName();
        float ax = x + 66, ay = y + 74;
        boolean fp = open && fk == 0, fsr = open && fk == 1;
        if (fp) { dst.set(x + 18, ay - 46, x + w - 100, ay + 46); bp.setColor(LIGHT); c.drawRoundRect(dst, 46, 46, bp); }
        bp.setColor(0xFF3B6AA8); c.drawCircle(ax, ay, 32, bp);
        v.text(c, name.isEmpty() ? "R" : name.substring(0, 1).toUpperCase(Locale.ROOT), ax, ay + 12, bold, 32, 0xFFFFFFFF, Paint.Align.CENTER);
        v.tp.setTypeface(bold); v.tp.setTextSize(30);
        v.text(c, v.ell(name.isEmpty() ? "Profil" : name, 230), ax + 50, ay - 4, bold, 30, fp ? DARK : 0xFFFFFFFF, Paint.Align.LEFT);
        v.text(c, v.clockF.format(new Date()), ax + 50, ay + 28, med, 22, fp ? 0xAA161A24 : 0x99FFFFFF, Paint.Align.LEFT);
        float sx = x + w - 58;
        bp.setColor(fsr ? LIGHT : 0x24FFFFFF); c.drawCircle(sx, ay, fsr ? 34 : 31, bp);
        icon(c, "search", sx + 2, ay + 2, 0.95f, fsr ? DARK : 0xFFFFFFFF);

        // four categories; the open one shows its entries
        List<Cat> cs = cats();
        int oc = Math.min(openCat(cs), cs.size() - 1);
        if (oc != expC) { prevC = expC; expC = oc; expAt = now; }
        float et = Q.still() ? 1f : ease((now - expAt) / 220f); if (et < 1) anim = true;
        float ey = y + 152;
        for (int i = 0; i < cs.size(); i++) {
            Cat cat = cs.get(i);
            boolean fcFocus = open && fk == 2 && fc == i;
            boolean isOpen = i == oc;
            float cy = ey + CAT_H / 2;
            if (fcFocus) {
                dst.set(x + 18, ey + 4, x + w - 18, ey + CAT_H - 4);
                bp.setColor(0x30000000); RectF s2 = new RectF(dst); s2.offset(0, 6); c.drawRoundRect(s2, 33, 33, bp);
                bp.setColor(LIGHT); c.drawRoundRect(dst, 33, 33, bp);
            }
            int fg = fcFocus ? DARK : isOpen ? 0xFFFFFFFF : 0xC8FFFFFF;
            icon(c, cat.icon, x + 64, cy, 0.95f, fg);
            v.text(c, cat.label, x + 104, cy + 11, isOpen || fcFocus ? bold : med, 31, fg, Paint.Align.LEFT);
            if (!isOpen && !fcFocus) chevronDown(c, x + w - 52, cy, 0x66FFFFFF);
            ey += CAT_H;
            float g = i == expC ? et : i == prevC ? 1 - et : 0;           // how far this group is unfolded
            if (g <= 0.001f) continue;
            float bh = (cat.subs.size() * SUB_H + 10) * g;
            c.save(); c.clipRect(x, ey, x + w, ey + bh);
            float sy = ey + 2;
            for (int j = 0; j < cat.subs.size(); j++) {
                Entry en = cat.subs.get(j);
                boolean sf = open && fk == 3 && fc == i && fs == j;
                boolean active = (cat.label + "/" + en.label).equals(cur) && (en.tab < 0 || en.tab == v.tab);
                if (sf) {
                    dst.set(x + 70, sy + 3, x + w - 22, sy + SUB_H - 3);
                    bp.setColor(LIGHT); c.drawRoundRect(dst, 23, 23, bp);
                }
                if (active && !sf) { bp.setColor(0xFFFFFFFF); c.drawCircle(x + 82, sy + SUB_H / 2, 4.5f, bp); }
                int a = (int) (255 * g);
                int col = sf ? DARK : active ? (a << 24) | 0xFFFFFF : (a * 0xB8 / 255) << 24 | 0xFFFFFF;
                v.text(c, en.label, x + 100, sy + SUB_H / 2 + 9, sf || active ? med : reg, 26, col, Paint.Align.LEFT);
                sy += SUB_H;
            }
            c.restore();
            ey += bh;
        }
        return anim;
    }

    void chevronDown(Canvas c, float cx, float cy, int color) {
        bp.setColor(color); bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(3f); bp.setStrokeCap(Paint.Cap.ROUND); bp.setStrokeJoin(Paint.Join.ROUND);
        path.reset(); path.moveTo(cx - 7, cy - 3); path.lineTo(cx, cy + 4); path.lineTo(cx + 7, cy - 3); c.drawPath(path, bp);
        bp.setStyle(Paint.Style.FILL); bp.setStrokeCap(Paint.Cap.BUTT);
    }

    /** Simple line icons drawn with the canvas (no image files, sharp at any resolution). */
    void icon(Canvas c, String id, float cx, float cy, float s, int color) {
        bp.setColor(color); bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(3.2f * s); bp.setStrokeCap(Paint.Cap.ROUND); bp.setStrokeJoin(Paint.Join.ROUND);
        float u = 11 * s;
        path.reset();
        switch (id) {
            case "discover":                                                  // compass
                c.drawCircle(cx, cy, u, bp); bp.setStyle(Paint.Style.FILL);
                path.moveTo(cx + u * 0.5f, cy - u * 0.5f); path.lineTo(cx + u * 0.12f, cy + u * 0.12f); path.lineTo(cx - u * 0.5f, cy + u * 0.5f); path.lineTo(cx - u * 0.12f, cy - u * 0.12f); path.close(); c.drawPath(path, bp); break;
            case "watch":                                                     // screen with a play mark
                dst.set(cx - u, cy - u * 0.72f, cx + u, cy + u * 0.62f); c.drawRoundRect(dst, 5, 5, bp); c.drawLine(cx - u * 0.4f, cy + u, cx + u * 0.4f, cy + u, bp);
                bp.setStyle(Paint.Style.FILL); triangle(c, cx + u * 0.08f, cy - u * 0.05f, u * 0.32f, color); break;
            case "library":                                                   // three standing books
                c.drawLine(cx - u * 0.75f, cy - u, cx - u * 0.75f, cy + u, bp); c.drawLine(cx - u * 0.2f, cy - u, cx - u * 0.2f, cy + u, bp);
                c.drawLine(cx + u * 0.25f, cy - u * 0.85f, cx + u * 0.85f, cy + u, bp); c.drawLine(cx - u, cy + u, cx + u, cy + u, bp); break;
            case "me":                                                        // person
                c.drawCircle(cx, cy - u * 0.42f, u * 0.45f, bp); dst.set(cx - u * 0.9f, cy + u * 0.15f, cx + u * 0.9f, cy + u * 1.9f); c.drawArc(dst, 200, 140, false, bp); break;
            case "search": c.drawCircle(cx - u * 0.25f, cy - u * 0.25f, u * 0.75f, bp); c.drawLine(cx + u * 0.3f, cy + u * 0.3f, cx + u, cy + u, bp); break;
            case "home": path.moveTo(cx - u, cy); path.lineTo(cx, cy - u); path.lineTo(cx + u, cy); path.moveTo(cx - u * 0.7f, cy - u * 0.2f); path.lineTo(cx - u * 0.7f, cy + u); path.lineTo(cx + u * 0.7f, cy + u); path.lineTo(cx + u * 0.7f, cy - u * 0.2f); c.drawPath(path, bp); break;
            case "tv": dst.set(cx - u, cy - u * 0.75f, cx + u, cy + u * 0.55f); c.drawRoundRect(dst, 4, 4, bp); c.drawLine(cx - u * 0.45f, cy + u, cx + u * 0.45f, cy + u, bp); break;
            case "inf": bp.setStyle(Paint.Style.FILL); v.text(c, "∞", cx, cy + u * 0.75f, bold, 34 * s, color, Paint.Align.CENTER); break;
            case "film": dst.set(cx - u, cy - u * 0.7f, cx + u, cy + u * 0.7f); c.drawRoundRect(dst, 3, 3, bp); bp.setStyle(Paint.Style.FILL); triangle(c, cx + u * 0.1f, cy, u * 0.4f, color); break;
            case "series": dst.set(cx - u * 0.6f, cy - u * 0.4f, cx + u, cy + u * 0.8f); c.drawRoundRect(dst, 3, 3, bp); c.drawLine(cx - u, cy + u * 0.4f, cx - u, cy - u * 0.8f, bp); c.drawLine(cx - u, cy - u * 0.8f, cx + u * 0.6f, cy - u * 0.8f, bp); break;
            case "yt": dst.set(cx - u, cy - u * 0.7f, cx + u, cy + u * 0.7f); c.drawRoundRect(dst, u * 0.35f, u * 0.35f, bp); bp.setStyle(Paint.Style.FILL); triangle(c, cx + u * 0.05f, cy, u * 0.35f, color); break;
            case "vhs": dst.set(cx - u, cy - u * 0.65f, cx + u, cy + u * 0.65f); c.drawRoundRect(dst, 3, 3, bp); c.drawCircle(cx - u * 0.45f, cy, u * 0.25f, bp); c.drawCircle(cx + u * 0.45f, cy, u * 0.25f, bp); break;
            case "lib": dst.set(cx - u * 0.8f, cy - u, cx + u * 0.8f, cy + u); c.drawRoundRect(dst, 3, 3, bp); c.drawLine(cx - u * 0.35f, cy - u, cx - u * 0.35f, cy + u, bp); break;
            case "kids": c.drawCircle(cx, cy, u, bp); bp.setStyle(Paint.Style.FILL); c.drawCircle(cx - u * 0.35f, cy - u * 0.2f, 2.2f * s, bp); c.drawCircle(cx + u * 0.35f, cy - u * 0.2f, 2.2f * s, bp); bp.setStyle(Paint.Style.STROKE); dst.set(cx - u * 0.45f, cy - u * 0.1f, cx + u * 0.45f, cy + u * 0.55f); c.drawArc(dst, 20, 140, false, bp); break;
            case "music": bp.setStyle(Paint.Style.FILL); v.text(c, "♪", cx, cy + u * 0.7f, bold, 32 * s, color, Paint.Align.CENTER); break;
            case "doc": dst.set(cx - u * 0.75f, cy - u, cx + u * 0.75f, cy + u); c.drawRoundRect(dst, 3, 3, bp); c.drawLine(cx - u * 0.35f, cy - u * 0.3f, cx + u * 0.35f, cy - u * 0.3f, bp); c.drawLine(cx - u * 0.35f, cy + u * 0.2f, cx + u * 0.35f, cy + u * 0.2f, bp); break;
            case "arch": dst.set(cx - u, cy - u * 0.4f, cx + u, cy + u); c.drawRoundRect(dst, 3, 3, bp); c.drawLine(cx - u, cy - u * 0.4f, cx - u * 0.7f, cy - u, bp); c.drawLine(cx - u * 0.7f, cy - u, cx + u * 0.7f, cy - u, bp); c.drawLine(cx + u * 0.7f, cy - u, cx + u, cy - u * 0.4f, bp); break;
            case "brain": path.moveTo(cx, cy - u); path.lineTo(cx + u, cy); path.lineTo(cx, cy + u); path.lineTo(cx - u, cy); path.close(); c.drawPath(path, bp); c.drawCircle(cx, cy, u * 0.25f, bp); break;
            case "set":
                c.drawCircle(cx, cy, u * 0.55f, bp);
                for (int i = 0; i < 8; i++) { double a = Math.PI * i / 4; c.drawLine(cx + (float) Math.cos(a) * u * 0.75f, cy + (float) Math.sin(a) * u * 0.75f, cx + (float) Math.cos(a) * u, cy + (float) Math.sin(a) * u, bp); }
                break;
            default: break;
        }
        bp.setStyle(Paint.Style.FILL); bp.setStrokeCap(Paint.Cap.BUTT);
    }
}
