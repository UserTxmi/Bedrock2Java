package org.bedrock2java.e02.app;

import java.io.IOException;
import org.bedrock2java.e01.host.InspectSession;
import org.bedrock2java.inspect.Inspection.*;

/** The host is the only component that receives paths; both providers see immutable receipts only. */
final class InspectFlow {
    private InspectFlow() {}

    static Status run(InspectOptions paths, InspectTime time, Reader reader, Reporter reporter)
            throws IOException, InterruptedException, Fault {
        try (var session = InspectSession.open(paths.input(), paths.output())) {
            time.check();
            var view = session.snapshot(time.deadline());
            var inventory = time.call(() -> reader.read(view));
            InventoryReceipt.verify(view, inventory, time);
            var bundle = time.call(() -> reporter.render(inventory));
            var files = BundleReceipt.verify(inventory, bundle, time);
            session.publish(files.json(), files.html(), files.log(), time.deadline());
            return bundle.report().status(); // No fallible validation after the atomic commit.
        }
    }
}
