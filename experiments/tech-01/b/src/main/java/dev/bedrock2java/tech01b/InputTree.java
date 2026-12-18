package dev.bedrock2java.tech01b;

import java.io.IOException;
import java.nio.channels.Channels;
import java.nio.file.Files;
import java.nio.file.FileSystemException;
import java.nio.file.NoSuchFileException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** All input opens are relative to held directory handles; no archive, arbitrary file discovery or scripts. */
final class InputTree implements AutoCloseable {
    private static final Pattern PART = Pattern.compile("[A-Za-z0-9._-]{1,120}");
    private static final int MAX_ENTRIES = 256;
    private final SecureDirectoryStream<Path> root;

    InputTree(Path input) throws IOException {
        root = openAbsoluteDirectory(input);
    }

    static SecureDirectoryStream<Path> openAbsoluteDirectory(Path absolute) throws IOException {
        var start = Files.newDirectoryStream(absolute.getRoot());
        if (!(start instanceof SecureDirectoryStream<Path> current)) {
            start.close();
            throw new Failure("HOST-001", "", "Secure directory-relative operations are unavailable");
        }
        try {
            for (var part : absolute) {
                var next = current.newDirectoryStream(part, NOFOLLOW_LINKS);
                current.close();
                current = next;
            }
            return current;
        } catch (IOException | RuntimeException failure) {
            current.close();
            throw failure;
        }
    }

    private static void checkPart(String part) throws Failure {
        if (!PART.matcher(part).matches() || ".".equals(part) || "..".equals(part)) {
            throw new Failure("PATH-001", "", "Unsafe or oversized pack path component");
        }
    }

    private static BasicFileAttributes attributes(SecureDirectoryStream<Path> dir, Path name) throws IOException {
        return dir.getFileAttributeView(name, BasicFileAttributeView.class, NOFOLLOW_LINKS).readAttributes();
    }

    private static SecureDirectoryStream<Path> child(SecureDirectoryStream<Path> parent, String name)
            throws IOException {
        checkPart(name);
        return parent.newDirectoryStream(Path.of(name), NOFOLLOW_LINKS);
    }

    String itemFile() throws IOException {
        List<String> files = new ArrayList<>(1);
        try (var bp = child(root, "BP"); var items = child(bp, "items")) {
            visit(items, "BP/items/", 0, new int[]{0}, files);
        }
        if (files.size() != 1) throw new Failure("INPUT-002", "BP/items", "Expected exactly one item JSON");
        return files.get(0);
    }

    private static void visit(SecureDirectoryStream<Path> dir, String prefix, int depth, int[] count,
                              List<String> found) throws IOException {
        if (depth > 8) throw new Failure("LIMIT-001", "BP/items", "Item directory depth limit");
        for (Path entry : dir) {
            if (++count[0] > MAX_ENTRIES) throw new Failure("LIMIT-001", "BP/items", "Item entry count limit");
            String name = entry.getFileName().toString();
            checkPart(name);
            var attr = attributes(dir, Path.of(name));
            if (attr.isDirectory()) {
                try (var nested = child(dir, name)) { visit(nested, prefix + name + "/", depth + 1, count, found); }
            } else if (!attr.isRegularFile()) {
                throw new Failure("PATH-001", "BP/items", "Link or nonregular item input");
            } else if (name.endsWith(".json")) {
                found.add(prefix + name);
                if (found.size() > 1) throw new Failure("INPUT-002", "BP/items", "More than one item JSON");
            }
        }
    }

    byte[] read(String relative, int limit) throws IOException {
        String[] parts = relative.split("/", -1);
        if (parts.length > 32 || relative.length() > 512) {
            throw new Failure("LIMIT-001", "", "Pack path exceeds limit");
        }
        try {
            return readAt(root, parts, 0, limit);
        } catch (Failure e) {
            throw new Failure(e.code, relative, e.getMessage());
        } catch (NoSuchFileException absent) {
            throw absent;
        } catch (FileSystemException unsafe) {
            throw new Failure("PATH-001", relative, "Cannot safely open this pack member");
        }
    }

    private static byte[] readAt(SecureDirectoryStream<Path> dir, String[] parts, int index, int limit)
            throws IOException {
        String part = parts[index];
        checkPart(part);
        if (index + 1 < parts.length) {
            try (var next = child(dir, part)) {
                return readAt(next, parts, index + 1, limit);
            }
        }
        Path name = Path.of(part);
        var attrs = attributes(dir, name);
        if (!attrs.isRegularFile()) throw new Failure("PATH-001", "", "Pack member is not a regular file");
        if (attrs.size() > limit) throw new Failure("LIMIT-001", "", "Pack member exceeds byte limit");
        var options = Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
        try (var channel = dir.newByteChannel(name, options); var input = Channels.newInputStream(channel)) {
            byte[] bytes = input.readNBytes(limit + 1);
            if (bytes.length > limit || bytes.length != attrs.size()) {
                throw new Failure("LIMIT-001", "", "Oversized or changing pack member");
            }
            return bytes;
        }
    }

    @Override public void close() throws IOException { root.close(); }
}
