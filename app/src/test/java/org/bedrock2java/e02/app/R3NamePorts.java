package org.bedrock2java.e02.app;

import java.nio.file.Files;
import java.nio.file.Path;
import static org.bedrock2java.inspect.GoldenTools.copy;
import static org.bedrock2java.inspect.Inspection.*;

/** Explicitly packaged in a separate private test JAR, never part of a production installation. */
public final class R3NamePorts {
    private R3NamePorts() {}

    private static R3NameSamples.Sample fixture() throws Exception {
        return R3NameSamples.make(R3NameSamples.Vector.valueOf(System.getenv("R3_TEST_VECTOR")));
    }

    public static final class SourceReader implements Reader {
        @Override public Inventory read(View input) throws Fault {
            System.err.println("TEST-PORT:Reader");
            try {
                var sample = fixture().rendered();
                if (!sample.source().equals(input)) throw new Fault("CONTRACT-001");
                return sample.intact().report().inventory();
            } catch (Exception e) { throw new Fault("CONTRACT-001"); }
        }
    }
    public static final class SourceReporter implements Reporter {
        @Override public Bundle render(Inventory inventory) throws Fault {
            System.err.println("TEST-PORT:Reporter");
            try {
                var sample = fixture();
                if (!sample.rendered().intact().report().inventory().equals(inventory)) throw new Fault("CONTRACT-001");
                return sample.answer(R3NameSamples.Change.valueOf(System.getenv("R3_TEST_CHANGE")));
            } catch (Exception e) { throw new Fault("CONTRACT-001"); }
        }
    }

    /** Only constructs complete input and expected output. No app or product provider is invoked here. */
    public static void main(String[] args) throws Exception {
        var sample = R3NameSamples.make(R3NameSamples.Vector.valueOf(args[0])).rendered();
        Path root = Path.of(args[1]);
        var gold = sample.intact();
        copy(sample.source(), root.resolve("input"));
        var out = Files.createDirectory(root.resolve("expected"));
        Files.writeString(out.resolve("report.html"), gold.html());
        Files.writeString(out.resolve("report.json"), gold.json());
        Files.writeString(out.resolve("inspection.log"), gold.log());
    }
}
