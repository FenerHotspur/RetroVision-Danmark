package dk.sefblood.retrovision;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads M3U / M3U8 playlists (also Xtream Codes get.php?type=m3u_plus exports). */
public final class M3U {
    static final Pattern ATTR = Pattern.compile("([a-zA-Z-]+)=\"([^\"]*)\"");

    /** 2.0: last good playlist on disk. Fresh (< 30 min) copies skip the network (the live tab and Endless TV
     *  both read it at start); when the network fails, an older copy is used instead of an empty list. */
    static final long FRESH_MS = 30 * 60_000L;
    public static volatile boolean fromCache;
    public static volatile long cacheAge;

    static java.io.File cacheFile(String url) {
        android.content.Context c = Remote.appCtx;
        if (c == null) return null;
        java.io.File d = new java.io.File(c.getCacheDir(), "m3u");
        if (!d.isDirectory()) d.mkdirs();
        return new java.io.File(d, "pl_" + Integer.toHexString(url.hashCode()) + ".m3u");   // file name never holds the URL (Xtream logins)
    }

    static String readFile(java.io.File f) {
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int o = 0, r;
            while (o < b.length && (r = in.read(b, o, b.length - o)) > 0) o += r;
            return new String(b, 0, o, "UTF-8");
        } catch (Exception e) { return null; }
    }

    public static List<Item> load(String url) throws Exception {
        java.io.File f = cacheFile(url);
        long age = f != null && f.isFile() ? System.currentTimeMillis() - f.lastModified() : Long.MAX_VALUE;
        if (age < FRESH_MS) {
            String s = readFile(f);
            if (s != null && s.contains("#EXTINF")) { fromCache = false; cacheAge = age; return parse(s); }
        }
        try {
            String s = Net.text(url, null, "GET", 12000);
            if (!s.contains("#EXTINF")) throw new Exception("Ikke en M3U-playliste");
            if (f != null) {
                java.io.File tmp = new java.io.File(f.getPath() + ".tmp");
                try (java.io.FileOutputStream o = new java.io.FileOutputStream(tmp)) { o.write(s.getBytes("UTF-8")); }
                if (!tmp.renameTo(f)) tmp.delete();
            }
            fromCache = false; cacheAge = 0;
            return parse(s);
        } catch (Exception e) {
            String s = f != null && f.isFile() ? readFile(f) : null;
            if (s == null || !s.contains("#EXTINF")) throw e;
            fromCache = true; cacheAge = age;
            Brain.log("Playliste: netværksfejl (" + e.getMessage() + ") · bruger gemt kopi fra " + age / 60_000 + " min siden");
            return parse(s);
        }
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
