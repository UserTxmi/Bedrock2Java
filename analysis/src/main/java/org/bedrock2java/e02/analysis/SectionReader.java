package org.bedrock2java.e02.analysis;

import java.util.ArrayList;
import org.bedrock2java.e02.bedrock.Budget;
import org.bedrock2java.e02.bedrock.ManifestParser;
import org.bedrock2java.e02.bedrock.ViewDiscovery;
import static org.bedrock2java.inspect.Inspection.*;

/** Stateless inspect/v1 endpoint. Input paths are evidence strings, never host locations. */
public final class SectionReader implements Reader {
    @Override public Inventory read(View view) throws Fault, InterruptedException {
        Budget budget = new Budget();
        var leaves = ViewDiscovery.scan(view, budget).leaves();
        // Apply even the narrower JSON admission limit to every applicable leaf before the first clone.
        for (var leaf : leaves) {
            budget.check();
            if ((leaf.relative().equals("manifest.json") || EntryIndex.definitionJson(leaf.relative()))
                    && leaf.payload().size() > MIB) throw new Fault("LIMIT-001");
        }
        var packs = new ArrayList<Pack>();
        var entries = new ArrayList<Entry>(leaves.size());
        for (var leaf : leaves) {
            budget.check();
            byte[] bytes = leaf.payload().data();
            if (leaf.relative().equals("manifest.json"))
                packs.add(ManifestParser.read(leaf.path(), bytes, budget));
            entries.add(EntryIndex.read(leaf.path(), leaf.relative(), bytes, budget));
        }
        budget.check();
        return new Inventory(SCHEMA, view.layout(), packs, entries);
    }
}
