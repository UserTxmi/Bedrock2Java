package org.bedrock2java.e01.bedrock.assets;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import org.bedrock2java.e01.bedrock.InputProblem;

/** Checks the frozen e01/v1 subset, without a plugin decoder, metadata lookup or filesystem cache. */
final class PngProfile {
    private static final byte[] SIGNATURE = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};
    private static final int MAX_FILE = 65_536;
    private static final int SIDE = 16;
    private static final int ROW = 1 + 4 * SIDE;
    private static final int IHDR = 0x49484452;
    private static final int IDAT = 0x49444154;
    private static final int IEND = 0x49454e44;

    private final String item;
    private final String path;

    private PngProfile(String item, String path) {
        this.item = item;
        this.path = path;
    }

    static void check(byte[] bytes, String item, String path) throws InputProblem {
        new PngProfile(item, path).checkChunks(bytes);
    }

    private void checkChunks(byte[] bytes) throws InputProblem {
        if (bytes.length > MAX_FILE) {
            throw error("LIMIT-001", "PNG exceeds the 64 KiB file budget.");
        }
        require(bytes.length >= 8 && Arrays.equals(bytes, 0, 8, SIGNATURE, 0, 8), "Invalid PNG signature.");
        var compressed = new ByteArrayOutputStream();
        boolean dataSeen = false;
        for (int pos = 8; pos < bytes.length;) {
            require(bytes.length - pos >= 12, "Incomplete PNG chunk.");
            int size = u32(bytes, pos);
            require(size >= 0 && size <= bytes.length - pos - 12, "PNG chunk length is outside the input.");
            int type = u32(bytes, pos + 4);
            checkName(bytes, pos + 4);
            int off = pos + 8;
            var crc = new CRC32();
            crc.update(bytes, pos + 4, size + 4);
            require((int) crc.getValue() == u32(bytes, off + size), "PNG chunk CRC does not match.");
            if (pos == 8) {
                require(type == IHDR && size == 13, "Expected a single 13-byte IHDR first.");
                checkHeader(bytes, off);
            } else if (type == IDAT) {
                dataSeen = true;
                compressed.write(bytes, off, size);
            } else if (type == IEND) {
                require(size == 0 && dataSeen && off + size + 4 == bytes.length,
                        "Invalid IEND, missing IDAT or trailing PNG bytes.");
                checkPixels(compressed.toByteArray());
                return;
            } else if (type == IHDR) {
                throw error("TEXTURE-002", "Repeated IHDR.");
            } else {
                throw error("UNSUPPORTED-001", "PNG chunk is not in the static e01/v1 profile.");
            }
            pos += size + 12;
        }
        throw error("TEXTURE-002", "PNG is missing its terminating IEND.");
    }

    private void checkHeader(byte[] bytes, int off) throws InputProblem {
        int width = u32(bytes, off);
        int height = u32(bytes, off + 4);
        int depth = bytes[off + 8] & 0xff;
        int color = bytes[off + 9] & 0xff;
        boolean validPair = switch (color) {
            case 0 -> depth == 1 || depth == 2 || depth == 4 || depth == 8 || depth == 16;
            case 2, 4, 6 -> depth == 8 || depth == 16;
            case 3 -> depth == 1 || depth == 2 || depth == 4 || depth == 8;
            default -> false;
        };
        int interlace = bytes[off + 12] & 0xff;
        require(width > 0 && height > 0 && validPair && bytes[off + 10] == 0
                && bytes[off + 11] == 0 && interlace <= 1, "Invalid IHDR dimensions or encoding.");
        if (width != SIDE || height != SIDE || depth != 8 || color != 6 || interlace != 0) {
            throw error("UNSUPPORTED-001", "Requires static 16 by 16 RGBA8 noninterlaced PNG.");
        }
    }

    private void checkName(byte[] b, int off) throws InputProblem {
        for (int i = 0; i < 4; i++) {
            int c = b[off + i] & 0xff;
            require(c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z', "Invalid PNG chunk name.");
        }
        require((b[off + 2] & 32) == 0, "Invalid PNG chunk reserved bit.");
    }

    private void checkPixels(byte[] compressed) throws InputProblem {
        // The extra byte detects oversize decoded content. Neither input nor declared sizes drive this allocation.
        byte[] rows = new byte[SIDE * ROW + 1];
        int written = 0;
        var inflater = new Inflater();
        try {
            inflater.setInput(compressed);
            while (!inflater.finished() && written < rows.length) {
                int count = inflater.inflate(rows, written, rows.length - written);
                require(count != 0 || inflater.finished(), "Incomplete or invalid PNG zlib stream.");
                written += count;
            }
            require(written == SIDE * ROW && inflater.finished() && inflater.getRemaining() == 0,
                    "Unexpected decoded size or trailing compressed data.");
        } catch (DataFormatException invalid) {
            throw error("TEXTURE-002", "Invalid PNG zlib encoding.");
        } finally {
            inflater.end();
        }
        for (int offset = 0; offset < SIDE * ROW; offset += ROW) {
            require((rows[offset] & 0xff) <= 4, "Invalid scanline filter.");
        }
    }

    private void require(boolean condition, String reason) throws InputProblem {
        if (!condition) throw error("TEXTURE-002", reason);
    }

    private InputProblem error(String code, String reason) {
        return new InputProblem(code, item, path, "", reason);
    }

    private static int u32(byte[] b, int off) {
        return (b[off] & 0xff) << 24 | (b[off + 1] & 0xff) << 16
                | (b[off + 2] & 0xff) << 8 | (b[off + 3] & 0xff);
    }
}
