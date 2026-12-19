package org.bedrock2java.e02.app;

import static org.bedrock2java.inspect.Inspection.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Capture the real command's stable code, immutable inputs and complete destination inventory. */
final class R1CommandProbe {
    record Result(int exit, String message) {}
    private R1CommandProbe() {}

    static Result run(Path input, Path output, Reader reader, Reporter reporter) {
        var captured = new ByteArrayOutputStream();
        var previous = System.err;
        try (var sink = new PrintStream(captured, true, StandardCharsets.UTF_8)) {
            System.setErr(sink);
            int rc = new InspectCommand().run(List.of("inspect", "--input", input.toString(),
                    "--output", output.toString()), reader, reporter);
            return new Result(rc, captured.toString(StandardCharsets.UTF_8));
        } finally { System.setErr(previous); }
    }

    static Map<String, String> snapshot(Path root) throws Exception {
        var data = new TreeMap<String, String>();
        var sha = MessageDigest.getInstance("SHA-256");
        try (var paths = Files.walk(root)) {
            for (Path p : paths.toList())
                data.put(root.relativize(p).toString(), Files.isDirectory(p) ? "dir" :
                        HexFormat.of().formatHex(sha.digest(Files.readAllBytes(p))));
        }
        return data;
    }

    static void exact(Path output, Bundle b) throws Exception {
        try (var files = Files.list(output)) { assertEquals(3, files.count()); }
        assertEquals(b.html(), Files.readString(output.resolve("report.html")));
        assertEquals(b.json(), Files.readString(output.resolve("report.json")));
        assertEquals(b.log(), Files.readString(output.resolve("inspection.log")));
    }
}
