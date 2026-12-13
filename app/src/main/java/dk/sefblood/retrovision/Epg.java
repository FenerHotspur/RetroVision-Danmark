package dk.sefblood.retrovision;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;

/** XMLTV programme guide (plain or .gz), matched to playlist channels by tvg-id or name. */
public final class Epg {
    public static class Prog { public String title = "", desc = ""; public long start, end; }

    public static final Map<String, List<Prog>> map = new ConcurrentHashMap<>();
    public static volatile String status = "ingen guide";

    public static String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("\\(.*?\\)|\\[.*?\\]", "").replaceAll("[^a-z0-9æøå]", "");
    }

    public static String keyFor(Item it) {
        if (!it.tvg.isEmpty() && map.containsKey(it.tvg)) return it.tvg;
        String n = "n:" + norm(it.title);
        return map.containsKey(n) ? n : null;
    }

    public static Prog now(Item it, long t) {
        String k = keyFor(it);
        if (k == null) return null;
        for (Prog p : map.get(k)) if (t >= p.start && t < p.end) return p;
        return null;
    }

    public static Prog next(Item it, long t) {
        String k = keyFor(it);
        if (k == null) return null;
        for (Prog p : map.get(k)) if (p.start >= t) return p;
        return null;
    }

    static long time(String s) {
        if (s == null) return 0;
        s = s.trim();
        try { return new SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).parse(s).getTime(); } catch (Exception ignored) { }
        try { return new SimpleDateFormat("yyyyMMddHHmmss", Locale.US).parse(s.length() >= 14 ? s.substring(0, 14) : s).getTime(); } catch (Exception e) { return 0; }
    }

    public static int load(String url, List<Item> chans) throws Exception {
        Set<String> ids = new HashSet<>(), names = new HashSet<>();
        for (Item c : chans) { if (!c.tvg.isEmpty()) ids.add(c.tvg); names.add(norm(c.title)); }
        InputStream in = new BufferedInputStream(Net.stream(url), 65536);
        in.mark(4);
        int b1 = in.read(), b2 = in.read();
        in.reset();
        if (b1 == 0x1f && b2 == 0x8b) in = new GZIPInputStream(in, 65536);
        XmlPullParser x = Xml.newPullParser();
        x.setInput(in, "UTF-8");
        long now = System.currentTimeMillis(), lo = now - 3 * 3_600_000L, hi = now + 26 * 3_600_000L;
        Map<String, String> chanKey = new HashMap<>();
        Map<String, List<Prog>> out = new HashMap<>();
        String chId = null, cur = null;
        Prog p = null;
        int ev = x.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                String tag = x.getName();
                if ("channel".equals(tag)) {
                    chId = x.getAttributeValue(null, "id");
                    if (chId != null && ids.contains(chId)) chanKey.put(chId, chId);
                } else if ("display-name".equals(tag) && chId != null) {
                    String n = norm(x.nextText());
                    if (!chanKey.containsKey(chId) && names.contains(n)) chanKey.put(chId, "n:" + n);
                } else if ("programme".equals(tag)) {
                    String c = x.getAttributeValue(null, "channel");
                    String k = c == null ? null : chanKey.get(c);
                    if (k == null && c != null && ids.contains(c)) k = c;
                    p = null;
                    if (k != null) {
                        long s = time(x.getAttributeValue(null, "start")), e = time(x.getAttributeValue(null, "stop"));
                        if (s > 0 && e > lo && s < hi) { p = new Prog(); p.start = s; p.end = e; cur = k; }
                    }
                } else if (p != null && "title".equals(tag) && p.title.isEmpty()) {
                    p.title = x.nextText().trim();
                } else if (p != null && "desc".equals(tag) && p.desc.isEmpty()) {
                    p.desc = x.nextText().trim();
                }
            } else if (ev == XmlPullParser.END_TAG) {
                if ("channel".equals(x.getName())) chId = null;
                if ("programme".equals(x.getName()) && p != null) {
                    List<Prog> l = out.get(cur);
                    if (l == null) { l = new ArrayList<>(); out.put(cur, l); }
                    l.add(p);
                    p = null;
                }
            }
            ev = x.next();
        }
        in.close();
        for (List<Prog> l : out.values()) l.sort((a, b) -> Long.compare(a.start, b.start));
        map.clear();
        map.putAll(out);
        status = out.size() + " kanaler med guide";
        return out.size();
    }
}
