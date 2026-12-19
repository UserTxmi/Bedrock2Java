package org.bedrock2java.e01.host;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Directory identity, not a normalized pathname, authorizes traversal. */
final class AnchoredDir implements AutoCloseable {
    private final LinuxFs fs;
    final Path path;
    final LinuxFs.Handle handle;
    final List<LinuxFs.Id> lineage;
    final long mount;
    private final boolean trusted;
    private AnchoredDir(LinuxFs fs, Path path, LinuxFs.Handle h, List<LinuxFs.Id> lineage, boolean trusted)
            throws IOException {
        this.fs=fs; this.path=path; this.handle=h; this.lineage=List.copyOf(lineage);
        this.mount=h.mount(); this.trusted=trusted;
    }
    static Path selected(Path p) throws HostFailure {
        if (p==null || p.toString().isEmpty()) throw HostFailure.path();
        for (Path part:p) if (part.toString().equals("..")) throw HostFailure.path();
        Path full=p.toAbsolutePath().normalize();
        if (!full.getFileSystem().equals(Path.of("/").getFileSystem())) throw HostFailure.path();
        return full;
    }
    static AnchoredDir acquire(LinuxFs fs, Path p, boolean trusted) throws IOException {
        return acquire(fs, p, trusted, false);
    }
    /** On initial inspection only, a missing operator-selected origin is unavailable, not an unsafe member.
     * Later identity checks still reject vanished or substituted paths (and all links) as PATH-001. */
    static AnchoredDir initialInputParent(LinuxFs fs, Path p) throws IOException {
        return acquire(fs, p, false, true);
    }
    private static AnchoredDir acquire(LinuxFs fs, Path p, boolean trusted, boolean missingIsIo) throws IOException {
        Path absolute=selected(p);
        var h=fs.root();
        List<LinuxFs.Id> lineage=new ArrayList<>();
        try {
            var stat=h.stat();
            if (trusted) fs.trustedParent(stat);
            lineage.add(stat.id());
            for (Path part:absolute) {
                var next=fs.child(h,part.toString(),missingIsIo);
                if (next==null) throw new HostFailure("IO-001");
                h.close(); h=next; stat=h.stat();
                if (stat.type()!=LinuxFs.DIR) throw HostFailure.path();
                if (trusted) fs.trustedParent(stat);
                lineage.add(stat.id());
            }
            return new AnchoredDir(fs,absolute,h,lineage,trusted);
        } catch (IOException | RuntimeException | Error e) { h.close(); throw e; }
    }
    void current() throws IOException {
        try (var again=acquire(fs,path,trusted)) {
            if (again.mount!=mount || !again.lineage.equals(lineage)) throw HostFailure.path();
        }
    }
    LinuxFs.Id id() { return lineage.getLast(); }
    @Override public void close() { handle.close(); }
}
