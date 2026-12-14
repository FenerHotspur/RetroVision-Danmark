package dk.sefblood.retrovision;

import android.view.View;

import org.json.JSONObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Original theatrical posters for the public-domain archive films, from Wikipedia's article image.
 * A poster is only used when the article is about a film of the same title (and year, when known);
 * otherwise the tape keeps its archive picture. Results are remembered on the device.
 */
public final class Posters {
    static final Map<String, String> mem = Collections.synchronizedMap(new HashMap<>());
    static final Set<String> busy = Collections.synchronizedSet(new HashSet<>());

    /** Swaps in the real poster if one is known; starts a lookup otherwise. */
    public static void apply(Item it, View v) {
        if (!"arch".equals(it.kind)) return;
        String known = mem.containsKey(it.id) ? mem.get(it.id) : Store.posterFor(it.id);
        if (known != null) { mem.put(it.id, known); if (!known.isEmpty()) it.img = known; return; }
        if (!busy.add(it.id)) return;
        Net.IO.execute(() -> {
            String url = "";
            try { url = lookup(it.title, year(it.sub)); } catch (Exception ignored) { }
            mem.put(it.id, url);
            Store.setPoster(it.id, url);
            if (!url.isEmpty()) { it.img = url; v.postInvalidate(); }
            busy.remove(it.id);
        });
    }

    static String year(String sub) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(18|19|20)\\d\\d").matcher(sub == null ? "" : sub);
        return m.find() ? m.group() : "";
    }

    static String norm(String s) {
        return s.toLowerCase().replaceAll("\\(.*?\\)", "").replaceAll("^(the|a|an) ", "").replaceAll("[^a-z0-9æøå]", "");
    }

    static String lookup(String title, String year) throws Exception {
        String q = title.replaceAll("\\(.*?\\)|\\[.*?\\]", "").trim() + (year.isEmpty() ? "" : " " + year) + " film";
        Map<String, String> h = new HashMap<>();
        h.put("User-Agent", "RetroVisionDanmark/1.9 (Android TV app; github.com/FenerHotspur/RetroVision-Danmark)");
        JSONObject j = new JSONObject(Net.text("https://en.wikipedia.org/w/api.php?action=query&format=json&redirects=1&generator=search&gsrlimit=4&gsrsearch="
                + Net.enc(q) + "&prop=pageimages%7Cdescription&piprop=thumbnail&pithumbsize=600&pilicense=any", h));
        JSONObject pages = j.optJSONObject("query") == null ? null : j.optJSONObject("query").optJSONObject("pages");
        if (pages == null) return "";
        String want = norm(title);
        for (Iterator<String> k = pages.keys(); k.hasNext(); ) {
            JSONObject p = pages.optJSONObject(k.next());
            String d = p.optString("description").toLowerCase(), t = norm(p.optString("title"));
            JSONObject th = p.optJSONObject("thumbnail");
            if (th == null || !d.contains("film")) continue;                 // must be an article about a film
            if (!year.isEmpty() && !d.contains(year) && !p.optString("title").contains(year)) continue;
            if (want.isEmpty() || !(t.equals(want) || (t.startsWith(want) && want.length() > 5))) continue;
            return th.optString("source");
        }
        return "";
    }
}
