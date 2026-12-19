package org.bedrock2java.e01.host;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel;
import static org.bedrock2java.e01.host.InspectZipIndex.require;

/** Central and local metadata are preflighted in raw bytes, then independently read with
 * the pinned Commons implementation. Decompression only ever receives the validated byte interval. */
final class InspectArchive {
    private InspectArchive() {}
    static void read(byte[] data, InspectBudget budget, InspectBudget.Layer layer)
            throws IOException, InterruptedException {
        var index = new InspectZipIndex(data, budget, layer).inspect();
        budget.time();
        try (var channel = new SeekableInMemoryByteChannel(data);
             var zip = ZipFile.builder().setSeekableByteChannel(channel)
                     .setUseUnicodeExtraFields(false).setMaxNumberOfDisks(1).get()) {
            var records = zip.getEntries();
            for (var item : index) {
                budget.time();
                require(records.hasMoreElements());
                ZipArchiveEntry e = records.nextElement();
                require(zip.canReadEntryData(e) && !e.isUnixSymlink());
                require(e.getName().equals(item.name()) && e.isDirectory() == item.directory());
                require(Arrays.equals(e.getRawName(), item.name().getBytes(StandardCharsets.US_ASCII)));
                require(e.getCrc() == item.crc() && e.getSize() == item.size() &&
                        e.getCompressedSize() == item.compressed() && e.getMethod() == item.method());
                require(e.getExternalAttributes() == item.attributes() && e.getRawFlag() == item.flags() &&
                        e.getLocalHeaderOffset() == item.header() && e.getDataOffset() == item.data());
                byte[] expanded = decode(data, item, budget);
                if (!item.directory()) layer.receive(item.member(), expanded);
            }
            require(!records.hasMoreElements());
        } catch (HostFailure e) { throw e; }
        catch (IOException | IllegalArgumentException e) { throw InspectBudget.archive(); }
    }
    private static byte[] decode(byte[] source, InspectZipIndex.Item item, InspectBudget budget)
            throws HostFailure, InterruptedException {
        byte[] out = new byte[item.size()];
        CRC32 crc = new CRC32();
        if (item.method() == 0) {
            for (int p = 0; p < out.length; p += 16384) {
                budget.time();
                int n = Math.min(16384, out.length - p);
                System.arraycopy(source, item.data() + p, out, p, n);
                crc.update(out, p, n);
            }
        } else {
            try (Inflater decoder = new Inflater(true)) {
                decoder.setInput(source, item.data(), item.compressed());
                byte[] excess = new byte[1];
                int p = 0;
                while (!decoder.finished()) {
                    budget.time();
                    int n = p < out.length ? decoder.inflate(out, p, Math.min(16384, out.length - p))
                            : decoder.inflate(excess);
                    require(n <= out.length - p && (n > 0 || decoder.finished()));
                    crc.update(out, p, n);
                    p += n;
                }
                require(p == out.length && decoder.getBytesRead() == item.compressed());
            } catch (DataFormatException e) { throw InspectBudget.archive(); }
        }
        require(crc.getValue() == item.crc());
        return out;
    }
}
