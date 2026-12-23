package dk.sefblood.retrovision;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 2.3 "Natkontrol": once a night (from 03:30, when Android lets it run) every source is tried for real. Live channels
 * that fail twice rest and come back by themselves (Brain.markFailed). The result is a short report in the settings.
 */
public final class NightJob extends JobService {
    static final int ID = 71;
    static volatile boolean running;

    static void schedule(Context c, boolean force) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null || (!force && js.getPendingJob(ID) != null)) return;
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, 3); t.set(Calendar.MINUTE, 30); t.set(Calendar.SECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis() + 60_000) t.add(Calendar.DAY_OF_MONTH, 1);
        long wait = t.getTimeInMillis() - System.currentTimeMillis();
        int r = js.schedule(new JobInfo.Builder(ID, new ComponentName(c, NightJob.class)).setMinimumLatency(wait).setOverrideDeadline(wait + 4 * 3_600_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
        Remote.log("natkontrol planlagt om " + wait / 60_000 + " min · " + (r == JobScheduler.RESULT_SUCCESS ? "OK" : "afvist"));
    }

    @Override public boolean onStartJob(JobParameters p) {
        Store.init(this);
        new Thread(() -> { try { run(getApplicationContext()); } finally { schedule(getApplicationContext(), true); jobFinished(p, false); } }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return false; }

    static String run(Context c) {
        if (running) return "Kontrollen kører allerede";
        running = true;
        try {
            StringBuilder b = new StringBuilder("NATKONTROL · " + new SimpleDateFormat("d. MMMM HH:mm", new Locale("da", "DK")).format(new Date()) + "\n\n");
            if (Plex.configured()) { long t = System.currentTimeMillis(); try { int n = Plex.sections().size(); b.append("PLEX: OK · ").append(n).append(" biblioteker · ").append(System.currentTimeMillis() - t).append(" ms\n"); } catch (Exception e) { b.append("PLEX: svarer ikke (").append(e.getMessage()).append(")\n"); } }
            else b.append("PLEX: ikke forbundet\n");
            int ok = 0, n = 0;
            for (String[] s : DanishTV.BUILTIN) { if (n >= 6) break; n++; try { if (!DanishTV.feed(s[0], s[1]).isEmpty()) ok++; } catch (Exception ignored) { } }
            b.append("YOUTUBE: ").append(ok).append(" af ").append(n).append(" kanaler svarer\n");
            try { Ticker.weather(); b.append("VEJR: OK\n"); } catch (Exception e) { b.append("VEJR: svarer ikke\n"); }
            List<Item> all = new ArrayList<>(Endless.liveChannels());
            Collections.shuffle(all);
            Collections.sort(all, (x, y) -> Boolean.compare(Store.isFav(y), Store.isFav(x)));       // favourites first
            List<Item> bad = new ArrayList<>();
            n = Math.min(25, all.size());
            for (int i = 0; i < n; i++) if (!alive(all.get(i).url)) bad.add(all.get(i));
            boolean net = n > 0 && bad.size() * 10 >= n * 7;                                        // nearly all fail: the network, not the channels
            if (n > 0) b.append("LIVE TV: ").append(n - bad.size()).append(" af ").append(n).append(" prøvede kanaler svarer\n");
            else b.append("LIVE TV: ingen kanaler på listen\n");
            if (net) b.append("Næsten ingen kanaler svarede. Det ligner netværket, så ingen kanaler er sat til hvile.\n");
            else if (!bad.isEmpty()) {
                List<String> names = new ArrayList<>();
                for (Item it : bad) { Brain.markFailed(it, "natkontrol: svarer ikke", false); if (names.size() < 8) names.add(it.title); }
                b.append("Hviler og prøves igen senere:\n· ").append(String.join("\n· ", names)).append(bad.size() > 8 ? " m.fl." : "").append("\n");
            }
            if (net) Health.bad(Health.NET, "næsten ingen live-kanaler svarede", false); else if (n > 0) { Health.ok(Health.LIVE); Health.ok(Health.NET); }
            b.append(Health.nightly(c));
            Store.put("night_report", b.toString());
            Remote.log("natkontrol færdig · live " + (n - bad.size()) + "/" + n);
            return b.toString();
        } finally { running = false; }
    }

    static boolean alive(String url) {
        for (int i = 0; i < 2; i++) {
            HttpURLConnection h = null;
            try { h = Net.open(url, null, "GET", 5000); try (InputStream in = h.getInputStream()) { if (in.read() >= 0) return true; } }
            catch (Exception ignored) { } finally { if (h != null) h.disconnect(); }
            if (i == 0) try { Thread.sleep(1500); } catch (InterruptedException e) { return true; }
        }
        return false;
    }
}
