package dk.sefblood.retrovision;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/** All persistent state: sources, favourites, resume points, VHS rentals, channel history. */
public final class Store {
    public static final String DEF_M3U = "https://iptv-org.github.io/iptv/countries/dk.m3u";
    public static final long RENT_MS = 48L * 3600_000L;
    static SharedPreferences sp;

    public static void init(Context c) { if (sp == null) sp = c.getApplicationContext().getSharedPreferences("rv", 0); }

    static JSONObject obj(String k) { try { return new JSONObject(sp.getString(k, "{}")); } catch (Exception e) { return new JSONObject(); } }
    /** 2.2: read-only parse cache for checks made per card per frame (favourite, resume bar, rental).
     *  Profiled on the Thomson TV: re-parsing these JSON strings 3× per card cost ~4 ms a card, ~53 ms a frame.
     *  SharedPreferences hands back the same String until the value changes, so a reference check is enough.
     *  Never give these objects to code that changes them. */
    static final java.util.HashMap<String, Object[]> RO = new java.util.HashMap<>();
    static synchronized JSONObject ro(String k) {
        String raw = sp.getString(k, "{}");
        Object[] c = RO.get(k);
        if (c != null && c[0] == raw) return (JSONObject) c[1];
        JSONObject o;
        try { o = new JSONObject(raw); } catch (Exception e) { o = new JSONObject(); }
        RO.put(k, new Object[]{raw, o});
        return o;
    }
    static JSONArray arr(String k) { try { return new JSONArray(sp.getString(k, "[]")); } catch (Exception e) { return new JSONArray(); } }
    /** 2.4: the last 8 searches, per profile. */
    public static List<String> searches() { List<String> l = new ArrayList<>(); JSONArray a = arr(pfx("srch")); for (int i = 0; i < a.length(); i++) l.add(a.optString(i)); return l; }
    public static void addSearch(String q) {
        List<String> l = searches(); l.removeIf(x -> x.equalsIgnoreCase(q)); l.add(0, q);
        put(pfx("srch"), new JSONArray(l.subList(0, Math.min(8, l.size()))));
    }
    public static void clearSearches() { put(pfx("srch"), "[]"); }
    static void put(String k, Object v) { sp.edit().putString(k, v.toString()).apply(); }
    static String s(String k, String d) { return sp.getString(k, d); }
    static int i(String k, int d) { try { return sp.getInt(k, d); } catch (Exception e) { return d; } }   // 2.0
    static void putI(String k, int v) { sp.edit().putInt(k, v).apply(); }

    /** Per-profile key: the main profile keeps the original keys so 1.0 data carries over. */
    static String pfx(String k) { String p = profile(); return "p0".equals(p) ? k : k + "_" + p; }

    // ---- profiles
    public static JSONArray profiles() {
        JSONArray a = arr("profiles");
        if (a.length() == 0) {
            try { a.put(new JSONObject().put("id", "p0").put("name", "Hovedprofil").put("kid", false)); } catch (Exception ignored) { }
        }
        return a;
    }
    public static String profile() { return s("prof", "p0"); }
    public static void setProfile(String id) { put("prof", id); }
    static JSONObject profileObj(String id) {
        JSONArray a = profiles();
        for (int i = 0; i < a.length(); i++) if (id.equals(a.optJSONObject(i).optString("id"))) return a.optJSONObject(i);
        return null;
    }
    public static boolean kid() { JSONObject o = profileObj(profile()); return o != null && o.optBoolean("kid"); }
    public static boolean isKid(String id) { JSONObject o = profileObj(id); return o != null && o.optBoolean("kid"); }
    public static String profileName() { JSONObject o = profileObj(profile()); return o == null ? "Hovedprofil" : o.optString("name"); }
    public static String addProfile(String name, boolean kid) {
        JSONArray a = profiles();
        String id = "p" + System.currentTimeMillis();
        try { a.put(new JSONObject().put("id", id).put("name", name).put("kid", kid)); } catch (Exception ignored) { }
        put("profiles", a);
        return id;
    }
    public static void removeProfile(String id) {
        if ("p0".equals(id)) return;
        JSONArray a = profiles(), n = new JSONArray();
        for (int i = 0; i < a.length(); i++) if (!id.equals(a.optJSONObject(i).optString("id"))) n.put(a.optJSONObject(i));
        put("profiles", n);
        if (id.equals(profile())) setProfile("p0");
    }
    public static String pin() { return s("pin", ""); }
    public static void setPin(String v) { put("pin", v.trim()); }
    public static String epg() { return s("epg", ""); }
    public static void setEpg(String v) { put("epg", v.trim()); }

    public static String m3u() { return s("m3u", DEF_M3U); }
    public static void setM3u(String v) { put("m3u", v.trim()); }
    public static String plexBase() { return s("pbase", ""); }
    public static void setPlexBase(String v) { String b = v.trim(); while (b.endsWith("/")) b = b.substring(0, b.length() - 1); put("pbase", b); }
    public static String plexToken() { return s("ptok", ""); }
    public static void setPlexToken(String v) { put("ptok", v.trim()); }
    public static String plexName() { return s("pname", ""); }
    public static void setPlexName(String v) { put("pname", v); }
    public static boolean crt() { return sp.getBoolean("crt", true); }
    public static void setCrt(boolean b) { sp.edit().putBoolean("crt", b).apply(); }
    public static String clientId() {
        String id = s("cid", "");
        if (id.isEmpty()) { id = "rv-" + UUID.randomUUID(); put("cid", id); }
        return id;
    }

    // ---- favourites
    public static boolean isFav(Item it) { return ro(pfx("fav")).has(it.key()); }
    public static boolean toggleFav(Item it) {
        JSONObject o = obj(pfx("fav"));
        boolean now;
        if (o.has(it.key())) { o.remove(it.key()); now = false; }
        else { try { JSONObject j = it.toJson(); j.put("ts", System.currentTimeMillis()); o.put(it.key(), j); } catch (Exception ignored) { } now = true; }
        put(pfx("fav"), o);
        return now;
    }
    public static List<Item> favs() { return sorted(obj(pfx("fav")), "ts", null); }
    // ---- 2.3 Yvonnes Video: 'Optaget til senere' (REC) — a bookmark shelf, nothing is recorded
    public static boolean isRec(Item it) { return ro(pfx("yvrec")).has(it.key()); }
    public static boolean toggleRec(Item it) {
        JSONObject o = obj(pfx("yvrec"));
        boolean now;
        if (o.has(it.key())) { o.remove(it.key()); now = false; }
        else { try { JSONObject j = it.toJson(); j.put("ts", System.currentTimeMillis()); o.put(it.key(), j); } catch (Exception ignored) { } now = true; }
        put(pfx("yvrec"), o);
        return now;
    }
    public static List<Item> recs() { return sorted(obj(pfx("yvrec")), "ts", null); }
    /** REC saves a catalogue entry (title, poster, source, playback id, date, category, runtime, own cassette name).
     *  It never records or downloads video: playing it later streams from the original source again. */
    public static boolean addRec(Item it, String cat) {
        JSONObject o = obj(pfx("yvrec"));
        if (o.has(it.key())) return false;                                  // no duplicate tapes
        try { JSONObject j = it.toJson(); j.put("ts", System.currentTimeMillis()); j.put("cat", cat); o.put(it.key(), j); } catch (Exception ignored) { }
        put(pfx("yvrec"), o);
        return true;
    }
    // 2.3: the user's own tape collections: name → {item key → item + ts}. An empty collection disappears.
    public static List<String> cols() { List<String> l = new ArrayList<>(); for (Iterator<String> k = ro(pfx("yvcol")).keys(); k.hasNext(); ) l.add(k.next()); java.util.Collections.sort(l, String::compareToIgnoreCase); return l; }
    public static List<Item> colItems(String n) { JSONObject j = obj(pfx("yvcol")).optJSONObject(n); return j == null ? new ArrayList<>() : sorted(j, "ts", null); }
    public static boolean inCol(String n, Item it) { JSONObject j = ro(pfx("yvcol")).optJSONObject(n); return j != null && j.has(it.key()); }
    public static boolean toggleCol(String n, Item it) {
        JSONObject o = obj(pfx("yvcol")), j = o.optJSONObject(n);
        boolean on = false;
        try {
            if (j == null) o.put(n, j = new JSONObject());
            if (j.has(it.key())) { j.remove(it.key()); if (j.length() == 0) o.remove(n); }
            else { j.put(it.key(), it.toJson().put("ts", System.currentTimeMillis())); on = true; }
        } catch (Exception ignored) { }
        put(pfx("yvcol"), o);
        return on;
    }
    public static void removeRec(Item it) { JSONObject o = obj(pfx("yvrec")); o.remove(it.key()); put(pfx("yvrec"), o); }
    public static String recName(Item it) { JSONObject j = ro(pfx("yvrec")).optJSONObject(it.key()); return j == null ? "" : j.optString("nm"); }
    public static long recTs(Item it) { JSONObject j = ro(pfx("yvrec")).optJSONObject(it.key()); return j == null ? 0 : j.optLong("ts"); }
    public static void renameRec(Item it, String nm) {
        JSONObject o = obj(pfx("yvrec")); JSONObject j = o.optJSONObject(it.key());
        if (j == null) return;
        try { if (nm.isEmpty()) j.remove("nm"); else j.put("nm", nm); } catch (Exception ignored) { }
        put(pfx("yvrec"), o);
    }

    static List<Item> sorted(JSONObject o, String tsKey, String inner) {
        List<JSONObject> l = new ArrayList<>();
        for (Iterator<String> i = o.keys(); i.hasNext(); ) { JSONObject j = o.optJSONObject(i.next()); if (j != null) l.add(j); }
        Collections.sort(l, (a, b) -> Long.compare(b.optLong(tsKey), a.optLong(tsKey)));
        List<Item> out = new ArrayList<>();
        for (JSONObject j : l) out.add(Item.fromJson(inner == null ? j : j.optJSONObject(inner) == null ? new JSONObject() : j.optJSONObject(inner)));
        return out;
    }

    // ---- resume
    /** 2.4: films opened from the 18+ shelf leave no trace on the shared screens (resume shelf, history, statistics, taste). */
    static boolean discreet(Item it) { return it != null && "Voksen 18+".equals(it.group); }
    public static void setResume(Item it, long pos, long dur) {
        if (discreet(it)) return;
        JSONObject o = obj(pfx("res"));
        try { o.put(it.key(), new JSONObject().put("it", it.toJson()).put("p", pos).put("d", dur).put("t", System.currentTimeMillis())); } catch (Exception ignored) { }
        while (o.length() > 40) { // drop the oldest
            String oldest = null; long ot = Long.MAX_VALUE;
            for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); long t = o.optJSONObject(k).optLong("t"); if (t < ot) { ot = t; oldest = k; } }
            o.remove(oldest);
        }
        put(pfx("res"), o);
    }
    public static long resumePos(Item it) { JSONObject j = ro(pfx("res")).optJSONObject(it.key()); return j == null ? 0 : j.optLong("p"); }
    public static long resumeDur(Item it) { JSONObject j = ro(pfx("res")).optJSONObject(it.key()); return j == null ? 0 : j.optLong("d"); }
    public static void clearResume(Item it) { JSONObject o = obj(pfx("res")); o.remove(it.key()); put(pfx("res"), o); }
    public static void clearAllResume() { put(pfx("res"), "{}"); }
    public static List<Item> resumeList() { return sorted(obj(pfx("res")), "t", "it"); }

    // ---- VHS rentals
    public static void rent(Item it) {
        countRental();
        JSONObject o = obj(pfx("rent"));
        try { o.put(it.key(), new JSONObject().put("it", it.toJson()).put("exp", System.currentTimeMillis() + RENT_MS).put("t", System.currentTimeMillis())); } catch (Exception ignored) { }
        put(pfx("rent"), o);
    }
    public static long rentLeft(Item it) {
        JSONObject j = ro(pfx("rent")).optJSONObject(it.key());
        return j == null ? 0 : Math.max(0, j.optLong("exp") - System.currentTimeMillis());
    }
    public static void returnTape(Item it) { JSONObject o = obj(pfx("rent")); o.remove(it.key()); put(pfx("rent"), o); }
    public static void clearRentals() { put(pfx("rent"), "{}"); }
    static final List<String> expired = new ArrayList<>();
    public static List<String> takeExpired() { List<String> l = new ArrayList<>(expired); expired.clear(); return l; }

    public static List<Item> rentals() {
        JSONObject o = obj(pfx("rent"));
        long now = System.currentTimeMillis();
        List<String> dead = new ArrayList<>();
        for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); if (o.optJSONObject(k).optLong("exp") < now) dead.add(k); }
        for (String k : dead) { JSONObject j = o.optJSONObject(k).optJSONObject("it"); if (j != null) expired.add(j.optString("t")); o.remove(k); }
        if (!dead.isEmpty()) put(pfx("rent"), o);
        return sorted(o, "t", "it");
    }

    // ---- 1.3: preview, kids time, reminders, weekly stats
    public static boolean preview() { return sp.getBoolean("prev", true); }

    // ---- 1.6: endless TV
    public static boolean flag(String k, boolean def) { return sp.getBoolean(k, def); }
    public static void setFlag(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }
    /** Resume playback where you left off (films, Plex, archive). */
    public static boolean resumeOn() { return flag("resume", true); }
    public static java.util.Set<String> badCodecs() { return new java.util.HashSet<>(sp.getStringSet("badvc", new java.util.HashSet<>())); }
    public static void addBadCodec(String c) {
        if (c == null || c.isEmpty()) return;
        java.util.Set<String> s = badCodecs(); s.add(c.toLowerCase());
        sp.edit().putStringSet("badvc", s).apply();
    }
    public static void clearBadCodecs() { sp.edit().remove("badvc").apply(); }

    /** Wikipedia poster per archive film: "" = looked up, none found; null = not looked up yet. */
    public static String posterFor(String id) { return sp.contains("wp2_" + id) ? sp.getString("wp2_" + id, "") : null; }
    public static void setPoster(String id, String url) { sp.edit().putString("wp2_" + id, url).apply(); }

    /** Where the viewer was, so the TV opens on the same section and shelf. */
    public static int lastTab() { return sp.getInt("nav_tab", -1); }
    public static int lastRow() { return sp.getInt("nav_row", 0); }
    public static void setNav(int tab, int row) { sp.edit().putInt("nav_tab", tab).putInt("nav_row", row).apply(); }

    public static int theme() { return sp.getInt("theme", 0); }
    public static void setTheme(int t) { sp.edit().putInt("theme", t).apply(); }

    /** The last things endless TV showed, newest first, so it does not repeat itself. */
    /** The viewer's own YouTube Data API key (free from Google Cloud); empty = discovery off. */
    public static String ytKey() { return s("ytkey", "").trim(); }
    public static void setYtKey(String k) { put("ytkey", k == null ? "" : k.trim()); }

    /**
     * Danish channels the discovery has come across (since 1.16 under "ytfound2"):
     * {channelId: {n: name, c: category, t: first seen, f: failed checks}}, at most 600.
     */
    static JSONObject foundCache;
    public static synchronized JSONObject foundObj() { if (foundCache == null) foundCache = obj("ytfound2"); return foundCache; }
    public static synchronized int foundCount() { return foundObj().length(); }
    public static synchronized List<String[]> found() {
        JSONObject o = foundObj();
        List<String[]> l = new ArrayList<>();
        for (Iterator<String> k = o.keys(); k.hasNext(); ) { String id = k.next(); JSONObject e = o.optJSONObject(id); if (e != null) l.add(new String[]{id, e.optString("n", id)}); }
        return l;
    }
    /** True if the channel was new. */
    public static synchronized boolean foundAdd(String id, String name, String cat, long firstSeen) {
        if (id == null || id.isEmpty()) return false;
        JSONObject o = foundObj();
        if (o.has(id)) return false;
        try {
            if (o.length() >= 600) { Iterator<String> k = o.keys(); if (k.hasNext()) o.remove(k.next()); }
            o.put(id, new JSONObject().put("n", name).put("c", cat).put("t", firstSeen));
        } catch (Exception ignored) { }
        put("ytfound2", o);
        return true;
    }
    public static synchronized void addFound(java.util.Collection<String> chans, String cat) {
        for (String c : chans) { String[] p = c.split("\t", 2); if (p.length == 2) foundAdd(p[0], p[1], cat, System.currentTimeMillis()); }
    }
    /** Record a feed check; returns true if the channel was dropped (3 failed checks in a row). */
    public static synchronized boolean foundFail(String id, boolean failed) {
        JSONObject o = foundObj(), e = o.optJSONObject(id);
        if (e == null) return false;
        try {
            int f = failed ? e.optInt("f") + 1 : 0;
            if (f >= 3) { o.remove(id); put("ytfound2", o); return true; }
            e.put("f", f);
        } catch (Exception ignored) { }
        put("ytfound2", o);
        return false;
    }

    /** Written at once (for crash records and migrations, where apply() might not get the chance). */
    public static void putNow(String k, String v) { sp.edit().putString(k, v).commit(); }

    /** Channels watched lately from TOP 100 / DK YOUTUBE, newest first. */
    public static List<Item> recentChannels() {
        JSONArray a = arr(pfx("ytcrec"));
        List<Item> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null) l.add(Item.fromJson(o)); }
        return l;
    }
    public static void pushRecentChannel(Item it) {
        JSONArray a = arr(pfx("ytcrec")), b = new JSONArray();
        b.put(it.toJson());
        for (int i = 0; i < a.length() && b.length() < 20; i++) { JSONObject o = a.optJSONObject(i); if (o != null && !it.id.equals(o.optString("id"))) b.put(o); }
        put(pfx("ytcrec"), b);
    }

    /** Watch history (1.18): what was actually watched for 45 s or more, newest first, per profile. Key "whist". */
    public static synchronized void pushHistory(Item it) {
        if (it == null || it.title.isEmpty() || "action".equals(it.kind) || "msg".equals(it.kind)) return;
        JSONArray a = arr(pfx("whist")), b = new JSONArray();
        try { JSONObject o = it.toJson(); o.put("_t", System.currentTimeMillis()); b.put(o); } catch (Exception e) { return; }
        for (int i = 0; i < a.length() && b.length() < 60; i++) { JSONObject o = a.optJSONObject(i); if (o != null && !it.key().equals(o.optString("k") + ":" + o.optString("id"))) b.put(o); }
        put(pfx("whist"), b);
    }
    public static List<Item> history() {
        JSONArray a = arr(pfx("whist")); List<Item> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null) l.add(Item.fromJson(o)); }
        return l;
    }

    public static List<String> recent() {
        JSONArray a = arr("ehist");
        List<String> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) l.add(a.optString(i));
        return l;
    }
    public static void pushRecent(String key) {
        JSONArray a = arr("ehist"), n = new JSONArray();
        n.put(key);
        for (int i = 0; i < a.length() && n.length() < 300; i++) if (!key.equals(a.optString(i))) n.put(a.optString(i));
        put("ehist", n);
    }
    public static void clearRecent() { put("ehist", "[]"); }

    /** 2.1: channel / show of each Endless pick, newest first (key "ehistg", 50 kept) — the channel cooldown in Variety. */
    public static List<String> recentGroups() {
        JSONArray a = arr("ehistg");
        List<String> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) l.add(a.optString(i));
        return l;
    }
    public static synchronized void pushRecentGroup(String g) {
        JSONArray a = arr("ehistg"), n = new JSONArray();
        n.put(g);
        for (int i = 0; i < a.length() && n.length() < 50; i++) n.put(a.optString(i));
        put("ehistg", n);
    }

    /** YouTube channels the user added to DANISH TV: {id, theme}. */
    public static List<String[]> ytUser() {
        JSONArray a = arr("ytuser");
        List<String[]> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null) l.add(new String[]{o.optString("id"), o.optString("theme", "Mine kanaler"), o.optString("name")}); }
        return l;
    }
    public static boolean addYt(String id) {
        JSONArray a = arr("ytuser");
        for (int i = 0; i < a.length(); i++) if (id.equals(a.optJSONObject(i).optString("id"))) return false;
        try { a.put(new JSONObject().put("id", id).put("theme", "Mine kanaler")); } catch (Exception ignored) { }
        put("ytuser", a);
        return true;
    }
    public static void clearYtUser() { put("ytuser", "[]"); }
    public static void setPreview(boolean b) { sp.edit().putBoolean("prev", b).apply(); }

    public static int kidLimit() { return sp.getInt("klim", 0); }
    public static void setKidLimit(int m) { sp.edit().putInt("klim", m).apply(); }
    static String today() { return new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date()); }
    public static long kidUsed() { return today().equals(s("kday", "")) ? sp.getLong("kms", 0) : 0; }
    public static void addKidUsed(long ms) { long u = kidUsed() + ms; sp.edit().putString("kday", today()).putLong("kms", u).apply(); }
    public static boolean kidOver() { return kid() && kidLimit() > 0 && kidUsed() >= kidLimit() * 60_000L; }

    public static JSONArray reminders() { return arr("rem"); }
    public static boolean hasReminder(String chKey, long start) {
        JSONArray a = arr("rem");
        for (int i = 0; i < a.length(); i++) { JSONObject j = a.optJSONObject(i); if (j.optString("ck").equals(chKey) && j.optLong("st") == start) return true; }
        return false;
    }
    public static boolean toggleReminder(Item ch, String title, long start) {
        JSONArray a = arr("rem"), n = new JSONArray();
        boolean removed = false;
        for (int i = 0; i < a.length(); i++) { JSONObject j = a.optJSONObject(i); if (j.optString("ck").equals(ch.key()) && j.optLong("st") == start) removed = true; else n.put(j); }
        if (!removed) try { n.put(new JSONObject().put("ck", ch.key()).put("ch", ch.toJson()).put("t", title).put("st", start)); } catch (Exception ignored) { }
        put("rem", n);
        return !removed;
    }
    /** Removes and returns reminders whose programme starts within the next minute (or started less than 10 minutes ago). */
    public static List<JSONObject> takeDueReminders() {
        JSONArray a = arr("rem"), n = new JSONArray();
        List<JSONObject> due = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (int i = 0; i < a.length(); i++) {
            JSONObject j = a.optJSONObject(i);
            long st = j.optLong("st");
            if (st <= now + 60_000L) { if (st > now - 600_000L) due.add(j); } else n.put(j);
        }
        if (n.length() != a.length()) put("rem", n);
        return due;
    }

    static String weekKey() { java.util.Calendar c = java.util.Calendar.getInstance(); return "wk" + c.get(java.util.Calendar.YEAR) + "_" + c.get(java.util.Calendar.WEEK_OF_YEAR); }
    public static void addWatch(Item it, long ms) {
        if (ms <= 0 || it == null || discreet(it)) return;
        JSONObject w = obj(pfx(weekKey()));
        try {
            w.put("total", w.optLong("total") + ms);
            JSONObject items = w.optJSONObject("items"); if (items == null) { items = new JSONObject(); w.put("items", items); }
            JSONObject e = items.optJSONObject(it.key()); if (e == null) { e = new JSONObject().put("t", it.title).put("k", it.kind); items.put(it.key(), e); }
            e.put("ms", e.optLong("ms") + ms);
        } catch (Exception ignored) { }
        put(pfx(weekKey()), w);
    }
    public static void countRental() { JSONObject w = obj(pfx(weekKey())); try { w.put("rents", w.optInt("rents") + 1); } catch (Exception ignored) { } put(pfx(weekKey()), w); }
    public static JSONObject week() { return obj(pfx(weekKey())); }

    // ---- live channel history
    public static void pushLive(Item it) {
        JSONArray a = arr(pfx("lh")), n = new JSONArray();
        n.put(it.toJson());
        for (int i = 0; i < a.length() && n.length() < 12; i++) {
            JSONObject j = a.optJSONObject(i);
            if (j != null && !it.id.equals(j.optString("id"))) n.put(j);
        }
        put(pfx("lh"), n);
    }
    public static List<Item> liveHistory() {
        JSONArray a = arr(pfx("lh")); List<Item> l = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) l.add(Item.fromJson(a.optJSONObject(i)));
        return l;
    }
}
