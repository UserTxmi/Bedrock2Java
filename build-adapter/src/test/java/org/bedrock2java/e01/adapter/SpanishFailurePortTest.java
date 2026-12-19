package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Locale;
import java.util.ServiceLoader;
import java.util.stream.Stream;
import org.bedrock2java.e01.Ports.Backend;
import org.bedrock2java.e01.Ports.Failed;
import org.bedrock2java.e01.Ports.Plan;
import org.bedrock2java.e01.Ports.Workspace;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.e01.inspection.ProductionJarInspector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/** ES-1 tests at the actual e01/v1 port. No analyzer, report renderer, transport or Loom substitutes. */
@EnabledOnOs(OS.LINUX)
class SpanishFailurePortTest {
    private static final String MARKER = "not-public-es1";
    private final Backend backend = ServiceLoader.load(Backend.class).findFirst().orElseThrow();
    @TempDir Path temp;

    @Test void emptyOfflineCacheReturnsActionableSpanishAndOnlyTheEditableProject() throws Exception {
        Path root = privateDir("work"), cache = privateDir("cache");
        var f = assertInstanceOf(Failed.class, backend.build(Vectors.plan("lima"), new Workspace(root, cache, true)));
        assertGeneratedOnly(root);
        try (var contents = Files.list(cache)) { assertEquals(0L, contents.count()); }
        assertCacheMiss(f);
    }

    @Test void invalidExistingOfflineCacheIsNotRepairedOrOverwritten() throws Exception {
        Path root = privateDir("work"), cache = privateDir("cache");
        var badSnapshot = Files.createDirectory(cache.resolve("e01-objects-" + ArtifactCatalog.bundled().fingerprint()));
        Path existing = Files.writeString(badSnapshot.resolve(MARKER), "unchanged");
        var f = assertInstanceOf(Failed.class, backend.build(Vectors.plan("lima"), new Workspace(root, cache, true)));
        assertGeneratedOnly(root);
        assertEquals("unchanged", Files.readString(existing));
        try (var contents = Files.walk(cache)) { assertEquals(3L, contents.count()); }
        assertCacheMiss(f);
    }

    @Test void invalidPlanPreemptsAbsentWorkspaceAndCache() throws Exception {
        Plan p = Vectors.plan("lima");
        var invalid = new Plan(p.schema(), p.pack(), p.modId(), p.item(), p.origin(), p.png(), "0".repeat(64));
        Path absent = temp.resolve(MARKER);
        var f = assertInstanceOf(Failed.class, backend.build(invalid, new Workspace(absent, absent, true)));
        assertCode(f, "PLAN-001", false);
        assertFalse(Files.exists(absent));
        SpanishFailureText.words(f.reason(), "plan", "inval|no.{0,16}valid|incorrect|incumpl|malform|rechaz");
        SpanishFailureText.words(f.remedy(), "plan|icon", "valida|revis|correg|us[aá]|proporcion|utiliz");
    }

    @Test void occupiedWorkRootPreservesItsExistingFile() throws Exception {
        Path root = privateDir("work"), cache = privateDir("cache");
        var existing = Files.writeString(root.resolve(MARKER), "existing");
        var f = assertInstanceOf(Failed.class, backend.build(Vectors.plan("lima"), new Workspace(root, cache, true)));
        assertCode(f, "OUTPUT-001", false);
        SpanishFailureText.words(f.reason(), "ocupad|no esta vaci|no vaci|contiene");
        SpanishFailureText.words(f.remedy(), "vaci|nuev");
        assertEquals("existing", Files.readString(existing));
        try (var contents = Files.list(root)) { assertEquals(1L, contents.count()); }
        try (var contents = Files.list(cache)) { assertEquals(0L, contents.count()); }
    }

    @Test void overlappingRootsRejectThePathWithoutWriting() throws Exception {
        Path root = privateDir("same");
        var f = assertInstanceOf(Failed.class, backend.build(Vectors.plan("lima"), new Workspace(root, root, true)));
        assertCode(f, "PATH-001", false);
        SpanishFailureText.words(f.reason(), "directorio|ruta|carpeta");
        SpanishFailureText.words(f.remedy(), "separad|distint|diferent|independient");
        try (var contents = Files.list(root)) { assertEquals(0L, contents.count()); }
    }

    private void assertCacheMiss(Failed f) {
        assertCode(f, "CACHE-001", true);
        // Semantic oracle for this scenario only: prose is not serialized as a machine protocol.
        SpanishFailureText.words(f.reason(), "cache", "falta|ausen|no (esta|hay|se encontro)|inval",
                "inval|no.{0,9}valid|danad|integri");
        SpanishFailureText.words(f.remedy(), "cache", "integri|verific|comprob", "version|fijad");
        assertFalse(SpanishFailureText.fold(f.reason() + " " + f.remedy()).matches(
                "(?s).*(reconect|reconnect|volver a conectar|volve a conectar|conectate|descarg).*"));
    }

    private void assertCode(Failed f, String code, boolean generated) {
        assertEquals(code, f.code());
        assertEquals(generated, f.generated());
        SpanishFailureText.safe(f);
        assertFalse(f.reason().contains(temp.toString()) || f.remedy().contains(temp.toString()));
    }

    private static void assertGeneratedOnly(Path root) throws Exception {
        assertEquals(FabricBackend.expectedProject(Vectors.plan("lima")),
                ProductionJarInspector.inventory(root).keySet());
        assertFalse(Files.exists(root.resolve("mod")));
    }

    private Path privateDir(String purpose) throws Exception {
        return Files.createDirectory(temp.resolve(MARKER + "-" + purpose), PrivatePaths.PRIVATE);
    }
}

/** Broad Spanish semantic checks on reviewed fixture output; punctuation and exact wording are not API. */
final class SpanishFailureText {
    private SpanishFailureText() {}

    static String fold(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }

    static void words(String actual, String... concepts) {
        for (String concept : concepts)
            assertTrue(java.util.regex.Pattern.compile(concept).matcher(fold(actual)).find(),
                    () -> "Missing expected Spanish concept: " + concept);
    }

    static void safe(Failed f) {
        String both = f.reason() + " " + f.remedy();
        assertFalse(f.reason().isBlank() || f.remedy().isBlank());
        assertFalse(both.chars().anyMatch(Character::isISOControl));
        assertTrue(Stream.of("not-public-es1", "://", "Exception", "PATH=", "reconnect", "official retrieval",
                        "check the fixed", "supply a new", "private linux build containment")
                .noneMatch(x -> both.toLowerCase(Locale.ROOT).contains(x.toLowerCase(Locale.ROOT))));
    }
}
