package org.bedrock2java.e01.host;

import java.io.IOException;
import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.Map;
import static java.lang.foreign.ValueLayout.*;

/** Restricted ABI: Linux glibc x86-64. All untrusted names are exactly one component.
 * O_PATH pins even a special inode without opening its device or waiting on a FIFO.
 * Only the trusted kernel's procfs descriptor link is followed to read a pinned regular inode. */
final class LinuxFs {
    static final int AT_FDCWD = -100, DIR = 0040000, REG = 0100000;
    private static final int FLAGS = 010000000 | 0400000 | 02000000; // O_PATH | O_NOFOLLOW | O_CLOEXEC
    private static final int NOT_FOUND = 2, EXISTS = 17;
    private final MethodHandle open, close, rename, mkdir, euid, fileSystem;
    private final long errnoAt;
    private final int uid;

    LinuxFs() throws HostFailure {
        if (!System.getProperty("os.name", "").equals("Linux") ||
            !System.getProperty("os.arch", "").equals("amd64")) throw HostFailure.unsupported();
        try {
            var linker = Linker.nativeLinker();
            var symbols = linker.defaultLookup();
            var capture = Linker.Option.captureCallState("errno");
            errnoAt = Linker.Option.captureStateLayout().byteOffset(MemoryLayout.PathElement.groupElement("errno"));
            open = linker.downcallHandle(symbols.findOrThrow("openat"),
                    FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT),
                    Linker.Option.firstVariadicArg(3), capture);
            close = linker.downcallHandle(symbols.findOrThrow("close"), FunctionDescriptor.of(JAVA_INT, JAVA_INT));
            rename = linker.downcallHandle(symbols.findOrThrow("renameat2"),
                    FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT), capture);
            mkdir = linker.downcallHandle(symbols.findOrThrow("mkdirat"),
                    FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT), capture);
            euid = linker.downcallHandle(symbols.findOrThrow("geteuid"), FunctionDescriptor.of(JAVA_INT));
            fileSystem = linker.downcallHandle(symbols.findOrThrow("fstatfs"),
                    FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS));
            uid = (int)euid.invokeExact();
            if (!Files.getFileStore(Path.of("/proc/self/fd")).type().equals("proc") ||
                    !Files.getFileStore(Path.of("/proc/self/fdinfo")).type().equals("proc"))
                throw HostFailure.unsupported();
        } catch (Throwable e) { throw HostFailure.unsupported(); }
    }

    void requireNonRoot() throws HostFailure {
        if (uid == 0) throw HostFailure.unsupported();
    }
    private static void component(String s) throws HostFailure {
        if (s.isEmpty() || s.equals(".") || s.equals("..") || s.indexOf('/') >= 0 ||
                s.indexOf('\0') >= 0) throw HostFailure.path();
    }
    private static MemorySegment errors(Arena a) { return a.allocate(Linker.Option.captureStateLayout()); }
    private Handle open(int parent, String name, boolean allowMissing) throws IOException {
        try (var a = Arena.ofConfined()) {
            var err = errors(a);
            int fd = (int)open.invokeExact(err, parent, a.allocateFrom(name), FLAGS);
            if (fd >= 0) return new Handle(fd);
            if (allowMissing && err.get(JAVA_INT, errnoAt) == NOT_FOUND) return null;
            throw HostFailure.path();
        } catch (IOException e) { throw e; } catch (Throwable e) { throw HostFailure.unsupported(); }
    }
    Handle root() throws IOException { return open(AT_FDCWD, "/", false); }
    Handle child(Handle h, String s, boolean allowMissing) throws IOException {
        component(s); return open(h.fd,s,allowMissing);
    }
    boolean mkdir(Handle h, String s) throws IOException {
        component(s);
        try (var a = Arena.ofConfined()) {
            var err = errors(a);
            int result = (int)mkdir.invokeExact(err, h.fd, a.allocateFrom(s), 0700);
            if (result == 0) return true;
            if (err.get(JAVA_INT,errnoAt) == EXISTS) return false;
            throw HostFailure.path();
        } catch (IOException e) { throw e; } catch (Throwable e) { throw HostFailure.unsupported(); }
    }
    void publish(Handle src, String from, Handle dst, String to) throws IOException {
        component(from); component(to);
        try (var a = Arena.ofConfined()) {
            var err = errors(a);
            int result = (int)rename.invokeExact(err, src.fd, a.allocateFrom(from), dst.fd, a.allocateFrom(to), 1);
            if (result == 0) return;
            if (err.get(JAVA_INT, errnoAt) == EXISTS) throw HostFailure.occupied();
            throw HostFailure.unsupported(); // No plain rename, copy or overwrite fallback.
        } catch (IOException e) { throw e; } catch (Throwable e) { throw HostFailure.unsupported(); }
    }
    final class Handle implements AutoCloseable {
        private final int fd;
        private boolean closed;
        Handle(int fd) { this.fd=fd; }
        Path view() { return Path.of("/proc/self/fd", Integer.toString(fd)); }
        /** f_type is the first native long in Linux x86-64 struct statfs (120 bytes).
         * Use the pinned descriptor: pathname or mount-name heuristics would not establish this property. */
        void requireLocalStore() throws HostFailure {
            try (var arena=Arena.ofConfined()) {
                var buf=arena.allocate(256,8);
                int r=(int)fileSystem.invokeExact(fd,buf);
                long magic=buf.get(JAVA_LONG,0);
                // ext2/3/4 and tmpfs only. Network, FUSE, virtual and unknown filesystems fail closed.
                if (r!=0 || (magic!=0xef53L && magic!=0x01021994L)) throw HostFailure.unsupported();
            } catch (Throwable e) { throw HostFailure.unsupported(); }
        }
        long mount() throws IOException {
            for (String line : Files.readAllLines(Path.of("/proc/self/fdinfo", Integer.toString(fd)))) {
                if (line.startsWith("mnt_id:")) return Long.parseLong(line.substring(7).strip());
            }
            throw HostFailure.unsupported();
        }
        Stat stat() throws IOException {
            Map<String,Object> a=Files.readAttributes(view(),"unix:dev,ino,mode,nlink,uid,size,ctime,lastModifiedTime");
            return new Stat(new Id((long)a.get("dev"),(long)a.get("ino")), (int)a.get("mode"),
                    (int)a.get("nlink"), (int)a.get("uid"), (long)a.get("size"),
                    (FileTime)a.get("ctime"), (FileTime)a.get("lastModifiedTime"));
        }
        @Override public void close() {
            if (!closed) {
                closed=true;
                try { int ignored=(int)close.invokeExact(fd); } catch (Throwable ignored) { /* Already relinquished. */ }
            }
        }
    }
    record Id(long dev,long ino) {}
    record Stat(Id id,int mode,int links,int uid,long size,FileTime change,FileTime modified) {
        int type() { return mode & 0170000; }
    }
    void trustedParent(Stat stat) throws HostFailure {
        if (stat.type()!=DIR || (stat.uid()!=uid && stat.uid()!=0) ||
                ((stat.mode() & 0022)!=0 && (stat.mode() & 01000)==0)) throw HostFailure.path();
    }
    void ownPrivate(Handle handle) throws IOException {
        var stat=handle.stat();
        if (stat.type()!=DIR || stat.uid()!=uid || (stat.mode() & 07777)!=0700) throw HostFailure.path();
    }
}
