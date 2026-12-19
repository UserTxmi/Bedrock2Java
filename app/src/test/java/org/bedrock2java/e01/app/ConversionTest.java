package org.bedrock2java.e01.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.bedrock2java.e01.Ports.*;
import org.bedrock2java.e01.Vectors;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

final class ConversionTest {
    @TempDir Path tmp;
    private final List<String> args = List.of("convert","--input","assets","--output","out");
    private final List<RunReport> recorded = new ArrayList<>();
    private final AtomicInteger opens = new AtomicInteger();
    private int published;
    private Snapshot missing;
    private Plan ruby;
    private Conversion app;
    @BeforeEach void prepare() throws IOException {
        missing=Vectors.input("missing");ruby=Vectors.plan("ruby");
        app = new Conversion((in,out) -> {
            opens.incrementAndGet();
            return new Boundaries.Session() {
                public Snapshot snapshot(long until) { return missing; }
                public Workspace workspace(boolean offline) { return new Workspace(tmp.resolve("work"),tmp.resolve("cache"),offline); }
                public Path failureDirectory() { return tmp; }
                public void publish() { published++; }
                public void close() {}
            };
        }, (p,b,w,s) -> {}, (path, report) -> recorded.add(report), new PrintStream(OutputStream.nullOutputStream()));
    }
    private static Finding finding(String code, Severity s, Fidelity f, String pointer) {
        return new Finding(code,s,"b2j_test:ruby","BP/items/probe.json",pointer,f,"causa","impacto","acción","remedio");
    }
    private Ready ready(Finding... extra) {
        var findings = new ArrayList<Finding>();
        for (var ptr : List.of("/minecraft:item/description/identifier", "/minecraft:item/components/minecraft:display_name/value",
                "/minecraft:item/components/minecraft:max_stack_size", "/minecraft:item/components/minecraft:icon/textures/default"))
            findings.add(new Finding("MAP-001", Severity.INFO, ruby.item().id(), ruby.origin().itemSource(), ptr,
                    Fidelity.EXACT, "origen", "preservado", "convertir", ""));
        findings.addAll(List.of(extra));
        return new Ready(ruby, findings);
    }
    @Test void incompleteProviderCannotClaimSuccessfulAnalysis() {
        assertEquals(1,app.run(args,(s,m)->new Ready(ruby,List.of()),(p,w)->fail()));
        assertEquals("ANALYSIS-001",recorded.getFirst().code());
    }
    @Test void usageAndHelpNeverOpenHost() {
        for (var arg : List.of(List.of("convert","--input","x","--output","y","--offline","--offline"),
                List.of("convert","--input","@args","--output","y"),List.of("other"),List.of("--bogus"))) {
            assertEquals(64,app.run(arg,null,null));
        }
        assertEquals(0,app.run(List.of("--help"),null,null));
        assertEquals(1,app.run(args,null,null));
        assertEquals(0,opens.get());
    }
    @Test void missingCallsAnalyzerOnceAndNeverBackend() {
        var count = new AtomicInteger();
        assertEquals(2,app.run(args,(s,m)-> {
            count.incrementAndGet(); assertEquals(missing,s);assertEquals(Mode.STRICT,m);
            return new Rejected(List.of(finding("TEXTURE-001",Severity.ERROR,Fidelity.INVALID,"minecraft:icon")));
        },(p,w)->fail("backend on rejection")));
        assertEquals(1,count.get());assertEquals(0,published);
        assertEquals("REJECTED",recorded.getFirst().status()); assertNull(recorded.getFirst().jar());
    }
    @Test void forwardsModeOfflineAndCoversLossAndLateFailure() {
        var opt=new ArrayList<>(args); opt.addAll(List.of("--mode","permissive","--offline"));
        Plan plan=ruby;
        var loss=finding("LOSS-001",Severity.WARNING,Fidelity.PARTIAL,"/minecraft:item/components/minecraft:glint");
        Analyzer accepted=(s,m)->{assertEquals(Mode.PERMISSIVE,m);return ready(loss);};
        assertEquals(0,app.run(opt,accepted,(p,w)->{assertTrue(w.offline());assertSame(plan,p);
            return new Built("mod/synthetic.jar",Map.of(),Map.of(),1);}));
        assertEquals(1,published);assertEquals("PARTIAL",recorded.getFirst().status());
        assertEquals(1,app.run(opt,accepted,(p,w)->new Failed("BUILD-001","late","repair",true)));
        assertEquals(1,published);assertEquals(List.of(Evidence.ANALYZED,Evidence.GENERATED),recorded.getLast().evidence());
    }
    @Test void strictLossAndInterruptNeverPublish() {
        var loss=finding("LOSS-001",Severity.WARNING,Fidelity.PARTIAL,"/minecraft:item/components/minecraft:glint");
        assertEquals(1,app.run(args,(s,m)->ready(loss),(p,w)->fail()));
        try {
            assertEquals(130,app.run(args,(s,m)->ready(),(p,w)->{throw new InterruptedException();}));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
        assertEquals(0,published);
    }
}
