package dk.sefblood.retrovision;

import java.util.regex.Pattern;

/** 2.4: takes logins out of anything that is logged or served on the Wi-Fi diagnostics pages. Pure Java, tested in tests/CoreTest.java.
 *  Before, "open http://host/live/USER/PASS/12.ts" (an Xtream channel) stood readable in /log. Slashes may be JSON-escaped (\/). */
public final class Redact {
    private Redact() { }
    static final String S = "(?:\\\\*/)", X = "[^/\\s\"\\\\?&]+";
    static final Pattern QUERY = Pattern.compile("(?i)([?&](?:x-plex-token|access_token|token|api_?key|key|password|pass|pwd|username|user|auth|sig|signature)=)[^&\\s\"\\\\]+");
    static final Pattern USERINFO = Pattern.compile("(" + S + S + ")[^/\\s\"\\\\@]+:[^/\\s\"\\\\@]+@");
    static final Pattern XTREAM = Pattern.compile("(?i)(" + S + "(?:live|movie|series|timeshift)" + S + ")" + X + "(" + S + ")" + X + "(" + S + "\\d)");
    static final Pattern XSHORT = Pattern.compile("(://|:\\\\+/\\\\+/)(" + X + ")(" + S + ")" + X + "(" + S + ")" + X + "(" + S + "\\d+(?:\\.(?:ts|m3u8|mkv|mp4))?)(?=$|[\\s\"?\\\\])");
    static final Pattern GOOGLE = Pattern.compile("AIza[0-9A-Za-z_\\-]{20,}");
    static final String M = "•••";

    public static String text(String s) {
        if (s == null || s.isEmpty()) return s;
        s = QUERY.matcher(s).replaceAll("$1" + M);
        s = USERINFO.matcher(s).replaceAll("$1" + M + "@");
        s = XTREAM.matcher(s).replaceAll("$1" + M + "$2" + M + "$3");
        s = XSHORT.matcher(s).replaceAll("$1$2$3" + M + "$4" + M + "$5");
        return GOOGLE.matcher(s).replaceAll(M);
    }

    /** true when the text carries a login */
    public static boolean has(String s) { return s != null && !text(s).equals(s); }

    /** The phone remote answers phones on the home network only: a web page on another site (or a name pointed at the TV) is refused. */
    public static boolean allowed(String host, String origin, String fetchSite) {
        String h = bare(host);
        if (!h.isEmpty() && !h.equals("localhost") && !h.matches("\\d{1,3}(\\.\\d{1,3}){3}")) return false;
        if (fetchSite != null && fetchSite.equalsIgnoreCase("cross-site")) return false;
        if (origin == null || origin.isEmpty()) return true;
        int i = origin.indexOf("://");
        if (i < 0) return false;                                            // "null" and other opaque origins
        String o = origin.substring(i + 3); int e = o.indexOf('/');
        return (e < 0 ? o : o.substring(0, e)).equalsIgnoreCase(host == null ? "" : host.trim());
    }
    static String bare(String h) { if (h == null) return ""; h = h.trim().toLowerCase(java.util.Locale.ROOT); int c = h.indexOf(':'); return c < 0 ? h : h.substring(0, c); }
}
