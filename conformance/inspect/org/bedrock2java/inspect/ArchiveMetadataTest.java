package org.bedrock2java.inspect;

import static org.bedrock2java.inspect.Samples.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Collections;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel;
import org.junit.jupiter.api.Test;

/** P01 library capability probe, not production archive validation. */
class ArchiveMetadataTest {
    @Test void exposesDuplicateNamesAndUnixLinksWithoutExtraction() throws Exception {
        var buffer = new ByteArrayOutputStream();
        try (var out = new ZipArchiveOutputStream(buffer)) {
            for (int mode : List.of(0100644, 0120777)) {
                var item = new ZipArchiveEntry(B);
                item.setUnixMode(mode);
                out.putArchiveEntry(item);
                out.write(BLUE_BYTES.data());
                out.closeArchiveEntry();
            }
        }
        try (var zip = ZipFile.builder().setSeekableByteChannel(
                new SeekableInMemoryByteChannel(buffer.toByteArray())).get()) {
            var items = Collections.list(zip.getEntries());
            assertEquals(2, items.size());
            assertEquals(B, items.getFirst().getName());
            assertEquals(B, items.getLast().getName());
            assertFalse(items.getFirst().isUnixSymlink());
            assertTrue(items.getLast().isUnixSymlink());
            try (var input = zip.getInputStream(items.getFirst())) {
                assertArrayEquals(BLUE_BYTES.data(), input.readNBytes(BLUE_BYTES.size() + 1));
            }
        }
    }
}
