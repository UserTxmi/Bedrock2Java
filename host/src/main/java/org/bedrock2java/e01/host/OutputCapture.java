package org.bedrock2java.e01.host;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;

/** Receipts never provide paths to open. Enumerate only this private workspace's pinned tree.
 * Empty directories are rejected: otherwise an unexpected empty output would be invisible to a file receipt. */
final class OutputCapture {
    static final Set<String> REPORTS=Set.of("report.json","report.html","conversion.log");
    private static final Pattern NAME=Pattern.compile("[A-Za-z0-9._-]{1,128}");
    private static final long MAX_FILE=4L*1024*1024,MAX_TOTAL=16L*1024*1024;
    private final LinuxFs fs;
    private final long mount,deadline=System.nanoTime()+30_000_000_000L;
    private final int maxEntries;
    private final Map<String,byte[]> files=new TreeMap<>();
    private final Set<LinuxFs.Id> seen=new HashSet<>();
    private int entries;
    private long bytes;
    OutputCapture(LinuxFs fs,long mount,int maxEntries) { this.fs=fs;this.mount=mount;this.maxEntries=maxEntries; }
    private void check() throws IOException,InterruptedException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        if (deadline-System.nanoTime()<=0) throw HostFailure.limit();
    }
    Map<String,byte[]> read(PrivateDir root) throws IOException,InterruptedException {
        check();root.current(); seen.add(root.id);
        walk(root.handle,"",0);
        root.current();check();
        return Collections.unmodifiableMap(files);
    }
    private void walk(LinuxFs.Handle dir,String prefix,int depth) throws IOException,InterruptedException {
        var before=dir.stat();
        Set<String> names=new HashSet<>();
        try(var siblings=Files.newDirectoryStream(dir.view())) {
            for(var e:siblings) {
                check();String name=e.getFileName().toString();
                if (++entries>maxEntries || depth+1>24) throw HostFailure.limit();
                // This is generated output on a qualified Linux filesystem, not portable pack intake.
                // A spelling such as aux.json is ordinary here; the pinned inode must actually be regular.
                if (!NAME.matcher(name).matches() || name.endsWith(".") || !names.add(name.toLowerCase(Locale.ROOT)))
                    throw HostFailure.jar();
                try(var item=fs.child(dir,name,false)) {
                    var stat=item.stat();
                    if (item.mount()!=mount || !seen.add(stat.id())) throw HostFailure.jar();
                    if (stat.type()==LinuxFs.DIR) walk(item,prefix+name+"/",depth+1);
                    else {
                        if(stat.type()!=LinuxFs.REG || stat.links()!=1) throw HostFailure.jar();
                        files.put(prefix+name,regular(item,stat));
                    }
                    try(var now=fs.child(dir,name,false)) {
                        if (now.mount()!=mount || !now.stat().equals(stat)) throw HostFailure.jar();
                    }
                }
            }
        } catch(DirectoryIteratorException e) { throw e.getCause(); }
        if ((depth!=0 && names.isEmpty()) || !before.equals(dir.stat())) throw HostFailure.jar();
    }
    private byte[] regular(LinuxFs.Handle pinned,LinuxFs.Stat before) throws IOException,InterruptedException {
        long n=before.size();
        if(n<0) throw HostFailure.jar();
        if(n>MAX_FILE || n>MAX_TOTAL-bytes) throw HostFailure.limit();
        byte[] contents=new byte[(int)n];
        try(InputStream is=Files.newInputStream(pinned.view())) {
            for(int off=0;off<contents.length;) {
                check();int got=is.read(contents,off,Math.min(8192,contents.length-off));
                if(got<=0) throw HostFailure.jar();
                off+=got;
            }
            check();if(is.read()!=-1) throw HostFailure.jar();
        }
        if(!before.equals(pinned.stat())) throw HostFailure.jar();
        bytes+=n;return contents;
    }
    static Map<String,String> fingerprints(Map<String,byte[]> bytes) {
        try {
            var digest=MessageDigest.getInstance("SHA-256");
            Map<String,String> result=new TreeMap<>();
            bytes.forEach((k,v)->result.put(k,HexFormat.of().formatHex(digest.digest(v))));
            return Map.copyOf(result);
        } catch(NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
