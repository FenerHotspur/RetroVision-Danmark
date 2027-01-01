package dk.sefblood.retrovision;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Plex Media Server: PIN sign-in, discovery, libraries, direct play, progress reporting. */
public final class Plex {
    public static boolean configured() { return !Store.plexBase().isEmpty() && !Store.plexToken().isEmpty(); }

    static Map<String, String> hdr(String token) {
        Map<String, String> h = new HashMap<>();
        h.put("Accept", "application/json");
        h.put("X-Plex-Client-Identifier", Store.clientId());
        h.put("X-Plex-Product", "RetroVision Danmark");
        h.put("X-Plex-Version", "1.0");
        h.put("X-Plex-Platform", "Android");
        h.put("X-Plex-Device", "Android TV");
        h.put("X-Plex-Device-Name", "RetroVision Danmark");
        if (token != null && !token.isEmpty()) h.put("X-Plex-Token", token);
        return h;
    }

    /** 2.1: library listings are kept 2 minutes in memory (tab switches no longer ask the server again).
     *  Every request is timed in /log ("PLEX 312 ms /library/…") so slow server vs. slow network can be told apart. */
    static final java.util.LinkedHashMap<String, Object[]> memo = new java.util.LinkedHashMap<String, Object[]>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Object[]> e) { return size() > 40; }
    };
    static final long MEMO_MS = 120_000;

    static JSONObject get(String path) throws Exception {
        boolean cacheable = path.startsWith("/library/") && !path.contains("onDeck") && !path.contains("recentlyAdded");
        String key = Store.plexBase() + path;
        if (cacheable) synchronized (memo) {
            Object[] m = memo.get(key);
            if (m != null && System.currentTimeMillis() - (Long) m[0] < MEMO_MS) return new JSONObject((String) m[1]).getJSONObject("MediaContainer");
        }
        boolean disk = cacheable && path.startsWith("/library/sections");
        if (disk && fresh.add(key)) {                                       // 2.4: first time this run: last time's list at once, the new one in the background
            String old = Pages.read(path);
            if (old != null) {
                synchronized (memo) { memo.put(key, new Object[]{System.currentTimeMillis(), old}); }
                Net.IO.execute(() -> { try { String now = fetch(path); keep(key, path, now); if (!now.equals(old) && onChange != null) onChange.run(); } catch (Exception e) { fresh.remove(key); if (onStale != null) onStale.run(); } });
                Remote.log("PLEX gemt liste " + (path.length() > 70 ? path.substring(0, 70) : path));
                return new JSONObject(old).getJSONObject("MediaContainer");
            }
        }
        String body = fetch(path);
        if (disk) keep(key, path, body); else if (cacheable) synchronized (memo) { memo.put(key, new Object[]{System.currentTimeMillis(), body}); }
        return new JSONObject(body).getJSONObject("MediaContainer");
    }

    static final java.util.Set<String> fresh = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    static volatile Runnable onChange, onStale;
    static final Backoff gate = new Backoff();
    static volatile boolean loginBad;                                       // the server answers, but refuses our login

    static void keep(String key, String path, String body) {
        synchronized (memo) { memo.put(key, new Object[]{System.currentTimeMillis(), body}); }
        Pages.write(path, body);
    }
    static void forget() { synchronized (memo) { memo.clear(); } fresh.clear(); gate.ok(); loginBad = false; Pages.clear(); }

    static String fetch(String path) throws Exception {
        long t0 = android.os.SystemClock.uptimeMillis();
        if (!gate.ready(t0)) throw new java.io.IOException("Plex svarer ikke · nyt forsøg om " + (gate.left(t0) / 1000 + 1) + " s");
        try {
            String b = ask(path, t0);
            gate.ok(); loginBad = false; Health.ok(Health.PLEX);
            return b;
        } catch (Exception e) {
            String m = String.valueOf(e.getMessage());
            if (m.startsWith("HTTP ")) { gate.ok(); loginBad = m.contains("401"); Health.bad(Health.PLEX, loginBad ? "login er udløbet" : m, false); } else { boolean first = gate.ready(android.os.SystemClock.uptimeMillis()); gate.fail(android.os.SystemClock.uptimeMillis()); if (first) Health.bad(Health.PLEX, "serveren svarer ikke", true); }
            throw e;
        }
    }

    static String ask(String path, long t0) throws Exception {
        String body, base0 = Store.plexBase();
        try {
            body = Net.text(base0 + path, hdr(Store.plexToken()));
        } catch (Exception e) {
            // 1.18: the server moved (new IP from the router) → found again. 2.3: requests that failed in parallel
            // while another one relocated (relocate() is once a minute) retry with the new address too — before,
            // they ended as "Ingen forbindelse til kilden" rows although the server had already been found.
            if (!relocate() && Store.plexBase().equals(base0)) throw e;
            body = Net.text(Store.plexBase() + path, hdr(Store.plexToken()));
        }
        long ms = android.os.SystemClock.uptimeMillis() - t0;
        Remote.log("PLEX " + ms + " ms " + body.length() / 1024 + " KB " + (path.length() > 70 ? path.substring(0, 70) : path).replaceAll("X-Plex-Token=[^&]*", ""));
        return body;
    }

    static long relocAt;

    /**
     * 1.18: when the saved address stops answering, look for the same server again: on the local network (GDM),
     * then through plex.tv. Saves the new address and remembers the old one, so saved pictures keep working.
     * At most once a minute. Returns true when a new, answering address was saved.
     */
    static synchronized boolean relocate() {
        long now = System.currentTimeMillis();
        if (now - relocAt < 60_000 || Store.plexToken().isEmpty()) return false;
        relocAt = now;
        String old = Store.plexBase(), tok = Store.plexToken(), name = Store.plexName(), found = null;
        if (!old.isEmpty() && ok(old, tok)) return false;
        List<String[]> l = discover();
        for (String[] x : l) if (!x[1].equals(old) && (name.isEmpty() || l.size() == 1 || x[0].equalsIgnoreCase(name)) && ok(x[1], tok)) { found = x[1]; break; }
        if (found == null) try { String[] r = findServer(tok); if (r != null && !r[1].equals(old)) found = r[1]; } catch (Exception ignored) { }
        if (found == null) return false;
        if (!old.isEmpty()) Store.put("pbase_prev", old);
        Store.setPlexBase(found);
        Brain.log("Plex flyttet: " + old + " → " + found);
        return true;
    }

    /** Picture and stream addresses saved with an earlier server address point to the current one. */
    public static String fix(String url) {
        if (url == null || url.isEmpty()) return url;
        String prev = Store.s("pbase_prev", ""), cur = Store.plexBase();
        return !prev.isEmpty() && !cur.isEmpty() && url.startsWith(prev) ? cur + url.substring(prev.length()) : url;
    }

    /** [key, title, type] of each library. */
    public static List<String[]> sections() throws Exception {
        JSONArray a = get("/library/sections").optJSONArray("Directory");
        List<String[]> l = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject d = a.getJSONObject(i);
            l.add(new String[]{d.optString("key"), d.optString("title"), d.optString("type")});
        }
        return l;
    }

    /** Family and animation titles from the user's own Plex libraries, found through each library's genre list. */
    public static List<RetroView.Row> kidsShelves() throws Exception {
        List<RetroView.Row> out = new ArrayList<>();
        String[] want = {"animation", "family", "children", "kids", "familie", "børn", "tegnefilm", "anime"};
        for (String[] s : sections()) {
            boolean show = "show".equals(s[2]);
            if (!"movie".equals(s[2]) && !show) continue;
            JSONArray g = get("/library/sections/" + s[0] + "/genre").optJSONArray("Directory");
            if (g == null) continue;
            List<Item> got = new ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (int i = 0; i < g.length() && got.size() < 60; i++) {
                JSONObject d = g.getJSONObject(i);
                String t = d.optString("title").toLowerCase();
                boolean ok = false;
                for (String w : want) if (t.contains(w)) ok = true;
                if (!ok) continue;
                for (Item it : items("/library/sections/" + s[0] + "/all?type=" + (show ? 2 : 1) + "&genre=" + d.optString("key") + "&sort=titleSort&X-Plex-Container-Start=0&X-Plex-Container-Size=60", "Børn · " + s[1]))
                    if (seen.add(it.id)) got.add(it);
            }
            if (got.isEmpty()) continue;
            RetroView.Row r = new RetroView.Row("Børn · " + s[1] + " (Plex)"); r.items.addAll(got); out.add(r);
        }
        return out;
    }

    /** 2.4: the 18+ shelf. Films marked erotic by genre or X rating, and films in an own Plex collection called "18+", "Voksen" or "Erotik". */
    static java.util.LinkedHashMap<String, List<Item>> adult() throws Exception {
        java.util.LinkedHashMap<String, List<Item>> out = new java.util.LinkedHashMap<>();
        for (String[] s : sections()) {
            if (!"movie".equals(s[2])) continue;
            List<String> paths = new ArrayList<>(), names = new ArrayList<>();
            try { JSONArray c = new JSONObject(fetch("/library/sections/" + s[0] + "/collections")).getJSONObject("MediaContainer").optJSONArray("Metadata");
                if (c != null) for (int i = 0; i < c.length(); i++) { String t = c.getJSONObject(i).optString("title"); if (Adult.collection(t)) { paths.add("/library/collections/" + c.getJSONObject(i).optString("ratingKey") + "/children"); names.add(t); } } } catch (Exception e) { Remote.log("18+ samlinger: " + e.getMessage()); }
            paths.add("/library/sections/" + s[0] + "/all?type=1&sort=titleSort&X-Plex-Container-Start=0&X-Plex-Container-Size=3000"); names.add(s[1]);
            for (int k = 0; k < paths.size(); k++) {
                boolean own = k < paths.size() - 1;
                JSONArray a = new JSONObject(fetch(paths.get(k))).getJSONObject("MediaContainer").optJSONArray("Metadata");
                List<Item> l = new ArrayList<>();
                if (a != null) for (int i = 0; i < a.length(); i++) {
                    JSONObject m = a.getJSONObject(i); List<String> g = new ArrayList<>(); JSONArray ga = m.optJSONArray("Genre");
                    if (ga != null) for (int j = 0; j < ga.length(); j++) g.add(ga.getJSONObject(j).optString("tag"));
                    if (!"movie".equals(m.optString("type")) || !own && !Adult.marked(g, m.optString("contentRating")) || Adult.never(g, m.optString("title") + " " + m.optString("originalTitle"), m.optString("summary"))) continue;
                    Item it = toItem(m, "Voksen 18+"); if (it == null || junk(it.title)) continue;
                    it.vhs = true; if (!m.optString("thumb").isEmpty()) it.img = photo(m.optString("thumb"), 400, 600); if (!m.optString("art").isEmpty()) it.art = photo(m.optString("art"), 1280, 720);
                    l.add(it);
                }
                if (!l.isEmpty()) out.put(own ? "18+ · " + names.get(k) : "18+ · " + names.get(k) + " (Plex)", l);
            }
        }
        return out;
    }

    public static List<Item> items(String path, String group) throws Exception { return items(path, group, false); }

    /** vhs = true turns movies into tapes for the VHS store: the real poster as cover, fanart for the back. */
    /** Untitled media fragments (ID-code names, split audio/video streams) are not shown as films. */
    /** File-name titles ("Anne-Linnet-Ban_DRTV-20240300_FullHDp50_16x9") read as plain titles. */
    static String tidy(String t) {
        String s = t.replaceAll("(?i)[_ ](full)?hd\\w*|[_ ]\\d+x\\d+|[_ ](drtv|tv2)-?\\d{6,}|[_ ]videoma\\w*|[_ ]\\d{3,4}p\\d*", " ");
        s = s.replace('_', ' ').replaceAll("\\s+", " ").trim();
        if (!s.contains(" ")) s = s.replace('-', ' ');
        return s.isEmpty() ? t : s;
    }

    static boolean junk(String t) {
        if (t == null) return true;
        String s = t.toLowerCase();
        return s.matches("^[0-9a-f]{8}-[0-9a-f]{4}-.*") || s.matches(".*_(audio|video)_\\d+$") || s.matches("^[0-9a-f]{24,}.*");
    }

    public static List<Item> items(String path, String group, boolean vhs) throws Exception {
        JSONArray a = get(path).optJSONArray("Metadata");
        List<Item> l = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.getJSONObject(i);
            Item it = toItem(m, group);
            if (it == null || junk(it.title)) continue;
            if (it.title.contains("_")) it.title = tidy(it.title);
            if (vhs) {
                if (!"movie".equals(it.plexType) && !"show".equals(it.plexType)) continue;
                it.vhs = true;
                String th = m.optString("thumb"), art = m.optString("art");
                if (!th.isEmpty()) it.img = photo(th, 400, 600);
                if (!art.isEmpty()) it.art = photo(art, 1280, 720);
            }
            if (it.art.isEmpty()) {                                          // backdrop for the cinema home screen (episodes: the show's)
                String art = m.optString("art", m.optString("grandparentArt", ""));
                if (!art.isEmpty()) it.art = photo(art, 1920, 1080);
            }
            l.add(it);
        }
        return l;
    }

    static Item toItem(JSONObject m, String group) {
        String type = m.optString("type");
        Item it = new Item();
        it.kind = "plex";
        it.group = group;
        it.plexType = type;
        it.id = m.optString("ratingKey");
        it.title = m.optString("title");
        it.desc = m.optString("summary");
        it.img = m.optString("thumb");
        it.offset = m.optLong("viewOffset");
        it.duration = m.optLong("duration");
        it.seen = "show".equals(type) ? m.optInt("leafCount") > 0 && m.optInt("viewedLeafCount") >= m.optInt("leafCount") : m.optInt("viewCount") > 0 && it.offset == 0;
        String year = m.has("year") ? String.valueOf(m.optInt("year")) : "";
        switch (type) {
            case "movie": it.sub = year + (it.duration > 0 ? " · " + it.duration / 60000 + " min" : ""); break;
            case "episode":
                it.title = m.optString("grandparentTitle");
                it.sub = "S" + m.optInt("parentIndex") + "E" + m.optInt("index") + " · " + m.optString("title");
                if (!m.optString("grandparentThumb").isEmpty()) it.img = m.optString("grandparentThumb");
                break;
            case "show": it.sub = year + " · " + m.optInt("leafCount") + " episoder"; break;
            case "season":
                it.plexType = "show";
                it.id = m.optString("parentRatingKey");
                it.title = m.optString("parentTitle");
                it.sub = m.optString("title");
                if (!m.optString("parentThumb").isEmpty()) it.img = m.optString("parentThumb");
                break;
            default: return null;
        }
        JSONArray media = m.optJSONArray("Media");
        if (media != null && media.length() > 0) {
            JSONArray parts = media.optJSONObject(0).optJSONArray("Part");
            if (parts != null && parts.length() > 0) it.partKey = parts.optJSONObject(0).optString("key");
            JSONObject m0 = media.optJSONObject(0);
            it.vc = m0.optString("videoCodec");
            String vp = m0.optString("videoProfile");
            if (!vp.isEmpty()) it.vc += "/" + vp;                    // e.g. hevc/main 10: only that variant is converted
            if (m0.optBoolean("DOVIPresent")) it.vc += "/dovi";
            it.ac = m0.optString("audioCodec");                       // 2.1: dca, truehd, eac3, ac3, aac …
        }
        if (!it.img.isEmpty()) it.img = photo(it.img, 480, 270);
        it.studio = m.optString("studio");
        it.rating = m.optString("contentRating");
        it.genre = tags(m.optJSONArray("Genre"), 2);
        it.director = tags(m.optJSONArray("Director"), 1);
        JSONObject ub = m.optJSONObject("UltraBlurColors");
        if (ub != null) try { it.tint = 0xFF000000 | Integer.parseInt(ub.optString("bottomLeft", ub.optString("topLeft")), 16); } catch (Exception ignored) { }
        return it;
    }

    static String photo(String path, int w, int h) {
        return Store.plexBase() + "/photo/:/transcode?width=" + w + "&height=" + h + "&minSize=1&upscale=1&url=" + Net.enc(path) + "&X-Plex-Token=" + Store.plexToken();
    }

    static String tags(JSONArray a, int max) {
        if (a == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < a.length() && i < max; i++) { if (b.length() > 0) b.append(", "); b.append(a.optJSONObject(i).optString("tag")); }
        return b.toString();
    }

    /** External subtitle files Plex can serve: {label, url, lang}. */
    public static List<String[]> subtitles(String id) throws Exception {
        List<String[]> l = new ArrayList<>();
        JSONArray md = get("/library/metadata/" + id).optJSONArray("Metadata");
        if (md == null || md.length() == 0) return l;
        JSONArray media = md.getJSONObject(0).optJSONArray("Media");
        if (media == null || media.length() == 0) return l;
        JSONArray parts = media.getJSONObject(0).optJSONArray("Part");
        if (parts == null || parts.length() == 0) return l;
        JSONArray st = parts.getJSONObject(0).optJSONArray("Stream");
        if (st == null) return l;
        for (int i = 0; i < st.length(); i++) {
            JSONObject s = st.getJSONObject(i);
            if (s.optInt("streamType") != 3 || s.optString("key").isEmpty()) continue;
            String code = s.optString("languageCode", s.optString("languageTag"));
            String lang = code.startsWith("da") ? "da" : code.startsWith("en") ? "en" : code;
            l.add(new String[]{s.optString("displayTitle", s.optString("language", "Undertekst")), Store.plexBase() + s.optString("key") + "?X-Plex-Token=" + Store.plexToken(), lang});
        }
        return l;
    }

    /** 2.5: what the player wants to know about a title: where the intro and the end credits are, thumbnails for the timeline, the next episode. */
    static final class Extra { long introA, introB, credits; String thumbs = ""; Item next; }

    static Extra extra(Item it) throws Exception {
        Extra x = new Extra();
        JSONArray md = get("/library/metadata/" + it.id + "?includeMarkers=1").optJSONArray("Metadata");
        if (md == null || md.length() == 0) return x;
        JSONObject m = md.getJSONObject(0);
        JSONArray mk = m.optJSONArray("Marker");
        if (mk != null) for (int i = 0; i < mk.length(); i++) {
            JSONObject k = mk.getJSONObject(i);
            if ("intro".equals(k.optString("type")) && x.introB == 0) { x.introA = k.optLong("startTimeOffset"); x.introB = k.optLong("endTimeOffset"); }
            if ("credits".equals(k.optString("type"))) x.credits = k.optLong("startTimeOffset");      // the last one: some episodes have a scene in between
        }
        JSONArray media = m.optJSONArray("Media");
        JSONArray parts = media == null || media.length() == 0 ? null : media.getJSONObject(0).optJSONArray("Part");
        if (parts != null && parts.length() > 0 && parts.getJSONObject(0).optString("indexes").contains("sd")) x.thumbs = "/library/parts/" + parts.getJSONObject(0).optString("id") + "/indexes/sd/";
        String show = m.optString("grandparentRatingKey");
        if ("episode".equals(m.optString("type")) && !show.isEmpty()) {
            List<Item> l = items("/library/metadata/" + show + "/allLeaves", it.group);
            for (int i = 0; i + 1 < l.size(); i++) if (l.get(i).id.equals(it.id)) { if (Play.follows(l.get(i).sub, l.get(i + 1).sub)) x.next = l.get(i + 1); break; }
        }
        return x;
    }
    static String thumb(Extra x, long ms) { return x == null || x.thumbs.isEmpty() ? "" : Store.plexBase() + x.thumbs + ms / 10_000 * 10_000 + "?X-Plex-Token=" + Store.plexToken(); }

    /** Video formats that played as sound only on this TV, so they go through Plex's converter from now on. */
    public static volatile boolean dolbyVisionOk = true;   // set from the TV's display capabilities

    public static boolean needsVideoTranscode(Item it) {
        if (it.vc.isEmpty()) return false;
        String v = it.vc.toLowerCase();
        if (v.contains("dovi") && !dolbyVisionOk) return true;      // Dolby Vision on a set without it plays black
        // Old PC formats Android TV has no video decoder for (XviD/DivX in AVI, WMV/ASF, MPEG-1/2, VC-1, Real):
        // the sound plays over a black screen, so these always go through Plex's converter.
        for (String old : new String[]{"mpeg4", "msmpeg4", "divx", "xvid", "wmv", "vc1", "mpeg1", "mpeg2", "rv", "h263"})
            if (v.startsWith(old)) return true;
        return Store.badCodecs().contains(v);
    }

    /** 2.1: a Plex audio codec the device has no decoder for plays as picture WITHOUT sound in MediaPlayer
     *  (e.g. DTS "dca" or TrueHD on most TV boxes). Checked against the device's own decoders, cached. */
    static final java.util.Map<String, Boolean> audioDec = new java.util.HashMap<>();
    public static synchronized boolean needsAudioTranscode(Item it) {
        String a = it.ac == null ? "" : it.ac.toLowerCase();
        String mime;
        switch (a) {
            case "dca": case "dts": case "dca-ma": mime = "audio/vnd.dts"; break;
            case "truehd": mime = "audio/true-hd"; break;
            case "eac3": mime = "audio/eac3"; break;
            case "ac3": mime = "audio/ac3"; break;
            case "opus": mime = "audio/opus"; break;
            case "flac": mime = "audio/flac"; break;
            default: return false;                                  // aac, mp3, unknown: play directly as before
        }
        Boolean ok = audioDec.get(mime);
        if (ok == null) {
            ok = false;
            try {
                for (android.media.MediaCodecInfo ci : new android.media.MediaCodecList(android.media.MediaCodecList.ALL_CODECS).getCodecInfos()) {
                    if (ci.isEncoder()) continue;
                    for (String t : ci.getSupportedTypes()) if (t.equalsIgnoreCase(mime)) ok = true;
                }
            } catch (Exception e) { ok = true; }                     // cannot tell: keep the old behaviour
            audioDec.put(mime, ok);
            Remote.log("lyd: dekoder " + mime + " = " + (ok ? "ja" : "NEJ"));
        }
        return !ok;
    }

    /** Video stream copied, only the sound converted (AAC) by Plex (cheap for the server, sound guaranteed).
     *  2.1: no X-Plex-Client-Profile-Extra (Plex logged "video transcode target already exists" and ignored it). */
    public static String audioTranscodeUrl(Item it) {
        return transcodeUrl(it, false) + "&directStreamAudio=0";
    }

    /** Ends our Plex transcode session (it ran on until Plex timed it out). Harmless if none is running. */
    public static void stopTranscode() {
        try { Net.text(Store.plexBase() + "/video/:/transcode/universal/stop?session=" + Store.clientId(), hdr(Store.plexToken())); Remote.log("PLEX omkodning stoppet"); }
        catch (Exception ignored) { }
    }

    public static String playUrl(Item it) { return Store.plexBase() + it.partKey + "?X-Plex-Token=" + Store.plexToken(); }

    public static String transcodeUrl(Item it) { return transcodeUrl(it, false); }

    /** video = true: the picture itself is converted to H.264, for files the TV can only play as sound.
     *  subtitles=none: the app draws subtitles itself; without it Plex burned a text track into the picture, which
     *  turned a cheap video copy into a full software video transcode (Plex log, Andor S1E5, 2026-12-17).
     *  No &offset=: open from 0 and seek after prepare (see PlayerActivity.videoFallback). */
    public static String transcodeUrl(Item it, boolean video) {
        return Store.plexBase() + "/video/:/transcode/universal/start.m3u8?path=" + Net.enc("/library/metadata/" + it.id)
                + "&mediaIndex=0&partIndex=0&protocol=hls&fastSeek=1&subtitles=none&directPlay=0&directStream=" + (video ? "0&videoCodec=h264&maxVideoBitrate=8000" : "1") + "&videoResolution=1920x1080"
                + "&session=" + Store.clientId() + "&X-Plex-Client-Identifier=" + Store.clientId()
                + "&X-Plex-Product=RetroVision%20Danmark&X-Plex-Platform=Android&X-Plex-Token=" + Store.plexToken();
    }

    public static void timeline(Item it, long pos, long dur, String state) {
        try {
            Net.text(Store.plexBase() + "/:/timeline?ratingKey=" + it.id + "&key=" + Net.enc("/library/metadata/" + it.id)
                    + "&state=" + state + "&time=" + pos + "&duration=" + dur, hdr(Store.plexToken()));
        } catch (Exception ignored) { }
    }

    // ---- PIN sign-in (plex.tv/link)
    public static JSONObject pinCreate() throws Exception {
        return new JSONObject(Net.text("https://plex.tv/api/v2/pins?strong=false", hdr(null), "POST", 10000));
    }

    public static String pinCheck(long id) throws Exception {
        String t = new JSONObject(Net.text("https://plex.tv/api/v2/pins/" + id, hdr(null))).optString("authToken");
        return t == null || t.equals("null") ? "" : t;
    }

    /** Finds a reachable server for this account: {name, base}. Local connections first. */
    public static String[] findServer(String token) throws Exception {
        JSONArray res = new JSONArray(Net.text("https://plex.tv/api/v2/resources?includeHttps=1&includeRelay=0", hdr(token)));
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < res.length(); i++) {
                JSONObject r = res.getJSONObject(i);
                if (!r.optString("provides").contains("server")) continue;
                JSONArray cons = r.optJSONArray("connections");
                if (cons == null) continue;
                for (int j = 0; j < cons.length(); j++) {
                    JSONObject c = cons.getJSONObject(j);
                    boolean local = c.optBoolean("local");
                    if ((pass == 0) != local) continue;
                    String base = local ? "http://" + c.optString("address") + ":" + c.optInt("port") : c.optString("uri");
                    if (ok(base, token)) return new String[]{r.optString("name"), base};
                }
            }
        }
        return null;
    }

    static boolean ok(String base, String token) {
        try { Net.text(base + "/identity", hdr(token), "GET", 3000); return true; } catch (Exception e) { return false; }
    }

    /** GDM discovery on the local network: list of {name, base}. */
    public static List<String[]> discover() {
        List<String[]> l = new ArrayList<>();
        try (DatagramSocket s = new DatagramSocket()) {
            s.setBroadcast(true);
            s.setSoTimeout(2500);
            byte[] q = "M-SEARCH * HTTP/1.1\r\n\r\n".getBytes("UTF-8");
            s.send(new DatagramPacket(q, q.length, InetAddress.getByName("255.255.255.255"), 32414));
            byte[] buf = new byte[2048];
            while (true) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                try { s.receive(p); } catch (SocketTimeoutException e) { break; }
                String msg = new String(p.getData(), 0, p.getLength(), "UTF-8");
                String name = "Plex", port = "32400";
                for (String line : msg.split("\r\n")) {
                    if (line.startsWith("Name:")) name = line.substring(5).trim();
                    if (line.startsWith("Port:")) port = line.substring(5).trim();
                }
                String base = "http://" + p.getAddress().getHostAddress() + ":" + port;
                boolean dup = false;
                for (String[] x : l) if (x[1].equals(base)) dup = true;
                if (!dup) l.add(new String[]{name, base});
            }
        } catch (Exception ignored) { }
        return l;
    }
}
