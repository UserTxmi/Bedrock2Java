package org.bedrock2java.e01.adapter;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** The trust anchor is installation policy, not a file accompanying a writable cache. */
final class VerifiedCache {
    static final String SEED_PROPERTY = "org.bedrock2java.e01.loomSeedSha256";
    static final String SEED = "e01-loom-seed.zip", DIST = "gradle-9.8.2-bin.zip";
    static final String ZIP_SHA = "21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607";
    static final String JDK_TREE = "baa3faa58dcc855367214e6feb339511eecd3e9608b81fc32871f4f448bbd862";
    static final String DIST_DIR = "wrapper/dists/gradle-9.8.2-bin/8wepis63pzuhrlfaiy04bagwu";
    private VerifiedCache() {}

    static void requirePresent(Path cache, String seedHash) throws IOException {
        if (seedHash == null || !seedHash.matches("[0-9a-f]{64}")
                || !regular(cache.resolve(SEED)) || !regular(cache.resolve(DIST))) throw BuildStop.cache();
    }
    static boolean regular(Path file) { return Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS); }
    static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    static String hex(byte[] b) { return HexFormat.of().formatHex(b); }

    /** Compare the whole official Linux x64 Temurin image, not just 'java -version'. */
    static Path jdk(Budget budget) throws IOException, InterruptedException {
        Path root = Path.of(System.getProperty("java.home")).toRealPath();
        var paths = new ArrayList<Path>();
        try (var walk = Files.walk(root, 16)) {
            var it = walk.iterator();
            while (it.hasNext()) {
                budget.check();
                if (paths.size() >= 4096) throw BuildStop.host();
                paths.add(it.next());
            }
        }
        paths.sort(Comparator.comparing(p -> root.relativize(p).toString()));
        var sum = digest();
        for (Path p : paths) {
            budget.check();
            var a = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (a.isDirectory()) {
                if (root.relativize(p).getNameCount() >= 16) throw BuildStop.host();
                continue;
            }
            String type, id;
            if (a.isSymbolicLink()) {
                if (!p.toRealPath().startsWith(root)) throw BuildStop.host();
                type = "L"; id = hex(digest().digest(Files.readSymbolicLink(p).toString().getBytes(StandardCharsets.UTF_8)));
            } else if (a.isRegularFile()) {
                type = "F"; var file = digest();
                try (var in = Files.newInputStream(p, LinkOption.NOFOLLOW_LINKS)) {
                    copy(in, OutputStream.nullOutputStream(), 300L << 20, file, budget);
                }
                id = hex(file.digest());
            } else throw BuildStop.host();
            sum.update((type + " " + id + " " + root.relativize(p) + "\n").getBytes(StandardCharsets.UTF_8));
        }
        if (!JDK_TREE.equals(hex(sum.digest()))) throw BuildStop.host();
        return root;
    }

    static void prepare(Path cache, Path scratch, Path gradleHome, String seedHash, Budget budget)
            throws IOException, InterruptedException {
        requirePresent(cache, seedHash);
        Path dist = gradleHome.resolve(DIST_DIR);
        Files.createDirectories(dist);
        verifiedCopy(cache.resolve(DIST), dist.resolve(DIST), ZIP_SHA, 256L << 20, budget);
        Path snapshot = scratch.resolve("verified-seed.zip");
        verifiedCopy(cache.resolve(SEED), snapshot, seedHash, 2L << 30, budget);
        unpackSeed(snapshot, gradleHome, budget);
    }

    static void verifiedCopy(Path from, Path to, String expected, long max, Budget budget)
            throws IOException, InterruptedException {
        if (!regular(from) || Files.size(from) > max) throw BuildStop.cache();
        if (!Integer.valueOf(1).equals(Files.getAttribute(from,"unix:nlink",LinkOption.NOFOLLOW_LINKS)))
            throw BuildStop.cache();
        var sum = digest();
        try (var in = Files.newInputStream(from, LinkOption.NOFOLLOW_LINKS);
             var out = Files.newOutputStream(to, StandardOpenOption.CREATE_NEW)) {
            copy(in, out, max, sum, budget);
        }
        if (!hex(sum.digest()).equals(expected)) throw BuildStop.cache();
    }

    static long copy(InputStream in, OutputStream out, long max, MessageDigest sum, Budget budget)
            throws IOException, InterruptedException {
        byte[] buf = new byte[65536];
        long total = 0;
        for (int n; (n = in.read(buf)) != -1;) {
            budget.check();
            if ((total += n) > max) throw BuildStop.limit();
            if (sum != null) sum.update(buf, 0, n);
            out.write(buf, 0, n);
        }
        return total;
    }

    static void unpackSeed(Path snapshot, Path home, Budget budget) throws IOException, InterruptedException {
        // Only an independently approved dependency cache, never a Gradle home or an init script.
        var seen = new HashSet<String>(); long bytes = 0; int files = 0;
        try (var in = new ZipInputStream(Files.newInputStream(snapshot, LinkOption.NOFOLLOW_LINKS))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null;) {
                budget.check();
                String name = e.getName();
                if (name.length() > 768 || seen.size() == 60_000 || !seen.add(name)
                        || !(name.startsWith("caches/modules-2/") || name.startsWith("caches/fabric-loom/")))
                    throw BuildStop.cache();
                String[] parts = name.split("/", -1);
                if (parts.length > 20) throw BuildStop.cache();
                for (int i = 0; i < parts.length; i++) {
                    if (e.isDirectory() && i == parts.length - 1 && parts[i].isEmpty()) continue;
                    if (!parts[i].matches("[a-zA-Z0-9@_+=.,-]{1,190}") || parts[i].equals(".") || parts[i].equals(".."))
                        throw BuildStop.cache();
                }
                Path p = home.resolve(name);
                if (e.isDirectory()) {
                    // Never close/drain a directory entry containing unbounded compressed data.
                    if (in.read() != -1) throw BuildStop.cache();
                    Files.createDirectories(p); continue;
                }
                Files.createDirectories(p.getParent());
                try (var out = Files.newOutputStream(p, StandardOpenOption.CREATE_NEW)) {
                    bytes += copy(in, out, Math.min(512L << 20, (4L << 30) - bytes), null, budget);
                    files++;
                }
            }
        }
        if (files == 0) throw BuildStop.cache();
    }
}
