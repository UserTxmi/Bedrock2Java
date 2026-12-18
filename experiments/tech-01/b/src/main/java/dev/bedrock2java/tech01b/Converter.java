package dev.bedrock2java.tech01b;

import org.bedrock2java.tech01.b.domain.ItemPipeline;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** v1 command: java -jar converter.jar INPUT PAYLOAD. Only INPUT/BP and INPUT/RP are opened. */
public final class Converter {
    private Converter() {}

    private static void json(PrintStream stream, Map<String, ?> message) {
        try {
            stream.println(new String(JsonPolicy.write(new TreeMap<>(message)), StandardCharsets.UTF_8));
        } catch (IOException unavailable) {
            System.err.println("DIAGNOSTIC-001: could not serialize diagnostic");
        }
    }

    private static int issue(ItemPipeline.Problem problem) {
        json(System.err, Map.of("code", problem.code(), "source", problem.source(),
                "pointer", problem.pointer(), "message", problem.getMessage()));
        if (!"TEXTURE-001".equals(problem.code())) return 3;
        Map<String, Object> missing = new LinkedHashMap<>();
        missing.put("schema", 1);
        missing.put("status", "REJECTED");
        missing.put("code", problem.code());
        missing.put("id", problem.id());
        missing.put("source", problem.source());
        json(System.out, missing);
        return 2;
    }

    private static int convert(Path input, Path target) throws IOException, ItemPipeline.Problem {
        if (target.startsWith(input) || input.startsWith(target)) {
            throw new Failure("OUTPUT-001", "", "Input and payload paths must not overlap");
        }
        ItemPipeline.Plan plan;
        try (var files = new InputTree(input)) {
            var source = new BedrockReader(files).source();
            var ir = ItemPipeline.interpret(source);
            Optional<byte[]> png;
            try {
                byte[] bytes = files.read(ir.sourcePng(), PngCheck.MAX_BYTES);
                PngCheck.check(bytes, ir.sourcePng());
                png = Optional.of(bytes);
            } catch (NoSuchFileException absent) {
                png = Optional.empty();
            }
            plan = ItemPipeline.plan(ir, png);
        }
        PayloadWriter.publish(plan, target);
        return 0;
    }

    static int run(String[] args) {
        if (args.length != 2) {
            System.err.println("USAGE-001: java -jar converter.jar INPUT PAYLOAD");
            return 64;
        }
        try {
            return convert(Path.of(args[0]).toAbsolutePath().normalize(), Path.of(args[1]).toAbsolutePath().normalize());
        } catch (ItemPipeline.Problem problem) {
            return issue(problem);
        } catch (Failure failure) {
            json(System.err, Map.of("code", failure.code, "source", failure.source, "message", failure.getMessage()));
            return 3;
        } catch (IOException | IllegalArgumentException | SecurityException | DirectoryIteratorException failure) {
            json(System.err, Map.of("code", "IO-001", "message", "Cannot safely read input or publish payload"));
            return 1;
        }
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }
}
