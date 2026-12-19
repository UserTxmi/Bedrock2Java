package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@EnabledOnOs(OS.LINUX)
class LinuxLibrariesTest {
    @TempDir Path root;

    // Inert header-shaped files: test selecting OS package layouts, not loading a single ELF object.
    private void layout(String name) throws Exception {
        Files.createDirectories(root.resolve("usr"));
        var dir = Files.createDirectories(root.resolve(name));
        for (String soname : LinuxLibraries.REQUIRED) {
            var physical = dir.resolve(soname + ".package");
            byte[] h = new byte[64];
            h[0] = 0x7f; h[1] = 'E'; h[2] = 'L'; h[3] = 'F'; h[4] = 2; h[5] = 1; h[6] = 1;
            h[16] = 3; h[18] = 62;
            Files.write(physical, h);
            Files.createSymbolicLink(dir.resolve(soname), physical.getFileName());
        }
    }

    @ParameterizedTest @ValueSource(strings = {"usr/lib/x86_64-linux-gnu", "usr/lib64", "usr/lib", "lib64"})
    void distroShapesMountOnlyKnownFilesReadOnly(String name) throws Exception {
        layout(name);
        var argv = LinuxLibraries.bindings(root, "Linux", "amd64");
        var targets = new HashSet<String>();
        for (int i = 0; i < argv.size(); i += 3) {
            assertEquals("--ro-bind", argv.get(i));
            var file = Path.of(argv.get(i + 1));
            assertTrue(Files.isRegularFile(file) && !Files.isSymbolicLink(file));
            targets.add(argv.get(i + 2));
        }
        assertEquals(LinuxLibraries.REQUIRED.stream().map(s -> "/usr/lib/" + s).collect(
                java.util.stream.Collectors.toSet()), targets);
        assertEquals(3 * targets.size(), argv.size());
        assertFalse(argv.contains(root.toString()));
    }

    @Test void missingOrWrongArchitectureIsNotPartialSupport() throws Exception {
        assertEquals("HOST-001", assertThrows(BuildStop.class,
                () -> LinuxLibraries.bindings(root, "Linux", "aarch64")).code);
        assertEquals("HOST-001", assertThrows(BuildStop.class,
                () -> LinuxLibraries.bindings(root, "Linux", "x86_64")).code);
        layout("usr/lib64");
        Files.write(root.resolve("usr/lib64/libc.so.6.package"), new byte[64]);
        assertEquals("HOST-001", assertThrows(BuildStop.class,
                () -> LinuxLibraries.bindings(root, "Linux", "x86_64")).code);
    }

    @Test void packageLinkOutsideKnownRootsRejected() throws Exception {
        layout("usr/lib");
        Path real = root.resolve("usr/lib/libc.so.6.package");
        var outside = Files.move(real, root.resolve("outside.package"));
        Files.createSymbolicLink(real, outside);
        assertEquals("HOST-001", assertThrows(BuildStop.class,
                () -> LinuxLibraries.bindings(root, "Linux", "amd64")).code);
    }

    @Test void packageModesExcludeGroupOrWorldWritable() {
        assertTrue(LinuxLibraries.safeMode(0100755));
        assertTrue(LinuxLibraries.safeMode(0100644));
        assertFalse(LinuxLibraries.safeMode(0100775));
        assertFalse(LinuxLibraries.safeMode(0100646));
    }

    @Test void mandatoryNamespacesAndLimits() {
        var cmd = LinuxCapsule.base();
        assertTrue(cmd.containsAll(List.of("--unshare-all", "--unshare-user", "--disable-userns",
                "--die-with-parent", "--new-session", "--clearenv", "--cap-drop", "ALL")));
        assertFalse(cmd.contains("--share-net"));
        assertFalse(cmd.contains("--ro-bind")); // Only the separately verified, per-file OS bindings.
        assertFalse(cmd.contains("--bind-try"));
    }
}
