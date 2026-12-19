import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.ServiceLoader;
import org.bedrock2java.e01.Ports;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Test-only caller. The Analyzer itself receives immutable bytes, not this stdin or an oracle path. */
public final class SnapshotProbe {
    public static void main(String[] args) throws Exception {
        for(String unavailable : args) {
            try(var stream=Files.newInputStream(Path.of(unavailable))) {
                throw new AssertionError("Host input/oracle visible in confined run");
            } catch(NoSuchFileException expected) { /* test-only negative precondition */ }
        }
        try { Class.forName("org.bedrock2java.e01.Vectors"); throw new AssertionError("Test API leaked"); }
        catch (ClassNotFoundException expected) { /* production classpath only */ }
        var in=new DataInputStream(System.in);
        var mode=Ports.Mode.valueOf(in.readUTF()); int n=in.readInt();
        if (n<0 || n>32) throw new AssertionError("Bad probe count");
        var files=new HashMap<String,Ports.Bytes>();
        for(int i=0;i<n;i++){
            String name=in.readUTF();int size=in.readInt();
            if(size<0 || size>65536)throw new AssertionError("Bad probe size");
            byte[] value=in.readNBytes(size);if(value.length!=size)throw new AssertionError("Truncated probe");
            files.put(name,new Ports.Bytes(value));
        }
        var service=ServiceLoader.load(Ports.Analyzer.class).findFirst().orElseThrow();
        var result=service.analyze(new Ports.Snapshot(files),mode);
        var enc=Base64.getEncoder();
        if(result instanceof Ports.Ready r){
            var p=r.plan();
            System.out.printf("OK\t%d\t%s\t%s\t%s\t%s\t%d\t%s\t%s\t%s\t%s\t%s%n",
                    p.schema(),p.pack(),p.modId(),p.item().id(),enc.encodeToString(p.item().name().getBytes(UTF_8)),
                    p.item().stack(),p.origin().itemSource(),p.origin().iconSource(),p.origin().textureKey(),
                    p.pngSha256(),enc.encodeToString(p.png().data()));
        } else {
            var f=result.findings().getFirst();
            System.out.printf("NO\t%s\t%s\t%s%n",f.code(),f.item(),f.source());
        }
    }
}
