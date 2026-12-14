package dk.sefblood.retrovision;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Endless TV: every segment is a new random film or episode (and, if wanted, a Danish YouTube video),
 * joined at a random point. Recently shown titles are avoided. The Plex index is scanned once and
 * kept on disk for 12 hours, so switching on is instant.
 */
public final class Endless {
    public static class Seg {
        public Item it;
        public boolean yt;
        public long seek, len;     // Plex: start position and length in ms
        public float frac;         // YouTube: where in the video to start (0 = beginning)
        public String src = "plex"; // plex | yt | live | rv
        public String why = "";     // the brain's reason for this choice
        public String url;          // ready-made stream address (live TV, RetroVision archive films)
    }

    static List<Item> m3u;

    /** The user's live TV channels (from the LIVE TV tab, or the playlist itself). */
    static List<Item> liveChannels() {
        List<Item> l = GuideActivity.live;
        if (l != null && !l.isEmpty()) return l;
        if (m3u == null) try { m3u = M3U.load(Store.m3u()); } catch (Exception e) { m3u = new ArrayList<>(); }
        return m3u;
    }

    static final long INDEX_TTL = 12 * 3_600_000L;
    static final Random R = new Random();
    static List<Item> plex;
    static long plexAt;
    static String plexFor = "";

    /** Every film and episode on the user's Plex (lightweight, cached in memory and on disk). */
    static synchronized List<Item> plexIndex(Context c) {
        if (!Plex.configured()) return new ArrayList<>();
        long now = System.currentTimeMillis();
        String base = Store.plexBase();
        if (plex != null && base.equals(plexFor) && now - plexAt < INDEX_TTL) return plex;
        File f = new File(c.getCacheDir(), "plex_index.json");
        try {
            if (f.exists() && now - f.lastModified() < INDEX_TTL) {
                byte[] b = new byte[(int) f.length()];
                try (FileInputStream in = new FileInputStream(f)) { int o = 0; while (o < b.length) { int r = in.read(b, o, b.length - o); if (r < 0) break; o += r; } }
                JSONObject o = new JSONObject(new String(b, StandardCharsets.UTF_8));
                if (base.equals(o.optString("base")) && o.optInt("v") >= 3) {
                    JSONArray a = o.getJSONArray("items");
                    List<Item> l = new ArrayList<>();
                    for (int i = 0; i < a.length(); i++) l.add(Item.fromJson(a.getJSONObject(i)));
                    if (!l.isEmpty()) { plex = l; plexAt = f.lastModified(); plexFor = base; return plex; }
                }
            }
        } catch (Exception ignored) { }
        List<Item> l = new ArrayList<>();
        try {
            for (String[] s : Plex.sections())
                if ("movie".equals(s[2]) || "show".equals(s[2])) try { for (Item it : PlexTV.pool(s[0], s[2])) { Item x = it.copy(); x.group = s[1]; l.add(x); } } catch (Exception ignored) { }
        } catch (Exception ignored) { }
        if (l.isEmpty()) {                                                   // server did not answer: keep using the last index, however old
            if (plex != null) return plex;
            try {
                if (f.exists()) {
                    JSONObject o = new JSONObject(new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
                    JSONArray a = o.getJSONArray("items");
                    for (int i = 0; i < a.length(); i++) l.add(Item.fromJson(a.getJSONObject(i)));
                    plex = l; plexAt = now - INDEX_TTL + 30 * 60_000L; plexFor = base;   // try the server again in 30 min
                }
            } catch (Exception ignored) { }
            return l;
        }
        plex = l; plexAt = now; plexFor = base;
        try {
            JSONArray a = new JSONArray();
            for (Item it : l) { JSONObject j = it.toJson(); j.remove("d"); a.put(j); }   // descriptions are not needed for TV
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(new JSONObject().put("base", base).put("v", 3).put("items", a).toString().getBytes(StandardCharsets.UTF_8)); }
        } catch (Exception ignored) { }
        return l;
    }

    /** Ask for a fresh index next time; the saved one is kept as a fallback, never deleted. */
    public static void forget(Context c) { plexAt = 0; new File(c.getCacheDir(), "plex_index.json").setLastModified(0); }

    /**
     * Next segment for a channel. mode: "all" (Plex, plus Danish YouTube when that is switched on),
     * "plex", "yt:all" or "yt:<theme>".
     */
    /** A single video chosen by the viewer; its channel carries on with similar ones after it. */
    public static volatile Item once;

    // ---------------------------------------------------------------- the programme plan
    // Each channel keeps a short plan of what it will send next. The preview shows exactly this plan, and the
    // player takes from it, so "what RetroVision intends to broadcast" is what it then broadcasts.
    static final Map<String, ArrayDeque<Seg>> plan = new HashMap<>();
    static final Map<String, Long> planAt = new HashMap<>();

    public static Seg next(Context c, String mode) throws Exception {
        synchronized (plan) {
            ArrayDeque<Seg> q = plan.get(mode);
            Long at = planAt.get(mode);
            if (q != null && at != null && System.currentTimeMillis() - at > 3 * 3_600_000L) q.clear();   // stale plan
            while (q != null && !q.isEmpty()) {
                Seg s = q.poll();
                if (s.it != null && !Brain.blocked(s.it) && !Brain.cooling(s.it)) return s;
            }
        }
        return fresh(c, mode);
    }

    static Seg fresh(Context c, String mode) throws Exception {
        Seg s = nextInner(c, mode);
        if (s != null && s.it != null) s.why = Brain.why(s.it);
        return s;
    }

    /** The next n planned segments of a channel (planned now if needed). Not for single-video modes. */
    public static List<Seg> preview(Context c, String mode, int n) {
        synchronized (plan) {
            ArrayDeque<Seg> q = plan.get(mode);
            Long at = planAt.get(mode);
            if (q == null || at == null || System.currentTimeMillis() - at > 3 * 3_600_000L) { q = new ArrayDeque<>(); plan.put(mode, q); planAt.put(mode, System.currentTimeMillis()); }
            for (int tries = 0; q.size() < n && tries < n * 2; tries++) try { Seg s = fresh(c, mode); if (s != null) q.add(s); } catch (Exception e) { break; }
            return new ArrayList<>(q);
        }
    }

    static Seg nextInner(Context c, String mode) throws Exception {
        if (mode.startsWith("theme:")) {                                    // a themed channel built from Plex + Danish YouTube
            List<Item> p = Brain.themePool(c, mode.substring(6));
            if (p.isEmpty()) throw new Exception("Intet indhold til dette tema endnu");
            Item it = pick(p);
            Seg s = "yt".equals(it.kind) ? ytSeg(it) : plexSeg(it);
            Store.pushRecent(it.key());
            return s;
        }
        boolean ytOnly = mode.startsWith("yt:");
        if (!ytOnly) return mixed(c);
        if (once != null) {                                                // the video picked in DK YOUTUBE, from the start
            Seg s = ytSeg(once); once = null;
            s.frac = 0; s.len = 6 * 3_600_000L;
            Store.pushRecent(s.it.key());
            return s;
        }
        if (mode.startsWith("yt:c:")) {                                     // one channel from TOP 100: its videos, whole, newest first
            String id = mode.substring(5);
            List<Item> f = DanishTV.feed(id, "TOP 100 DANSK");
            if (f.isEmpty()) throw new Exception("Kanalen svarer ikke lige nu");
            java.util.Set<String> seen = new java.util.HashSet<>(Store.recent());
            Item pickIt = f.get(0);
            for (Item x : f) if (!seen.contains(x.key())) { pickIt = x; break; }
            Seg s = ytSeg(pickIt); s.frac = 0; s.len = 6 * 3_600_000L;
            Store.pushRecent(s.it.key());
            return s;
        }
        if (mode.startsWith("yt:@")) {                                      // a discovery category
            Seg s = ytSeg(YtApi.pick(mode.substring(4)));
            Store.pushRecent(s.it.key());
            return s;
        }
        List<Item> yt = DanishTV.pool("yt:all".equals(mode) ? null : mode.substring(3));
        if (yt.isEmpty()) throw new Exception("DANISH TV kunne ikke hentes fra YouTube");
        Seg s = ytSeg(pick(yt));
        Item it = s.it;
        Store.pushRecent(it.key());
        return s;
    }

    static Seg ytSeg(Item it) {
        Seg s = new Seg();
        s.it = it; s.yt = true; s.src = "yt";
        s.frac = R.nextFloat() < 0.35f ? 0 : 0.05f + R.nextFloat() * 0.6f;
        s.len = (6 + R.nextInt(9)) * 60_000L;
        return s;
    }

    /** Channel 499: anything at all — Plex, DANISH TV, live TV or a RetroVision channel — at a random minute. */
    static Seg mixed(Context c) throws Exception {
        List<String> src = new ArrayList<>();
        List<Float> w = new ArrayList<>();
        List<Item> px = plexIndex(c);
        if (!px.isEmpty()) { src.add("plex"); w.add(Brain.srcWeight("plex", 0.45f)); }
        if (Store.flag("yt_mix", true)) { src.add("yt"); w.add(Brain.srcWeight("yt", 0.25f)); }
        if (Store.flag("tv_mix", true)) {
            if (!liveChannels().isEmpty()) { src.add("live"); w.add(0.15f); }
            if (Schedule.dayStart(System.currentTimeMillis()) >= 0) { src.add("rv"); w.add(0.15f); }
        }
        if (src.isEmpty()) throw new Exception("Log ind på Plex eller slå DANISH TV / Live TV til for at sende endeløst");
        Exception last = null;
        for (int tries = 0; tries < 6 && !src.isEmpty(); tries++) {
            float tot = 0;
            for (float f : w) tot += f;
            float r = R.nextFloat() * tot;
            int k = 0;
            while (k < w.size() - 1 && (r -= w.get(k)) > 0) k++;
            String which = src.get(k);
            try {
                Seg s = make(which, px);
                if (s != null) { Store.pushRecent(s.it.key()); return s; }
            } catch (Exception e) { last = e; }
            src.remove(k); w.remove(k);                                  // that source has nothing right now: try another
        }
        throw last != null ? last : new Exception("Ingen kilder svarer lige nu");
    }

    static Seg make(String which, List<Item> px) throws Exception {
        Seg s = new Seg();
        s.src = which;
        switch (which) {
            case "yt": {
                List<Item> yt = DanishTV.pool(null);
                yt.addAll(YtApi.cachedAll());
                return yt.isEmpty() ? null : ytSeg(pick(yt));
            }
            case "live": {
                Item ch = pick(liveChannels()).copy();
                s.it = ch; s.url = ch.url; s.seek = 0;
                s.len = (3 + R.nextInt(7)) * 60_000L;
                return s;
            }
            case "rv": {
                int n = R.nextInt(3);
                long now = System.currentTimeMillis();
                Schedule.Slot sl = Schedule.at(n, now);
                if (sl == null || !"arch".equals(sl.it.kind)) return null;
                Item it = sl.it.copy();
                it.group = "RV" + (n + 1) + " · " + Schedule.NAMES[n];
                s.it = it;
                s.url = Archive.resolve(it.id).url;
                s.seek = now - sl.start;
                s.len = Math.min(sl.end - now, (6 + R.nextInt(9)) * 60_000L);
                if (s.len < 60_000) return null;
                return s;
            }
            default: {
                if (px.isEmpty()) return null;
                Item it = pick(px);
                s.it = it;
                long d = it.duration;
                if ("episode".equals(it.plexType) && R.nextFloat() < 0.3f) { s.seek = 0; s.len = d; }
                else {
                    s.seek = (long) (d * (0.04 + R.nextDouble() * 0.76));
                    s.len = Math.min((7 + R.nextInt(16)) * 60_000L, Math.max(90_000, d - s.seek - 20_000));
                }
                return s;
            }
        }
    }

    /** Random title that has not been shown recently (the window shrinks for small libraries). */
    /** A fresh title from the pool, weighted by the brain (taste, pinned ×3; blocked and dead never). */
    static Item pick(List<Item> pool) {
        List<String> rec = Store.recent();
        int keep = Math.min(rec.size(), Math.max(0, pool.size() / 2));
        Set<String> avoid = new HashSet<>(rec.subList(0, keep));
        List<Item> cand = new ArrayList<>();
        List<Double> ws = new ArrayList<>();
        double tot = 0;
        for (int tries = 0; tries < 160 && cand.size() < 24; tries++) {
            Item it = pool.get(R.nextInt(pool.size()));
            if (avoid.contains(it.key()) || cand.contains(it)) continue;
            double w = Brain.weight(it);
            if (w <= 0) continue;
            cand.add(it); ws.add(w); tot += w;
        }
        if (cand.isEmpty()) {
            for (Item it : pool) if (Brain.weight(it) > 0) { cand.add(it); ws.add(1.0); tot += 1; }
            if (cand.isEmpty()) return pool.get(R.nextInt(pool.size()));
        }
        double r = R.nextDouble() * tot;
        for (int i = 0; i < cand.size(); i++) { r -= ws.get(i); if (r <= 0) return cand.get(i); }
        return cand.get(cand.size() - 1);
    }

    /** Plex title as a segment: a whole episode now and then, otherwise a random stretch. */
    static Seg plexSeg(Item it) {
        Seg s = new Seg();
        s.src = "plex"; s.it = it;
        long d = it.duration;
        if ("episode".equals(it.plexType) && R.nextFloat() < 0.3f) { s.seek = 0; s.len = d; }
        else {
            s.seek = (long) (d * (0.04 + R.nextDouble() * 0.76));
            s.len = Math.min((7 + R.nextInt(16)) * 60_000L, Math.max(90_000, d - s.seek - 20_000));
        }
        return s;
    }

    public static Item channel() {
        Item c = new Item();
        c.kind = "inf"; c.id = "all"; c.title = "RetroVision ∞"; c.num = 499; c.group = "Endeløs TV";
        c.sub = "Endeløs TV · tilfældige film og afsnit, midt i det hele";
        return c;
    }
}
