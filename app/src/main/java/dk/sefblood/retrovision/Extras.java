package dk.sefblood.retrovision;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 2.3 home extras, all from sources the app already has: five discoveries a day, an evening shelf (19-04),
 * Danish culture, and "Se senere" sorted by where a title stands. Nothing is invented; an empty source gives no row.
 */
final class Extras {
    private Extras() { }

    static boolean evening() { int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); return h >= 19 || h < 4; }

    /** The same picks all day (all evening: a night belongs to the day before), new ones the next. */
    static synchronized List<Item> ofDay(String key, int shiftHours, java.util.concurrent.Callable<List<Item>> make) throws Exception {
        String day = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(System.currentTimeMillis() - shiftHours * 3_600_000L));
        String k = Store.pfx("day_" + key);
        try {
            JSONObject o = new JSONObject(Store.s(k, "{}"));
            if (day.equals(o.optString("d"))) {
                List<Item> l = new ArrayList<>();
                JSONArray a = o.getJSONArray("i");
                for (int i = 0; i < a.length(); i++) l.add(Item.fromJson(a.getJSONObject(i)));
                if (!l.isEmpty()) return l;
            }
        } catch (Exception ignored) { }
        List<Item> l = make.call();
        if (!l.isEmpty()) {
            JSONArray a = new JSONArray();
            for (Item it : l) a.put(it.toJson());
            Store.put(k, new JSONObject().put("d", day).put("i", a).toString());
        }
        return l;
    }

    /** Taste-weighted draw without repeats of a series, skipping everything in {@code not}. */
    static List<Item> draw(List<Item> pool, int n, Set<String> not) {
        List<Item> c = new ArrayList<>();
        for (Item it : pool) if (!not.contains(it.key()) && (!it.img.isEmpty() || !it.art.isEmpty())) c.add(it);
        Collections.shuffle(c);
        if (c.size() > 400) c = new ArrayList<>(c.subList(0, 400));
        final Map<Item, Double> sc = new HashMap<>();
        for (Item it : c) sc.put(it, Brain.weight(it) * (0.3 + Math.random()));
        Collections.sort(c, (a, b) -> Double.compare(sc.get(b), sc.get(a)));
        List<Item> out = new ArrayList<>();
        Set<String> series = new HashSet<>();
        for (Item it : c) { if (out.size() >= n || sc.get(it) <= 0) break; if (series.add(Brain.series(it))) out.add(it.copy()); }
        return out;
    }

    static Set<String> watched() { Set<String> s = new HashSet<>(Store.recent()); s.addAll(opened()); return s; }
    static Set<String> opened() { Set<String> s = new HashSet<>(); for (Item it : Store.history()) s.add(it.key()); return s; }

    /** Real films only: no episodes from the middle of a series, and nothing without a genre (home recordings, old news). */
    static List<Item> films(Context c, int minutes) {
        List<Item> l = new ArrayList<>();
        for (Item it : Endless.plexIndex(c)) if ("movie".equals(it.plexType) && !it.genre.isEmpty() && it.duration >= minutes * 60_000L) l.add(it);
        return l;
    }

    /** Five things a day that were neither watched nor shown here before: three from Plex, two from Danish YouTube. */
    static List<Item> daily(Context c) throws Exception {
        return ofDay("disc2", 0, () -> {
            String sk = Store.pfx("disc_seen");
            JSONArray old = new JSONArray(Store.s(sk, "[]"));
            Set<String> not = watched();
            for (int i = 0; i < old.length(); i++) not.add(old.optString(i));
            Set<String> notYt = opened();                                  // YouTube: "shown somewhere on Endeløs TV" would rule out nearly everything
            for (int i = 0; i < old.length(); i++) notYt.add(old.optString(i));
            List<Item> yt = YtApi.cachedAll();
            List<Item> a = draw(films(c, 0), 5, not), b = draw(yt, 5, notYt), out = new ArrayList<>();
            if (b.size() < 2) b = draw(DanishTV.pool(null), 5, notYt);
            Remote.log("dagens opdagelser: YouTube-puljen " + yt.size() + " · valgt " + b.size());
            int np = Math.max(3, 5 - b.size());
            for (int i = 0; i < 5 && out.size() < 5; i++) { if (i < a.size() && i < np) out.add(a.get(i)); if (i < b.size() && out.size() < 5) out.add(b.get(i)); }
            JSONArray nw = new JSONArray();
            for (Item it : out) nw.put(it.key());
            for (int i = 0; i < old.length() && nw.length() < 300; i++) nw.put(old.optString(i));
            Store.put(sk, nw.toString());
            return out;
        });
    }

    /** Whole films for tonight, by the taste learned for this time of day. */
    static List<Item> tonight(Context c) throws Exception {
        return ofDay("eve2", 5, () -> {
            return draw(films(c, 60), 10, watched());
        });
    }

    /** Danish films on the user's Plex (by Plex's own country tag) between videos from Danish culture channels. */
    static List<Item> danish() {
        List<Item> px = new ArrayList<>(), yt = new ArrayList<>(), out = new ArrayList<>();
        if (Plex.configured()) try {
            for (String[] s : Plex.sections()) {
                if (!"movie".equals(s[2])) continue;
                JSONArray a = Plex.get("/library/sections/" + s[0] + "/country").optJSONArray("Directory");
                if (a != null) for (int i = 0; i < a.length(); i++) {
                    String t = a.getJSONObject(i).optString("title"), k = a.getJSONObject(i).optString("key");
                    if (!t.equalsIgnoreCase("Denmark") && !t.equalsIgnoreCase("Danmark")) continue;
                    px.addAll(Plex.items("/library/sections/" + s[0] + "/all?type=1&country=" + k.substring(k.lastIndexOf('=') + 1) + "&X-Plex-Container-Start=0&X-Plex-Container-Size=60", "Dansk film"));
                }
            }
        } catch (Exception e) { Remote.log("dansk kultur · Plex: " + e.getMessage()); }
        yt.addAll(DanishTV.pool("Kultur & historie"));
        yt.addAll(DanishTV.pool("Rejser & Danmark"));
        Collections.shuffle(px); Collections.shuffle(yt);
        for (int i = 0; out.size() < 40 && (i < px.size() || i < yt.size()); i++) { if (i < px.size()) out.add(px.get(i)); if (i < yt.size()) out.add(yt.get(i)); }
        Remote.log("dansk kultur: " + px.size() + " Plex-film · " + yt.size() + " videoer");
        return out;
    }

    // ---------------------------------------------------------------- where a saved title stands
    static final String[] STATUS = {"ikke startet", "i gang", "åbnet før"};
    static int status(Item it, Set<String> opened) { return Store.resumePos(it) > 0 || ("plex".equals(it.kind) && it.offset > 0) ? 1 : opened.contains(it.key()) ? 2 : 0; }

    /** Favourites and REC tapes in one list per status, Plex first, then archive, then YouTube. */
    static List<List<Item>> later() {
        List<List<Item>> l = new ArrayList<>();
        for (int i = 0; i < 3; i++) l.add(new ArrayList<>());
        Set<String> op = opened(), had = new HashSet<>();
        List<Item> all = new ArrayList<>(Store.favs()); all.addAll(Store.recs());
        for (Item it : all) if (!"live".equals(it.kind) && !"ytc".equals(it.kind) && had.add(it.key())) l.get(status(it, op)).add(it);
        for (List<Item> x : l) Collections.sort(x, (a, b) -> src(a) - src(b));
        return l;
    }
    static int src(Item it) { return "plex".equals(it.kind) ? 0 : "yt".equals(it.kind) ? 2 : 1; }
}
