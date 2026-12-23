import dk.sefblood.retrovision.*;
import java.util.*;

/** 2.4: logins never reach logs, the remote refuses other sites, back-off steps, no video twice on one screen. */
public class CoreTest {
    static int n, bad;
    static void eq(Object a, Object b, String what) { n++; if (!Objects.equals(a, b)) { bad++; System.out.println("FAIL " + what + ": '" + a + "' (expected '" + b + "')"); } }
    public static void main(String[] x) {
        String[][] r = {
            {"open http://tv.example:8080/live/ole/hemmelig/123.ts", "open http://tv.example:8080/live/•••/•••/123.ts"},
            {"http://tv.example:8080/ole/hemmelig/123.m3u8", "http://tv.example:8080/•••/•••/123.m3u8"},
            {"http:\\/\\/tv.example\\/live\\/ole\\/hemmelig\\/123.ts\"", "http:\\/\\/tv.example\\/live\\/•••\\/•••\\/123.ts\""},
            {"http://a/get.php?username=ole&password=hemmelig&type=m3u_plus", "http://a/get.php?username=•••&password=•••&type=m3u_plus"},
            {"/photo/x?width=2&X-Plex-Token=abcDEF123", "/photo/x?width=2&X-Plex-Token=•••"},
            {"https://ole:pw@host/x", "https://•••@host/x"},
            {"key AIzaSyA1234567890abcdefghijklmnopqrstu end", "key ••• end"},
            {"https://dr.example/hls/live/2022/stream/master.m3u8", "https://dr.example/hls/live/2022/stream/master.m3u8"},
            {"PLEX 312 ms 40 KB /library/sections/1/all?type=1", "PLEX 312 ms 40 KB /library/sections/1/all?type=1"}};
        for (String[] t : r) eq(Redact.text(t[0]), t[1], "redact");
        eq(Redact.has("https://iptv-org.github.io/iptv/countries/dk.m3u"), false, "public playlist has no login");
        eq(Redact.allowed("192.168.1.104:8765", null, null), true, "curl / address bar");
        eq(Redact.allowed("192.168.1.104:8765", "http://192.168.1.104:8765", "same-origin"), true, "own page");
        eq(Redact.allowed("192.168.1.104:8765", "https://evil.example", "cross-site"), false, "other site");
        eq(Redact.allowed("192.168.1.104:8765", null, "cross-site"), false, "image tag on another site");
        eq(Redact.allowed("evil.example:8765", null, null), false, "name pointed at the TV");
        eq(Redact.allowed("192.168.1.104:8765", "null", null), false, "opaque origin");
        Backoff b = new Backoff();
        eq(b.ready(0), true, "fresh"); b.fail(1000); b.fail(1001); eq(b.left(1000), 2000L, "parallel failures count once");
        eq(b.ready(3000), true, "after 2 s"); b.fail(3000); eq(b.left(3000), 8000L, "second"); b.fail(11000); b.fail(31000); b.fail(91000); eq(b.left(91000), 60000L, "capped"); b.ok(); eq(b.ready(91001), true, "ok resets");
        eq(Variety.fresh(Arrays.asList("a", "b", "c", "a", "d", "e"), new HashSet<>(Arrays.asList("b")), 2), Arrays.asList(0, 2, 4, 5), "no repeats");
        eq(Variety.fresh(Arrays.asList("a", "b", "c"), new HashSet<>(Arrays.asList("a", "b", "c")), 2), Arrays.asList(0, 1), "never an empty shelf");
        System.out.println("CoreTest cases=" + n + " fail=" + bad);
        System.exit(bad == 0 ? 0 : 1);
    }
}
