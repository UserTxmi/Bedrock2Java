package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;

/** Counts only source observations: one file may contain zero, one or many definitions. */
final class Counts {
    private final int[] files = new int[Family.values().length];
    private final int[] definitions = new int[Family.values().length];
    private int totalDefinitions;

    private Counts() {}

    static Counts of(Inventory inventory, Budget budget) throws Fault, InterruptedException {
        budget.check();
        Counts counts = new Counts();
        for (Entry file : inventory.files()) {
            budget.check();
            int family = file.family().ordinal();
            int observed = file.definitions().size();
            counts.files[family]++;
            counts.definitions[family] += observed;
            counts.totalDefinitions += observed;
        }
        return counts;
    }

    int files(Family family) { return files[family.ordinal()]; }
    int definitions(Family family) { return definitions[family.ordinal()]; }
    int definitions() { return totalDefinitions; }
}
