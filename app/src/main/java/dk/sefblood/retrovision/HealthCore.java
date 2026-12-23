package dk.sefblood.retrovision;

import java.util.Collection;

/** 2.4: the rules of the health engine, without Android, tested in tests/CoreTest.java. */
public final class HealthCore {
    private HealthCore() { }
    public static final int HEALTHY = 0, WARNING = 1, RECOVERING = 2, DEGRADED = 3, CRITICAL = 4;
    public static final String[] CODE = {"HEALTHY", "WARNING", "RECOVERING", "DEGRADED", "CRITICAL"}, DA = {"SUND", "ADVARSEL", "GENOPRETTER", "FORRINGET", "KRITISK"};

    /** One failure can be chance (WARNING); several in a row mean the part is down (DEGRADED). Only the app itself and the data can be CRITICAL. */
    public static int part(int failsInRow, boolean retrying, boolean vital) {
        if (failsInRow <= 0) return HEALTHY;
        if (retrying && failsInRow < 5) return RECOVERING;
        if (failsInRow < 3) return WARNING;
        return vital ? CRITICAL : DEGRADED;
    }
    /** The whole app is as bad as its worst vital part; an outside service that is away never makes it worse than WARNING. */
    public static int all(Collection<Integer> vital, Collection<Integer> services) {
        int m = HEALTHY; for (int x : vital) m = Math.max(m, x);
        for (int x : services) if (x > HEALTHY) m = Math.max(m, WARNING);
        return m;
    }
    /** Early crashes in a row. A crash later than a minute after the start is an ordinary error, not a start that fails. */
    public static int early(int before, boolean crashed, long livedMs) { return crashed && livedMs < 60_000 ? before + 1 : 0; }
    /** After two starts that crashed at once, the third is the safe one. */
    public static boolean safe(int early) { return early >= 2; }
    /** Text that claims to be JSON but is cut off or damaged. */
    public static boolean broken(String s) {
        if (s == null || s.isEmpty() || s.charAt(0) != '{' && s.charAt(0) != '[') return false;
        int d = 0; boolean q = false; char open = s.charAt(0), last = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (q) { if (c == '\\') i++; else if (c == '"') q = false; }
            else if (c == '"') q = true; else if (c == '{' || c == '[') d++; else if (c == '}' || c == ']') { if (--d == 0 && i < s.length() - 1 && !s.substring(i + 1).trim().isEmpty()) return true; }
            if (c > ' ') last = c;
        }
        return q || d != 0 || last != (open == '{' ? '}' : ']');
    }
}
