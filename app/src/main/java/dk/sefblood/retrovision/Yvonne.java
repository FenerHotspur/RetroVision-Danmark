package dk.sefblood.retrovision;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 2.3 "Yvonnes Video · Vesterbro": the VHS boutique as its own room. A header with the shop's tabs, the focused
 * tape as a 3D cassette box with its title and buttons, and below it wooden shelves of cassettes.
 * Every button and every cassette works with the remote:
 *  - tabs: Hjem (back to RetroVision) · Min samling · Film · Serier · YouTube · Nyt på hylden
 *  - ▶ Afspil (plays like everywhere else), + Gem på kassette (the favourites list), ● REC (the "Optaget til senere"
 *    shelf — a bookmark: nothing is recorded or copied, the toast says so).
 * Shelves come from the rows the app already loads (Plex, catalog, archive, YouTube); nothing new is fetched.
 * Drawn on the same canvas as the rest of the app; the static room (wall, glow, shelf boards) is made once.
 */
final class Yvonne {
    /** The shop's own line (Vesterbro description), shown when a title has no description of its own. */
    static final String VESTERBRO = "Videobutikken på Vesterbrogade — lej, gem og se, som en fredag aften i 1989.";
    static final String[] TABS = {"Hjem", "Min kassettesamling", "Film", "Serier", "YouTube", "Senest tilføjet"};
    static final int ACC = 0xFF3FC6DC, REC = 0xFFE8261A, INK = 0xFFF3ECDD, SUB = 0xFFAFB8C2;
    static final float W = 1920, H = 1080, CW = 88, CH = 137, GAP = 28, SHELF0 = 675, SHELF_H = 182, STACK = 152;

    final RetroView v;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD), med = Typeface.create("sans-serif-medium", Typeface.NORMAL),
            cond = Typeface.create("sans-serif-condensed", Typeface.BOLD), reg = Typeface.create("sans-serif", Typeface.NORMAL);
    final RectF r = new RectF();
    final Matrix mx = new Matrix();
    boolean open;
    int tab = 1, zone = 2, btn = 0, shelf = 0;          // zone 0 tabs · 1 buttons · 2 shelves
    final List<String> titles = new ArrayList<>();
    final List<List<Item>> shelves = new ArrayList<>();
    final List<Integer> col = new ArrayList<>();
    final List<Float> sx = new ArrayList<>();
    Item hero;
    Bitmap room;

    Yvonne(RetroView v) { this.v = v; }

    void show() {
        open = true; zone = 2; shelf = 0; btn = 0;
        if (v.getContext() instanceof MainActivity) {
            MainActivity a = (MainActivity) v.getContext();
            for (int t : new int[]{RetroView.T_VHS, RetroView.T_FILM, RetroView.T_SERIES, RetroView.T_DKYT}) a.ensureLoaded(t);
        }
        fill();
        v.invalidate();
    }

    void close() { open = false; room = null; v.invalidate(); }

    /** Builds the shelves of the current tab from rows the app already has. */
    void fill() {
        titles.clear(); shelves.clear(); col.clear(); sx.clear();
        switch (tab) {
            case 1:
                add("Mine favoritter", Store.favs());
                add("Optaget til senere", Store.recs());
                add("Mine lejede bånd", Store.rentals());
                if (shelves.isEmpty()) fromTab(RetroView.T_VHS, 2);
                break;
            case 2: fromTab(RetroView.T_FILM, 6); break;
            case 3: fromTab(RetroView.T_SERIES, 6); break;
            case 4: fromTab(RetroView.T_DKYT, 6); break;
            default: fromTab(RetroView.T_VHS, 8); break;
        }
        if (shelves.isEmpty()) { titles.add("Hylden fyldes op…"); shelves.add(new ArrayList<>()); col.add(0); sx.add(0f); }
        shelf = Math.min(shelf, shelves.size() - 1);
        pickHero();
    }

    void add(String t, List<Item> items) {
        List<Item> l = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Item it : items) {
            if (it == null || "action".equals(it.kind) || "msg".equals(it.kind)) continue;
            if (!seen.add(it.key())) continue;
            l.add(it);
            if (l.size() >= 60) break;
        }
        if (l.isEmpty()) return;
        titles.add(t); shelves.add(l); col.add(0); sx.add(0f);
    }

    void fromTab(int t, int max) {
        List<RetroView.Row> rows = v.rows[t];
        if (rows == null) return;
        for (RetroView.Row row : rows) { if (shelves.size() >= max) break; add(row.title, row.items); }
    }

    void pickHero() {
        if (shelf < shelves.size() && !shelves.get(shelf).isEmpty()) {
            List<Item> l = shelves.get(shelf);
            hero = l.get(Math.min(col.get(shelf), l.size() - 1));
            v.host.onFocusChange(hero);
        }
    }

    // ------------------------------------------------------------------ keys
    boolean key(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_ESCAPE:
                if (zone != 0) { zone = 0; break; }
                close(); return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (zone == 2 && shelf > 0) { shelf--; pickHero(); }
                else if (zone == 2) zone = 1;
                else if (zone == 1) zone = 0;
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (zone == 0) zone = 1;
                else if (zone == 1) zone = 2;
                else if (shelf < shelves.size() - 1) { shelf++; pickHero(); }
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (zone == 0 && tab > 0) tab--;
                else if (zone == 1 && btn > 0) btn--;
                else if (zone == 2 && col.get(shelf) > 0) { col.set(shelf, col.get(shelf) - 1); pickHero(); }
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (zone == 0 && tab < TABS.length - 1) tab++;
                else if (zone == 1 && btn < 2) btn++;
                else if (zone == 2 && col.get(shelf) < shelves.get(shelf).size() - 1) { col.set(shelf, col.get(shelf) + 1); pickHero(); }
                break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                ok(); break;
            case KeyEvent.KEYCODE_MEDIA_PLAY: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (hero != null) v.host.onActivate(hero); break;
            default: return false;
        }
        v.invalidate();
        return true;
    }

    void ok() {
        if (zone == 0) {
            if (tab == 0) { close(); return; }
            shelf = 0; fill(); zone = 2; return;
        }
        if (hero == null) return;
        if (zone == 2) { v.host.onActivate(hero); return; }
        if (btn == 0) v.host.onActivate(hero);
        else if (btn == 1) { boolean on = Store.toggleFav(hero); v.toast(on ? "Gemt på kassette · Mine favoritter" : "Fjernet fra Mine favoritter"); if (tab == 1) fill(); }
        else { boolean on = Store.toggleRec(hero); v.toast(on ? "REC · lagt på 'Optaget til senere' (et bogmærke — intet optages)" : "Fjernet fra 'Optaget til senere'"); if (tab == 1) fill(); }
    }

    // ------------------------------------------------------------------ drawing
    // ------------------------------------------------------------------ drawing (layout measured 1:1 from the owner's
    // reference picture, 2576 px wide → 1920 design units: header 108, hero 160–600, shelves from 675)
    void draw(Canvas c) {
        if (room == null) room = buildRoom();
        c.drawBitmap(room, null, new RectF(0, 0, W, H), null);
        header(c);
        heroArea(c);
        shelvesArea(c);
    }

    /** Wall, the teal light behind the box, header bar and three shelf boards with the warm strip: drawn once. */
    Bitmap buildRoom() {
        Bitmap b = Bitmap.createBitmap((int) W, (int) H, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setShader(new LinearGradient(0, 0, W, H, 0xFF12293A, 0xFF0B1A25, Shader.TileMode.CLAMP)); k.drawRect(0, 0, W, H, q);
        q.setShader(new RadialGradient(560, 400, 700, 0x8022607E, 0x0022607E, Shader.TileMode.CLAMP)); k.drawRect(0, 0, W, H, q);
        q.setShader(new LinearGradient(0, 0, 0, 108, 0xFF15232F, 0xFF121F2A, Shader.TileMode.CLAMP)); k.drawRect(0, 0, W, 108, q);
        q.setShader(null); q.setColor(0xFF2A3A47); k.drawRect(0, 108, W, 110, q);
        for (int i = 0; i < 3; i++) {
            float y = SHELF0 + i * SHELF_H + CH;                                       // board top = cassette bottoms
            q.setShader(new LinearGradient(0, y, 0, y + 20, 0xFF6E4A30, 0xFF3A2416, Shader.TileMode.CLAMP)); k.drawRect(36, y, W - 30, y + 20, q);
            q.setShader(null); q.setColor(0x55FFD9A8); k.drawRect(36, y, W - 30, y + 1.5f, q);
            q.setShader(new LinearGradient(0, y + 20, 0, y + 30, 0xCCE2A35A, 0x00E2A35A, Shader.TileMode.CLAMP)); k.drawRect(96, y + 20, W - 96, y + 30, q);   // warm strip light
            q.setShader(new LinearGradient(0, y + 20, 0, y + 70, 0x33E2A35A, 0x00E2A35A, Shader.TileMode.CLAMP)); k.drawRect(96, y + 20, W - 96, y + 70, q);
        }
        q.setShader(null);
        return b;
    }

    void text(Canvas c, String s, float x, float y, Typeface tf, float size, int color, Paint.Align a, float spacing) {
        p.setShader(null); p.setTypeface(tf); p.setTextSize(size); p.setColor(color); p.setTextAlign(a); p.setLetterSpacing(spacing);
        c.drawText(s, x, y, p); p.setLetterSpacing(0);
    }

    String fit(String s, float w, float size, Typeface tf) {
        p.setTypeface(tf); p.setTextSize(size);
        if (p.measureText(s) <= w) return s;
        while (s.length() > 1 && p.measureText(s + "…") > w) s = s.substring(0, s.length() - 1);
        return s.trim() + "…";
    }

    void header(Canvas c) {
        text(c, "RETROVISION", 80, 58, bold, 38, 0xFFFFFFFF, Paint.Align.LEFT, 0);
        p.setTextSize(38); p.setTypeface(bold); float lw = p.measureText("RETROVISION");
        p.setColor(REC); c.drawCircle(80 + lw + 15, 37, 6.5f, p);
        text(c, "DANMARK  ·  YVONNES VIDEO · VESTERBRO", 80, 79, med, 13.5f, 0xFFB7C1CB, Paint.Align.LEFT, 0.02f);
        float x = 470;
        for (int i = 0; i < TABS.length; i++) {
            boolean sel = i == tab, foc = zone == 0 && sel;
            p.setTypeface(med); p.setTextSize(23); float tw = p.measureText(TABS[i]);
            text(c, TABS[i], x, 63, med, 23, sel ? ACC : 0xFF8F9BA7, Paint.Align.LEFT, 0);
            if (sel) { p.setColor(ACC); r.set(x - 24, 104, x + tw + 24, 108.5f); c.drawRect(r, p); }
            if (foc) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); r.set(x - 16, 34, x + tw + 16, 76); c.drawRoundRect(r, 10, 10, p); p.setStyle(Paint.Style.FILL); }
            x += tw + 48;
        }
        // REC badge (top right): red rounded frame, lamp, REC and a red level bar. Lit = the focused tape is on
        // 'Optaget til senere' (a bookmark — nothing is ever recorded).
        boolean lit = hero != null && Store.isRec(hero);
        r.set(1752, 31, 1839, 79);
        p.setColor(lit ? 0x40E8261A : 0x26E8261A); RectF g = new RectF(r); g.inset(-5, -5); c.drawRoundRect(g, 12, 12, p);
        p.setColor(0xFF1C1416); c.drawRoundRect(r, 8, 8, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(REC); c.drawRoundRect(r, 8, 8, p); p.setStyle(Paint.Style.FILL);
        p.setColor(lit ? 0xFFFF3B2B : REC); c.drawCircle(1773, 49, 7, p);
        text(c, "REC", 1785, 58, bold, 21, 0xFFFF4A3A, Paint.Align.LEFT, 0);
        p.setColor(0xFF3A1A1A); c.drawRoundRect(new RectF(1767, 66, 1826, 70), 2, 2, p);
        p.setColor(REC); c.drawRoundRect(new RectF(1767, 66, lit ? 1826 : 1808, 70), 2, 2, p);
    }

    void heroArea(Canvas c) {
        Item it = hero;
        if (it == null) {
            text(c, "YVONNES VIDEO", 960, 305, bold, 82, 0xFFF4EDE0, Paint.Align.LEFT, 0);
            text(c, VESTERBRO, 960, 395, med, 26, 0xFFE4E8EC, Paint.Align.LEFT, 0);
            return;
        }
        cassetteBox(c, it);
        float x = 960;
        String t = RetroView.tidy(it.title).toUpperCase(RetroView.DA);
        float size = 82;
        p.setTypeface(bold); p.setTextSize(size);
        while (size > 52 && p.measureText(t) > 900) { size -= 3; p.setTextSize(size); }
        text(c, fit(t, 900, size, bold), x, 305, bold, size, 0xFFF4EDE0, Paint.Align.LEFT, -0.01f);
        text(c, fit(meta(it), 900, 26, reg), x, 357, reg, 26, 0xFF9DA9B4, Paint.Align.LEFT, 0);
        String d = RetroView.tidy(it.desc);
        if (d.isEmpty()) d = VESTERBRO;
        text(c, fit(d.replace('\n', ' '), 900, 26, reg), x, 405, reg, 26, 0xFFE6EAEE, Paint.Align.LEFT, 0);
        boolean fav = Store.isFav(it), rec = Store.isRec(it);
        String[] labels = {"Afspil", fav ? "På kassetten" : "Læg på kassette", "REC"};
        float[] w = {137, 0, 97};
        float bx = x, by = 451, bh = 57;
        for (int i = 0; i < 3; i++) {
            boolean f = zone == 1 && btn == i;
            p.setTypeface(med); p.setTextSize(23);
            float bw = i == 1 ? p.measureText(labels[1]) + 96 : w[i];
            r.set(bx, by, bx + bw, by + bh);
            if (f) { p.setColor(0x663FC6DC); RectF g = new RectF(r); g.inset(-5, -5); c.drawRoundRect(g, 13, 13, p); }
            boolean light = i == 0 || f;
            if (light) { p.setColor(0x40000000); RectF s2 = new RectF(r); s2.offset(0, 4); c.drawRoundRect(s2, 9, 9, p); }
            p.setColor(light ? 0xFFF7F1E6 : 0xFF203140); c.drawRoundRect(r, 9, 9, p);
            if (!light) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(0xFF3B4D5D); c.drawRoundRect(r, 9, 9, p); p.setStyle(Paint.Style.FILL); }
            int ink = light ? 0xFF111820 : 0xFFF1F4F7;
            float ix = bx + 36, iy = by + bh / 2;
            if (i == 0) { android.graphics.Path tri = new android.graphics.Path(); tri.moveTo(ix - 8, iy - 11); tri.lineTo(ix + 11, iy); tri.lineTo(ix - 8, iy + 11); tri.close(); p.setColor(ink); c.drawPath(tri, p); }
            else if (i == 1) {
                p.setColor(ink); p.setStrokeWidth(3); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
                if (fav) { c.drawLine(ix - 9, iy, ix - 2, iy + 7, p); c.drawLine(ix - 2, iy + 7, ix + 10, iy - 7, p); }
                else { c.drawLine(ix - 10, iy, ix + 10, iy, p); c.drawLine(ix, iy - 10, ix, iy + 10, p); }
                p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.BUTT);
            } else {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(REC); c.drawCircle(ix, iy, 12, p); p.setStyle(Paint.Style.FILL);
                p.setColor(rec ? 0xFFFF3B2B : REC); c.drawCircle(ix, iy, rec ? 8.5f : 7, p);
            }
            text(c, labels[i], bx + (i == 0 ? 63 : 62), by + 37, med, 23, ink, Paint.Align.LEFT, 0);
            bx = r.right + 21;
        }
    }

    String meta(Item it) {
        List<String> m = new ArrayList<>();
        String sub = RetroView.tidy(it.sub);
        for (String part : sub.split("·")) {
            String q = part.trim();
            java.util.regex.Matcher mm = java.util.regex.Pattern.compile("^(\\d+) min$").matcher(q);
            if (mm.find()) { int mi = Integer.parseInt(mm.group(1)); q = (mi >= 60 ? mi / 60 + "t " : "") + mi % 60 + "m"; }
            if (!q.isEmpty()) m.add(q);
        }
        if (!it.genre.isEmpty() && !sub.contains(it.genre)) m.add(it.genre);
        long mins = it.duration / 60000;
        if (mins > 0 && !sub.contains("min")) m.add(mins / 60 + "t " + mins % 60 + "m");
        if (m.isEmpty()) m.add("yt".equals(it.kind) ? "YouTube" : "plex".equals(it.kind) ? "Plex" : "VHS");
        return String.join("   •   ", m);
    }

    /** The focused title as a standing VHS sleeve: cover in perspective, a spine with the vertical title, soft shadow. */
    /** The focused title as a standing, slightly turned VHS sleeve (front cover in perspective, spine on the left). */
    void cassetteBox(Canvas c, Item it) {
        p.setShader(null);
        p.setColor(0x70000000); r.set(380, 560, 700, 610); c.drawOval(r, p);                       // floor shadow
        float[] front = {410, 176, 624, 179, 660, 590, 420, 579};                                // TL TR BR BL
        float[] spine = {378, 192, 410, 176, 420, 579, 392, 594};
        android.graphics.Path sp = quad(spine);
        p.setShader(new LinearGradient(378, 0, 420, 0, 0xFF1B2733, 0xFF2C3B49, Shader.TileMode.CLAMP)); c.drawPath(sp, p); p.setShader(null);
        c.save();
        float cx = 400, cy = 385;
        c.rotate(90, cx, cy);
        text(c, fit(RetroView.tidy(it.title).toUpperCase(RetroView.DA), 340, 22, cond), cx, cy + 8, cond, 22, 0xFFD5DCE2, Paint.Align.CENTER, 0.03f);
        c.restore();
        Bitmap b = Img.get(art(it), v, 480);
        android.graphics.Path fp = quad(front);
        if (b != null) {
            float[] src = {0, 0, b.getWidth(), 0, b.getWidth(), b.getHeight(), 0, b.getHeight()};
            mx.setPolyToPoly(src, 0, front, 0, 4);
            c.save(); c.clipPath(fp); c.concat(mx); c.drawBitmap(b, 0, 0, p); c.restore();
        } else {
            p.setColor(0xFF243442); c.drawPath(fp, p);
            text(c, fit(RetroView.tidy(it.title), 200, 30, bold), 540, 390, bold, 30, INK, Paint.Align.CENTER, 0);
        }
        p.setShader(new LinearGradient(410, 176, 660, 590, 0x2EFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)); c.drawPath(fp, p); p.setShader(null);   // sleeve sheen
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(0x66D8D0C0); c.drawPath(fp, p);                                           // worn cardboard edge
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF0E151C); r.set(640, 360, 652, 420); c.drawRect(r, p);                                                                   // sleeve opening notch
    }

    android.graphics.Path quad(float[] q) {
        android.graphics.Path pa = new android.graphics.Path();
        pa.moveTo(q[0], q[1]); pa.lineTo(q[2], q[3]); pa.lineTo(q[4], q[5]); pa.lineTo(q[6], q[7]); pa.close();
        return pa;
    }

    static String art(Item it) { return it.img.isEmpty() ? it.art : it.img; }

    /** Width a slot takes on the shelf: every 7th place is a decorative stack of spines with a bare black tape. */
    static boolean stackBefore(int i) { return i > 0 && i % 7 == 4; }

    void shelvesArea(Canvas c) {
        int first = Math.min(shelf, Math.max(0, shelves.size() - 1));
        text(c, titles.get(first).toUpperCase(RetroView.DA), 80, 641, med, 26, zone == 2 ? 0xFFD3DAE0 : 0xFFA9B4BE, Paint.Align.LEFT, 0.06f);
        for (int s = first, n = 0; s < shelves.size() && n < 3; s++, n++) {
            float y = SHELF0 + n * SHELF_H;
            boolean fs = zone == 2 && s == shelf;
            List<Item> l = shelves.get(s);
            int cc = col.get(s);
            float target = Math.max(0, xOf(cc) - (W - 160) * 0.45f), cur = sx.get(s);
            cur += (target - cur) * 0.35f; if (Math.abs(target - cur) < 1) cur = target; sx.set(s, cur);
            if (cur != target) v.invalidate();
            for (int i = 0; i < l.size(); i++) {
                float x = 82 + xOf(i) - cur;
                if (stackBefore(i)) stack(c, x - STACK - GAP, y, i * 31 + s);
                if (x + CW < -200) continue;
                if (x > W) break;
                cassette(c, l.get(i), x, y, fs && i == cc);
            }
        }
    }

    static float xOf(int i) { float x = i * (CW + GAP + 30); for (int k = 1; k <= i; k++) if (stackBefore(k)) x += STACK + GAP; return x; }

    /** A cluster of tape spines and one bare black VHS tape (decoration, like the reference shelves). */
    void stack(Canvas c, float x, float y, int seed) {
        float sw = 17;
        for (int k = 0; k < 6; k++) {
            int col = RetroView.SPINES[(seed + k * 3) % RetroView.SPINES.length];
            int tone = k % 2 == 0 ? 0xFF1E2833 : col;
            r.set(x + k * (sw + 1), y + 2, x + k * (sw + 1) + sw, y + CH);
            p.setColor(tone); c.drawRect(r, p);
            p.setColor(0x55FFFFFF); c.drawRect(r.left + 3, r.top + 10, r.left + 5, r.bottom - 20, p);
            p.setColor(0xCCE8E2D6); c.drawRect(r.left + 2, r.bottom - 18, r.right - 2, r.bottom - 8, p);
        }
        float tx = x + 6 * (sw + 1) + 4, tw = STACK - 6 * (sw + 1) - 4;
        r.set(tx, y + 2, tx + tw, y + CH); p.setColor(0xFF14181C); c.drawRoundRect(r, 4, 4, p);                    // black tape
        p.setColor(0xFF2A3036); r.set(tx + 5, y + 10, tx + tw - 5, y + 50); c.drawRoundRect(r, 3, 3, p);
        p.setColor(0xFF0A0C0E); c.drawCircle(tx + tw / 2, y + 30, 10, p);
        p.setColor(0xFF3A4148); c.drawCircle(tx + tw / 2, y + 30, 4, p);
        p.setColor(0xFF20262B); r.set(tx + 5, y + 70, tx + tw - 5, y + CH - 10); c.drawRoundRect(r, 3, 3, p);
    }

    /** One small cassette sleeve: poster cover with a worn light edge; the focused one grows with a cyan frame. */
    void cassette(Canvas c, Item it, float x, float y, boolean f) {
        float gx = f ? 14 : 0, gy = f ? 22 : 0;
        r.set(x - gx, y - gy, x + CW + gx, y + CH);
        p.setShader(null);
        p.setColor(0x80000000); RectF sh = new RectF(r); sh.offset(3, 3); c.drawRoundRect(sh, 3, 3, p);
        Bitmap b = Img.get(art(it), v, 240);
        if (b != null) {
            float w = r.width(), h = r.height();
            float s = Math.max(w / b.getWidth(), h / b.getHeight());
            mx.setScale(s, s); mx.postTranslate(r.left + (w - b.getWidth() * s) / 2, r.top + (h - b.getHeight() * s) / 2);
            android.graphics.BitmapShader bs = new android.graphics.BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            bs.setLocalMatrix(mx); p.setShader(bs); c.drawRoundRect(r, 3, 3, p); p.setShader(null);
        } else {
            p.setColor(RetroView.SPINES[Math.abs(it.key().hashCode()) % RetroView.SPINES.length]); c.drawRoundRect(r, 3, 3, p);
            text(c, fit(RetroView.tidy(it.title), r.width() - 12, 14, cond), r.centerX(), r.centerY() + 5, cond, 14, INK, Paint.Align.CENTER, 0);
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(0x66E8E0D0); c.drawRoundRect(r, 3, 3, p); p.setStyle(Paint.Style.FILL);
        if (Store.isRec(it)) { p.setColor(REC); c.drawCircle(r.right - 10, r.top + 10, 5, p); }
        if (f) {
            p.setStyle(Paint.Style.STROKE);
            RectF o = new RectF(r); o.inset(-4, -4);
            p.setStrokeWidth(10); p.setColor(0x403FC6DC); c.drawRoundRect(o, 9, 9, p);
            p.setStrokeWidth(3.5f); p.setColor(ACC); c.drawRoundRect(o, 9, 9, p);
            p.setStyle(Paint.Style.FILL);
        }
    }
}
