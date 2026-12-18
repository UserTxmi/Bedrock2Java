package dev.bedrock2java.tech01b;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/** Verify structure, CRCs and bounds before using the JDK PNG reader; the original bytes are always emitted. */
final class PngCheck {
    static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_EDGE = 256;
    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

    private PngCheck() {}

    private static void valid(boolean ok, String file) throws Failure {
        if (!ok) throw new Failure("TEXTURE-002", file, "Unsupported or invalid bounded static PNG");
    }

    /** Check exactly the expected scanline lengths, legal filter values and a single complete zlib stream. */
    private static void scanlines(byte[] compressed, int width, int height, byte[] raw, String file) throws Failure {
        int depth = Byte.toUnsignedInt(raw[24]), color = Byte.toUnsignedInt(raw[25]);
        int channels = switch (color) { case 0, 3 -> 1; case 2 -> 3; case 4 -> 2; case 6 -> 4; default -> 0; };
        boolean depthOk = switch (color) {
            case 0 -> Set.of(1, 2, 4, 8, 16).contains(depth);
            case 3 -> Set.of(1, 2, 4, 8).contains(depth);
            case 2, 4, 6 -> depth == 8 || depth == 16;
            default -> false;
        };
        valid(depthOk && raw[26] == 0 && raw[27] == 0 && (raw[28] == 0 || raw[28] == 1), file);
        int[][] passes = raw[28] == 0 ? new int[][]{{0,0,1,1}} : new int[][]{
                {0,0,8,8},{4,0,8,8},{0,4,4,8},{2,0,4,4},{0,2,2,4},{1,0,2,2},{0,1,1,2}};
        var inflater = new Inflater();
        try {
            inflater.setInput(compressed);
            for (int[] p : passes) {
                if (width <= p[0] || height <= p[1]) continue;
                int columns = (width - p[0] + p[2] - 1) / p[2];
                int rows = (height - p[1] + p[3] - 1) / p[3];
                byte[] line = new byte[1 + (columns * channels * depth + 7) / 8];
                for (int y = 0; y < rows; y++) {
                    for (int n = 0; n < line.length;) {
                        int step = inflater.inflate(line, n, line.length - n);
                        valid(step > 0, file);
                        n += step;
                    }
                    valid(Byte.toUnsignedInt(line[0]) <= 4, file);
                }
            }
            valid(inflater.inflate(new byte[1]) == 0 && inflater.finished() && inflater.getRemaining() == 0, file);
        } catch (DataFormatException invalid) {
            throw new Failure("TEXTURE-002", file, "Invalid PNG compressed pixels");
        } finally {
            inflater.end();
        }
    }

    static void check(byte[] raw, String file) throws IOException {
        valid(raw.length <= MAX_BYTES && raw.length >= 33 && Arrays.equals(raw, 0, 8, SIGNATURE, 0, 8), file);
        var buf = ByteBuffer.wrap(raw);
        int width = buf.getInt(16), height = buf.getInt(20);
        valid(width > 0 && width <= MAX_EDGE && height > 0 && height <= MAX_EDGE, file);
        int pos = 8, chunks = 0;
        boolean sawData = false, sawEnd = false;
        var metadata = new PngMetadata(raw);
        var compressed = new ByteArrayOutputStream();
        while (pos + 12 <= raw.length) {
            valid(++chunks <= 256, file);
            int n = buf.getInt(pos);
            valid(n >= 0 && n <= raw.length - pos - 12, file);
            String type = new String(raw, pos + 4, 4, StandardCharsets.US_ASCII);
            var crc = new CRC32();
            crc.update(raw, pos + 4, 4 + n);
            valid(crc.getValue() == Integer.toUnsignedLong(buf.getInt(pos + 8 + n)), file);
            if (pos == 8) {
                valid(type.equals("IHDR") && n == 13, file);
            } else if (type.equals("IDAT")) {
                valid(metadata.canStartPixels(), file);
                sawData = true;
                compressed.write(raw, pos + 8, n);
            } else if (type.equals("IEND")) {
                valid(sawData && n == 0 && pos + 12 == raw.length, file);
                sawEnd = true;
            } else {
                // Do not hand compressed text/profiles or animations to a decoder in this experiment.
                valid(!sawData && metadata.accept(type, buf, pos + 8, n), file);
            }
            pos += n + 12;
        }
        valid(pos == raw.length && sawEnd, file);
        scanlines(compressed.toByteArray(), width, height, raw, file);
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(raw))) {
            var readers = ImageIO.getImageReadersByFormatName("png");
            if (!readers.hasNext()) throw new Failure("HOST-002", "", "No JDK PNG reader");
            var reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                var image = reader.read(0);
                valid(image.getWidth() == width && image.getHeight() == height, file);
            } catch (IOException | IllegalArgumentException bad) {
                throw new Failure("TEXTURE-002", file, "PNG pixel decode failed");
            } finally {
                reader.dispose();
            }
        }
    }
}
