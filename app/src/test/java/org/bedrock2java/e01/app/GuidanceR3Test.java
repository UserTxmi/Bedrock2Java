package org.bedrock2java.e01.app;

import static org.bedrock2java.e01.Ports.*;
import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class GuidanceR3Test {
    @TempDir Path root;

    @Test void preSessionHostAndPathFailuresGiveDistinctAdviceWithoutExposingArguments() {
        for (String code : List.of("HOST-001", "PATH-001")) {
            var err = new ByteArrayOutputStream();
            var app = new Conversion((in, out) -> { throw new Boundaries.Failure(code); },
                    (p, b, w, s) -> fail("No receipt"), (dir, report) -> fail("No session"),
                    new PrintStream(err, true, StandardCharsets.UTF_8));
            int exit = app.run(List.of("convert", "--input", "private-input", "--output", "private-output"),
                    (s, mode) -> fail("No analysis"), (p, w) -> fail("No backend"));
            String message = err.toString(StandardCharsets.UTF_8);
            assertEquals(1, exit);
            assertTrue(message.contains(code));
            assertFalse(message.contains("private-"));
            boolean path = code.equals("PATH-001");
            assertEquals(path, message.contains(".json") && message.contains(".png"));
            assertEquals(!path, message.contains("capacidades del host"));
        }
    }

    @Test void strictRejectedLossDoesNotDescribeAPublishedPartialObject() throws Exception {
        var f = new Finding("LOSS-001", Severity.ERROR, "example:test", "BP/items/test.json",
                "/minecraft:item/components/minecraft:glint", Fidelity.UNSUPPORTED,
                "Detalle seguro.", "No conversion.", "Detener.", "Note de contrôle.");
        var r = new RunReport("REJECTED", Mode.STRICT, List.of(Evidence.ANALYZED), List.of(f),
                Map.of(), Map.of(), null, "LOSS-001", true);
        Reports.write(root, r);
        var record = Receipts.JSON.readTree(root.resolve("report.json").toFile()).path("findings").get(0);
        assertEquals("No conversion.", record.path("impact").textValue());
        assertEquals("Note de contrôle.", record.path("remedy").textValue());
        for (String name : List.of("report.html", "conversion.log")) {
            String text = Files.readString(root.resolve(name));
            assertTrue(text.contains("Impacto: No conversion.") && text.contains("Remedio: Note de contrôle."));
            assertFalse(text.contains("Pérdida: El brillo del objeto no se conserva."));
        }
    }
}
