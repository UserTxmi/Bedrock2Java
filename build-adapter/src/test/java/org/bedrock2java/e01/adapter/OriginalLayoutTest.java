package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class OriginalLayoutTest {
    @TempDir Path tmp;
    ArtifactCatalog catalog; ArtifactStore.Snapshot snapshot;
    static Budget time(){return new Budget(Duration.ofSeconds(10));}
    static byte[] data(String id){return ("inert:"+id).getBytes(StandardCharsets.US_ASCII);}
    static ArtifactCatalog.Pin pin(String id,String url){
        byte[] b=data(id);
        return new ArtifactCatalog.Pin(id,b.length,VerifiedCache.hex(VerifiedCache.digest().digest(b)),URI.create(url));
    }
    @BeforeEach void fixtures() throws Exception {
        String p="https://piston-data.mojang.com/v1/objects/"+"a".repeat(40)+"/";
        catalog=new ArtifactCatalog(List.of(
                pin("gradle-dist","https://github.com/gradle/gradle-distributions/releases/download/v9.8.2/gradle-9.8.2-bin.zip"),
                pin("mc-version",OriginalLayout.VERSION_URL),pin("mc-client",p+"client.jar"),pin("mc-server",p+"server.jar"),
                pin("fabric-pom","https://maven.fabricmc.net/net/fabricmc/example/1/example-1.pom"),
                pin("fabric-jar","https://maven.fabricmc.net/net/fabricmc/example/1/example-1.jar")));
        Path cache=Files.createDirectory(tmp.resolve("raw"),PrivatePaths.PRIVATE);
        snapshot=ArtifactStore.prepare(cache,catalog,false,(s,out,budget)->out.write(data(s.id())),time());
    }
    Path scratch(String name) throws Exception {return Files.createDirectory(tmp.resolve(name),PrivatePaths.PRIVATE);}
    @AfterEach void thawAndRemoveOwnedTrees() throws Exception {
        for(String name:List.of("one","two")) if(Files.exists(tmp.resolve(name))) PrivatePaths.removeOwnTemporary(tmp.resolve(name));
    }
    @Test void independentFreshHomesNoImportedGradleMetadata() throws Exception {
        var a=OriginalLayout.materialize(catalog,snapshot,scratch("one"),time());
        var b=OriginalLayout.materialize(catalog,snapshot,scratch("two"),time());
        assertNotEquals(a.home(),b.home()); assertEquals(a.manifest(),b.manifest()); assertEquals(6,a.files());
        assertFalse(Files.exists(a.home().resolve("caches/modules-2")));
        Path dist=a.home().resolve(VerifiedCache.DIST_DIR).resolve(VerifiedCache.DIST);
        assertArrayEquals(data("gradle-dist"),Files.readAllBytes(dist));
        assertEquals("minecraft_info_e19c6104.json",OriginalLayout.VERSION_FILE);
        for (String[] entry:List.of(new String[]{"mc-version",OriginalLayout.VERSION_FILE},
                new String[]{"mc-client","minecraft-client.jar"},new String[]{"mc-server","minecraft-server.jar"}))
            assertArrayEquals(data(entry[0]),Files.readAllBytes(a.home().resolve("caches/fabric-loom/26.3").resolve(entry[1])));
        var jar=a.repository().resolve("net/fabricmc/example/1/example-1.jar");
        assertArrayEquals(data("fabric-jar"),Files.readAllBytes(jar));
        assertEquals("r--------",PosixFilePermissions.toString(Files.getPosixFilePermissions(jar)));
        assertEquals("r-x------",PosixFilePermissions.toString(Files.getPosixFilePermissions(jar.getParent())));
        assertFalse(Files.isSameFile(jar,snapshot.directory().resolve("fabric-jar")));
        assertThrows(BuildStop.class,()->QualifiedControl.require(catalog,a)); // observed files never qualify
    }
    @Test void missingInputRollsBackNewDestinationPreservingOtherState() throws Exception {
        Files.delete(snapshot.directory().resolve("mc-server"));
        Path dest=scratch("one"); Files.writeString(dest.resolve("mark"),"prior");
        assertEquals("CACHE-001",assertThrows(BuildStop.class,()->OriginalLayout.materialize(catalog,snapshot,dest,time())).code);
        assertFalse(Files.exists(dest.resolve("originals"))); assertEquals("prior",Files.readString(dest.resolve("mark")));
    }
    @Test void equalLengthChangedInputIsRejectedAndNotRepaired() throws Exception {
        Path input=snapshot.directory().resolve("fabric-jar"); var altered=new byte[data("fabric-jar").length];
        Files.write(input,altered);
        Path dest=scratch("one");
        assertThrows(BuildStop.class,()->OriginalLayout.materialize(catalog,snapshot,dest,time()));
        assertArrayEquals(altered,Files.readAllBytes(input)); assertFalse(Files.exists(dest.resolve("originals")));
    }
    @Test void occupiedDestinationIsNeverReplaced() throws Exception {
        Path dest=scratch("one"); var dir=Files.createDirectory(dest.resolve("originals"));
        Files.writeString(dir.resolve("existing"),"old");
        assertThrows(FileAlreadyExistsException.class,()->OriginalLayout.materialize(catalog,snapshot,dest,time()));
        assertEquals("old",Files.readString(dir.resolve("existing")));
    }
    @Test void deadlineAndCancellationWillNotPublish() throws Exception {
        Path one=scratch("one"),two=scratch("two");
        assertThrows(BuildStop.class,()->OriginalLayout.materialize(catalog,snapshot,one,new Budget(Duration.ZERO)));
        Thread.currentThread().interrupt();
        assertThrows(InterruptedException.class,()->OriginalLayout.materialize(catalog,snapshot,two,time()));
        assertFalse(Files.exists(one.resolve("originals"))); assertFalse(Files.exists(two.resolve("originals")));
    }
    @Test void conflictingPublishedOriginsCannotOccupyOneMavenPath() {
        var entries=new ArrayList<>(catalog.pins());
        entries.add(pin("different-bytes","https://libraries.minecraft.net/net/fabricmc/example/1/example-1.jar"));
        assertThrows(BuildStop.class,()->OriginalLayout.recipe(new ArtifactCatalog(entries)));
    }
}
