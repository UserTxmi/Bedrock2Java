package org.bedrock2java.e01.inspection;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Caller owns the staging root. Refuse unsupported filesystem semantics instead of following paths by fallback. */
final class CleanInventory {
    private static final LinkOption NOFOLLOW = LinkOption.NOFOLLOW_LINKS;
    private static final Set<OpenOption> READ_ONLY = Set.of(NOFOLLOW, StandardOpenOption.READ);
    private static final int FILE_LIMIT = 4 * 1024 * 1024;
    private final Map<String, String> hashes = new TreeMap<>();
    private final Set<Object> identities = new HashSet<>();
    private int directories;
    private long bytes;

    static Map<String, String> snapshot(Path dir) throws IOException {
        Path root = dir.toAbsolutePath().normalize();
        if (!root.equals(dir) || !root.equals(root.toRealPath())) throw BoundedArchive.invalid();
        var initial = Files.readAttributes(root, BasicFileAttributes.class, NOFOLLOW);
        if (!initial.isDirectory()) throw BoundedArchive.invalid();
        var inventory = new CleanInventory();
        try (var stream = Files.newDirectoryStream(root)) {
            if (!(stream instanceof SecureDirectoryStream<Path> secured)) throw BoundedArchive.invalid();
            var handle = secured.getFileAttributeView(BasicFileAttributeView.class).readAttributes();
            if (!same(initial, handle)) throw BoundedArchive.invalid();
            inventory.visit(secured, root, "", 0);
            if (!same(initial, Files.readAttributes(root, BasicFileAttributes.class, NOFOLLOW))) throw BoundedArchive.invalid();
        }
        return Collections.unmodifiableMap(inventory.hashes);
    }

    private void visit(SecureDirectoryStream<Path> parent, Path root, String prefix, int depth) throws IOException {
        if (++directories > 64 || depth > 16) throw BoundedArchive.invalid();
        int children = 0;
        for (Path entry : parent) {
            Path relative = entry.getFileName();
            String name = relative.toString();
            if (!name.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]{0,119}") || name.endsWith(".")) throw BoundedArchive.invalid();
            String path = prefix + name;
            var attrs = parent.getFileAttributeView(relative, BasicFileAttributeView.class, NOFOLLOW).readAttributes();
            if (attrs.fileKey() == null || !identities.add(attrs.fileKey())) throw BoundedArchive.invalid();
            if (attrs.isDirectory()) {
                try (var child = parent.newDirectoryStream(relative, NOFOLLOW)) {
                    if (!same(attrs, child.getFileAttributeView(BasicFileAttributeView.class).readAttributes())) {
                        throw BoundedArchive.invalid();
                    }
                    visit(child, root, path + "/", depth + 1);
                }
            } else {
                if (!attrs.isRegularFile() || hashes.size() >= 64 || attrs.size() > FILE_LIMIT) throw BoundedArchive.invalid();
                // POSIX deployments must not treat a hardlink to content outside the private workspace as regular output.
                if (!Integer.valueOf(1).equals(Files.getAttribute(root.resolve(path), "unix:nlink", NOFOLLOW))) {
                    throw BoundedArchive.invalid();
                }
                hashes.put(path, digest(parent, relative, attrs.size()));
            }
            if (!same(attrs, parent.getFileAttributeView(relative, BasicFileAttributeView.class, NOFOLLOW).readAttributes())) {
                throw BoundedArchive.invalid();
            }
            children++;
        }
        if (depth > 0 && children == 0) throw BoundedArchive.invalid();
    }

    private String digest(SecureDirectoryStream<Path> parent, Path relative, long expected) throws IOException {
        var hash = sha();
        var buffer = ByteBuffer.allocate(8192);
        long fileBytes = 0;
        try (var channel = parent.newByteChannel(relative, READ_ONLY)) {
            int n;
            while ((n = channel.read(buffer)) != -1) {
                fileBytes += n; bytes += n;
                if (fileBytes > expected || fileBytes > FILE_LIMIT || bytes > 16L * 1024 * 1024) throw BoundedArchive.invalid();
                buffer.flip();
                hash.update(buffer);
                buffer.clear();
            }
        }
        if (fileBytes != expected) throw BoundedArchive.invalid();
        return HexFormat.of().formatHex(hash.digest());
    }

    private static boolean same(BasicFileAttributes a, BasicFileAttributes b) {
        return a.fileKey() != null && a.fileKey().equals(b.fileKey()) && a.isDirectory() == b.isDirectory()
                && a.size() == b.size() && a.lastModifiedTime().equals(b.lastModifiedTime());
    }

    static MessageDigest sha() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
