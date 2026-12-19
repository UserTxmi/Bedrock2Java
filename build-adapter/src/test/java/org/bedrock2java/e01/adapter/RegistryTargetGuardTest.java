package org.bedrock2java.e01.adapter;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Release-review alarm for the D134 fact, not evidence about a private or live game binary. */
final class RegistryTargetGuardTest {
    @Test void requireReviewWhenThePinnedRegistryTargetChanges() throws Exception {
        assertEquals("26.3", FabricBackend.VERSIONS.get("minecraft"));
        var lock = Vectors.ROOT.resolve("build-adapter/src/main/resources/org/bedrock2java/e01/adapter/mojang-linux-v1.lock");
        var originals = Files.readAllLines(lock, StandardCharsets.US_ASCII).stream()
                .filter(line -> line.startsWith("mc-client ")).toList();
        assertEquals(1, originals.size());
        assertEquals("4508d006323f24fa02876310c192d739af56516eb259000ac50f0909a68c9a2d",
                originals.getFirst().split(" ")[2], "Re-review D134 Registry metadata before changing target");
    }
}
