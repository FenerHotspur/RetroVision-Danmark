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
    static final String[] TABS = {"Hjem", "Min samling", "Film", "Serier", "YouTube", "Nyt på hylden"};
    static final int ACC = 0xFF3CCBE0, REC = 0xFFE8261A, INK = 0xFFF3ECDD, SUB = 0xFFAFB8C2;
    static final float W = 1920, H = 1080, CW = 148, CH = 204, GAP = 22, SHELF0 = 700, SHELF_H = 300;

    final RetroView v;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD), med = Typeface.create("sans-serif-medium", Typeface.NORMAL),
            cond = Typeface.create("sans-serif-condensed", Typeface.BOLD);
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
    void draw(Canvas c) {
        if (room == null) room = buildRoom();
        c.drawBitmap(room, null, new RectF(0, 0, W, H), null);
        header(c);
        heroArea(c);
        shelvesArea(c);
    }

    /** Wall, spotlight and shelf boards: drawn once (one full-screen picture per frame on the Chromecast). */
    Bitmap buildRoom() {
        Bitmap b = Bitmap.createBitmap((int) W, (int) H, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setShader(new LinearGradient(0, 0, 0, H, 0xFF0E1B26, 0xFF0A141C, Shader.TileMode.CLAMP)); k.drawRect(0, 0, W, H, q);
        q.setShader(new RadialGradient(560, 430, 620, 0x5523607A, 0x0023607A, Shader.TileMode.CLAMP)); k.drawRect(0, 0, W, H, q);
        q.setShader(new LinearGradient(0, 0, 0, 108, 0xFF101B25, 0xFF0D1720, Shader.TileMode.CLAMP)); k.drawRect(0, 0, W, 108, q);
        q.setShader(null); q.setColor(0xFF223240); k.drawRect(0, 108, W, 110, q);
        for (int i = 0; i < 3; i++) {                                                   // wooden boards with a warm under-light
            float y = SHELF0 + i * SHELF_H + CH + 8;
            q.setShader(new LinearGradient(0, y, 0, y + 22, 0xFF7A4B2A, 0xFF3E2414, Shader.TileMode.CLAMP)); k.drawRect(36, y, W - 36, y + 22, q);
            q.setShader(new LinearGradient(0, y + 22, 0, y + 60, 0x66E8A050, 0x00E8A050, Shader.TileMode.CLAMP)); k.drawRect(80, y + 22, W - 80, y + 60, q);
            q.setShader(null); q.setColor(0x40FFD9A0); k.drawRect(36, y, W - 36, y + 2, q);
        }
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
        text(c, "RETROVISION", 86, 58, bold, 40, INK, Paint.Align.LEFT, 0.02f);
        p.setTextSize(40); p.setTypeface(bold); float lw = p.measureText("RETROVISION") * 1.02f;
        p.setColor(REC); c.drawCircle(86 + lw + 14, 30, 7, p);
        text(c, "YVONNES VIDEO · VESTERBRO", 86, 88, med, 17, SUB, Paint.Align.LEFT, 0.08f);
        float x = 560;
        for (int i = 0; i < TABS.length; i++) {
            boolean sel = i == tab, foc = zone == 0 && sel;
            p.setTypeface(med); p.setTextSize(28); float tw = p.measureText(TABS[i]);
            text(c, TABS[i], x, 66, med, 28, sel ? ACC : 0xFF9AA6B2, Paint.Align.LEFT, 0);
            if (sel) { p.setColor(ACC); c.drawRect(x - 18, 104, x + tw + 18, 108, p); }
            if (foc) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); r.set(x - 18, 28, x + tw + 18, 84); c.drawRoundRect(r, 12, 12, p); p.setStyle(Paint.Style.FILL); }
            x += tw + 56;
        }
        // REC lamp: lit when the focused tape is on the 'Optaget til senere' shelf (a bookmark, never a recording)
        boolean lit = hero != null && Store.isRec(hero);
        r.set(1770, 26, 1866, 82);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(lit ? REC : 0x99E8261A); c.drawRoundRect(r, 10, 10, p); p.setStyle(Paint.Style.FILL);
        if (lit) { p.setColor(0x33E8261A); c.drawRoundRect(r, 10, 10, p); }
        p.setColor(REC); c.drawCircle(1792, 50, 8, p);
        text(c, "REC", 1808, 60, bold, 26, lit ? 0xFFFF5A4A : 0xCCE8261A, Paint.Align.LEFT, 0.04f);
        p.setColor(lit ? REC : 0x55E8261A); c.drawRect(1786, 70, 1850, 74, p);
    }

    void heroArea(Canvas c) {
        Item it = hero;
        if (it == null) {
            text(c, "Yvonnes Video", 1060, 400, bold, 96, INK, Paint.Align.LEFT, 0);
            text(c, VESTERBRO, 1060, 470, med, 30, SUB, Paint.Align.LEFT, 0);
            return;
        }
        cassetteBox(c, it, 520, 150, 330, 470);
        float x = 1060;
        String t = RetroView.tidy(it.title).toUpperCase(RetroView.DA);
        float size = 96;
        p.setTypeface(bold); p.setTextSize(size);
        while (size > 56 && p.measureText(t) > 780) { size -= 4; p.setTextSize(size); }
        text(c, fit(t, 780, size, bold), x, 380, bold, size, INK, Paint.Align.LEFT, 0);
        text(c, fit(meta(it), 780, 34, med), x, 440, med, 34, SUB, Paint.Align.LEFT, 0);
        String d = RetroView.tidy(it.desc);
        if (d.isEmpty()) d = VESTERBRO;
        text(c, fit(d.replace('\n', ' '), 800, 30, med), x, 500, med, 30, 0xFFE2E6EA, Paint.Align.LEFT, 0);
        String[] labels = {"Afspil", Store.isFav(it) ? "Gemt på kassette" : "Gem på kassette", "REC"};
        float bx = x, by = 548;
        for (int i = 0; i < 3; i++) {
            boolean f = zone == 1 && btn == i;
            p.setTypeface(med); p.setTextSize(30);
            float bw = p.measureText(labels[i]) + 104;
            r.set(bx, by, bx + bw, by + 74);
            if (f) { p.setColor(0x553CCBE0); RectF g = new RectF(r); g.inset(-5, -5); c.drawRoundRect(g, 16, 16, p); }
            p.setColor(i == 0 || f ? 0xFFF5EEDF : 0xFF1C2A36); c.drawRoundRect(r, 12, 12, p);
            if (i > 0 && !f) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0xFF3A4C5C); c.drawRoundRect(r, 12, 12, p); p.setStyle(Paint.Style.FILL); }
            int ink = i == 0 || f ? 0xFF121A22 : INK;
            float ix = bx + 46, iy = by + 37;
            if (i == 0) { android.graphics.Path tri = new android.graphics.Path(); tri.moveTo(ix - 9, iy - 14); tri.lineTo(ix + 13, iy); tri.lineTo(ix - 9, iy + 14); tri.close(); p.setColor(ink); c.drawPath(tri, p); }
            else if (i == 1) {
                p.setColor(ink); p.setStrokeWidth(3.5f); p.setStyle(Paint.Style.STROKE);
                if (Store.isFav(it)) { c.drawLine(ix - 11, iy, ix - 3, iy + 9, p); c.drawLine(ix - 3, iy + 9, ix + 12, iy - 9, p); }
                else { c.drawLine(ix - 12, iy, ix + 12, iy, p); c.drawLine(ix, iy - 12, ix, iy + 12, p); }
                p.setStyle(Paint.Style.FILL);
            } else {
                boolean on = Store.isRec(it);
                p.setColor(0xFF3A1210); c.drawCircle(ix, iy, 15, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(REC); c.drawCircle(ix, iy, 13, p); p.setStyle(Paint.Style.FILL);
                p.setColor(on ? 0xFFFF3A2A : REC); c.drawCircle(ix, iy, on ? 9 : 7, p);
            }
            text(c, labels[i], bx + 76, by + 48, med, 30, ink, Paint.Align.LEFT, 0);
            bx = r.right + 26;
        }
    }

    String meta(Item it) {
        List<String> m = new ArrayList<>();
        String sub = RetroView.tidy(it.sub);
        if (!sub.isEmpty()) m.add(sub);
        if (!it.genre.isEmpty() && !sub.contains(it.genre)) m.add(it.genre);
        long mins = it.duration / 60000;
        if (mins > 0 && !sub.contains("min")) m.add(mins / 60 + "t " + mins % 60 + "m");
        if (m.isEmpty()) m.add("yt".equals(it.kind) ? "YouTube" : "plex".equals(it.kind) ? "Plex" : "VHS");
        return String.join("  ·  ", m);
    }

    /** The focused title as a standing VHS sleeve: cover in perspective, a spine with the vertical title, soft shadow. */
    void cassetteBox(Canvas c, Item it, float x, float y, float w, float h) {
        float spine = 40, skew = 26;
        p.setShader(null);
        p.setColor(0x66000000); r.set(x - 30, y + h - 10, x + w + 70, y + h + 34); c.drawOval(r, p);           // floor shadow
        android.graphics.Path sp = new android.graphics.Path();                                               // spine
        sp.moveTo(x, y + skew); sp.lineTo(x + spine, y); sp.lineTo(x + spine, y + h); sp.lineTo(x, y + h - skew + 34); sp.close();
        p.setColor(0xFF1E2B38); c.drawPath(sp, p);
        c.save(); c.rotate(90, x + spine / 2, y + h / 2);
        text(c, fit(RetroView.tidy(it.title).toUpperCase(RetroView.DA), h - 80, 24, cond), x + spine / 2, y + h / 2 + 8, cond, 24, 0xFFD8DEE4, Paint.Align.CENTER, 0.04f);
        c.restore();
        float fx = x + spine, fw = w - spine;
        Bitmap b = Img.get(art(it), v, 480);
        float[] dst = {fx, y, fx + fw, y + 18, fx + fw, y + h - 6, fx, y + h};
        if (b != null) {
            float[] src = {0, 0, b.getWidth(), 0, b.getWidth(), b.getHeight(), 0, b.getHeight()};
            mx.setPolyToPoly(src, 0, dst, 0, 4);
            c.save(); c.concat(mx); c.drawBitmap(b, 0, 0, p); c.restore();
        } else {
            android.graphics.Path cv = new android.graphics.Path(); cv.moveTo(dst[0], dst[1]); cv.lineTo(dst[2], dst[3]); cv.lineTo(dst[4], dst[5]); cv.lineTo(dst[6], dst[7]); cv.close();
            p.setColor(0xFF243442); c.drawPath(cv, p);
            text(c, fit(RetroView.tidy(it.title), fw - 30, 34, bold), fx + fw / 2, y + h / 2, bold, 34, INK, Paint.Align.CENTER, 0);
        }
        p.setShader(new LinearGradient(fx, y, fx + fw, y + h, 0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));     // sleeve gloss
        android.graphics.Path gl = new android.graphics.Path(); gl.moveTo(dst[0], dst[1]); gl.lineTo(dst[2], dst[3]); gl.lineTo(dst[4], dst[5]); gl.lineTo(dst[6], dst[7]); gl.close();
        c.drawPath(gl, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0x55000000); c.drawPath(gl, p); p.setStyle(Paint.Style.FILL);
    }

    static String art(Item it) { return it.img.isEmpty() ? it.art : it.img; }

    void shelvesArea(Canvas c) {
        int first = Math.max(0, Math.min(shelf, shelves.size() - 2));          // the focused shelf and the next
        for (int s = first, n = 0; s < shelves.size() && n < 3; s++, n++) {
            float y = SHELF0 + n * SHELF_H;
            boolean fs = zone == 2 && s == shelf;
            text(c, titles.get(s).toUpperCase(RetroView.DA), 86, y - 22, med, 26, fs ? INK : 0xFF8E9AA6, Paint.Align.LEFT, 0.08f);
            List<Item> l = shelves.get(s);
            int cc = col.get(s);
            float target = Math.max(0, cc * (CW + GAP) - (W - 2 * 86 - CW) * 0.5f), cur = sx.get(s);
            cur += (target - cur) * 0.35f; if (Math.abs(target - cur) < 1) cur = target; sx.set(s, cur);
            if (cur != target) v.invalidate();
            int i0 = Math.max(0, (int) (cur / (CW + GAP)) - 1);
            for (int i = i0; i < l.size(); i++) {
                float x = 86 + i * (CW + GAP) - cur;
                if (x > W) break;
                boolean f = fs && i == cc;
                cassette(c, l.get(i), x, y, f);
            }
        }
    }

    /** One small cassette sleeve on the shelf; the focused one lifts slightly with a cyan rim. */
    void cassette(Canvas c, Item it, float x, float y, boolean f) {
        float lift = f ? 10 : 0;
        r.set(x, y - lift, x + CW, y + CH - lift);
        p.setShader(null);
        p.setColor(0x80000000); RectF sh = new RectF(r); sh.offset(4, 6); c.drawRoundRect(sh, 6, 6, p);
        Bitmap b = Img.get(art(it), v, 320);
        if (b != null) {
            float s = Math.max(CW / b.getWidth(), CH / b.getHeight());
            mx.setScale(s, s); mx.postTranslate(x + (CW - b.getWidth() * s) / 2, y - lift + (CH - b.getHeight() * s) / 2);
            android.graphics.BitmapShader bs = new android.graphics.BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            bs.setLocalMatrix(mx); p.setShader(bs); c.drawRoundRect(r, 6, 6, p); p.setShader(null);
        } else {
            p.setColor(RetroView.SPINES[Math.abs(it.key().hashCode()) % RetroView.SPINES.length]); c.drawRoundRect(r, 6, 6, p);
            p.setColor(0x66000000); c.drawRect(x + 10, y - lift + CH * 0.34f, x + CW - 10, y - lift + CH * 0.66f, p);
            text(c, fit(RetroView.tidy(it.title), CW - 26, 20, cond), x + CW / 2, y - lift + CH / 2 + 7, cond, 20, INK, Paint.Align.CENTER, 0);
        }
        p.setColor(0x33FFFFFF); c.drawRect(x + 4, y - lift + 4, x + 8, y - lift + CH - 4, p);                  // sleeve edge
        if (Store.isRec(it)) { p.setColor(REC); c.drawCircle(x + CW - 16, y - lift + 16, 7, p); }
        if (f) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); p.setColor(ACC);
            RectF o = new RectF(r); o.inset(-6, -6); c.drawRoundRect(o, 10, 10, p);
            p.setStrokeWidth(10); p.setColor(0x333CCBE0); o.inset(-6, -6); c.drawRoundRect(o, 14, 14, p);
            p.setStyle(Paint.Style.FILL);
        }
    }
}
