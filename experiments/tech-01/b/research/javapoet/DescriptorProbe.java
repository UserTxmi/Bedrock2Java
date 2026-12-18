package org.bedrock2java.tech01.b.probe;

import com.palantir.javapoet.FieldSpec;
import com.palantir.javapoet.JavaFile;
import com.palantir.javapoet.NameAllocator;
import com.palantir.javapoet.TypeSpec;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.lang.model.SourceVersion;
import javax.tools.ToolProvider;
import org.bedrock2java.tech01.b.domain.ItemPipeline;

import static javax.lang.model.element.Modifier.FINAL;
import static javax.lang.model.element.Modifier.PUBLIC;
import static javax.lang.model.element.Modifier.STATIC;

/** Test-only descriptor generation. This program is not a Minecraft emitter and is not in converter.jar. */
public final class DescriptorProbe {
    private static final String NAMESPACE = "b2j.experiment.descriptor";
    private static final String CLASS = "ItemDescriptor";

    private DescriptorProbe() {}

    private record Rendered(Path source, String idField, String nameField, String stackField) {}

    private static ItemPipeline.Ir input(String id, String name, int stack) throws ItemPipeline.Problem {
        var version = new ItemPipeline.Version(1, 2, 7);
        var bp = new ItemPipeline.PackKey(new UUID(0, 21), version);
        var rp = new ItemPipeline.PackKey(new UUID(0, 22), version);
        var source = new ItemPipeline.Source(bp, rp, List.of(rp), "BP/items/descriptor.json", id, name, stack,
                "dynamic", Map.of("dynamic", "textures/items/descriptor"));
        return ItemPipeline.interpret(source);
    }

    private static FieldSpec stringField(String field, String value) {
        return FieldSpec.builder(String.class, field, PUBLIC, STATIC, FINAL).initializer("$S", value).build();
    }

    private static Rendered render(ItemPipeline.Ir ir, Path directory) throws Exception {
        // A keyword, punctuation and a normalizing collision are deliberate name-allocation checks.
        var names = new NameAllocator();
        String id = names.newName("class");
        String name = names.newName("display-name");
        String stack = names.newName("display name");
        var type = TypeSpec.classBuilder(CLASS).addModifiers(PUBLIC, FINAL)
                .addField(stringField(id, ir.id()))
                .addField(stringField(name, ir.name()))
                .addField(FieldSpec.builder(int.class, stack, PUBLIC, STATIC, FINAL)
                        .initializer("$L", ir.maxStackSize()).build())
                .build();
        Path source = JavaFile.builder(NAMESPACE, type).build().writeToPath(directory, StandardCharsets.UTF_8);
        return new Rendered(source, id, name, stack);
    }

    private static void check(String label, boolean actual) {
        if (!actual) throw new AssertionError("FAIL " + label);
        System.out.println("PASS " + label);
    }

    private static void compile(Rendered generated, Path classes) throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("A full JDK 25 is required");
        Files.createDirectories(classes);
        // No probe, domain or JavaPoet dependency on the generated classpath. Only JDK types are used by the descriptor.
        int rc = compiler.run(null, null, null, "--release", "25", "-encoding", "UTF-8", "-Xlint:all", "-Werror",
                "-proc:none", "-classpath", classes.toString(), "-d", classes.toString(), generated.source.toString());
        check("generated descriptor compiles with a clean classpath", rc == 0);
    }

    private static void observe(ItemPipeline.Ir ir, Rendered generated, Path classes) throws Exception {
        // No executable input, script, build file, or unsanitized input expression enters the generated class.
        URL[] urls = {classes.toUri().toURL()};
        try (var loader = new URLClassLoader(urls, ClassLoader.getPlatformClassLoader())) {
            Class<?> descriptor = Class.forName(NAMESPACE + "." + CLASS, false, loader);
            var id = descriptor.getField(generated.idField());
            check("descriptor is public/final", Modifier.isPublic(descriptor.getModifiers())
                    && Modifier.isFinal(descriptor.getModifiers()));
            check("namespace identifier round-trips", ir.id().equals(id.get(null)));
            check("display name round-trips unchanged", ir.name().equals(
                    descriptor.getField(generated.nameField()).get(null)));
            check("validated integer round-trips", descriptor.getField(generated.stackField()).getInt(null)
                    == ir.maxStackSize());
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Require a fresh test output directory");
        Path root = Path.of(args[0]);
        var ir = input("a_namespace:ore/blue", "Lámpara \"norte\" \\ camino · 萤 💎", 19);
        var a = render(ir, root.resolve("first/src"));
        var b = render(ir, root.resolve("other-location/src"));
        boolean identifiersValid = List.of(a.idField(), a.nameField(), a.stackField()).stream()
                .allMatch(n -> SourceVersion.isIdentifier(n) && !SourceVersion.isKeyword(n));
        check("keyword and punctuation become valid unique Java identifiers", identifiersValid
                && !a.nameField().equals(a.stackField()) && !a.idField().equals(a.nameField()));
        check("generated Java source reproducible across paths", Files.mismatch(a.source(), b.source()) == -1);
        compile(a, root.resolve("first/classes"));
        observe(ir, a, root.resolve("first/classes"));
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(a.source())));
        System.out.println("source.sha256=" + hash);
        var edited = input("other:revised", "Una vitrina", 5);
        var different = render(edited, root.resolve("changed/src"));
        check("new IR produces different source", Files.mismatch(a.source(), different.source()) != -1);
        compile(different, root.resolve("changed/classes"));
        observe(edited, different, root.resolve("changed/classes"));
    }
}
