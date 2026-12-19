package org.bedrock2java.e01;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.UUID;
import static org.bedrock2java.e01.Ports.*;

/** Trusted test corpus only. Never use this reader with user input. */
public final class Vectors {
    public static final Path ROOT = Path.of(System.getProperty("e01.root"));
    private Vectors() {}

    public static Snapshot input(String key) throws IOException {
        var base = ROOT.resolve("examples").resolve(key);
        var files = new HashMap<String, Bytes>();
        try (var paths = Files.walk(base)) {
            for (var path : paths.filter(Files::isRegularFile).toList()) {
                String name = base.relativize(path).toString().replace('\\', '/');
                files.put(name, new Bytes(Files.readAllBytes(path)));
            }
        }
        return new Snapshot(files);
    }

    public static Plan plan(String key) throws IOException {
        var base = ROOT.resolve("vectors").resolve(key);
        var node = new ObjectMapper().readTree(Files.readAllBytes(base.resolve("plan.json")));
        var item = new Item(node.required("id").textValue(), node.required("name").textValue(),
                node.required("stack").intValue());
        var origin = new Origin(node.required("itemSource").textValue(), node.required("iconSource").textValue(),
                node.required("textureKey").textValue());
        return new Plan(node.required("schema").intValue(), UUID.fromString(node.required("pack").textValue()),
                node.required("modId").textValue(), item, origin, new Bytes(Files.readAllBytes(base.resolve("icon.png"))),
                node.required("pngSha256").textValue());
    }
}
