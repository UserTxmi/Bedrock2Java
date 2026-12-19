package org.bedrock2java.e01.adapter;

import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

/** A successful transaction publishes a complete set of *catalogued* verified bytes, not permission to execute. */
final class ArtifactStore {
    @FunctionalInterface interface Transport {
        void fetch(ArtifactCatalog.Pin pin, OutputStream sink, Budget budget) throws IOException, InterruptedException;
    }
    record Snapshot(Path directory, String catalog, int artifacts, long bytes, boolean downloaded) {}
    private static final ReentrantLock[] JVM_LOCKS = new ReentrantLock[32];
    static { Arrays.setAll(JVM_LOCKS, i -> new ReentrantLock()); }
    private ArtifactStore() {}

    static Snapshot prepare(Path cache, ArtifactCatalog catalog, boolean offline, Transport transport, Budget budget)
            throws IOException, InterruptedException {
        budget.check();
        Path snapshot = cache.resolve("e01-objects-" + catalog.fingerprint());
        if (Files.exists(snapshot, NOFOLLOW_LINKS)) return inspect(snapshot, catalog, false, budget);
        if (offline) throw BuildStop.cache(); // no DNS, lock, directory or other write
        // One channel per cache inode per JVM, even when a waiting thread is interrupted.
        var local = JVM_LOCKS[Math.floorMod(cache.toRealPath().hashCode(),JVM_LOCKS.length)];
        while (!local.tryLock(Math.min(40,budget.remainingMillis()),TimeUnit.MILLISECONDS)) budget.check();
        try { return cold(cache,snapshot,catalog,transport,budget); }
        finally { local.unlock(); }
    }

    private static Snapshot cold(Path cache, Path snapshot, ArtifactCatalog catalog, Transport transport, Budget budget)
            throws IOException, InterruptedException {
        Path lock = cache.resolve(".e01-resolver.lock");
        // An empty persistent lock inode coordinates independent threads/processes. Never unlink a live lock.
        if (Files.exists(lock,NOFOLLOW_LINKS) && (!singleFile(lock) || Files.size(lock)!=0)) throw BuildStop.cache();
        try (var channel = FileChannel.open(lock, CREATE, WRITE, NOFOLLOW_LINKS)) {
            if (!singleFile(lock) || Files.size(lock)!=0) throw BuildStop.cache();
            try (var ignored = acquire(channel,budget)) {
                if (Files.exists(snapshot,NOFOLLOW_LINKS)) return inspect(snapshot,catalog,false,budget);
                Path stage = Files.createTempDirectory(cache,".e01-incoming-",PrivatePaths.PRIVATE);
                boolean published = false;
                try {
                    for (var pin : catalog.pins()) writeObject(stage,pin,transport,budget);
                    Snapshot verified = inspect(stage,catalog,true,budget);
                    budget.check();
                    // Only cooperating writers in this exclusively owned cache. No fallback to a partial copy.
                    Files.move(stage,snapshot,StandardCopyOption.ATOMIC_MOVE);
                    published = true;
                    return new Snapshot(snapshot,verified.catalog(),verified.artifacts(),verified.bytes(),true);
                } finally { if (!published) PrivatePaths.removeOwnTemporary(stage); }
            }
        }
    }

    private static FileLock acquire(FileChannel channel,Budget budget) throws IOException,InterruptedException {
        while (true) {
            budget.check();
            try { var lock=channel.tryLock(); if (lock!=null) return lock; }
            catch (OverlappingFileLockException busySameJvm) { /* other cooperating thread */ }
            Thread.sleep(Math.min(40,budget.remainingMillis()));
        }
    }

    private static void writeObject(Path stage, ArtifactCatalog.Pin pin, Transport transport, Budget budget)
            throws IOException,InterruptedException {
        budget.check();
        try (var file=Files.newOutputStream(stage.resolve(pin.id()),CREATE_NEW,WRITE,NOFOLLOW_LINKS)) {
            var sum=VerifiedCache.digest();
            var bounded=new ExactSink(new java.security.DigestOutputStream(file,sum),pin.bytes());
            transport.fetch(pin,bounded,budget);
            budget.check();
            if (bounded.count != pin.bytes() || !VerifiedCache.hex(sum.digest()).equals(pin.sha256()))
                throw BuildStop.cache();
        }
    }

    private static final class ExactSink extends OutputStream {
        private final OutputStream file;
        private final long limit;
        private long count;
        ExactSink(OutputStream file,long limit) { this.file=file; this.limit=limit; }
        @Override public void write(int b) throws IOException {
            if (count>=limit) throw BuildStop.cache(); file.write(b); count++;
        }
        @Override public void write(byte[] data,int off,int len) throws IOException {
            Objects.checkFromIndexSize(off,len,data.length);
            if (len>limit-count) throw BuildStop.cache(); file.write(data,off,len); count+=len;
        }
    }

    static Snapshot inspect(Path dir,ArtifactCatalog catalog,boolean downloaded,Budget budget)
            throws IOException,InterruptedException {
        if (!Files.isDirectory(dir,NOFOLLOW_LINKS) || !dir.toRealPath().equals(dir)) throw BuildStop.cache();
        Set<String> expected=new HashSet<>();
        for (var pin:catalog.pins()) expected.add(pin.id());
        try (var files=Files.newDirectoryStream(dir)) {
            for (Path file:files) {
                budget.check();
                if (!expected.remove(file.getFileName().toString())) throw BuildStop.cache();
            }
        }
        if (!expected.isEmpty()) throw BuildStop.cache();
        long bytes=0;
        for (var pin:catalog.pins()) {
            Path file=dir.resolve(pin.id());
            if (!singleFile(file) || Files.size(file)!=pin.bytes()) throw BuildStop.cache();
            var sha=VerifiedCache.digest();
            try (var in=Files.newInputStream(file,NOFOLLOW_LINKS)) {
                if (VerifiedCache.copy(in,OutputStream.nullOutputStream(),pin.bytes(),sha,budget)!=pin.bytes()
                        || !VerifiedCache.hex(sha.digest()).equals(pin.sha256())) throw BuildStop.cache();
            }
            bytes+=pin.bytes();
        }
        return new Snapshot(dir,catalog.fingerprint(),catalog.pins().size(),bytes,downloaded);
    }

    private static boolean singleFile(Path p) throws IOException {
        return VerifiedCache.regular(p) && Integer.valueOf(1).equals(Files.getAttribute(p,"unix:nlink",NOFOLLOW_LINKS));
    }
}
