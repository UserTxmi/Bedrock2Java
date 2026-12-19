package org.bedrock2java.e01.adapter;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.List;

/** A data-only deterministic source for concurrent writer tests, never used by the real Backend. */
public final class ResolverProcess {
    static final byte[] DATA="independent cache fixture\n".getBytes(StandardCharsets.US_ASCII);
    static final URI URI_FIXTURE=URI.create("https://maven.fabricmc.net/net/fabricmc/local-test.pom");
    static ArtifactCatalog catalog() {
        return new ArtifactCatalog(List.of(new ArtifactCatalog.Pin("fixture",DATA.length,
                "79d08f580de451e49a71ed61358c55d7cd2fa4b799f26a31f3dde07204100b36",URI_FIXTURE)));
    }
    static Budget budget() { return new Budget(Duration.ofSeconds(30)); }
    public static void main(String[] args) throws Exception {
        Path tmp=Path.of(args[0]),cache=tmp.resolve("cache");
        Files.createFile(tmp.resolve("ready-"+args[1]));
        var timeout=budget();
        while (!Files.exists(tmp.resolve("go"))) { timeout.check(); Thread.sleep(20); }
        var s=ArtifactStore.prepare(cache,catalog(),false,(pin,out,b)->{
            Files.writeString(tmp.resolve("calls"),"fetch\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);
            Thread.sleep(200); out.write(DATA);
        },timeout);
        System.out.println(s.downloaded()?"COLD":"WARM");
    }
}
