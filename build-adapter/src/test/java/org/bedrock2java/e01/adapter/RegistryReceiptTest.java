package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import org.bedrock2java.e01.Ports.Built;
import org.bedrock2java.e01.Ports.Plan;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.e01.inspection.ProductionJarInspector;
import org.bedrock2java.e01.inspection.RegistryJarFixture;
import org.bedrock2java.e01.inspection.RegistryJarFixture.Shape;
import org.bedrock2java.fabric.FabricProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Exercises the existing receipt boundary, never Backend.build or Loom. Its input JAR is synthetic. */
@EnabledOnOs(OS.LINUX)
final class RegistryReceiptTest {
    @TempDir Path temp;
    private record Case(Plan plan, Path root, Path artifact, Map<String, String> original) {}

    private Case prepare(Shape shape) throws Exception {
        Plan plan = Vectors.plan("lima");
        Path root = Files.createDirectory(temp.resolve("work"), PrivatePaths.PRIVATE);
        FabricProject.emit(plan, root.resolve("project"));
        var original = ProductionJarInspector.inventory(root);
        assertEquals(FabricBackend.expectedProject(plan), original.keySet());
        assertEquals(14, original.size());
        Path input = Files.createDirectory(temp.resolve("fixture"), PrivatePaths.PRIVATE);
        return new Case(plan, root, RegistryJarFixture.write(input, plan, shape), original);
    }

    private static Built receipt(Case c) throws Exception {
        return FabricBackend.receipt(c.plan, c.root, c.artifact, c.original, System.nanoTime(),
                new Budget(Duration.ofSeconds(10)));
    }

    @Test void realReceiptBoundaryAcceptsTheSyntheticRegistryCrossing() throws Exception {
        Case c = prepare(Shape.VALID);
        String relative = "mod/" + c.plan.modId() + "-0.1.0.jar";
        byte[] originalWire = Files.readAllBytes(c.artifact);
        String expectedSha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(originalWire));
        var expected = new TreeMap<>(c.original);
        expected.put(relative, expectedSha);

        Built syntheticReceipt = receipt(c);
        assertEquals(relative, syntheticReceipt.jar());
        assertArrayEquals(originalWire, Files.readAllBytes(c.root.resolve(relative)));
        assertEquals(expected, ProductionJarInspector.inventory(c.root));
        assertEquals(expected, syntheticReceipt.hashes());
        assertEquals(Map.of("minecraft", "26.3", "java", "25", "gradle", "9.8.2", "loom", "1.19.6",
                "loader", "0.20.1", "fabricApi", "0.169.0+26.3"), syntheticReceipt.versions());
        assertTrue(syntheticReceipt.elapsedMillis() >= 0);
        CompiledPlanEvidence.check(c.root, c.plan, syntheticReceipt);
    }

    @ParameterizedTest
    @EnumSource(value = Shape.class, names = {"INVALID_STACK", "UNKNOWN_TARGET"})
    void invalidSyntheticArchiveCannotLeaveAReceiptOrMod(Shape shape) throws Exception {
        Case c = prepare(shape);
        assertEquals("JAR-001", assertThrows(BuildStop.class, () -> receipt(c)).code);
        assertFalse(Files.exists(c.root.resolve("mod")));
        assertEquals(c.original, ProductionJarInspector.inventory(c.root));
    }

    @Test void validSyntheticClassDoesNotOverrideProjectIntegrity() throws Exception {
        Case c = prepare(Shape.VALID);
        Files.writeString(c.root.resolve("project/README.md"), "independently edited README\n");
        var before = ProductionJarInspector.inventory(c.root);
        assertNotEquals(c.original, before);
        assertEquals("JAR-001", assertThrows(BuildStop.class, () -> receipt(c)).code);
        assertFalse(Files.exists(c.root.resolve("mod")));
        assertEquals(before, ProductionJarInspector.inventory(c.root));
    }
}
