package org.bedrock2java.fabric;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/** Bounded PNG wire-profile check, without a general-purpose image decoder or filesystem access. */
final class PngProfile {
    private static final long SIGNATURE = 0x89504e470d0a1a0aL;
    private static final int IHDR = 0x49484452, IDAT = 0x49444154, IEND = 0x49454e44;
    private static final byte[] HEADER = {0,0,0,16, 0,0,0,16, 8,6,0,0,0};
    private static final int STRIDE = 1 + 16 * 4;
    private static final int RAW_SIZE = STRIDE * 16;

    private PngProfile() {}

    static boolean accepts(byte[] bytes) {
        if (bytes.length < 8 || bytes.length > 65_536) return false;
        ByteBuffer in = ByteBuffer.wrap(bytes);
        if (in.getLong() != SIGNATURE) return false;
        var idat = new ByteArrayOutputStream();
        boolean hasHeader = false;
        while (in.remaining() >= 12) {
            int size = in.getInt();
            int type = in.getInt();
            int offset = in.position();
            if (size < 0 || size > in.remaining() - 4) return false;
            in.position(offset + size);
            var crc = new CRC32();
            crc.update(bytes, offset - 4, size + 4);
            if (in.getInt() != (int) crc.getValue()) return false;
            if (!hasHeader) {
                if (type != IHDR || !Arrays.equals(bytes, offset, offset + size, HEADER, 0, HEADER.length)) return false;
                hasHeader = true;
            } else if (type == IDAT) {
                idat.write(bytes, offset, size);
            } else if (type == IEND) {
                return size == 0 && !in.hasRemaining() && validScanlines(idat.toByteArray());
            } else {
                return false;
            }
        }
        return false;
    }

    private static boolean validScanlines(byte[] compressed) {
        var inflater = new Inflater(); // zlib stream including its Adler-32, not raw DEFLATE.
        byte[] data = new byte[RAW_SIZE + 1]; // one overflow byte without an unbounded destination.
        try {
            inflater.setInput(compressed);
            int n = 0;
            while (!inflater.finished() && n < data.length) {
                int produced = inflater.inflate(data, n, data.length - n);
                if (produced == 0 && !inflater.finished()) return false;
                n += produced;
            }
            if (!inflater.finished() || inflater.getRemaining() != 0 || n != RAW_SIZE) return false;
            for (int row = 0; row < 16; row++) if (Byte.toUnsignedInt(data[row * STRIDE]) > 4) return false;
            return true;
        } catch (DataFormatException ex) {
            return false;
        } finally {
            inflater.end();
        }
    }
}
