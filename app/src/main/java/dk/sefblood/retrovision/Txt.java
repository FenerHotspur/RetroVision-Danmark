package dk.sefblood.retrovision;

/** Pure-Java text helpers (no Android classes) so they can be unit-tested on any JVM — see tools/run_tests.sh. */
public final class Txt {
    private Txt() { }

    /** 2.0.1: display text without stray separators ("· 79 min", "Film ·  · 125") or runs of tabs/spaces from feeds. */
    public static String tidy(String s) {
        if (s == null || s.isEmpty()) return "";
        s = s.replaceAll("[\\s\\u00A0]+", " ").trim();
        if (s.indexOf('·') < 0) return s;
        StringBuilder b = new StringBuilder();
        for (String part : s.split("·")) { String q = part.trim(); if (q.isEmpty()) continue; if (b.length() > 0) b.append(" · "); b.append(q); }
        return b.toString();
    }
}
