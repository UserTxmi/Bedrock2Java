package org.bedrock2java.inspect;

import org.bedrock2java.inspect.Inspection.Bundle;

/** Read-only test access to the frozen I-CA known answers; never packaged with the provider. */
public final class ReportOracle {
    public static Bundle golden(boolean solo) throws Exception { return Samples.golden(solo); }
    public static String html(String log) { return Samples.OPEN + Samples.escape(log) + Samples.CLOSE; }
    private ReportOracle() {}
}
