package org.bedrock2java.e01.inspection;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Small ZIP32 subset for output of our own template. No extraction, recursion or class loading. */
final class BoundedArchive {
    static final int MAX_WIRE = 2 * 1024 * 1024;
    private static final int MAX_ENTRY = 128 * 1024;
    private static final int MAX_TOTAL = 512 * 1024;
    private static final int MAX_COUNT = 64;

    private record Member(int method, long crc, int compressed, int plain, int offset) {}

    static Map<String, byte[]> read(byte[] bytes, Set<String> files) throws IOException {
        if (bytes.length < 22 || bytes.length > MAX_WIRE) throw invalid();
        var headers = directory(bytes, files);
        var content = new HashMap<String, byte[]>();
        var seen = new HashSet<String>();
        try (var in = new ZipInputStream(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
            ZipEntry e;
            int total = 0;
            while ((e = in.getNextEntry()) != null) {
                Member h = headers.get(e.getName());
                if (h == null || !seen.add(e.getName()) || h.method != e.getMethod()) throw invalid();
                byte[] data = in.readNBytes(h.plain + 1);
                total += data.length;
                if (data.length != h.plain || total > MAX_TOTAL) throw invalid();
                var crc = new CRC32();
                crc.update(data);
                // ZipInputStream checks its local header or data descriptor; compare the central view as well.
                if (crc.getValue() != h.crc || e.getCompressedSize() != h.compressed) throw invalid();
                if (!e.isDirectory()) content.put(e.getName(), data);
            }
        }
        if (!seen.equals(headers.keySet())) throw invalid();
        return content;
    }

    private static Map<String, Member> directory(byte[] bytes, Set<String> files) throws IOException {
        var b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int end = bytes.length - 22;
        if (b.getInt(end) != 0x06054b50 || b.getInt(end + 4) != 0 || u16(b, end + 20) != 0) throw invalid();
        int n = u16(b, end + 10);
        if (n != u16(b, end + 8) || n < 1 || n > MAX_COUNT) throw invalid();
        long central = u32(b, end + 16);
        if (central >= end || central + u32(b, end + 12) != end) throw invalid();
        var allowed = new HashSet<>(files);
        for (String file : files) {
            for (int i = file.indexOf('/'); i >= 0; i = file.indexOf('/', i + 1)) allowed.add(file.substring(0, i + 1));
        }
        int cursor = (int) central;
        long expanded = 0;
        var out = new HashMap<String, Member>();
        var offsets = new HashSet<Integer>();
        for (int j = 0; j < n; j++) {
            if (cursor + 46 > end || b.getInt(cursor) != 0x02014b50) throw invalid();
            int flags = u16(b, cursor + 8);
            int method = u16(b, cursor + 10);
            long compressed = u32(b, cursor + 20), plain = u32(b, cursor + 24);
            int nameLen = u16(b, cursor + 28);
            int next = cursor + 46 + nameLen + u16(b, cursor + 30) + u16(b, cursor + 32);
            if (next > end || nameLen < 1 || nameLen > 250 || u16(b, cursor + 34) != 0) throw invalid();
            String name = new String(bytes, cursor + 46, nameLen, StandardCharsets.UTF_8);
            int type = (b.getInt(cursor + 38) >>> 16) & 0170000;
            if (!allowed.contains(name) || (type != 0 && type != (name.endsWith("/") ? 0040000 : 0100000))) throw invalid();
            if ((flags & ~0x080e) != 0 || (method != ZipEntry.DEFLATED && method != ZipEntry.STORED)) throw invalid();
            if (plain > MAX_ENTRY || compressed > MAX_WIRE || (name.endsWith("/") && plain != 0)) throw invalid();
            if ((expanded += plain) > MAX_TOTAL) throw invalid();
            long local = u32(b, cursor + 42);
            if (local + 30 > central || !offsets.add((int) local)) throw invalid();
            int k = (int) local;
            if (b.getInt(k) != 0x04034b50 || u16(b, k + 6) != flags || u16(b, k + 8) != method) throw invalid();
            if (u16(b, k + 26) != nameLen || k + 30L + nameLen + u16(b, k + 28) + compressed > central) throw invalid();
            if (!Arrays.equals(bytes, k + 30, k + 30 + nameLen, bytes, cursor + 46, cursor + 46 + nameLen)) throw invalid();
            var h = new Member(method, u32(b, cursor + 16), (int) compressed, (int) plain, k);
            if (out.putIfAbsent(name, h) != null) throw invalid();
            cursor = next;
        }
        if (cursor != end || !offsets.contains(0)) throw invalid();
        // Require the central directory to account for every byte before it. No hidden local records or prefixes.
        var ordered = out.values().stream().sorted(java.util.Comparator.comparingInt(Member::offset)).toList();
        for (int j = 0; j < ordered.size(); j++) {
            var h = ordered.get(j);
            int k = h.offset;
            int dataEnd = k + 30 + u16(b, k + 26) + u16(b, k + 28) + h.compressed;
            int boundary = j + 1 < ordered.size() ? ordered.get(j + 1).offset : (int) central;
            if ((u16(b, k + 6) & 8) == 0) {
                if (dataEnd != boundary) throw invalid();
            } else {
                int d = dataEnd;
                if (d + 16 == boundary && b.getInt(d) == 0x08074b50) d += 4;
                if (d + 12 != boundary || u32(b, d) != h.crc || u32(b, d + 4) != h.compressed
                        || u32(b, d + 8) != h.plain) throw invalid();
            }
        }
        return out;
    }

    private static int u16(ByteBuffer b, int off) { return Short.toUnsignedInt(b.getShort(off)); }
    private static long u32(ByteBuffer b, int off) { return Integer.toUnsignedLong(b.getInt(off)); }
    static IOException invalid() { return new IOException("JAR-001: production artifact did not match the section profile"); }
    private BoundedArchive() {}
}
