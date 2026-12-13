package dk.sefblood.retrovision;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** RetroVision's own channels: a deterministic daily programme from archive titles, 06:00–01:00, closed at night. */
public final class Schedule {
    public static final String[] IDS = {"rv1", "rv2", "rv3", "rv4"};
    public static final String[] NAMES = {"RetroVision Bio", "RetroVision TV", "RetroVision Tegnefilm", "Min kanal"};
    static final String[] Q = {"collection:feature_films", "collection:classic_tv", "collection:classic_cartoons"};
    static final long[] DEF = {85 * 60_000L, 28 * 60_000L, 8 * 60_000L, 85 * 60_000L};
    static final Map<String, Integer> poolHash = Collections.synchronizedMap(new HashMap<>());
    public static final int OPEN_H = 6, CLOSE_H = 1;
    static final Map<String, List<Slot>> days = Collections.synchronizedMap(new HashMap<>());

    public static class Slot { public Item it; public long start, end, seek; }

    public static int index(String id) { for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i; return 0; }

    public static Item channel(int i) {
        Item it = new Item();
        it.kind = "rvch"; it.id = IDS[i]; it.title = NAMES[i]; it.num = i + 1; it.group = "RetroVision";
        it.sub = i == 3 ? "Dine favoritter · døgnet rundt" : "Egen kanal · sender 06:00–01:00";
        return it;
    }

    /** Start (06:00) of the broadcast day that contains t, or -1 during the night closedown. */
    public static long dayStart(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        int h = c.get(Calendar.HOUR_OF_DAY);
        if (h >= CLOSE_H && h < OPEN_H) return -1;
        if (h < CLOSE_H) c.add(Calendar.DAY_OF_MONTH, -1);
        c.set(Calendar.HOUR_OF_DAY, OPEN_H); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static long nextOpen(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, OPEN_H); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= t) c.add(Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis();
    }

    public static List<Slot> day(int ch, long start) throws Exception {
        String k = ch + ":" + start;
        List<Item> pool;
        if (ch == 3) {
            pool = new ArrayList<>();
            for (Item f : Store.favs()) if ("arch".equals(f.kind) || "local".equals(f.kind) || ("plex".equals(f.kind) && !"show".equals(f.plexType))) { Item c = f.copy(); c.vhs = false; pool.add(c); }
            int hsh = pool.toString().length() * 31 + pool.size();
            for (Item f : pool) hsh = hsh * 31 + f.key().hashCode();
            Integer old = poolHash.put(k, hsh);
            if (old != null && old != hsh) days.remove(k);
            if (pool.isEmpty()) throw new Exception("Gem favoritter (film eller Plex) for at fylde din kanal");
        } else pool = null;
        List<Slot> d = days.get(k);
        if (d != null) return d;
        if (pool == null) pool = Archive.search(Q[ch], "downloads desc", 150, NAMES[ch], false);
        if (pool.isEmpty()) throw new Exception("Programarkivet er tomt");
        List<Item> l = new ArrayList<>(pool);
        Collections.shuffle(l, new Random(start / 3_600_000L * 31 + ch));
        d = new ArrayList<>();
        long t = start, end = start + 19L * 3_600_000L;
        int i = 0;
        while (t < end) {
            Item it = l.get(i++ % l.size()).copy();
            long dur = it.duration > 60_000 && it.duration < 4 * 3_600_000L ? it.duration : DEF[ch];
            long len = ((dur + 299_999) / 300_000) * 300_000;   // round up to 5 minutes, like a real schedule
            Slot s = new Slot();
            s.it = it; s.start = t; s.end = Math.min(end, t + len);
            d.add(s);
            t = s.end;
        }
        days.put(k, d);
        return d;
    }

    public static Slot at(int ch, long t) throws Exception {
        long ds = dayStart(t);
        if (ds < 0) return null;
        for (Slot s : day(ch, ds)) if (t >= s.start && t < s.end) return s;
        return null;
    }

    /** Only what is already planned in memory (safe on the UI thread). */
    public static List<Slot> peek(int ch, long t, int n) {
        List<Slot> out = new ArrayList<>();
        long ds = dayStart(t);
        if (ds < 0) return out;
        List<Slot> d = days.get(ch + ":" + ds);
        if (d == null) return out;
        for (Slot s : d) if (s.end > t && out.size() < n) out.add(s);
        return out;
    }

    public static List<Slot> range(int ch, long from, long to) throws Exception {
        List<Slot> out = new ArrayList<>();
        long ds = dayStart(from);
        if (ds < 0) ds = nextOpen(from);
        for (int guard = 0; ds < to && guard < 3; guard++) {
            for (Slot s : day(ch, ds)) if (s.end > from && s.start < to) out.add(s);
            ds = nextOpen(ds + 3_600_000L);
        }
        return out;
    }
}
