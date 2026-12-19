package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.bedrock2java.e01.Vectors;
import org.bedrock2java.fabric.FabricProject;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ExternalEditableTest {
    @TempDir Path temp;
    Path original;
    @BeforeEach void emit() throws Exception {
        original=temp.resolve("original");
        FabricProject.emit(Vectors.plan("lima"),original); // Only initial publication of test data.
    }
    @Test void threeCleanTreesOnlyOneSourceOperandDiffers() throws Exception {
        var same=temp.resolve("unchanged"); var edit=temp.resolve("edited");
        EditableLimaEvidence.exportPair(original,same,edit);
        var source=ExternalEditable.inspect(same);
        assertEquals(14,source.manifest().size());
        assertEquals(source,ExternalEditable.inspect(original));
        assertNotEquals(source.manifest().get(source.javaFile()),ExternalEditable.inspect(edit).manifest().get(source.javaFile()));
        Files.writeString(edit.resolve("README.md"),"another edit",StandardOpenOption.APPEND);
        assertThrows(IOException.class,()->EditableLimaEvidence.verifyOnlyStackChange(original,same,edit));
    }
    @Test void externalBuildScriptIsNotAnOperatorInput() throws Exception {
        Files.writeString(original.resolve("build.gradle"),"// unreviewed",StandardOpenOption.APPEND);
        Path out=dir("out"),cache=dir("cache");
        assertThrows(IOException.class,()->ExternalEditable.run(original,out,cache,false));
        try(var a=Files.list(out);var b=Files.list(cache)){ assertEquals(0,a.count()); assertEquals(0,b.count());}
    }
    @Test void changedWrapperPropertyOrExtraFileIsRejected() throws Exception {
        var path=original.resolve("gradle/wrapper/gradle-wrapper.properties"); byte[] before=Files.readAllBytes(path);
        Files.writeString(path,"# changed",StandardOpenOption.APPEND);
        assertThrows(IOException.class,()->ExternalEditable.inspect(original));
        Files.write(path,before); Files.writeString(original.resolve("extra.gradle"),"// extra");
        assertThrows(IOException.class,()->ExternalEditable.inspect(original));
    }
    @Test void preservePriorOutputAndFailClosedOnAbsentOfflineData() throws Exception {
        Path cache=dir("cache"),out=dir("out"),mark=out.resolve("preserve");
        var input=ExternalEditable.inspect(original); Files.writeString(mark,"prior");
        assertThrows(IOException.class,()->ExternalEditable.run(original,out,cache,false));
        assertEquals("prior",Files.readString(mark)); Files.delete(mark);
        assertEquals("CACHE-001",assertThrows(BuildStop.class,()->ExternalEditable.run(original,out,cache,false)).code);
        assertEquals(input,ExternalEditable.inspect(original));
        try(var a=Files.list(out);var b=Files.list(cache)){ assertEquals(0,a.count()); assertEquals(0,b.count());}
    }
    @Test void stageExternalCopyUsesOriginalRecipeAndNeverRewritesSource() throws Exception {
        var same=temp.resolve("same"); var edit=temp.resolve("edit");
        EditableLimaEvidence.exportPair(original,same,edit);
        var id=ExternalEditable.inspect(edit);
        Path staged=IsolatedLoom.stage(edit,ArtifactCatalog.bundled(),dir("private-stage"),new Budget(Duration.ofSeconds(10)));
        String stage=Files.readString(staged.resolve("build.gradle"));
        assertTrue(stage.startsWith(Files.readString(edit.resolve("build.gradle"))));
        assertTrue(stage.contains("customMinecraftMetadata.set('"+OriginalLayout.VERSION_URL+"')"));
        assertTrue(stage.contains("url = uri('/repository')"));
        assertEquals(-1L,Files.mismatch(edit.resolve(id.javaFile()),staged.resolve(id.javaFile())));
        EditableLimaEvidence.verifyOnlyStackChange(original,same,edit);
    }
    private Path dir(String name) throws IOException {return Files.createDirectory(temp.resolve(name),PrivatePaths.PRIVATE);}
}
