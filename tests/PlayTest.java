import dk.sefblood.retrovision.*;
import java.util.*;

/** 2.5: winding, dropped lines, next episode, long channel lists, subtitle files. */
public class PlayTest {
    static int n, bad;
    static void eq(Object a, Object b, String what) { n++; if (!Objects.equals(a, b)) { bad++; System.out.println("FAIL " + what + ": '" + a + "' (expected '" + b + "')"); } }
    public static void main(String[] x) {
        long H = 3_600_000L;
        eq(Play.scrub(60_000, 2 * H, 1, 0), 90_000L, "one press on"); eq(Play.scrub(60_000, 2 * H, -1, 0), 45_000L, "one press back");
        eq(Play.scrub(5_000, 2 * H, -1, 0), 0L, "not before the start"); eq(Play.scrub(2 * H - 1000, 2 * H, 1, 0), 2 * H - 2000, "not past the end");
        eq(Play.scrub(500, 1000, 1, 0), 0L, "tiny clip"); eq(Play.scrub(60_000, 0, 1, 0), 90_000L, "unknown length");
        long p = 0; for (int r = 0; r < 60; r++) p = Play.scrub(p, 2 * H, 1, r);
        eq(p > 12 * 60_000L && p < 20 * 60_000L, true, "three seconds held: about a quarter of an hour, was " + p / 1000);
        long q = 0; for (int r = 1; r < 60; r++) q = Play.scrub(q, 180_000, 1, r); eq(q <= 178_000, true, "short film stays inside"); eq(Play.scrub(0, 180_000, 1, 50), 3_000L, "short film: gentle");
        eq(Play.early(30 * 60_000, 2 * H), true, "dropped"); eq(Play.early(2 * H - 5 * 60_000, 2 * H), false, "credits"); eq(Play.early(0, 2 * H), false, "nothing played"); eq(Play.early(20_000, 50_000), false, "clip");
        eq(Play.nextCard(40 * 60_000, 45 * 60_000, 39 * 60_000), true, "at the credits"); eq(Play.nextCard(38 * 60_000, 45 * 60_000, 39 * 60_000), false, "before"); eq(Play.nextCard(45 * 60_000 - 15_000, 45 * 60_000, 0), true, "no marker: last 20 s");
        eq(Play.nextCard(60_000, 45 * 60_000, 30_000), false, "odd marker in the first half"); eq(Play.nextCard(100_000, 110_000, 0), false, "short clip");
        eq(Play.inIntro(10_000, 5_000, 60_000), true, "intro"); eq(Play.inIntro(58_000, 5_000, 60_000), false, "intro nearly over"); eq(Play.inIntro(10_000, 0, 0), false, "no intro");
        eq(Play.follows("S1E9 · a", "S1E10 · b"), true, "next"); eq(Play.follows("S1E10 · a", "S2E1 · b"), true, "next season"); eq(Play.follows("S0E3 · a", "S1E1 · b"), false, "special"); eq(Play.follows("S1E2", "S1E2"), false, "double file"); eq(Play.follows("1994", "S1E2"), false, "film");
        eq(Arrays.toString(Play.window(10, 3, 60)), "[0, 10]", "short list"); eq(Arrays.toString(Play.window(12000, 0, 60)), "[0, 60]", "first"); eq(Arrays.toString(Play.window(12000, 11999, 60)), "[11940, 12000]", "last"); eq(Arrays.toString(Play.window(12000, 500, 60)), "[470, 530]", "middle");
        eq(Play.astray(2_000, 328_000, 2_000), true, "jump swallowed"); eq(Play.astray(329_000, 328_000, 2_000), false, "jump done"); eq(Play.astray(305_000, 328_000, 2_000), false, "few key frames"); eq(Play.astray(250_000, 60_000, 2_000), true, "jump back swallowed"); eq(Play.astray(64_000, 60_000, 4_000), false, "jump back done");
        eq(Play.wait(1) + "," + Play.wait(2) + "," + Play.wait(3), "1000,3000,7000", "waits");
        String da = "1\n00:00:01,000 --> 00:00:02,500\nRødgrød på åen\n";
        eq(Subs.decode(da.getBytes(java.nio.charset.StandardCharsets.UTF_8)), da, "utf-8"); eq(Subs.decode(da.getBytes(java.nio.charset.Charset.forName("windows-1252"))), da, "windows-1252");
        eq(Subs.decode(("\uFEFF" + da).getBytes(java.nio.charset.StandardCharsets.UTF_8)), da, "utf-8 with mark"); eq(Subs.decode(da.getBytes(java.nio.charset.StandardCharsets.UTF_16)), da, "utf-16");
        List<Subs.Cue> c = Subs.parse("WEBVTT\n\n" + da + "\n2\n00:01:00.000 --> 00:01:01.000 align:left\n<i>Hej</i>\n");
        eq(c.size(), 2, "cues"); eq(Subs.at(c, 1_500), "Rødgrød på åen", "cue"); eq(Subs.at(c, 60_500), "Hej", "tags away"); eq(Subs.at(c, 3_000), null, "between");
        System.out.println("PlayTest " + n + " checks, " + bad + " failed"); if (bad > 0) System.exit(1);
    }
}
