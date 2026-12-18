package dev.bedrock2java.emitter;

import com.fasterxml.jackson.core.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.*;

/** Owns a new directory only; output, including the wrapper, never executes during emission. */
final class Project {
    private static final List<String> TEMPLATE = List.of("build.gradle", "settings.gradle",
        "gradle.properties", "gradlew", "gradlew.bat", "gradle/wrapper/gradle-wrapper.jar",
        "gradle/wrapper/gradle-wrapper.properties", "LICENSE.txt", "THIRD-PARTY.txt");
    private static final String RES = "src/main/resources/";
    private static final JsonFactory JSON = new JsonFactory();

    static Map<String, byte[]> plan(Payload item) throws IOException {
        var files = new LinkedHashMap<String, byte[]>();
        for (String entry : TEMPLATE) {
            try (var in = Project.class.getResourceAsStream("/template/" + entry)) {
                Payload.check(in != null, "trusted build template missing");
                files.put(entry, in.readAllBytes());
            }
        }
        var asset = RES + "assets/" + item.namespace() + "/";
        var reference = item.namespace() + ":item/" + item.path();
        var key = "item." + item.namespace() + "." + item.path().replace('/', '.');
        var source = "src/main/java/" + JavaEmitter.PACKAGE.replace('.', '/') + "/" + JavaEmitter.CLASS + ".java";
        text(files, source, JavaEmitter.render(item));
        text(files, RES + "fabric.mod.json", """
            {
              "schemaVersion": 1, "id": "b2j_probe", "version": "0.0.1",
              "name": "Bedrock2Java synthetic item probe", "license": "Apache-2.0", "environment": "*",
              "entrypoints": {"main": ["org.bedrock2java.probe.ProbeMod"]},
              "depends": {"fabricloader": "=0.20.1", "minecraft": "=26.3", "java": ">=25", "fabric-api": "=0.169.0+26.3"}
            }
            """);
        text(files, asset + "items/" + item.path() + ".json",
            "{\"model\":{\"type\":\"minecraft:model\",\"model\":" + quote(reference) + "}}\n");
        text(files, asset + "models/item/" + item.path() + ".json",
            "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":" + quote(reference) + "}}\n");
        files.put(asset + "textures/item/" + item.path() + ".png", item.icon());
        text(files, asset + "lang/en_us.json", "{" + quote(key) + ":" + quote(item.name()) + "}\n");
        String id = item.namespace() + ":" + item.path();
        text(files, "README.md", """
            # Editable Fabric item probe

            This standalone TECH-01 experiment contains one generated common initializer and one synthetic
            item. Use full JDK 25 and this project's Gradle 9.8.2 wrapper. Set a dedicated GRADLE_USER_HOME.
            Run './gradlew --no-daemon clean build' (on Windows: 'gradlew.bat --no-daemon clean build').
            Initial resolution needs network access; try '--offline' only after warming that same cache.
            Find the mod under build/libs/. Do not redistribute Minecraft. Use a separate profile per probe;
            both synthetic projects use mod ID b2j_probe. Generation is not compilation or a runtime test.
            """ + "\nItem: " + id + ". Maximum stack: " + item.maxStackSize() + ".\n");
        text(files, "report.json", "{\"evidence\":\"GENERATED\",\"id\":" + quote(id) + ",\"name\":"
            + quote(item.name()) + ",\"maxStackSize\":" + item.maxStackSize()
            + ",\"iconSha256\":" + quote(Payload.hash(item.icon())) + "}\n");
        text(files, "report.html", "<!doctype html><meta charset=utf-8><title>Emission report</title>"
            + "<h1>Generated Fabric project</h1><p>Item: <code>" + id + "</code>. Maximum stack: "
            + item.maxStackSize() + ".</p><p>Compilation and runtime behavior are not implied.</p>\n");
        text(files, "conversion.log", "INFO GENERATED " + id + " from item.json and icon.png\n");
        return files;
    }

    private static String quote(String text) throws IOException {
        var out = new StringWriter();
        try (var json = JSON.createGenerator(out)) { json.writeString(text); }
        return out.toString();
    }

    private static void text(Map<String, byte[]> files, String path, String value) {
        files.put(path, value.getBytes(StandardCharsets.UTF_8));
    }

    static void write(Path output, Map<String, byte[]> files) throws IOException {
        SafePaths.createPrivateDirectory(output); // atomic exclusive ownership; even an empty existing output is preserved.
        Deque<Path> created = new ArrayDeque<>();
        created.push(output);
        try {
            for (var file : files.entrySet()) {
                Path target = output.resolve(file.getKey()).normalize();
                Payload.check(target.startsWith(output), "invalid planned output");
                createParents(output, target.getParent(), created);
                if (file.getKey().equals("gradlew") && output.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                    Files.createFile(target, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwxr-xr-x")));
                } else {
                    Files.createFile(target);
                }
                created.push(target);
                Files.write(target, file.getValue(), StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
            }
        } catch (IOException | RuntimeException e) {
            for (Path path : created) {
                try { Files.deleteIfExists(path); } catch (IOException cleanup) { e.addSuppressed(cleanup); }
            }
            throw e;
        }
    }

    private static void createParents(Path root, Path parent, Deque<Path> created) throws IOException {
        if (parent.equals(root)) return;
        createParents(root, parent.getParent(), created);
        if (!Files.exists(parent, LinkOption.NOFOLLOW_LINKS)) {
            Files.createDirectory(parent);
            created.push(parent);
        } else Payload.check(Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS), "unsafe output directory");
    }
    private Project() {}
}
