package dk.sefblood.retrovision;

import java.util.Calendar;
import java.util.TimeZone;

/** 2.0: fast XMLTV time parser ("yyyyMMddHHmmss[ +hhmm]") without SimpleDateFormat allocations.
 *  Returns 0 for anything it cannot read. Without an offset the local time zone is used (same as before). */
public final class XmlTime {
    private static final ThreadLocal<Calendar> LOCAL = ThreadLocal.withInitial(Calendar::getInstance);
    private static final long[] DAYS_BEFORE = {0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334};

    static int num(String s, int a, int n) {
        int v = 0;
        for (int i = a; i < a + n; i++) { char c = s.charAt(i); if (c < '0' || c > '9') return -1; v = v * 10 + (c - '0'); }
        return v;
    }

    public static long parse(String s) {
        if (s == null) return 0;
        s = s.trim();
        if (s.length() < 14) return 0;
        int y = num(s, 0, 4), mo = num(s, 4, 2), d = num(s, 6, 2), hh = num(s, 8, 2), mi = num(s, 10, 2), ss = num(s, 12, 2);
        if (y < 1970 || mo < 1 || mo > 12 || d < 1 || d > 31 || hh < 0 || hh > 23 || mi < 0 || mi > 59 || ss < 0 || ss > 60) return 0;
        String rest = s.substring(14).trim();
        if (rest.length() == 5 && (rest.charAt(0) == '+' || rest.charAt(0) == '-')) {
            int oh = num(rest, 1, 2), om = num(rest, 3, 2);
            if (oh < 0 || om < 0) return 0;
            long days = (y - 1970) * 365L + leapsBefore(y) - leapsBefore(1970) + DAYS_BEFORE[mo - 1] + (mo > 2 && leap(y) ? 1 : 0) + d - 1;
            long t = ((days * 24 + hh) * 60 + mi) * 60 + ss;
            long off = (oh * 60L + om) * 60;
            return (rest.charAt(0) == '+' ? t - off : t + off) * 1000L;
        }
        Calendar c = LOCAL.get();
        c.clear();
        c.setTimeZone(TimeZone.getDefault());
        c.set(y, mo - 1, d, hh, mi, ss);
        return c.getTimeInMillis();
    }

    static boolean leap(int y) { return (y % 4 == 0 && y % 100 != 0) || y % 400 == 0; }
    static long leapsBefore(int y) { y--; return y / 4 - y / 100 + y / 400; }
}
