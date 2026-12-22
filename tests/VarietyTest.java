import dk.sefblood.retrovision.Variety;
import java.util.Set;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.*;

/**
 * Simulation (not a TV measurement): the old Endless.pick() model vs the new Variety.pick on the same pool —
 * 30 channels with 5–15 videos each, taste skewed (4 favourite channels ×4, 6 liked ×2, as the brain caps weights 0.35–4).
 * Also checks the safety rules: weight 0 is never picked, tiny pools still return something.
 * Run: tools/run_tests.sh
 */
public class VarietyTest {
    static final int PICKS = 400;

    static List<Variety.Cand> pool(Random r) {
        List<Variety.Cand> p = new ArrayList<>();
        for (int ch = 0; ch < 30; ch++) {
            double w = ch < 4 ? 4 : ch < 10 ? 2 : 1;
            int n = 5 + r.nextInt(11);
            for (int v = 0; v < n; v++) p.add(new Variety.Cand("yt:c" + ch + "v" + v, "ch" + ch, w));
        }
        return p;
    }

    /** The 2.0.2 algorithm (Endless.pick + Brain.weight's in-memory 6-channel penalty ×0.12), modelled 1:1. */
    static int oldPick(List<Variety.Cand> pool, List<String> rec, Deque<String> last6, Random r) {
        int keep = Math.min(rec.size(), Math.max(0, pool.size() / 2));
        Set<String> avoid = new HashSet<>(rec.subList(0, keep));
        List<Integer> cand = new ArrayList<>(); List<Double> ws = new ArrayList<>(); double tot = 0;
        for (int t = 0; t < 160 && cand.size() < 24; t++) {
            int i = r.nextInt(pool.size()); Variety.Cand c = pool.get(i);
            if (avoid.contains(c.key) || cand.contains(i)) continue;
            double w = c.weight * (last6.contains(c.group) ? 0.12 : 1);
            cand.add(i); ws.add(w); tot += w;
        }
        double x = r.nextDouble() * tot;
        for (int k = 0; k < cand.size(); k++) { x -= ws.get(k); if (x <= 0) return cand.get(k); }
        return cand.get(cand.size() - 1);
    }

    static double[] run(boolean neu, long seed) {
        Random r = new Random(seed);
        List<Variety.Cand> p = pool(new Random(7));
        List<String> rec = new ArrayList<>(), recG = new ArrayList<>(), seq = new ArrayList<>(), seqK = new ArrayList<>();
        Deque<String> last6 = new ArrayDeque<>();
        for (int n = 0; n < PICKS; n++) {
            if (!neu && n % 50 == 0) last6.clear();             // the old channel memory was lost on every app restart
            int i = neu ? Variety.pick(p, rec, recG, r) : oldPick(p, rec, last6, r);
            Variety.Cand c = p.get(i);
            rec.remove(c.key); rec.add(0, c.key); if (rec.size() > 300) rec.remove(300);
            recG.add(0, c.group); if (recG.size() > 50) recG.remove(50);
            last6.remove(c.group); last6.addFirst(c.group); while (last6.size() > 6) last6.removeLast();
            seq.add(c.group); seqK.add(c.key);
        }
        double distinct = 0; int windows = 0;
        for (int s = 0; s + 20 <= PICKS; s += 20) { distinct += new HashSet<>(seq.subList(s, s + 20)).size(); windows++; }
        int close = 0;                                         // same channel again within the next 3 picks
        for (int s = 0; s < PICKS; s++) for (int d = 1; d <= 3 && s + d < PICKS; d++) if (seq.get(s).equals(seq.get(s + d))) { close++; break; }
        Map<String, Integer> cnt = new HashMap<>();
        for (String g : seq) cnt.merge(g, 1, Integer::sum);
        List<Integer> v = new ArrayList<>(cnt.values()); v.sort(Collections.reverseOrder());
        int top4 = 0; for (int k = 0; k < 4 && k < v.size(); k++) top4 += v.get(k);
        int vidRepeat = 0;                                     // same video again within 100 picks
        for (int s = 0; s < PICKS; s++) for (int d = 1; d <= 100 && s + d < PICKS; d++) if (seqK.get(s).equals(seqK.get(s + d))) { vidRepeat++; break; }
        return new double[]{distinct / windows, close, 100.0 * top4 / PICKS, cnt.size(), vidRepeat};
    }

    public static void main(String[] a) {
        int bad = 0;
        double[] o = new double[5], nw = new double[5];
        for (long seed = 1; seed <= 20; seed++) { double[] x = run(false, seed), y = run(true, seed); for (int k = 0; k < 5; k++) { o[k] += x[k] / 20; nw[k] += y[k] / 20; } }
        String[] names = {"distinct channels per 20 picks", "same channel again within 3 picks", "share of the 4 favourite channels %", "channels used of 30", "same video again within 100 picks"};
        System.out.println("VarietyTest (simulation, 20 runs x " + PICKS + " picks)            old 2.0.2 -> new 2.1");
        for (int k = 0; k < 5; k++) System.out.printf(Locale.US, "  %-40s %8.1f -> %6.1f%n", names[k], o[k], nw[k]);
        if (!(nw[0] > o[0])) { bad++; System.out.println("FAIL distinct channels did not improve"); }
        if (!(nw[1] < o[1])) { bad++; System.out.println("FAIL close channel repeats did not drop"); }
        if (nw[1] != 0) { bad++; System.out.println("FAIL new algorithm repeated a channel within 3 picks"); }
        if (nw[4] != 0) { bad++; System.out.println("FAIL new algorithm repeated a video within 100 picks"); }
        // 2.3: DK YouTube categories (YtApi.pick). A popularity ranking of 80 videos from 25 channels where 4 big
        // channels own the top 20. Old: a random unseen one of the top 20. New: the top 80 through Variety.
        {
            int oldRep = 0, newRep = 0; Set<String> oldCh = new HashSet<>(), newCh = new HashSet<>();
            for (long seed = 1; seed <= 20; seed++) {
                Random rr = new Random(seed);
                List<Variety.Cand> rank = new ArrayList<>();
                for (int i = 0; i < 80; i++) rank.add(new Variety.Cand("v" + i, "ch" + (i < 20 ? i % 4 : 4 + rr.nextInt(21)), 1));
                List<String> rk = new ArrayList<>(), rg = new ArrayList<>(), ok = new ArrayList<>(), og = new ArrayList<>();
                for (int n = 0; n < 30; n++) {
                    List<Variety.Cand> fresh = new ArrayList<>();
                    for (Variety.Cand c : rank.subList(0, 20)) if (!ok.contains(c.key)) fresh.add(c);
                    Variety.Cand oc = (fresh.isEmpty() ? rank.subList(0, 20) : fresh).get(rr.nextInt(Math.min(20, Math.max(1, fresh.size()))));
                    if (og.size() > 0 && og.subList(0, Math.min(3, og.size())).contains(oc.group)) oldRep++;
                    ok.add(0, oc.key); og.add(0, oc.group); if (seed == 1) oldCh.add(oc.group);
                    Variety.Cand nc = rank.get(Variety.pick(rank, rk, rg, rr));
                    if (rg.size() > 0 && rg.subList(0, Math.min(3, rg.size())).contains(nc.group)) newRep++;
                    rk.add(0, nc.key); rg.add(0, nc.group); if (seed == 1) newCh.add(nc.group);
                }
            }
            System.out.printf(Locale.US, "  DK YouTube: same channel within 3 picks   %8d -> %6d  (20 runs x 30)%n", oldRep, newRep);
            System.out.printf(Locale.US, "  DK YouTube: channels in 30 picks           %8d -> %6d%n", oldCh.size(), newCh.size());
            if (newRep != 0 || newCh.size() <= oldCh.size()) { bad++; System.out.println("FAIL DK YouTube ranking still repeats channels"); }
        }
        // safety: weight 0 never picked; tiny pools still play something
        Random r = new Random(3);
        List<Variety.Cand> z = Arrays.asList(new Variety.Cand("a", "g1", 0), new Variety.Cand("b", "g2", 1));
        for (int i = 0; i < 200; i++) if (Variety.pick(z, Collections.emptyList(), Collections.emptyList(), r) != 1) { bad++; System.out.println("FAIL weight 0 picked"); break; }
        List<Variety.Cand> one = Collections.singletonList(new Variety.Cand("x", "g", 1));
        if (Variety.pick(one, Collections.singletonList("x"), Collections.singletonList("g"), r) != 0) { bad++; System.out.println("FAIL tiny pool returned nothing"); }
        if (Variety.pick(Collections.singletonList(new Variety.Cand("x", "g", 0)), Collections.emptyList(), Collections.emptyList(), r) != -1) { bad++; System.out.println("FAIL all-zero pool should return -1"); }
        System.out.println("VarietyTest fail=" + bad);
        System.exit(bad == 0 ? 0 : 1);
    }
}
