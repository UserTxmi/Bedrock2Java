package org.bedrock2java.e01.host;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.zip.CRC32;

/** Bounds the complete directory, all counts, raw names, formats, payload ranges and extra-field
 * allocations BEFORE a ZIP library sees this array. All offsets refer to this single byte array. */
final class InspectZipIndex {
    record Item(String name, boolean directory, int method, int flags, long crc, int compressed,
                int size, long attributes, int header, int data, InspectBudget.Member member) {}
    private record Directory(int first, int end, int count) {}
    private final byte[] bytes;
    private final InspectBudget budget;
    private final InspectBudget.Layer layer;

    InspectZipIndex(byte[] bytes, InspectBudget budget, InspectBudget.Layer layer) {
        this.bytes = bytes;
        this.budget = budget;
        this.layer = layer;
    }
    static void require(boolean condition) throws HostFailure {
        if (!condition) throw InspectBudget.archive();
    }
    private int u16(int i) { return (bytes[i] & 255) | ((bytes[i + 1] & 255) << 8); }
    private long u32(int i) { return u16(i) | ((long) u16(i + 2) << 16); }
    private static int range(int start, long length, int limit) throws HostFailure {
        require(start >= 0 && length >= 0 && length <= (long) limit - start);
        return start + (int) length;
    }
    private Directory directory() throws HostFailure, InterruptedException {
        budget.time();
        int end = -1;
        for (int i = bytes.length - 22; i >= Math.max(0, bytes.length - 22 - 65535); i--) {
            if (u32(i) == 0x06054b50L && u16(i + 20) == bytes.length - i - 22) {
                require(end == -1);
                end = i;
            }
        }
        require(end >= 0 && u16(end + 4) == 0 && u16(end + 6) == 0);
        int count = u16(end + 10);
        require(u16(end + 8) == count && count != 0xffff);
        if (count > org.bedrock2java.inspect.Inspection.MAX_FILES + InspectBudget.MAX_DIRS) throw HostFailure.limit();
        long length = u32(end + 12), start = u32(end + 16);
        require(start + length == end && (long) count * 46 <= length);
        budget.central(length);
        return new Directory((int) start, end, count);
    }
    List<Item> inspect() throws HostFailure, InterruptedException {
        var dir = directory();
        var all = new ArrayList<Item>(dir.count);
        int p = dir.first;
        for (int i = 0; i < dir.count; i++) {
            budget.time();
            range(p, 46, dir.end);
            require(u32(p) == 0x02014b50L && u16(p + 34) == 0);
            int names = u16(p + 28), extra = u16(p + 30), comment = u16(p + 32);
            int next = range(p + 46, (long) names + extra + comment, dir.end);
            var item = entry(p, names, extra, dir.first);
            all.add(item);
            p = next;
        }
        require(p == dir.end);
        var sorted = new ArrayList<>(all);
        sorted.sort(Comparator.comparingInt(Item::header));
        require(sorted.isEmpty() ? dir.first == 0 : sorted.getFirst().header == 0);
        for (int i = 0; i < sorted.size(); i++) {
            int next = i + 1 < sorted.size() ? sorted.get(i + 1).header : dir.first;
            validateExtent(sorted.get(i), next);
        }
        return all;
    }
    private Item entry(int p, int names, int extra, int central) throws HostFailure {
        int flags = u16(p + 8), method = u16(p + 10);
        require(u16(p + 6) <= 20 && (method == 0 || method == 8));
        require((flags & ~(0x808 | (method == 8 ? 6 : 0))) == 0);
        if (names > org.bedrock2java.inspect.Inspection.MAX_PATH + 1) throw HostFailure.limit();
        if (names == 0) throw HostFailure.path();
        String name = new String(bytes, p + 46, names, StandardCharsets.US_ASCII);
        boolean directory = name.endsWith("/");
        long crc = u32(p + 16), compressed = u32(p + 20), size = u32(p + 24);
        long attributes = u32(p + 38);
        checkAttributes(attributes, directory);
        require(size != 0xffffffffL && compressed != 0xffffffffL && (method != 0 || size == compressed));
        require(!directory || size == 0);
        InspectBudget.Member member = null;
        if (directory) layer.dir(name.substring(0, name.length() - 1));
        else member = layer.file(name, size);
        extras(p + 46 + names, extra, p + 46, names, true);
        long header = u32(p + 42);
        require(header + 30 <= central);
        int h = (int) header;
        require(u32(h) == 0x04034b50L && u16(h + 4) == u16(p + 6));
        require(u16(h + 6) == flags && u16(h + 8) == method);
        require(u16(h + 26) == names);
        int localExtra = u16(h + 28);
        int data = range(h + 30, (long) names + localExtra, central);
        require(Arrays.equals(bytes, p + 46, p + 46 + names, bytes, h + 30, h + 30 + names));
        extras(h + 30 + names, localExtra, h + 30, names, false);
        boolean described = (flags & 8) != 0;
        sizes(u32(h + 14), crc, described);
        sizes(u32(h + 18), compressed, described);
        sizes(u32(h + 22), size, described);
        range(data, compressed, central);
        return new Item(name, directory, method, flags, crc, (int) compressed, (int) size,
                attributes, h, data, member);
    }
    private static void sizes(long local, long central, boolean descriptor) throws HostFailure {
        require(local == central || (descriptor && local == 0));
    }
    private static void checkAttributes(long attributes, boolean directory) throws HostFailure {
        int type = (int) (attributes >>> 16) & 0170000;
        // DOS reparse point, volume label, UNIX socket/device/link; never interpreted as regular data.
        if ((attributes & (0x400 | 0x08)) != 0 || (!directory && (attributes & 0x10) != 0) ||
                (type != 0 && type != (directory ? LinuxFs.DIR : LinuxFs.REG))) throw HostFailure.path();
    }
    private void validateExtent(Item item, int next) throws HostFailure {
        int end = range(item.data, item.compressed, next);
        int tail = next - end;
        if ((item.flags & 8) == 0) { require(tail == 0); return; }
        if (tail == 16) { require(u32(end) == 0x08074b50L); end += 4; }
        else require(tail == 12);
        require(u32(end) == item.crc && u32(end + 4) == item.compressed && u32(end + 8) == item.size);
    }
    /** Bounded profile of benign metadata. No ZIP64, UNIX link/ACL, AES or unrecognized interpretation.
     * Keep only commonplace timestamp, UID/GID, jar marker, and byte-identical Unicode path metadata. */
    private void extras(int start, int length, int name, int names, boolean central) throws HostFailure {
        int end = start + length, p = start;
        var seen = new HashSet<Integer>();
        while (p < end) {
            range(p, 4, end);
            int id = u16(p), n = u16(p + 2);
            p += 4;
            range(p, n, end);
            require(seen.add(id));
            switch (id) {
                case 0x5455 -> { // Extended timestamps; central form may carry only modification time.
                    require(n >= 1 && (bytes[p] & ~7) == 0);
                    int words = central ? bytes[p] & 1 : Integer.bitCount(bytes[p]);
                    require(n == 1 + 4 * words);
                }
                case 0x000a -> { // NTFS timestamp block, no reparse or supplementary records.
                    require(n == 32 && u32(p) == 0 && u16(p + 4) == 1 && u16(p + 6) == 24);
                }
                case 0x7875 -> { // Info-ZIP numeric UID/GID, not an entry type or name.
                    require(n >= 5 && n <= 19 && bytes[p] == 1);
                    int uid = bytes[p + 1] & 255;
                    require(uid >= 1 && uid <= 8 && uid + 3 < n);
                    int gid = bytes[p + 2 + uid] & 255;
                    require(gid >= 1 && gid <= 8 && uid + gid + 3 == n);
                }
                case 0x7075 -> { // Unicode path must be EXACTLY the validated raw ASCII spelling.
                    require(n == 5 + names && bytes[p] == 1);
                    CRC32 check = new CRC32(); check.update(bytes, name, names);
                    if (u32(p + 1) != check.getValue() ||
                            !Arrays.equals(bytes, name, name + names, bytes, p + 5, p + n))
                        throw HostFailure.path();
                }
                case 0xcafe -> require(n == 0);
                default -> throw InspectBudget.archive();
            }
            p += n;
        }
    }
}
