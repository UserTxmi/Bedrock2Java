package org.bedrock2java.e01.host;

import java.nio.file.*;

/** A cooperating writer used only by the ordinary cross-process publication test. */
public final class PublisherWorker {
    public static void main(String[] args) throws Exception {
        if (args.length==0) {
            try (var unused=HostSession.open(null,null)) { throw new AssertionError("gate did not reject"); }
            catch (HostFailure f) { System.out.println(f.code()); return; }
        }
        Path root=Path.of(args[0]);
        String id=args[1];
        try(var s=HostSession.open(root.resolve("input"),root.resolve("out"))) {
            Path work=s.workspace(false).root();
            Files.writeString(work.resolve("owner"),id); s.verifiedOutputs();
            for(String n:OutputCapture.REPORTS) Files.writeString(work.resolve(n),id);
            Files.createFile(root.resolve("ready-"+id));
            long deadline=System.nanoTime()+15_000_000_000L;
            while (!Files.exists(root.resolve("go"))) {
                if (System.nanoTime()-deadline>=0) throw new AssertionError("barrier timeout");
                Thread.sleep(8);
            }
            try { s.publish(); System.out.println("WIN"); }
            catch(HostFailure e) { System.out.println(e.code()); }
        }
    }
}
