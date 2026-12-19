import static java.nio.charset.StandardCharsets.UTF_8;
import static org.bedrock2java.inspect.Inspection.*;

import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

/** Test caller for an isolated direct Reader invocation. No local fixture is on its classpath. */
public final class InventoryProbe {
    private static void require(boolean value) { if (!value) throw new AssertionError("Evidence mismatch"); }
    public static void main(String[] args) throws Exception {
        try (var ignored = Files.newInputStream(Path.of(args[0]))) {
            throw new AssertionError("Tracked checkout visible");
        } catch (NoSuchFileException expected) {}
        try { Class.forName("org.bedrock2java.inspect.Samples"); throw new AssertionError("Test oracle visible"); }
        catch (ClassNotFoundException expected) {}
        var providers = ServiceLoader.load(Reader.class).stream().toList();
        require(providers.size() == 1);
        Reader reader = providers.getFirst().get();
        var manifest = new Payload("""
            {"format_version":2,"header":{"name":"runtime.name","uuid":"12222222-0000-4000-8000-000000000001",
            "version":[2,0,0]},"modules":[{"type":"data","uuid":"32222222-0000-4000-8000-000000000003",
            "version":[1,2,3]}],"dependencies":[{"module_name":"@example/inert","version":"beta.x"}]}
            """.getBytes(UTF_8));
        var data = new Payload("""
            {"minecraft:geometry":[{"description":{"identifier":"geometry.first"}},
            {"description":{"identifier":"geometry.second"}}]}
            """.getBytes(UTF_8));
        var hex = HexFormat.of();
        var hash = hex.formatHex(MessageDigest.getInstance("SHA-256").digest(data.data()));
        for (Layout layout : Layout.values()) {
            String root = switch (layout) {
                case DIRECTORY -> "packs/level-one/";
                case ZIP -> "a/bundle.MCPACK!/";
                case MCADDON -> "box/bundle.mcpack!/inner/";
                case MCPACK -> "";
            };
            String man = root + "manifest.json", geo = root + "models/demo.json";
            Inventory result = reader.read(new View(SCHEMA,layout,Map.of(man,manifest,geo,data)));
            require(result.layout()==layout && result.schema().equals(SCHEMA));
            require(result.packs().size()==1 && result.files().size()==2);
            var pack = result.packs().getFirst();
            require(pack.manifest().equals(man) && pack.version().equals(new Version(2,0,0)));
            require(pack.dependencies().equals(List.of(new Need("",null,"@example/inert","beta.x"))));
            require(result.files().getLast().equals(new Entry(geo,data.size(),hash,Family.GEOMETRY,List.of(
                new Definition("geometry.first","/minecraft:geometry/0/description/identifier"),
                new Definition("geometry.second","/minecraft:geometry/1/description/identifier")))));
            System.out.println("PASS " + layout);
        }
        IsolatedExchange.run(reader);
        // The test process measures its own Linux peak; JVM heap limit is not an RSS limit.
        System.out.println(Files.readAllLines(Path.of("/proc/self/status")).stream()
                .filter(line -> line.startsWith("VmHWM:")).findFirst().orElseThrow());
    }
}
