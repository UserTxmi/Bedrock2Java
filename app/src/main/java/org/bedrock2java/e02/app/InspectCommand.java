package org.bedrock2java.e02.app;

import java.io.IOException;
import java.util.List;
import org.bedrock2java.e01.host.HostFailure;
import org.bedrock2java.inspect.Inspection;
import org.bedrock2java.inspect.Inspection.Fault;

/** inspect/v1 command; operator paths are never passed to the two data-only providers. */
public final class InspectCommand implements Inspection.Command {
    public InspectCommand() {}

    @Override public int run(List<String> args, Inspection.Reader reader, Inspection.Reporter reporter) {
        var time = InspectTime.start();
        final InspectOptions options;
        try { options = InspectOptions.parse(args, false); }
        catch (IllegalArgumentException invalid) { return InspectMessages.usage(System.err); }
        try {
            time.check();
            if (reader == null || reporter == null) return InspectMessages.failure("PROVIDER-001", System.err);
            var status = InspectFlow.run(options, time, reader, reporter);
            System.err.println("Inspección Bedrock: " + status + ". Informes: report.html, report.json e inspection.log.");
            return status == Inspection.Status.ISSUES ? 2 : 0;
        } catch (InterruptedException cancelled) {
            Thread.currentThread().interrupt();
            return InspectMessages.failure("CANCELLED", System.err);
        } catch (Fault | IOException | RuntimeException failure) {
            if (Thread.currentThread().isInterrupted() || failure instanceof java.io.InterruptedIOException)
                return InspectMessages.failure("CANCELLED", System.err);
            if (time.deadline() - System.nanoTime() <= 0) return InspectMessages.failure("LIMIT-001", System.err);
            String code = failure instanceof HostFailure h ? h.code() : failure instanceof Fault f ? f.code() :
                    failure instanceof IOException ? "IO-001" : "CONTRACT-001";
            // A data provider cannot synthesize an interrupt or disclose a foreign diagnostic.
            return InspectMessages.failure("CANCELLED".equals(code) ? "CONTRACT-001" : code, System.err);
        }
    }
}
