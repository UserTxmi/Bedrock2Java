package org.bedrock2java.fabric;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/** Synthetic bounded wire-format cases; no external images or game dependencies. */
final class PngSamples {
    private static final byte[] HEAD = {0,0,0,16, 0,0,0,16, 8,6,0,0,0};
    private PngSamples() {}

    static List<byte[]> invalid(byte[] good) throws IOException {
        var cases = new ArrayList<byte[]>();
        cases.add(new byte[65_537]);
        cases.add(Arrays.copyOf(good, 10));
        cases.add(Arrays.copyOf(good, good.length + 1));
        byte[] crc = good.clone(); crc[crc.length - 1] ^= 1; cases.add(crc);
        byte[] stream = compressed(new byte[1040]);
        for (int field : List.of(3, 7, 8, 9, 10, 11, 12)) {
            byte[] header = HEAD.clone(); header[field] ^= 1;
            cases.add(png(header, stream, false));
        }
        cases.add(png(HEAD, Arrays.copyOf(stream, stream.length + 1), false));
        cases.add(png(HEAD, Arrays.copyOf(stream, stream.length - 1), false));
        cases.add(png(HEAD, compressed(new byte[1039]), false));
        cases.add(png(HEAD, compressed(new byte[1041]), false));
        byte[] filters = new byte[1040]; filters[65] = 5;
        cases.add(png(HEAD, compressed(filters), false));
        cases.add(png(HEAD, stream, true));
        return cases;
    }

    private static byte[] compressed(byte[] raw) throws IOException {
        var out = new ByteArrayOutputStream();
        try (var zlib = new DeflaterOutputStream(out)) { zlib.write(raw); }
        return out.toByteArray();
    }

    private static byte[] png(byte[] header, byte[] data, boolean extra) throws IOException {
        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        out.writeLong(0x89504e470d0a1a0aL);
        chunk(out, "IHDR", header);
        if (extra) chunk(out, "tEXt", new byte[0]);
        chunk(out, "IDAT", data);
        chunk(out, "IEND", new byte[0]);
        return bytes.toByteArray();
    }

    private static void chunk(DataOutputStream out, String name, byte[] data) throws IOException {
        byte[] tag = name.getBytes(StandardCharsets.US_ASCII);
        var crc = new CRC32(); crc.update(tag); crc.update(data);
        out.writeInt(data.length); out.write(tag); out.write(data); out.writeInt((int)crc.getValue());
    }
}
