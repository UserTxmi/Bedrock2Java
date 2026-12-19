package org.bedrock2java.fabric;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.bedrock2java.e01.Ports.Plan;

/** Converts a typed plan, without ever reading its Origin, receiving source paths or running a tool. */
public final class FabricProject {
    private FabricProject() {}

    /** Pure, bounded parser; reports only a fixed non-sensitive message for malformed plans. */
    public static void validate(Plan plan) {
        PlanRules.validate(plan);
    }

    public static String entrypoint(Plan plan) {
        validate(plan);
        return ItemSource.pkg(plan) + "." + ItemSource.SIMPLE;
    }

    /**
     * Requires an absent absolute project path under the caller's private, exclusive workspace.
     * An existing target, including a link, is never reused. The caller owns private staging cleanup on I/O failure.
     */
    public static void emit(Plan plan, Path project) throws IOException {
        validate(plan); // No reads of disk, template resources or tool/cache state before validation.
        if (project == null || !project.isAbsolute() || !project.equals(project.normalize())
                || project.getParent() == null || !Files.isDirectory(project.getParent(), LinkOption.NOFOLLOW_LINKS)
                || !project.getParent().equals(project.getParent().toRealPath())) {
            throw new IOException("Expected a private real parent for a new project");
        }
        if (project.getFileSystem().getSeparator().equals("\\") && !PlanRules.representableOnWindows(plan.item().id())) {
            throw new IOException("The host cannot represent the required asset path");
        }
        var files = contents(plan);
        var parent = project.getParent();
        boolean posix = Files.getFileAttributeView(parent, PosixFileAttributeView.class) != null;
        if (posix) {
            Files.createDirectory(project, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        } else {
            Files.createDirectory(project);
        }
        for (var file : files.entrySet()) {
            Path dest = project.resolve(file.getKey());
            Files.createDirectories(dest.getParent());
            Files.write(dest, file.getValue(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        }
        if (posix) Files.setPosixFilePermissions(project.resolve("gradlew"), PosixFilePermissions.fromString("rwx------"));
    }

    private static Map<String, byte[]> contents(Plan p) throws IOException {
        var files = new TreeMap<String, byte[]>();
        Templates.addTo(files, p.modId());
        String[] id = p.item().id().split(":", 2);
        String asset = "src/main/resources/assets/" + id[0] + "/";
        String model = id[0] + ":item/" + id[1];
        var json = new ObjectMapper().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);
        files.put(asset + "items/" + id[1] + ".json", json.writeValueAsBytes(
                Map.of("model", Map.of("type", "minecraft:model", "model", model))));
        files.put(asset + "models/item/" + id[1] + ".json", json.writeValueAsBytes(
                Map.of("parent", "minecraft:item/generated", "textures", Map.of("layer0", model))));
        files.put(asset + "textures/item/" + id[1] + ".png", p.png().data());
        files.put(asset + "lang/en_us.json", json.writeValueAsBytes(Map.of("item." + id[0] + "." + id[1], p.item().name())));
        String pkg = ItemSource.pkg(p);
        files.put("src/main/java/" + pkg.replace('.', '/') + "/" + ItemSource.SIMPLE + ".java",
                ItemSource.render(p).getBytes(StandardCharsets.UTF_8));
        files.put("src/main/resources/fabric.mod.json", json.writeValueAsBytes(Map.of(
                "schemaVersion", 1, "id", p.modId(), "version", "0.1.0", "environment", "*",
                "entrypoints", Map.of("main", List.of(pkg + "." + ItemSource.SIMPLE)),
                "depends", Map.of("fabricloader", "0.20.1", "minecraft", "26.3", "java", ">=25",
                        "fabric-api", "0.169.0+26.3"))));
        return files;
    }
}
