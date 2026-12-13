package dk.sefblood.retrovision;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The user's Plex libraries as live TV channels, 24 hours a day.
 * Every film and TV library is a channel with its own deterministic programme, so tuning in
 * always lands in the middle of whatever is "on". "Plex Zap" plays random minutes from random films.
 */
public final class PlexTV {
    public static final String MIX = "px:mix";
    static final long DAY = 24L * 3_600_000L;
    static final Map<String, List<Item>> pools = Collections.synchronizedMap(new HashMap<>());
    static final Map<String, List<Schedule.Slot>> days = Collections.synchronizedMap(new HashMap<>());
    static final List<Item> chans = Collections.synchronizedList(new ArrayList<>());

    /** All Plex channels, with what is on right now as their picture and subtitle. */
    public static List<Item> channels() throws Exception {
        List<Item> out = new ArrayList<>();
        int n = 501;
        boolean films = false;
        for (String[] s : Plex.sections()) {
            if (!"movie".equals(s[2]) && !"show".equals(s[2])) continue;
            films |= "movie".equals(s[2]);
            Item c = new Item();
            c.kind = "pxch"; c.id = "px:" + s[0] + ":" + s[2]; c.title = "Plex " + s[1]; c.num = n++;
            c.group = "Plex-kanaler";
            out.add(c);
        }
        if (films) {
            Item z = new Item();
            z.kind = "pxch"; z.id = MIX; z.title = "Plex Zap"; z.num = 500; z.group = "Plex-kanaler";
            out.add(0, z);
        }
        long now = System.currentTimeMillis();
        for (Item c : out) {
            try {
                Schedule.Slot s = at(c.id, now);
                if (s != null) { c.sub = "Nu: " + s.it.title; c.img = s.it.art.isEmpty() ? s.it.img : s.it.art; c.desc = s.it.desc; }
            } catch (Exception e) { c.sub = "Biblioteket er tomt"; }
            if (c.sub.isEmpty()) c.sub = MIX.equals(c.id) ? "Tilfældige minutter fra dine film" : "Døgnet rundt";
        }
        chans.clear(); chans.addAll(out);
        return out;
    }

    public static List<Item> known() { synchronized (chans) { return new ArrayList<>(chans); } }

    /** Titles of one library (cached for the session): films, or every episode of a TV library. */
    static List<Item> pool(String key, String type) throws Exception {
        String k = key + ":" + type;
        List<Item> p = pools.get(k);
        if (p != null) return p;
        String path = "/library/sections/" + key + "/all?type=" + ("show".equals(type) ? 4 : 1) + "&sort=titleSort&X-Plex-Container-Start=0&X-Plex-Container-Size=" + ("show".equals(type) ? 800 : 500);
        p = new ArrayList<>();
        for (Item it : Plex.items(path, "Plex")) if (!it.partKey.isEmpty() && it.duration > 120_000) {
            if (it.art.isEmpty()) it.art = it.img;
            p.add(it);
        }
        pools.put(k, p);
        return p;
    }

    static List<Item> allFilms() throws Exception {
        List<Item> l = new ArrayList<>();
        for (String[] s : Plex.sections()) if ("movie".equals(s[2])) l.addAll(pool(s[0], "movie"));
        return l;
    }

    static long midnight(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** One day of programme, midnight to midnight; the last title of the day is cut at midnight like on real TV. */
    static List<Schedule.Slot> day(String id, long start) throws Exception {
        String k = id + ":" + start;
        List<Schedule.Slot> d = days.get(k);
        if (d != null) return d;
        boolean mix = MIX.equals(id);
        List<Item> pool;
        if (mix) pool = allFilms();
        else { String[] p = id.split(":"); pool = pool(p[1], p[2]); }
        if (pool.isEmpty()) throw new Exception("Biblioteket er tomt");
        Random r = new Random(start / DAY * 7919 + id.hashCode());
        List<Item> l = new ArrayList<>(pool);
        Collections.shuffle(l, r);
        d = new ArrayList<>();
        long t = start, end = start + DAY;
        int i = 0;
        while (t < end) {
            Item it = l.get(i++ % l.size()).copy();
            Schedule.Slot s = new Schedule.Slot();
            s.it = it; s.start = t;
            if (mix) {                                 // a random 6–18 minute stretch from somewhere in the film
                long len = (6 + r.nextInt(13)) * 60_000L;
                len = Math.min(len, Math.max(120_000, it.duration - 60_000));
                long room = Math.max(0, it.duration - len - 60_000);
                s.seek = room > 0 ? (long) (r.nextDouble() * room) : 0;
                s.end = t + len;
            } else s.end = t + it.duration;
            s.end = Math.min(s.end, end);
            d.add(s);
            t = s.end;
        }
        if (days.size() > 40) days.clear();
        days.put(k, d);
        return d;
    }

    public static Schedule.Slot at(String id, long t) throws Exception {
        for (Schedule.Slot s : day(id, midnight(t))) if (t >= s.start && t < s.end) return s;
        return null;
    }

    /** What is already planned (safe on the UI thread), from t onward. */
    public static List<Schedule.Slot> peek(String id, long t, int n) {
        List<Schedule.Slot> out = new ArrayList<>();
        long m = midnight(t);
        for (long ds = m; ds <= m + DAY && out.size() < n; ds += DAY) {
            List<Schedule.Slot> d = days.get(id + ":" + ds);
            if (d == null) break;
            for (Schedule.Slot s : d) if (s.end > t && out.size() < n) out.add(s);
        }
        return out;
    }

    public static List<Schedule.Slot> range(String id, long from, long to) throws Exception {
        List<Schedule.Slot> out = new ArrayList<>();
        for (long ds = midnight(from); ds < to; ds += DAY)
            for (Schedule.Slot x : day(id, ds)) if (x.end > from && x.start < to) out.add(x);
        return out;
    }
}
