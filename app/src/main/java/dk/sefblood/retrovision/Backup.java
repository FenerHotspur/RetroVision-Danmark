package dk.sefblood.retrovision;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Protects settings, favourites, watch history and learning across updates.
 *
 * - Schema migrations: Store keeps "schema"; each step below upgrades old data in place and runs once.
 *   A backup is written before any migration runs.
 * - Daily backups (10 kept) in the app's own external folder (survives updates, not an uninstall),
 *   and the same JSON at http://<tv>:8765/backup so the PC script 19_backup_til_pc.bat can copy it off the TV.
 * - Secrets (Plex token, YouTube key, passwords) are never written to a backup.
 * - Restore puts every saved key back, leaving the current secrets alone.
 */
public final class Backup {
    public static final int SCHEMA = 16;

    static boolean secret(String k) {
        String s = k.toLowerCase(Locale.ROOT);
        return s.equals("ptok") || s.contains("token") || s.contains("ytkey") || s.contains("pass") || s.contains("secret") || s.equals("tmdbkey") || s.equals("addons");   // addon URLs may carry personal config
    }

    /** 2.4: the copy served on the Wi-Fi: playlist/guide addresses that carry a login are left out, logins inside channel addresses are masked.
     *  The TV's own backup files stay complete. */
    static String forNetwork(Context c) throws Exception {
        JSONObject o = export(c), v = o.optJSONObject("prefs");
        if (v != null) for (String k : new String[]{"m3u", "epg"}) { JSONObject e = v.optJSONObject(k); if (e != null && Redact.has(e.optString("v"))) v.remove(k); }
        return Redact.text(o.toString(1));
    }

    /** All settings and history as typed JSON, without secrets. */
    public static JSONObject export(Context c) {
        JSONObject o = new JSONObject();
        try {
            o.put("_app", "RetroVision Danmark").put("_schema", SCHEMA).put("_at", System.currentTimeMillis());
            JSONObject v = new JSONObject();
            for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) {
                if (secret(e.getKey())) continue;
                Object x = e.getValue();
                String t = x instanceof Integer ? "i" : x instanceof Long ? "l" : x instanceof Boolean ? "b" : x instanceof Float ? "f" : x instanceof Set ? "set" : "s";
                v.put(e.getKey(), new JSONObject().put("t", t).put("v", x instanceof Set ? new JSONArray((Set<?>) x) : x));
            }
            o.put("prefs", v);
        } catch (Exception ignored) { }
        return o;
    }

    static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("rv", 0); }

    static File dir(Context c) {
        File base = c.getExternalFilesDir(null);
        File d = new File(base != null ? base : c.getFilesDir(), "backups");
        d.mkdirs();
        return d;
    }

    /** Write today's backup (overwrites today's, keeps the 10 newest days). */
    public static File write(Context c, String tag) {
        try {
            File f = new File(dir(c), "rv-" + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()) + (tag.isEmpty() ? "" : "-" + tag) + ".json");
            File t = new File(f.getPath() + ".tmp");                      // 2.4: whole or not at all; a power cut can't leave half a backup in place of a good one
            try (FileOutputStream out = new FileOutputStream(t)) { out.write(export(c).toString().getBytes(StandardCharsets.UTF_8)); out.getFD().sync(); }
            if (read(t) == null || !t.renameTo(f)) { t.delete(); throw new Exception("backup kunne ikke læses igen"); }
            File[] all = dir(c).listFiles((d0, n0) -> n0.endsWith(".json"));
            if (all != null && all.length > 10) {
                Arrays.sort(all, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
                for (int i = 0; i < all.length - 10; i++) all[i].delete();
            }
            return f;
        } catch (Exception e) { Brain.log("backup fejlede: " + e.getMessage()); return null; }
    }

    static File[] newest(Context c) { File[] a = dir(c).listFiles((d0, n0) -> n0.endsWith(".json")); if (a == null) return new File[0]; Arrays.sort(a, (x, y) -> Long.compare(y.lastModified(), x.lastModified())); return a; }
    static JSONObject read(File f) { try { return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)); } catch (Exception e) { return null; } }

    public static File latest(Context c) {
        File[] all = dir(c).listFiles((d0, n0) -> n0.endsWith(".json"));
        if (all == null || all.length == 0) return null;
        File best = all[0];
        for (File f : all) if (f.lastModified() > best.lastModified()) best = f;
        return best;
    }

    /** Put a backup back. Secrets currently on the TV are kept. */
    public static int restore(Context c, File f) throws Exception {
        int n = restoreInto(prefs(c), f);
        Brain.mem.clear();
        Stats.cache = null;
        Brain.log("gendannet fra " + f.getName() + " · " + n + " indstillinger");
        return n;
    }
    static int restoreInto(SharedPreferences to, File f) throws Exception {
        JSONObject o = new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        JSONObject v = o.getJSONObject("prefs");
        SharedPreferences.Editor ed = to.edit();
        int n = 0;
        for (Iterator<String> k = v.keys(); k.hasNext(); ) {
            String key = k.next();
            if (secret(key)) continue;
            JSONObject e = v.getJSONObject(key);
            switch (e.optString("t")) {
                case "i": ed.putInt(key, e.optInt("v")); break;
                case "l": ed.putLong(key, e.optLong("v")); break;
                case "b": ed.putBoolean(key, e.optBoolean("v")); break;
                case "f": ed.putFloat(key, (float) e.optDouble("v")); break;
                case "set": {
                    JSONArray a = e.optJSONArray("v");
                    java.util.HashSet<String> s = new java.util.HashSet<>();
                    if (a != null) for (int i = 0; i < a.length(); i++) s.add(a.optString(i));
                    ed.putStringSet(key, s); break;
                }
                default: ed.putString(key, e.optString("v"));
            }
            n++;
        }
        ed.commit();
        return n;
    }

    /** Run once per start: back up, then upgrade old data. Never deletes user data. */
    public static void migrate(Context c) {
        int have = Integer.parseInt(Store.s("schema", "0"));
        if (have >= SCHEMA) return;
        write(c, "før-" + SCHEMA);
        if (have < 16) {
            // 1.12–1.15 kept discovered channels as a list "id\tname"; 1.16 keeps first-seen time and category.
            JSONArray old = Store.arr("ytfound");
            for (int i = 0; i < old.length(); i++) { String[] p = old.optString(i).split("\t", 2); if (p.length == 2) Store.foundAdd(p[0], p[1], "", 0); }
        }
        Store.putNow("schema", String.valueOf(SCHEMA));
        Brain.log("data opgraderet til skema " + SCHEMA + " · backup gemt");
    }
}
