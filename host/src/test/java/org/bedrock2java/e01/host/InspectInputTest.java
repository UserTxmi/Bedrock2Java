package org.bedrock2java.e01.host;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.zip.CRC32;
import java.io.ByteArrayOutputStream;
import org.bedrock2java.inspect.Inspection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.function.Executable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.LINUX)
class InspectInputTest {
    @TempDir Path tmp;
    private static final byte[] CONTENT = new byte[]{11, 22, 33};
    static long deadline() { return System.nanoTime() + TimeUnit.SECONDS.toNanos(30); }
    static void code(String value, Executable attempt) {
        assertEquals(value, assertThrows(HostFailure.class, attempt).code());
    }
    private Inspection.View view(Path in) throws Exception {
        try (var session = InspectSession.open(in, tmp.resolve("out"))) {
            return session.snapshot(deadline());
        } finally { assertFalse(Files.exists(tmp.resolve("out"))); }
    }

    @Test void looseLimitsAtNAndNPlusOne() throws Exception {
        var folder = Files.createDirectory(tmp.resolve("source"));
        var file = folder.resolve("inert.dat");
        byte[] exact = new byte[Inspection.MAX_FILE];
        exact[exact.length - 1] = 42;
        Files.write(file, exact);
        assertArrayEquals(exact, view(folder).files().get("inert.dat").data());
        Files.write(file, new byte[1], java.nio.file.StandardOpenOption.APPEND);
        code("LIMIT-001", () -> view(folder));
        assertEquals(Inspection.MAX_FILE + 1L, Files.size(file));
        Files.delete(file);
        Path deep = folder;
        for (int i = 1; i < Inspection.MAX_DEPTH; i++) deep = Files.createDirectory(deep.resolve("ok"));
        Path leaf = Files.write(deep.resolve("note"), CONTENT);
        assertEquals(1, view(folder).files().size());
        Files.delete(leaf);
        Files.write(Files.createDirectory(deep.resolve("ok")).resolve("note"), CONTENT);
        code("LIMIT-001", () -> view(folder));
    }
    @Test void ordinaryRelativeNamesPreservedButNoAlias() throws Exception {
        var in = Files.createDirectory(tmp.resolve("selected-root"));
        var wrapper = Files.createDirectory(in.resolve("Wrapper.mcpack"));
        Files.write(wrapper.resolve("A B.lang"), CONTENT);
        var expected = Map.of("Wrapper.mcpack/A B.lang", new Inspection.Payload(CONTENT));
        assertEquals(expected, view(in).files());
        Files.write(wrapper.resolve("a b.lang"), CONTENT);
        code("PATH-001", () -> view(in));
        for (String bad : List.of("aux .json", " L", "L.", "bad!", "a:b", "é", ".", "..")) {
            code("PATH-001", () -> InspectBudget.component(bad));
        }
    }
    @Test void regularAndDirectoryLinkAliasesNeverYieldAView() throws Exception {
        var in = Files.createDirectory(tmp.resolve("input"));
        var data = Files.write(in.resolve("note.txt"), CONTENT);
        var other = Files.createLink(in.resolve("also.txt"), data);
        code("PATH-001", () -> view(in));
        Files.delete(other);
        var link = Files.createSymbolicLink(in.resolve("local.txt"), Path.of("note.txt"));
        code("PATH-001", () -> view(in));
        Files.delete(link);
        var dirLink = Files.createSymbolicLink(tmp.resolve("alias"), Path.of("input"));
        code("PATH-001", () -> view(dirLink));
        assertArrayEquals(CONTENT, Files.readAllBytes(data));
    }
    @Test void initiallyAbsentOriginIsOperationalNotAnUnsafeMember() throws Exception {
        var previous = Files.createDirectory(tmp.resolve("previous"));
        Files.write(previous.resolve("keep"), CONTENT);
        var valid = Files.write(tmp.resolve("untouched.json"), CONTENT);
        var out = tmp.resolve("never");
        for (String path : List.of("absent", "missing-parent/selected")) {
            code("IO-001", () -> InspectSession.open(tmp.resolve(path), out));
            assertFalse(Files.exists(out));
        }
        code("OUTPUT-001", () -> InspectSession.open(tmp.resolve("absent"), previous));
        assertArrayEquals(CONTENT, Files.readAllBytes(previous.resolve("keep")));
        assertArrayEquals(CONTENT, Files.readAllBytes(valid));
    }
    @Test void changedOriginOrReplacementNeverPublishes() throws Exception {
        var in = Files.createDirectory(tmp.resolve("in"));
        var data = Files.write(in.resolve("data"), CONTENT);
        var dest = tmp.resolve("out");
        try (var s = InspectSession.open(in, dest)) {
            assertArrayEquals(CONTENT, s.snapshot(deadline()).files().get("data").data());
            Files.write(data, new byte[]{1, 2});
            code("PATH-001", () -> s.publish(CONTENT, CONTENT, CONTENT, deadline()));
        }
        assertFalse(Files.exists(dest));
        try (var s = InspectSession.open(in, dest)) {
            Files.move(in, tmp.resolve("old"));
            Files.createDirectory(in);
            code("PATH-001", () -> s.snapshot(deadline()));
        }
        assertFalse(Files.exists(dest));
        assertTrue(Files.exists(tmp.resolve("old/data")));
    }
    @Test void cancellationDeadlineOverlapAndOccupationAreFailClosed() throws Exception {
        var in = Files.createDirectory(tmp.resolve("in"));
        Files.write(in.resolve("data"), CONTENT);
        var dest = tmp.resolve("out");
        code("PATH-001", () -> InspectSession.open(in, in.resolve("nested")));
        try (var s = InspectSession.open(in, dest)) {
            code("LIMIT-001", () -> s.snapshot(System.nanoTime() - 1));
        }
        try (var s = InspectSession.open(in, dest)) {
            s.snapshot(deadline());
            Thread.currentThread().interrupt();
            try { assertThrows(InterruptedException.class, () -> s.publish(CONTENT, CONTENT, CONTENT, deadline())); }
            finally { Thread.interrupted(); }
        }
        assertFalse(Files.exists(dest));
        Files.createDirectory(dest);
        Files.write(dest.resolve("previous"), CONTENT);
        code("OUTPUT-001", () -> InspectSession.open(in, dest));
        assertArrayEquals(CONTENT, Files.readAllBytes(dest.resolve("previous")));
        try (var children = Files.list(tmp)) {
            assertFalse(children.anyMatch(p -> p.getFileName().toString().startsWith(".b2j-")));
        }
    }
    static byte[] zip(List<Map.Entry<String,byte[]>> files, boolean stored) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var out = new ZipOutputStream(bytes)) {
            for (var file : files) {
                var entry = new ZipEntry(file.getKey());
                entry.setTimeLocal(java.time.LocalDateTime.of(2020,1,1,0,0));
                if (stored) {
                    CRC32 crc = new CRC32(); crc.update(file.getValue());
                    entry.setMethod(ZipEntry.STORED);
                    entry.setSize(file.getValue().length);
                    entry.setCrc(crc.getValue());
                }
                out.putNextEntry(entry);
                out.write(file.getValue());
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
    static byte[] zipped(String name, byte[] content) throws Exception {
        return zip(List.of(Map.entry(name, content)), false);
    }
    private Inspection.View archive(String name, byte[] bytes) throws Exception {
        Path path = Files.write(tmp.resolve(name), bytes);
        try { return view(path); } finally { assertArrayEquals(bytes, Files.readAllBytes(path)); }
    }
    @Test void storedAndDeflatedAndImplicitThenExplicitDirectory() throws Exception {
        for (boolean stored : List.of(false, true)) {
            var zip = zip(List.of(Map.entry("dir/a", CONTENT), Map.entry("dir/", new byte[0])), stored);
            var v = archive("file.ZiP", zip);
            assertEquals(Inspection.Layout.ZIP, v.layout());
            assertEquals(Map.of("dir/a", new Inspection.Payload(CONTENT)), v.files());
        }
    }
    @Test void nestedOnlyWhereAllowedAndOpaqueMagicIsNotSniffed() throws Exception {
        byte[] inner = zipped("manifest.json", CONTENT);
        byte[] wrapped = zipped("sub/Blue.McPaCk", inner);
        assertEquals(Map.of("sub/Blue.McPaCk!/manifest.json", new Inspection.Payload(CONTENT)),
                archive("outer.MCADDON", wrapped).files());
        var in = Files.createDirectory(tmp.resolve("nested-directory"));
        Files.write(in.resolve("Blue.McPaCk"), inner);
        assertEquals(Map.of("Blue.McPaCk!/manifest.json", new Inspection.Payload(CONTENT)), view(in).files());
        code("ARCHIVE-001", () -> archive("nested.mcpack", wrapped));
        code("ARCHIVE-001", () -> archive("invalid.zip", zipped("inner.MCADDON", inner)));
        code("ARCHIVE-001", () -> archive("mixed.zip", zip(List.of(
                Map.entry("plain.txt", CONTENT), Map.entry("blue.mcpack", inner)), true)));
        code("PACK-001", () -> archive("empty-inner.zip", zipped("empty.mcpack", zip(List.of(), true))));
        assertArrayEquals(inner, archive("opaque.mcpack", zipped("opaque.dat", inner)).files().get("opaque.dat").data());
    }
    @Test void identityOfSelectedArchiveMustSurviveCaptureToPublication() throws Exception {
        var input = Files.write(tmp.resolve("input.mcpack"), zipped("manifest.json", CONTENT));
        var dest = tmp.resolve("result");
        try (var session = InspectSession.open(input, dest)) {
            session.snapshot(deadline());
            Files.move(input, tmp.resolve("retained.mcpack"));
            Files.write(input, zipped("manifest.json", new byte[]{42}));
            code("PATH-001", () -> session.publish(CONTENT, CONTENT, CONTENT, deadline()));
        }
        assertFalse(Files.exists(dest));
        var alias = Files.createLink(tmp.resolve("alias.mcpack"), input);
        code("PATH-001", () -> view(alias));
    }
    @Test void separateSpellingSizeAndCrcChecksFailWithoutExtraction() throws Exception {
        byte[] stored = zip(List.of(Map.entry("note", CONTENT)), true);
        byte[] differentLocalName = stored.clone();
        differentLocalName[30] = 'v'; // another ordinary name, not an escape or extraction target
        code("ARCHIVE-001", () -> archive("index.zip", differentLocalName));
        byte[] differentBytes = stored.clone();
        differentBytes[30 + "note".length()] ^= 1;
        code("ARCHIVE-001", () -> archive("crc.zip", differentBytes));
        byte[] differentLength = stored.clone();
        differentLength[22] ^= 1;
        code("ARCHIVE-001", () -> archive("len.zip", differentLength));
        byte[] signed = zipped("note", CONTENT);
        int next = -1;
        for (int i = 0; i < signed.length - 4; i++) {
            if (signed[i] == 0x50 && signed[i+1] == 0x4b && signed[i+2] == 7 && signed[i+3] == 8) next = i;
        }
        assertTrue(next > 0);
        signed[next + 4] ^= 1;
        code("ARCHIVE-001", () -> archive("descriptor.zip", signed));
        code("ARCHIVE-001", () -> archive("trunc.zip", Arrays.copyOf(stored, stored.length - 1)));
        assertFalse(Files.exists(tmp.resolve("note")));
    }
    @Test void nameCaseAndFileDirectoryCollisionsNeverCollapse() throws Exception {
        code("PATH-001", () -> archive("collide.zip", zip(List.of(
                Map.entry("Dir/x", CONTENT), Map.entry("dir/y", CONTENT)), false)));
        code("PATH-001", () -> archive("conflict.zip", zip(List.of(
                Map.entry("dir/x", CONTENT), Map.entry("dir", CONTENT)), false)));
    }
    @Test void declarativeBudgetsShareOneLedgerAtExactBoundaries() throws Exception {
        var b = new InspectBudget(deadline());
        var layer = b.new Layer("", true);
        for (int i = 0; i < 32; i++) layer.file(i + ".mcpack", 0);
        code("LIMIT-001", () -> layer.file("last.mcpack", 0));
        b = new InspectBudget(deadline());
        var files = b.new Layer("", true);
        for (int i = 0; i < 2048; i++) files.file("p" + i, 0);
        var nextFile = b.new Layer("pack.mcpack!/", false);
        code("LIMIT-001", () -> nextFile.file("one", 0));
        var dirBudget = new InspectBudget(deadline());
        var dirs = dirBudget.new Layer("", true);
        for (int i = 0; i < 2048; i++) dirs.dir("dir" + i);
        code("LIMIT-001", () -> dirBudget.new Layer("pack.mcpack!/", false).dir("next"));
        var bytes = new InspectBudget(deadline());
        bytes.physicalArchive(16L * Inspection.MIB);
        bytes.bytes(48L * Inspection.MIB);
        code("LIMIT-001", () -> bytes.bytes(1));
        var central = new InspectBudget(deadline());
        central.central(4L * Inspection.MIB);
        code("LIMIT-001", () -> central.central(1));
        var total = new InspectBudget(deadline()).new Layer("", false);
        for (int i = 0; i < 8; i++) total.file("file" + i, 4L * Inspection.MIB);
        code("LIMIT-001", () -> total.file("last", 1));
    }
}
