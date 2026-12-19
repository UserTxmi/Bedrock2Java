package org.bedrock2java.e01.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ServiceLoader;
import java.util.stream.Stream;
import org.bedrock2java.e01.Ports.Backend;
import org.bedrock2java.e01.Ports.Failed;
import org.bedrock2java.e01.Ports.Item;
import org.bedrock2java.e01.Ports.Plan;
import org.bedrock2java.e01.Ports.Workspace;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** BC-01, at the public typed port without A, B, a network call or a game. */
@EnabledOnOs(OS.LINUX)
class R2PlanContractTest {
    private static final String ASCII = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final ObjectMapper JSON = new ObjectMapper();
    @TempDir Path temp;

    @TestFactory Stream<DynamicTest> everyAsciiFormatTokenFailsBeforeWorkspace() throws Exception {
        var backend = ServiceLoader.load(Backend.class).findFirst().orElseThrow();
        var lima = Vectors.plan("lima");
        var absentRoot = temp.resolve("absent-work");
        var absentCache = temp.resolve("absent-cache");
        var sentinelRoot = Files.createDirectory(temp.resolve("preserve-work"), PrivatePaths.PRIVATE);
        var sentinelCache = Files.createDirectory(temp.resolve("preserve-cache"), PrivatePaths.PRIVATE);
        var retainedWork = Files.writeString(sentinelRoot.resolve("prior"), "work unchanged");
        var retainedCache = Files.writeString(sentinelCache.resolve("prior"), "cache unchanged");
        var names = Stream.concat(ASCII.chars().mapToObj(code -> "Ci§" + (char) code + "trus"),
                Stream.of("§CLima", "Li§Lma§R", "§cLima")).toList();
        assertEquals(65, names.size());
        return names.stream().map(name -> DynamicTest.dynamicTest(name, () -> {
            var plan = named(lima, name);
            // Null would yield PATH-001 and an occupied root OUTPUT-001 if Workspace validation ran first.
            for (var ws : new Workspace[]{null, new Workspace(absentRoot, absentCache, true),
                    new Workspace(sentinelRoot, sentinelCache, false)}) {
                var rejected = assertInstanceOf(Failed.class, backend.build(plan, ws));
                assertEquals("PLAN-001", rejected.code());
                assertFalse(rejected.generated());
            }
            assertFalse(Files.exists(absentRoot));
            assertFalse(Files.exists(absentCache));
            assertOnlyFile(retainedWork, "work unchanged");
            assertOnlyFile(retainedCache, "cache unchanged");
        }));
    }

    private static void assertOnlyFile(Path expected, String data) throws Exception {
        try (var paths = Files.list(expected.getParent())) {
            assertEquals(List.of(expected), paths.toList());
        }
        assertEquals(data, Files.readString(expected));
    }

    @TestFactory Stream<DynamicTest> literalsSurviveOneDecodeAndBackendEmission() throws Exception {
        // JSON bytes decode to the literal six ASCII characters backslash-u-0-0-a-7 plus "cLima".
        // The typed Backend must not do a second JSON decoding pass.
        String once = JSON.readValue("\"\\\\u00a7cLima\"", String.class);
        assertEquals("\\" + "u00a7cLima", once);
        var names = List.of("§ 2", "§Ω", "fin §", "Limón 🍋", once);
        var lima = Vectors.plan("lima");
        var backend = ServiceLoader.load(Backend.class).findFirst().orElseThrow();
        return names.stream().map(name -> DynamicTest.dynamicTest(name, () -> {
            var root = Files.createTempDirectory(temp, "work-", PrivatePaths.PRIVATE);
            var cache = Files.createTempDirectory(temp, "cache-", PrivatePaths.PRIVATE);
            var failed = assertInstanceOf(Failed.class, backend.build(named(lima, name), new Workspace(root, cache, true)));
            assertTrue(failed.generated());
            assertEquals("CACHE-001", failed.code()); // Offline-empty is intentional, never a Loom invocation.
            assertFalse(Files.exists(root.resolve("mod")));
            var lang = root.resolve("project/src/main/resources/assets/b2j_demo/lang/en_us.json");
            var text = JSON.readTree(lang.toFile()).required("item.b2j_demo.lima").textValue();
            assertEquals(name, text);
            try (var files = Files.list(cache)) { assertEquals(0, files.count()); }
        }));
    }

    private static Plan named(Plan p, String name) {
        return new Plan(p.schema(), p.pack(), p.modId(), new Item(p.item().id(), name, p.item().stack()),
                p.origin(), p.png(), p.pngSha256());
    }
}
