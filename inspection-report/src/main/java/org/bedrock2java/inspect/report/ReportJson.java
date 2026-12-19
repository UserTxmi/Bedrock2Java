package org.bedrock2java.inspect.report;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.bedrock2java.inspect.Inspection.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** The pinned Jackson writer serializes only the inspect/v1 records, into bounded memory. */
final class ReportJson extends OutputStream {
    private static final ObjectWriter WRITER = new ObjectMapper().writerFor(Report.class);
    private final Budget budget;
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private Exception stopped;

    private ReportJson(Budget budget) { this.budget = budget; }

    static String encode(Report report, Budget budget) throws Fault, InterruptedException {
        ReportJson sink = new ReportJson(budget);
        try {
            WRITER.writeValue(sink, report);
            sink.write('\n');
        } catch (IOException e) {
            if (sink.stopped instanceof InterruptedException interruption) throw interruption;
            if (sink.stopped instanceof Fault fault) throw fault;
            throw new Fault("CONTRACT-001");
        }
        return sink.bytes.toString(UTF_8);
    }

    private void reserve(int length) throws IOException {
        try {
            budget.check();
            if (length > MAX_REPORT - bytes.size()) throw new Fault("LIMIT-001");
        } catch (Fault | InterruptedException e) {
            stopped = e;
            throw new IOException(e);
        }
    }

    @Override public void write(int b) throws IOException {
        reserve(1);
        bytes.write(b);
    }

    @Override public void write(byte[] value, int offset, int length) throws IOException {
        reserve(length);
        bytes.write(value, offset, length);
    }
}
