package org.bedrock2java.e01.app;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.e01.app.testing.ControlAnalyzer;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.bedrock2java.e01.Ports.*;
import static org.junit.jupiter.api.Assertions.*;

class GuidanceR1Test {
    @TempDir Path work;
    @org.junit.jupiter.api.Test void unavailableLocalInspectionStorageIsNotACorruptedJar() {
        var e=assertThrows(Boundaries.Failure.class,()->ArchiveReceipt.check(new byte[0],Map.of(),null,null,work.resolve("absent")));
        assertEquals("IO-001",e.code()); assertFalse(e.getMessage().contains(work.toString()));
    }

    @ParameterizedTest @CsvSource({
        "ANALYSIS,LIMIT-001,análisis", "BUILD,LIMIT-001,compilación", "VERIFICATION,LIMIT-001,verificación",
        "BUILD,BUILD-001,compilación", "VERIFICATION,JAR-001,recibo"
    })
    void usesActualCallPhaseEvenWithTheSameBudgetCode(String phase,String code,String spanish) throws Exception {
        var calls=new AtomicInteger();
        var snapshot=Vectors.input("lima");
        var err=new ByteArrayOutputStream();
        var session=new Boundaries.Session() {
            public Snapshot snapshot(long deadline) throws IOException {
                if(phase.equals("ANALYSIS")) throw new Boundaries.Failure(code);
                return snapshot;
            }
            public Workspace workspace(boolean offline) { return new Workspace(work.resolve("job"),work.resolve("cache"),offline); }
            public Path failureDirectory() { return work; }
            public void publish() { fail("No publication after a failed step"); }
            public void close() {}
        };
        var app=new Conversion((in,out)->session,(p,b,w,s)->{throw new Boundaries.Failure(code);},Reports::write,new PrintStream(err));
        int exit=app.run(List.of("convert","--input","input","--output","new"),new ControlAnalyzer(),(p,w)->{
            calls.incrementAndGet();
            if(phase.equals("BUILD")) return new Failed(code,"Operación detenida.","Revisar.",false);
            return new Built("mod/synthetic.jar",Map.of(),Map.of(),0);
        });
        assertEquals(1,exit);
        assertEquals(phase.equals("ANALYSIS")?0:1,calls.get());
        var json=Receipts.JSON.readTree(Files.readAllBytes(work.resolve("report.json")));
        assertEquals(code,json.path("code").asText());
        assertEquals(phase,json.path("phase").asText());
        for (var message:List.of(Files.readString(work.resolve("report.html")),Files.readString(work.resolve("conversion.log")),
                err.toString(StandardCharsets.UTF_8))) {
            assertTrue(message.contains(code) && message.contains(spanish));
            if(!phase.equals("ANALYSIS")) assertFalse(message.contains("durante el análisis"));
        }
    }
}
