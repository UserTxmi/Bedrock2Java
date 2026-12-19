package org.bedrock2java.e02.app;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static org.bedrock2java.e02.app.WitnessLine.Span;

/** Two attested positions on a line may describe just one optional pack display.
 * Never subtract both. The ordered boundary sweep uses at most one trial per
 * presented pack plus one, not a Cartesian product of role interpretations. */
final class DisplayLayouts {
    private record Pair(Span first, Span last) {}
    private final Map<Integer, List<Pair>> rows = new HashMap<>();

    void either(int row, Span first, Span last) {
        rows.computeIfAbsent(row, unused -> new ArrayList<>()).add(new Pair(first, last));
    }

    List<Span[]> forRow(int row) {
        var pairs = rows.get(row);
        if (pairs == null) return List.of();
        var thresholds = new java.util.TreeSet<Integer>();
        thresholds.add(-1);
        for (var pair : pairs) thresholds.add(pair.first().to());
        List<Span[]> all = new ArrayList<>();
        for (int boundary : thresholds) {
            var held = new Span[pairs.size()];
            for (int i = 0; i < held.length; i++) {
                var pair = pairs.get(i);
                held[i] = pair.first().to() <= boundary ? pair.first() : pair.last();
            }
            all.add(held);
        }
        return all;
    }

    /** A plan is one concrete, nonoverlapping partition of one line. Combine
     * equivalent plans or a *single* varying observation, never union all slots
     * across incompatible multi-observation layouts (that would reuse evidence). */
    static List<BitSet> combine(List<BitSet> a, List<BitSet> b) {
        if (a.size() != b.size()) return b.size() > a.size() ? b : a;
        int varying = -1;
        for (int i = 0; i < a.size(); i++) if (!a.get(i).equals(b.get(i))) {
            if (varying >= 0) return a;
            varying = i;
        }
        if (varying >= 0) a.get(varying).or(b.get(varying));
        return a;
    }
}
