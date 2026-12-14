package dk.sefblood.retrovision;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * The daily, unattended run ("Content Hunter"). Checked 20 s after the app starts and every 3 hours;
 * does its work at most once per 20 hours, in the background, one step at a time, and every step may
 * fail without stopping the others.
 *
 * 1. Plex index refreshed (the old index stays usable if the server does not answer).
 * 2. Trending DK and "Friskt fra i dag" refreshed from the YouTube Data API (if a key is set and quota is left).
 * 3. Every channel seen in any shelf is recorded with when it was first seen ("discoveries").
 * 4. TOP 100 rebuilt when a week old.
 * 5. Up to 15 discovered channels have their public feed checked; one that fails 3 days running is dropped.
 * 6. Backup written; briefing written.
 */
public final class Hunter {
    static volatile boolean running;

    public static void maybeDaily(Context c) {
        long last = Long.parseLong(Store.s("brain_daily", "0"));
        if (running || System.currentTimeMillis() - last < 20 * 3_600_000L) return;
        running = true;
        final Context app = c.getApplicationContext();
        Net.IO.execute(() -> {
            long t0 = System.currentTimeMillis();
            Brain.log("daglig kørsel startet");
            int px = 0, found0 = Store.foundCount();
            try { Endless.forget(app); px = Endless.plexIndex(app).size(); } catch (Throwable e) { Brain.log("Plex: " + e.getMessage()); }
            if (YtApi.on()) {
                for (String cat : new String[]{"trend", "new"}) try { YtApi.refresh(cat); } catch (Throwable e) { Brain.log("YouTube " + cat + ": " + e.getMessage()); }
                try { harvest(); } catch (Throwable e) { Brain.log("høst: " + e.getMessage()); }
                try { Top100.get(); } catch (Throwable e) { Brain.log("TOP 100: " + e.getMessage()); }
            }
            try { validate(); } catch (Throwable e) { Brain.log("kontrol: " + e.getMessage()); }
            try { Backup.write(app, ""); } catch (Throwable ignored) { }
            try { Store.put("brain_brief", briefing(app)); } catch (Throwable ignored) { }
            Store.put("brain_daily", String.valueOf(System.currentTimeMillis()));
            Brain.log("daglig kørsel færdig på " + (System.currentTimeMillis() - t0) / 1000 + " s · Plex-titler " + px + " · nye kanaler " + (Store.foundCount() - found0) + " · API i dag " + Stats.apiToday());
            Stats.flush();
            running = false;
        });
    }

    public static void runNow(Context c) { Store.put("brain_daily", "0"); maybeDaily(c); }

    /** Record every channel in the current shelves (no API cost: the shelves are already loaded). */
    static void harvest() {
        int n = 0;
        synchronized (YtApi.mem) {
            for (String cat : YtApi.mem.keySet()) for (Item it : YtApi.mem.get(cat)) if (!it.genre.isEmpty() && Store.foundAdd(it.genre, it.studio, cat, System.currentTimeMillis())) n++;
        }
        if (n > 0) Brain.log("nye danske kanaler opdaget: " + n);
    }

    /** Check a rotating sample of discovered channels: does the public feed still answer? */
    static void validate() {
        List<String[]> f = Store.found();
        Collections.shuffle(f);
        int ok = 0, bad = 0;
        for (int i = 0; i < f.size() && i < 15; i++) {
            try { if (!DanishTV.feed(f.get(i)[0], "Opdaget på YouTube").isEmpty()) { ok++; Store.foundFail(f.get(i)[0], false); continue; } } catch (Throwable ignored) { }
            bad++;
            if (Store.foundFail(f.get(i)[0], true)) Brain.log("kanal fjernet efter 3 mislykkede dage: " + f.get(i)[1]);
        }
        if (ok + bad > 0) Brain.log("kontrolleret " + (ok + bad) + " kanaler · " + ok + " OK · " + bad + " svarede ikke");
    }

    // ---------------------------------------------------------------- texts (all from real data)
    public static String briefing(Context c) {
        StringBuilder b = new StringBuilder();
        b.append("DAGENS BRIEFING · ").append(new SimpleDateFormat("EEEE d. MMMM HH:mm", new Locale("da", "DK")).format(new Date())).append("\n\n");
        if (Plex.configured()) {
            try {
                List<Item> nw = Plex.items("/library/recentlyAdded?X-Plex-Container-Start=0&X-Plex-Container-Size=6", "Nyt", false);
                b.append("NYT PÅ PLEX: ");
                if (nw.isEmpty()) b.append("intet nyt");
                for (int i = 0; i < nw.size(); i++) b.append(i == 0 ? "" : ", ").append(nw.get(i).title);
                b.append("\n");
            } catch (Exception e) { b.append("PLEX: svarer ikke lige nu\n"); }
        }
        List<Item> tr = YtApi.mem.get("trend");
        if (tr != null && !tr.isEmpty()) {
            b.append("TRENDING DK: ");
            for (int i = 0; i < Math.min(3, tr.size()); i++) b.append(i == 0 ? "" : " · ").append(tr.get(i).title).append(" (").append(tr.get(i).studio).append(")");
            b.append("\n");
        }
        b.append("NYE KANALER (24 t): ").append(discoveries(5, 86_400_000L)).append("\n");
        b.append("DIN SMAG: ").append(Brain.tasteText(4)).append("\n");
        List<String> miss = new ArrayList<>();
        for (String[] cat : Top100.CATS) { int n = 0; for (Item it : Top100.cached()) if (cat[0].equals(it.genre)) n++; if (n < 3) miss.add(cat[1]); }
        if (!miss.isEmpty()) b.append("TYNDT DÆKKET: ").append(String.join(", ", miss)).append(" · tilføj gerne kanaler under DK YOUTUBE\n");
        b.append("HVILENDE KILDER: ").append(Brain.resting()).append(" · BLOKERET: ").append(Brain.count(Brain.BLOCK)).append(" · FASTGJORT: ").append(Brain.count(Brain.PIN));
        return b.toString();
    }

    public static String discoveries(int n, long within) {
        JSONObject o = Store.foundObj();
        List<JSONObject> l = new ArrayList<>();
        for (Iterator<String> k = o.keys(); k.hasNext(); ) { JSONObject e = o.optJSONObject(k.next()); if (e != null && e.optLong("t") > 0 && System.currentTimeMillis() - e.optLong("t") < within) l.add(e); }
        Collections.sort(l, (a, b) -> Long.compare(b.optLong("t"), a.optLong("t")));
        if (l.isEmpty()) return "ingen";
        StringBuilder sb = new StringBuilder(l.size() + ": ");
        for (int i = 0; i < l.size() && i < n; i++) sb.append(i == 0 ? "" : ", ").append(l.get(i).optString("n")).append(l.get(i).optString("c").isEmpty() ? "" : " (" + YtApi.name(l.get(i).optString("c")) + ")");
        return sb.toString();
    }

    public static String health(Context c) {
        StringBuilder b = new StringBuilder();
        boolean plexOk = false;
        if (Plex.configured()) try { plexOk = !Plex.sections().isEmpty(); } catch (Exception ignored) { }
        b.append("PLEX: ").append(!Plex.configured() ? "ikke forbundet" : plexOk ? "OK" : "SVARER IKKE (gammelt indeks bruges)").append("\n");
        b.append("YOUTUBE-NØGLE: ").append(YtApi.on() ? "aktiv" : "mangler").append(YtApi.quotaBlocked() ? " · kvote brugt op, gemte hylder bruges til " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(YtApi.quotaUntil)) : "")
                .append(" · hylder i hukommelsen ").append(YtApi.mem.size()).append("\n");
        Top100.cached();                                                  // loads the saved list (and its status) after a restart
        b.append("TOP 100: ").append(Top100.status).append("\n");
        b.append("KANALER: ").append(DanishTV.sources().size()).append(" i DANISH TV · ").append(Store.foundCount()).append(" opdaget i alt\n");
        long last = Long.parseLong(Store.s("brain_daily", "0"));
        b.append("DAGLIG KØRSEL: ").append(last == 0 ? "aldrig" : new SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(last))).append(running ? " · kører nu" : "").append("\n");
        File bk = Backup.latest(c);
        b.append("SENESTE BACKUP: ").append(bk == null ? "ingen" : bk.getName()).append("\n");
        b.append("HVILENDE KILDER: ").append(Brain.resting()).append(" · BLOKERET: ").append(Brain.count(Brain.BLOCK)).append(" · FASTGJORT: ").append(Brain.count(Brain.PIN)).append("\n\n");
        b.append(Stats.text(c));
        return b.toString();
    }
}
