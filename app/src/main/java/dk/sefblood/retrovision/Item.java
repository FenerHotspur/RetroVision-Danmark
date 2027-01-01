package dk.sefblood.retrovision;

import org.json.JSONException;
import org.json.JSONObject;

/** One thing the user can focus: a film, a channel, a Plex title, a setting or a status message. */
public class Item {
    public String kind = "";   // arch | live | plex | action | msg
    public String id = "", title = "", sub = "", desc = "", img = "", url = "", group = "", action = "";
    public String plexType = "", partKey = "", tvg = "";
    public long offset, duration;
    /** 1.20, memory only: spine-bitmap cache key and a once-a-second rental check (never saved). */
    String lowText; int year = -1;   // 2.3: search text and year, worked out once (Yvonnes Video sorts ~1000 titles into shelves)
    String spineKey; long rentChk; boolean rentOn; int keyTint;
    public int num;
    boolean seen;              // 2.5, memory only: Plex says it has been watched
    public boolean vhs;
    public String studio = "", rating = "", art = "", genre = "", director = "", vc = "", ac = "";   // ac: Plex audio codec (2.1)
    public int tint;           // spine colour taken from the film's own artwork (0 = none)

    /** A tape on the VHS shelves: public-domain archive films and the user's own Plex films. */
    public boolean tape() { return vhs && ("arch".equals(kind) || "plex".equals(kind) || "stm".equals(kind)); }

    public String key() { return kind + ":" + id; }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("k", kind).put("id", id).put("t", title).put("s", sub).put("d", desc).put("i", img)
             .put("u", url).put("g", group).put("a", action).put("pt", plexType).put("pp", partKey)
             .put("o", offset).put("du", duration).put("n", num).put("v", vhs).put("tg", tvg)
             .put("st", studio).put("cr", rating).put("ar", art).put("ge", genre).put("di", director).put("ti", tint).put("vc", vc).put("ac", ac);
        } catch (JSONException ignored) { }
        return o;
    }

    public static Item fromJson(JSONObject o) {
        Item i = new Item();
        i.kind = o.optString("k"); i.id = o.optString("id"); i.title = o.optString("t"); i.sub = o.optString("s");
        i.desc = o.optString("d"); i.img = o.optString("i"); i.url = o.optString("u"); i.group = o.optString("g");
        i.action = o.optString("a"); i.plexType = o.optString("pt"); i.partKey = o.optString("pp");
        i.offset = o.optLong("o"); i.duration = o.optLong("du"); i.num = o.optInt("n"); i.vhs = o.optBoolean("v"); i.tvg = o.optString("tg");
        i.studio = o.optString("st"); i.rating = o.optString("cr"); i.art = o.optString("ar"); i.genre = o.optString("ge"); i.director = o.optString("di"); i.tint = o.optInt("ti"); i.vc = o.optString("vc"); i.ac = o.optString("ac");
        return i;
    }

    public Item copy() { return fromJson(toJson()); }

    public static Item action(String action, String title, String sub, String glyph) {
        Item i = new Item(); i.kind = "action"; i.action = action; i.id = action; i.title = title; i.sub = sub; i.desc = glyph;
        return i;
    }

    public static Item msg(String title, String sub, String action) {
        Item i = new Item(); i.kind = "msg"; i.id = "msg" + title.hashCode(); i.title = title; i.sub = sub; i.action = action == null ? "" : action;
        return i;
    }
}
