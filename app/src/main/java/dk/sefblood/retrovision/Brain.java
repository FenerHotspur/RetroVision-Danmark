package dk.sefblood.retrovision;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * RetroVision's programming brain — rule-based and transparent, no AI service or account needed.
 *
 * Learning: minutes watched raise an item's tags (source, category/genre, channel, type), a zap within
 * 45 s lowers them, everything fades 3 % a day. Learning is kept twice: overall, and per part of the day
 * (morning / day / evening / night), so the evening can differ from the morning.
 *
 * Storage keys (SharedPreferences "rv", see Store) are stable since 1.15 and must never be renamed:
 * brain_taste, brain_block, brain_pin, brain_dead, brain_log. Everything is cached in memory and
 * written back on change, so picking a title costs no JSON parsing.
 *
 * Failing sources are put on a cooldown (6 h, then 24 h, then 7 days; 30 days for videos YouTube says are
 * removed) and come back by themselves — a temporary outage never removes a healthy source for good.
 */
public final class Brain {
    static final String TASTE = "brain_taste", BLOCK = "brain_block", PIN = "brain_pin", DEAD = "brain_dead", LOG = "brain_log";
    public static final String[][] THEMES = {
            // id, name, Plex genre words, YouTube discovery categories, TOP 100 category
            {"komedie", "Komedie", "comedy,komedie,humor", "fun", "comedy"},
            {"dokumentar", "Dokumentar & viden", "documentary,dokumentar,history,historie,biography", "doc", "news"},
            {"spaending", "Spænding & krimi", "thriller,action,crime,krimi,mystery,adventure", "", ""},
            {"familie", "Familie & animation", "family,familie,animation,children,kids", "", "ent"},
            {"musik", "Musik", "music,musical,musik", "music", "music"},
            {"danmark", "Danmark i dag", "", "trend,cph,life,vlog,new", "vlog"},
            {"scifi", "Sci-fi & gys", "science fiction,sci-fi,fantasy,horror,gyser", "tech", "gaming"},
    };

    // ---------------------------------------------------------------- in-memory copies of the stored objects
    static final Map<String, JSONObject> mem = new HashMap<>();

    static synchronized JSONObject get(String k) {
        JSONObject o = mem.get(k);
        if (o == null) { o = Store.obj(k); mem.put(k, o); }
        return o;
    }

    static synchronized void save(String k) { Store.put(k, get(k)); }

    // ---------------------------------------------------------------- tags & taste
    static String daypart() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h >= 6 && h < 12 ? "morgen" : h >= 12 && h < 18 ? "dag" : h >= 18 ? "aften" : "nat";
    }

    static List<String> tags(Item it) {
        List<String> t = new ArrayList<>();
        if (it == null) return t;
        String src = "yt".equals(it.kind) ? "yt" : "plex".equals(it.kind) ? "plex" : "live".equals(it.kind) ? "live" : "rv";
        t.add("src:" + src);
        if ("yt".equals(it.kind)) {
            if (!it.group.isEmpty()) t.add("cat:" + it.group.toLowerCase(Locale.ROOT));
            if (!it.genre.isEmpty()) t.add("ch:" + it.genre);
        } else if (!it.genre.isEmpty()) {
            for (String g : it.genre.split(",\\s*")) if (!g.isEmpty()) t.add("cat:" + g.trim().toLowerCase(Locale.ROOT));
        }
        if (!it.plexType.isEmpty()) t.add("type:" + it.plexType);
        return t;
    }

    static void decay(JSONObject o) {
        long day = System.currentTimeMillis() / 86_400_000L, last = o.optLong("_day", day);
        if (day > last) {                                                  // slow forgetting: 3 % a day
            double f = Math.pow(0.97, day - last);
            List<String> ks = new ArrayList<>();
            for (Iterator<String> k = o.keys(); k.hasNext(); ) ks.add(k.next());
            for (String n : ks) if (!n.startsWith("_")) try { o.put(n, o.optDouble(n, 0) * f); } catch (Exception ignored) { }
        }
        try { o.put("_day", day); } catch (Exception ignored) { }
    }

    /** Called when a segment ends, is zapped away or the viewer leaves: minutes raise its tags, a quick zap lowers them. */
    public static synchronized void watched(Item it, long ms) {
        if (it == null || ms < 3000) return;
        JSONObject o = get(TASTE);
        decay(o);
        boolean skip = ms < 45_000;
        double d = skip ? -0.6 : Math.min(ms / 60_000.0, 30);
        String dp = "@" + daypart() + ":";
        try {
            for (String t : tags(it)) {
                o.put(t, Math.max(-10, Math.min(400, o.optDouble(t, 0) + d)));
                if (!t.startsWith("type:")) o.put(dp + t, Math.max(-10, Math.min(400, o.optDouble(dp + t, 0) + d)));   // time of day
            }
            o.put("_n", o.optInt("_n") + 1);
        } catch (Exception ignored) { }
        save(TASTE);
        Stats.watched(it, ms, skip);
        recentSeries(it);
        if (!skip) Store.pushHistory(it);
        if (skip) log("zappet væk efter " + ms / 1000 + " s: " + it.title);
    }

    // ---------------------------------------------------------------- variety: no same series/channel back to back
    static final ArrayDeque<String> lastSeries = new ArrayDeque<>();

    static String series(Item it) {
        if ("yt".equals(it.kind)) return "ch:" + (it.genre.isEmpty() ? it.studio : it.genre);
        if ("episode".equals(it.plexType)) return "show:" + it.title;
        return it.key();
    }

    static synchronized void recentSeries(Item it) {
        String s = series(it);
        lastSeries.remove(s);
        lastSeries.addFirst(s);
        while (lastSeries.size() > 6) lastSeries.removeLast();
    }

    /** How much Endless TV should favour this item: 0 = never (blocked or cooling down). */
    public static synchronized double weight(Item it) {
        if (it == null || blocked(it) || cooling(it)) return 0;
        JSONObject o = get(TASTE);
        String dp = "@" + daypart() + ":";
        double s = 0;
        for (String t : tags(it)) s += o.optDouble(t, 0) + 1.5 * o.optDouble(dp + t, 0);
        double w = Math.max(0.35, Math.min(4, 1 + s / 40.0));
        if (lastSeries.contains(series(it))) w *= 0.12;                    // same show / channel as just now: rarely
        return pinned(it) ? w * 3 : w;
    }

    /** Source weight for channel 499 (Plex / YouTube / live / RetroVision), nudged by taste, kept in a sane band. */
    public static synchronized float srcWeight(String src, float base) {
        JSONObject o = get(TASTE);
        double s = o.optDouble("src:" + src, 0) + 1.5 * o.optDouble("@" + daypart() + ":src:" + src, 0);
        return (float) (base * Math.max(0.5, Math.min(2, 1 + s / 160.0)));
    }

    /** Plain-language reason for a choice, shown on the station ident and in the programme preview. */
    public static synchronized String why(Item it) {
        if (it == null) return "";
        if (pinned(it)) return "Fastgjort af dig";
        JSONObject o = get(TASTE);
        String dp = "@" + daypart() + ":";
        String best = null; double bv = 8; boolean timed = false;
        for (String t : tags(it)) {
            if (t.startsWith("src:") || t.startsWith("type:")) continue;
            if (o.optDouble(dp + t, 0) > bv) { bv = o.optDouble(dp + t, 0); best = t; timed = true; }
            else if (o.optDouble(t, 0) > bv) { bv = o.optDouble(t, 0); best = t; timed = false; }
        }
        if (best != null) {
            String n = best.substring(best.indexOf(':') + 1);
            if (best.startsWith("ch:")) n = it.studio.isEmpty() ? "denne kanal" : it.studio;
            return "Fordi du ofte ser " + n + (timed ? " om " + daypart() + "en" : "");
        }
        return "yt".equals(it.kind) ? "Ny opdagelse fra dansk YouTube" : "plex".equals(it.kind) ? "Fra din Plex · ikke vist for nylig" : "Tilfældigt valgt · ikke vist for nylig";
    }

    // ---------------------------------------------------------------- block / pin
    static String bkey(Item it) {
        if ("ytc".equals(it.kind)) return "ch:" + it.id;
        if ("yt".equals(it.kind) && !it.genre.isEmpty()) return "ch:" + it.genre;
        return it.key();
    }
    public static synchronized boolean blocked(Item it) { JSONObject b = get(BLOCK); return b.has(bkey(it)) || b.has(it.key()); }
    public static synchronized boolean pinned(Item it) { JSONObject b = get(PIN); return b.has(bkey(it)) || b.has(it.key()); }

    public static synchronized boolean toggle(String which, Item it) {
        JSONObject b = get(which);
        String k = bkey(it);
        boolean on = !b.has(k);
        try { if (on) b.put(k, it.title + (("ytc".equals(it.kind) || "yt".equals(it.kind)) && !it.studio.isEmpty() ? " · " + it.studio : "")); else b.remove(k); } catch (Exception ignored) { }
        save(which);
        log((on ? (BLOCK.equals(which) ? "blokeret: " : "fastgjort: ") : (BLOCK.equals(which) ? "blokering fjernet: " : "fastgørelse fjernet: ")) + it.title);
        return on;
    }

    // ---------------------------------------------------------------- failing sources: cooldown, never forever
    /** True while a failing title rests. Entries from 1.15 (a bare time stamp) count as one old strike. */
    public static synchronized boolean cooling(Item it) {
        Object v = get(DEAD).opt(it.key());
        if (v == null) return false;
        long until = v instanceof JSONObject ? ((JSONObject) v).optLong("u") : ((Number) v).longValue() + 6 * 3_600_000L;
        return System.currentTimeMillis() < until;
    }

    /**
     * A title failed. permanentish = YouTube says removed/private/not embeddable (rests 30 days).
     * Otherwise it rests 6 h, 24 h, then 7 days on repeated failures, and returns after that.
     */
    public static synchronized void markFailed(Item it, String why, boolean permanentish) {
        if (it == null) return;
        JSONObject d = get(DEAD);
        JSONObject e = d.optJSONObject(it.key());
        int strikes = e == null ? 0 : e.optInt("s");
        if (e != null && System.currentTimeMillis() - e.optLong("at") > 14L * 86_400_000L) strikes = 0;   // old history forgiven
        strikes++;
        long rest = permanentish ? 30L * 86_400_000L : strikes == 1 ? 6 * 3_600_000L : strikes == 2 ? 24 * 3_600_000L : 7L * 86_400_000L;
        try {
            d.put(it.key(), new JSONObject().put("u", System.currentTimeMillis() + rest).put("s", strikes).put("r", why).put("at", System.currentTimeMillis()).put("t", it.title));
            prune(d);
        } catch (Exception ignored) { }
        save(DEAD);
        log("hviler " + (rest / 3_600_000L >= 48 ? rest / 86_400_000L + " dage" : rest / 3_600_000L + " t") + " (" + why + "): " + it.title);
    }

    /** Played fine: forget its failures. */
    public static synchronized void markOk(Item it) {
        if (it == null) return;
        JSONObject d = get(DEAD);
        if (d.has(it.key())) { d.remove(it.key()); save(DEAD); }
    }

    static void prune(JSONObject d) {                                       // expired entries go, at most 500 kept
        long now = System.currentTimeMillis();
        List<String> ks = new ArrayList<>();
        for (Iterator<String> k = d.keys(); k.hasNext(); ) ks.add(k.next());
        for (String k : ks) {
            Object v = d.opt(k);
            long until = v instanceof JSONObject ? ((JSONObject) v).optLong("u") : 0;
            if (until < now - 14L * 86_400_000L) d.remove(k);
        }
        while (d.length() > 500) { Iterator<String> k = d.keys(); if (k.hasNext()) { d.remove(k.next()); } else break; }
    }

    public static synchronized int resting() {
        int n = 0;
        JSONObject d = get(DEAD);
        for (Iterator<String> k = d.keys(); k.hasNext(); ) { Object v = d.opt(k.next()); if (v instanceof JSONObject && ((JSONObject) v).optLong("u") > System.currentTimeMillis()) n++; }
        return n;
    }

    public static synchronized int count(String which) { return DEAD.equals(which) ? resting() : get(which).length(); }
    public static synchronized void clear(String which) { mem.put(which, new JSONObject()); save(which); log("ryddet: " + which.replace("brain_", "")); }

    // ---------------------------------------------------------------- log
    public static synchronized void log(String s) {
        JSONArray a = Store.arr(LOG), b = new JSONArray();
        b.put(new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date()) + "  " + s);
        for (int i = 0; i < a.length() && b.length() < 150; i++) b.put(a.optString(i));
        Store.put(LOG, b);
        Remote.log("BRAIN " + s);
    }

    public static String logText(int n) {
        JSONArray a = Store.arr(LOG);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length() && i < n; i++) sb.append(a.optString(i)).append('\n');
        return sb.length() == 0 ? "Ingen aktivitet endnu." : sb.toString();
    }

    // ---------------------------------------------------------------- themed channels
    public static List<Item> themeChannels() {
        List<Item> l = new ArrayList<>();
        for (int i = 0; i < THEMES.length; i++) {
            Item c = DanishTV.chan("theme:" + THEMES[i][0], "∞ " + THEMES[i][1], 490 + i, "Plex + dansk YouTube · fornyes løbende efter din smag", "");
            c.group = "RETROVISION ∞";
            l.add(c);
        }
        return l;
    }

    static final Map<String, List<Item>> themeCache = new HashMap<>();
    static final Map<String, Long> themeAt = new HashMap<>();

    /**
     * Pool for a themed channel, rebuilt every 30 minutes: Plex titles with matching genres, the matching
     * Danish YouTube shelves (refreshed by YtApi every few hours) and the newest videos of six of the
     * theme's TOP 100 channels — a different six each time, so the programming keeps moving.
     */
    public static List<Item> themePool(Context c, String id) throws Exception {
        synchronized (themeCache) {
            Long at = themeAt.get(id);
            List<Item> hit = themeCache.get(id);
            if (hit != null && at != null && System.currentTimeMillis() - at < 30 * 60_000L) return hit;
        }
        String[] th = null;
        for (String[] t : THEMES) if (t[0].equals(id)) th = t;
        if (th == null) throw new Exception("Ukendt tema");
        List<Item> pool = new ArrayList<>();
        if (!th[2].isEmpty()) {
            String[] words = th[2].split(",");
            for (Item it : Endless.plexIndex(c)) {
                String g = it.genre.toLowerCase(Locale.ROOT);
                for (String w : words) if (!g.isEmpty() && g.contains(w)) { pool.add(it); break; }
            }
        }
        if (YtApi.on() && !th[3].isEmpty()) for (String cat : th[3].split(",")) try { pool.addAll(YtApi.list(cat)); } catch (Exception ignored) { }
        if (!th[4].isEmpty()) {
            List<Item> chans = new ArrayList<>();
            for (Item t : Top100.cached()) if (th[4].equals(t.genre)) chans.add(t);
            Collections.shuffle(chans);
            for (int i = 0; i < chans.size() && i < 6; i++) try { pool.addAll(DanishTV.feed(chans.get(i).id, th[1])); } catch (Exception ignored) { }
        }
        synchronized (themeCache) { themeCache.put(id, pool); themeAt.put(id, System.currentTimeMillis()); }
        return pool;
    }

    // ---------------------------------------------------------------- insight texts (all from stored data)
    public static synchronized String tasteText(int n) {
        JSONObject o = get(TASTE);
        TreeMap<Double, String> m = new TreeMap<>(Collections.reverseOrder());
        for (Iterator<String> k = o.keys(); k.hasNext(); ) {
            String t = k.next();
            if (t.startsWith("cat:") && o.optDouble(t, 0) > 1) m.put(o.optDouble(t, 0) + Math.random() * 1e-6, t.substring(4));
        }
        if (m.isEmpty()) return "lærer stadig · se lidt TV, så tilpasser kanalerne sig";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<Double, String> e : m.entrySet()) { if (i++ >= n) break; sb.append(i == 1 ? "" : ", ").append(e.getValue()).append(" (").append(Math.round(e.getKey())).append(")"); }
        double p = o.optDouble("src:plex", 0), y = o.optDouble("src:yt", 0);
        if (p + y > 5) sb.append(" · Plex ").append(Math.round(100 * Math.max(0, p) / Math.max(1, Math.max(0, p) + Math.max(0, y)))).append(" % / YouTube ").append(Math.round(100 * Math.max(0, y) / Math.max(1, Math.max(0, p) + Math.max(0, y)))).append(" %");
        return sb.toString();
    }

    /** What each part of the day is mostly about, learned from viewing. */
    public static synchronized String daypartText() {
        JSONObject o = get(TASTE);
        StringBuilder sb = new StringBuilder();
        for (String dp : new String[]{"morgen", "dag", "aften", "nat"}) {
            String best = null; double bv = 2;
            for (Iterator<String> k = o.keys(); k.hasNext(); ) {
                String t = k.next();
                if (t.startsWith("@" + dp + ":cat:") && o.optDouble(t, 0) > bv) { bv = o.optDouble(t, 0); best = t.substring(("@" + dp + ":cat:").length()); }
            }
            sb.append(dp.toUpperCase(Locale.ROOT)).append(": ").append(best == null ? "intet mønster endnu" : best).append('\n');
        }
        return sb.toString();
    }

    public static synchronized String restingText(int n) {
        JSONObject d = get(DEAD);
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Iterator<String> k = d.keys(); k.hasNext() && i < n; ) {
            Object v = d.opt(k.next());
            if (!(v instanceof JSONObject)) continue;
            JSONObject e = (JSONObject) v;
            if (e.optLong("u") < System.currentTimeMillis()) continue;
            sb.append("· ").append(e.optString("t")).append(" — ").append(e.optString("r")).append(", tilbage ")
                    .append(new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(e.optLong("u")))).append('\n');
            i++;
        }
        return sb.length() == 0 ? "Ingen kilder hviler." : sb.toString();
    }
}
