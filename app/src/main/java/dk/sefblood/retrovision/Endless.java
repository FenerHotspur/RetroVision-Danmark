package dk.sefblood.retrovision;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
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
                if (base.equals(o.optString("base"))) {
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
        if (l.isEmpty()) return l;
        plex = l; plexAt = now; plexFor = base;
        try {
            JSONArray a = new JSONArray();
            for (Item it : l) { JSONObject j = it.toJson(); j.remove("d"); a.put(j); }   // descriptions are not needed for TV
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(new JSONObject().put("base", base).put("items", a).toString().getBytes(StandardCharsets.UTF_8)); }
        } catch (Exception ignored) { }
        return l;
    }

    public static void forget(Context c) { plex = null; new File(c.getCacheDir(), "plex_index.json").delete(); }

    /**
     * Next segment for a channel. mode: "all" (Plex, plus Danish YouTube when that is switched on),
     * "plex", "yt:all" or "yt:<theme>".
     */
    public static Seg next(Context c, String mode) throws Exception {
        boolean ytOnly = mode.startsWith("yt:");
        List<Item> px = ytOnly ? new ArrayList<>() : plexIndex(c);
        List<Item> yt = new ArrayList<>();
        if (ytOnly) yt = DanishTV.pool("yt:all".equals(mode) ? null : mode.substring(3));
        else if ("all".equals(mode) && Store.flag("yt_mix", true) && !Store.kid()) yt = DanishTV.pool(null);
        if (px.isEmpty() && yt.isEmpty())
            throw new Exception(ytOnly ? "DANISH TV kunne ikke hentes fra YouTube" : "Log ind på Plex (eller slå DANISH TV til) for at sende endeløst");
        boolean pickYt = px.isEmpty() || (!yt.isEmpty() && R.nextFloat() < 0.3f);
        Item it = pick(pickYt ? yt : px);
        Seg s = new Seg();
        s.it = it;
        s.yt = pickYt;
        if (pickYt) {
            s.frac = R.nextFloat() < 0.35f ? 0 : 0.05f + R.nextFloat() * 0.6f;
            s.len = (6 + R.nextInt(9)) * 60_000L;
        } else {
            long d = it.duration;
            boolean episode = "episode".equals(it.plexType);
            if (episode && R.nextFloat() < 0.3f) { s.seek = 0; s.len = d; }          // now and then a whole episode
            else {
                s.seek = (long) (d * (0.04 + R.nextDouble() * 0.76));
                s.len = (7 + R.nextInt(16)) * 60_000L;
                s.len = Math.min(s.len, Math.max(90_000, d - s.seek - 20_000));
            }
        }
        Store.pushRecent(it.key());
        return s;
    }

    /** Random title that has not been shown recently (the window shrinks for small libraries). */
    static Item pick(List<Item> pool) {
        List<String> rec = Store.recent();
        int keep = Math.min(rec.size(), Math.max(0, pool.size() / 2));
        Set<String> avoid = new HashSet<>(rec.subList(0, keep));
        for (int tries = 0; tries < 40; tries++) {
            Item it = pool.get(R.nextInt(pool.size()));
            if (!avoid.contains(it.key())) return it;
        }
        List<Item> fresh = new ArrayList<>();
        for (Item it : pool) if (!avoid.contains(it.key())) fresh.add(it);
        return (fresh.isEmpty() ? pool : fresh).get(R.nextInt(fresh.isEmpty() ? pool.size() : fresh.size()));
    }

    public static Item channel() {
        Item c = new Item();
        c.kind = "inf"; c.id = "all"; c.title = "RetroVision ∞"; c.num = 499; c.group = "Endeløs TV";
        c.sub = "Endeløs TV · tilfældige film og afsnit, midt i det hele";
        return c;
    }
}
