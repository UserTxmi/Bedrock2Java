package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import org.bedrock2java.e01.Ports.Workspace;

final class PrivatePaths {
    static final FileAttribute<Set<PosixFilePermission>> PRIVATE =
            PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------"));
    private PrivatePaths() {}

    static void validate(Workspace ws) throws IOException {
        if (ws == null || !privateDirectory(ws.root()) || !privateDirectory(ws.cache())
                || ws.root().startsWith(ws.cache()) || ws.cache().startsWith(ws.root())) throw path();
        try (var files = Files.list(ws.root())) {
            if (files.findAny().isPresent()) throw new BuildStop("OUTPUT-001", "Work root is occupied.",
                    "Supply a new private empty work root.");
        }
    }

    private static boolean privateDirectory(Path p) throws IOException {
        if (p == null || !p.isAbsolute() || !p.equals(p.normalize())
                || !Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS) || !p.toRealPath().equals(p)) return false;
        if (!p.getFileSystem().supportedFileAttributeViews().contains("posix")) throw BuildStop.host();
        var perms = Files.getPosixFilePermissions(p, LinkOption.NOFOLLOW_LINKS);
        if (!perms.equals(PosixFilePermissions.fromString("rwx------"))) return false;
        // Same OS identity as this JVM, not an input filename or user-set system property.
        if (!Files.getOwner(p, LinkOption.NOFOLLOW_LINKS).equals(Files.getOwner(Path.of("/proc/self")))) return false;
        int uid = (Integer) Files.getAttribute(Path.of("/proc/self"),"unix:uid");
        for (Path ancestor=p.getParent(); ancestor!=null; ancestor=ancestor.getParent()) {
            Map<String,Object> a = Files.readAttributes(ancestor,"unix:uid,mode",LinkOption.NOFOLLOW_LINKS);
            int owner=(Integer)a.get("uid"), mode=(Integer)a.get("mode");
            if (owner != 0 && owner != uid) return false;
            if ((mode & 0022) != 0 && (mode & 01000) == 0) return false;
        }
        return true;
    }

    static BuildStop path() {
        return new BuildStop("PATH-001", "Unsafe or overlapping private build directories.",
                "Provide distinct owner-only directories without symlinks.");
    }

    static void copyProject(Path from, Path to, Budget budget) throws IOException, InterruptedException {
        Files.createDirectory(to, PRIVATE);
        int files = 0, dirs = 0; long bytes = 0;
        try (var paths = Files.walk(from, 14)) {
            for (var it = paths.iterator(); it.hasNext();) {
                budget.check();
                Path p = it.next();
                if (p.equals(from)) continue;
                Path dst = to.resolve(from.relativize(p));
                var a = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (a.isDirectory() && ++dirs <= 80 && from.relativize(p).getNameCount() < 14) {
                    Files.createDirectory(dst, PRIVATE);
                } else if (a.isRegularFile() && ++files <= 100 && a.size() <= 4L << 20
                        && (bytes += a.size()) <= 16L << 20) {
                    try (var in = Files.newInputStream(p, LinkOption.NOFOLLOW_LINKS);
                         var out = Files.newOutputStream(dst, StandardOpenOption.CREATE_NEW)) {
                        if (VerifiedCache.copy(in, out, a.size(), null, budget) != a.size()) throw path();
                    }
                } else throw path();
            }
        }
    }

    static void removeOwnTemporary(Path root) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path p, BasicFileAttributes attrs) throws IOException {
                // Thaw only sealed directories in the caller-owned temporary tree for deletion (no link following).
                if (Files.getPosixFilePermissions(p,LinkOption.NOFOLLOW_LINKS)
                        .equals(PosixFilePermissions.fromString("r-x------")))
                    Files.setAttribute(p,"posix:permissions",PosixFilePermissions.fromString("rwx------"),LinkOption.NOFOLLOW_LINKS);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes ignored) throws IOException {
                Files.delete(file); return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path p, IOException e) throws IOException {
                if (e != null) throw e;
                Files.delete(p); return FileVisitResult.CONTINUE;
            }
        });
    }
}
