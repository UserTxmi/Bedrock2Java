package org.bedrock2java.e01.host;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.bedrock2java.inspect.Inspection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.LINUX)
class InspectPublicationTest {
    @TempDir Path tmp;
    /** Two cooperating writers with distinct marker bytes; no data is executable. */
    public static class Process {
        public static void main(String[] args) throws Exception {
            if (args.length == 0) {
                try (var unused = InspectSession.open(null, null)) {
                    throw new AssertionError("unsupported host accepted");
                } catch (HostFailure failure) {
                    System.out.println(failure.code());
                    return;
                }
            }
            Path root = Path.of(args[0]);
            String marker = args[1];
            byte[] data = marker.getBytes(StandardCharsets.US_ASCII);
            try (var session = InspectSession.open(root.resolve("selected"), root.resolve("published"))) {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
                session.snapshot(deadline);
                Files.createFile(root.resolve("ready" + marker));
                while (!Files.exists(root.resolve("start"))) {
                    if (System.nanoTime() - deadline >= 0) throw new AssertionError("barrier timeout");
                    Thread.sleep(10);
                }
                try {
                    session.publish(data, data, data, deadline);
                    System.out.println("WON");
                } catch (HostFailure failure) { System.out.println(failure.code()); }
            }
        }
    }
    private java.lang.Process spawn(String marker, boolean fakeOs, boolean denyNative) throws Exception {
        List<String> cp = new ArrayList<>();
        for (var cls : List.of(InspectPublicationTest.class, InspectSession.class, Inspection.class,
                org.apache.commons.compress.archivers.zip.ZipFile.class, org.apache.commons.io.IOUtils.class,
                org.apache.commons.lang3.StringUtils.class, org.apache.commons.codec.binary.Base64.class)) {
            cp.add(Path.of(cls.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        }
        var cmd = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xmx128m", denyNative ? "--illegal-native-access=deny" : "--enable-native-access=ALL-UNNAMED"));
        if (fakeOs) cmd.add("-Dos.name=unsupported-test");
        cmd.addAll(List.of("-cp", String.join(File.pathSeparator, cp), Process.class.getName()));
        if (!fakeOs && !denyNative) cmd.addAll(List.of(tmp.toString(), marker));
        return new ProcessBuilder(cmd).redirectOutput(tmp.resolve(marker + ".txt").toFile())
                .redirectError(java.lang.ProcessBuilder.Redirect.DISCARD).start();
    }
    @Test void capabilityFailurePrecedesEvenNullOperatorPaths() throws Exception {
        for (boolean fakeOs : List.of(false, true)) {
            String marker = fakeOs ? "os" : "native";
            var p = spawn(marker, fakeOs, !fakeOs);
            try {
                assertTrue(p.waitFor(10, TimeUnit.SECONDS));
                assertEquals(0, p.exitValue());
                assertEquals("HOST-001", Files.readString(tmp.resolve(marker + ".txt")).strip());
            } finally { if (p.isAlive()) p.destroyForcibly().waitFor(); }
        }
    }
    @Test void twoIndependentWritersCommitExactlyOneWholeResult() throws Exception {
        Path input = Files.createDirectory(tmp.resolve("selected")).resolve("manifest.json");
        Files.writeString(input, "unchanged");
        var a = spawn("alpha", false, false);
        java.lang.Process b = null;
        try {
            b = spawn("beta", false, false);
            assertNotEquals(a.pid(), b.pid());
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!Files.exists(tmp.resolve("readyalpha")) || !Files.exists(tmp.resolve("readybeta"))) {
                assertTrue(a.isAlive() && b.isAlive() && System.nanoTime() - deadline < 0);
                Thread.sleep(10);
            }
            Files.createFile(tmp.resolve("start"));
            assertTrue(a.waitFor(10, TimeUnit.SECONDS) && b.waitFor(10, TimeUnit.SECONDS));
            assertEquals(0, a.exitValue()); assertEquals(0, b.exitValue());
            String first = Files.readString(tmp.resolve("alpha.txt")).strip();
            String second = Files.readString(tmp.resolve("beta.txt")).strip();
            assertEquals(Set.of("WON", "OUTPUT-001"), new HashSet<>(List.of(first, second)));
            String winner = first.equals("WON") ? "alpha" : "beta";
            Path destination = tmp.resolve("published");
            try (var children = Files.list(destination)) { assertEquals(3, children.count()); }
            for (String file : List.of("report.json", "report.html", "inspection.log"))
                assertEquals(winner, Files.readString(destination.resolve(file)));
            assertEquals("unchanged", Files.readString(input));
            try (var children = Files.list(tmp)) {
                assertFalse(children.anyMatch(p -> p.getFileName().toString().startsWith(".b2j-")));
            }
        } finally {
            if (a.isAlive()) a.destroyForcibly().waitFor();
            if (b != null && b.isAlive()) b.destroyForcibly().waitFor();
        }
    }
}
