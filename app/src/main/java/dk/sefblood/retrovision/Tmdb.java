package dk.sefblood.retrovision;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 1.19 — optional TMDB discovery (themoviedb.org, free key from the user's own account).
 * Off until a key is entered (Indstillinger → TMDB-nøgle). The key stays on the TV (prefs "tmdbkey", left out of backups
 * and the remote page). A TMDB title becomes the same "stm" tape as a Cinemeta title: details, subtitles and sources are
 * then looked up through its IMDb id, so everything after the shelf is shared.
 * Accepts both a v3 API key and a v4 read-access token (starts with "eyJ").
 */
final class Tmdb {
    static final String API = "https://api.themoviedb.org/3", IMG = "https://image.tmdb.org/t/p/";

    static String key() { return Store.s("tmdbkey", "").trim(); }
    static boolean on() { return !key().isEmpty(); }

    static JSONObject get(String path) throws Exception {
        String k = key();
        Map<String, String> h = new HashMap<>();
        h.put("Accept", "application/json");
        String u = API + path + (path.contains("?") ? "&" : "?") + "language=da-DK";
        if (k.startsWith("eyJ")) h.put("Authorization", "Bearer " + k); else u += "&api_key=" + Net.enc(k);
        String cacheKey = API + path;                                        // the key never goes into the cache name
        String s = Addons.getWith(cacheKey, u, h, 6 * Addons.H);
        return new JSONObject(s);
    }

    /** kind: "trending/movie/week", "trending/tv/week", "movie/popular", "tv/popular", "movie/top_rated". page from 1. */
    static List<Item> list(String kind, int page, String group) throws Exception {
        JSONArray a = get("/" + kind + "?page=" + page).optJSONArray("results");
        boolean tv = kind.contains("tv");
        List<Item> l = new ArrayList<>();
        if (a == null) return l;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null || o.optInt("id") == 0) continue;
            Item it = new Item();
            it.kind = "stm";
            it.id = "tmdb:" + (tv ? "tv" : "movie") + ":" + o.optInt("id");
            it.plexType = tv ? "series" : "movie";
            it.title = o.optString(tv ? "name" : "title");
            if (it.title.isEmpty()) continue;
            String pp = o.optString("poster_path"), bp = o.optString("backdrop_path");
            it.img = pp.startsWith("/") ? IMG + "w342" + pp : "";
            it.art = bp.startsWith("/") ? IMG + "w1280" + bp : "";
            String d = o.optString(tv ? "first_air_date" : "release_date");
            double r = o.optDouble("vote_average", 0);
            it.sub = (d.length() >= 4 ? d.substring(0, 4) : "") + (r > 0 ? (d.length() >= 4 ? " · " : "") + "TMDB " + String.format(java.util.Locale.US, "%.1f", r) : "");
            it.desc = o.optString("overview");
            it.group = group;
            it.vhs = true;
            l.add(it);
        }
        return l;
    }

    /** "tmdb:movie:603" → "tt0133093" (needed for metadata, subtitles and sources). */
    static String imdb(String id) throws Exception {
        String[] p = id.split(":");
        String ii = get("/" + p[1] + "/" + p[2] + "/external_ids").optString("imdb_id");
        if (ii.isEmpty() || "null".equals(ii)) throw new Exception("TMDB kender ikke IMDb-nummeret");
        return ii;
    }
}
