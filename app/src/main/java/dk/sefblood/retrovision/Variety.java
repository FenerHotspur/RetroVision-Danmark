package dk.sefblood.retrovision;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 2.1: content variety for Endless TV and the YouTube feeds. Pure Java (no Android) so it is unit-tested and
 * simulated in tests/VarietyTest.java.
 *
 * Why: the old pick() drew 24 random candidates and chose by taste weight, avoiding only the last pool/2 titles
 * and (in memory, lost on restart) the last 6 channels. A channel with many videos and a high taste score kept
 * winning, so the same few channels came back again and again.
 *
 * Now, in this order:
 *  1. channel first, then title: every eligible channel gets one vote, so a channel with 15 videos is not 15× likelier;
 *  2. channels shown in the last {@code groupCooldown} picks are skipped (persisted, so it survives restarts);
 *  3. titles in the recent history are skipped (the whole history window, not half of it);
 *  4. taste still counts but is compressed (square root), and 20 % of picks explore the least-shown channels;
 *  5. if a rule leaves nothing it is relaxed step by step (title history first, channel cooldown last) —
 *     the TV never goes blank because of variety.
 * Weight 0 (blocked, failing / resting titles) is never picked: reliability before variety.
 */
public final class Variety {
    private Variety() { }

    /** 2.4: positions to keep so no id is shown twice, neither in the shelf nor against shelves already on the screen. A shelf that would
     *  get shorter than min is filled up again with its first own titles: never an empty shelf because of variety. */
    public static List<Integer> fresh(List<String> ids, Set<String> onScreen, int min) {
        List<Integer> keep = new ArrayList<>(), again = new ArrayList<>();
        Set<String> had = new HashSet<>();
        for (int i = 0; i < ids.size(); i++) if (had.add(ids.get(i))) (onScreen.contains(ids.get(i)) ? again : keep).add(i);
        for (int i = 0; i < again.size() && keep.size() < min; i++) keep.add(again.get(i));
        java.util.Collections.sort(keep);
        return keep;
    }

    public static final class Cand {
        public final String key, group;
        public final double weight;
        public Cand(String key, String group, double weight) { this.key = key; this.group = group; this.weight = weight; }
    }

    /**
     * @param pool         candidates (weight 0 = never)
     * @param recentKeys   newest first, titles shown before
     * @param recentGroups newest first, channels/shows shown before (one entry per pick)
     * @return index into pool, or -1 if every candidate has weight 0
     */
    public static int pick(List<Cand> pool, List<String> recentKeys, List<String> recentGroups, Random r) {
        if (pool.isEmpty()) return -1;
        Set<String> groups = new HashSet<>();
        for (Cand c : pool) if (c.weight > 0) groups.add(c.group);
        if (groups.isEmpty()) return -1;
        int cooldown = Math.min(12, groups.size() / 2);
        Set<String> coolG = new HashSet<>(recentGroups.subList(0, Math.min(cooldown, recentGroups.size())));
        // relax step by step, channel variety last: the title history shrinks first (full → ½ → ¼ → none),
        // only then is the channel cooldown dropped — the TV never goes blank because of variety rules.
        int hk = recentKeys.size();
        int[] windows = {hk, hk / 2, hk / 4, 0, 0};
        for (int level = 0; level < windows.length; level++) {
            Set<String> seenK = new HashSet<>(recentKeys.subList(0, windows[level]));
            boolean cool = level < windows.length - 1;
            Map<String, List<Integer>> byGroup = new HashMap<>();
            for (int i = 0; i < pool.size(); i++) {
                Cand c = pool.get(i);
                if (c.weight <= 0) continue;
                if (seenK.contains(c.key)) continue;
                if (cool && coolG.contains(c.group)) continue;
                byGroup.computeIfAbsent(c.group, k -> new ArrayList<>()).add(i);
            }
            if (byGroup.isEmpty()) continue;
            List<String> gs = new ArrayList<>(byGroup.keySet());
            java.util.Collections.sort(gs);                       // deterministic order for a given Random seed
            String g;
            if (r.nextDouble() < 0.2) {                            // explore: a channel that was shown least recently
                Map<String, Integer> seen = new HashMap<>();
                for (String s : recentGroups) seen.merge(s, 1, Integer::sum);
                int min = Integer.MAX_VALUE;
                List<String> least = new ArrayList<>();
                for (String s : gs) { int n = seen.getOrDefault(s, 0); if (n < min) { min = n; least.clear(); } if (n == min) least.add(s); }
                g = least.get(r.nextInt(least.size()));
            } else {                                               // one vote per channel, weighted by its best title
                double[] w = new double[gs.size()];
                double tot = 0;
                for (int i = 0; i < gs.size(); i++) {
                    double best = 0;
                    for (int idx : byGroup.get(gs.get(i))) best = Math.max(best, pool.get(idx).weight);
                    w[i] = Math.sqrt(best); tot += w[i];
                }
                double x = r.nextDouble() * tot;
                int k = 0;
                while (k < w.length - 1 && (x -= w[k]) > 0) k++;
                g = gs.get(k);
            }
            List<Integer> items = byGroup.get(g);
            double tot = 0;
            for (int idx : items) tot += Math.sqrt(pool.get(idx).weight);
            double x = r.nextDouble() * tot;
            for (int idx : items) { x -= Math.sqrt(pool.get(idx).weight); if (x <= 0) return idx; }
            return items.get(items.size() - 1);
        }
        return -1;
    }
}
