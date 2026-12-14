package dk.sefblood.retrovision;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * TOP 100 DANSK: the most followed Danish YouTube channels, found and checked through the official
 * YouTube Data API with the viewer's own key. A channel is kept only if YouTube says it exists, it is
 * Danish (based in Denmark, or Danish-language and about Denmark — never a Norwegian or Swedish channel),
 * it has uploaded within the last year, and its public feed answers. Rebuilt once a week.
 */
public final class Top100 {
    /** id, shelf name, Danish search words. */
    public static final String[][] CATS = {
            {"life", "Dansk livsstil", "dansk livsstil influencer hverdag"},
            {"beauty", "Skønhed & makeup", "makeup skønhed hudpleje dansk"},
            {"vlog", "Daglige vlogs", "dansk vlog familie hverdag"},
            {"ent", "Underholdning", "dansk underholdning tv program"},
            {"comedy", "Comedy", "dansk comedy sjov sketch standup"},
            {"music", "Musik", "dansk musik officiel musikvideo"},
            {"pod", "Podcasts", "dansk podcast"},
            {"gaming", "Gaming", "dansk gaming gamer"},
            {"news", "Nyheder & kultur", "danske nyheder dokumentar kultur"},
            {"travel", "Rejser, mode & fitness", "dansk rejse mode fitness"},
    };
    /** Broader searches, sorted by total views, so the big names are among the candidates (query, category or "" = decide later). */
    static final String[][] EXTRA = {
            {"dansk youtuber", ""}, {"danske youtubere", ""}, {"dansk influencer", "life"}, {"dansk tv kanal", "ent"},
            {"danske nyheder", "news"}, {"dansk rapper", "music"}, {"dansk sanger", "music"}, {"makeup tutorial dansk", "beauty"},
            {"dansk mode outfit", "travel"}, {"dansk fitness træning", "travel"}, {"dansk madlavning opskrift", "life"},
            {"dansk reaktion", "ent"}, {"dansk prank", "comedy"}, {"dansk familie vlog", "vlog"}, {"dansk standup", "comedy"},
    };
    /** Well-known Danish channels by handle: looked up for 1 quota unit each; an unknown handle is simply skipped. */
    static final String[] HANDLES = {
            "drdk", "dr", "drtv", "drnyheder", "dr3", "drramasjang", "drultra", "tv2danmark", "tv2", "tv2nyhederne", "tv2sport", "tv2echo",
            "ekstrabladet", "btdk", "politiken", "berlingske", "zulucomedy", "lakserytter", "rasmusbrohave", "brohave",
            "lukasgraham", "momusic", "medina", "volbeat", "gilli", "bennyjamz", "kesi", "tobiasrahim", "andreasodbjerg",
            "christopher", "scarletpleasure", "aqua", "fielaursen", "nikitopgaard", "mortenmunster", "jasogmika", "videnskabdk",
            "nationalmuseet", "visitdenmark", "louisianachannel", "kanal5danmark", "viaplaydanmark", "tv3danmark", "radio4dk",
    };
    static final long TTL = 7L * 86_400_000L;
    public static volatile String status = "ikke bygget endnu";
    static volatile List<Item> list;
    static final Object LOCK = new Object();

    public static String catName(String id) {
        for (String[] c : CATS) if (c[0].equals(id)) return c[1];
        return id;
    }

    static File file() { return YtApi.dir == null ? null : new File(YtApi.dir, "top100_v2.json"); }

    /** The current Top 100 (cached for a week; rebuilt with the API key when older). */
    public static List<Item> get() throws Exception {
        synchronized (LOCK) {
            File f = file();
            if (list != null && f != null && f.exists() && System.currentTimeMillis() - f.lastModified() < TTL) return list;
            if (list == null && f != null && f.exists()) {
                list = fromJson(new JSONArray(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)));
                status = list.size() + " kanaler (gemt " + new java.text.SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new java.util.Date(f.lastModified())) + ")";
                if (System.currentTimeMillis() - f.lastModified() < TTL || !YtApi.on()) return list;
            }
            if (!YtApi.on()) { status = "mangler YouTube-nøgle"; return list == null ? new ArrayList<>() : list; }
            List<Item> fresh;
            try { fresh = build(); }
            catch (Exception e) { status = "opdatering fejlede (" + e.getMessage() + ") · forrige liste bruges"; Brain.log("TOP 100: " + e.getMessage()); return list == null ? new ArrayList<>() : list; }
            if (fresh.size() >= 20) {
                list = fresh;
                if (f != null) try (FileOutputStream o = new FileOutputStream(f)) { o.write(toJson(fresh).toString().getBytes(StandardCharsets.UTF_8)); }
            }
            return list == null ? fresh : list;
        }
    }

    /** Cached list only, no network (for other parts of the app). */
    public static List<Item> cached() {
        if (list != null) return list;
        try {
            File f = file();
            if (f != null && f.exists()) {
                list = fromJson(new JSONArray(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)));
                status = list.size() + " kanaler (gemt " + new java.text.SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new java.util.Date(f.lastModified())) + ")";
            }
        } catch (Exception ignored) { }
        return list == null ? new ArrayList<>() : list;
    }

    static List<Item> build() throws Exception {
        Map<String, String> cand = new LinkedHashMap<>();                     // channel id -> category of the search that found it
        List<String[]> qs = new ArrayList<>();
        for (String[] c : CATS) { qs.add(new String[]{c[2], c[0], "relevance"}); qs.add(new String[]{c[2], c[0], "viewCount"}); }
        for (String[] e : EXTRA) qs.add(new String[]{e[0], e[1], "viewCount"});
        int qn = 0;
        for (String[] q : qs) {
            status = "søger " + (++qn) + "/" + qs.size() + ": " + q[0] + "…";
            try {
                JSONArray a = YtApi.get("search?part=id&type=channel&maxResults=50&regionCode=DK&relevanceLanguage=da&order=" + q[2] + "&q=" + Net.enc(q[0])).optJSONArray("items");
                if (a != null) for (int i = 0; i < a.length(); i++) {
                    JSONObject id = a.getJSONObject(i).optJSONObject("id");
                    String ch = id == null ? "" : id.optString("channelId");
                    if (!ch.isEmpty() && (!cand.containsKey(ch) || cand.get(ch).isEmpty())) cand.put(ch, q[1]);
                }
            } catch (Exception ignored) { }
        }
        status = "slår kendte danske kanaler op…";
        for (String h : HANDLES) {
            try {
                JSONArray a = YtApi.get("channels?part=id&forHandle=" + Net.enc("@" + h)).optJSONArray("items");
                if (a != null && a.length() > 0) { String ch = a.getJSONObject(0).optString("id"); if (!cand.containsKey(ch)) cand.put(ch, ""); }
            } catch (Exception ignored) { }
        }
        for (String[] s : DanishTV.sources()) if (!cand.containsKey(s[0])) cand.put(s[0], "");       // the hand-picked and discovered ones too
        for (String[] s : Store.found()) if (!cand.containsKey(s[0])) cand.put(s[0], "");

        status = "tjekker " + cand.size() + " kanaler…";
        List<String> ids = new ArrayList<>(cand.keySet());
        List<Item> ok = new ArrayList<>();
        Map<String, String> uploads = new HashMap<>();
        for (int i = 0; i < ids.size(); i += 50) {
            JSONArray a = YtApi.get("channels?part=snippet,statistics,topicDetails,contentDetails&maxResults=50&id=" + Net.enc(String.join(",", ids.subList(i, Math.min(ids.size(), i + 50))))).optJSONArray("items");
            if (a != null) for (int k = 0; k < a.length(); k++) {
                JSONObject c = a.getJSONObject(k), sn = c.optJSONObject("snippet"), st = c.optJSONObject("statistics");
                if (sn == null || st == null) continue;
                if (!danish(sn)) continue;
                long videos = st.optLong("videoCount");
                if (videos < 10) continue;
                Item it = new Item();
                it.kind = "ytc";
                it.id = c.optString("id");
                it.title = sn.optString("title");
                it.desc = sn.optString("description");
                if (it.desc.length() > 400) it.desc = it.desc.substring(0, 400) + "…";
                JSONObject th = sn.optJSONObject("thumbnails");
                JSONObject best = th == null ? null : th.optJSONObject("high") != null ? th.optJSONObject("high") : th.optJSONObject("default");
                it.img = best == null ? "" : best.optString("url");
                long subs = st.optBoolean("hiddenSubscriberCount") ? 0 : st.optLong("subscriberCount");
                it.rating = String.valueOf(subs);
                String cat = category(cand.get(it.id), c.optJSONObject("topicDetails"), sn);
                it.genre = cat;
                it.group = catName(cat);
                it.url = "yt:c:" + it.id;
                it.director = "https://www.youtube.com/channel/" + it.id;
                it.sub = subs(subs) + " · " + it.group;
                JSONObject cd = c.optJSONObject("contentDetails"), rp = cd == null ? null : cd.optJSONObject("relatedPlaylists");
                if (rp != null) uploads.put(it.id, rp.optString("uploads"));
                ok.add(it);
            }
        }
        Collections.sort(ok, (x, y) -> Long.compare(Long.parseLong(y.rating), Long.parseLong(x.rating)));

        // pick: by subscribers; every category keeps its 3 biggest so no shelf is empty
        List<Item> order = new ArrayList<>();
        for (String[] c : CATS) { int n = 0; for (Item it : ok) if (c[0].equals(it.genre) && n < 3 && !order.contains(it)) { order.add(it); n++; } }
        for (Item it : ok) if (!order.contains(it)) order.add(it);
        List<Item> out = new ArrayList<>();
        int checked = 0;
        for (Item it : order) {
            if (out.size() >= 100) break;
            status = "verificerer " + (++checked) + " · godkendt " + out.size() + "/100";
            try {
                String up = uploads.get(it.id);
                JSONArray pi = up == null || up.isEmpty() ? null : YtApi.get("playlistItems?part=contentDetails&maxResults=1&playlistId=" + Net.enc(up)).optJSONArray("items");
                if (pi == null || pi.length() == 0) continue;
                long last = YtApi.parse(pi.getJSONObject(0).optJSONObject("contentDetails").optString("videoPublishedAt"));
                if (System.currentTimeMillis() - last > 365L * 86_400_000L) continue;     // inactive for a year
                List<Item> feed = DanishTV.feed(it.id, it.group);                          // the feed RetroVision plays from must answer
                if (feed.isEmpty()) continue;
                it.vc = "sidst uploadet " + YtApi.age(last);
                it.art = feed.get(0).img;
                out.add(it);
            } catch (Exception ignored) { }
        }
        Collections.sort(out, (x, y) -> Long.compare(Long.parseLong(y.rating), Long.parseLong(x.rating)));
        for (int i = 0; i < out.size(); i++) out.get(i).num = i + 1;
        status = out.size() + " kanaler verificeret " + new java.text.SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new java.util.Date());
        return out;
    }

    /** Based in Denmark, or Danish-language and about Denmark. Norwegian and Swedish channels stay out. */
    static boolean danish(JSONObject sn) {
        String country = sn.optString("country", "");
        if ("DK".equals(country)) return true;
        if (!country.isEmpty()) return false;
        String t = (sn.optString("title") + " " + sn.optString("description")).toLowerCase(Locale.ROOT);
        if (t.matches("(?s).*\\b(norge|norsk|sverige|svensk|ikkje|och|inte)\\b.*")) return false;
        boolean dkLang = sn.optString("defaultLanguage", "").startsWith("da");
        boolean about = t.matches("(?s).*\\b(dansk|danske|danmark|danish|denmark|københavn|copenhagen|aarhus|odense|aalborg)\\b.*");
        return dkLang || about;
    }

    static String category(String found, JSONObject td, JSONObject sn) {
        String topics = td == null ? "" : td.toString().toLowerCase(Locale.ROOT);
        String t = (sn.optString("title") + " " + sn.optString("description")).toLowerCase(Locale.ROOT);
        if (topics.contains("music") || t.contains("officiel musik")) return "music";
        if (topics.contains("video_game") || t.contains("gaming") || t.contains("minecraft") || t.contains("fortnite")) return "gaming";
        if (t.contains("podcast")) return "pod";
        if (found != null && !found.isEmpty()) return found;
        if (topics.contains("humour")) return "comedy";
        if (topics.contains("fashion") || topics.contains("physical_attractiveness")) return "beauty";
        if (topics.contains("tourism") || topics.contains("physical_fitness")) return "travel";
        if (topics.contains("society") || topics.contains("politics") || topics.contains("knowledge")) return "news";
        if (topics.contains("television") || topics.contains("entertainment") || topics.contains("film")) return "ent";
        return "life";
    }

    static String subs(long s) {
        if (s >= 1_000_000) return String.format(Locale.US, "%.1f mio. abonnenter", s / 1e6).replace('.', ',');
        if (s >= 1000) return (s / 1000) + "k abonnenter";
        return s > 0 ? s + " abonnenter" : "abonnenter skjult";
    }

    /** Plain-text list, for the phone page at http://<tv>:8765/top100. */
    public static String text() {
        StringBuilder b = new StringBuilder("RETROVISION · TOP 100 DANSK · " + status + "\n\n");
        for (Item it : cached()) b.append(it.num).append(". ").append(it.title).append(" | ").append(it.group).append(" | ").append(it.sub.split(" · ")[0])
                .append(" | ").append(it.vc).append(" | ").append(it.director).append('\n');
        return b.toString();
    }

    static JSONArray toJson(List<Item> l) throws Exception {
        JSONArray a = new JSONArray();
        for (Item it : l) a.put(new JSONObject().put("i", it.id).put("t", it.title).put("d", it.desc).put("im", it.img).put("ar", it.art)
                .put("s", it.rating).put("c", it.genre).put("v", it.vc).put("n", it.num));
        return a;
    }

    static List<Item> fromJson(JSONArray a) {
        List<Item> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Item it = new Item();
            it.kind = "ytc"; it.id = o.optString("i"); it.title = o.optString("t"); it.desc = o.optString("d"); it.img = o.optString("im"); it.art = o.optString("ar");
            it.rating = o.optString("s", "0"); it.genre = o.optString("c"); it.group = catName(it.genre); it.vc = o.optString("v"); it.num = o.optInt("n");
            it.url = "yt:c:" + it.id; it.director = "https://www.youtube.com/channel/" + it.id;
            it.sub = subs(Long.parseLong(it.rating.isEmpty() ? "0" : it.rating)) + " · " + it.group;
            l.add(it);
        }
        return l;
    }
}
