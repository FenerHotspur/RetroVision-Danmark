package dk.sefblood.retrovision;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads M3U / M3U8 playlists (also Xtream Codes get.php?type=m3u_plus exports). */
public final class M3U {
    static final Pattern ATTR = Pattern.compile("([a-zA-Z-]+)=\"([^\"]*)\"");

    public static List<Item> load(String url) throws Exception {
        String s = Net.text(url, null, "GET", 12000);
        if (!s.contains("#EXTINF")) throw new Exception("Ikke en M3U-playliste");
        return parse(s);
    }

    public static volatile String headerEpg = "";

    public static List<Item> parse(String s) {
        List<Item> out = new ArrayList<>();
        Item pending = null;
        int n = 0;
        for (String raw : s.split("\n")) {
            String line = raw.trim();
            if (line.startsWith("#EXTM3U")) {
                Matcher hm = ATTR.matcher(line);
                while (hm.find()) { String k = hm.group(1).toLowerCase(); if (k.equals("x-tvg-url") || k.equals("url-tvg")) headerEpg = hm.group(2).split(",")[0].trim(); }
            } else if (line.startsWith("#EXTINF")) {
                pending = new Item();
                pending.kind = "live";
                Matcher m = ATTR.matcher(line);
                while (m.find()) {
                    String k = m.group(1).toLowerCase(), v = m.group(2);
                    if (k.equals("tvg-logo")) pending.img = v;
                    else if (k.equals("group-title")) pending.group = v;
                    else if (k.equals("tvg-id")) pending.tvg = v;
                }
                int q = line.lastIndexOf('"');
                int c = line.indexOf(',', Math.max(q, 0));
                pending.title = c >= 0 ? line.substring(c + 1).trim() : "Kanal";
                String g = pending.group;
                if (g.contains(";")) g = g.substring(0, g.indexOf(';'));
                if (g.isEmpty() || g.equalsIgnoreCase("undefined")) g = "Øvrige";
                pending.group = g;
            } else if (!line.isEmpty() && !line.startsWith("#") && pending != null) {
                pending.url = line;
                pending.id = Integer.toHexString(line.hashCode());
                pending.num = ++n;
                pending.sub = pending.group;
                out.add(pending);
                pending = null;
            }
        }
        return out;
    }
}
