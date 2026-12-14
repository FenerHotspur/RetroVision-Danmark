package dk.sefblood.retrovision;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 1.19 — client for the open addon protocol used by Stremio and Nuvio (Nuvio reads the same manifest URLs).
 * An addon is a web address that answers JSON: /manifest.json, then /{resource}/{type}/{id}[/{extra}].json for
 * catalog, meta, stream and subtitles. RetroVision only reads JSON from it; no addon code is ever run here.
 *
 * Defaults: Cinemeta (the protocol's official catalog/metadata addon, no key) and OpenSubtitles v3 (subtitles).
 * Playback is limited to what this player can legally and technically play: direct http(s) video and YouTube
 * (trailers). Torrent / magnet results (infoHash) are never used; they are counted and reported, nothing more.
 *
 * Storage: installed manifest URLs in "addons" (JSON array). Responses are cached on disk (cache/addon/), catalogs 6 h,
 * manifests and metadata 24 h, so browsing does not repeat requests.
 */
final class Addons {
    static final String CINEMETA = "https://v3-cinemeta.strem.io/manifest.json";
    static final String OPENSUBS = "https://opensubtitles-v3.strem.io/manifest.json";
    static final long H = 3_600_000L;

    static final class Addon {
        String url, base, id, name, version, desc;
        JSONObject m;
        boolean has(String res, String type, String id) {
            JSONArray r = m.optJSONArray("resources");
            if (r == null) return false;
            for (int i = 0; i < r.length(); i++) {
                Object o = r.opt(i);
                if (o instanceof String) { if (res.equals(o) && typeOk(m.optJSONArray("types"), type) && prefixOk(m.optJSONArray("idPrefixes"), id)) return true; }
                else if (o instanceof JSONObject) {
                    JSONObject j = (JSONObject) o;
                    if (!res.equals(j.optString("name"))) continue;
                    JSONArray ty = j.has("types") ? j.optJSONArray("types") : m.optJSONArray("types");
                    JSONArray px = j.has("idPrefixes") ? j.optJSONArray("idPrefixes") : m.optJSONArray("idPrefixes");
                    if (typeOk(ty, type) && prefixOk(px, id)) return true;
                }
            }
            return false;
        }
        String resources() {
            List<String> l = new ArrayList<>();
            JSONArray r = m.optJSONArray("resources");
            if (r != null) for (int i = 0; i < r.length(); i++) { Object o = r.opt(i); l.add(o instanceof JSONObject ? ((JSONObject) o).optString("name") : String.valueOf(o)); }
            return String.join(", ", l);
        }
    }

    static boolean typeOk(JSONArray a, String t) {
        if (a == null || t == null) return true;
        for (int i = 0; i < a.length(); i++) if (t.equals(a.optString(i))) return true;
        return false;
    }

    static boolean prefixOk(JSONArray a, String id) {
        if (a == null || id == null) return true;
        for (int i = 0; i < a.length(); i++) if (id.startsWith(a.optString(i))) return true;
        return false;
    }

    // ------------------------------------------------------------------ installed addons
    static List<String> urls() {
        String s = Store.s("addons", "");
        List<String> l = new ArrayList<>();
        if (s.isEmpty()) { l.add(CINEMETA); l.add(OPENSUBS); return l; }
        try { JSONArray a = new JSONArray(s); for (int i = 0; i < a.length(); i++) l.add(a.getString(i)); } catch (Exception ignored) { }
        return l;
    }

    static void saveUrls(List<String> l) { Store.put("addons", new JSONArray(l)); mem.clear(); }

    /** stremio://… and bare hosts become https://…/manifest.json. */
    static String norm(String u) {
        u = u.trim();
        if (u.startsWith("stremio://")) u = "https://" + u.substring(10);
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
        if (!u.endsWith("/manifest.json")) u = u.replaceAll("/+$", "") + "/manifest.json";
        return u;
    }

    static final Map<String, Addon> mem = Collections.synchronizedMap(new HashMap<>());

    static Addon load(String url, boolean fresh) throws Exception {
        Addon a = fresh ? null : mem.get(url);
        if (a != null) return a;
        JSONObject m = new JSONObject(get(url, fresh ? 0 : 24 * H));
        if (m.optString("id").isEmpty() || m.optString("name").isEmpty() || m.optJSONArray("resources") == null)
            throw new Exception("Ikke et gyldigt addon-manifest (mangler id, name eller resources)");
        a = new Addon();
        a.url = url; a.base = url.substring(0, url.length() - "/manifest.json".length());
        a.m = m; a.id = m.optString("id"); a.name = m.optString("name"); a.version = m.optString("version"); a.desc = m.optString("description");
        mem.put(url, a);
        return a;
    }

    /** Every installed addon that answers; failures are skipped (a dead addon never blocks the others). */
    static List<Addon> all() {
        List<Addon> out = new ArrayList<>();
        for (String u : urls()) try { out.add(load(u, false)); } catch (Exception ignored) { }
        return out;
    }

    static Addon install(String raw) throws Exception {
        String u = norm(raw);
        Addon a = load(u, true);
        List<String> l = urls();
        if (!l.contains(u)) { l.add(u); saveUrls(l); }
        return a;
    }

    static void remove(String url) { List<String> l = urls(); l.remove(url); saveUrls(l); }

    /** Manifest plus one real request to the first thing it offers; a readable verdict for the settings screen. */
    static String test(String url) {
        long t0 = System.currentTimeMillis();
        try {
            Addon a = load(url, true);
            String extra = "";
            JSONArray cs = a.m.optJSONArray("catalogs");
            if (cs != null && cs.length() > 0) {
                JSONObject c = cs.getJSONObject(0);
                if (!required(c)) { int n = catalogRaw(a, c.optString("type"), c.optString("id"), "", 0).length(); extra = " · katalog '" + c.optString("name", c.optString("id")) + "': " + n + " titler"; }
            }
            return "OK · " + a.name + " " + a.version + " · " + a.resources() + extra + " · " + (System.currentTimeMillis() - t0) + " ms";
        } catch (Exception e) {
            return "FEJL · " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    static boolean required(JSONObject cat) {
        JSONArray ex = cat.optJSONArray("extra");
        if (ex != null) for (int i = 0; i < ex.length(); i++) { JSONObject e = ex.optJSONObject(i); if (e != null && e.optBoolean("isRequired") && !"skip".equals(e.optString("name"))) return true; }
        JSONArray rq = cat.optJSONArray("extraRequired");
        return rq != null && rq.length() > 0;
    }

    static boolean supports(JSONObject cat, String extra) {
        JSONArray ex = cat.optJSONArray("extra");
        if (ex != null) for (int i = 0; i < ex.length(); i++) { JSONObject e = ex.optJSONObject(i); if (e != null && extra.equals(e.optString("name"))) return true; }
        JSONArray es = cat.optJSONArray("extraSupported");
        if (es != null) for (int i = 0; i < es.length(); i++) if (extra.equals(es.optString(i))) return true;
        return false;
    }

    static List<String> options(JSONObject cat, String extra) {
        List<String> l = new ArrayList<>();
        JSONArray ex = cat.optJSONArray("extra");
        if (ex != null) for (int i = 0; i < ex.length(); i++) {
            JSONObject e = ex.optJSONObject(i);
            if (e != null && extra.equals(e.optString("name"))) { JSONArray o = e.optJSONArray("options"); if (o != null) for (int j = 0; j < o.length(); j++) l.add(o.optString(j)); }
        }
        return l;
    }

    // ------------------------------------------------------------------ resources
    static String url(Addon a, String res, String type, String id, String extra) {
        return a.base + "/" + res + "/" + type + "/" + Net.enc(id) + (extra.isEmpty() ? "" : "/" + extra) + ".json";
    }

    /** "genre=Horror" + skip → "genre=Horror&skip=50" with the values encoded. */
    static String extra(String kv, int skip) {
        StringBuilder b = new StringBuilder();
        if (!kv.isEmpty()) for (String p : kv.split("&")) { int i = p.indexOf('='); if (i > 0) { if (b.length() > 0) b.append('&'); b.append(p, 0, i).append('=').append(Net.enc(p.substring(i + 1))); } }
        if (skip > 0) { if (b.length() > 0) b.append('&'); b.append("skip=").append(skip); }
        return b.toString();
    }

    static JSONArray catalogRaw(Addon a, String type, String id, String kv, int skip) throws Exception {
        JSONArray m = new JSONObject(get(url(a, "catalog", type, id, extra(kv, skip)), 6 * H)).optJSONArray("metas");
        return m == null ? new JSONArray() : m;
    }

    /** One page of a catalog as VHS tapes. */
    static List<Item> catalog(Addon a, String type, String id, String kv, int skip, String group) throws Exception {
        JSONArray m = catalogRaw(a, type, id, kv, skip);
        List<Item> l = new ArrayList<>();
        for (int i = 0; i < m.length(); i++) { Item it = toItem(m.optJSONObject(i), type, group); if (it != null) l.add(it); }
        return l;
    }

    /** Search in every installed catalog that says it can search. */
    static List<Item> search(String q, String type) {
        List<Item> l = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Addon a : all()) {
            JSONArray cs = a.m.optJSONArray("catalogs");
            if (cs == null) continue;
            for (int i = 0; i < cs.length(); i++) {
                JSONObject c = cs.optJSONObject(i);
                if (c == null || !type.equals(c.optString("type")) || !supports(c, "search")) continue;
                try { for (Item it : catalog(a, type, c.optString("id"), "search=" + q, 0, "Søgning")) if (seen.add(it.id)) l.add(it); } catch (Exception ignored) { }
                break;
            }
        }
        return l;
    }

    /** Full metadata from the first addon that has it for this type and id. */
    static JSONObject meta(String type, String id) throws Exception {
        Exception last = null;
        for (Addon a : all()) {
            if (!a.has("meta", type, id)) continue;
            try { JSONObject o = new JSONObject(get(url(a, "meta", type, id, ""), 24 * H)).optJSONObject("meta"); if (o != null) return o; }
            catch (Exception e) { last = e; }
        }
        if (last != null) throw last;
        throw new Exception("Ingen addon har detaljer for " + id);
    }

    /** {label, url, lang} from all subtitle addons; Danish first, then English, Turkish, Swedish, Norwegian, the rest. */
    static List<String[]> subtitles(String type, String id) {
        List<String[]> out = new ArrayList<>();
        for (Addon a : all()) {
            if (!a.has("subtitles", type, id)) continue;
            try {
                JSONArray s = new JSONObject(get(url(a, "subtitles", type, id, ""), 24 * H)).optJSONArray("subtitles");
                if (s == null) continue;
                for (int i = 0; i < s.length(); i++) {
                    JSONObject o = s.optJSONObject(i);
                    String u = o == null ? "" : o.optString("url");
                    if (!u.startsWith("http")) continue;
                    String lang3 = o.optString("lang").toLowerCase(Locale.ROOT);
                    out.add(new String[]{langName(lang3) + " · " + a.name, u, lang2(lang3)});
                }
            } catch (Exception ignored) { }
        }
        final List<String> pref = java.util.Arrays.asList("da", "en", "tr", "sv", "no");
        Collections.sort(out, (x, y) -> { int i = pref.indexOf(x[2]), j = pref.indexOf(y[2]); return Integer.compare(i < 0 ? 99 : i, j < 0 ? 99 : j); });
        // a few per language is plenty for the menu
        List<String[]> cut = new ArrayList<>();
        Map<String, Integer> per = new HashMap<>();
        for (String[] s : out) { int n = per.containsKey(s[2]) ? per.get(s[2]) : 0; if (n < 3) { cut.add(s); per.put(s[2], n + 1); } }
        return cut;
    }

    static String lang2(String l) {
        switch (l) {
            case "dan": case "da": return "da"; case "eng": case "en": return "en"; case "tur": case "tr": return "tr";
            case "swe": case "sv": return "sv"; case "nor": case "nob": case "no": return "no"; case "ger": case "deu": case "de": return "de";
            default: return l.length() > 2 ? l.substring(0, 2) : l;
        }
    }

    static String langName(String l) {
        switch (lang2(l)) {
            case "da": return "Dansk"; case "en": return "Engelsk"; case "tr": return "Tyrkisk"; case "sv": return "Svensk"; case "no": return "Norsk"; case "de": return "Tysk";
            default: return l.toUpperCase(Locale.ROOT);
        }
    }

    /** A playable result: {label, url-or-ytId, "url"|"yt"}. Count of torrent results the player will not use. */
    static final class Streams { final List<String[]> ok = new ArrayList<>(); int torrents, other; }

    static Streams streams(String type, String id) {
        Streams r = new Streams();
        for (Addon a : all()) {
            if (!a.has("stream", type, id)) continue;
            try {
                JSONArray s = new JSONObject(get(url(a, "stream", type, id, ""), H)).optJSONArray("streams");
                if (s == null) continue;
                for (int i = 0; i < s.length() && r.ok.size() < 6; i++) {
                    JSONObject o = s.optJSONObject(i);
                    if (o == null) continue;
                    String label = (a.name + " · " + o.optString("name", "") + " " + o.optString("title", o.optString("description", ""))).replace('\n', ' ').trim();
                    if (!o.optString("infoHash").isEmpty()) { r.torrents++; continue; }
                    String u = o.optString("url");
                    if (u.startsWith("https://") || u.startsWith("http://")) { r.ok.add(new String[]{label, u, "url"}); continue; }
                    if (!o.optString("ytId").isEmpty()) { r.ok.add(new String[]{label, o.optString("ytId"), "yt"}); continue; }
                    r.other++;
                }
            } catch (Exception ignored) { }
        }
        return r;
    }

    // ------------------------------------------------------------------ items
    static String safeImg(String u) { return u != null && (u.startsWith("https://") || u.startsWith("http://")) ? u : ""; }

    /** A catalog entry as a tape for the shelves (kind "stm": a title known from an addon, not yet a source). */
    static Item toItem(JSONObject m, String type, String group) {
        if (m == null || m.optString("id").isEmpty() || m.optString("name").isEmpty()) return null;
        Item it = new Item();
        it.kind = "stm";
        it.id = m.optString("id");
        it.plexType = m.optString("type", type);
        it.title = m.optString("name");
        it.img = safeImg(m.optString("poster"));
        it.art = safeImg(m.optString("background"));
        it.group = group;
        it.vhs = true;
        String year = m.optString("releaseInfo", m.optString("year", ""));
        String rating = m.optString("imdbRating", "");
        it.sub = year + (rating.isEmpty() ? "" : (year.isEmpty() ? "" : " · ") + "IMDb " + rating);
        it.desc = m.optString("description", "");
        JSONArray g = m.optJSONArray("genres");
        if (g == null) g = m.optJSONArray("genre");
        if (g != null) { List<String> gl = new ArrayList<>(); for (int i = 0; i < g.length() && i < 3; i++) gl.add(g.optString(i)); it.genre = String.join(", ", gl); }
        return it;
    }

    /** Fills a tape with the full metadata: description, cast, director, runtime, rating. */
    static void enrich(Item it, JSONObject m) {
        Item f = toItem(m, it.plexType, it.group);
        if (f == null) return;
        if (!f.img.isEmpty()) it.img = f.img;
        if (!f.art.isEmpty()) it.art = f.art;
        if (!f.desc.isEmpty()) it.desc = f.desc;
        if (!f.genre.isEmpty()) it.genre = f.genre;
        it.sub = f.sub + (m.optString("runtime").isEmpty() ? "" : " · " + m.optString("runtime"));
        JSONArray d = m.optJSONArray("director");
        if (d != null && d.length() > 0) it.director = d.optString(0);
        JSONArray c = m.optJSONArray("cast");
        if (c != null && c.length() > 0) {
            List<String> cl = new ArrayList<>();
            for (int i = 0; i < c.length() && i < 4; i++) cl.add(c.optString(i));
            if (!it.desc.contains("Medvirkende:")) it.desc = (it.desc.isEmpty() ? "" : it.desc + "\n\n") + "Medvirkende: " + String.join(", ", cl);
        }
    }

    static String year(Item it) { String s = it.sub; return s.length() >= 4 && Character.isDigit(s.charAt(0)) ? s.substring(0, 4) : ""; }

    static String trailer(JSONObject m) {
        JSONArray t = m.optJSONArray("trailerStreams");
        if (t != null) for (int i = 0; i < t.length(); i++) { String y = t.optJSONObject(i) == null ? "" : t.optJSONObject(i).optString("ytId"); if (!y.isEmpty()) return y; }
        t = m.optJSONArray("trailers");
        if (t != null) for (int i = 0; i < t.length(); i++) { String y = t.optJSONObject(i) == null ? "" : t.optJSONObject(i).optString("source"); if (!y.isEmpty()) return y; }
        return "";
    }

    // ------------------------------------------------------------------ small disk cache
    static File dir() {
        android.content.Context c = Remote.appCtx;
        if (c == null) return null;
        File d = new File(c.getCacheDir(), "addon");
        if (!d.isDirectory()) d.mkdirs();
        return d;
    }

    /** GET with a disk cache; when the network fails a stale copy is used rather than nothing. */
    static String get(String url, long ttl) throws Exception { return getWith(url, url, null, ttl); }

    /** cacheKey names the cache file (so a private key in the real URL never ends up in a file name). */
    static String getWith(String cacheKey, String url, Map<String, String> hdr, long ttl) throws Exception {
        File d = dir();
        File f = d == null ? null : new File(d, Integer.toHexString(cacheKey.hashCode()) + "_" + cacheKey.length() + ".json");
        if (f != null && ttl > 0 && f.exists() && System.currentTimeMillis() - f.lastModified() < ttl) return read(f);
        try {
            String s = Net.text(url, hdr, "GET", 9000);
            if (f != null) try (FileOutputStream o = new FileOutputStream(f)) { o.write(s.getBytes("UTF-8")); } catch (Exception ignored) { }
            return s;
        } catch (Exception e) {
            if (f != null && f.exists()) return read(f);
            throw e;
        }
    }

    static String read(File f) throws Exception {
        byte[] b = new byte[(int) f.length()];
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) { int o = 0, n; while (o < b.length && (n = in.read(b, o, b.length - o)) > 0) o += n; }
        return new String(b, "UTF-8");
    }
}
