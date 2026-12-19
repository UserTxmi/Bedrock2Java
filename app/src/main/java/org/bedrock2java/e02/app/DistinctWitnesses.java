package org.bedrock2java.e02.app;

import java.util.Arrays;
import java.util.BitSet;
import org.bedrock2java.inspect.Inspection.Fault;

/**
 * Incremental assignment of distinct evidence spans to bounded declaration slots.
 * An unindexed witness may fit multiple declarations. Keep its alternatives so a later
 * explicitly indexed witness can displace it. At most one retained bitset per slot,
 * not one per line of the report. Iterative augmenting paths, no recursive backtracking.
 */
final class DistinctWitnesses {
    private final BitSet[] owners;
    private final int[] predecessor;
    private final int[] queue;
    private BitSet lastRedundant;
    private int assigned;

    DistinctWitnesses(int count) {
        owners = new BitSet[count];
        predecessor = new int[count];
        queue = new int[count];
    }

    int capacity() { return owners.length; }
    boolean complete() { return assigned == owners.length; }

    void offer(BitSet options, DependencyWitnesses.Checkpoint time) throws Fault, InterruptedException {
        time.check();
        for (int i = options.nextSetBit(0); i >= 0; i = options.nextSetBit(i + 1)) {
            if (owners[i] == null) {
                owners[i] = options;
                assigned++;
                return;
            }
        }
        if (options.equals(lastRedundant)) return;
        Arrays.fill(predecessor, -2);
        int tail = 0;
        for (int i = options.nextSetBit(0); i >= 0; i = options.nextSetBit(i + 1)) {
            predecessor[i] = -1;
            queue[tail++] = i;
        }
        for (int head = 0; head < tail; head++) {
            time.check();
            int slot = queue[head];
            var previous = owners[slot];
            for (int i = previous.nextSetBit(0); i >= 0; i = previous.nextSetBit(i + 1)) {
                if (predecessor[i] != -2) continue;
                predecessor[i] = slot;
                if (owners[i] == null) {
                    reassign(i, options);
                    assigned++;
                    return;
                }
                queue[tail++] = i;
            }
        }
        lastRedundant = options;
    }

    private void reassign(int vacancy, BitSet options) {
        while (predecessor[vacancy] >= 0) {
            int from = predecessor[vacancy];
            owners[vacancy] = owners[from];
            vacancy = from;
        }
        owners[vacancy] = options;
    }
}
