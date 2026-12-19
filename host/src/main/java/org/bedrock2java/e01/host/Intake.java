package org.bedrock2java.e01.host;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import org.bedrock2java.e01.Ports.Bytes;
import org.bedrock2java.e01.Ports.Snapshot;

/** Linux descriptor-pinned traversal. No content is interpreted or executed. */
final class Intake {
    private static final Pattern DIR_NAME=Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern FILE_NAME=Pattern.compile("[A-Za-z0-9_-]{1,64}\\.(?:json|png)");
    private static final Pattern DEVICE=Pattern.compile("(?:CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\\..*)?",Pattern.CASE_INSENSITIVE);
    private final LinuxFs fs;
    private final long deadline, rootMount;
    private final Set<LinuxFs.Id> seen=new HashSet<>();
    private final Map<String,Bytes> files=new TreeMap<>();
    private final Map<String,LinuxFs.Stat> stamps=new HashMap<>();
    private int directories, regulars;
    private long bytes;
    Intake(LinuxFs fs,long deadline,long mount) {
        this.fs=fs; this.deadline=deadline; this.rootMount=mount;
    }
    private void time() throws IOException, InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        if (deadline-System.nanoTime()<=0) throw HostFailure.limit();
    }
    Snapshot capture(AnchoredDir root) throws IOException,InterruptedException {
        time(); root.current();
        seen.add(root.id());
        var rootStamp=root.handle.stat();
        tree(root.handle,"",0);
        // Metadata-only rewalk: an earlier sibling can have changed while later children were read.
        // No second allocation/read of the pack's bytes; an unknown entry is never opened.
        Set<String> confirmed=new HashSet<>();
        confirm(root.handle,"",confirmed);
        if (confirmed.size()!=stamps.size() || !rootStamp.equals(root.handle.stat())) throw HostFailure.path();
        root.current(); time();
        return new Snapshot(files);
    }
    private void tree(LinuxFs.Handle dir,String prefix,int depth) throws IOException,InterruptedException {
        var before=dir.stat();
        Set<String> names=new HashSet<>();
        try (var entries=Files.newDirectoryStream(dir.view())) {
            for (Path e:entries) {
                time();
                String name=e.getFileName().toString();
                if (depth+1>6 || directories+regulars>=96) throw HostFailure.limit();
                if ((!DIR_NAME.matcher(name).matches() && !FILE_NAME.matcher(name).matches()) ||
                        !names.add(name.toLowerCase(Locale.ROOT)) || DEVICE.matcher(name).matches())
                    throw HostFailure.path();
                try (var child=fs.child(dir,name,false)) {
                    var stat=child.stat();
                    if (child.mount()!=rootMount || !seen.add(stat.id())) throw HostFailure.path();
                    if (stat.type()==LinuxFs.DIR) {
                        if (!DIR_NAME.matcher(name).matches()) throw HostFailure.path();
                        if (++directories>64) throw HostFailure.limit();
                        tree(child,prefix+name+"/",depth+1);
                    } else {
                        if (stat.type()!=LinuxFs.REG || stat.links()!=1 || !FILE_NAME.matcher(name).matches())
                            throw HostFailure.path();
                        if (++regulars>32) throw HostFailure.limit();
                        readFile(child,prefix+name,stat);
                    }
                    stamps.put(prefix+name,stat);
                    // A later directory entry under the same spelling must not be mistaken for the pinned inode.
                    try (var current=fs.child(dir,name,false)) {
                        if (!current.stat().equals(stat) || current.mount()!=rootMount) throw HostFailure.path();
                    }
                }
            }
        } catch (DirectoryIteratorException e) { throw HostFailure.path(); }
        if (!before.equals(dir.stat())) throw HostFailure.path();
    }
    private void confirm(LinuxFs.Handle dir,String prefix,Set<String> confirmed) throws IOException,InterruptedException {
        try(var entries=Files.newDirectoryStream(dir.view())) {
            for(var e:entries) {
                time();String name=e.getFileName().toString(), key=prefix+name;
                var stamp=stamps.get(key);
                if (stamp==null || !confirmed.add(key)) throw HostFailure.path();
                try(var child=fs.child(dir,name,false)) {
                    if (child.mount()!=rootMount || !child.stat().equals(stamp)) throw HostFailure.path();
                    if (stamp.type()==LinuxFs.DIR) confirm(child,key+"/",confirmed);
                    if (!child.stat().equals(stamp)) throw HostFailure.path();
                }
            }
        } catch(DirectoryIteratorException e) { throw HostFailure.path(); }
    }
    private void readFile(LinuxFs.Handle h,String key,LinuxFs.Stat before) throws IOException,InterruptedException {
        long size=before.size();
        if (size<0 || size>65536 || size>1048576-bytes) throw HostFailure.limit();
        byte[] b=new byte[(int)size];
        int count=0;
        try (InputStream in=Files.newInputStream(h.view())) {
            while (count<b.length) {
                time();
                int n=in.read(b,count,Math.min(8192,b.length-count));
                if (n<=0) throw HostFailure.path();
                count+=n;
            }
            time();
            if (in.read()!=-1) throw HostFailure.limit();
        }
        if (!h.stat().equals(before)) throw HostFailure.path();
        files.put(key,new Bytes(b)); bytes+=size;
    }
}
