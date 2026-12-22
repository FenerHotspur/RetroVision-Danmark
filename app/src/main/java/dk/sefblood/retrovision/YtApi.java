package dk.sefblood.retrovision;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Danish YouTube discovery through the official YouTube Data API (the viewer's own free key).
 * Each category is a Danish-language search in Denmark, ranked by popularity, engagement and freshness;
 * every channel found is remembered, so the selection keeps growing. Shorts, non-Danish audio and
 * videos that cannot be embedded are left out. Results are cached for some hours to spare the daily quota.
 */
public final class YtApi {
    /** id, shelf name, search words (null = YouTube's own Trending list for Denmark). */
    public static final String[][] CATS = {
            {"trend", "Trending DK", null},
            {"life", "Danish Lifestyle", "dansk livsstil hverdag vlog"},
            {"beauty", "Beauty & Fashion", "makeup hudpleje mode outfit haul dansk"},
            {"vlog", "Danske vlogs", "dansk vlog dag i mit liv rejse dating"},
            {"cph", "Copenhagen Life", "København Aarhus gadeinterview natteliv byliv"},
            {"fun", "Entertainment", "dansk sjov komik challenge reaktion"},
            {"pod", "Podcasts", "dansk podcast samtale interview"},
            {"music", "Dansk musik", "dansk musik musikvideo live koncert"},
            {"doc", "Dokumentar & samfund", "dansk dokumentar samfund kultur"},
            {"tech", "Tech & gaming", "dansk gaming tech anmeldelse"},
            {"new", "Friskt fra i dag", "dansk"},                       // uploads of the last 2 days, newest first
    };
    static final long TTL = 6 * 3_600_000L, TTL_TREND = 2 * 3_600_000L;
    static final String API = "https://www.googleapis.com/youtube/v3/";
    static final Map<String, List<Item>> mem = Collections.synchronizedMap(new HashMap<>());
    static final Random R = new Random();
    public static File dir;

    public static boolean on() { return !Store.ytKey().isEmpty(); }

    public static String name(String cat) {
        for (String[] c : CATS) if (c[0].equals(cat)) return c[1];
        return "rising".equals(cat) ? "Nye danske stemmer" : cat;
    }

    /** When the free daily quota is spent, calls stop until it resets (midnight Pacific ≈ 09:00 Danish time). */
    public static volatile long quotaUntil;
    public static boolean quotaBlocked() { return System.currentTimeMillis() < quotaUntil; }

    static JSONObject get(String path) throws Exception {
        if (quotaBlocked()) throw new Exception("YouTube-kvoten er brugt op i dag");
        int units = path.startsWith("search") ? 100 : 1;                // YouTube's published quota costs
        try {
            JSONObject o = new JSONObject(Net.text(API + path + "&key=" + Net.enc(Store.ytKey()), null));
            Stats.api(units, true);
            return o;
        } catch (Exception e) {
            Stats.api(units, false);
            if (String.valueOf(e.getMessage()).contains("HTTP 403")) {
                java.util.Calendar c = java.util.Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"));
                c.add(java.util.Calendar.DAY_OF_YEAR, 1); c.set(java.util.Calendar.HOUR_OF_DAY, 0); c.set(java.util.Calendar.MINUTE, 5);
                quotaUntil = c.getTimeInMillis();
                Brain.log("YouTube svarer 403 (kvote eller nøgle) · gemte hylder bruges indtil i morgen");
            }
            throw e;
        }
    }

    /** One category's ranked videos: from memory, the disk cache, or a fresh search. */
    public static synchronized List<Item> list(String cat) throws Exception {
        List<Item> m = mem.get(cat);
        File f = dir == null ? null : new File(dir, "ytapi_" + cat + ".json");
        long ttl = "trend".equals(cat) || "new".equals(cat) ? TTL_TREND : TTL;
        if (m != null && f != null && f.exists() && System.currentTimeMillis() - f.lastModified() < ttl) return m;
        if (m == null && f != null && f.exists() && System.currentTimeMillis() - f.lastModified() < ttl) {
            List<Item> l = fromJson(new JSONArray(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)), cat);
            mem.put(cat, l);
            return l;
        }
        return refresh(cat);
    }

    /** Fetch now. If YouTube does not answer, the last saved shelf (any age) stays in use. */
    public static synchronized List<Item> refresh(String cat) throws Exception {
        File f = dir == null ? null : new File(dir, "ytapi_" + cat + ".json");
        try {
            List<Item> l = "rising".equals(cat) ? rising() : fetch(cat);
            if (l.isEmpty() && f != null && f.exists()) throw new Exception("tomt svar");
            mem.put(cat, l);
            if (f != null) try (FileOutputStream o = new FileOutputStream(f)) { o.write(toJson(l).toString().getBytes(StandardCharsets.UTF_8)); }
            return l;
        } catch (Exception e) {
            List<Item> m = mem.get(cat);
            if (m != null && !m.isEmpty()) return m;
            if (f != null && f.exists()) {
                List<Item> l = fromJson(new JSONArray(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)), cat);
                mem.put(cat, l);
                return l;
            }
            throw e;
        }
    }

    /** Whatever is already cached, for Endless TV mixing without spending quota. */
    public static List<Item> cachedAll() {
        List<Item> l = new ArrayList<>();
        synchronized (mem) { for (List<Item> x : mem.values()) l.addAll(x); }
        return l;
    }

    static List<Item> fetch(String cat) throws Exception {
        String q = null;
        for (String[] c : CATS) if (c[0].equals(cat)) q = c[2];
        List<String> ids = new ArrayList<>();
        if (q == null) {
            return details(null, cat, true);
        }
        boolean fresh = "new".equals(cat);
        String after = iso(System.currentTimeMillis() - (fresh ? 2L : 75L) * 86_400_000L);
        for (String order : fresh ? new String[]{"date"} : new String[]{"viewCount", "date"}) {          // the popular and the brand new
            JSONArray a = get("search?part=id&type=video&maxResults=50&regionCode=DK&relevanceLanguage=da&safeSearch=moderate&videoEmbeddable=true"
                    + "&order=" + order + "&publishedAfter=" + Net.enc(after) + "&q=" + Net.enc(q)).optJSONArray("items");
            if (a != null) for (int i = 0; i < a.length(); i++) {
                String id = a.getJSONObject(i).optJSONObject("id") == null ? "" : a.getJSONObject(i).optJSONObject("id").optString("videoId");
                if (!id.isEmpty() && !ids.contains(id)) ids.add(id);
            }
            if ("doc".equals(cat) || "pod".equals(cat)) break;              // slower categories: popular is enough
        }
        List<Item> out = new ArrayList<>();
        for (int i = 0; i < ids.size(); i += 50) out.addAll(details(ids.subList(i, Math.min(ids.size(), i + 50)), cat, false));
        rank(out);
        return out;
    }

    /** Video details (1 quota unit per 50): filters out Shorts, non-Danish audio and blocked embeds, keeps the stats. */
    static List<Item> details(List<String> ids, String cat, boolean trending) throws Exception {
        JSONObject j = trending
                ? get("videos?part=snippet,statistics,contentDetails,status&chart=mostPopular&regionCode=DK&maxResults=50")
                : get("videos?part=snippet,statistics,contentDetails,status&id=" + Net.enc(String.join(",", ids)));
        JSONArray a = j.optJSONArray("items");
        List<Item> l = new ArrayList<>(), loose = new ArrayList<>();
        Set<String> chans = new LinkedHashSet<>();
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject v = a.getJSONObject(i), sn = v.optJSONObject("snippet"), st = v.optJSONObject("statistics"), cd = v.optJSONObject("contentDetails"), su = v.optJSONObject("status");
            if (sn == null || cd == null) continue;
            if (su != null && !su.optBoolean("embeddable", true)) continue;
            if (!"none".equals(sn.optString("liveBroadcastContent", "none"))) continue;
            long secs = dur(cd.optString("duration"));
            if (secs < 75) continue;                                         // Shorts and teasers
            String al = sn.optString("defaultAudioLanguage", sn.optString("defaultLanguage", "")).toLowerCase(Locale.ROOT);
            boolean da = al.startsWith("da");
            if (!al.isEmpty() && !da) continue;
            Item it = new Item();
            it.kind = "yt";
            it.id = v.optString("id");
            it.title = sn.optString("title");
            it.desc = sn.optString("description");
            it.studio = sn.optString("channelTitle");
            it.genre = sn.optString("channelId");
            it.group = name(cat);
            it.url = "yt:@" + cat;
            long views = st == null ? 0 : st.optLong("viewCount"), likes = st == null ? 0 : st.optLong("likeCount"), com = st == null ? 0 : st.optLong("commentCount");
            long pub = parse(sn.optString("publishedAt"));
            it.sub = it.studio + " · " + views(views) + " · " + age(pub) + " · " + (secs / 60) + " min";
            it.rating = String.valueOf(score(views, likes, com, pub));
            JSONObject th = sn.optJSONObject("thumbnails");
            JSONObject best = th == null ? null : th.optJSONObject("maxres") != null ? th.optJSONObject("maxres") : th.optJSONObject("high");
            it.img = best != null ? best.optString("url") : "https://i.ytimg.com/vi/" + it.id + "/hqdefault.jpg";
            it.art = it.img;
            (da ? l : loose).add(it);
            chans.add(it.genre + "\t" + it.studio);
        }
        if (trending && l.size() < 12) l.addAll(loose);                     // Trending DK: Danish first, then what Denmark watches
        else if (!trending) l.addAll(loose.subList(0, Math.min(loose.size(), Math.max(0, 25 - l.size()))));   // relevanceLanguage=da already narrowed these
        Store.addFound(chans, cat);
        if (trending) rank(l);
        return l;
    }

    /** Smaller Danish channels found along the way (under 60 000 subscribers), with their newest finds. */
    static List<Item> rising() throws Exception {
        List<Item> all = new ArrayList<>();
        for (String[] c : CATS) { List<Item> m = mem.get(c[0]); if (m != null) all.addAll(m); }
        if (all.isEmpty()) for (String[] c : CATS) if (!"trend".equals(c[0])) { try { all.addAll(list(c[0])); } catch (Exception ignored) { } break; }
        Set<String> ch = new LinkedHashSet<>();
        for (Item it : all) if (!it.genre.isEmpty()) ch.add(it.genre);
        Set<String> small = new HashSet<>();
        List<String> l = new ArrayList<>(ch);
        for (int i = 0; i < l.size() && i < 150; i += 50) {
            JSONArray a = get("channels?part=statistics,snippet&id=" + Net.enc(String.join(",", l.subList(i, Math.min(l.size(), i + 50))))).optJSONArray("items");
            if (a != null) for (int k = 0; k < a.length(); k++) {
                JSONObject c = a.getJSONObject(k), st = c.optJSONObject("statistics"), sn = c.optJSONObject("snippet");
                long subs = st == null ? 0 : st.optLong("subscriberCount");
                String country = sn == null ? "" : sn.optString("country");
                if (subs > 0 && subs < 60_000 && (country.isEmpty() || "DK".equals(country))) small.add(c.optString("id"));
            }
        }
        List<Item> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Item it : all) if (small.contains(it.genre) && seen.add(it.id)) { Item c = it.copy(); c.group = name("rising"); c.url = "yt:@rising"; out.add(c); }
        rank(out);
        return out;
    }

    /** Popularity (log views), speed (views per day), engagement and freshness. */
    static double score(long views, long likes, long com, long pub) {
        double days = Math.max(0.5, (System.currentTimeMillis() - pub) / 86_400_000.0);
        double eng = views > 0 ? (likes + 3.0 * com) / views : 0;
        return 0.6 * Math.log10(1 + views) + 1.0 * Math.log10(1 + views / days) + 12 * Math.min(eng, 0.15) - days / 40.0;
    }

    /** Best first, but never the same order twice, and recently watched ones go to the back. */
    static void rank(List<Item> l) {
        Set<String> seen = new HashSet<>(Store.recent());
        Collections.sort(l, (a, b) -> {
            double sa = Double.parseDouble(a.rating.isEmpty() ? "0" : a.rating) + R.nextDouble() * 0.6 - (seen.contains(a.key()) ? 4 : 0);
            double sb = Double.parseDouble(b.rating.isEmpty() ? "0" : b.rating) + R.nextDouble() * 0.6 - (seen.contains(b.key()) ? 4 : 0);
            return Double.compare(sb, sa);
        });
    }

    /** Endless channel for one category: a video it has not shown lately. */
    public static Item pick(String cat) throws Exception {
        List<Item> l = list(cat);
        if (l.isEmpty()) throw new Exception("Ingen danske videoer fundet i " + name(cat));
        // 2.3: was "a random one of the top 20 not seen yet": the top of a popularity ranking is a few big channels,
        // so the same channels came back all the time. Now the top 80 go through Variety (channel first, channel
        // cooldown that survives restarts, title history, exploration of the least-shown channels).
        return Endless.pick(l.size() > 80 ? l.subList(0, 80) : l);
    }

    public static List<Item> channels() {
        List<Item> out = new ArrayList<>();
        int n = 620;
        for (String[] c : CATS) {
            List<Item> m = mem.get(c[0]);
            out.add(DanishTV.chan("yt:@" + c[0], "DK YOUTUBE · " + c[1], n++, m == null ? "Dansk YouTube · opdateres løbende" : m.size() + " videoer lige nu", m == null || m.isEmpty() ? "" : m.get(0).img));
        }
        return out;
    }

    // ---- helpers
    static long dur(String s) {
        Matcher m = Pattern.compile("P(?:(\\d+)D)?T?(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?").matcher(s == null ? "" : s);
        if (!m.matches()) return 0;
        long t = 0;
        if (m.group(1) != null) t += Long.parseLong(m.group(1)) * 86400;
        if (m.group(2) != null) t += Long.parseLong(m.group(2)) * 3600;
        if (m.group(3) != null) t += Long.parseLong(m.group(3)) * 60;
        if (m.group(4) != null) t += Long.parseLong(m.group(4));
        return t;
    }

    static String iso(long t) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(t));
    }

    static long parse(String s) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(s.length() >= 19 ? s.substring(0, 19) : s).getTime();
        } catch (Exception e) { return System.currentTimeMillis(); }
    }

    static String views(long v) {
        if (v >= 1_000_000) return String.format(Locale.US, "%.1f mio. visninger", v / 1e6).replace('.', ',');
        if (v >= 1000) return (v / 1000) + "k visninger";
        return v + " visninger";
    }

    static String age(long t) {
        long d = (System.currentTimeMillis() - t) / 86_400_000L;
        return d <= 0 ? "i dag" : d == 1 ? "i går" : d < 30 ? d + " dage siden" : (d / 30) + " md. siden";
    }

    static JSONArray toJson(List<Item> l) throws Exception {
        JSONArray a = new JSONArray();
        for (Item it : l) a.put(new JSONObject().put("i", it.id).put("t", it.title).put("d", it.desc.length() > 600 ? it.desc.substring(0, 600) : it.desc)
                .put("s", it.sub).put("c", it.studio).put("ci", it.genre).put("im", it.img).put("sc", it.rating));
        return a;
    }

    static List<Item> fromJson(JSONArray a, String cat) throws Exception {
        List<Item> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            Item it = new Item();
            it.kind = "yt"; it.id = o.optString("i"); it.title = o.optString("t"); it.desc = o.optString("d"); it.sub = o.optString("s");
            it.studio = o.optString("c"); it.genre = o.optString("ci"); it.img = o.optString("im"); it.art = it.img; it.rating = o.optString("sc");
            it.group = name(cat); it.url = "yt:@" + cat;
            l.add(it);
        }
        rank(l);
        return l;
    }
}
