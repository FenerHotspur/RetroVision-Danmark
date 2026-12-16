import dk.sefblood.retrovision.Txt;

/** Tests the real Txt.tidy (cases seen on the TV, 2026-12-16). Run: tools/run_tests.sh */
public class TxtTest {
    public static void main(String[] a) {
        String[][] t = {
            {"Film ·  · 125 min", "Film · 125 min"}, {" · 79 min", "79 min"}, {"TV Avisen\t\t Pri", "TV Avisen Pri"},
            {"2000 · 90 min", "2000 · 90 min"}, {"", ""}, {null, ""}, {"Kanal · ", "Kanal"}, {"a  b", "a b"},
            {"·", ""}, {"Gys · Komedie · 1987", "Gys · Komedie · 1987"}};
        int bad = 0;
        for (String[] x : t) { String r = Txt.tidy(x[0]); if (!r.equals(x[1])) { bad++; System.out.println("FAIL '" + x[0] + "' -> '" + r + "' (expected '" + x[1] + "')"); } }
        System.out.println("TxtTest cases=" + t.length + " fail=" + bad);
        System.exit(bad == 0 ? 0 : 1);
    }
}
