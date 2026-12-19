package org.bedrock2java.e02.app;

import java.util.HashSet;
import java.util.Set;
import static org.bedrock2java.e02.app.InventoryReceipt.require;
import static org.bedrock2java.inspect.Inspection.*;

/** Look for required evidence, not a language classifier or a template for the reporter's prose. */
final class VisibleReceipt {
    private final String log;
    private final InspectTime time;
    private final Set<String> checked = new HashSet<>();

    VisibleReceipt(String log, InspectTime time) {
        this.log = log;
        this.time = time;
    }

    void verify(Report r) throws Fault, InterruptedException {
        var inv = r.inventory();
        show("Inspección Bedrock", SCHEMA, inv.layout().name(), r.status().name());
        for (var p : inv.packs()) {
            show(p.manifest(), p.name(), p.uuid(), version(p.version()));
            for (var c : p.modules()) show(c.type(), c.uuid(), version(c.version()));
        }
        new DependencyWitnesses(r, time).verify(log);
        // C may list the candidates on their own lines. A does not resolve them a second time.
        for (var e : r.edges()) for (var candidate : e.candidates()) show(candidate);
        for (var f : inv.files()) {
            show(f.path(), f.sha256(), Integer.toString(f.bytes()), f.family().name());
            for (var d : f.definitions()) show(d.id(), d.pointer());
        }
        for (var i : r.issues()) show(i.code(), i.source(), i.pointer(), i.detail(), i.remedy());
    }

    private void show(String... values) throws Fault, InterruptedException {
        for (String s : values) {
            time.check();
            if (checked.add(s)) require(log.contains(s));
        }
    }

    static String version(Version v) { return v.major() + "." + v.minor() + "." + v.patch(); }
}
