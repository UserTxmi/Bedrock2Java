package org.bedrock2java.e01.host;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.bedrock2java.inspect.Inspection;
import org.bedrock2java.inspect.Inspection.Layout;
import org.bedrock2java.inspect.Inspection.View;

/** Anchor one origin inode (directory or regular archive) and validate the namespace
 * again after reading and before publication. Compare file stamps including ctime. */
final class InspectOrigin implements AutoCloseable {
    private final LinuxFs fs;
    private final AnchoredDir parent;
    private final LinuxFs.Handle root;
    private final String name;
    private final LinuxFs.Stat initial;
    private final long mount;
    private final Map<String, LinuxFs.Stat> stamps = new HashMap<>();
    private final Set<LinuxFs.Id> identities = new HashSet<>();
    private boolean captured;

    InspectOrigin(LinuxFs fs, Path selected, AnchoredDir outputParent) throws IOException {
        if (selected.getParent() == null) throw HostFailure.path();
        this.fs = fs;
        this.name = selected.getFileName().toString();
        parent = AnchoredDir.initialInputParent(fs, selected.getParent());
        LinuxFs.Handle opened = null;
        try {
            opened = fs.child(parent.handle, name, true);
            if (opened == null) throw new HostFailure("IO-001");
            opened.requireLocalStore();
            initial = opened.stat();
            mount = opened.mount();
            if (initial.type() != LinuxFs.DIR && (initial.type() != LinuxFs.REG || initial.links() != 1))
                throw HostFailure.path();
            if (initial.type() == LinuxFs.REG && parent.mount != mount) throw HostFailure.path();
            if (outputParent.lineage.contains(initial.id()) ||
                    (outputParent.id().dev() == initial.id().dev() && mount != outputParent.mount))
                throw HostFailure.path();
            root = opened;
        } catch (IOException | RuntimeException e) {
            if (opened != null) opened.close();
            parent.close();
            throw e;
        }
    }

    private void rootCurrent() throws IOException {
        parent.current();
        try (var current = fs.child(parent.handle, name, false)) {
            if (mount != current.mount() || !initial.equals(current.stat()) || !initial.equals(root.stat()))
                throw HostFailure.path();
        }
    }
    View capture(long deadline) throws IOException, InterruptedException {
        if (captured) throw HostFailure.path();
        var budget = new InspectBudget(deadline);
        budget.time();
        rootCurrent();
        Layout layout = initial.type() == LinuxFs.DIR ? Layout.DIRECTORY : InspectBudget.archiveLayout(name);
        var layer = budget.new Layer("", layout != Layout.MCPACK);
        if (layout == Layout.DIRECTORY) {
            identities.add(initial.id());
            visit(root, "", layer, budget);
        } else {
            budget.physicalArchive(initial.size());
            InspectArchive.read(read(root, initial, budget), budget, layer);
        }
        confirm(deadline);
        captured = true;
        return new View(Inspection.SCHEMA, layout, budget.files);
    }
    private void visit(LinuxFs.Handle directory, String prefix, InspectBudget.Layer layer, InspectBudget budget)
            throws IOException, InterruptedException {
        var before = directory.stat();
        try (var entries = Files.newDirectoryStream(directory.view())) {
            for (var entry : entries) {
                budget.time();
                String part = entry.getFileName().toString();
                InspectBudget.component(part); // validate before opening even an O_PATH descriptor
                String path = prefix + part;
                try (var child = fs.child(directory, part, false)) {
                    var stamp = child.stat();
                    if (child.mount() != mount || !identities.add(stamp.id())) throw HostFailure.path();
                    if (stamp.type() == LinuxFs.DIR) {
                        layer.dir(path);
                        visit(child, path + "/", layer, budget);
                    } else {
                        if (stamp.type() != LinuxFs.REG || stamp.links() != 1) throw HostFailure.path();
                        var plan = layer.file(path, stamp.size());
                        layer.receive(plan, read(child, stamp, budget));
                    }
                    stamps.put(path, stamp);
                    check(directory, part, stamp);
                }
            }
        } catch (DirectoryIteratorException e) { throw HostFailure.path(); }
        if (!before.equals(directory.stat())) throw HostFailure.path();
    }
    private byte[] read(LinuxFs.Handle file, LinuxFs.Stat stamp, InspectBudget budget)
            throws IOException, InterruptedException {
        // The shared budget has reserved the size and bounded it to <=16 MiB before allocation.
        byte[] result = new byte[Math.toIntExact(stamp.size())];
        try (InputStream in = Files.newInputStream(file.view())) {
            int pos = 0;
            while (pos < result.length) {
                budget.time();
                int n = in.read(result, pos, Math.min(16384, result.length - pos));
                if (n <= 0) throw HostFailure.path();
                pos += n;
            }
            if (in.read() != -1 || !stamp.equals(file.stat())) throw HostFailure.path();
        }
        return result;
    }
    private void check(LinuxFs.Handle dir, String part, LinuxFs.Stat stamp) throws IOException {
        try (var child = fs.child(dir, part, false)) {
            if (child.mount() != mount || !stamp.equals(child.stat())) throw HostFailure.path();
        }
    }
    void confirm(long deadline) throws IOException, InterruptedException {
        InspectBudget.time(deadline);
        rootCurrent();
        if (initial.type() == LinuxFs.DIR) {
            var confirmed = new HashSet<String>();
            confirmChildren(root, "", confirmed, deadline);
            if (confirmed.size() != stamps.size()) throw HostFailure.path();
        }
        rootCurrent();
        InspectBudget.time(deadline);
    }
    private void confirmChildren(LinuxFs.Handle dir, String prefix, Set<String> confirmed, long deadline)
            throws IOException, InterruptedException {
        try (var entries = Files.newDirectoryStream(dir.view())) {
            for (var entry : entries) {
                InspectBudget.time(deadline);
                String part = entry.getFileName().toString();
                String path = prefix + part;
                var stamp = stamps.get(path);
                if (stamp == null || !confirmed.add(path)) throw HostFailure.path();
                try (var child = fs.child(dir, part, false)) {
                    if (child.mount() != mount || !stamp.equals(child.stat())) throw HostFailure.path();
                    if (stamp.type() == LinuxFs.DIR) confirmChildren(child, path + "/", confirmed, deadline);
                    if (!stamp.equals(child.stat())) throw HostFailure.path();
                }
            }
        } catch (DirectoryIteratorException e) { throw HostFailure.path(); }
    }
    @Override public void close() { root.close(); parent.close(); }
}
