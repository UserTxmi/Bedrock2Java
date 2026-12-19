package org.bedrock2java.e01.app;

import java.io.IOException;
import java.nio.file.Path;
import org.bedrock2java.e01.Ports.*;

final class Boundaries {
    private Boundaries() {}
    interface Host {
        Session open(Path input, Path output) throws IOException;
    }
    interface Session extends AutoCloseable {
        Snapshot snapshot(long deadlineNanos) throws IOException, InterruptedException;
        Workspace workspace(boolean offline) throws IOException;
        Path failureDirectory() throws IOException;
        default java.util.Map<String,byte[]> verifiedOutputs() throws IOException,InterruptedException { throw new Failure("JAR-001"); }
        void publish() throws IOException;
        void close() throws IOException;
    }
    interface Receipt { void verify(Plan plan, Built built, Workspace workspace, Session session) throws IOException,InterruptedException; }
    interface ReportSink { void write(Path dir, RunReport report) throws IOException; }

    static final class Failure extends IOException {
        private final String code;
        Failure(String code) { super(code); this.code = code; }
        String code() { return code; }
    }
}
