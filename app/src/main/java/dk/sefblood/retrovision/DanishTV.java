package dk.sefblood.retrovision;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DANISH TV: public videos from official Danish YouTube channels, read from YouTube's own
 * public channel feeds (no key, no scraping) and played with YouTube's official embedded player.
 * A channel whose feed does not answer is simply left out — nothing is invented.
 */
public final class DanishTV {
    /** {channel id, theme, name}. Names are replaced by the feed's own title when it loads. */
    static final String[][] BUILTIN = {
            {"UC7216w554ceXM87dY3y_VmA", "Kultur & historie", "Nationalmuseet"},
            {"UCY2mhw-XNZSxrUynsI5K8Zw", "Kultur & historie", "Louisiana Channel"},
            {"UCpilKNqQxRBj6dwZKK44xHw", "Viden & teknologi", "Videnskab.dk"},
            {"UCvcKAjtJAzVr0vgLNR5w7Fg", "Rejser & Danmark", "VisitDenmark"},
            {"UCZ-DZ1LPs0rC7fdTGgDiZJA", "Rejser & Danmark", "Global Journeys"},
            {"UCIUuU-8gFNhpcr1XFEo5YWg", "Underholdning & interviews", "BA. Dågæn"},
            {"UC8tSbn8Q4rnsSQPY-1kzXuw", "Nyheder & aktuelt", "P3 Essensen (DR)"},
            {"UCLxs4arZs46ZBsZ6VvDRkTw", "Nyheder & aktuelt", "TV 2 Kosmopol"},
            {"UChiwp58EZ4UKYIB9WfcKltg", "Nyheder & aktuelt", "TV 2 Fyn"},
    };
    public static final String[] THEMES = {"Kultur & historie", "Viden & teknologi", "Rejser & Danmark", "Nyheder & aktuelt", "Underholdning & interviews", "Opdaget på YouTube", "Mine kanaler"};
    static final long TTL = 3 * 3_600_000L;
    static final Map<String, List<Item>> feeds = Collections.synchronizedMap(new HashMap<>());
    static final Map<String, Long> fetched = Collections.synchronizedMap(new HashMap<>());
    static final Map<String, String> names = Collections.synchronizedMap(new HashMap<>());
    static final Pattern ENTRY = Pattern.compile("<entry>(.*?)</entry>", Pattern.DOTALL),
            VID = Pattern.compile("<yt:videoId>([^<]+)</yt:videoId>"),
            TITLE = Pattern.compile("<title>([^<]*)</title>"),
            LINK = Pattern.compile("<link rel=\"alternate\" href=\"([^\"]+)\""),
            DESC = Pattern.compile("<media:description>([^<]*)</media:description>", Pattern.DOTALL),
            PUB = Pattern.compile("<published>(\\d{4})-(\\d\\d)-(\\d\\d)");

    public static List<String[]> sources() {
        List<String[]> l = new ArrayList<>();
        for (String[] b : BUILTIN) l.add(b.clone());
        for (String[] u : Store.ytUser()) {
            boolean dup = false;
            for (String[] b : BUILTIN) dup |= b[0].equals(u[0]);
            if (!dup) l.add(u);
        }
        List<String[]> f = new ArrayList<>(Store.found());                    // channels the discovery found: a different 20 each day
        for (Item t : Top100.cached()) f.add(new String[]{t.id, t.title});
        Collections.shuffle(f, new java.util.Random(System.currentTimeMillis() / 86_400_000L));
        for (int i = 0; i < f.size() && i < 20; i++) l.add(new String[]{f.get(i)[0], "Opdaget på YouTube", f.get(i)[1]});
        return l;
    }

    /** Latest public videos of one channel (YouTube shows ~15 per feed); Shorts are skipped. */
    static List<Item> feed(String id, String theme) throws Exception {
        Long at = fetched.get(id);
        List<Item> c = feeds.get(id);
        if (c != null && at != null && System.currentTimeMillis() - at < TTL) return c;
        String x = Net.text("https://www.youtube.com/feeds/videos.xml?channel_id=" + id, null);
        Matcher tm = Pattern.compile("<title>([^<]*)</title>").matcher(x);
        String chName = tm.find() ? unesc(tm.group(1)) : id;
        names.put(id, chName);
        List<Item> l = new ArrayList<>();
        Matcher m = ENTRY.matcher(x);
        while (m.find()) {
            String e = m.group(1);
            Matcher v = VID.matcher(e), t = TITLE.matcher(e), lk = LINK.matcher(e), d = DESC.matcher(e), p = PUB.matcher(e);
            if (!v.find()) continue;
            if (lk.find() && lk.group(1).contains("/shorts/")) continue;
            Item it = new Item();
            it.kind = "yt";
            it.id = v.group(1);
            it.title = t.find() ? unesc(t.group(1)) : "YouTube";
            it.desc = d.find() ? unesc(d.group(1)) : "";
            it.studio = chName;
            it.group = theme;
            it.sub = chName + (p.find() ? " · " + p.group(3) + "." + p.group(2) + "." + p.group(1) : "");
            it.img = "https://i.ytimg.com/vi/" + it.id + "/hqdefault.jpg";
            l.add(it);
        }
        feeds.put(id, l);
        fetched.put(id, System.currentTimeMillis());
        return l;
    }

    static String unesc(String s) {
        return s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").trim();
    }

    /** Videos of one theme, or all themes when theme is null. Channels that do not answer are skipped. */
    public static List<Item> pool(String theme) {
        List<Item> l = new ArrayList<>();
        for (String[] s : sources()) {
            if (theme != null && !theme.equals(s[1])) continue;
            try { l.addAll(feed(s[0], s[1])); } catch (Exception ignored) { }
        }
        return l;
    }

    /** DANISH TV channels for the LIVE TV tab: one endless channel per theme that has videos, plus a mix. */
    public static List<Item> channels() {
        List<Item> out = new ArrayList<>();
        List<Item> all = pool(null);
        if (all.isEmpty()) return out;
        out.add(chan("yt:all", "DANISH TV", 600, all.size() + " videoer fra " + count(null) + " danske kanaler", all.get(0).img));
        int n = 601;
        for (String th : THEMES) {
            List<Item> p = new ArrayList<>();
            for (Item it : all) if (th.equals(it.group)) p.add(it);
            if (p.isEmpty()) continue;
            StringBuilder who = new StringBuilder();
            for (String[] s : sources()) if (th.equals(s[1]) && names.containsKey(s[0])) { if (who.length() > 0) who.append(", "); who.append(names.get(s[0])); }
            out.add(chan("yt:" + th, "DANISH TV · " + th, n++, who.toString(), p.get(0).img));
        }
        return out;
    }

    static int count(String theme) {
        int n = 0;
        for (String[] s : sources()) if ((theme == null || theme.equals(s[1])) && feeds.containsKey(s[0]) && !feeds.get(s[0]).isEmpty()) n++;
        return n;
    }

    static Item chan(String id, String title, int num, String sub, String img) {
        Item c = new Item();
        c.kind = "ytch"; c.id = id; c.title = title; c.num = num; c.sub = sub; c.img = img; c.group = "DANISH TV";
        return c;
    }

    /** Accepts a channel id (UC…) or a youtube.com/channel/UC… link. */
    public static String parseId(String s) {
        Matcher m = Pattern.compile("(UC[A-Za-z0-9_-]{22})").matcher(s == null ? "" : s);
        return m.find() ? m.group(1) : null;
    }
}
