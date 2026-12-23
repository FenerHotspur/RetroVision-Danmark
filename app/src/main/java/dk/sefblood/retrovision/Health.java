package dk.sefblood.retrovision;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 2.4: health and recovery. It watches the parts of the app, writes down what failed and what came back, repairs what can be repaired
 * without risk (caches, connections, damaged settings from the last backup) and starts in a safe mode when the app keeps crashing.
 * It never changes program code, never deletes favourites, tapes or settings, and sends nothing off the device.
 * Rules: HealthCore. Shown by HealthActivity and at http://<tv>:8765/health. Docs: docs/SELF_HEALING_SYSTEM.md.
 */
public final class Health {
    private Health() { }
    static final String APP = "App", DATA = "Data", BACKUP = "Backup", PLAY = "Afspilning", STORE = "Lager", PLEX = "Plex", YT = "YouTube", LIVE = "Live TV", NET = "Netværk";
    static final String[] VITAL = {APP, DATA, BACKUP, PLAY, STORE}, SERVICE = {PLEX, YT, LIVE, NET};
    static volatile boolean safe;

    static final class Part { int fails; boolean retry; long okAt, badAt; String why = ""; int state(boolean vital) { return HealthCore.part(fails, retry, vital); } }
    static final Map<String, Part> parts = new LinkedHashMap<>();
    static { for (String s : VITAL) parts.put(s, new Part()); for (String s : SERVICE) parts.put(s, new Part()); }

    static synchronized void ok(String p) {
        Part x = parts.get(p); if (x == null) return;
        if (x.fails >= 2) event(HealthCore.HEALTHY, p, "virker igen");
        x.fails = 0; x.retry = false; x.okAt = System.currentTimeMillis();
    }
    static synchronized void bad(String p, String why, boolean retrying) {
        Part x = parts.get(p); if (x == null) return;
        x.fails++; x.retry = retrying; x.badAt = System.currentTimeMillis(); x.why = Redact.text(String.valueOf(why));
        event(x.state(vital(p)), p, x.why);
    }
    static boolean vital(String p) { for (String s : VITAL) if (s.equals(p)) return true; return false; }

    // ---- what happened: 80 lines, on the device only
    static JSONArray ev;
    static synchronized void event(int state, String part, String msg) {
        if (ev == null) ev = Store.arr("health_ev");
        try {
            JSONObject l = ev.length() == 0 ? null : ev.optJSONObject(ev.length() - 1);
            for (int i = ev.length() - 1; i >= Math.max(0, ev.length() - 8); i--) {       // the same thing again: counted, not repeated
                JSONObject o = ev.optJSONObject(i);
                if (o != null && part.equals(o.optString("p")) && msg.equals(o.optString("m")) && System.currentTimeMillis() - o.optLong("t") < 1_800_000) { o.put("n", o.optInt("n", 1) + 1).put("t", System.currentTimeMillis()).put("s", state); save(); return; }
            }
            ev.put(new JSONObject().put("t", System.currentTimeMillis()).put("s", state).put("p", part).put("m", msg.length() > 160 ? msg.substring(0, 160) : msg));
            while (ev.length() > 80) ev.remove(0);
            save();
        } catch (Exception ignored) { }
        Remote.log("sundhed · " + part + " · " + HealthCore.CODE[state] + " · " + msg);
    }
    static long savedAt; static void save() { long n = System.currentTimeMillis(); if (n - savedAt > 5000) { savedAt = n; Store.put("health_ev", ev); } else Store.sp.edit().putString("health_ev", ev.toString()).apply(); }
    static synchronized List<String[]> events(int n) {
        if (ev == null) ev = Store.arr("health_ev");
        List<String[]> l = new ArrayList<>(); SimpleDateFormat f = new SimpleDateFormat("dd.MM HH:mm", Locale.US);
        for (int i = ev.length() - 1; i >= 0 && l.size() < n; i--) { JSONObject o = ev.optJSONObject(i); if (o != null) l.add(new String[]{String.valueOf(o.optInt("s")), f.format(new Date(o.optLong("t"))), o.optString("p"), o.optString("m") + (o.optInt("n", 1) > 1 ? "  (" + o.optInt("n") + "×)" : "")}); }
        return l;
    }

    // ---- start: did the last starts end in a crash?
    static void start(Context c) {
        long now = System.currentTimeMillis(), last = Long.parseLong(Store.s("boot_at", "0")); boolean crashed = Store.s("boot_crash", "").equals("1"); long lived = Long.parseLong(Store.s("boot_lived", "0"));
        if (android.os.Build.VERSION.SDK_INT >= 30 && last > 0) try {                       // Android also knows about native crashes and freezes
            android.app.ActivityManager am = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            for (android.app.ApplicationExitInfo i : am.getHistoricalProcessExitReasons(null, 0, 3)) {
                int r = i.getReason(); if (i.getTimestamp() < last) continue;
                if (r == android.app.ApplicationExitInfo.REASON_CRASH || r == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE || r == android.app.ApplicationExitInfo.REASON_ANR) {
                    if (!crashed) { crashed = true; lived = i.getTimestamp() - last; }
                    event(HealthCore.DEGRADED, APP, r == android.app.ApplicationExitInfo.REASON_ANR ? "appen hang og blev lukket" : r == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE ? "nedbrud i Androids afspiller" : "nedbrud: " + Store.s("crash_last", "").split("\n")[0]);
                    break;
                }
            }
        } catch (Throwable ignored) { }
        int early = HealthCore.early(Integer.parseInt(Store.s("boot_early", "0")), crashed, lived);
        safe = HealthCore.safe(early);
        Store.sp.edit().putString("boot_early", String.valueOf(early)).putString("boot_at", String.valueOf(now)).putString("boot_crash", "").putString("boot_lived", "0").commit();
        if (safe) { event(HealthCore.RECOVERING, APP, "sikker tilstand efter " + early + " nedbrud lige efter start"); clear(new File(c.getCacheDir(), "img")); clear(new File(c.getCacheDir(), "plex")); }
        ok(APP);
        data(c);
    }
    /** Called by the crash hook. */
    static void crashed() { Store.sp.edit().putString("boot_crash", "1").putString("boot_lived", String.valueOf(System.currentTimeMillis() - Long.parseLong(Store.s("boot_at", "0")))).commit(); }
    static void normal() { Store.sp.edit().putString("boot_early", "0").commit(); safe = false; }

    static void clear(File d) { File[] l = d.listFiles(); if (l != null) for (File f : l) if (f.isFile()) f.delete(); }

    // ---- data: a damaged value is fetched from the newest backup that has it whole; the damaged text is kept beside it
    static int data(Context c) {
        int fixed = 0, lost = 0;
        try {
            SharedPreferences p = Backup.prefs(c); Map<String, ?> all = p.getAll();
            if (p.getString("schema", null) == null && Backup.latest(c) != null) {              // Android lost the settings file, the backups are still here
                int n = Backup.restore(c, Backup.latest(c)); event(HealthCore.RECOVERING, DATA, "indstillingerne manglede · " + n + " værdier hentet fra backup"); ok(DATA); return n;
            }
            for (Map.Entry<String, ?> e : all.entrySet()) {
                if (!(e.getValue() instanceof String) || e.getKey().endsWith("_skadet") || !HealthCore.broken((String) e.getValue())) continue;
                String good = null;
                for (File f : Backup.newest(c)) { JSONObject o = Backup.read(f), v = o == null ? null : o.optJSONObject("prefs"), x = v == null ? null : v.optJSONObject(e.getKey()); if (x != null && !HealthCore.broken(x.optString("v"))) { good = x.optString("v"); break; } }
                SharedPreferences.Editor ed = p.edit().putString(e.getKey() + "_skadet", (String) e.getValue());
                if (good != null) { ed.putString(e.getKey(), good); fixed++; } else lost++;
                ed.commit();
                event(good != null ? HealthCore.RECOVERING : HealthCore.WARNING, DATA, "'" + e.getKey() + "' var beskadiget · " + (good != null ? "hentet fra backup" : "ingen backup har den; den gamle tekst er gemt"));
            }
            if (lost > 0) bad(DATA, lost + " værdier kunne ikke læses", false); else ok(DATA);
        } catch (Exception e) { bad(DATA, "kontrol fejlede: " + e, false); }
        return fixed;
    }

    /** A backup counts only when it has been restored: into a separate settings file, compared value by value, and thrown away again. */
    static String testBackup(Context c) {
        try {
            File f = Backup.latest(c); if (f == null) f = Backup.write(c, "");
            if (f == null) throw new Exception("ingen backup kunne skrives");
            SharedPreferences t = c.getApplicationContext().getSharedPreferences("rv_prove", 0); t.edit().clear().commit();
            int n = Backup.restoreInto(t, f), same = 0; JSONObject v = Backup.read(f).getJSONObject("prefs");
            for (Map.Entry<String, ?> e : t.getAll().entrySet()) { JSONObject x = v.optJSONObject(e.getKey()); Object y = e.getValue(); if (x != null && (y instanceof java.util.Set ? ((java.util.Set<?>) y).size() == x.optJSONArray("v").length() : y instanceof Float || String.valueOf(y).equals(x.optString("v")))) same++; }
            t.edit().clear().commit();
            if (n == 0 || same != n) throw new Exception("kun " + same + " af " + n + " værdier kom rigtigt tilbage");
            Store.put("backup_ok", System.currentTimeMillis() + "|" + n + "|" + f.getName()); ok(BACKUP);
            return n + " værdier gendannet og sammenlignet · " + f.getName();
        } catch (Exception e) { bad(BACKUP, "gendannelsesprøve: " + e.getMessage(), false); return "FEJL: " + e.getMessage(); }
    }

    /** Pictures that were cut off while downloading are thrown away and fetched again. */
    static int images(Context c) {
        int n = 0; File[] l = new File(c.getCacheDir(), "img").listFiles(); if (l == null) return 0;
        for (File f : l) { android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options(); o.inJustDecodeBounds = true; android.graphics.BitmapFactory.decodeFile(f.getPath(), o); if (o.outWidth <= 0 && f.delete()) n++; }
        return n;
    }
    static long free(Context c) { return c.getFilesDir().getUsableSpace(); }
    static void storage(Context c) {
        long f = free(c) >> 20;
        if (f >= 200) { ok(STORE); return; }
        clear(new File(c.getCacheDir(), "img")); bad(STORE, "kun " + f + " MB ledig · billedlageret er tømt", false);
    }

    /** Every night after the source check; the heavier parts on Sundays and on the 1st. */
    static String nightly(Context c) {
        StringBuilder b = new StringBuilder("\nSUNDHED\n"); Store.sp.edit().putString("health_night", String.valueOf(System.currentTimeMillis())).apply();
        data(c); storage(c); Backup.write(c, ""); b.append("Backup: ").append(testBackup(c)).append("\n");
        java.util.Calendar k = java.util.Calendar.getInstance();
        if (k.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY) b.append("Billedlager: ").append(images(c)).append(" beskadigede filer fjernet\n");
        if (k.get(java.util.Calendar.DAY_OF_MONTH) == 1) { int bad = 0; for (String[] e : events(80)) if (Integer.parseInt(e[0]) >= HealthCore.DEGRADED) bad++; b.append("Måned: ").append(bad).append(" alvorlige hændelser i loggen · nedbrud i alt ").append(Store.s("crash_n", "0")).append("\n"); }
        return b.toString();
    }

    /** "Reparer nu": everything here is safe to run at any time. */
    static String repair(Context c) {
        StringBuilder b = new StringBuilder(); event(HealthCore.RECOVERING, APP, "reparation startet af brugeren");
        int d = data(c); b.append("Data: ").append(d == 0 ? "intet beskadiget" : d + " værdier hentet fra backup").append("\n");
        int im = images(c); Img.failed.clear(); b.append("Billeder: ").append(im).append(" beskadigede fjernet, resten beholdt\n");
        storage(c); b.append("Lager: ").append(free(c) >> 20).append(" MB ledig\n");
        b.append("Backup: "); if (Backup.write(c, "") == null) b.append("kunne ikke skrives"); else b.append(testBackup(c)); b.append("\n");
        if (Plex.configured()) { Plex.gate.ok(); Plex.relocAt = 0; Pages.clear(); synchronized (Plex.memo) { Plex.memo.clear(); } try { b.append("Plex: OK · ").append(Plex.sections().size()).append(" biblioteker\n"); } catch (Exception e) { b.append("Plex: svarer ikke · tænd PC'en med Plex, resten af appen virker\n"); } }
        try { Ticker.weather(); ok(NET); b.append("Netværk: OK"); } catch (Exception e) { bad(NET, "ingen forbindelse", false); b.append("Netværk: ingen forbindelse"); }
        return b.toString();
    }

    static synchronized int state(String p) { return parts.get(p).state(vital(p)); }
    static synchronized int overall() {
        List<Integer> a = new ArrayList<>(), s = new ArrayList<>(); for (String p : VITAL) a.add(state(p)); for (String p : SERVICE) s.add(state(p));
        return safe ? HealthCore.RECOVERING : HealthCore.all(a, s);
    }
    static String line(Context c, String p) {
        Part x = parts.get(p); SimpleDateFormat f = new SimpleDateFormat("dd.MM HH:mm", Locale.US);
        if (x.fails > 0) return x.why;
        switch (p) {
            case APP: return "Version " + ver(c) + " · nedbrud i alt " + Store.s("crash_n", "0");
            case BACKUP: { String[] b = Store.s("backup_ok", "").split("\\|"); return b.length < 3 ? "ikke prøvet endnu" : "prøvet " + f.format(new Date(Long.parseLong(b[0]))) + " · " + b[1] + " værdier"; }
            case STORE: return (free(c) >> 20) + " MB ledig · billeder " + (Stats.dirSize(new File(c.getCacheDir(), "img")) >> 20) + " MB";
            case PLEX: if (!Plex.configured()) return "ikke forbundet"; break;
            case YT: if (!YtApi.on()) return "ingen nøgle · bruger kanalernes åbne lister"; if (YtApi.quotaBlocked()) return "dagens kvote er brugt · gemte hylder vises"; break;
        }
        return x.okAt == 0 ? "ikke brugt siden start" : "sidst OK " + f.format(new Date(x.okAt));
    }
    static String ver(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return "?"; } }
    static String text(Context c) {
        StringBuilder b = new StringBuilder("RETROVISION SUNDHED · " + HealthCore.CODE[overall()] + (safe ? " · SIKKER TILSTAND" : "") + "\n\n");
        for (String p : parts.keySet()) b.append(String.format(Locale.US, "%-12s %-11s %s%n", p, HealthCore.CODE[state(p)], line(c, p)));
        String n = Store.s("health_night", "0"); b.append("\nSidste natkontrol: ").append(n.equals("0") ? "ikke kørt endnu" : new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(Long.parseLong(n)))).append("\n\nHÆNDELSER\n");
        for (String[] e : events(40)) b.append(e[1]).append("  ").append(String.format(Locale.US, "%-11s", HealthCore.CODE[Integer.parseInt(e[0])])).append(e[2]).append(" · ").append(e[3]).append("\n");
        return b.toString();
    }
}
