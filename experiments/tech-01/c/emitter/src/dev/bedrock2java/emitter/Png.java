package dev.bedrock2java.emitter;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Inspect bounded PNG framing and actual pixels; preserve rather than re-encode the source bytes. */
final class Png {
    static void validate(byte[] bytes) throws IOException {
        Payload.check(bytes.length >= 45 && ByteBuffer.wrap(bytes).getLong() == 0x89504e470d0a1a0aL,
            "not a PNG");
        ByteBuffer b = ByteBuffer.wrap(bytes);
        b.position(8);
        boolean ended = false;
        int chunks = 0;
        while (b.remaining() >= 12 && !ended) {
            int length = b.getInt(), type = b.getInt();
            Payload.check(++chunks <= 1024 && length >= 0 && length <= b.remaining() - 4, "invalid PNG chunk");
            if (chunks == 1) {
                Payload.check(type == 0x49484452 && length == 13, "invalid PNG header");
                int w = b.getInt(b.position()), h = b.getInt(b.position() + 4);
                Payload.check(w >= 1 && w <= 256 && h >= 1 && h <= 256, "invalid PNG dimensions");
            }
            var crc = new CRC32();
            crc.update(bytes, b.position() - 4, length + 4);
            b.position(b.position() + length);
            Payload.check((int) crc.getValue() == b.getInt(), "invalid PNG CRC");
            if (type == 0x49454e44) {
                Payload.check(length == 0 && b.remaining() == 0, "invalid PNG end");
                ended = true;
            }
        }
        Payload.check(ended, "incomplete PNG");
        var reader = ImageIO.getImageReadersByFormatName("png").next();
        try (var in = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            reader.setInput(in, true, true);
            Payload.check(reader.read(0) != null, "unreadable PNG pixels");
        } finally { reader.dispose(); }
    }
    private Png() {}
}
