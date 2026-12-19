package org.bedrock2java.e01.host;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.bedrock2java.e01.Ports.Snapshot;
import org.bedrock2java.e01.Ports.Workspace;

/** Trusted operator selects roots. Hostile input contains only data. One session is for one conversion.
 * Unsupported OS/ABI or missing kernel primitives fail before touching the operator's paths. */
public final class HostSession implements AutoCloseable {
    private static final String CACHE=".b2j-cache-v1";
    private final LinuxFs fs;
    private final AnchoredDir input, parent;
    private final String destination;
    private final PrivateDir stage;
    private PrivateDir work, cache;
    private boolean published, closed;
    private Map<String,String> receiptFiles;

    private HostSession(LinuxFs fs,AnchoredDir input,AnchoredDir parent,String destination,PrivateDir stage) {
        this.fs=fs; this.input=input; this.parent=parent; this.destination=destination; this.stage=stage;
    }
    public static HostSession open(Path inputPath,Path outputPath) throws IOException {
        var fs=new LinuxFs();
        preflight(fs);
        Path in=AnchoredDir.selected(inputPath), out=AnchoredDir.selected(outputPath);
        if (out.getParent()==null || out.getFileName().toString().startsWith(".b2j-") ||
                in.startsWith(out) || out.startsWith(in) ||
                in.startsWith(out.getParent().resolve(CACHE))) throw HostFailure.path();
        var parent=AnchoredDir.acquire(fs,out.getParent(),true);
        AnchoredDir input=null; PrivateDir stage=null;
        try {
            parent.handle.requireLocalStore();
            try (var occupied=fs.child(parent.handle,out.getFileName().toString(),true)) {
                if (occupied!=null) throw HostFailure.occupied();
            }
            input=AnchoredDir.acquire(fs,in,false);
            input.handle.requireLocalStore();
            if (parent.lineage.contains(input.id()) ||
                (parent.id().dev()==input.id().dev() && parent.mount!=input.mount)) throw HostFailure.path();
            try (var cache=fs.child(parent.handle,CACHE,true)) {
                if (cache!=null && input.lineage.contains(cache.stat().id())) throw HostFailure.path();
            }
            stage=PrivateDir.create(fs,parent.handle,"run");
            proveGeneratedNames(fs,stage);
            provePublication(fs,stage);
            parent.current(); input.current(); stage.current();
            return new HostSession(fs,input,parent,out.getFileName().toString(),stage);
        } catch (IOException | RuntimeException e) {
            if (stage!=null) { stage.discard(); stage.close(); }
            if (input!=null) input.close();
            parent.close(); throw e;
        }
    }
    private static void preflight(LinuxFs fs) throws HostFailure {
        // This root is part of the trusted deployment, not supplied by the pack or the convert command.
        try (var temp=AnchoredDir.acquire(fs,Path.of(System.getProperty("java.io.tmpdir")),true)) {
            temp.handle.requireLocalStore();
            try (var probe=PrivateDir.create(fs,temp.handle,"probe")) {
                try {
                provePublication(fs,probe);
                Path sentinel=probe.handle.view().resolve("regular");
                Files.write(sentinel,new byte[]{42},StandardOpenOption.CREATE_NEW);
                Files.createSymbolicLink(probe.handle.view().resolve("link"),Path.of("regular"));
                try (var regular=fs.child(probe.handle,"regular",false); var link=fs.child(probe.handle,"link",false)) {
                    if (regular.stat().type()!=LinuxFs.REG || regular.mount()!=probe.handle.mount() ||
                        link.stat().type()!=0120000 || Files.readAllBytes(regular.view())[0]!=42)
                        throw HostFailure.unsupported();
                }
            } finally { probe.discard(); }
            }
        } catch (IOException | RuntimeException e) { throw HostFailure.unsupported(); }
    }
    /** Require ordinary Linux resource spellings in the selected output store, before reading pack contents.
     * A failed capability check is HOST-001, not a claim that a producer returned a corrupt artifact. */
    private static void proveGeneratedNames(LinuxFs fs,PrivateDir probe) throws HostFailure {
        try {
            if (!fs.mkdir(probe.handle,"aux")) throw HostFailure.unsupported();
            try(var directory=fs.child(probe.handle,"aux",false)) {
                fs.ownPrivate(directory);
                if (directory.mount()!=probe.handle.mount()) throw HostFailure.unsupported();
                Path file=directory.view().resolve("aux.json");
                Files.createFile(file);
                try(var pinned=fs.child(directory,"aux.json",false)) {
                    var stat=pinned.stat();
                    if (pinned.mount()!=directory.mount() || stat.type()!=LinuxFs.REG || stat.links()!=1)
                        throw HostFailure.unsupported();
                }
                Files.delete(file);
            }
            Files.delete(probe.handle.view().resolve("aux"));
        } catch(IOException | RuntimeException unavailable) { throw HostFailure.unsupported(); }
    }
    /** Exercise success and actual refusal on an existing EMPTY directory on this filesystem. */
    private static void provePublication(LinuxFs fs,PrivateDir probe) throws IOException {
        if (!fs.mkdir(probe.handle,"p-source") || !fs.mkdir(probe.handle,"p-existing")) throw HostFailure.unsupported();
        try (var src=fs.child(probe.handle,"p-source",false); var existing=fs.child(probe.handle,"p-existing",false)) {
            boolean refused=false;
            try { fs.publish(probe.handle,"p-source",probe.handle,"p-existing"); }
            catch (HostFailure e) { if (e.code().equals("OUTPUT-001")) refused=true; else throw e; }
            if (!refused) throw HostFailure.unsupported();
            try (var preserved=fs.child(probe.handle,"p-existing",false)) {
                if (!preserved.stat().id().equals(existing.stat().id())) throw HostFailure.unsupported();
            }
            fs.publish(probe.handle,"p-source",probe.handle,"p-fresh");
            try (var moved=fs.child(probe.handle,"p-fresh",false)) {
                if (!moved.stat().id().equals(src.stat().id())) throw HostFailure.unsupported();
            }
        }
        Files.delete(probe.handle.view().resolve("p-existing"));
        Files.delete(probe.handle.view().resolve("p-fresh"));
    }
    public Snapshot snapshot(long deadlineNanos) throws IOException,InterruptedException {
        current();
        return new Intake(fs,deadlineNanos,input.mount).capture(input);
    }
    public Workspace workspace(boolean offline) throws IOException {
        current();
        if (work==null) {
            if (!fs.mkdir(stage.handle,"work")) throw HostFailure.path();
            var nextWork=PrivateDir.existing(fs,stage.handle,"work");
            PrivateDir nextCache=null;
            try {
                fs.mkdir(parent.handle,CACHE); // EEXIST requires a private, operator-owned cache.
                nextCache=PrivateDir.existing(fs,parent.handle,CACHE);
                if (input.lineage.contains(nextCache.id)) throw HostFailure.path();
                work=nextWork; cache=nextCache;
            } catch(IOException | RuntimeException e) {
                if (nextCache!=null) nextCache.close();
                nextWork.discard(); nextWork.close(); throw e;
            }
        }
        work.current(); cache.current(); parent.current(); stage.current();
        return new Workspace(parent.path.resolve(stage.name).resolve("work"),parent.path.resolve(CACHE),offline);
    }
    /** Preserved private failure report, separate from destination and workspace. Never infer a previous report. */
    public Path failureDirectory() throws IOException {
        current();
        try (var failure=PrivateDir.create(fs,parent.handle,"failure")) {
            parent.current(); failure.current();
            return parent.path.resolve(failure.name);
        }
    }
    /** Snapshot completed producer files only, before Application creates its own reports.
     * Receipt strings are data, never path arguments. Revalidate these bytes immediately before publication. */
    public Map<String,byte[]> verifiedOutputs() throws IOException,InterruptedException {
        current();
        if (work==null || published || receiptFiles!=null) throw HostFailure.jar();
        var result=new OutputCapture(fs,work.handle.mount(),256).read(work);
        if (!Collections.disjoint(result.keySet(),OutputCapture.REPORTS)) throw HostFailure.jar();
        receiptFiles=OutputCapture.fingerprints(result);
        return result;
    }
    private void verifySeal() throws IOException {
        if (receiptFiles==null) throw HostFailure.jar();
        try {
            var all=new TreeMap<>(new OutputCapture(fs,work.handle.mount(),259).read(work));
            for (String name:OutputCapture.REPORTS) {
                var report=all.remove(name);
                if (report==null || report.length==0) throw HostFailure.jar();
            }
            if (!OutputCapture.fingerprints(all).equals(receiptFiles)) throw HostFailure.jar();
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new java.io.InterruptedIOException("Cancelled");
        }
    }
    public void publish() throws IOException {
        current();
        if (work==null || published) throw HostFailure.path();
        work.current(); cache.current(); parent.current(); stage.current();
        verifySeal();
        parent.current(); stage.current(); work.current();
        fs.publish(stage.handle,"work",parent.handle,destination);
        published=true; // No fallible work after commit that could turn a committed result into a reported failure.
    }
    private void current() throws IOException {
        if (closed) throw HostFailure.path();
        parent.current(); input.current(); stage.current();
    }
    @Override public void close() {
        if (!closed) {
            closed=true;
            if (work!=null) work.close();
            if (cache!=null) cache.close();
            stage.discard(); stage.close(); input.close(); parent.close();
        }
    }
}
