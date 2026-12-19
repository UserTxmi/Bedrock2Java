package org.bedrock2java.e01.adapter;

import java.io.IOException;
import org.bedrock2java.e01.Ports.Failed;

/** Internal control flow stays unchanged. Only reviewed, bounded diagnostics cross the public port. */
final class BuildStop extends IOException {
    final String code;
    private final FailureText detail;

    BuildStop(FailureText detail) {
        this(detail.code, detail);
    }

    // Kept for the two frozen D132 producers. Never retain or expose their raw text.
    BuildStop(String code, String reason, String remedy) {
        this(FailureText.reviewedCodeOrDefault(code), FailureText.fromFrozenProducer(code, reason, remedy));
    }

    private BuildStop(String code, FailureText detail) {
        super(detail.reason);
        this.code = code;
        this.detail = detail;
    }

    Failed failed(boolean generated) {
        return new Failed(code, detail.reason, detail.remedy, generated);
    }

    static BuildStop host() { return new BuildStop(FailureText.HOST); }
    static BuildStop cache() { return new BuildStop(FailureText.CACHE); }
    static BuildStop download() { return new BuildStop(FailureText.DOWNLOAD); }
    static BuildStop incompleteCatalog() { return new BuildStop(FailureText.CATALOG); }
    static BuildStop unqualified() { return new BuildStop(FailureText.CONTROL); }
    static BuildStop limit() { return new BuildStop(FailureText.LIMIT); }
    static BuildStop build() { return new BuildStop(FailureText.BUILD); }
}
