package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.bedrock2java.e01.Ports;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.bedrock2java.e01.adapter.ResolverProcess.*;

class ResolverTest {
    @TempDir Path temp;
    Path cache; ArtifactCatalog pins; AtomicInteger calls;
    static final ArtifactStore.Transport NO_NETWORK=(p,out,b)->{ throw new AssertionError("Network on cache hit/miss"); };
    @BeforeEach void setup() throws Exception {
        cache=Files.createDirectory(temp.resolve("cache"),PrivatePaths.PRIVATE); pins=catalog(); calls=new AtomicInteger();
    }
    ArtifactStore.Snapshot cold() throws Exception {
        return ArtifactStore.prepare(cache,pins,false,(p,out,b)->{ calls.incrementAndGet(); out.write(DATA); },budget());
    }
    @Test void coldWarmAndOfflinePresent() throws Exception {
        var a=cold(); assertTrue(a.downloaded()); assertEquals(DATA.length,a.bytes());
        var b=ArtifactStore.prepare(cache,pins,false,NO_NETWORK,budget());
        var c=ArtifactStore.prepare(cache,pins,true,NO_NETWORK,budget());
        assertFalse(b.downloaded()); assertFalse(c.downloaded()); assertEquals(a.catalog(),b.catalog());
        assertEquals(a.directory(),c.directory()); assertEquals(1,calls.get());
        assertArrayEquals(DATA,Files.readAllBytes(c.directory().resolve("fixture")));
    }
    @Test void offlineMissMakesNoFile() throws Exception {
        assertEquals("CACHE-001",assertThrows(BuildStop.class,
                ()->ArtifactStore.prepare(cache,pins,true,NO_NETWORK,budget())).code);
        try (var f=Files.list(cache)) { assertEquals(0,f.count()); }
    }
    @Test void firstBadDigestStopsBeforeRequestingOtherObjects() throws Exception {
        var pin=pins.pins().getFirst();
        var two=new ArtifactCatalog(List.of(pin,new ArtifactCatalog.Pin("second",pin.bytes(),pin.sha256(),pin.origin())));
        assertEquals("CACHE-001",assertThrows(BuildStop.class,()->ArtifactStore.prepare(cache,two,false,(p,out,b)->{
            assertEquals("fixture",p.id()); calls.incrementAndGet(); out.write(new byte[DATA.length]);
        },budget())).code);
        assertEquals(1,calls.get()); assertFalse(Files.exists(cache.resolve("e01-objects-"+two.fingerprint())));
    }
    @Test void rejectedResponsesPreserveUnrelatedStateAndPublishNothing() throws Exception {
        var keep=Files.writeString(cache.resolve("user-marker"),"unchanged");
        for (byte[] invalid:List.of(new byte[DATA.length],new byte[DATA.length-1],new byte[DATA.length+1])) {
            assertEquals("CACHE-001",assertThrows(BuildStop.class,
                    ()->ArtifactStore.prepare(cache,pins,false,(p,out,b)->out.write(invalid),budget())).code);
            assertEquals("unchanged",Files.readString(keep));
            try (var ls=Files.list(cache)) {
                assertEquals(Set.of("user-marker",".e01-resolver.lock"),
                        ls.map(f->f.getFileName().toString()).collect(java.util.stream.Collectors.toSet()));
            }
        }
        assertTrue(cold().downloaded());
    }
    @Test void changedPublishedObjectIsRejectedForBothModesWithoutRepairingIt() throws Exception {
        var a=cold(); Path obj=a.directory().resolve("fixture"); var corrupt=new byte[DATA.length];
        Files.write(obj,corrupt);
        for (boolean offline:new boolean[]{false,true})
            assertEquals("CACHE-001",assertThrows(BuildStop.class,
                    ()->ArtifactStore.prepare(cache,pins,offline,NO_NETWORK,budget())).code);
        assertArrayEquals(corrupt,Files.readAllBytes(obj));
    }
    @Test void unlistedCacheContentsDoNotAuthorizeAnything() throws Exception {
        var a=cold();
        Files.writeString(a.directory().resolve("extra"),"unrelated");
        assertThrows(BuildStop.class,()->ArtifactStore.prepare(cache,pins,false,NO_NETWORK,budget()));
        var prod=ArtifactCatalog.bundled();
        assertThrows(BuildStop.class,()->OfflineImage.bundled().requireReviewed(prod,a));
        assertThrows(BuildStop.class,()->OfflineImage.parse("unexpected manifest"));
    }
    @Test void incompleteObjectSetOrSourceErrorIsNotPromoted() throws Exception {
        assertThrows(IOException.class,()->ArtifactStore.prepare(cache,pins,false,(p,out,b)->{
            out.write(DATA,0,3); throw new IOException("unavailable");
        },budget()));
        assertFalse(Files.exists(cache.resolve("e01-objects-"+pins.fingerprint())));
        assertTrue(cold().downloaded());
    }
    @Test void cancelledColdAndWaiterLeaveNoPartialOrBrokenLock() throws Exception {
        CountDownLatch entered=new CountDownLatch(1);
        var ownerState=new java.util.concurrent.atomic.AtomicReference<String>();
        var owner=Thread.ofPlatform().start(()->{
            try { ArtifactStore.prepare(cache,pins,false,(p,out,b)->{
                out.write(DATA,0,2); entered.countDown(); Thread.sleep(10_000);
            },budget()); ownerState.set("unexpected success"); }
            catch (InterruptedException expected) { ownerState.set("cancelled"); }
            catch (IOException e) { ownerState.set("unexpected IO"); }
        });
        assertTrue(entered.await(3,TimeUnit.SECONDS));
        var status=new java.util.concurrent.atomic.AtomicReference<String>();
        Thread waiter=Thread.ofPlatform().start(()->{
            try { ArtifactStore.prepare(cache,pins,false,NO_NETWORK,budget()); status.set("unexpected"); }
            catch (InterruptedException expected) { status.set("cancelled"); }
            catch (IOException e) { status.set("io"); }
        });
        waiter.interrupt(); waiter.join(3000); assertEquals("cancelled",status.get());
        owner.interrupt(); owner.join(3000); assertFalse(owner.isAlive()); assertEquals("cancelled",ownerState.get());
        assertFalse(Files.exists(cache.resolve("e01-objects-"+pins.fingerprint()))); assertTrue(cold().downloaded());
    }
    @Test void twoSeparateJvmsPublishExactlyOneVerifiedSnapshot() throws Exception {
        String cp=String.join(File.pathSeparator,Arrays.stream(new Class<?>[]{ResolverProcess.class,ArtifactStore.class,Ports.class})
                .map(c->{try{return Path.of(c.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();}
                catch(Exception e){throw new AssertionError(e);}}).toList());
        var processes=new ArrayList<Process>();
        try {
            for (String n:List.of("a","b")) {
                var pb=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                        "-cp",cp,ResolverProcess.class.getName(),temp.toString(),n);
                pb.environment().clear(); processes.add(pb.redirectErrorStream(true).start());
            }
            var t=budget();
            while (!Files.exists(temp.resolve("ready-a"))||!Files.exists(temp.resolve("ready-b"))) {
                t.check(); assertTrue(processes.stream().allMatch(Process::isAlive)); Thread.sleep(15);
            }
            Files.createFile(temp.resolve("go"));
            Set<String> result=new HashSet<>();
            for (var p:processes) {
                assertTrue(p.waitFor(10,TimeUnit.SECONDS)); assertEquals(0,p.exitValue());
                result.add(new String(p.getInputStream().readNBytes(100)).trim());
            }
            assertEquals(Set.of("COLD","WARM"),result);
            assertEquals(List.of("fetch"),Files.readAllLines(temp.resolve("calls")));
            assertFalse(ArtifactStore.prepare(cache,pins,true,NO_NETWORK,budget()).downloaded());
        } finally { for (var p:processes) if (p.isAlive()) { p.destroyForcibly(); p.waitFor(3,TimeUnit.SECONDS); } }
    }
    @Test void targetOriginAndRedirectAreNarrowlyScoped() throws Exception {
        var dist=new ArtifactCatalog.Pin("gradle-dist",1,"0".repeat(64),
                URI.create("https://github.com/gradle/gradle-distributions/releases/download/v9.8.2/gradle-9.8.2-bin.zip"));
        assertEquals("release-assets.githubusercontent.com",OfficialTransport.approvedReleaseRedirect(dist,
                "https://release-assets.githubusercontent.com/github-production-release-asset/1/asset?token=sample").getHost());
        assertThrows(BuildStop.class,()->OfficialTransport.approvedReleaseRedirect(dist,"https://example.org/elsewhere"));
        assertThrows(BuildStop.class,()->OfficialTransport.approvedReleaseRedirect(pins.pins().getFirst(),dist.origin().toString()));
        assertThrows(IllegalArgumentException.class,()->new ArtifactCatalog.Pin("a",1,"0".repeat(64),
                URI.create("https://example.org/data")));
    }
}
