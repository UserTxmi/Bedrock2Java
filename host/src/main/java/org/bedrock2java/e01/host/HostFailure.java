package org.bedrock2java.e01.host;

import java.io.IOException;

/** Safe diagnostic: no system error text, path, native address, or input data. */
public final class HostFailure extends IOException {
    private final String code;
    HostFailure(String code) { super(code); this.code = code; }
    public String code() { return code; }
    static HostFailure unsupported() { return new HostFailure("HOST-001"); }
    static HostFailure path() { return new HostFailure("PATH-001"); }
    static HostFailure limit() { return new HostFailure("LIMIT-001"); }
    static HostFailure jar() { return new HostFailure("JAR-001"); }
    static HostFailure occupied() { return new HostFailure("OUTPUT-001"); }
}
