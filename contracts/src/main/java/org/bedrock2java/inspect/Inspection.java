package org.bedrock2java.inspect;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** inspect/v1 transport only. Receivers validate the invariants in docs/stages/02/CONTRACTS.md. */
public final class Inspection {
    private Inspection() {}
    public static final String SCHEMA = "inspect/v1";
    public static final int MIB = 1 << 20;
    public static final int MAX_FILES = 2048, MAX_FILE = 4 * MIB, MAX_TOTAL = 32 * MIB;
    public static final int MAX_DEPTH = 12, MAX_PATH = 240, MAX_PACKS = 32, MAX_REPORT = 8 * MIB;

    public record Payload(byte[] data) {
        public Payload { data = data.clone(); }
        public int size() { return data.length; }
        @Override public byte[] data() { return data.clone(); }
        @Override public boolean equals(Object other) {
            return other instanceof Payload that && Arrays.equals(data, that.data);
        }
        @Override public int hashCode() { return Arrays.hashCode(data); }
    }
    public enum Layout { DIRECTORY, ZIP, MCPACK, MCADDON }
    public record View(String schema, Layout layout, Map<String, Payload> files) {
        public View { files = Map.copyOf(files); }
    }
    public record Version(int major, int minor, int patch) {}
    public record Component(String type, String uuid, Version version) {}
    public record Need(String uuid, Version version, String module, String requirement) {}
    public record Pack(String manifest, String name, String uuid, Version version,
                       List<Component> modules, List<Need> dependencies) {
        public Pack { modules = List.copyOf(modules); dependencies = List.copyOf(dependencies); }
    }
    public enum Family {
        MANIFEST, ITEM, ENTITY, CLIENT_ENTITY, GEOMETRY, PARTICLE, FUNCTION, SCRIPT, TEXTURE, LANGUAGE, OTHER
    }
    public record Definition(String id, String pointer) {}
    public record Entry(String path, int bytes, String sha256, Family family, List<Definition> definitions) {
        public Entry { definitions = List.copyOf(definitions); }
    }
    public record Inventory(String schema, Layout layout, List<Pack> packs, List<Entry> files) {
        public Inventory { packs = List.copyOf(packs); files = List.copyOf(files); }
    }
    public enum Status { COMPLETE, ISSUES }
    public enum Resolution { MATCH, MISSING, VERSION, AMBIGUOUS, EXTERNAL }
    public record Edge(String manifest, int index, Resolution resolution, List<String> candidates) {
        public Edge { candidates = List.copyOf(candidates); }
    }
    public record Issue(String code, String source, String pointer, String detail, String remedy) {}
    public record Report(Inventory inventory, Status status, List<Edge> edges, List<Issue> issues) {
        public Report { edges = List.copyOf(edges); issues = List.copyOf(issues); }
    }
    public record Bundle(Report report, String json, String html, String log) {}

    /** Stable diagnostic only. No source payload, absolute paths or platform exception text. */
    public static final class Fault extends Exception {
        private final String code;
        public Fault(String code) { super(code); this.code = code; }
        public String code() { return code; }
    }
    public interface Reader { Inventory read(View input) throws Fault, InterruptedException; }
    public interface Reporter { Bundle render(Inventory inventory) throws Fault, InterruptedException; }
    public interface Command { int run(List<String> args, Reader reader, Reporter reporter); }
}
