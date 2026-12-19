package org.bedrock2java.e01.host;

import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.bedrock2java.e01.Ports;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ProcessProbeTest {
    @TempDir Path tmp;
    private static Process spawn(String os,List<String> args,Path capture) throws Exception {
        return spawn(os,args,capture,false);
    }
    private static Process spawn(String os,List<String> args,Path capture,boolean denyNative) throws Exception {
        var classes=List.of(PublisherWorker.class,HostSession.class,Ports.class);
        List<String> entries=new ArrayList<>();
        for(Class<?> c:classes)
            entries.add(Path.of(c.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        var cmd=new ArrayList<>(List.of(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                denyNative?"--illegal-native-access=deny":"--enable-native-access=ALL-UNNAMED"));
        if (os!=null) cmd.add("-Dos.name="+os);
        cmd.addAll(List.of("-cp",String.join(File.pathSeparator,entries),PublisherWorker.class.getName()));
        cmd.addAll(args);
        return new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD)
                .redirectOutput(capture.toFile()).start();
    }
    @Test @EnabledOnOs(OS.LINUX) void realIndependentWriters() throws Exception {
        Files.createDirectory(tmp.resolve("input"));
        Path a=tmp.resolve("a.log"),b=tmp.resolve("b.log");
        Process p=spawn(null,List.of(tmp.toString(),"a"),a);
        Process q=null;
        try {
            q=spawn(null,List.of(tmp.toString(),"b"),b);
            assertNotEquals(p.pid(),q.pid());
            long deadline=System.nanoTime()+10_000_000_000L;
            while(!(Files.exists(tmp.resolve("ready-a")) && Files.exists(tmp.resolve("ready-b")))) {
                assertTrue(p.isAlive() && q.isAlive() && System.nanoTime()-deadline<0,"two JVMs reached barrier");
                Thread.sleep(8);
            }
            Files.createFile(tmp.resolve("go"));
            assertTrue(p.waitFor(10,TimeUnit.SECONDS) && q.waitFor(10,TimeUnit.SECONDS));
            assertEquals(0,p.exitValue());assertEquals(0,q.exitValue());
            String x=Files.readString(a).strip(),y=Files.readString(b).strip();
            assertEquals(Set.of("WIN","OUTPUT-001"),new HashSet<>(List.of(x,y)));
            String winner="WIN".equals(x)?"a":"b";
            for(String n:List.of("owner","report.json","report.html","conversion.log"))
                assertEquals(winner,Files.readString(tmp.resolve("out").resolve(n)));
            try(var children=Files.list(tmp)) {
                assertTrue(children.noneMatch(c->c.getFileName().toString().startsWith(".b2j-run-")));
            }
        } finally {
            if (p.isAlive()) p.destroyForcibly().waitFor();
            if (q!=null && q.isAlive()) q.destroyForcibly().waitFor();
        }
    }
    @Test @EnabledOnOs(OS.LINUX) void unsupportedPlatformPrecedesPathChecks_simulatedOnly() throws Exception {
        Path capture=tmp.resolve("policy.log");
        var p=spawn("Windows 11",List.of(),capture);
        try {
            assertTrue(p.waitFor(10,TimeUnit.SECONDS));
            assertEquals(0,p.exitValue());assertEquals("HOST-001",Files.readString(capture).strip());
        } finally { if (p.isAlive()) p.destroyForcibly().waitFor(); }
    }
    @Test @EnabledOnOs(OS.LINUX) void deniedNativeAccessDoesNotDegrade() throws Exception {
        Path capture=tmp.resolve("policy.log");
        var p=spawn(null,List.of(),capture,true);
        try {
            assertTrue(p.waitFor(10,TimeUnit.SECONDS));
            assertEquals(0,p.exitValue());assertEquals("HOST-001",Files.readString(capture).strip());
        } finally { if (p.isAlive()) p.destroyForcibly().waitFor(); }
    }
    @Test @EnabledOnOs(OS.LINUX) void virtualInputStoreIsNotAuthorized() throws Exception {
        var fs=new LinuxFs();
        try(var slash=fs.root();var proc=fs.child(slash,"proc",false)) {
            HostSessionTest.code("HOST-001",proc::requireLocalStore);
        }
    }
    @Test @EnabledOnOs(OS.WINDOWS) void nativeWindowsFailsBeforeOperatorPaths() {
        HostSessionTest.code("HOST-001",()->HostSession.open(null,null));
    }
}
