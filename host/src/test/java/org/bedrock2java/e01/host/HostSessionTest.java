package org.bedrock2java.e01.host;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.LINUX)
class HostSessionTest {
    @TempDir Path temp;
    Path directory(String name) throws Exception { return Files.createDirectory(temp.resolve(name)); }
    static long deadline() { return System.nanoTime()+Duration.ofSeconds(30).toNanos(); }
    static void code(String code, org.junit.jupiter.api.function.Executable action) {
        assertEquals(code,assertThrows(HostFailure.class,action).code());
    }
    static void sealAndReport(HostSession s,Path work) throws Exception {
        s.verifiedOutputs(); reports(work);
    }
    static void reports(Path w) throws Exception {
        for(String name:OutputCapture.REPORTS) Files.writeString(w.resolve(name),"report",StandardOpenOption.CREATE_NEW);
    }
    @Test void captureRegularsAndPublishPrivately() throws Exception {
        Path input=directory("input"), output=temp.resolve("result");
        Files.createDirectory(input.resolve("BP"));
        Files.write(input.resolve("BP/a.json"),new byte[]{1,2});
        try(var s=HostSession.open(input,output)) {
            var snap=s.snapshot(deadline()); assertEquals(Set.of("BP/a.json"),snap.files().keySet());
            assertArrayEquals(new byte[]{1,2},snap.files().get("BP/a.json").data());
            var ws=s.workspace(true); assertTrue(ws.offline()); assertNotEquals(ws.root(),ws.cache());
            assertEquals(PosixFilePermissions.fromString("rwx------"), Files.getPosixFilePermissions(ws.cache()));
            try(var children=Files.list(ws.root())) { assertEquals(0,children.count()); }
            Files.writeString(ws.root().resolve("complete"),"done");
            assertFalse(Files.exists(output)); sealAndReport(s,ws.root()); s.publish();
            assertEquals("done",Files.readString(output.resolve("complete")));
        }
        assertEquals("done",Files.readString(output.resolve("complete")));
    }
    @ParameterizedTest @ValueSource(strings={"other:aux","aux:marble","nul:com1"})
    void generatedResourceNamesAreNotPortableIntakeNames(String id) throws Exception {
        Path input=directory("input"), output=temp.resolve("result");
        String ordinary="BP/items/marble.json";
        Path file=input.resolve(ordinary);
        Files.createDirectories(file.getParent());
        byte[] data=("{\"identifier\":\""+id+"\"}").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(file,data,StandardOpenOption.CREATE_NEW);
        String[] parts=id.split(":");
        String assets="project/src/main/resources/assets/"+parts[0]+"/";
        try(var session=HostSession.open(input,output)) {
            assertArrayEquals(data,session.snapshot(deadline()).files().get(ordinary).data());
            Path work=session.workspace(true).root();
            var keys=Set.of(assets+"items/"+parts[1]+".json", assets+"models/item/"+parts[1]+".json",
                    assets+"textures/item/"+parts[1]+".png");
            for(String key:keys) {
                Path item=work.resolve(key);
                Files.createDirectories(item.getParent());
                Files.write(item,data,StandardOpenOption.CREATE_NEW);
            }
            var sealed=session.verifiedOutputs();
            assertEquals(keys,sealed.keySet());
            for(String key:keys) assertArrayEquals(data,sealed.get(key));
            reports(work); session.publish();
            for(String key:keys) assertArrayEquals(data,Files.readAllBytes(output.resolve(key)));
        }
        code("OUTPUT-001",()->HostSession.open(input,output));
        assertArrayEquals(data,Files.readAllBytes(file));
    }

    @Test void deadlineAndInterruption() throws Exception {
        Path input=directory("in");
        try(var s=HostSession.open(input,temp.resolve("out"))) {
            code("LIMIT-001",()->s.snapshot(System.nanoTime()-1));
            Thread.currentThread().interrupt();
            try { assertThrows(InterruptedException.class,()->s.snapshot(deadline())); }
            finally { Thread.interrupted(); }
        }
        assertFalse(Files.exists(temp.resolve("out")));
    }
    @ParameterizedTest @ValueSource(strings={"CON.json","nul.PNG","aux.png","bad.name.json",
            "item.json.","item.json ","x:y.json","a\\b.png","evil.js","unicode-ñ.json"})
    void unsupportedNamesRejected(String name) throws Exception {
        Path input=directory("in"); Files.createFile(input.resolve(name));
        try(var s=HostSession.open(input,temp.resolve("out"))) { code("PATH-001",()->s.snapshot(deadline())); }
    }
    @Test void duplicateCaseRejected() throws Exception {
        Path input=directory("in"); Files.createDirectory(input.resolve("Textures"));
        Files.createDirectory(input.resolve("textures"));
        try(var s=HostSession.open(input,temp.resolve("out"))) { code("PATH-001",()->s.snapshot(deadline())); }
    }
    @Test void softAndHardAliasesRejected() throws Exception {
        Path input=directory("in"), other=Files.writeString(temp.resolve("fixture"),"inert");
        var alias=input.resolve("ordinary.json");Files.createSymbolicLink(alias,other);
        try(var s=HostSession.open(input,temp.resolve("out"))) { code("PATH-001",()->s.snapshot(deadline())); }
        Files.delete(alias);Files.createLink(alias,other);
        try(var s=HostSession.open(input,temp.resolve("out"))) { code("PATH-001",()->s.snapshot(deadline())); }
        assertEquals("inert",Files.readString(other));
    }
    @Test void specialFileNotRead() throws Exception {
        Path input=directory("in");
        var p=new ProcessBuilder("/usr/bin/mkfifo",input.resolve("data.png").toString()).start();
        assertTrue(p.waitFor(5,TimeUnit.SECONDS));assertEquals(0,p.exitValue());
        assertTimeoutPreemptively(Duration.ofSeconds(3),()->{
            try(var s=HostSession.open(input,temp.resolve("out"))) { code("PATH-001",()->s.snapshot(deadline())); }
        });
    }
    @Test void byteBudgetInclusiveAndBounded() throws Exception {
        Path input=directory("in");
        for(int i=0;i<16;i++) Files.write(input.resolve("f"+i+".png"),new byte[65536]);
        try(var s=HostSession.open(input,temp.resolve("out"))) {
            assertEquals(16,s.snapshot(deadline()).files().size());
            Files.write(input.resolve("extra.json"),new byte[]{1});
            code("LIMIT-001",()->s.snapshot(deadline()));
            Files.delete(input.resolve("extra.json"));
            Files.write(input.resolve("f0.png"),new byte[65537]);
            code("LIMIT-001",()->s.snapshot(deadline()));
        }
    }
    @Test void fileCountAndDirCount() throws Exception {
        Path input=directory("in");
        for(int i=0;i<32;i++) Files.createFile(input.resolve("f"+i+".json"));
        try(var s=HostSession.open(input,temp.resolve("out"))) {
            assertEquals(32,s.snapshot(deadline()).files().size());
            Files.createFile(input.resolve("extra.json")); code("LIMIT-001",()->s.snapshot(deadline()));
            Files.delete(input.resolve("extra.json"));
            for(int i=0;i<64;i++) Files.createDirectory(input.resolve("d"+i));
            assertEquals(32,s.snapshot(deadline()).files().size());
            Files.createDirectory(input.resolve("extra")); code("LIMIT-001",()->s.snapshot(deadline()));
        }
    }
    @Test void depthLimit() throws Exception {
        Path input=directory("in"), parent=input;
        for(int i=0;i<6;i++) parent=Files.createDirectory(parent.resolve("d"));
        try(var s=HostSession.open(input,temp.resolve("out"))) {
            assertTrue(s.snapshot(deadline()).files().isEmpty());
            Files.createFile(parent.resolve("extra.png")); code("LIMIT-001",()->s.snapshot(deadline()));
        }
    }
    @Test void overlapAndExistingDestPreemptUse() throws Exception {
        Path input=directory("in");
        code("PATH-001",()->HostSession.open(input,input.resolve("new")));
        var occupied=directory("out");Files.writeString(occupied.resolve("old"),"keep");
        code("OUTPUT-001",()->HostSession.open(input,occupied));
        assertEquals("keep",Files.readString(occupied.resolve("old")));
    }
    @Test void rootIdentityChangeIsNotAccepted() throws Exception {
        Path input=directory("in"),result=temp.resolve("out");
        try(var s=HostSession.open(input,result)) {
            Files.move(input,temp.resolve("old-input"));Files.createDirectory(input);
            code("PATH-001",()->s.snapshot(deadline()));
        }
        assertFalse(Files.exists(result));
    }
    @Test void outputParentIdentityChangeDoesNotPublish() throws Exception {
        Path input=directory("in"),parent=directory("parent"),result=parent.resolve("out");
        try(var s=HostSession.open(input,result)) {
            var w=s.workspace(false);Files.createFile(w.root().resolve("complete"));
            Files.move(parent,temp.resolve("original"));Files.createDirectory(parent);
            code("PATH-001",s::publish);
        }
        assertFalse(Files.exists(result));assertFalse(Files.exists(temp.resolve("original/out")));
    }
    @Test void failedAttemptLeavesSeparatePrivateReport() throws Exception {
        Path input=directory("in"),result=temp.resolve("out"),report;
        try(var s=HostSession.open(input,result)) {
            Files.createFile(s.workspace(false).root().resolve("partial"));
            report=s.failureDirectory();
            assertEquals(PosixFilePermissions.fromString("rwx------"),Files.getPosixFilePermissions(report));
            Files.writeString(report.resolve("report.json"),"{}");
        }
        assertFalse(Files.exists(result));assertEquals("{}",Files.readString(report.resolve("report.json")));
        try (var siblings=Files.list(temp)) {
            assertTrue(siblings.noneMatch(p->p.getFileName().toString().startsWith(".b2j-run-")));
        }
        try(var retry=HostSession.open(input,result)) {
            var fresh=retry.workspace(false);
            try(var entries=Files.list(fresh.root())) { assertEquals(0,entries.count()); }
            Files.writeString(fresh.root().resolve("complete"),"retry");
            sealAndReport(retry,fresh.root()); retry.publish();
        }
        assertEquals("retry",Files.readString(result.resolve("complete")));
        assertEquals("{}",Files.readString(report.resolve("report.json")));
    }
    @Test void twoWritersExactlyOneCompleteWinner() throws Exception {
        Path input=directory("in"),result=temp.resolve("out");
        try(var one=HostSession.open(input,result); var two=HostSession.open(input,result);
            var executor=Executors.newFixedThreadPool(2)) {
            var w1=one.workspace(false); var w2=two.workspace(false);
            assertNotEquals(w1.root(),w2.root());
            Files.writeString(w1.root().resolve("result"),"one");
            Files.writeString(w2.root().resolve("result"),"two");
            sealAndReport(one,w1.root());sealAndReport(two,w2.root());
            var gate=new CyclicBarrier(2);
            var first=executor.submit(()->race(gate,one)); var second=executor.submit(()->race(gate,two));
            var a=first.get(5,TimeUnit.SECONDS);var b=second.get(5,TimeUnit.SECONDS);
            assertEquals(Set.of("OK","OUTPUT-001"),Set.of(a,b));
            assertEquals(a.equals("OK")?"one":"two",Files.readString(result.resolve("result")));
            try(var children=Files.list(result)) { assertEquals(4,children.count()); }
        }
    }
    @Test void unsuitableCacheIsNeverFixedOrReused() throws Exception {
        Path in=directory("in"), result=temp.resolve("out");
        Path unsuitable=Files.writeString(temp.resolve(".b2j-cache-v1"),"keep");
        try(var s=HostSession.open(in,result)) {
            code("PATH-001",()->s.workspace(false));
            code("PATH-001",()->s.workspace(false));
        }
        assertEquals("keep",Files.readString(unsuitable));assertFalse(Files.exists(result));
    }
    @Test void verifiedReceiptMustStayUnchanged() throws Exception {
        Path input=directory("in"), result=temp.resolve("out");
        try(var s=HostSession.open(input,result)) {
            Path work=s.workspace(false).root(), name=work.resolve("j.jar");
            Files.writeString(name,"before"); code("JAR-001",s::publish);
            assertArrayEquals("before".getBytes(java.nio.charset.StandardCharsets.UTF_8),s.verifiedOutputs().get("j.jar"));
            reports(work); Files.writeString(name,"after"); code("JAR-001",s::publish);
        }
        assertFalse(Files.exists(result));
    }
    @Test void receiptRejectsUnreportedDirectoryAndFileAlias() throws Exception {
        Path input=directory("in"), result=temp.resolve("out");
        try(var s=HostSession.open(input,result)) {
            Path work=s.workspace(false).root(),empty=Files.createDirectory(work.resolve("empty"));
            code("JAR-001",s::verifiedOutputs); Files.delete(empty);
            Path regular=Files.writeString(temp.resolve("inert"),"regular");
            Files.createLink(work.resolve("alias.jar"),regular);code("JAR-001",s::verifiedOutputs);
        }
        assertFalse(Files.exists(result));
    }
    @Test void receiptRejectsGrowthInTreeAndBudget() throws Exception {
        Path input=directory("in"), result=temp.resolve("out");
        try(var s=HostSession.open(input,result)) {
            Path work=s.workspace(false).root(), large=work.resolve("big.jar");
            try(var f=new java.io.RandomAccessFile(large.toFile(),"rw")) { f.setLength(4L*1024*1024+1); }
            code("LIMIT-001",s::verifiedOutputs);Files.delete(large);
            Files.writeString(work.resolve("valid.jar"),"ok");
            s.verifiedOutputs();reports(work);Files.createFile(work.resolve("unexpected"));
            code("JAR-001",s::publish);
        }
        assertFalse(Files.exists(result));
    }
    @ParameterizedTest @ValueSource(strings={"depth","entries","total"})
    void verificationBudgetsAreNotCorruptReceipts(String budget) throws Exception {
        Path input=directory("input"), result=temp.resolve("result");
        try(var session=HostSession.open(input,result)) {
            Path work=session.workspace(false).root();
            switch(budget) {
                case "depth" -> {
                    Path parent=work;
                    for(int i=0;i<24;i++) parent=Files.createDirectory(parent.resolve("d"));
                    Files.createFile(parent.resolve("data"));
                }
                case "entries" -> {
                    for(int i=0;i<257;i++) Files.createFile(work.resolve("f"+i));
                }
                case "total" -> {
                    for(int i=0;i<5;i++) try(var file=new java.io.RandomAccessFile(work.resolve("data"+i).toFile(),"rw")) {
                        file.setLength(4L*1024*1024);
                    }
                }
                default -> throw new AssertionError(budget);
            }
            code("LIMIT-001",session::verifiedOutputs);
        }
        assertFalse(Files.exists(result));
    }

    private static String race(CyclicBarrier gate,HostSession s) throws Exception {
        gate.await(5,TimeUnit.SECONDS);
        try { s.publish(); return "OK"; } catch (HostFailure e) { return e.code(); }
    }
}
