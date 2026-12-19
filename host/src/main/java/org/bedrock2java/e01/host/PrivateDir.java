package org.bedrock2java.e01.host;

import java.io.IOException;
import java.nio.file.Files;
import java.util.UUID;

/** Owns a newly-created directory and pins its identity. The cache and published names are not cleanup targets. */
final class PrivateDir implements AutoCloseable {
    final LinuxFs fs;
    final LinuxFs.Handle parent, handle;
    final String name;
    final LinuxFs.Id id;
    private PrivateDir(LinuxFs fs,LinuxFs.Handle parent,String name,LinuxFs.Handle handle,LinuxFs.Id id) {
        this.fs=fs; this.parent=parent; this.name=name; this.handle=handle; this.id=id;
    }
    static PrivateDir create(LinuxFs fs,LinuxFs.Handle parent,String label) throws IOException {
        String name=".b2j-"+label+"-"+UUID.randomUUID();
        if (!fs.mkdir(parent,name)) throw HostFailure.path();
        return existing(fs,parent,name);
    }
    static PrivateDir existing(LinuxFs fs,LinuxFs.Handle parent,String name) throws IOException {
        var h=fs.child(parent,name,false);
        try {
            fs.ownPrivate(h);
            if (h.mount()!=parent.mount()) throw HostFailure.path();
            return new PrivateDir(fs,parent,name,h,h.stat().id());
        } catch (IOException | RuntimeException e) { h.close(); throw e; }
    }
    void current() throws IOException {
        try (var now=fs.child(parent,name,false)) {
            fs.ownPrivate(now);
            if (now.mount()!=handle.mount() || !now.stat().id().equals(id)) throw HostFailure.path();
        }
    }
    /** Best effort: leave a private residual rather than traversing a substituted name or mount.
     * Only one per-run owned tree is a cleanup target; no sweeping sibling runs or cache. */
    void discard() {
        try {
            current();
            clear(handle,0,new int[]{0});
            current();
            Files.delete(parent.view().resolve(name));
        } catch (IOException | RuntimeException ignored) { /* Fail closed: no wider cleanup. */ }
    }
    private void clear(LinuxFs.Handle dir,int depth,int[] count) throws IOException {
        if (depth>32) throw HostFailure.limit();
        try (var entries=Files.newDirectoryStream(dir.view())) {
            for (var path:entries) {
                if (++count[0]>8192) throw HostFailure.limit();
                String childName=path.getFileName().toString();
                try (var child=fs.child(dir,childName,false)) {
                    if (child.mount()!=handle.mount()) throw HostFailure.path();
                    var stat=child.stat();
                    if (stat.type()==LinuxFs.DIR) clear(child,depth+1,count);
                    try (var again=fs.child(dir,childName,false)) {
                        if (!again.stat().id().equals(stat.id()) || again.mount()!=child.mount())
                            throw HostFailure.path();
                    }
                    Files.delete(dir.view().resolve(childName));
                }
            }
        }
    }
    @Override public void close() { handle.close(); }
}
