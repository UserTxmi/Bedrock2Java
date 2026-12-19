package org.bedrock2java.e01.host;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import org.bedrock2java.inspect.Inspection;
import org.bedrock2java.inspect.Inspection.View;

/** One inspection, private staging and fixed report names. No work cache, producer paths
 * or names from an archive are used for writes. The final operation is renameat2(NOREPLACE). */
public final class InspectSession implements AutoCloseable {
    private final LinuxFs fs;
    private final AnchoredDir parent;
    private final InspectOrigin origin;
    private final PrivateDir stage;
    private final String destination;
    private boolean captured, published, closed;

    private InspectSession(LinuxFs fs, AnchoredDir parent, InspectOrigin origin, PrivateDir stage, String dest) {
        this.fs = fs;
        this.parent = parent;
        this.origin = origin;
        this.stage = stage;
        this.destination = dest;
    }
    public static InspectSession open(Path input, Path output) throws IOException {
        // Establish ABI/store/descriptor/noreplace guarantees on trusted temporary space FIRST.
        var fs = new LinuxFs();
        fs.requireNonRoot();
        HostSession.preflight(fs);
        Path in = AnchoredDir.selected(input);
        Path out = AnchoredDir.selected(output);
        if (out.getParent() == null || out.getFileName().toString().startsWith(".b2j-") ||
                out.startsWith(in) || in.startsWith(out)) throw HostFailure.path();
        var parent = AnchoredDir.acquire(fs, out.getParent(), true);
        InspectOrigin origin = null;
        PrivateDir stage = null;
        try {
            parent.handle.requireLocalStore();
            String dest = out.getFileName().toString();
            try (var prior = fs.child(parent.handle, dest, true)) {
                if (prior != null) throw HostFailure.occupied();
            }
            origin = new InspectOrigin(fs, in, parent);
            stage = PrivateDir.create(fs, parent.handle, "inspect");
            HostSession.provePublication(fs, stage);
            parent.current();
            stage.current();
            return new InspectSession(fs, parent, origin, stage, dest);
        } catch (IOException | RuntimeException e) {
            if (stage != null) { stage.discard(); stage.close(); }
            if (origin != null) origin.close();
            parent.close();
            throw e;
        }
    }
    public View snapshot(long deadline) throws IOException, InterruptedException {
        if (closed || captured) throw HostFailure.path();
        parent.current();
        stage.current();
        var view = origin.capture(deadline);
        captured = true;
        return view;
    }
    private static void fixedWrite(PrivateDir out, String name, byte[] data, long deadline)
            throws IOException, InterruptedException {
        if (data == null || data.length == 0 || data.length > Inspection.MAX_REPORT)
            throw new HostFailure("CONTRACT-001");
        try (OutputStream s = Files.newOutputStream(out.handle.view().resolve(name),
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            for (int p = 0; p < data.length; p += 16384) {
                InspectBudget.time(deadline);
                s.write(data, p, Math.min(16384, data.length - p));
            }
        }
    }
    private void seal(Map<String, byte[]> reports, long deadline) throws IOException, InterruptedException {
        var before = stage.handle.stat();
        int count = 0;
        try (var entries = Files.newDirectoryStream(stage.handle.view())) {
            for (var item : entries) {
                InspectBudget.time(deadline);
                String name = item.getFileName().toString();
                byte[] expected = reports.get(name);
                if (expected == null || ++count > reports.size()) throw HostFailure.path();
                try (var file = fs.child(stage.handle, name, false)) {
                    var stat = file.stat();
                    if (file.mount() != parent.mount || stat.type() != LinuxFs.REG ||
                            stat.links() != 1 || stat.size() != expected.length) throw HostFailure.path();
                    try (InputStream is = Files.newInputStream(file.view())) {
                        byte[] buffer = new byte[16384];
                        int pos = 0;
                        while (pos < expected.length) {
                            InspectBudget.time(deadline);
                            int n = is.read(buffer, 0, Math.min(expected.length - pos, buffer.length));
                            if (n <= 0 || !java.util.Arrays.equals(buffer, 0, n, expected, pos, pos + n))
                                throw HostFailure.path();
                            pos += n;
                        }
                        if (is.read() != -1 || !stat.equals(file.stat())) throw HostFailure.path();
                    }
                }
            }
        }
        if (count != reports.size() || !before.equals(stage.handle.stat())) throw HostFailure.path();
    }
    public void publish(byte[] json, byte[] html, byte[] log, long deadline)
            throws IOException, InterruptedException {
        if (closed || !captured || published) throw HostFailure.path();
        InspectBudget.time(deadline);
        parent.current();
        stage.current();
        var reports = Map.of("report.json", json, "report.html", html, "inspection.log", log);
        for (var entry : reports.entrySet()) fixedWrite(stage, entry.getKey(), entry.getValue(), deadline);
        origin.confirm(deadline);
        seal(reports, deadline);
        parent.current();
        stage.current();
        InspectBudget.time(deadline);
        fs.publish(parent.handle, stage.name, parent.handle, destination);
        published = true;
    }
    @Override public void close() {
        if (closed) return;
        closed = true;
        if (!published) stage.discard();
        stage.close();
        origin.close();
        parent.close();
    }
}
