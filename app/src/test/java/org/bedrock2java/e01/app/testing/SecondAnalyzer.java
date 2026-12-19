package org.bedrock2java.e01.app.testing;
import static org.bedrock2java.e01.Ports.*;
/** Competing test-only SPI declaration; the real launcher must not pick one arbitrarily. */
public final class SecondAnalyzer implements Analyzer {
    public Analysis analyze(Snapshot s, Mode m) { throw new AssertionError("ambiguous provider was used"); }
}
