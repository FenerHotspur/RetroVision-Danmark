package dk.sefblood.retrovision;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * RetroVision's programming brain. Rule-based and transparent, no paid AI service:
 * it learns from what is watched (and what is zapped away within 45 s), weights Endless TV by that taste,
 * honours blocked and pinned titles/channels, keeps dead sources out, runs a daily refresh
 * and writes a daily briefing and an activity log. Every choice can be explained.
 */
public final class Brain {
    static final String TASTE = "brain_taste", BLOCK = "brain_block", PIN = "brain_pin", DEAD = "brain_dead", LOG = "brain_log";
    public static final String[][] THEMES = {
            // id, name, Plex genre words, YouTube discovery categories, TOP 100 category
            {"komedie", "Komedie", "comedy,komedie,humor", "fun", "comedy"},
            {"dokumentar", "Dokumentar & viden", "documentary,dokumentar,history,historie,biography", "doc", "news"},
            {"spaending", "Spænding & krimi", "thriller,action,crime,krimi,mystery,adventure", "", ""},
            {"familie", "Familie & animation", "family,familie,animation,children,kids", "", ""},
            {"musik", "Musik", "music,musical,musik", "music", "music"},
            {"danmark", "Danmark i dag", "", "trend,cph,life,vlog", "vlog"},
            {"scifi", "Sci-fi & gys", "science fiction,sci-fi,fantasy,horror,gyser", "tech", "gaming"},
    };

    // ---------------------------------------------------------------- tags & taste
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

    static synchronized JSONObject taste() {
        JSONObject o = Store.obj(TASTE);
        long day = System.currentTimeMillis() / 86_400_000L, last = o.optLong("_day", day);
        if (day > last) {                                                 // slow forgetting: 3 % a day
            double f = Math.pow(0.97, day - last);
            for (Iterator<String> k = o.keys(); k.hasNext(); ) { String n = k.next(); if (!n.startsWith("_")) try { o.put(n, o.optDouble(n) * f); } catch (Exception ignored) { } }
        }
        try { o.put("_day", day); } catch (Exception ignored) { }
        return o;
    }

    /** Called when a segment ends or is zapped away: minutes watched raise its tags, a quick zap lowers them. */
    public static synchronized void watched(Item it, long ms) {
        if (it == null || ms < 3000) return;
        JSONObject o = taste();
        double d = ms < 45_000 ? -0.6 : Math.min(ms / 60_000.0, 30);
        try {
            for (String t : tags(it)) o.put(t, Math.max(-10, Math.min(400, o.optDouble(t) + d)));
            o.put("_n", o.optInt("_n") + 1);
        } catch (Exception ignored) { }
        Store.put(TASTE, o);
        if (ms < 45_000) log("zappet væk efter " + ms / 1000 + " s: " + it.title);
    }

    /** How much Endless TV should favour this item: 0 = never (blocked or dead). */
    public static double weight(Item it) {
        if (it == null || blocked(it) || dead(it)) return 0;
        JSONObject o = Store.obj(TASTE);
        double s = 0;
        for (String t : tags(it)) s += o.optDouble(t);
        double w = Math.max(0.35, Math.min(4, 1 + s / 40.0));
        return pinned(it) ? w * 3 : w;
    }

    /** Source weight for channel 499 (Plex / YouTube / live / RetroVision), nudged by taste. */
    public static float srcWeight(String src, float base) {
        double s = Store.obj(TASTE).optDouble("src:" + src);
        return (float) (base * Math.max(0.5, Math.min(2, 1 + s / 120.0)));
    }

    /** Plain-language reason for a choice, shown on the station ident. */
    public static String why(Item it) {
        if (it == null) return "";
        if (pinned(it)) return "Fastgjort af dig";
        JSONObject o = Store.obj(TASTE);
        String best = null; double bv = 8;
        for (String t : tags(it)) if (!t.startsWith("src:") && !t.startsWith("type:") && o.optDouble(t) > bv) { bv = o.optDouble(t); best = t; }
        if (best != null) {
            String n = best.substring(best.indexOf(':') + 1);
            if (best.startsWith("ch:")) n = it.studio.isEmpty() ? "denne kanal" : it.studio;
            return "Fordi du ofte ser " + n;
        }
        return "yt".equals(it.kind) ? "Ny opdagelse fra dansk YouTube" : "plex".equals(it.kind) ? "Fra din Plex · ikke vist for nylig" : "Tilfældigt valgt · ikke vist for nylig";
    }

    // ---------------------------------------------------------------- block / pin / dead
    static String bkey(Item it) {
        if ("ytc".equals(it.kind)) return "ch:" + it.id;
        if ("yt".equals(it.kind) && !it.genre.isEmpty()) return "ch:" + it.genre;
        return it.key();
    }
    public static boolean blocked(Item it) { JSONObject b = Store.obj(BLOCK); return b.has(bkey(it)) || b.has(it.key()); }
    public static boolean pinned(Item it) { JSONObject b = Store.obj(PIN); return b.has(bkey(it)) || b.has(it.key()); }
    public static boolean dead(Item it) { return Store.obj(DEAD).has(it.key()); }

    public static boolean toggle(String which, Item it) {
        JSONObject b = Store.obj(which);
        String k = bkey(it);
        boolean on = !b.has(k);
        try { if (on) b.put(k, it.title + (("ytc".equals(it.kind) || "yt".equals(it.kind)) && !it.studio.isEmpty() ? " · " + it.studio : "")); else b.remove(k); } catch (Exception ignored) { }
        Store.put(which, b);
        log((on ? (BLOCK.equals(which) ? "blokeret: " : "fastgjort: ") : (BLOCK.equals(which) ? "blokering fjernet: " : "fastgørelse fjernet: ")) + it.title);
        return on;
    }

    public static void markDead(Item it, String why) {
        if (it == null) return;
        JSONObject d = Store.obj(DEAD);
        try {
            d.put(it.key(), System.currentTimeMillis());
            if (d.length() > 500) { Iterator<String> k = d.keys(); if (k.hasNext()) d.remove(k.next()); }
        } catch (Exception ignored) { }
        Store.put(DEAD, d);
        log("fjernet (" + why + "): " + it.title);
    }

    public static int count(String which) { return Store.obj(which).length(); }
    public static void clear(String which) { Store.put(which, new JSONObject()); log("ryddet: " + which.replace("brain_", "")); }

    // ---------------------------------------------------------------- log
    public static synchronized void log(String s) {
        JSONArray a = Store.arr(LOG), b = new JSONArray();
        b.put(new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date()) + "  " + s);
        for (int i = 0; i < a.length() && b.length() < 120; i++) b.put(a.optString(i));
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
            Item c = DanishTV.chan("theme:" + THEMES[i][0], "∞ " + THEMES[i][1], 490 + i, "Plex + dansk YouTube · vælges efter din smag", "");
            c.group = "RETROVISION ∞";
            l.add(c);
        }
        return l;
    }

    /** Pool for a themed channel: Plex titles with matching genres plus the matching Danish YouTube shelves. */
    public static List<Item> themePool(Context c, String id) throws Exception {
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
        return pool;
    }

    // ---------------------------------------------------------------- daily operations
    static volatile boolean running;

    /** Once a day (checked whenever the app opens): refresh Trending, the Top 100 (weekly) and Plex; write the briefing. */
    public static void maybeDaily(Context c) {
        long last = Long.parseLong(Store.s("brain_daily", "0"));
        if (running || System.currentTimeMillis() - last < 20 * 3_600_000L) return;
        running = true;
        Net.IO.execute(() -> {
            try {
                log("daglig kørsel startet");
                Endless.forget(c);                                         // fresh Plex index (new titles in)
                int px = 0;
                try { px = Endless.plexIndex(c).size(); } catch (Exception e) { log("Plex svarer ikke: " + e.getMessage()); }
                if (YtApi.on()) {
                    YtApi.mem.remove("trend");
                    if (YtApi.dir != null) new java.io.File(YtApi.dir, "ytapi_trend.json").delete();
                    try { YtApi.list("trend"); } catch (Exception e) { log("Trending DK fejlede: " + e.getMessage()); }
                    try { Top100.get(); } catch (Exception e) { log("TOP 100 fejlede: " + e.getMessage()); }
                }
                Store.put("brain_brief", briefing(c));
                Store.put("brain_daily", String.valueOf(System.currentTimeMillis()));
                log("daglig kørsel færdig · Plex-titler: " + px + " · " + Top100.status);
            } catch (Exception e) { log("daglig kørsel fejl: " + e.getMessage()); }
            running = false;
        });
    }

    public static void runNow(Context c) { Store.put("brain_daily", "0"); maybeDaily(c); }

    /** The daily briefing: what is new, what is trending, what the brain has learned, what is missing. */
    public static String briefing(Context c) {
        StringBuilder b = new StringBuilder();
        b.append("DAGENS BRIEFING · ").append(new SimpleDateFormat("EEEE d. MMMM HH:mm", new Locale("da", "DK")).format(new Date())).append("\n\n");
        if (Plex.configured()) {
            try {
                List<Item> nw = Plex.items("/library/recentlyAdded?X-Plex-Container-Start=0&X-Plex-Container-Size=6", "Nyt", false);
                b.append("NYT PÅ PLEX: ");
                if (nw.isEmpty()) b.append("intet nyt");
                for (int i = 0; i < nw.size(); i++) b.append(i == 0 ? "" : ", ").append(nw.get(i).title);
                b.append("\n");
            } catch (Exception e) { b.append("PLEX: svarer ikke\n"); }
        }
        List<Item> tr = YtApi.mem.get("trend");
        if (tr != null && !tr.isEmpty()) {
            b.append("TRENDING DK: ");
            for (int i = 0; i < Math.min(3, tr.size()); i++) b.append(i == 0 ? "" : " · ").append(tr.get(i).title).append(" (").append(tr.get(i).studio).append(")");
            b.append("\n");
        }
        b.append("TOP 100: ").append(Top100.status).append(" · opdagede kanaler: ").append(Store.found().size()).append("\n");
        b.append("DIN SMAG: ").append(tasteText(4)).append("\n");
        List<String> miss = new ArrayList<>();
        for (String[] cat : Top100.CATS) { int n = 0; for (Item it : Top100.cached()) if (cat[0].equals(it.genre)) n++; if (n < 3) miss.add(cat[1]); }
        if (!miss.isEmpty()) b.append("MANGLER INDHOLD: ").append(String.join(", ", miss)).append(" · tilføj kanaler under DK YOUTUBE\n");
        b.append("FJERNEDE KILDER: ").append(count(DEAD)).append(" · BLOKERET: ").append(count(BLOCK)).append(" · FASTGJORT: ").append(count(PIN));
        return b.toString();
    }

    public static String tasteText(int n) {
        JSONObject o = Store.obj(TASTE);
        TreeMap<Double, String> m = new TreeMap<>(Collections.reverseOrder());
        for (Iterator<String> k = o.keys(); k.hasNext(); ) {
            String t = k.next();
            if (t.startsWith("cat:") && o.optDouble(t) > 1) m.put(o.optDouble(t) + Math.random() * 1e-6, t.substring(4));
        }
        if (m.isEmpty()) return "lærer stadig · se lidt TV, så tilpasser kanalerne sig";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<Double, String> e : m.entrySet()) { if (i++ >= n) break; sb.append(i == 1 ? "" : ", ").append(e.getValue()).append(" (").append(Math.round(e.getKey())).append(" min)"); }
        double p = o.optDouble("src:plex"), y = o.optDouble("src:yt");
        if (p + y > 5) sb.append(" · Plex ").append(Math.round(100 * p / (p + y))).append(" % / YouTube ").append(Math.round(100 * y / (p + y))).append(" %");
        return sb.toString();
    }

    public static String health() {
        StringBuilder b = new StringBuilder();
        boolean plexOk = false;
        if (Plex.configured()) try { plexOk = !Plex.sections().isEmpty(); } catch (Exception ignored) { }
        b.append("PLEX: ").append(!Plex.configured() ? "ikke forbundet" : plexOk ? "OK" : "SVARER IKKE").append("\n");
        b.append("YOUTUBE-NØGLE: ").append(YtApi.on() ? "aktiv" : "mangler").append(" · kategorier i hukommelsen: ").append(YtApi.mem.size()).append("\n");
        b.append("TOP 100: ").append(Top100.status).append("\n");
        b.append("DANISH TV-KANALER: ").append(DanishTV.sources().size()).append("\n");
        long last = Long.parseLong(Store.s("brain_daily", "0"));
        b.append("SIDSTE DAGLIGE KØRSEL: ").append(last == 0 ? "aldrig" : new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(last))).append(running ? " · kører nu" : "").append("\n");
        b.append("FJERNEDE KILDER: ").append(count(DEAD)).append(" · BLOKERET: ").append(count(BLOCK)).append(" · FASTGJORT: ").append(count(PIN)).append("\n\n");
        b.append("SENESTE AKTIVITET:\n").append(logText(8));
        return b.toString();
    }
}
