package org.bedrock2java.e01.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.bedrock2java.e01.host.HostSession;
import static org.bedrock2java.e01.Ports.*;

/** The production application SPI and the integration-visible in-process entry. */
public final class E01Application implements Application {
    public E01Application() {}
    @Override public int run(List<String> args, Analyzer analyzer, Backend backend) {
        var app = new Conversion((input, output) -> new Session(HostSession.open(input, output)),
                Receipts::verify, Reports::write, System.err);
        return app.run(args, analyzer, backend);
    }
    private record Session(HostSession host) implements Boundaries.Session {
        public Snapshot snapshot(long deadline) throws IOException, InterruptedException { return host.snapshot(deadline); }
        public Workspace workspace(boolean offline) throws IOException { return host.workspace(offline); }
        public Path failureDirectory() throws IOException { return host.failureDirectory(); }
        public Map<String,byte[]> verifiedOutputs() throws IOException,InterruptedException { return host.verifiedOutputs(); }
        public void publish() throws IOException { host.publish(); }
        public void close() { host.close(); }
    }
}
