package org.bedrock2java.e01;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** E01/v1. Transport types, not validation. Always validate at the receiving boundary. */
public final class Ports {
    private Ports() {}

    public enum Mode { STRICT, PERMISSIVE }
    public enum Fidelity { EXACT, EQUIVALENT, APPROXIMATE, PARTIAL, UNSUPPORTED, INVALID }
    public enum Severity { TRACE, DEBUG, INFO, WARNING, ERROR, FATAL }
    public enum Evidence { ANALYZED, GENERATED, COMPILED, RUNTIME_TESTED, MANUALLY_VERIFIED }

    public record Bytes(byte[] data) {
        public Bytes { data = data.clone(); }
        @Override public byte[] data() { return data.clone(); }
        @Override public boolean equals(Object obj) {
            return obj instanceof Bytes other && java.util.Arrays.equals(data, other.data);
        }
        @Override public int hashCode() { return java.util.Arrays.hashCode(data); }
    }

    public record Snapshot(Map<String, Bytes> files) {
        public Snapshot { files = Map.copyOf(files); }
    }

    public record Finding(String code, Severity severity, String item, String source, String property,
                          Fidelity fidelity, String cause, String impact, String action, String remedy) {}

    public record Origin(String itemSource, String iconSource, String textureKey) {}
    public record Item(String id, String name, int stack) {}
    public record Plan(int schema, UUID pack, String modId, Item item, Origin origin, Bytes png, String pngSha256) {}

    public sealed interface Analysis permits Ready, Rejected {
        List<Finding> findings();
    }
    public record Ready(Plan plan, List<Finding> findings) implements Analysis {
        public Ready { findings = List.copyOf(findings); }
    }
    public record Rejected(List<Finding> findings) implements Analysis {
        public Rejected { findings = List.copyOf(findings); }
    }
    public interface Analyzer {
        Analysis analyze(Snapshot input, Mode mode);
    }

    /** Private empty workspace and dedicated build cache; neither is the final output. */
    public record Workspace(Path root, Path cache, boolean offline) {}
    public sealed interface Result permits Built, Failed {}
    public record Built(String jar, Map<String, String> hashes, Map<String, String> versions,
                        long elapsedMillis) implements Result {
        public Built { hashes = Map.copyOf(hashes); versions = Map.copyOf(versions); }
    }
    public record Failed(String code, String reason, String remedy, boolean generated) implements Result {}
    public interface Backend {
        Result build(Plan plan, Workspace workspace) throws IOException, InterruptedException;
    }

    /** In-process entry for integration; the production CLI uses the same path. */
    public interface Application {
        int run(List<String> args, Analyzer analyzer, Backend backend);
    }
}
