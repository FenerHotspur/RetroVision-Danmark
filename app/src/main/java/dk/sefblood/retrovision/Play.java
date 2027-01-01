package dk.sefblood.retrovision;

/** 2.5: the player's decisions, free of Android so they are tested on any JVM (tests/PlayTest.java). */
public final class Play {
    private Play() { }

    /** Where the timeline lands for one key event. One press: 15 s back or 30 s on. Held down: faster and faster, gentler in short videos. */
    public static long scrub(long at, long dur, int dir, int repeat) {
        long step = repeat == 0 ? (dir < 0 ? 15_000 : 30_000) : Math.min(60_000, 4_000 + repeat * 400L);
        if (repeat > 0 && dur > 0) step = Math.min(step, Math.max(2_000, dur / 60));
        long to = Math.max(0, at + dir * step);
        return dur > 0 ? Math.min(Math.max(0, dur - 2_000), to) : to;
    }

    /** "End of film" long before the end is a dropped connection, not the end. */
    public static boolean early(long pos, long dur) { return dur > 60_000 && pos > 0 && dur - pos > Math.max(60_000, dur / 10); }

    /** The next-episode card: from the end credits if Plex knows them, otherwise the last 20 s of anything longer than 5 minutes. */
    public static boolean nextCard(long pos, long dur, long credits) {
        if (dur <= 0 || pos <= 0) return false;
        if (credits > dur / 2 && pos >= credits) return true;
        return dur > 300_000 && pos >= dur - 20_000;
    }

    public static boolean inIntro(long pos, long from, long to) { return to > from && pos >= from && pos < to - 3_000; }

    /** Is b the episode after a? "S1E9 · x" → "S1E10 · y" or the first of the next season. Specials (S0) never lead into the series. */
    public static boolean follows(String a, String b) {
        int[] x = se(a), y = se(b);
        if (x == null || y == null || (x[0] == 0) != (y[0] == 0)) return false;
        return y[0] == x[0] ? y[1] > x[1] : y[0] > x[0];
    }
    static int[] se(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^S(\\d+)E(\\d+)").matcher(s == null ? "" : s);
        return m.find() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    /** Android's player sometimes swallows a jump and plays from where it was. true = this is not where we asked to be (30 s slack for films with few key frames). */
    public static boolean astray(long pos, long want, long since) { return pos < want - 30_000 || pos > want + since + 30_000; }

    /** First and last (exclusive) index of the part of a long channel list that fits in an Android intent. */
    public static int[] window(int size, int idx, int max) {
        if (size <= max) return new int[]{0, size};
        int from = Math.max(0, Math.min(size - max, idx - max / 2));
        return new int[]{from, from + max};
    }

    /** Pause before try n (1, 2, 3) to open a dropped stream again: 1, 3, 7 s. */
    public static long wait(int n) { return ((1L << n) - 1) * 1000; }
}
