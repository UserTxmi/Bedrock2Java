package org.bedrock2java.e01.inspection;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

final class CleanInventoryTest {
    @TempDir Path scratch;

    @Test void inventoriesOnlyRegularFilesWithRelativeNamesAndExactDigests() throws Exception {
        Path root = Files.createDirectory(scratch.resolve("clean"));
        Files.createDirectories(root.resolve("project/src/main"));
        Files.createDirectories(root.resolve("mod"));
        Files.writeString(root.resolve("project/src/main/Entry.java"), "alpha");
        Files.write(root.resolve("mod/test-0.1.0.jar"), new byte[] {0, 1, 2});
        var hashes = ProductionJarInspector.inventory(root);
        assertEquals(List.of("mod/test-0.1.0.jar", "project/src/main/Entry.java"), List.copyOf(hashes.keySet()));
        for (var e : hashes.entrySet()) assertEquals(HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(root.resolve(e.getKey())))), e.getValue());
        assertThrows(UnsupportedOperationException.class, () -> hashes.clear());
    }

    @ParameterizedTest @ValueSource(strings = {"symlink", "directory-link", "hardlink", "extra-empty", "deep", "many", "size", "unexpected-name"})
    void failsClosedOnUnfitOutput(String kind) throws Exception {
        Path root = Files.createDirectory(scratch.resolve("work"));
        Path outside = Files.writeString(scratch.resolve("unrelated.txt"), "unchanged");
        switch (kind) {
            case "symlink" -> Files.createSymbolicLink(root.resolve("copy"), outside);
            case "directory-link" -> Files.createSymbolicLink(root.resolve("folder"), scratch);
            case "hardlink" -> Files.createLink(root.resolve("copy"), outside);
            case "extra-empty" -> Files.createDirectory(root.resolve("unused"));
            case "deep" -> {
                Path deep = root;
                for (int i = 0; i < 17; i++) deep = deep.resolve("a");
                Files.writeString(Files.createDirectories(deep).resolve("a"), "bounded");
            }
            case "many" -> { for (int i = 0; i < 65; i++) Files.write(root.resolve("a" + i), new byte[0]); }
            case "size" -> Files.write(root.resolve("large"), new byte[4 * 1024 * 1024 + 1]);
            case "unexpected-name" -> Files.write(root.resolve(".private"), new byte[0]);
            default -> fail("bad case");
        }
        assertTrue(assertThrows(IOException.class, () -> ProductionJarInspector.inventory(root))
                .getMessage().startsWith("JAR-001"));
        assertEquals("unchanged", Files.readString(outside));
    }
}
