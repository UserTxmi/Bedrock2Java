package org.bedrock2java.e02.app;

import java.util.BitSet;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.bedrock2java.e02.app.WitnessLine.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DetachedAddressTest {
    /** Two equal-valued Needs are eligible without an explicit index. An actual detached index,
     * even when the pack name repeats its spelling, is evidence for only the indicated slot. */
    @ParameterizedTest @ValueSource(strings = {"/dependencies/0", "posición /dependencies/0"})
    void independentlyShownDetachedIndexIsNotErasedByAName(String name) throws Exception {
        BitSet both = BitSet.valueOf(new long[]{3}), first = BitSet.valueOf(new long[]{1});
        String line = "Desde «" + name + "» · p/manifest.json, posición /dependencies/0, 1.0.0: MATCH.";
        var evidence = new WitnessLine(line, 0, line.length(), new BitSet(), () -> {});
        var actual = evidence.detached(0, line.length(), new SourceSlots(0, 2, both), name, new Span[0]);
        assertEquals(first, actual);
    }

    @ParameterizedTest @ValueSource(strings = {"/dependencies/0", "desde /dependencies/1 hasta /dependencies/1"})
    void theSingleOptionalDisplayIsNotAnIndexRequiredByTheContract(String name) throws Exception {
        BitSet both = BitSet.valueOf(new long[]{3});
        String line = "De «" + name + "» · p/manifest.json, dos datos distintos y MATCH.";
        var evidence = new WitnessLine(line, 0, line.length(), new BitSet(), () -> {});
        assertEquals(both, evidence.detached(0, line.length(), new SourceSlots(0, 2, both), name, new Span[0]));
    }
}
