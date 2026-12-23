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

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.List;
import java.util.Set;

/**
 * 2.3 "Yvonnes Video · Vesterbro": the VHS rental store, opened from Mit bibliotek.
 * Header tabs: Hjem · Min kassettesamling (the cassette room) · Film · Serier · YouTube · Senest tilføjet · ⌕ search.
 * The focused tape stands as a 3D VHS box with its title and the buttons Afspil · Læg på kassette · REC
 * (+ Omdøb and Sortér in the cassette room). OK on a shelf tape "opens" it into the hero; PLAY plays at once.
 * Shelves only ever hold real items from the rows the app already loads (Plex, catalog, archive, YouTube, own lists);
 * empty space on a board gets decorative "UDLEJET" cases and tape stacks that can't be focused or played.
 * REC saves a catalogue entry (Store.addRec); nothing is recorded or downloaded, and the UI says so.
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
            cond = Typeface.create("sans-serif-condensed", Typeface.BOLD), hand = Typeface.create("casual", Typeface.BOLD), reg = Typeface.create("sans-serif", Typeface.NORMAL);
    final RectF r = new RectF();
    final Matrix mx = new Matrix();
    boolean open;
    int tab = 0, cur = 0, zone = 2, btn = 0, shelf = 0, sort = 0;   // tab: header focus (6 = search) · cur: shown tab · zone 0 header · 1 buttons · 2 shelves
    String query = "";
    long selAt, recAt, recArmTs;
    Item recArmIt;
    static final String[] SORTS = {"dato", "titel", "kategori"}, FILTERS = {"alle", "film", "serier", "YouTube", "ikke startet", "i gang", "åbnet før"};
    int filter = 0;
    List<Item> plexHits = new ArrayList<>();
    String plexHitsFor = "";
    final List<String> titles = new ArrayList<>();
    final List<List<Item>> shelves = new ArrayList<>();
    final List<Integer> col = new ArrayList<>();
    final List<Float> sx = new ArrayList<>();
    Item hero;
    Bitmap room;

    Yvonne(RetroView v) { this.v = v; }

    void show() {
        open = true; zone = 2; shelf = 0; btn = 0; series = null;
        if (v.getContext() instanceof MainActivity) {
            MainActivity a = (MainActivity) v.getContext();
            for (int t : new int[]{RetroView.T_VHS, RetroView.T_FILM, RetroView.T_SERIES, RetroView.T_DKYT}) a.ensureLoaded(t);
        }
        fill();
        v.invalidate();
    }

    void close() { open = false; room = null; bgNow = bgOld = null; bgKey = ""; v.invalidate(); }

    /** Builds the shelves of the shown tab. Every shelf holds real items only; nothing is invented. */
    void fill() {
        titles.clear(); shelves.clear(); col.clear(); sx.clear(); used.clear();
        if (series != null) {
            Map<String, List<Item>> by = new java.util.LinkedHashMap<>();
            for (Item e : eps) { String k = season(e); if (!by.containsKey(k)) by.put(k, new ArrayList<>()); by.get(k).add(e); }
            for (Map.Entry<String, List<Item>> e : by.entrySet()) if (!"Ekstra".equals(e.getKey())) add(e.getKey(), e.getValue());
            if (by.containsKey("Ekstra")) add("Ekstra", by.get("Ekstra"));
            shelf = Math.min(shelf, shelves.size() - 1);
            pickHero();
            return;
        }
        if (!query.isEmpty()) add("Søgeresultater · " + query, search(query));
        switch (cur) {
            case 0:                                                     // the entrance
                add("Fortsæt med at se", Store.resumeList());
                add("Anbefalet til dig", recommend());
                firstRow("Populære film", RetroView.T_FILM);
                for (Map.Entry<String, List<Item>> e : recent().entrySet()) { add("Senest tilføjet", e.getValue()); break; }
                uniq = true; add("Nye YouTube-opdagelser", rotate(pool(RetroView.T_DKYT))); uniq = false;
                if (shelves.size() < 3) fromTab(RetroView.T_VHS, 4);
                break;
            case 1: {                                                   // the cassette room
                add("Optaget på kassette (REC)", sorted(keep(Store.recs())));
                for (String n : Store.cols()) add("Samling · " + n, sorted(keep(Store.colItems(n))));
                List<Item> fm = new ArrayList<>(), fs = new ArrayList<>(), fy = new ArrayList<>();
                for (Item it : keep(Store.favs())) (isYt(it) ? fy : isSeries(it) ? fs : fm).add(it);
                add("Film på kassette", sorted(fm)); add("Serier på kassette", sorted(fs)); add("YouTube på kassette", sorted(fy));
                add("Mine lejede bånd", sorted(keep(Store.rentals())));
                if (filter == 0 && shelves.size() < 2) fromTab(RetroView.T_VHS, 3);
                break;
            }
            case 2: {                                                   // film: genre shelves from real metadata
                List<Item> all = pool(RetroView.T_FILM, RetroView.T_VHS);
                for (String[] g : GENRES) add(g[0], byGenre(all, g));
                List<Item> old = new ArrayList<>();
                for (Item it : all) { int y = year(it); if (y > 0 && y < 1975) old.add(it); }
                add("Klassikere", old);
                for (Map.Entry<String, List<Item>> e : recent().entrySet()) { add("Senest tilføjet", e.getValue()); break; }
                fromTab(RetroView.T_FILM, 14);
                break;
            }
            case 3: {
                List<Item> cont = new ArrayList<>();
                for (Item it : Store.resumeList()) if (isSeries(it)) cont.add(it);
                add("Fortsæt med at se", cont);
                fromTab(RetroView.T_SERIES, 8);
                break;
            }
            case 4: {
                List<Item> saved = new ArrayList<>(), seen = new ArrayList<>();
                for (Item it : Store.recs()) if (isYt(it)) saved.add(it);
                for (Item it : Store.favs()) if (isYt(it)) saved.add(it);
                for (Item it : Store.history()) if (isYt(it)) seen.add(it);
                add("Gemte YouTube-videoer", saved);
                add("Set for nylig", seen);
                uniq = true;                                            // no endless repeats across shelves
                List<RetroView.Row> rows = v.rows[RetroView.T_DKYT];
                if (rows != null) for (RetroView.Row row : new ArrayList<>(rows)) add(row.title, rotate(new ArrayList<>(row.items)));
                uniq = false;
                break;
            }
            default:                                                    // Senest tilføjet
                for (Map.Entry<String, List<Item>> e : recent().entrySet()) add(e.getKey(), e.getValue());
                if (shelves.isEmpty()) fromTab(RetroView.T_VHS, 3);
                break;
        }
        if (shelves.isEmpty()) { titles.add(cur == 1 ? "Ingen kassetter her" : "Hylderne fyldes op…"); shelves.add(new ArrayList<>()); col.add(0); sx.add(0f); }
        shelf = Math.min(shelf, shelves.size() - 1);
        pickHero();
    }

    // ------------------------------------------------------------------ content helpers (real items only)
    static final String[][] GENRES = {
            {"Action & spænding", "action", "adventure", "eventyr", "thriller", "spænding", "crime", "krimi", "western", "war"},
            {"Komedie", "comedy", "komedie", "humor"},
            {"Drama", "drama", "romance", "romantik", "kærlighed"},
            {"Science fiction", "sci-fi", "science fiction", "scifi", "fantasy", "rumfart"},
            {"Gyser & noir", "horror", "gyser", "noir", "mystery", "mysterie"},
            {"Familie", "family", "familie", "animation", "tegnefilm", "cartoon", "children", "børn"}};
    static final java.util.regex.Pattern YEAR = java.util.regex.Pattern.compile("\\b(19[2-9]\\d|20[0-4]\\d)\\b");
    boolean uniq;
    final Set<String> used = new HashSet<>();

    static boolean isYt(Item it) { return "yt".equals(it.kind) || "ytc".equals(it.kind); }
    static boolean isSeries(Item it) { return "show".equals(it.plexType) || "episode".equals(it.plexType) || "season".equals(it.plexType); }
    static String low(Item it) { if (it.lowText == null) it.lowText = (it.genre + " " + it.sub + " " + it.group).toLowerCase(Locale.ROOT); return it.lowText; }
    static int year(Item it) { if (it.year < 0) it.year = year0(it); return it.year; }
    static int year0(Item it) { java.util.regex.Matcher m = YEAR.matcher(it.sub + " " + it.title); return m.find() ? Integer.parseInt(m.group(1)) : 0; }
    List<Item> pool(int... tabs) {
        List<Item> l = new ArrayList<>();
        for (int t : tabs) { List<RetroView.Row> rows = v.rows[t]; if (rows == null) continue; for (RetroView.Row r : new ArrayList<>(rows)) l.addAll(new ArrayList<>(r.items)); }
        return l;
    }
    List<Item> byGenre(List<Item> all, String[] g) {
        List<Item> l = new ArrayList<>();
        for (Item it : all) { String x = low(it); for (int k = 1; k < g.length; k++) if (x.contains(g[k])) { l.add(it); break; } }
        return l;
    }
    /** Rows whose own title says they are new (Plex 'recently added' is already ordered by its added date). */
    Map<String, List<Item>> recent() {
        Map<String, List<Item>> m = new java.util.LinkedHashMap<>();
        for (int t : new int[]{RetroView.T_FILM, RetroView.T_SERIES, RetroView.T_VHS, RetroView.T_DKYT}) {
            List<RetroView.Row> rows = v.rows[t]; if (rows == null) continue;
            for (RetroView.Row r : new ArrayList<>(rows))
                if (r.title.toLowerCase(Locale.ROOT).matches(".*(tilføj|nyt |nye |nyheder|recent|senest|nyeste).*")) m.put(r.title, new ArrayList<>(r.items));
        }
        return m;
    }
    void firstRow(String t, int tabNo) {
        List<RetroView.Row> rows = v.rows[tabNo];
        if (rows != null) for (RetroView.Row r : new ArrayList<>(rows)) { int n = shelves.size(); add(t, r.items); if (shelves.size() > n) return; }
    }
    /** Same list, started at a different place each day, so the front of a YouTube shelf changes. */
    static List<Item> rotate(List<Item> l) {
        if (l.size() < 2) return l;
        int k = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) * 7 % l.size();
        List<Item> o = new ArrayList<>(l.subList(k, l.size())); o.addAll(l.subList(0, k)); return o;
    }
    /** Genres the user watched, kept and saved, weighted; titles from the loaded shelves that share them. */
    List<Item> recommend() {
        Map<String, Integer> w = new HashMap<>();
        Set<String> had = new HashSet<>();
        List<Item> mine = new ArrayList<>(Store.history()); mine.addAll(Store.favs()); mine.addAll(Store.recs());
        for (Item it : mine) {
            had.add(it.key());
            for (String g : it.genre.toLowerCase(Locale.ROOT).split("[,/·]")) { g = g.trim(); if (g.length() > 2) w.put(g, w.containsKey(g) ? w.get(g) + 1 : 1); }
        }
        List<Item> out = new ArrayList<>();
        if (w.isEmpty()) return out;
        final Map<String, Integer> score = new HashMap<>();
        for (Item it : pool(RetroView.T_FILM, RetroView.T_VHS, RetroView.T_SERIES)) {
            if (had.contains(it.key()) || score.containsKey(it.key())) continue;
            int s = 0; String x = it.genre.toLowerCase(Locale.ROOT);
            for (Map.Entry<String, Integer> e : w.entrySet()) if (x.contains(e.getKey())) s += e.getValue();
            if (s > 0) { score.put(it.key(), s); out.add(it); }
        }
        Collections.sort(out, (a, b) -> score.get(b.key()) - score.get(a.key()));
        return out;
    }
    List<Item> search(String q) {
        String[] w = q.toLowerCase(Locale.ROOT).split("\\s+");
        List<Item> l0 = q.equals(plexHitsFor) ? plexHits : new ArrayList<>();
        List<Item> all = new ArrayList<>(Store.recs()); all.addAll(Store.favs()); all.addAll(Store.history());
        all.addAll(pool(RetroView.T_FILM, RetroView.T_SERIES, RetroView.T_VHS, RetroView.T_DKYT, RetroView.T_NOW));
        List<Item> l = new ArrayList<>();
        for (Item it : all) {
            String x = (it.title + " " + it.sub + " " + it.genre + " " + Store.recName(it)).toLowerCase(Locale.ROOT);
            boolean ok = true; for (String s : w) if (!x.contains(s)) { ok = false; break; }
            if (ok) l.add(it);
        }
        l.addAll(l0);                                                    // Plex's own answers (add() drops doubles)
        return l;
    }
    List<Item> sorted(List<Item> l) {
        if (sort == 1) Collections.sort(l, (a, b) -> label(a).compareToIgnoreCase(label(b)));
        else if (sort == 2) Collections.sort(l, (a, b) -> kindNo(a) - kindNo(b));
        return l;
    }
    static int kindNo(Item it) { return isYt(it) ? 2 : isSeries(it) ? 1 : 0; }
    static String label(Item it) { String n = Store.recName(it); return n.isEmpty() ? RetroView.tidy(it.title) : n; }

    void add(String t, List<Item> items) {
        List<Item> l = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Item it : items) {
            if (it == null || "action".equals(it.kind) || "msg".equals(it.kind)) continue;
            if (!seen.add(it.key())) continue;
            if (uniq && !used.add(it.key())) continue;
            l.add(it);
            if (l.size() >= (series == null ? 60 : 400)) break;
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
            selAt = SystemClock.uptimeMillis();
            v.host.onFocusChange(hero);
        }
    }

    // ------------------------------------------------------------------ keys
    boolean key(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_ESCAPE:
                if (zone == 1) { zone = 2; break; }                       // out of the box, back to the shelf
                if (series != null) { leaveSeries(); break; }
                if (zone != 0) { zone = 0; tab = cur; break; }
                if (!query.isEmpty()) { query = ""; fill(); zone = 0; break; }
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
                if (zone == 0 && tab < TABS.length) tab++;
                else if (zone == 1 && btn < nb() - 1) btn++;
                else if (zone == 2 && col.get(shelf) < shelves.get(shelf).size() - 1) { col.set(shelf, col.get(shelf) + 1); pickHero(); }
                break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                ok(); break;
            case KeyEvent.KEYCODE_MEDIA_PLAY: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (hero != null) play(); break;
            default: return false;
        }
        v.invalidate();
        return true;
    }

    int nb() { return cur == 1 ? 7 : 3; }

    List<Item> keep(List<Item> l) {
        if (filter == 0) return l;
        Set<String> op = Extras.opened();
        List<Item> o = new ArrayList<>();
        for (Item it : l) if (filter <= 3 ? kindNo(it) == filter - 1 : Extras.status(it, op) == filter - 4) o.add(it);
        return o;
    }

    /** 2.3: put the tape in one or more collections of one's own. A collection without tapes disappears. */
    void collection() {
        if (hero == null || !(v.getContext() instanceof MainActivity)) return;
        final Item it = hero;
        final MainActivity m = (MainActivity) v.getContext();
        final List<String> names = Store.cols();
        String[] s = new String[names.size() + 1];
        for (int i = 0; i < names.size(); i++) s[i] = (Store.inCol(names.get(i), it) ? "✓  " : "     ") + names.get(i) + "  (" + Store.colItems(names.get(i)).size() + ")";
        s[names.size()] = "+  Ny samling…";
        new android.app.AlertDialog.Builder(m, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle("Samling · " + label(it)).setItems(s, (d, w) -> {
            if (w < names.size()) { toCol(names.get(w), it); return; }
            m.input("Ny samling", "fx Fredagsfilm", "", nm -> { if (!nm.isEmpty()) { if (Store.inCol(nm, it)) v.toast("Ligger allerede i '" + nm + "'"); else toCol(nm, it); } });
        }).show();
    }
    void toCol(String n, Item it) { boolean on = Store.toggleCol(n, it); v.toast(on ? "Lagt i samlingen '" + n + "'" : "Taget ud af '" + n + "'"); refill(); }

    void ok() {
        if (zone == 0) {
            if (tab == TABS.length) { search(); return; }
            series = null; cur = tab; shelf = 0; btn = 0; query = ""; fill(); zone = 2; return;
        }
        if (zone == 1 && cur == 1 && btn == 5) { filter = (filter + 1) % FILTERS.length; shelf = 0; fill(); return; }
        if (hero == null) return;
        if (zone == 2) { zone = 1; btn = 0; selAt = SystemClock.uptimeMillis(); return; }   // opens the tape into the hero
        if (btn == 0) play();
        else if (btn == 1) { boolean on = Store.toggleFav(hero); v.toast(on ? "Lagt på kassette · Min kassettesamling" : "Taget af kassetten"); if (cur == 1) refill(); }
        else if (btn == 2) rec();
        else if (btn == 3) rename();
        else if (btn == 4) collection();
        else { sort = (sort + 1) % SORTS.length; v.toast("Sorteret efter " + SORTS[sort]); refill(); }
    }

    /** REC: saves a catalogue tape. A second REC on a saved tape within 3 s takes it off again (no accidental loss). */
    void rec() {
        long now = SystemClock.uptimeMillis();
        if (Store.isRec(hero)) {
            if (recArmIt == hero && now - recArmTs < 3000) { Store.removeRec(hero); recArmIt = null; v.toast("Kassetten er fjernet fra samlingen"); if (cur == 1) refill(); }
            else { recArmIt = hero; recArmTs = now; v.toast("Allerede optaget · tryk REC igen for at fjerne den"); }
            return;
        }
        Store.addRec(hero, TABS[cur]);
        recAt = now; recArmIt = null;
        v.toast("Gemt i Min kassettesamling — et katalogkort; videoen afspilles fra kilden, intet er optaget");
        v.invalidate();
    }
    void rename() {
        if (!Store.isRec(hero)) { v.toast("Optag den med REC først — så kan kassetten få sit eget navn"); return; }
        if (!(v.getContext() instanceof MainActivity)) return;
        final Item it = hero;
        ((MainActivity) v.getContext()).input("Kassettens navn", "fx Fredagsfilm · tom = filmens titel", Store.recName(it), nm -> {
            Store.renameRec(it, nm); v.toast(nm.isEmpty() ? "Navnet er nulstillet" : "Kassetten hedder nu '" + nm + "'"); v.invalidate(); });
    }
    void search() {
        if (!(v.getContext() instanceof MainActivity)) return;
        ((MainActivity) v.getContext()).searchBox("Søg i Yvonnes Video", "Film, serie, afsnit, YouTube eller dine kassetter · tom = ryd", query, q -> {
            series = null; query = q; tab = cur; shelf = 0; fill(); zone = 2;
            if (!q.isEmpty() && Plex.configured()) Net.IO.execute(() -> {       // 2.3: the whole Plex library, not only what is on the shelves
                try {
                    List<Item> hits = Plex.items("/search?query=" + Net.enc(q), "Søgning");
                    Remote.log("Yvonne søgning '" + q + "': Plex " + hits.size());
                    v.post(() -> { plexHits = hits; plexHitsFor = q; if (open && q.equals(query)) { boolean had = titles.get(0).startsWith("Søge"); refill(); if (!had) { shelf = 0; pickHero(); if (hits.isEmpty()) v.toast("Intet matcher \"" + q + "\""); } v.invalidate(); } });
                } catch (Exception e) { Remote.log("Yvonne søgning Plex: " + e.getMessage()); }
            });
            if (!q.isEmpty() && !titles.get(0).startsWith("Søge") && !Plex.configured()) v.toast("Intet matcher \"" + q + "\"");
            v.invalidate();
        });
    }
    // ------------------------------------------------------------------ one series: a shelf per season
    Item series; List<Item> eps; Item from; String fromAt = "";

    /** A series opens its own shelves here. Before 2.3 the episodes were added to the hidden home screen: Afspil seemed dead. */
    void play() {
        if (hero == null) return;
        if (!"plex".equals(hero.kind) || !"show".equals(hero.plexType)) { v.host.onActivate(hero); return; }
        final Item show = hero;
        from = hero; fromAt = shelf < titles.size() ? titles.get(shelf) : "";
        v.toast("Henter sæsoner…");
        Net.IO.execute(() -> {
            List<Item> l = null;
            try { l = Plex.items("/library/metadata/" + show.id + "/allLeaves", show.title); } catch (Exception e) { Remote.log("sæsoner: " + e.getMessage()); }
            String od = "";                                               // Plex knows the next episode, also when it was watched on another device
            try { org.json.JSONObject o = Plex.get("/library/metadata/" + show.id + "?includeOnDeck=1").getJSONArray("Metadata").getJSONObject(0).optJSONObject("OnDeck"); if (o != null) { Object m = o.opt("Metadata"); if (m instanceof org.json.JSONArray) m = ((org.json.JSONArray) m).opt(0); if (m instanceof org.json.JSONObject) od = ((org.json.JSONObject) m).optString("ratingKey"); } } catch (Exception ignored) { }
            final String deck = od;
            final List<Item> f = l;
            v.post(() -> {
                if (!open || hero != show) return;                         // the viewer went on
                if (f == null || f.isEmpty()) { v.toast(f == null ? "Plex svarer ikke lige nu" : "Ingen afsnit fundet"); return; }
                series = show; eps = f; fill(); zone = 2;
                Set<String> op = Extras.opened();
                int s0 = 0, c0 = 0; boolean going = false;                 // stand on the episode in progress, else the one after the last watched
                for (int s = 0; s < shelves.size() && !going; s++) for (int c = 0; c < shelves.get(s).size(); c++) {
                    int st = Extras.status(shelves.get(s).get(c), op);
                    if (st == 1) { s0 = s; c0 = c; going = true; break; }
                    if (!deck.isEmpty()) { if (deck.equals(shelves.get(s).get(c).id)) { s0 = s; c0 = c; } }
                    else if (st == 2) { if (c + 1 < shelves.get(s).size()) { s0 = s; c0 = c + 1; } else if (s + 1 < shelves.size()) { s0 = s + 1; c0 = 0; } }
                }
                shelf = s0; col.set(s0, c0); pickHero(); v.invalidate();
                Remote.log("sæsoner · " + show.title + ": " + shelves.size() + " sæsoner · " + f.size() + " afsnit · står på " + hero.sub);
            });
        });
    }
    void leaveSeries() {
        series = null; eps = null; fill(); zone = 2;
        int k = Math.max(0, titles.indexOf(fromAt)); shelf = Math.min(k, shelves.size() - 1);
        if (from != null) for (int i = 0; i < shelves.get(shelf).size(); i++) if (shelves.get(shelf).get(i).key().equals(from.key())) { col.set(shelf, i); break; }
        pickHero();
    }
    static final java.util.regex.Pattern SE = java.util.regex.Pattern.compile("^S(\\d+)E(\\d+) · (.*)$");
    static String season(Item it) { java.util.regex.Matcher m = SE.matcher(it.sub); return !m.find() ? "Afsnit" : "0".equals(m.group(1)) ? "Ekstra" : "Sæson " + m.group(1); }
    /** On a season shelf the sticker says which episode it is; the title would be the same on every tape. */
    String sticker(Item it) { if (series == null) return label(it); java.util.regex.Matcher m = SE.matcher(it.sub); return m.find() ? m.group(2) + ". " + m.group(3) : label(it); }

    /** The shelves again, with every shelf and the focus where they were (by shelf title and tape, not by number). */
    final Runnable later = new Runnable() { @Override public void run() {
        if (!open) return;
        if (SystemClock.uptimeMillis() - selAt < 700) { v.postDelayed(this, 700); return; }     // not while the viewer is moving
        refill(); v.invalidate();
    } };
    /** New rows arrived: one refill for all of them, when the focus rests (before: ~86 ms on the main thread for each). */
    void refillSoon() { v.removeCallbacks(later); v.postDelayed(later, hero == null ? 50 : 700); }

    void refill() {
        long ns = System.nanoTime();
        Map<String, Integer> c0 = new HashMap<>(); Map<String, Float> x0 = new HashMap<>();
        for (int i = 0; i < titles.size(); i++) { c0.put(titles.get(i), col.get(i)); x0.put(titles.get(i), sx.get(i)); }
        String at = shelf < titles.size() ? titles.get(shelf) : ""; int s0 = shelf; Item h0 = hero; long sel = selAt;
        fill();
        for (int i = 0; i < titles.size(); i++) if (c0.containsKey(titles.get(i))) { col.set(i, Math.min(c0.get(titles.get(i)), Math.max(0, shelves.get(i).size() - 1))); sx.set(i, x0.get(titles.get(i))); }
        int k = titles.indexOf(at);
        shelf = k >= 0 ? k : Math.min(s0, shelves.size() - 1);
        if (k >= 0 && h0 != null) for (int i = 0; i < shelves.get(k).size(); i++) if (shelves.get(k).get(i).key().equals(h0.key())) { col.set(k, i); break; }
        pickHero();
        if (h0 != null && hero != null && h0.key().equals(hero.key())) selAt = sel;       // same tape: no second lift
        Perf.add("Y genfyld (hovedtråd)", System.nanoTime() - ns);
    }

    // ------------------------------------------------------------------ drawing
    // ------------------------------------------------------------------ drawing (layout measured 1:1 from the owner's
    // reference picture, 2576 px wide → 1920 design units: header 108, hero 160–600, shelves from 675)
    /** One strip of the room picture (header, boards); the rest of it is empty, so it isn't drawn. */
    void part(Canvas c, int y0, int y1) { y1 = Math.min(y1, (int) H); if (y0 >= y1) return; crop.set(0, y0, (int) W, y1); r.set(0, y0, W, y1); c.drawBitmap(room, crop, r, null); }

    // 2.3: the wall follows the selected tape: its film picture, soft and dark, faded in when the focus rests
    Bitmap plain, bgNow, bgOld; String bgKey = ""; long bgAt, wallTick; boolean wallBusy;
    static final int WW = 480, WH = 270;

    void wall(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (plain == null) {
            plain = Bitmap.createBitmap(WW, WH, Bitmap.Config.ARGB_8888);
            Canvas k = new Canvas(plain); Paint q = new Paint();
            q.setShader(new LinearGradient(0, 0, WW, WH, 0xFF12293A, 0xFF0B1A25, Shader.TileMode.CLAMP)); k.drawRect(0, 0, WW, WH, q);
            q.setShader(new RadialGradient(140, 100, 175, 0x8022607E, 0x0022607E, Shader.TileMode.CLAMP)); k.drawRect(0, 0, WW, WH, q);
        }
        final String u = hero == null ? "" : hero.art.isEmpty() ? hero.img : hero.art;
        if (!u.isEmpty() && !u.equals(bgKey) && !wallBusy) {
            long rest = now - selAt;
            if (rest < 260) { if (now >= wallTick) { wallTick = now + 270 - rest; v.postInvalidateDelayed(270 - rest); } }   // still moving along the shelf
            else {
                final Bitmap a = Img.get(u, v, 480);
                if (a != null) {
                    wallBusy = true;
                    Cinema.BAKER.execute(() -> {
                        Bitmap b = null;
                        try { b = soft(a); } catch (Throwable e) { Remote.log("Yvonne baggrund: " + e); }
                        final Bitmap f = b;
                        v.post(() -> { wallBusy = false; bgKey = u; if (!open || f == null) return; bgOld = bgNow; bgNow = f; bgAt = SystemClock.uptimeMillis(); v.invalidate(); });
                    });
                }
            }
        }
        float k = bgNow == null ? 0 : Q.still() ? 1 : Math.min(1f, (now - bgAt) / 500f);
        r.set(0, 0, W, H);
        p.setShader(null); p.setFilterBitmap(true); p.setColor(0xFFFFFFFF);
        if (k < 1) c.drawBitmap(bgOld != null ? bgOld : plain, null, r, p); else bgOld = null;
        if (k > 0) { p.setAlpha((int) (255 * k)); c.drawBitmap(bgNow, null, r, p); p.setAlpha(255); }
        if (bgNow != null && k < 1) v.postInvalidateOnAnimation();
    }

    /** Cropped to the screen, blurred by scaling far down and up again in steps, darkened so text and tapes stay clear. */
    static Bitmap soft(Bitmap a) {
        float s = Math.max(WW / (float) a.getWidth(), WH / (float) a.getHeight());
        int cw = Math.min(a.getWidth(), Math.round(WW / s)), ch = Math.min(a.getHeight(), Math.round(WH / s));
        Paint q = new Paint(Paint.FILTER_BITMAP_FLAG);
        Bitmap src = a; int x = (a.getWidth() - cw) / 2, y = (a.getHeight() - ch) / 3, w = cw, h = ch;
        for (int[] z : new int[][]{{192, 108}, {80, 45}, {160, 90}, {WW, WH}}) {
            Bitmap b = Bitmap.createBitmap(z[0], z[1], Bitmap.Config.ARGB_8888);
            new Canvas(b).drawBitmap(src, new android.graphics.Rect(x, y, x + w, y + h), new RectF(0, 0, z[0], z[1]), q);
            src = b; x = y = 0; w = z[0]; h = z[1];
        }
        Canvas k = new Canvas(src);
        k.drawColor(0x8C08121A);
        q.setShader(new LinearGradient(0, WH * 0.3f, 0, WH, 0x00060E14, 0xA0060E14, Shader.TileMode.CLAMP)); k.drawRect(0, 0, WW, WH, q);
        q.setShader(new LinearGradient(WW * 0.4f, 0, WW, 0, 0x00060E14, 0x66060E14, Shader.TileMode.CLAMP)); k.drawRect(0, 0, WW, WH, q);
        src.prepareToDraw();
        return src;
    }

    void draw(Canvas c) {
        if (room == null) room = buildRoom();
        long t = System.nanoTime();
        wall(c);
        part(c, 0, 110);
        for (int i = 0; i < 3; i++) { int y = (int) (SHELF0 + i * SHELF_H + CH); part(c, y, y + 72); }
        t = v.sect("Y baggrund", t);
        header(c); t = v.sect("Y top", t);
        heroArea(c); t = v.sect("Y kasse", t);
        shelvesArea(c); v.sect("Y hylder", t);
    }

    /** Wall, the teal light behind the box, header bar and three shelf boards with the warm strip: drawn once. */
    Bitmap buildRoom() {
        Bitmap b = Bitmap.createBitmap((int) W, (int) H, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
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

    /** Fitted strings are kept: measuring every sticker every frame cost ~30 ms a frame on the Chromecast. */
    final HashMap<String, String> fits = new HashMap<>();
    String fit(String s, float w, float size, Typeface tf) {
        String key = s + '\u0001' + (int) w + '\u0001' + (int) (size * 10) + (tf == cond ? 'c' : tf == bold ? 'b' : 'm');
        String f = fits.get(key);
        if (f != null) return f;
        if (fits.size() > 1500) fits.clear();
        f = fit0(s, w, size, tf); fits.put(key, f); return f;
    }
    /** One measuring pass. The old loop cut one letter at a time and measured again: ~900 passes (127 ms) for a long description. */
    String fit0(String s, float w, float size, Typeface tf) {
        p.setTypeface(tf); p.setTextSize(size);
        if (p.measureText(s) <= w) return s;
        int n = p.breakText(s, true, Math.max(1, w - p.measureText("…")), null);
        return s.substring(0, Math.max(1, n)).trim() + "…";
    }

    void header(Canvas c) {
        text(c, "RETROVISION", 80, 58, bold, 38, 0xFFFFFFFF, Paint.Align.LEFT, 0);
        p.setTextSize(38); p.setTypeface(bold); float lw = p.measureText("RETROVISION");
        p.setColor(REC); c.drawCircle(80 + lw + 15, 37, 6.5f, p);
        text(c, "DANMARK  ·  YVONNES VIDEO · VESTERBRO", 80, 79, med, 13.5f, 0xFFB7C1CB, Paint.Align.LEFT, 0.02f);
        float x = 470;
        for (int i = 0; i < TABS.length; i++) {
            boolean sel = i == cur, foc = zone == 0 && i == tab;
            p.setTypeface(med); p.setTextSize(23); String tb = L.t(TABS[i]); float tw = p.measureText(tb);
            text(c, tb, x, 63, med, 23, sel ? ACC : 0xFF8F9BA7, Paint.Align.LEFT, 0);
            if (sel) { p.setColor(ACC); r.set(x - 24, 104, x + tw + 24, 108.5f); c.drawRect(r, p); }
            if (foc) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); r.set(x - 16, 34, x + tw + 16, 76); c.drawRoundRect(r, 10, 10, p); p.setStyle(Paint.Style.FILL); }
            x += tw + 48;
        }
        // ⌕ search, the last stop of the header row
        boolean sf = zone == 0 && tab == TABS.length;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(sf ? ACC : !query.isEmpty() ? ACC : 0xFF8F9BA7);
        c.drawCircle(x + 9, 52, 10, p); c.drawLine(x + 16.5f, 59.5f, x + 24, 67, p);
        if (sf) { p.setStrokeWidth(2); r.set(x - 14, 34, x + 38, 76); c.drawRoundRect(r, 10, 10, p); }
        p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.BUTT);
        if (!query.isEmpty()) text(c, fit("\u201C" + query + "\u201D", 230, 18, med), x + 44, 59, med, 18, ACC, Paint.Align.LEFT, 0);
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

    Item hFor; String hLabel = "", hTitle = "", hMeta = "", hDesc = ""; float hSize;
    void heroArea(Canvas c) {
        Item it = hero;
        if (it == null) {
            text(c, "YVONNES VIDEO", 960, 305, bold, 82, 0xFFF4EDE0, Paint.Align.LEFT, 0);
            text(c, VESTERBRO, 960, 395, med, 26, 0xFFE4E8EC, Paint.Align.LEFT, 0);
            return;
        }
        cassetteBox(c, it);
        recFx(c);
        float x = 960;
        String lb = label(it);
        if (hFor != it || !lb.equals(hLabel)) {                            // texts of the box: worked out once per tape, not every frame
            hFor = it; hLabel = lb;
            hTitle = lb.toUpperCase(RetroView.DA); hSize = 82;
            p.setTypeface(bold); p.setTextSize(hSize);
            while (hSize > 52 && p.measureText(hTitle) > 900) { hSize -= 3; p.setTextSize(hSize); }
            hTitle = fit0(hTitle, 900, hSize, bold);
            hMeta = fit0(meta(it), 900, 26, reg);
            String d = RetroView.tidy(it.desc);
            hDesc = fit0((d.isEmpty() ? VESTERBRO : d).replace('\n', ' '), 900, 26, reg);
        }
        text(c, hTitle, x, 305, bold, hSize, 0xFFF4EDE0, Paint.Align.LEFT, -0.01f);
        text(c, hMeta, x, 357, reg, 26, 0xFFC4CCD4, Paint.Align.LEFT, 0);
        text(c, hDesc, x, 405, reg, 26, 0xFFE6EAEE, Paint.Align.LEFT, 0);
        boolean fav = Store.isFav(it), rec = Store.isRec(it);
        String[] labels = {"plex".equals(it.kind) && "show".equals(it.plexType) ? "Se afsnit" : "Afspil", fav ? "På kassetten" : "Læg på kassette", rec ? "Optaget" : "REC", "Omdøb", "Samling…", "Vis: " + FILTERS[filter], "Sortér: " + SORTS[sort]};
        for (int i = 0; i < labels.length; i++) labels[i] = L.t(labels[i]);
        float bx = x, by = 451, bh = 57;
        for (int i = 0; i < nb(); i++) {
            boolean f = zone == 1 && btn == i;
            if (i == 3) { bx = x; by = 526; bh = 50; }                    // the cassette room's own tools on a second line
            p.setTypeface(med); p.setTextSize(23);
            float bw = i == 0 ? Math.max(137, p.measureText(labels[0]) + 87) : i >= 3 ? p.measureText(labels[i]) + 52 : p.measureText(labels[i]) + 96;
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
            } else if (i == 2) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(REC); c.drawCircle(ix, iy, 12, p); p.setStyle(Paint.Style.FILL);
                p.setColor(rec ? 0xFFFF3B2B : REC); c.drawCircle(ix, iy, rec ? 8.5f : 7, p);
            }
            text(c, labels[i], bx + (i == 0 ? 63 : i >= 3 ? 26 : 62), by + bh / 2 + 8.5f, med, 23, ink, Paint.Align.LEFT, 0);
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
    /** Upright box turned a little: every vertical edge is vertical, the corner between spine and front is nearest,
     *  so both sides get shorter away from it. (The first version had four uneven corners and looked crooked.)
     *  The focused title as a standing, slightly turned VHS sleeve (front cover in perspective, spine on the left). */
    void cassetteBox(Canvas c, Item it) {
        p.setShader(null);
        p.setColor(0x70000000); r.set(366, 562, 690, 604); c.drawOval(r, p);                       // floor shadow
        float[] front = {424, 172, 668, 186, 668, 576, 424, 590};                                // TL TR BR BL
        float[] spine = {384, 186, 424, 172, 424, 590, 384, 576};
        android.graphics.Path sp = quad(spine);
        p.setShader(new LinearGradient(384, 0, 424, 0, 0xFF1B2733, 0xFF2C3B49, Shader.TileMode.CLAMP)); c.drawPath(sp, p); p.setShader(null);
        c.save();
        float cx = 404, cy = 381;
        c.rotate(90, cx, cy);
        text(c, fit(label(it).toUpperCase(RetroView.DA), 340, 22, cond), cx, cy + 8, cond, 22, 0xFFD5DCE2, Paint.Align.CENTER, 0.03f);
        c.restore();
        Bitmap b = Img.get(art(it), v, 480);
        android.graphics.Path fp = quad(front);
        if (b != null) {
            float[] src = {0, 0, b.getWidth(), 0, b.getWidth(), b.getHeight(), 0, b.getHeight()};
            mx.setPolyToPoly(src, 0, front, 0, 4);
            c.save(); c.clipPath(fp); c.concat(mx); c.drawBitmap(b, 0, 0, p); c.restore();
        } else {
            // no poster (yet): a plain shop sleeve in the tape's own colour, title and a VHS mark — never a grey slab
            int tint = it.tint != 0 ? it.tint : RetroView.SPINES[Math.abs(it.key().hashCode()) % RetroView.SPINES.length];
            p.setShader(new LinearGradient(410, 176, 640, 590, tint, 0xFF0D1218, Shader.TileMode.CLAMP)); c.drawPath(fp, p); p.setShader(null);
            String t = label(it).toUpperCase(RetroView.DA);
            String l1 = fit(t, 190, 30, bold), l2 = l1.equals(t) ? "" : fit(t.substring(Math.max(0, l1.length() - 1)).trim(), 190, 30, bold);
            if (l1.endsWith("…") && !l2.isEmpty()) l1 = l1.substring(0, l1.length() - 1);
            text(c, l1, 546, 330, bold, 30, INK, Paint.Align.CENTER, 0);
            if (!l2.isEmpty()) text(c, l2, 546, 368, bold, 30, INK, Paint.Align.CENTER, 0);
            p.setColor(0xFFF3ECDD); r.set(450, 520, 520, 552); c.drawRoundRect(r, 4, 4, p);
            text(c, "VHS", 485, 544, bold, 22, 0xFF10151B, Paint.Align.CENTER, 0.08f);
            text(c, "YVONNES VIDEO", 652, 545, cond, 14, 0xCCF3ECDD, Paint.Align.RIGHT, 0.08f);
        }
        p.setShader(new LinearGradient(410, 176, 660, 590, 0x2EFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)); c.drawPath(fp, p); p.setShader(null);   // sleeve sheen
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(0x66D8D0C0); c.drawPath(fp, p);                                           // worn cardboard edge
        p.setStyle(Paint.Style.FILL);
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
        text(c, L.t(titles.get(first)).toUpperCase(RetroView.DA), 80, 641, med, 26, zone == 2 ? 0xFFD3DAE0 : 0xFFA9B4BE, Paint.Align.LEFT, 0.06f);
        for (int s = first, n = 0; s < shelves.size() && n < 3; s++, n++) {
            float y = SHELF0 + n * SHELF_H;
            boolean fs = zone == 2 && s == shelf;
            List<Item> l = shelves.get(s);
            int cc = col.get(s);
            float target = Math.max(0, xOf(cc) - (W - 160) * 0.45f), cur = sx.get(s);
            cur += (target - cur) * 0.35f; if (Math.abs(target - cur) < 1) cur = target; sx.set(s, cur);
            if (cur != target) v.invalidate();
            int i = 0;
            for (; i < l.size(); i++) {
                float x = 82 + xOf(i) - cur;
                if (stackBefore(i)) stack(c, x - STACK - GAP, y, i * 31 + s);
                if (x + CW < -200) continue;
                if (x > W) break;
                if (!(fs && i == cc)) cassette(c, l.get(i), x, y, false);
            }
            for (int k = 0; i < 400; i++, k++) {                        // the rest of the board: empty cases and stacks
                float x = 82 + xOf(i) - cur;
                if (x > W) break;
                if (stackBefore(i)) stack(c, x - STACK - GAP, y, i * 31 + s);
                if (x + CW > -200) emptyCase(c, x, y, i + s);
            }
            if (n > 0) {                                                // a small painted sign on the board's edge
                float by = y + CH;
                String t = L.t(titles.get(s)).toUpperCase(RetroView.DA);
                p.setTypeface(cond); p.setTextSize(13); float tw = Math.min(p.measureText(t), 520) + 24;
                r.set(70, by + 3, 70 + tw, by + 18); p.setColor(0xFFE4D6B8); c.drawRoundRect(r, 2, 2, p);
                text(c, fit(t, 520, 13, cond), 82, by + 15, cond, 13, 0xFF3A2416, Paint.Align.LEFT, 0.05f);
            }
            if (fs && cur == target) for (int k = 0, j = i; k < 400 && j < Math.min(l.size(), cc + 16); k++, j++) if (82 + xOf(j) - cur > W) Img.get(art(l.get(j)), v, 240);   // covers just outside the screen, fetched while the shelf stands still
            if (fs && cc < l.size()) cassette(c, l.get(cc), 82 + xOf(cc) - cur, y, true);   // the selected tape on top
        }
        for (int n = shelves.size() - first; n < 3; n++) {                  // boards without a shelf (one season, few tapes): rental cases, never bare wood
            float y = SHELF0 + n * SHELF_H;
            for (int i = 0; i < 40; i++) { float x = 82 + xOf(i); if (x > W) break; if (stackBefore(i)) stack(c, x - STACK - GAP, y, i * 31 + n); emptyCase(c, x, y, i + n * 2); }
        }
    }

    static float xOf(int i) { float x = i * (CW + GAP + 30); for (int k = 1; k <= i; k++) if (stackBefore(k)) x += STACK + GAP; return x; }

    /** REC: ~1.4 s of a camcorder viewfinder over the box (blinking REC, running counter, tracking lines), then a
     *  "GEMT" plate. Redraws only while it runs. Nothing is recorded: the toast and the plate say "katalogkort". */
    void recFx(Canvas c) {
        long t = SystemClock.uptimeMillis() - recAt;
        if (recAt == 0 || t > 2200) return;
        v.postInvalidateOnAnimation();
        if (t < 1400) {
            p.setColor(0x33000000); r.set(380, 170, 670, 600); c.drawRect(r, p);
            if ((t / 350) % 2 == 0) { p.setColor(REC); c.drawCircle(408, 204, 9, p); }
            text(c, "REC", 424, 212, bold, 24, 0xFFFFFFFF, Paint.Align.LEFT, 0.05f);
            text(c, String.format(Locale.ROOT, "00:00:%02d:%02d", t / 1000, (t % 1000) * 25 / 1000), 650, 212, med, 20, 0xFFFFFFFF, Paint.Align.RIGHT, 0);
            p.setColor(0x55FFFFFF);
            for (int k = 0; k < 3; k++) { float y = 170 + ((t / 3f + k * 151) % 430); c.drawRect(390, y, 660, y + 2 + k, p); }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xCCFFFFFF);
            float[][] cr = {{392, 182, 1, 1}, {658, 182, -1, 1}, {392, 588, 1, -1}, {658, 588, -1, -1}};
            for (float[] q : cr) { c.drawLine(q[0], q[1], q[0] + 26 * q[2], q[1], p); c.drawLine(q[0], q[1], q[0], q[1] + 26 * q[3], p); }
            p.setStyle(Paint.Style.FILL);
        } else {
            int a = (int) (255 * Math.min(1, (2200 - t) / 300f));
            r.set(395, 360, 655, 430); p.setColor((a * 0xE6 / 255) << 24 | 0x14080A); c.drawRoundRect(r, 10, 10, p);
            p.setColor((a << 24) | (REC & 0xFFFFFF)); c.drawCircle(425, 395, 9, p);
            text(c, "GEMT PÅ KASSETTE", 445, 403, bold, 22, (a << 24) | 0xF4EDE0, Paint.Align.LEFT, 0.03f);
        }
    }

    /** A plain, empty rental case: fills a board so it never looks bare. Decoration only — never focusable. */
    void emptyCase(Canvas c, float x, float y, int n) {
        r.set(x, y + 4, x + CW, y + CH);
        p.setColor(0xFF1A2129); c.drawRoundRect(r, 3, 3, p);
        p.setColor(0xFF222B35); c.drawRect(x + 6, y + 10, x + CW - 6, y + CH - 8, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(0x33E8E0D0); c.drawRoundRect(r, 3, 3, p); p.setStyle(Paint.Style.FILL);
        if (n % 3 == 0) {                                             // a handwritten rental slip
            c.save(); c.rotate(-6, x + CW / 2, y + 60);
            p.setColor(0xFFE9DFC6); c.drawRect(x + 12, y + 46, x + CW - 12, y + 76, p);
            text(c, n % 2 == 0 ? "UDLEJET" : "RETUR", x + CW / 2, y + 67, hand, 15, 0xFF8A2A1E, Paint.Align.CENTER, 0.04f);
            c.restore();
        }
    }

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
    final android.graphics.Rect crop = new android.graphics.Rect();
    void cassette(Canvas c, Item it, float x, float y, boolean f) {
        float k = f ? Q.still() ? 1 : Math.min(1f, (SystemClock.uptimeMillis() - selAt) / 160f) : 0;
        if (f && k < 1) v.postInvalidateOnAnimation();
        k = 1 - (1 - k) * (1 - k);                                      // ease out
        float gx = 14 * k, gy = 22 * k;
        r.set(x - gx, y - gy, x + CW + gx, y + CH);
        p.setShader(null);
        p.setColor(0x80000000); RectF sh = new RectF(r); sh.offset(3, 3); c.drawRoundRect(sh, 3, 3, p);
        Bitmap b = Img.get(art(it), v, 240);
        if (b != null) {
            float w = r.width(), h = r.height();
            float s = Math.max(w / b.getWidth(), h / b.getHeight());
            int cw = Math.round(w / s), ch = Math.round(h / s), cx0 = (b.getWidth() - cw) / 2, cy0 = (b.getHeight() - ch) / 2;
            crop.set(cx0, cy0, cx0 + cw, cy0 + ch);                       // 2.3: a plain picture instead of a new shader per tape per frame
            p.setFilterBitmap(true); p.setColor(0xFFFFFFFF); c.drawBitmap(b, crop, r, p);
        } else {
            p.setColor(RetroView.SPINES[Math.abs(it.key().hashCode()) % RetroView.SPINES.length]); c.drawRoundRect(r, 3, 3, p);
            text(c, fit(RetroView.tidy(it.title), r.width() - 12, 14, cond), r.centerX(), r.centerY() + 5, cond, 14, INK, Paint.Align.CENTER, 0);
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(0x66E8E0D0); c.drawRoundRect(r, 3, 3, p); p.setStyle(Paint.Style.FILL);
        // the shop's title sticker along the bottom of the sleeve
        float lh = 19 + 4 * k;
        p.setColor(0xF2EDE4D2); c.drawRect(r.left + 3, r.bottom - lh - 3, r.right - 3, r.bottom - 3, p);
        text(c, fit(sticker(it), r.width() - 12, 13 + 2 * k, cond), r.centerX(), r.bottom - 8 - 2 * k, cond, 13 + 2 * k, 0xFF15191E, Paint.Align.CENTER, 0);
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
