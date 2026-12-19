package org.bedrock2java.e02.app;

import static org.bedrock2java.inspect.GoldenTools.*;
import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Exactly one component exceeds the limit. Every other part is an ordinary frozen FULL input. */
@EnabledOnOs(OS.LINUX)
@ResourceLock(Resources.SYSTEM_ERR)
class InspectComponentLimitTest {
    @TempDir Path root;
    private static final ObjectMapper JSON = new ObjectMapper();

    @ParameterizedTest(name = "{0}, component of {1} ASCII letters including any extension")
    @CsvSource({"DIRECTORY,64", "DIRECTORY,65", "ZIP,64", "ZIP,65", "MCADDON,64", "MCADDON,65"})
    void lengthBudget(Layout kind, int length) throws Exception {
        boolean nested = kind == Layout.MCADDON;
        String blue = nested ? "a".repeat(length - ".mcpack".length()) + ".mcpack" : "a".repeat(length);
        String red = nested ? "z.mcpack" : "z";
        String marker = nested ? "!" : "";
        UnaryOperator<String> rename = s -> s.replace("blue/", blue + marker + "/")
                .replace("red/", red + marker + "/").replace("DIRECTORY", kind.name());
        var files = new TreeMap<String, Payload>();
        view(false).files().forEach((k, v) -> files.put(rename.apply(k), v));
        var expected = new View(SCHEMA, kind, files);
        Path input = write(kind, expected, blue, red);
        var gold = bundle(false);
        var json = rename.apply(gold.json());
        var answer = new Bundle(JSON.readValue(json, Report.class), json, rename.apply(gold.html()),
                rename.apply(gold.log()));
        var output = root.resolve("result");
        Files.writeString(Files.createDirectory(root.resolve("previous")).resolve("keep"), "preserve");
        var before = R1CommandProbe.snapshot(root);
        var sourceBefore = R1CommandProbe.snapshot(input);
        var reads = new AtomicInteger();
        var renders = new AtomicInteger();
        var result = R1CommandProbe.run(input, output, v -> {
            reads.incrementAndGet(); assertEquals(expected, v); return answer.report().inventory();
        }, i -> { renders.incrementAndGet(); assertEquals(answer.report().inventory(), i); return answer; });
        assertEquals(sourceBefore, R1CommandProbe.snapshot(input));
        if (length == 64) {
            assertEquals(0, result.exit(), result.message());
            assertEquals(1, reads.get()); assertEquals(1, renders.get());
            R1CommandProbe.exact(output, answer);
        } else {
            assertEquals(2, result.exit(), result.message());
            assertEquals(0, reads.get()); assertEquals(0, renders.get());
            assertEquals(before, R1CommandProbe.snapshot(root), "no output, residue or change to earlier result");
            assertTrue(result.message().startsWith("Bedrock2Java: LIMIT-001."), result.message());
        }
    }

    private Path write(Layout kind, View v, String blue, String red) throws Exception {
        if (kind == Layout.DIRECTORY) {
            var in = root.resolve("input");
            copy(v, in);
            return in;
        }
        if (kind == Layout.ZIP) return Files.write(root.resolve("input.zip"), zip(v.files()));
        var packs = new TreeMap<String, Payload>();
        for (String wrapper : new String[]{blue, red}) {
            var inner = new TreeMap<String, Payload>();
            v.files().forEach((k, p) -> {
                if (k.startsWith(wrapper + "!/")) inner.put(k.substring(wrapper.length() + 2), p);
            });
            packs.put(wrapper, new Payload(zip(inner)));
        }
        return Files.write(root.resolve("input.mcaddon"), zip(packs));
    }

    private static byte[] zip(Map<String, Payload> files) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            for (var file : files.entrySet()) {
                var entry = new ZipEntry(file.getKey());
                entry.setTimeLocal(java.time.LocalDateTime.of(2020, 1, 1, 0, 0));
                zip.putNextEntry(entry); zip.write(file.getValue().data()); zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
