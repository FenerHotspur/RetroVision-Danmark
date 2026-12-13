package dk.sefblood.retrovision;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** App-wide timers: the sleep timer and programme reminders. They act on whichever RetroVision screen is in front. */
public final class Alerts {
    public interface Shutdown { void shutdown(Runnable after); }

    static final Handler h = new Handler(Looper.getMainLooper());
    static long sleepAt;            // uptime when the TV "switches off", 0 = off
    static boolean warned, running;
    static final int[] STEPS = {0, 15, 30, 60, 90};

    public static void start() {
        if (running) return;
        running = true;
        tick();
    }

    static void tick() {
        h.postDelayed(() -> { check(); tick(); }, 15_000);
    }

    /** Next sleep step: Fra → 15 → 30 → 60 → 90 → Fra. Returns the minutes now set. */
    public static int cycleSleep() {
        int cur = sleepMinutesLeft(), next = 0;
        for (int s : STEPS) if (s > cur + 1) { next = s; break; }
        setSleep(next);
        return next;
    }

    public static void setSleep(int minutes) {
        sleepAt = minutes <= 0 ? 0 : SystemClock.uptimeMillis() + minutes * 60_000L;
        warned = false;
    }

    public static int sleepMinutesLeft() {
        if (sleepAt == 0) return 0;
        return (int) Math.max(0, (sleepAt - SystemClock.uptimeMillis() + 59_999) / 60_000);
    }

    public static String sleepLabel() { int m = sleepMinutesLeft(); return m == 0 ? "Fra" : m + " min"; }

    static void check() {
        Activity a = Remote.top.get();
        if (sleepAt > 0) {
            long left = sleepAt - SystemClock.uptimeMillis();
            if (left <= 60_000 && !warned && a != null) { warned = true; toast(a, "Sov-timer: TV'et slukker om 1 minut"); }
            if (left <= 0) {
                sleepAt = 0;
                if (a instanceof Shutdown) ((Shutdown) a).shutdown(a::finishAffinity);
                else if (a != null) a.finishAffinity();
                return;
            }
        }
        if (a == null || a.isFinishing()) return;
        List<JSONObject> due = Store.takeDueReminders();
        for (JSONObject j : due) remind(a, j);
    }

    static void toast(Activity a, String s) {
        if (a instanceof MainActivity) ((MainActivity) a).v.toast(s);
        else if (a instanceof PlayerActivity) ((PlayerActivity) a).osd.flash(s);
        else android.widget.Toast.makeText(a, s, android.widget.Toast.LENGTH_LONG).show();
    }

    static void remind(Activity a, JSONObject j) {
        Item ch = Item.fromJson(j.optJSONObject("ch"));
        String when = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(new java.util.Date(j.optLong("st")));
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("⏰ Påmindelse")
                .setMessage(j.optString("t") + "\nstarter kl. " + when + " på " + ("rvch".equals(ch.kind) ? "RV" + ch.num + " " : "") + ch.title)
                .setPositiveButton("SKIFT KANAL", (d, w) -> {
                    List<Item> list = new ArrayList<>();
                    int idx = 0;
                    if ("rvch".equals(ch.kind)) {
                        for (int i = 0; i < Schedule.IDS.length; i++) list.add(Schedule.channel(i));
                        idx = Schedule.index(ch.id);
                    } else if ("pxch".equals(ch.kind)) {
                        list.addAll(PlexTV.known());
                        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(ch.id)) idx = i;
                        if (idx == 0 && (list.isEmpty() || !list.get(0).id.equals(ch.id))) { list.clear(); list.add(ch); }
                    } else {
                        list.addAll(GuideActivity.live);
                        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(ch.id)) idx = i;
                        if (list.isEmpty()) list.add(ch);
                    }
                    if (a instanceof PlayerActivity) a.finish();
                    PlayerActivity.start(a, list, idx);
                })
                .setNegativeButton("LUK", null)
                .show();
    }
}
