package org.bedrock2java.e01.host;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.List;
import org.apache.commons.compress.archivers.zip.Zip64Mode;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.bedrock2java.inspect.Inspection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class InspectZipPolicyTest {
    private static void read(byte[] bytes) throws Exception {
        var budget = new InspectBudget(InspectInputTest.deadline());
        budget.physicalArchive(bytes.length);
        InspectArchive.read(bytes, budget, budget.new Layer("", true));
    }
    /** Pure in-memory metadata tests with an empty inert member. There is no target or extraction path. */
    private static byte[] unixMetadata(int mode) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipArchiveOutputStream(bytes)) {
            zip.setUseZip64(Zip64Mode.Never);
            var member = new ZipArchiveEntry("data");
            member.setUnixMode(mode);
            zip.putArchiveEntry(member);
            zip.closeArchiveEntry();
        }
        return bytes.toByteArray();
    }
    @Test void metadataOnlyRegularAcceptedButNonRegularModesRefused() throws Exception {
        read(unixMetadata(0100644));
        for (int type : List.of(0120000, 0010000, 0140000, 0020000)) {
            byte[] inert = unixMetadata(type | 0644);
            InspectInputTest.code("PATH-001", () -> read(inert));
        }
    }
    @Test void centralEndAndLocalFormatMustMatchOneOrdinaryMember() throws Exception {
        var correct = InspectInputTest.zipped("note", new byte[]{1,2});
        read(correct);
        // Isolated changes to an ordinary member must fail; no second filesystem path is involved.
        var extraDisk = correct.clone();
        extraDisk[extraDisk.length - 18] = 1; // EOCD disk number
        InspectInputTest.code("ARCHIVE-001", () -> read(extraDisk));
        var inconsistentFlags = correct.clone(); inconsistentFlags[6] ^= 8;
        InspectInputTest.code("ARCHIVE-001", () -> read(inconsistentFlags));
        var method = correct.clone(); method[8] = 99;
        InspectInputTest.code("ARCHIVE-001", () -> read(method));
        var trailing = Arrays.copyOf(correct, correct.length + 1);
        InspectInputTest.code("ARCHIVE-001", () -> read(trailing));
    }
    @Test void expandedMemberAndDirectoryCountInOneOuterAndInnerLayer() throws Exception {
        var budget = new InspectBudget(InspectInputTest.deadline());
        var outer = budget.new Layer("", true);
        var last = outer.file("blue.mcpack", 0);
        for (int i = 0; i < Inspection.MAX_FILES - 1; i++)
            budget.new Layer("blue.mcpack!/", false).file("counter" + i, 0);
        // The container itself consumes one of the 2048 member slots.
        var inner = budget.new Layer(last.virtual() + "!/", false);
        InspectInputTest.code("LIMIT-001", () -> inner.file("last", 0));
        var counter = new InspectBudget(InspectInputTest.deadline());
        var dirs = counter.new Layer("", false);
        dirs.file("one/two/data", 0);
        dirs.dir("one"); dirs.dir("one/two"); // Explicit records do not consume a second directory slot.
        for (int i = 0; i < InspectBudget.MAX_DIRS - 2; i++) dirs.dir("n" + i);
        InspectInputTest.code("LIMIT-001", () -> dirs.dir("last"));
    }
    @Test @EnabledOnOs(OS.LINUX)
    void physicalArchiveLimitPrecedesAllocationOrMetadataRead(@TempDir Path root) throws Exception {
        var in = root.resolve("ordinary.zip");
        try (var f = Files.newByteChannel(in, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            f.position(InspectBudget.MAX_ARCHIVE).write(ByteBuffer.wrap(new byte[]{0}));
        }
        assertEquals(InspectBudget.MAX_ARCHIVE + 1L, Files.size(in));
        var out = root.resolve("never");
        try (var s = InspectSession.open(in, out)) {
            InspectInputTest.code("LIMIT-001", () -> s.snapshot(InspectInputTest.deadline()));
        }
        assertFalse(Files.exists(out));
    }
}
