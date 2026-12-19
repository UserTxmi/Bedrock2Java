package org.bedrock2java.e02.bedrock;

import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ViewDiscoveryTest {
    private static final Payload EMPTY = new Payload(new byte[0]);
    private static View view(Layout layout, String... paths) {
        Map<String, Payload> files = new HashMap<>();
        for (String path : paths) files.put(path, EMPTY);
        return new View(SCHEMA, layout, files);
    }
    private static ViewDiscovery.Discovery scan(View v) throws Exception { return ViewDiscovery.scan(v, new Budget()); }
    private static void rejects(String code, View v) {
        assertEquals(code, assertThrows(Fault.class, () -> scan(v)).code());
    }

    @Test void preservesLayoutSpellingsAndClassifiesRelativeToArbitraryWrappers() throws Exception {
        for (Layout layout : List.of(Layout.DIRECTORY, Layout.ZIP, Layout.MCADDON)) {
            var result = scan(view(layout, "Z/Q.McPaCk!/wrap/manifest.json", "Z/Q.McPaCk!/wrap/i.txt",
                "zeta/blue.mcpack!/manifest.json"));
            assertEquals(List.of("Z/Q.McPaCk!/wrap/i.txt", "Z/Q.McPaCk!/wrap/manifest.json",
                "zeta/blue.mcpack!/manifest.json"), result.leaves().stream().map(ViewDiscovery.Leaf::path).toList());
            assertEquals(List.of("i.txt", "manifest.json", "manifest.json"),
                result.leaves().stream().map(ViewDiscovery.Leaf::relative).toList());
            var loose = scan(view(layout, "outer/root/manifest.json", "outer/root/.config", "other/manifest.json"));
            assertEquals(3, loose.leaves().size());
        }
        assertEquals(List.of("manifest.json"), scan(view(Layout.MCPACK, "a/b/manifest.json")).leaves()
            .stream().map(ViewDiscovery.Leaf::relative).toList());
    }

    @Test void folderWithPackSuffixIsNotAnExpandedContainer() throws Exception {
        assertEquals("manifest.json", scan(view(Layout.DIRECTORY,"x.mcpack/manifest.json")).leaves().getFirst().relative());
    }

    @ParameterizedTest @ValueSource(strings = {"../manifest.json", "/manifest.json", "", "BP//manifest.json", "A./m",
        "p/ a", "p/b ", "x/CON .json", "prn", "a/COM1.js", "a:/file", "a\\b", "bad!name/file", "x.zip!/f", "x.mcpack!"})
    void invalidNamesAreNeverNormalized(String path) { rejects("PATH-001", view(Layout.DIRECTORY, path)); }

    @Test void foldedAliasAtLeafAndAncestorAndFileAgainstDirectory() {
        rejects("PATH-001", view(Layout.DIRECTORY, "a/i", "A/k"));
        rejects("PATH-001", view(Layout.DIRECTORY, "a/i", "a/I"));
        rejects("PATH-001", view(Layout.DIRECTORY, "a", "a/k"));
        rejects("PATH-001", view(Layout.DIRECTORY, "base.PACK!/x"));
        rejects("PATH-001", view(Layout.ZIP, "p.mcpack!/manifest.json", "p.mcpack/manifest.json"));
    }

    @Test void archivesAndManifestOwnership() {
        rejects("ARCHIVE-001", view(Layout.ZIP, "x.mcpack!/manifest.json", "manifest.json"));
        rejects("ARCHIVE-001", view(Layout.MCPACK, "x.mcpack!/manifest.json"));
        rejects("ARCHIVE-001", view(Layout.MCADDON, "x.mcpack!/y.mcpack!/manifest.json"));
        for (String name : List.of("x.ZiP", "x.McAdDoN", "x.McPACK"))
            rejects("ARCHIVE-001", view(Layout.DIRECTORY, "manifest.json", name));
        rejects("PACK-001", view(Layout.MCPACK, "x/manifest.json", "y/manifest.json"));
        rejects("PACK-001", view(Layout.ZIP, "manifest.json", "child/manifest.json"));
        rejects("PACK-001", view(Layout.ZIP, "x/manifest.json", "xy/file"));
        rejects("PACK-001", view(Layout.ZIP, "x.mcpack!/a/manifest.json", "x.mcpack!/b/manifest.json"));
        rejects("PACK-001", view(Layout.ZIP, "x.mcpack!/a", "y.mcpack!/manifest.json"));
        rejects("PACK-001", view(Layout.DIRECTORY));
        rejects("PACK-001", view(Layout.DIRECTORY, "Manifest.json"));
    }

    @Test void schemaAndTransportAreValidatedFirst() {
        rejects("CONTRACT-001", null);
        rejects("CONTRACT-001", new View("inspect/v2", Layout.ZIP, Map.of()));
        rejects("CONTRACT-001", new View(SCHEMA, null, Map.of()));
    }

    @Test void allSizeBudgetsUseMetadataEvenForReusedPayloads() throws Exception {
        var big = new Payload(new byte[MAX_FILE]);
        var files = new HashMap<String,Payload>();
        files.put("manifest.json", EMPTY);
        for (int i=0; i<8; i++) files.put("f"+i,big);
        assertEquals(9,scan(new View(SCHEMA,Layout.ZIP,files)).leaves().size());
        files.put("extra",new Payload(new byte[1]));
        rejects("LIMIT-001",new View(SCHEMA,Layout.ZIP,files));
        rejects("LIMIT-001",new View(SCHEMA,Layout.ZIP,Map.of("manifest.json",new Payload(new byte[MAX_FILE+1]))));
    }

    @Test void memberDirectoryPackAndPathLimits() throws Exception {
        var files = new HashMap<String,Payload>();
        IntStream.range(0,2048).forEach(i->files.put("x.mcpack!/"+i,EMPTY));
        rejects("LIMIT-001",new View(SCHEMA,Layout.ZIP,files)); // include the hidden container member
        files.clear();
        IntStream.range(0,1025).forEach(i->files.put("a"+i+"/b/"+i,EMPTY));
        rejects("LIMIT-001",new View(SCHEMA,Layout.ZIP,files));
        files.clear();
        IntStream.range(0,33).forEach(i->files.put("x"+i+".mcpack!/manifest.json",EMPTY));
        rejects("LIMIT-001",new View(SCHEMA,Layout.ZIP,files));
        files.clear();
        IntStream.range(0,33).forEach(i->files.put("p"+i+"/manifest.json",EMPTY));
        rejects("LIMIT-001",new View(SCHEMA,Layout.ZIP,files));
        rejects("LIMIT-001",view(Layout.ZIP,"a/".repeat(12)+"manifest.json"));
        rejects("LIMIT-001",view(Layout.ZIP,("a".repeat(62)+"/").repeat(4)+"manifest.json"));
        assertEquals(1,scan(view(Layout.ZIP,"a/".repeat(11)+"manifest.json")).leaves().size());
    }

    @Test void budgetInterruptsAndDeadline() throws Exception {
        var time=new AtomicLong(5);
        var budget=new Budget(time::get);
        budget.tokens(1_048_576);
        assertEquals("LIMIT-001",assertThrows(Fault.class,()->budget.tokens(1)).code());
        budget.definitions(4096);
        assertEquals("LIMIT-001",assertThrows(Fault.class,()->budget.definitions(1)).code());
        time.addAndGet(30_000_000_000L);
        assertEquals("LIMIT-001",assertThrows(Fault.class,budget::check).code());
        Thread.currentThread().interrupt();
        try { assertThrows(InterruptedException.class,budget::check); }
        finally { Thread.interrupted(); }
    }
}
