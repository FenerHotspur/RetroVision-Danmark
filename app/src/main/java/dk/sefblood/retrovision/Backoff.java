package dk.sefblood.retrovision;

/** 2.4: after a server didn't answer, requests fail at once for 2, 8, 20, then 60 s instead of each waiting out an 8 s timeout.
 *  Pure Java, tested in tests/CoreTest.java. */
public final class Backoff {
    static final long[] WAIT = {2_000, 8_000, 20_000, 60_000};
    int fails; long until;
    public synchronized boolean ready(long now) { return now >= until; }
    public synchronized void ok() { fails = 0; until = 0; }
    /** Requests that were already under way when the first one failed count as the same failure. */
    public synchronized void fail(long now) { if (now < until) return; until = now + WAIT[Math.min(fails, WAIT.length - 1)]; fails++; }
    public synchronized long left(long now) { return Math.max(0, until - now); }
}
