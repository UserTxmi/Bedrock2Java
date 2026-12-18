package dev.bedrock2java.emitter;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;

final class SafePaths {
    static Path absolute(String arg) throws IOException {
        Path p = Path.of(arg);
        for (var part : p) Payload.check(!part.toString().equals(".."), "parent path components not allowed");
        return p.toAbsolutePath().normalize();
    }

    static void checkNoLinks(Path path) throws IOException {
        for (Path p = path; p != null; p = p.getParent()) {
            Payload.check(!Files.isSymbolicLink(p), "symbolic link path not allowed");
        }
    }

    static void checkDestination(Path input, Path output) throws IOException {
        checkNoLinks(output);
        Payload.check(!output.startsWith(input) && !input.startsWith(output), "input/output overlap");
        Payload.check(output.getParent() != null && Files.isDirectory(output.getParent()),
            "output parent must exist");
        Payload.check(!Files.exists(output, LinkOption.NOFOLLOW_LINKS), "output already exists");
    }

    static void createPrivateDirectory(Path dir) throws IOException {
        if (dir.getFileSystem().supportedFileAttributeViews().contains("posix"))
            Files.createDirectory(dir, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        else Files.createDirectory(dir);
    }
    private SafePaths() {}
}
