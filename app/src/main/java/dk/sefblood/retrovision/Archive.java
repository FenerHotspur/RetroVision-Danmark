package dk.sefblood.retrovision;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Internet Archive (public-domain films, TV, commercials). */
public final class Archive {
    static final Map<String, List<Item>> cache = Collections.synchronizedMap(new HashMap<>());

    public static List<Item> search(String q, String sort, int rows, String group, boolean vhs) throws Exception {
        String k = q + "|" + sort + "|" + rows;
        List<Item> base = cache.get(k);
        if (base == null) {
            String url = "https://archive.org/advancedsearch.php?q=" + Net.enc("(" + q + ") AND mediatype:movies")
                    + "&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=year&fl%5B%5D=description&fl%5B%5D=runtime"
                    + "&rows=" + rows + "&page=1&output=json"
                    + (sort == null ? "" : "&sort%5B%5D=" + Net.enc(sort));
            JSONArray docs = new JSONObject(Net.text(url, null)).getJSONObject("response").getJSONArray("docs");
            base = new ArrayList<>();
            for (int i = 0; i < docs.length(); i++) {
                JSONObject d = docs.getJSONObject(i);
                Item it = new Item();
                it.kind = "arch";
                it.id = d.optString("identifier");
                it.title = first(d.opt("title"));
                if (Adult.removed(it.id + " " + it.title)) continue;
                if (it.title.isEmpty()) it.title = it.id;
                String year = first(d.opt("year")), rt = first(d.opt("runtime"));
                it.sub = (year + (year.isEmpty() || rt.isEmpty() ? "" : " · ") + rt).trim();
                it.duration = runtime(rt);
                it.desc = first(d.opt("description")).replaceAll("<[^>]*>", " ").replaceAll("&[a-z]+;", " ").replaceAll("\\s+", " ").trim();
                it.img = "https://archive.org/services/img/" + it.id;
                base.add(it);
            }
            cache.put(k, base);
        }
        List<Item> out = new ArrayList<>();
        for (Item b : base) { Item c = b.copy(); c.group = group; c.vhs = vhs; out.add(c); }
        return out;
    }

    /** A stable daily pick of `n` titles: same list all day, new list tomorrow. */
    public static List<Item> daily(List<Item> all, int n) {
        List<Item> l = new ArrayList<>(all);
        long day = System.currentTimeMillis() / 86_400_000L;
        Collections.shuffle(l, new Random(day * 7919L));
        return l.subList(0, Math.min(n, l.size()));
    }

    static String first(Object o) {
        if (o == null) return "";
        if (o instanceof JSONArray) { JSONArray a = (JSONArray) o; return a.length() == 0 ? "" : a.optString(0); }
        return String.valueOf(o);
    }

    static long runtime(String rt) {
        if (rt == null) return 0;
        String r = rt.trim().toLowerCase();
        try {
            if (r.contains(":")) {
                long sec = 0;
                for (String x : r.replaceAll("[^0-9:]", "").split(":")) if (!x.isEmpty()) sec = sec * 60 + Long.parseLong(x);
                return sec * 1000;
            }
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)").matcher(r);
            if (m.find()) return Long.parseLong(m.group(1)) * 60_000L;
        } catch (Exception ignored) { }
        return 0;
    }

    public static class Res {
        public String url;
        public long length;
        public final List<String[]> subs = new ArrayList<>();   // {label, url, lang}
    }

    static String fileUrl(String id, String name) {
        StringBuilder path = new StringBuilder();
        for (String part : name.split("/")) { if (path.length() > 0) path.append('/'); path.append(Net.enc(part)); }
        return "https://archive.org/download/" + Net.enc(id) + "/" + path;
    }

    /** Finds a playable video file (and any subtitle files) for an archive item. */
    public static Res resolve(String id) throws Exception {
        JSONArray files = new JSONObject(Net.text("https://archive.org/metadata/" + Net.enc(id), null)).getJSONArray("files");
        Res res = new Res();
        String best = null; int bestScore = -1; long bestLen = 0;
        for (int i = 0; i < files.length(); i++) {
            JSONObject f = files.getJSONObject(i);
            String name = f.optString("name"), fmt = f.optString("format").toLowerCase();
            String low = name.toLowerCase();
            if (low.endsWith(".srt") || low.endsWith(".vtt")) {
                String lang = low.contains("dan") || low.contains(".da.") || low.contains("_da.") ? "da"
                        : low.contains("eng") || low.contains(".en.") || low.contains("_en.") ? "en" : "";
                String label = lang.equals("da") ? "Dansk" : lang.equals("en") ? "Engelsk" : name.substring(name.lastIndexOf('/') + 1);
                res.subs.add(new String[]{label, fileUrl(id, name), lang});
                continue;
            }
            int score = -1;
            if (fmt.contains("h.264") && low.endsWith(".mp4")) score = 30;
            else if (fmt.contains("mpeg4") && low.endsWith(".mp4")) score = 25;
            else if (low.endsWith(".mp4")) score = 20;
            else if (low.endsWith(".m4v")) score = 15;
            else if (low.endsWith(".webm")) score = 10;
            else if (low.endsWith(".ogv")) score = 5;
            if (score > bestScore) { bestScore = score; best = name; bestLen = (long) (f.optDouble("length", 0) * 1000); }
        }
        if (best == null) throw new Exception("Ingen afspilbar videofil");
        res.url = fileUrl(id, best);
        res.length = bestLen;
        return res;
    }
}
