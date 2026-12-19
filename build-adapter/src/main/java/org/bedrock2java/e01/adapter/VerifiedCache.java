package org.bedrock2java.e01.adapter;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.*;
import java.util.*;

/** The trust anchor is installation policy, not a file accompanying a writable cache. */
final class VerifiedCache {
    static final String DIST = "gradle-9.8.2-bin.zip";
    static final String ZIP_SHA = "21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607";
    static final String JDK_TREE = "baa3faa58dcc855367214e6feb339511eecd3e9608b81fc32871f4f448bbd862";
    static final String DIST_DIR = "wrapper/dists/gradle-9.8.2-bin/8wepis63pzuhrlfaiy04bagwu";
    private VerifiedCache() {}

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

}
