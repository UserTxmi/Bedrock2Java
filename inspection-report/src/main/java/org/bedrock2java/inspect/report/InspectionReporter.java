package org.bedrock2java.inspect.report;

import static org.bedrock2java.inspect.Inspection.*;

/** Installed reporter. A call consumes only immutable values; each call owns its entire budget. */
public final class InspectionReporter implements Reporter {
    @Override public Bundle render(Inventory inventory) throws Fault, InterruptedException {
        Budget budget = new Budget();
        var edges = InventoryGraph.resolve(inventory,budget);
        var report = Diagnostics.project(inventory,edges,budget);
        return ReportRenderer.render(report,budget);
    }
}
