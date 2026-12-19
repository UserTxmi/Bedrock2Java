package org.bedrock2java.e01.bedrock.assets;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

/** Small independently generated e01/v1 samples, never present on the production classpath. */
final class AssetInputs {
    private AssetInputs() {}
    static final byte[] SIGNATURE = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};
    static final byte[] END = chunk("IEND", new byte[0]);

    static byte[] concat(byte[]... pieces) {
        var stream = new ByteArrayOutputStream();
        for (byte[] piece : pieces) stream.writeBytes(piece);
        return stream.toByteArray();
    }

    static byte[] chunk(String type, byte[] bytes) {
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        var crc = new CRC32();
        crc.update(name);
        crc.update(bytes);
        return ByteBuffer.allocate(12 + bytes.length).putInt(bytes.length).put(name).put(bytes)
                .putInt((int) crc.getValue()).array();
    }

    static byte[] header(int w, int h, int color) {
        return chunk("IHDR", ByteBuffer.allocate(13).putInt(w).putInt(h).put((byte) 8)
                .put((byte) color).put(new byte[3]).array());
    }

    static byte[] zlib(byte[] scanlines) {
        Deflater d = new Deflater();
        var out = new ByteArrayOutputStream();
        try {
            d.setInput(scanlines);
            d.finish();
            byte[] buf = new byte[128];
            while (!d.finished()) out.write(buf, 0, d.deflate(buf));
            return out.toByteArray();
        } finally {
            d.end();
        }
    }

    static byte[] scanlines(int w, int h, int channels) {
        int stride = w * channels + 1;
        byte[] rows = new byte[stride * h];
        for (int y = 0; y < h; y++) {
            rows[y * stride] = (byte) (y % 5);
            for (int x = 1; x < stride; x++) rows[y * stride + x] = (byte) (x * y + 7);
        }
        return rows;
    }

    static byte[] image(byte[] compressed) {
        return concat(SIGNATURE, header(16, 16, 6), chunk("IDAT",compressed), END);
    }

    static byte[] goodSplit() {
        byte[] z = zlib(scanlines(16, 16, 4));
        int split = z.length / 2;
        return concat(SIGNATURE, header(16, 16, 6), chunk("IDAT", Arrays.copyOf(z, split)),
                chunk("IDAT", new byte[0]), chunk("IDAT", Arrays.copyOfRange(z, split, z.length)), END);
    }
}
