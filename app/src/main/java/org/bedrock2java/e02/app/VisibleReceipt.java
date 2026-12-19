package org.bedrock2java.e02.app;

import static org.bedrock2java.e02.app.InventoryReceipt.require;
import static org.bedrock2java.inspect.Inspection.*;

/** Look for required evidence, not a language classifier or a template for the reporter's prose. */
record VisibleReceipt(String log, InspectTime time) {
    void verify(Report r) throws Fault, InterruptedException {
        var inv = r.inventory();
        show("Inspección Bedrock", SCHEMA, inv.layout().name(), r.status().name());
        int position = 0;
        for (var p : inv.packs()) {
            show(p.manifest(), p.name(), p.uuid(), version(p.version()));
            for (var c : p.modules()) show(c.type(), c.uuid(), version(c.version()));
            for (var n : p.dependencies()) {
                var e = r.edges().get(position++);
                show(e.manifest(), e.resolution().name());
                if (n.version() == null) show(n.module(), n.requirement());
                else show(n.uuid(), version(n.version()));
                for (var candidate : e.candidates()) show(candidate);
            }
        }
        for (var f : inv.files()) {
            show(f.path(), f.sha256(), Integer.toString(f.bytes()), f.family().name());
            for (var d : f.definitions()) show(d.id(), d.pointer());
        }
        for (var i : r.issues()) show(i.code(), i.source(), i.pointer(), i.detail(), i.remedy());
    }

    private void show(String... values) throws Fault, InterruptedException {
        for (String s : values) {
            time.check();
            require(log.contains(s));
        }
    }
    private static String version(Version v) { return v.major() + "." + v.minor() + "." + v.patch(); }
}
