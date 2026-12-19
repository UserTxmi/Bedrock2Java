package org.bedrock2java.e01.host;

import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Physical components stay legal; the virtual root-to-leaf path includes the generated ! separator. */
@EnabledOnOs(OS.LINUX)
class InspectVirtualBudgetTest {
    @TempDir Path root;
    @ParameterizedTest(name = "{0} budget, N+{1}")
    @CsvSource({"length,0", "length,1", "depth,0", "depth,1"})
    void packedPathAndDepth(String dimension, int delta) throws Exception {
        String wrapper = "p.mcpack";
        String prefix = wrapper + "!/";
        String member;
        if (dimension.equals("length")) {
            // Four short-enough components; only the marker-inclusive total reaches 240 or 241.
            String dirs = ("a".repeat(58) + "/").repeat(3);
            member = dirs + "b".repeat(MAX_PATH + delta - dirs.length() - prefix.length());
            assertEquals(MAX_PATH + delta, (prefix + member).length());
        } else {
            member = "q/".repeat(MAX_DEPTH + delta - 2) + "v";
            assertEquals(MAX_DEPTH + delta, (prefix + member).split("/").length);
        }

        byte[] content = {7};
        byte[] data = InspectInputTest.zipped(wrapper, InspectInputTest.zipped(member, content));
        Path input = Files.write(root.resolve("valid-container.mcaddon"), data);
        Path prior = Files.writeString(root.resolve("prior-result"), "preserve");
        Path output = root.resolve("unused");
        try (var session = InspectSession.open(input, output)) {
            if (delta == 0) {
                var view = session.snapshot(InspectInputTest.deadline());
                assertEquals(Layout.MCADDON, view.layout());
                assertEquals(Map.of(prefix + member, new Payload(content)), view.files());
            } else {
                InspectInputTest.code("LIMIT-001", () -> session.snapshot(InspectInputTest.deadline()));
            }
        }
        assertArrayEquals(data, Files.readAllBytes(input));
        assertEquals("preserve", Files.readString(prior));
        try (var paths = Files.list(root)) { assertEquals(Set.of(input, prior), paths.collect(Collectors.toSet())); }
    }
}
