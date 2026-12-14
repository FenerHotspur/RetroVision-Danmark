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

    // ---------------------------------------------------------------- sidebar entries
    static final class Entry {
        final String label, icon, action; final int tab; final boolean small;
        Entry(String l, String i, int t, String a, boolean s) { label = l; icon = i; tab = t; action = a; small = s; }
    }

    List<Entry> entries() {
        List<Entry> e = new ArrayList<>();
        e.add(new Entry("Søg", "search", -1, "search_all", false));
        add(e, "Hjem", "home", RetroView.T_NOW, false);
        add(e, "RetroVision TV", "tv", RetroView.T_LIVE, false);
        if (v.isVisible(RetroView.T_LIVE)) e.add(new Entry("Endeløs TV", "inf", -1, "endless", false));
        add(e, "Film", "film", RetroView.T_FILM, false);
        add(e, "Serier", "series", RetroView.T_SERIES, false);
        add(e, "YouTube", "yt", RetroView.T_DKYT, false);
        add(e, "VHS-butik", "vhs", RetroView.T_VHS, false);
        add(e, "Bibliotek", "lib", RetroView.T_FAV, false);
        add(e, "Børn", "kids", RetroView.T_KIDS, true);
        add(e, "Musik", "music", RetroView.T_MUSIC, true);
        add(e, "Dokumentar", "doc", RetroView.T_DOC, true);
        add(e, "Arkiv", "arch", RetroView.T_ARCH, true);
        if (v.isVisible(RetroView.T_SET)) e.add(new Entry("AI-hjernen", "brain", -1, "brain_open", true));
        add(e, "Indstillinger", "set", RetroView.T_SET, true);
        return e;
    }

    void add(List<Entry> e, String l, String icon, int tab, boolean small) { if (v.isVisible(tab)) e.add(new Entry(l, icon, tab, null, small)); }

    void openSide() {
        v.inTabs = true; sideAt = SystemClock.uptimeMillis();
        List<Entry> e = entries();
        for (int i = 0; i < e.size(); i++) if (e.get(i).tab == v.tab) sideSel = i;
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

    Item heroItem() {
        if (heroFocus) { List<Item> f = featured(); if (!f.isEmpty()) return f.get(featIdx % f.size()); }
        return v.focused();
    }

    // ---------------------------------------------------------------- keys
    boolean key(int code) {
        List<RetroView.Row> l = v.rows[v.tab];
        if (v.inTabs) {
            List<Entry> e = entries();
            sideSel = Math.max(0, Math.min(e.size() - 1, sideSel));
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_UP: sideSel = Math.max(0, sideSel - 1); break;
                case KeyEvent.KEYCODE_DPAD_DOWN: sideSel = Math.min(e.size() - 1, sideSel + 1); break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: {
                    Entry x = e.get(sideSel);
                    v.inTabs = false; sideAt = SystemClock.uptimeMillis();
                    if (x.tab >= 0) { if (x.tab != v.tab) v.setTab(x.tab); else onTab(); }
                    else v.host.onActivate(Item.action(x.action, x.label, "", ""));
                    break;
                }
                case KeyEvent.KEYCODE_DPAD_LEFT: break;
                case KeyEvent.KEYCODE_BACK:
                    if (v.tab != v.vis[0]) { v.setTab(v.vis[0]); openSide(); } else v.host.onExit();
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
                    else if (heroBtn == 1) v.host.onButton(Store.isFav(it) ? "FJERN FAVORIT" : it.vhs ? "♥ ØNSKELISTE" : "♥ FAVORIT", it);
                    else v.host.onDetails(it);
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
        float ex = ease((now - expandAt) / 280f); if (ex < 1) anim = true;
        float e = expanded ? ex : 1 - ex;                                  // 0 = hero, 1 = rows fill the screen

        if (heroFocus && !v.inTabs && now - v.lastInput > 9000 && now - featAt > 9000) { featIdx++; featAt = now; }   // gentle carousel
        Item it = heroItem();
        anim |= drawBackdrop(c, it, now, W, H);

        // readable text: dark from the left and from the bottom
        bp.setShader(new LinearGradient(0, 0, W * 0.66f, 0, 0xE6050608, 0x00050608, Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, bp);
        bp.setShader(new LinearGradient(0, H * 0.5f, 0, H, 0x00050608, 0xF2050608, Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, bp);
        bp.setShader(null);
        if (e > 0) { bp.setColor(((int) (0xC0 * e) << 24) | 0x050608); c.drawRect(0, 0, W, H, bp); }

        if (e < 1) drawInfo(c, it, 1 - e, now);

        // rows: peeking under the hero, or filling the screen when browsing further down
        v.rowsClipTop = (int) (700 - 560 * e);
        v.rowsClipBot = (int) H;
        v.rowsY0 = 722 - 360 * e;
        anim |= v.drawRows(c, now);

        anim |= drawSidebar(c, now);
        if (heroFocus) v.postInvalidateDelayed(1000);
        return anim;
    }

    boolean drawBackdrop(Canvas c, Item it, long now, float W, float H) {
        String url = it == null ? "" : !it.art.isEmpty() ? it.art : it.img;
        Bitmap b = url.isEmpty() ? null : Img.get(url, v);
        if (!url.isEmpty() && !url.equals(heroUrl) && b != null) { prevBmp = heroBmp; heroBmp = b; heroUrl = url; heroAt = now; }
        c.drawColor(0xFF050608);
        float a = Math.min(1f, (now - heroAt) / 450f);
        if (prevBmp != null && a < 1) cover(c, prevBmp, 255, W, H);
        if (heroBmp != null) cover(c, heroBmp, (int) (255 * a), W, H);
        else if (v.bg != null) c.drawBitmap(v.bg, null, new RectF(0, 0, W, H), null);
        if (v.crt) c.drawRect(0, 0, W, H, v.scan);                        // the VHS/CRT lines, if switched on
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
        float ty = 470 - (tl.size() - 1) * size * 0.95f;
        for (String s : tl) { shadowText(c, s, x, ty, bold, size, A); ty += size * 0.95f; }

        // meta line: source badge · kind · genre · year, rating
        float my = 530;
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
        String d = it.desc.isEmpty() || "action".equals(it.kind) ? it.sub : it.desc;
        v.tp.setTypeface(med); v.tp.setTextSize(31);
        float dy = 586;
        for (String s : v.wrap(d.replace('\n', ' '), 860, 2)) { v.text(c, s, x, dy, med, 31, (A * 0xE6 / 255) << 24 | 0xFFFFFF, Paint.Align.LEFT); dy += 42; }

        // buttons: play pill, favourite, info, next
        boolean on = heroFocus && !v.inTabs;
        float by = 670, bx = x;
        String play = playLabel(it);
        v.tp.setTypeface(med); v.tp.setTextSize(32);
        float pw = v.tp.measureText(play) + 120;
        float s0 = on && heroBtn == 0 ? 1.06f : 1f;
        dst.set(bx, by - 36, bx + pw, by + 36); scale(dst, s0);
        bp.setColor(on && heroBtn == 0 ? 0x66000000 : 0x33000000); RectF sh = new RectF(dst); sh.offset(0, 8); c.drawRoundRect(sh, 36, 36, bp);
        bp.setColor((A << 24) | (on && heroBtn == 0 ? 0xFFFFFF : 0xEDEDED)); c.drawRoundRect(dst, 36 * s0, 36 * s0, bp);
        triangle(c, dst.left + 50, dst.centerY(), 17, (A << 24) | 0x111316);
        v.text(c, play, dst.left + 82, dst.centerY() + 11, med, 32, (A << 24) | 0x111316, Paint.Align.LEFT);
        bx = dst.right + 30;
        String[] icons = {Store.isFav(it) ? "✓" : "+", "i", "›"};
        for (int i = 0; i < 3; i++) {
            boolean f = on && heroBtn == i + 1;
            float cx = bx + 36, cy = by, r = f ? 40 : 36;
            bp.setColor(f ? (A << 24) | 0xFFFFFF : (A * 0x99 / 255) << 24 | 0x2A2D33); c.drawCircle(cx, cy, r, bp);
            if (!f) { bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(2); bp.setColor((A * 0x55 / 255) << 24 | 0xFFFFFF); c.drawCircle(cx, cy, r, bp); bp.setStyle(Paint.Style.FILL); }
            if (i == 1) {                                                    // info: ring with an i
                bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(3); bp.setColor(f ? 0xFF111316 : (A << 24) | 0xFFFFFF); c.drawCircle(cx, cy, 17, bp); bp.setStyle(Paint.Style.FILL);
                v.text(c, "i", cx, cy + 9, bold, 24, f ? 0xFF111316 : (A << 24) | 0xFFFFFF, Paint.Align.CENTER);
            } else v.text(c, icons[i], cx, cy + (i == 2 ? 14 : 12), bold, i == 2 ? 46 : 36, f ? 0xFF111316 : (A << 24) | 0xFFFFFF, Paint.Align.CENTER);
            bx += 96;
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
        v.tp.setShadowLayer(18, 0, 4, (A * 0x99 / 255) << 24);
        v.text(c, s, x, y, tf, size, (A << 24) | 0xFFFFFF, Paint.Align.LEFT);
        v.tp.clearShadowLayer();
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
            case "live": case "rvch": case "pxch": case "inf": case "ytch": m.add("Kanal " + (it.num > 0 ? it.num : "")); break;
            case "action": return "RetroVision";
            default: break;
        }
        if (!it.genre.isEmpty() && !"yt".equals(it.kind) && !"ytc".equals(it.kind)) m.add(it.genre.split(",")[0].trim());
        if (!it.sub.isEmpty()) for (String s : it.sub.split(" · ")) if (m.size() < 4 && !m.contains(s) && s.length() < 34) m.add(s);
        return String.join(" · ", m);
    }

    String tabName() {
        for (Entry e : entries()) if (e.tab == v.tab) return e.label;
        return "RetroVision";
    }

    // ---------------------------------------------------------------- the glass sidebar
    boolean drawSidebar(Canvas c, long now) {
        boolean open = v.inTabs && v.ov == null;
        if (open != wasSide) { wasSide = open; sideAt = now; }
        float t = ease((now - sideAt) / 240f);
        float k = open ? t : 1 - t;
        if (k <= 0.001f) return false;
        final float H = RetroView.H;
        bp.setShader(null); bp.setColor(((int) (0x88 * k) << 24)); c.drawRect(0, 0, RetroView.W, H, bp);   // dim the screen behind
        float w = 460, x = 40 - (w + 60) * (1 - k), y = 30, h = H - 60;
        dst.set(x, y, x + w, y + h);
        bp.setColor(0x55000000); RectF shd = new RectF(dst); shd.offset(0, 14); c.drawRoundRect(shd, 46, 46, bp);
        bp.setColor(0xFF000000);                                          // opaque paint: the gradient alone decides the glass alpha
        bp.setShader(new LinearGradient(0, y, 0, y + h, 0xF22E4A6E, 0xF21C2F4B, Shader.TileMode.CLAMP)); c.drawRoundRect(dst, 46, 46, bp);   // deep blue glass
        bp.setShader(new LinearGradient(x, y, x + w * 0.8f, y + h * 0.35f, 0x22FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)); c.drawRoundRect(dst, 46, 46, bp);   // soft highlight
        bp.setShader(null);
        bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(2); bp.setColor(0x40FFFFFF); c.drawRoundRect(dst, 46, 46, bp); bp.setStyle(Paint.Style.FILL);

        // profile, clock
        String name = Store.profileName();
        float ax = x + 62, ay = y + 70;
        bp.setShader(new LinearGradient(ax - 34, ay - 34, ax + 34, ay + 34, 0xFF5E8FD0, 0xFF2E5C97, Shader.TileMode.CLAMP)); c.drawCircle(ax, ay, 34, bp); bp.setShader(null);
        v.text(c, name.isEmpty() ? "R" : name.substring(0, 1).toUpperCase(Locale.ROOT), ax, ay + 13, bold, 36, 0xFFFFFFFF, Paint.Align.CENTER);
        v.tp.setTypeface(bold); v.tp.setTextSize(34);
        v.text(c, v.ell(name, 210), ax + 52, ay + 12, bold, 34, 0xFFFFFFFF, Paint.Align.LEFT);
        v.text(c, v.clockF.format(new Date()), x + w - 34, ay + 12, med, 32, 0xFFFFFFFF, Paint.Align.RIGHT);

        // entries
        List<Entry> e = entries();
        float ey = y + 140;
        for (int i = 0; i < e.size(); i++) {
            Entry en = e.get(i);
            if (en.small && i > 0 && !e.get(i - 1).small) { bp.setColor(0x26FFFFFF); c.drawRect(x + 40, ey + 2, x + w - 40, ey + 4, bp); ey += 14; }
            float rh = en.small ? 48 : 64;
            boolean sel = i == sideSel && open;
            boolean cur = en.tab == v.tab && en.tab >= 0;
            if (sel) {
                dst.set(x + 16, ey, x + w - 16, ey + rh - 8);
                bp.setColor(0x33000000); RectF s2 = new RectF(dst); s2.offset(0, 6); c.drawRoundRect(s2, 22, 22, bp);
                bp.setColor(0xFFF1EEE8); c.drawRoundRect(dst, 22, 22, bp);
            }
            float cy = ey + (rh - 8) / 2, ix = x + 66;
            int fg = sel ? 0xFF2B2F3A : 0xFFFFFFFF;
            bp.setColor(sel ? 0x1A000000 : 0x26FFFFFF); c.drawCircle(ix, cy, en.small ? 18 : 24, bp);
            icon(c, en.icon, ix, cy, en.small ? 0.7f : 0.9f, fg);
            v.text(c, en.label, ix + (en.small ? 38 : 46), cy + (en.small ? 9 : 11), sel ? med : bold, en.small ? 25 : 31, fg, Paint.Align.LEFT);
            if (cur && !sel) { bp.setColor(0xFFFFFFFF); c.drawCircle(x + w - 46, cy, 5, bp); }
            ey += rh;
        }
        return t < 1;
    }

    /** Simple line icons drawn with the canvas (no image files, sharp at any resolution). */
    void icon(Canvas c, String id, float cx, float cy, float s, int color) {
        bp.setColor(color); bp.setStyle(Paint.Style.STROKE); bp.setStrokeWidth(3.2f * s); bp.setStrokeCap(Paint.Cap.ROUND); bp.setStrokeJoin(Paint.Join.ROUND);
        float u = 11 * s;
        path.reset();
        switch (id) {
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
