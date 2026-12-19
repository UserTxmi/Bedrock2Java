package org.bedrock2java.e01.adapter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.UserPrincipal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Host OS package files, not dependencies selected by a conversion plan. No ldd or shell. */
final class LinuxLibraries {
    static final List<String> REQUIRED = List.of("ld-linux-x86-64.so.2", "libc.so.6", "libm.so.6",
            "libdl.so.2", "libpthread.so.0", "librt.so.1", "libz.so.1", "libgcc_s.so.1", "libstdc++.so.6");
    private static final List<String> DIRS = List.of("usr/lib/x86_64-linux-gnu", "lib/x86_64-linux-gnu",
            "usr/lib64", "lib64", "usr/lib", "lib");
    private LinuxLibraries() {}

    /** The public provider never takes a root, library list or command line from its caller. */
    static List<String> bindings() throws IOException {
        return bindings(Path.of("/"), System.getProperty("os.name"), System.getProperty("os.arch"));
    }

    static List<String> bindings(Path root, String os, String arch) throws IOException {
        if (!"Linux".equals(os) || !Set.of("amd64", "x86_64").contains(arch)) throw BuildStop.host();
        var dirs = DIRS.stream().map(root.toAbsolutePath().normalize()::resolve).toList();
        if (!Files.isDirectory(root.resolve("usr"), LinkOption.NOFOLLOW_LINKS)) throw BuildStop.host();
        var owner = Files.getOwner(root.resolve("usr"), LinkOption.NOFOLLOW_LINKS);
        var args = new ArrayList<String>();
        for (String name : REQUIRED) {
            Path src = find(root, owner, dirs, name);
            args.addAll(List.of("--ro-bind", src.toString(), "/usr/lib/" + name));
        }
        return List.copyOf(args);
    }

    private static Path find(Path root, UserPrincipal owner, List<Path> dirs, String name) throws IOException {
        for (Path dir : dirs) {
            Path entry = dir.resolve(name);
            if (!Files.exists(entry, LinkOption.NOFOLLOW_LINKS)) continue;
            Path physical;
            try { physical = entry.toRealPath(); }
            catch (IOException e) { throw BuildStop.host(); }
            // Resolve SONAME symlinks only into one of the fixed system locations; never mount a whole directory.
            if (!dirs.contains(dir.toRealPath()) || !dirs.contains(physical.getParent()) || !Files.isRegularFile(physical, LinkOption.NOFOLLOW_LINKS)
                    || !Files.isReadable(physical)) throw BuildStop.host();
            trustedChain(root, dir.toRealPath(), owner);
            trustedChain(root, physical, owner);
            if (!x64SharedObject(physical)) throw BuildStop.host();
            return physical;
        }
        throw BuildStop.host();
    }

    static void requireSystemProgram(Path file) throws IOException {
        Path root = Path.of("/");
        Path physical = file.toRealPath();
        if (!physical.getParent().equals(Path.of("/usr/bin")) || !Files.isRegularFile(physical)
                || !Files.isExecutable(physical)) throw BuildStop.host();
        trustedChain(root, physical, Files.getOwner(Path.of("/usr"), LinkOption.NOFOLLOW_LINKS));
        int mode = (int) Files.getAttribute(physical, "unix:mode", LinkOption.NOFOLLOW_LINKS);
        if ((mode & 06000) != 0) throw BuildStop.host(); // No privileged/setuid fallback.
    }

    private static void trustedChain(Path root, Path path, UserPrincipal owner) throws IOException {
        if (!path.startsWith(root) || path.equals(root)) throw BuildStop.host();
        for (Path p = path; !p.equals(root); p = p.getParent()) {
            int mode = (int) Files.getAttribute(p, "unix:mode", LinkOption.NOFOLLOW_LINKS);
            if (!safeMode(mode) || !Files.getOwner(p, LinkOption.NOFOLLOW_LINKS).equals(owner))
                throw BuildStop.host();
        }
    }

    static boolean safeMode(int mode) { return (mode & 0022) == 0; }

    private static boolean x64SharedObject(Path file) throws IOException {
        try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] h = in.readNBytes(64);
            return h.length == 64 && h[0] == 0x7f && h[1] == 'E' && h[2] == 'L' && h[3] == 'F'
                    && h[4] == 2 && h[5] == 1 && h[6] == 1 && h[16] == 3 && h[17] == 0
                    && h[18] == 62 && h[19] == 0;
        }
    }
}
